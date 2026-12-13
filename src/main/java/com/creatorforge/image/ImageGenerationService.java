
package com.creatorforge.image;

import com.creatorforge.credits.CreditService;
import com.creatorforge.user.User;
import com.creatorforge.user.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ImageGenerationService {

    private final CloudflareImageClient cloudflare;
    private final UserRepository users;
    private final GeneratedImageRepository images;
    private final CreditService credits;
    private final Path outputDirectory;
    private final int imageGenerationCost;

    public ImageGenerationService(
            CloudflareImageClient cloudflare,
            UserRepository users,
            GeneratedImageRepository images,
            CreditService credits,
            @Value("${app.storage.generated-image-dir:${java.io.tmpdir}/creatorforge/generated-images}")
            String outputDirectory,
            @Value("${app.credits.image-generation-cost:10}")
            int imageGenerationCost) {

        this.cloudflare = cloudflare;
        this.users = users;
        this.images = images;
        this.credits = credits;
        this.outputDirectory = Path.of(outputDirectory)
                .toAbsolutePath()
                .normalize();
        this.imageGenerationCost = imageGenerationCost;
    }

    // =========================================
    // GENERATE IMAGE
    // =========================================

    public ImageDtos.GenerateResponse generate(
            String email,
            ImageDtos.GenerateRequest request) {

        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found."
                ));

        String prompt = request.prompt().trim();

        String negativePrompt = request.negativePrompt() == null
                ? ""
                : request.negativePrompt().trim();

        int width = request.width() == null ? 512 : request.width();
        int height = request.height() == null ? 512 : request.height();

        String promptId = UUID.randomUUID().toString();

        GeneratedImage record = new GeneratedImage(
                user,
                promptId,
                prompt,
                negativePrompt,
                width,
                height
        );

        boolean debited = false;
        boolean recordSaved = false;

        try {
            images.save(record);
            recordSaved = true;

            credits.debit(
                    email,
                    imageGenerationCost,
                    "AI image generation"
            );
            debited = true;

            record.markProcessing();
            images.save(record);

            String finalPrompt = buildPrompt(prompt, negativePrompt);
            byte[] imageBytes = cloudflare.generateImage(finalPrompt);

            if (imageBytes == null || imageBytes.length == 0) {
                throw new IllegalStateException(
                        "Cloudflare returned an empty image."
                );
            }

            String extension = detectImageExtension(imageBytes);
            String filename = UUID.randomUUID() + extension;

            Files.createDirectories(outputDirectory);

            Path destination = outputDirectory
                    .resolve(filename)
                    .normalize();

            if (!destination.startsWith(outputDirectory)) {
                throw new IllegalStateException(
                        "Invalid image storage path."
                );
            }

            Files.write(destination, imageBytes);

            record.markCompleted(filename);
            images.save(record);

            return new ImageDtos.GenerateResponse(
                    promptId,
                    "COMPLETED",
                    "Image generated successfully.",
                    Instant.now()
            );

        } catch (Exception ex) {

            if (record.getImageFilename() != null) {
                try {
                    Files.deleteIfExists(
                            outputDirectory
                                    .resolve(record.getImageFilename())
                                    .normalize()
                    );
                } catch (IOException ignored) {
                    // Preserve the original error.
                }
            }

            if (recordSaved) {
                record.markFailed(safeErrorMessage(ex));
                images.save(record);
            }

            if (debited) {
                try {
                    credits.refund(
                            email,
                            imageGenerationCost,
                            "Refund for failed AI image generation"
                    );
                } catch (Exception refundException) {
                    // Log refund failures in production.
                }
            }

            return new ImageDtos.GenerateResponse(
                    promptId,
                    "FAILED",
                    "Image generation failed. Any deducted credits have been refunded where possible.",
                    Instant.now()
            );
        }
    }

    // =========================================
    // BUILD PROMPT
    // =========================================

    private String buildPrompt(
            String prompt,
            String negativePrompt) {

        if (negativePrompt == null || negativePrompt.isBlank()) {
            return prompt;
        }

        return prompt
                + "\n\nAvoid including these elements: "
                + negativePrompt
                + ".";
    }

    // =========================================
    // DETECT IMAGE FORMAT
    // =========================================

    private String detectImageExtension(byte[] bytes) {

        // PNG signature
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {

            return ".png";
        }

        // JPEG signature
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {

            return ".jpg";
        }

        throw new IllegalStateException(
                "Cloudflare returned an unsupported image format."
        );
    }

    // =========================================
    // SAFE ERROR MESSAGE
    // =========================================

    private String safeErrorMessage(Exception ex) {

        if (ex instanceof ResponseStatusException responseException) {
            return responseException.getReason() == null
                    ? "Image generation failed."
                    : responseException.getReason();
        }

        return "Image generation failed. Please try again.";
    }

    // =========================================
    // CHECK IMAGE GENERATION STATUS
    // =========================================

    @Transactional(readOnly = true)
    public ImageDtos.StatusResponse getStatus(
            String email,
            String promptId) {

        GeneratedImage record = findOwnedImage(email, promptId);

        return createStatusResponse(record);
    }

    // =========================================
    // CANCEL IMAGE GENERATION
    // =========================================

    @Transactional(readOnly = true)
    public ImageDtos.StatusResponse cancelGeneration(
            String email,
            String promptId) {

        findOwnedImage(email, promptId);

        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Image generation runs as a synchronous request and cannot be cancelled."
        );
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
                message = record.getErrorMessage() == null
                        ? "Image generation failed."
                        : record.getErrorMessage();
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

        int progress = "COMPLETED".equals(record.getStatus())
                ? 100
                : record.getProgress();

        return new ImageDtos.StatusResponse(
                record.getPromptId(),
                record.getStatus(),
                progress,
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

    public List<ImageDtos.HistoryItem> getHistory(String email) {

        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found."
                ));

        List<GeneratedImage> history =
                images.findAllByUser_IdOrderByCreatedAtDesc(user.getId());

        return history.stream()
                .map(record -> {

                    ImageDtos.StatusResponse status =
                            createStatusResponse(record);

                    return new ImageDtos.HistoryItem(
                            record.getPromptId(),
                            record.getPositivePrompt(),
                            record.getStatus(),
                            status.progress(),
                            record.getWidth(),
                            record.getHeight(),
                            status.imageUrl(),
                            status.message(),
                            record.getCreatedAt(),
                            record.getCompletedAt()
                    );
                })
                .toList();
    }

    // =========================================
    // GET GENERATED IMAGE
    // =========================================

    public byte[] getImage(String email, String filename) {

        if (filename == null || !filename.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.(png|jpg)")) {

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
}
