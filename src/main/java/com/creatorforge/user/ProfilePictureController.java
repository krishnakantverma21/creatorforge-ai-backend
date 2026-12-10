
package com.creatorforge.user;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/users/me/profile-picture")
public class ProfilePictureController {

    private final ProfilePictureService profilePictureService;

    public ProfilePictureController(
            ProfilePictureService profilePictureService
    ) {
        this.profilePictureService = profilePictureService;
    }

    // Upload or replace profile picture
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> upload(
            Authentication authentication,
            @RequestParam("file") MultipartFile file
    ) {
        String pictureUrl = profilePictureService.upload(
                authentication.getName(),
                file
        );

        return ResponseEntity.ok(
                Map.of(
                        "message", "Profile picture uploaded successfully",
                        "profilePictureUrl", pictureUrl
                )
        );
    }

    // Display profile picture
    @GetMapping
    public ResponseEntity<Resource> getPicture(
            Authentication authentication
    ) {
        ProfilePictureService.StoredPicture picture =
                profilePictureService.getPicture(
                        authentication.getName()
                );

        Resource resource = new FileSystemResource(picture.path());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        picture.contentType()
                ))
                .cacheControl(CacheControl.noStore())
                .header(
    "X-Content-Type-Options",
    "nosniff"
)
                .body(resource);
    }

    // Remove profile picture
    @DeleteMapping
    public ResponseEntity<Map<String, String>> remove(
            Authentication authentication
    ) {
        profilePictureService.remove(authentication.getName());

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Profile picture removed successfully"
                )
        );
    }
}
