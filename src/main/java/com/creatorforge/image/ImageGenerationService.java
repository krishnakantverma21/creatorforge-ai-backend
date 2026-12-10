
package com.creatorforge.image;

import com.creatorforge.user.User;
import com.creatorforge.user.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class ImageGenerationService {

    private static final Duration MISSING_JOB_GRACE_PERIOD =
            Duration.ofMinutes(2);

    private final ComfyUIClient comfyUI;
    private final ObjectMapper objectMapper;
    private final UserRepository users;
    private final GeneratedImageRepository images;

    private final Path workflowPath;
    private final Path outputDirectory;

    public ImageGenerationService(
            ComfyUIClient comfyUI,
            ObjectMapper objectMapper,
            UserRepository users,
            GeneratedImageRepository images,
            @Value("${app.comfyui.workflow-path}") String workflowPath,
            @Value("${app.comfyui.output-dir}") String outputDirectory) {

        this.comfyUI = comfyUI;
        this.objectMapper = objectMapper;
        this.users = users;
        this.images = images;

        this.workflowPath = Path.of(workflowPath)
                .toAbsolutePath()
                .normalize();

        this.outputDirectory = Path.of(outputDirectory)
                .toAbsolutePath()
                .normalize();
    }

    // =========================================
    // GENERATE IMAGE
    // =========================================

    @Transactional
    public ImageDtos.GenerateResponse generate(
            String email,
            ImageDtos.GenerateRequest request) {

        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found."
                ));

        try {

            if (!Files.isRegularFile(workflowPath)) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "ComfyUI workflow file was not found."
                );
            }

            Map<String, Object> workflow = objectMapper.readValue(
                    Files.readString(workflowPath),
                    new TypeReference<>() {}
            );

            Map<String, Object> positive = getInputs(workflow, "73");
            positive.put("text", request.prompt().trim());

            Map<String, Object> negative = getInputs(workflow, "74");
            negative.put(
                    "text",
                    request.negativePrompt() == null
                            ? ""
                            : request.negativePrompt().trim()
            );

            Map<String, Object> dimensions = getInputs(workflow, "75");

            dimensions.put(
                    "width",
                    request.width() == null ? 512 : request.width()
            );

            dimensions.put(
                    "height",
                    request.height() == null ? 512 : request.height()
            );

            dimensions.put("batch_size", 1);

            Map<String, Object> sampler = getInputs(workflow, "76");

            sampler.put(
                    "seed",
                    ThreadLocalRandom.current().nextLong(
                            0,
                            Long.MAX_VALUE
                    )
            );

            String promptId = comfyUI.submitWorkflow(workflow);

            GeneratedImage generatedImage = new GeneratedImage(
                    user,
                    promptId,
                    request.prompt().trim(),
                    request.negativePrompt() == null
                            ? ""
                            : request.negativePrompt().trim(),
                    request.width() == null ? 512 : request.width(),
                    request.height() == null ? 512 : request.height()
            );

            images.save(generatedImage);

            return new ImageDtos.GenerateResponse(
                    promptId,
                    "QUEUED",
                    "Your image-generation request has been submitted.",
                    Instant.now()
            );

        } catch (IOException ex) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not read the ComfyUI workflow file."
            );
        }
    }

    // =========================================
    // CHECK IMAGE GENERATION STATUS
    // =========================================

    @Transactional
    public ImageDtos.StatusResponse getStatus(
            String email,
            String promptId) {

        GeneratedImage record = findOwnedImage(email, promptId);

        synchronizeStatus(record);

        return createStatusResponse(record);
    }

    // =========================================
    // CANCEL IMAGE GENERATION
    // =========================================

    @Transactional
    public ImageDtos.StatusResponse cancelGeneration(
            String email,
            String promptId) {

        GeneratedImage record = findOwnedImage(email, promptId);

        if ("CANCELLED".equals(record.getStatus())) {
            return createStatusResponse(record);
        }

        if ("COMPLETED".equals(record.getStatus())
                || "FAILED".equals(record.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This image generation can no longer be cancelled."
            );
        }

        boolean cancelled = comfyUI.cancelPrompt(promptId);

        if (!cancelled) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This generation is not currently queued or safely identifiable as running. Please try again."
            );
        }

        record.markCancelled();

        images.save(record);

        comfyUI.removeProgress(promptId);

        return createStatusResponse(record);
    }

    // =========================================
    // SYNCHRONIZE STATUS WITH COMFYUI
    // =========================================

    private void synchronizeStatus(GeneratedImage record) {

        if ("COMPLETED".equals(record.getStatus())
                || "FAILED".equals(record.getStatus())
                || "CANCELLED".equals(record.getStatus())) {
            return;
        }

        // Read actual generation progress from WebSocket.
        int progress = comfyUI.getProgress(record.getPromptId());

        record.updateProgress(progress);

        // First check ComfyUI history.
        Map<?, ?> history = comfyUI.getHistory(record.getPromptId());

        Object jobObject = history.get(record.getPromptId());

        if (jobObject instanceof Map<?, ?> job) {

            Object statusObject = job.get("status");

            if (statusObject instanceof Map<?, ?> status) {

                Object statusValue = status.get("status_str");

                String statusText = statusValue == null
                        ? ""
                        : String.valueOf(statusValue);

                if ("error".equalsIgnoreCase(statusText)
                        || "failed".equalsIgnoreCase(statusText)) {

                    record.markFailed(
                            "ComfyUI could not generate the requested image."
                    );

                    images.save(record);
                    return;
                }

                if ("interrupted".equalsIgnoreCase(statusText)) {

                    record.markCancelled();

                    images.save(record);
                    comfyUI.removeProgress(record.getPromptId());
                    return;
                }
            }

            Object outputsObject = job.get("outputs");

            if (outputsObject instanceof Map<?, ?> outputs) {

                saveCompletedImage(record, outputs);
                return;
            }

            record.markProcessing();

            images.save(record);
            return;
        }

        // Job not found in history. Check active queue.
        Map<?, ?> queue = comfyUI.getQueue();

        if (isPromptInQueue(
                queue,
                "queue_running",
                record.getPromptId())) {

            record.markProcessing();

            images.save(record);
            return;
        }

        if (isPromptInQueue(
                queue,
                "queue_pending",
                record.getPromptId())) {

            record.markQueued();

            images.save(record);
            return;
        }

        // Do not immediately fail a newly submitted job.
        Duration age = Duration.between(
                record.getCreatedAt(),
                Instant.now()
        );

        if (age.compareTo(MISSING_JOB_GRACE_PERIOD) > 0) {

            record.markFailed(
                    "Generation was interrupted or the job is no longer available in ComfyUI."
            );

            images.save(record);
        }
    }

    // =========================================
    // CHECK WHETHER PROMPT EXISTS IN QUEUE
    // =========================================

    private boolean isPromptInQueue(
            Map<?, ?> queue,
            String queueName,
            String promptId) {

        Object queueObject = queue.get(queueName);

        if (!(queueObject instanceof List<?> entries)) {
            return false;
        }

        for (Object entry : entries) {

            // ComfyUI queue entries:
            // [queue_number, prompt_id, workflow, ...]

            if (entry instanceof List<?> values
                    && values.size() > 1
                    && promptId.equals(String.valueOf(values.get(1)))) {

                return true;
            }
        }

        return false;
    }

    // =========================================
    // SAVE COMPLETED IMAGE FROM COMFYUI
    // =========================================

    private void saveCompletedImage(
            GeneratedImage record,
            Map<?, ?> outputs) {

        if ("COMPLETED".equals(record.getStatus())
                || "CANCELLED".equals(record.getStatus())) {
            return;
        }

        Object saveNodeObject = outputs.get("78");

        if (!(saveNodeObject instanceof Map<?, ?> saveNode)) {

            record.markFailed(
                    "ComfyUI completed without returning the expected image output."
            );

            images.save(record);
            return;
        }

        Object imagesObject = saveNode.get("images");

        if (!(imagesObject instanceof List<?> imageList)
                || imageList.isEmpty()
                || !(imageList.get(0) instanceof Map<?, ?> image)) {

            record.markFailed(
                    "ComfyUI did not return a valid generated image."
            );

            images.save(record);
            return;
        }

        Object filenameObject = image.get("filename");

        if (!(filenameObject instanceof String filename)
                || filename.isBlank()) {

            record.markFailed(
                    "ComfyUI returned an invalid image filename."
            );

            images.save(record);
            return;
        }

        Object subfolderValue = image.get("subfolder");

        String subfolder = subfolderValue == null
                ? ""
                : String.valueOf(subfolderValue);

        Object typeValue = image.get("type");

        String type = typeValue == null
                ? "output"
                : String.valueOf(typeValue);

        try {

            Files.createDirectories(outputDirectory);

            byte[] imageBytes = comfyUI.downloadImage(
                    filename,
                    subfolder,
                    type
            );

            String savedName = UUID.randomUUID() + ".png";

            Path destination = outputDirectory
                    .resolve(savedName)
                    .normalize();

            if (!destination.startsWith(outputDirectory)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid image storage path."
                );
            }

            Files.write(destination, imageBytes);

            record.markCompleted(savedName);

            images.save(record);

            comfyUI.removeProgress(record.getPromptId());

        } catch (IOException ex) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not save the generated image."
            );
        }
    }

    // =========================================
    // CREATE STATUS RESPONSE
    // =========================================

    private ImageDtos.StatusResponse createStatusResponse(
            GeneratedImage record) {

        String imageUrl = null;
        String message;

        switch (record.getStatus()) {

            case "COMPLETED":

                imageUrl = "/api/v1/ai/images/files/"
                        + record.getImageFilename();

                message = "Image generated successfully.";
                break;

            case "FAILED":

                message = record.getErrorMessage();
                break;

            case "CANCELLED":

                message = "Image generation cancelled.";
                break;

            case "PROCESSING":

                message = "Your image is being generated.";
                break;

            default:

                message = "Your image is waiting to be generated.";
                break;
        }

        return new ImageDtos.StatusResponse(
                record.getPromptId(),
                record.getStatus(),
                record.getProgress(),
                imageUrl,
                message
        );
    }

    // =========================================
    // FIND USER-OWNED IMAGE
    // =========================================

    private GeneratedImage findOwnedImage(
            String email,
            String promptId) {

        return images.findByPromptId(promptId)
                .filter(image ->
                        image.getUser().getEmail().equalsIgnoreCase(email))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Image generation record not found."
                ));
    }

    // =========================================
    // GET IMAGE GENERATION HISTORY
    // =========================================

    @Transactional
    public List<ImageDtos.HistoryItem> getHistory(String email) {

        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found."
                ));

        List<GeneratedImage> history =
                images.findAllByUser_IdOrderByCreatedAtDesc(
                        user.getId()
                );

        // Synchronize only active records.
        for (GeneratedImage record : history) {

            if (!"COMPLETED".equals(record.getStatus())
                    && !"FAILED".equals(record.getStatus())
                    && !"CANCELLED".equals(record.getStatus())) {

                synchronizeStatus(record);
            }
        }

        return history.stream()
                .map(record -> {

                    String imageUrl = null;
                    String message;

                    switch (record.getStatus()) {

                        case "COMPLETED":

                            imageUrl = "/api/v1/ai/images/files/"
                                    + record.getImageFilename();

                            message = "Image generated successfully.";
                            break;

                        case "FAILED":

                            message = record.getErrorMessage();
                            break;

                        case "CANCELLED":

                            message = "Image generation cancelled.";
                            break;

                        case "PROCESSING":

                            message = "Your image is being generated.";
                            break;

                        default:

                            message = "Your image is waiting to be generated.";
                            break;
                    }

                    return new ImageDtos.HistoryItem(
                            record.getPromptId(),
                            record.getPositivePrompt(),
                            record.getStatus(),
                            record.getProgress(),
                            record.getWidth(),
                            record.getHeight(),
                            imageUrl,
                            message,
                            record.getCreatedAt(),
                            record.getCompletedAt()
                    );
                })
                .toList();
    }

    // =========================================
    // GET GENERATED IMAGE
    // =========================================

    @Transactional(readOnly = true)
    public byte[] getImage(String email, String filename) {

        if (filename == null || !filename.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.png")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid image filename."
            );
        }

        GeneratedImage record = images
                .findByImageFilenameAndUser_Email(filename, email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Generated image not found."
                ));

        if (!"COMPLETED".equals(record.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Image generation is not completed."
            );
        }

        Path imagePath = outputDirectory
                .resolve(filename)
                .normalize();

        if (!imagePath.startsWith(outputDirectory)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid image path."
            );
        }

        try {

            if (!Files.isRegularFile(imagePath)) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Generated image file not found."
                );
            }

            return Files.readAllBytes(imagePath);

        } catch (IOException ex) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not read the generated image."
            );
        }
    }

    // =========================================
    // WORKFLOW NODE ACCESS
    // =========================================

    @SuppressWarnings("unchecked")
    private Map<String, Object> getInputs(
            Map<String, Object> workflow,
            String nodeId) {

        Object nodeObject = workflow.get(nodeId);

        if (!(nodeObject instanceof Map<?, ?> node)) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Workflow node " + nodeId + " was not found."
            );
        }

        Object inputsObject = node.get("inputs");

        if (!(inputsObject instanceof Map<?, ?>)) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Workflow inputs are missing for node " + nodeId + "."
            );
        }

        return (Map<String, Object>) inputsObject;
    }
}
