package com.creatorforge.image;
 
import jakarta.validation.Valid;
 
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
 
import java.util.List;
import java.util.concurrent.TimeUnit;
 
@RestController
@RequestMapping("/api/v1/ai/images")
public class ImageController {
 
    private final ImageGenerationService imageService;
 
    public ImageController(ImageGenerationService imageService) {
        this.imageService = imageService;
    }
 
    // =========================================
    // GENERATE IMAGE
    // =========================================
 
    @PostMapping("/generate")
    public ResponseEntity<ImageDtos.GenerateResponse> generate(
            Authentication authentication,
            @Valid @RequestBody ImageDtos.GenerateRequest request) {
 
        ImageDtos.GenerateResponse response =
                imageService.generate(
                        authentication.getName(),
                        request
                );
 
        HttpStatus status = "FAILED".equals(response.status())
                ? HttpStatus.BAD_GATEWAY
                : HttpStatus.OK;
 
        return ResponseEntity
                .status(status)
                .body(response);
    }
 
    // =========================================
    // GET IMAGE GENERATION HISTORY
    // =========================================
 
    @GetMapping("/history")
    public ResponseEntity<List<ImageDtos.HistoryItem>> getHistory(
            Authentication authentication) {
 
        List<ImageDtos.HistoryItem> history =
                imageService.getHistory(authentication.getName());
 
        return ResponseEntity.ok(history);
    }
 
    // =========================================
    // CHECK GENERATION STATUS
    // =========================================
 
    @GetMapping("/{promptId}")
    public ResponseEntity<ImageDtos.StatusResponse> getStatus(
            Authentication authentication,
            @PathVariable String promptId) {
 
        ImageDtos.StatusResponse response =
                imageService.getStatus(
                        authentication.getName(),
                        promptId
                );
 
        return ResponseEntity.ok(response);
    }
 
    // =========================================
    // CANCEL IMAGE GENERATION
    // =========================================
 
    @PostMapping("/{promptId}/cancel")
    public ResponseEntity<ImageDtos.StatusResponse> cancelGeneration(
            Authentication authentication,
            @PathVariable String promptId) {
 
        ImageDtos.StatusResponse response =
                imageService.cancelGeneration(
                        authentication.getName(),
                        promptId
                );
 
        return ResponseEntity.ok(response);
    }
 
    // =========================================
    // DISPLAY GENERATED IMAGE
    // =========================================
 
    @GetMapping("/files/{filename:.+}")
    public ResponseEntity<byte[]> getImage(
            Authentication authentication,
            @PathVariable String filename) {
 
        byte[] image = imageService.getImage(
                authentication.getName(),
                filename
        );
 
        MediaType contentType = filename.toLowerCase().endsWith(".jpg")
                ? MediaType.IMAGE_JPEG
                : MediaType.IMAGE_PNG;
 
        return ResponseEntity.ok()
                .contentType(contentType)
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS))
                .body(image);
    }
}