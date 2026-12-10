
package com.creatorforge.user;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;

@Service
public class ProfilePictureService {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final int MAX_DIMENSION = 4096;

    private final UserRepository users;
    private final Path storageDirectory;

    public ProfilePictureService(
            UserRepository users,
            @Value("${app.storage.profile-picture-dir}")
            String storageDirectory
    ) {
        this.users = users;
        this.storageDirectory = Paths.get(storageDirectory)
                .toAbsolutePath()
                .normalize();
    }

    @Transactional
    public String upload(String email, MultipartFile file) {

        User user = findUser(email);

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select an image"
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Image size must not exceed 5 MB"
            );
        }

        byte[] imageBytes;

        try {
            imageBytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to read uploaded image"
            );
        }

        String extension = validateImage(imageBytes);

        String newFileName = UUID.randomUUID() + "." + extension;

        Path destination = storageDirectory.resolve(newFileName)
                .normalize();

        if (!destination.startsWith(storageDirectory)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid image filename"
            );
        }

        try {
            Files.createDirectories(storageDirectory);
            Files.write(destination, imageBytes);
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to save profile picture"
            );
        }

        String oldFileName = user.getProfilePictureUrl();

        user.updateProfilePictureUrl(newFileName);

        // Remove the previous file after the new file has been saved.
        deleteStoredFile(oldFileName);

        return "/api/v1/users/me/profile-picture";
    }

    @Transactional(readOnly = true)
    public StoredPicture getPicture(String email) {

        User user = findUser(email);

        String fileName = user.getProfilePictureUrl();

        if (fileName == null || fileName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Profile picture not found"
            );
        }

        Path filePath = storageDirectory.resolve(fileName)
                .normalize();

        if (!filePath.startsWith(storageDirectory)
                || !Files.isRegularFile(filePath)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Profile picture not found"
            );
        }

        String contentType = fileName.toLowerCase(Locale.ROOT)
                .endsWith(".png")
                ? "image/png"
                : "image/jpeg";

        return new StoredPicture(filePath, contentType);
    }

    @Transactional
    public void remove(String email) {

        User user = findUser(email);

        String oldFileName = user.getProfilePictureUrl();

        if (oldFileName == null || oldFileName.isBlank()) {
            return;
        }

        user.updateProfilePictureUrl(null);

        deleteStoredFile(oldFileName);
    }

    private String validateImage(byte[] imageBytes) {

        try (ByteArrayInputStream input =
                     new ByteArrayInputStream(imageBytes)) {

            BufferedImage image = ImageIO.read(input);

            if (image == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid image. Please upload a JPEG or PNG file."
                );
            }

            int width = image.getWidth();
            int height = image.getHeight();

            if (width < 1 || height < 1
                    || width > MAX_DIMENSION
                    || height > MAX_DIMENSION) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Image dimensions must not exceed 4096 x 4096 pixels"
                );
            }

            try (ByteArrayInputStream formatInput =
                         new ByteArrayInputStream(imageBytes)) {

                var readers = ImageIO.getImageReaders(
                        ImageIO.createImageInputStream(formatInput)
                );

                if (!readers.hasNext()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Unsupported image format"
                    );
                }

                String format = readers.next()
                        .getFormatName()
                        .toLowerCase(Locale.ROOT);

                if ("png".equals(format)) {
                    return "png";
                }

                if ("jpeg".equals(format) || "jpg".equals(format)) {
                    return "jpg";
                }

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Only JPEG and PNG images are supported"
                );
            }

        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to validate image"
            );
        }
    }

    private User findUser(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    private void deleteStoredFile(String fileName) {

        if (fileName == null || fileName.isBlank()) {
            return;
        }

        // Only allow filenames generated by this service.
        if (!fileName.matches(
                "[0-9a-fA-F-]{36}\\.(jpg|png)"
        )) {
            return;
        }

        try {
            Files.deleteIfExists(
                    storageDirectory.resolve(fileName).normalize()
            );
        } catch (IOException ex) {
            // The database update remains valid. An orphaned file
            // can be cleaned up separately if deletion fails.
        }
    }

    public record StoredPicture(Path path, String contentType) {}
}
