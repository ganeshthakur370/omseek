package com.omseek.media;

import com.omseek.common.apiresponse;
import com.omseek.config.omseekproperties;
import com.omseek.common.auditservice;
import com.omseek.block.blockrepository;
import com.omseek.company.companymemberrepository;
import com.omseek.connection.connectionrepository;
import com.omseek.messaging.conversationparticipantrepository;
import com.omseek.post.postrepository;
import com.omseek.job.jobapplicationrepository;
import com.omseek.job.jobrepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.multipart.MultipartFile;
import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service("storageMediaService")
public class mediaservice {

    private final mediafilerepository mediaFileRepository;
    private final omseekproperties properties;
    private final auditservice auditService;
    private final blockrepository blockRepository;
    private final companymemberrepository companyMemberRepository;
    private final connectionrepository connectionRepository;
    private final conversationparticipantrepository participantRepository;
    private final postrepository postRepository;
    private final jobapplicationrepository applicationRepository;
    private final jobrepository jobRepository;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif",
            "mp4", "webm", "mov",
            "pdf",
            "doc", "docx", "txt", "rtf"
    );

    private static final Map<String, Long> MAX_SIZES = Map.of(
            "image", 10L * 1024 * 1024,
            "video", 100L * 1024 * 1024,
            "pdf", 25L * 1024 * 1024,
            "document", 10L * 1024 * 1024
    );

    private static final int MAX_IMAGE_DIMENSION = 1600;
    private static final int THUMB_DIMENSION = 320;

    public mediaservice(mediafilerepository mediaFileRepository,
                        omseekproperties properties,
                        auditservice auditService,
                        blockrepository blockRepository,
                        companymemberrepository companyMemberRepository,
                        connectionrepository connectionRepository,
                        conversationparticipantrepository participantRepository,
                        postrepository postRepository,
                        jobapplicationrepository applicationRepository,
                        jobrepository jobRepository) {
        this.mediaFileRepository = mediaFileRepository;
        this.properties = properties;
        this.auditService = auditService;
        this.blockRepository = blockRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.connectionRepository = connectionRepository;
        this.participantRepository = participantRepository;
        this.postRepository = postRepository;
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
    }

    public boolean isStorageConfigured() {
        return properties.getStoragePath() != null && !properties.getStoragePath().isBlank();
    }

    public String getPublicFileUrl(UUID fileId) {
        if (fileId == null || !isStorageConfigured()) return null;
        var file = mediaFileRepository.findById(fileId).orElse(null);
        if (file == null || file.getDeletedAt() != null || !"PUBLIC".equals(file.getFileCategory())) return null;
        return buildFileUrl("PUBLIC", file.getFilePath());
    }

    public boolean isPrivateStorageConfigured() {
        return isStorageConfigured() && properties.getFileUrlSecret() != null && properties.getFileUrlSecret().length() >= 32;
    }

    public Path getStorageRoot() {
        return Paths.get(properties.getStoragePath()).toAbsolutePath().normalize();
    }

    public Path getPublicDir() {
        return getStorageRoot().resolve("public");
    }

    public Path getPrivateDir() {
        return getStorageRoot().resolve("private");
    }

    @Transactional
    public apiresponse<uploadresponse> upload(MultipartFile file, String category,
                                              String relatedEntityType, UUID relatedEntityId,
                                              UUID userId, HttpServletRequest request) {
        if (!isStorageConfigured()) return apiresponse.error("File storage is not configured");
        if (userId == null) return apiresponse.error("Authentication required");
        if (file == null || file.isEmpty()) return apiresponse.error("No file provided");
        if (!"PUBLIC".equals(category) && !"PRIVATE".equals(category)) return apiresponse.error("Invalid file category");
        if ("PRIVATE".equals(category) && !isPrivateStorageConfigured()) {
            return apiresponse.error("Private file storage is not configured");
        }
        if ("RESUME".equalsIgnoreCase(relatedEntityType)
                && (!"PRIVATE".equals(category) || !"application/pdf".equalsIgnoreCase(file.getContentType())
                || !"pdf".equalsIgnoreCase(getExtension(file.getOriginalFilename() == null ? "" : file.getOriginalFilename())))) {
            return apiresponse.error("CV must be uploaded as a PDF in private storage");
        }
        if ("PUBLIC".equals(category)) {
            if (relatedEntityType == null || relatedEntityId == null) return apiresponse.error("Public files must be attached to a profile or company");
            String publicType = relatedEntityType.toUpperCase(Locale.ROOT);
            if (!Set.of("PROFILE", "PROFILE_PICTURE", "COVER_IMAGE", "COMPANY", "COMPANY_LOGO").contains(publicType)) {
                return apiresponse.error("This file category cannot be public");
            }
            if ("COMPANY".equals(publicType) || "COMPANY_LOGO".equals(publicType)) {
                boolean isActiveMember = companyMemberRepository.findByCompanyIdAndUserId(relatedEntityId, userId)
                        .filter(member -> "ACTIVE".equals(member.getStatus())).isPresent();
                if (!isActiveMember) return apiresponse.error("You do not have permission to upload this company file");
            } else if (!relatedEntityId.equals(userId)) {
                return apiresponse.error("You can only upload public files to your own profile");
            }
        }

        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) return apiresponse.error("Invalid file name");
        String suppliedExtension = getExtension(originalName).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(suppliedExtension)) return apiresponse.error("File type not allowed");

        Path tempPath = null;
        Path targetPath = null;
        Path thumbPath = null;
        try {
            Files.createDirectories(getStorageRoot().resolve("tmp"));
            Files.createDirectories(getPublicDir());
            Files.createDirectories(getPrivateDir());
            checkDiskSpace(file.getSize());
            tempPath = Files.createTempFile(getStorageRoot().resolve("tmp"), "upload-", ".tmp");
            file.transferTo(tempPath);

            String mimeType = detectMimeType(tempPath, suppliedExtension);
            if (mimeType == null) return apiresponse.error("File content does not match an allowed file type");
            String extension = extensionForMimeType(mimeType);
            if (extension == null) return apiresponse.error("File type not supported by local storage");
            String typeCategory = getTypeCategory(mimeType);
            long maxSize = MAX_SIZES.getOrDefault(typeCategory, 10L * 1024 * 1024);
            if (file.getSize() > maxSize) return apiresponse.error("File too large. Maximum size for " + typeCategory + " is " + (maxSize / 1024 / 1024) + "MB");

            String storedFilename = UUID.randomUUID() + "." + extension;
            String shard = storedFilename.substring(0, 2);
            Path baseDirectory = "PUBLIC".equals(category) ? getPublicDir() : getPrivateDir();
            Path targetDirectory = baseDirectory.resolve(shard).normalize();
            if (!targetDirectory.startsWith(baseDirectory.toAbsolutePath().normalize())) return apiresponse.error("Invalid storage path");
            Files.createDirectories(targetDirectory);
            targetPath = targetDirectory.resolve(storedFilename).normalize();
            if (!targetPath.startsWith(baseDirectory.toAbsolutePath().normalize())) return apiresponse.error("Invalid storage path");

            Integer width = null;
            Integer height = null;
            String thumbRelativePath = null;
            if (mimeType.startsWith("image/")) {
                ImageResult imageResult = writeReencodedImages(tempPath, targetPath, targetDirectory, storedFilename);
                thumbPath = imageResult.thumbPath();
                width = imageResult.width();
                height = imageResult.height();
                mimeType = imageResult.mimeType();
                extension = extensionForMimeType(mimeType);
                if (!targetPath.getFileName().toString().endsWith("." + extension)) {
                    Path correctedTarget = targetDirectory.resolve(storedFilename.substring(0, storedFilename.lastIndexOf('.')) + "." + extension);
                    Files.move(targetPath, correctedTarget, StandardCopyOption.REPLACE_EXISTING);
                    targetPath = correctedTarget;
                }
                thumbRelativePath = shard + "/" + thumbPath.getFileName();
            } else {
                Files.move(tempPath, targetPath, StandardCopyOption.ATOMIC_MOVE);
            }

            var mediaFile = new mediafile();
            mediaFile.setOriginalFilename(originalName);
            mediaFile.setStoredFilename(targetPath.getFileName().toString());
            mediaFile.setFilePath(shard + "/" + targetPath.getFileName());
            mediaFile.setFileSize(Files.size(targetPath));
            mediaFile.setMimeType(mimeType);
            mediaFile.setFileCategory(category);
            mediaFile.setUploadedBy(userId);
            mediaFile.setRelatedEntityType(relatedEntityType);
            mediaFile.setRelatedEntityId(relatedEntityId);
            mediaFile.setWidth(width);
            mediaFile.setHeight(height);
            mediaFile.setThumbPath(thumbRelativePath);
            mediaFile.setProcessed(true);
            mediaFileRepository.save(mediaFile);

            auditService.log(userId, "FILE_UPLOAD", "media_file", mediaFile.getId(), null,
                    Map.of("originalName", originalName, "size", mediaFile.getFileSize(), "category", category), request);
            String url;
            if ("PUBLIC".equals(category)) {
                url = buildFileUrl(category, mediaFile.getFilePath());
            } else {
                var signed = createSignedUrl(mediaFile.getId(), userId, 10, request);
                if (!signed.success() || signed.data() == null) return apiresponse.error(signed.message());
                url = signed.data().url();
            }
            String thumbUrl = null;
            if (thumbRelativePath != null) {
                if ("PUBLIC".equals(category)) {
                    thumbUrl = buildFileUrl(category, thumbRelativePath);
                } else {
                    var signedThumb = createSignedThumbnailUrl(mediaFile.getId(), userId, 10, request);
                    if (signedThumb.success() && signedThumb.data() != null) thumbUrl = signedThumb.data().url();
                }
            }
            return apiresponse.ok(new uploadresponse(mediaFile.getId(), originalName, mimeType,
                    mediaFile.getFileSize(), url, thumbUrl, width, height), "File uploaded successfully");
        } catch (IOException | RuntimeException e) {
            try { if (tempPath != null) Files.deleteIfExists(tempPath); } catch (IOException ignored) { }
            try { if (targetPath != null) Files.deleteIfExists(targetPath); } catch (IOException ignored) { }
            try { if (thumbPath != null) Files.deleteIfExists(thumbPath); } catch (IOException ignored) { }
            return apiresponse.error("Failed to save file. Check storage configuration and available disk space.");
        } finally {
            try { if (tempPath != null) Files.deleteIfExists(tempPath); } catch (IOException ignored) { }
        }
    }

    private ImageResult writeReencodedImages(Path source, Path fullTarget, Path targetDirectory, String storedFilename) throws IOException {
        try (var input = ImageIO.createImageInputStream(source.toFile())) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Unsupported image format");
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int originalWidth = reader.getWidth(0);
                int originalHeight = reader.getHeight(0);
                if (originalWidth < 1 || originalHeight < 1 || originalWidth > 8000 || originalHeight > 8000) {
                    throw new IOException("Image dimensions exceed the allowed limit");
                }
                BufferedImage original = reader.read(0);
                if (original == null) throw new IOException("Invalid image");
                BufferedImage full = resizeImage(original, MAX_IMAGE_DIMENSION);
                BufferedImage thumb = resizeImage(original, THUMB_DIMENSION);
                String outputFormat = original.getColorModel().hasAlpha() ? "png" : "jpg";
                String outputMime = "png".equals(outputFormat) ? "image/png" : "image/jpeg";
                Path fullTemp = Files.createTempFile(targetDirectory, ".image-full-", ".tmp");
                Path thumbTarget = targetDirectory.resolve("thumb_" + storedFilename.substring(0, storedFilename.lastIndexOf('.')) + "." + outputFormat);
                try {
                    if (!ImageIO.write(full, outputFormat, fullTemp.toFile())) throw new IOException("Image encoder unavailable");
                    Files.move(fullTemp, fullTarget, StandardCopyOption.ATOMIC_MOVE);
                    if (!ImageIO.write(thumb, outputFormat, thumbTarget.toFile())) throw new IOException("Thumbnail encoder unavailable");
                } finally {
                    Files.deleteIfExists(fullTemp);
                }
                return new ImageResult(thumbTarget, originalWidth, originalHeight, outputMime);
            } finally {
                reader.dispose();
            }
        }
    }

    private BufferedImage resizeImage(BufferedImage original, int maxDimension) {
        int width = original.getWidth();
        int height = original.getHeight();
        double scale = Math.min(1.0, (double) maxDimension / Math.max(width, height));
        int newWidth = Math.max(1, (int) Math.round(width * scale));
        int newHeight = Math.max(1, (int) Math.round(height * scale));
        int imageType = original.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage resized = new BufferedImage(newWidth, newHeight, imageType);
        Graphics2D graphics = resized.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(original, 0, 0, newWidth, newHeight, null);
        graphics.dispose();
        return resized;
    }

    private record ImageResult(Path thumbPath, int width, int height, String mimeType) { }

    private String detectMimeType(Path path, String suppliedExtension) throws IOException {
        byte[] header = new byte[16];
        int read;
        try (var input = Files.newInputStream(path)) { read = input.read(header); }
        if (read >= 3 && (header[0] & 255) == 255 && (header[1] & 255) == 216 && (header[2] & 255) == 255) return suppliedExtension.matches("jpg|jpeg") ? "image/jpeg" : null;
        if (read >= 8 && header[0] == (byte) 0x89 && header[1] == 0x50 && header[2] == 0x4e && header[3] == 0x47) return "png".equals(suppliedExtension) ? "image/png" : null;
        if (read >= 6 && new String(header, 0, 3, java.nio.charset.StandardCharsets.US_ASCII).equals("GIF")) return "gif".equals(suppliedExtension) ? "image/gif" : null;
        if (read >= 4 && header[0] == 0x25 && header[1] == 0x50 && header[2] == 0x44 && header[3] == 0x46) return "pdf".equals(suppliedExtension) ? "application/pdf" : null;
        if (read >= 8 && (header[0] & 255) == 0xD0 && (header[1] & 255) == 0xCF && (header[2] & 255) == 0x11 && (header[3] & 255) == 0xE0 && (header[4] & 255) == 0xA1 && (header[5] & 255) == 0xB1 && (header[6] & 255) == 0x1A && (header[7] & 255) == 0xE1) return "doc".equals(suppliedExtension) ? "application/msword" : null;
        if (read >= 4 && header[0] == 'P' && header[1] == 'K' && header[2] == 3 && header[3] == 4) {
            if (!"docx".equals(suppliedExtension)) return null;
            try (var archive = new java.util.zip.ZipFile(path.toFile())) {
                return archive.getEntry("word/document.xml") == null ? null
                        : "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            }
        }
        if (read >= 8 && header[4] == 'f' && header[5] == 't' && header[6] == 'y' && header[7] == 'p' && suppliedExtension.matches("mp4|mov")) return "mov".equals(suppliedExtension) ? "video/quicktime" : "video/mp4";
        if (read >= 4 && header[0] == 0x1a && header[1] == 0x45 && header[2] == (byte) 0xdf && header[3] == (byte) 0xa3 && "webm".equals(suppliedExtension)) return "video/webm";
        if ("rtf".equals(suppliedExtension) && read >= 5 && new String(header, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("{\\rtf")) return "application/rtf";
        if ("txt".equals(suppliedExtension) && isUtf8Text(path)) return "text/plain";
        return null;
    }

    private boolean isUtf8Text(Path path) throws IOException {
        var decoder = java.nio.charset.StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT);
        try (var reader = new java.io.InputStreamReader(Files.newInputStream(path), decoder)) {
            char[] buffer = new char[4096];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                for (int index = 0; index < count; index++) if (buffer[index] == 0) return false;
            }
            return true;
        } catch (java.nio.charset.CharacterCodingException ex) {
            return false;
        }
    }

    private String extensionForMimeType(String mimeType) {
        return switch (mimeType) {
            case "image/jpeg" -> "jpg";
            case "image/png", "image/gif" -> "png";
            case "application/pdf" -> "pdf";
            case "application/msword" -> "doc";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx";
            case "text/plain" -> "txt";
            case "application/rtf" -> "rtf";
            case "video/mp4" -> "mp4";
            case "video/webm" -> "webm";
            case "video/quicktime" -> "mov";
            default -> null;
        };
    }

    public apiresponse<fileresponse> getFile(UUID fileId, UUID userId, HttpServletRequest request) {
        if (!isStorageConfigured()) {
            return apiresponse.error("File storage is not configured");
        }

        var fileOpt = mediaFileRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return apiresponse.error("File not found");
        }

        var mediaFile = fileOpt.get();
        if (mediaFile.getDeletedAt() != null) {
            return apiresponse.error("File not found");
        }

        if (!canAccessFile(mediaFile, userId)) {
            return apiresponse.error("Access denied");
        }
        if ("RESUME".equalsIgnoreCase(mediaFile.getRelatedEntityType())
                && !canAccessResume(mediaFile, userId)) {
            return apiresponse.error("Access denied");
        }

        auditService.log(userId, "FILE_ACCESS", "media_file", fileId,
                null, Map.of("accessType", "DOWNLOAD"), request);

        String url;
        if ("PUBLIC".equals(mediaFile.getFileCategory())) {
            url = buildFileUrl(mediaFile.getFileCategory(), mediaFile.getFilePath());
        } else {
            var signed = createSignedUrl(fileId, userId, 10, request);
            if (!signed.success() || signed.data() == null) return apiresponse.error(signed.message());
            url = signed.data().url();
        }

        String thumbUrl = null;
        if (mediaFile.getThumbPath() != null) {
            if ("PUBLIC".equals(mediaFile.getFileCategory())) {
                thumbUrl = buildFileUrl(mediaFile.getFileCategory(), mediaFile.getThumbPath());
            } else {
                var signedThumb = createSignedThumbnailUrl(fileId, userId, 10, request);
                if (signedThumb.success() && signedThumb.data() != null) thumbUrl = signedThumb.data().url();
            }
        }
        return apiresponse.ok(new fileresponse(
                mediaFile.getId(), mediaFile.getOriginalFilename(), mediaFile.getMimeType(),
                mediaFile.getFileSize(), url, thumbUrl, mediaFile.getWidth(), mediaFile.getHeight()));
    }

    public apiresponse<signedurlresponse> createSignedUrl(UUID fileId, UUID userId, int expiryMinutes, HttpServletRequest request) {
        if (!isStorageConfigured()) {
            return apiresponse.error("File storage is not configured");
        }

        var fileOpt = mediaFileRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return apiresponse.error("File not found");
        }

        var mediaFile = fileOpt.get();
        if (mediaFile.getDeletedAt() != null) {
            return apiresponse.error("File not found");
        }

        if (!canAccessFile(mediaFile, userId)
                || ("RESUME".equalsIgnoreCase(mediaFile.getRelatedEntityType()) && !canAccessResume(mediaFile, userId))) {
            auditService.log(userId, "FILE_ACCESS_DENIED", "media_file", fileId,
                    null, Map.of(), request);
            return apiresponse.error("Access denied");
        }

        if ("PUBLIC".equals(mediaFile.getFileCategory())) {
            String url = buildFileUrl(mediaFile.getFileCategory(), mediaFile.getFilePath());
            return apiresponse.ok(new signedurlresponse(url, null, Instant.now().plusSeconds(3600).toEpochMilli()));
        }

        if (properties.getFileUrlSecret() == null || properties.getFileUrlSecret().length() < 32) {
            return apiresponse.error("Private file links are not configured");
        }
        int safeExpiryMinutes = Math.max(5, Math.min(expiryMinutes, 10));
        long expirySeconds = safeExpiryMinutes * 60L;
        long expiresAt = Instant.now().plusSeconds(expirySeconds).toEpochMilli();
        String token = fileId + "." + expiresAt + "." + signToken(fileId.toString() + "." + expiresAt);

        String signedUrl = "/om/v1/files/download/" + token;

        auditService.log(userId, "FILE_SIGNED_URL", "media_file", fileId,
                null, Map.of("expiryMinutes", expiryMinutes), request);

        return apiresponse.ok(new signedurlresponse(signedUrl, token, expiresAt));
    }

    public apiresponse<signedurlresponse> createSignedThumbnailUrl(UUID fileId, UUID userId, int expiryMinutes, HttpServletRequest request) {
        if (!isPrivateStorageConfigured()) return apiresponse.error("Private file links are not configured");
        var file = mediaFileRepository.findById(fileId).orElse(null);
        if (file == null || file.getDeletedAt() != null || file.getThumbPath() == null) return apiresponse.error("File not found");
        if (!canAccessFile(file, userId)) return apiresponse.error("Access denied");
        int safeExpiryMinutes = Math.max(5, Math.min(expiryMinutes, 10));
        long expiresAt = Instant.now().plusSeconds(safeExpiryMinutes * 60L).toEpochMilli();
        String payload = fileId + "." + expiresAt + ".thumb";
        String token = payload + "." + signToken(payload);
        return apiresponse.ok(new signedurlresponse("/om/v1/files/download/" + token, token, expiresAt));
    }

    public apiresponse<Void> downloadFile(String token, HttpServletRequest request, jakarta.servlet.http.HttpServletResponse response) {
        if (!isStorageConfigured() || properties.getFileUrlSecret() == null || properties.getFileUrlSecret().length() < 32) {
            return apiresponse.error("File storage is not configured");
        }

        String[] parts = token.split("\\.");
        if (parts.length != 3 && parts.length != 4) return apiresponse.error("Invalid token");

        UUID fileId;
        long expiresAt;
        String signature;
        boolean thumbnail = parts.length == 4 && "thumb".equals(parts[2]);
        if (parts.length == 4 && !thumbnail) return apiresponse.error("Invalid token");
        String payload = parts[0] + "." + parts[1] + (thumbnail ? ".thumb" : "");

        try {
            fileId = UUID.fromString(parts[0]);
            expiresAt = Long.parseLong(parts[1]);
            signature = parts[parts.length - 1];
        } catch (Exception e) {
            return apiresponse.error("Invalid token");
        }

        String expectedSignature = signToken(payload);
        if (!MessageDigest.isEqual(signature.getBytes(java.nio.charset.StandardCharsets.UTF_8), expectedSignature.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            return apiresponse.error("Invalid token");
        }

        long now = Instant.now().toEpochMilli();
        if (now > expiresAt || expiresAt - now > 10 * 60 * 1000L) {
            return apiresponse.error("Invalid or expired link");
        }

        var fileOpt = mediaFileRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return apiresponse.error("File not found");
        }

        var mediaFile = fileOpt.get();
        if (mediaFile.getDeletedAt() != null || !"PRIVATE".equals(mediaFile.getFileCategory())) {
            return apiresponse.error("File not found");
        }

        Path filePath = safeStoredPath(mediaFile, thumbnail);
        if (filePath == null || !Files.isRegularFile(filePath)) {
            return apiresponse.error("File not found");
        }

        String safeName = mediaFile.getOriginalFilename() == null ? "download" : mediaFile.getOriginalFilename().replaceAll("[^A-Za-z0-9._ -]", "_");
        if (safeName.length() > 120) safeName = safeName.substring(0, 120);
        String responseMimeType = thumbnail
                ? (mediaFile.getThumbPath().toLowerCase(Locale.ROOT).endsWith(".png") ? "image/png" : "image/jpeg")
                : mediaFile.getMimeType();
        response.setContentType(responseMimeType);
        response.setHeader("Content-Disposition", "inline; filename=\"" + safeName + "\"");
        response.setHeader("Cache-Control", "private, no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Accept-Ranges", "bytes");

        String rangeHeader = request.getHeader("Range");
        if (rangeHeader != null) {
            try {
                serveRange(filePath, rangeHeader, response);
            } catch (IOException e) {
                return apiresponse.error("Failed to serve file");
            }
        } else {
            try {
                response.setContentLengthLong(Files.size(filePath));
                Files.copy(filePath, response.getOutputStream());
            } catch (IOException e) {
                return apiresponse.error("Failed to serve file");
            }
        }

        auditService.log(null, "FILE_DOWNLOAD", "media_file", fileId,
                null, Map.of(), request);

        return apiresponse.ok(null);
    }

    @Transactional
    public apiresponse<Void> deleteFile(UUID fileId, UUID userId, HttpServletRequest request) {
        if (!isStorageConfigured()) return apiresponse.error("File storage is not configured");
        var file = mediaFileRepository.findById(fileId).orElse(null);
        if (file == null || file.getDeletedAt() != null) return apiresponse.error("File not found");
        if (userId == null || !userId.equals(file.getUploadedBy())) return apiresponse.error("Access denied");
        try {
            Path fullPath = safeStoredPath(file);
            if (fullPath != null) Files.deleteIfExists(fullPath);
            if (file.getThumbPath() != null) {
                Path thumb = safeRelativePath("PUBLIC".equals(file.getFileCategory()) ? getPublicDir() : getPrivateDir(), file.getThumbPath());
                if (thumb != null) Files.deleteIfExists(thumb);
            }
            mediaFileRepository.delete(file);
            auditService.log(userId, "FILE_DELETE", "media_file", fileId, null, Map.of(), request);
            return apiresponse.ok(null, "File deleted");
        } catch (IOException e) {
            return apiresponse.error("Failed to delete file");
        }
    }

    private Path safeStoredPath(mediafile file) {
        return safeStoredPath(file, false);
    }

    private Path safeStoredPath(mediafile file, boolean thumbnail) {
        Path base = "PUBLIC".equals(file.getFileCategory()) ? getPublicDir() : getPrivateDir();
        String relativePath = thumbnail ? file.getThumbPath() : file.getFilePath();
        return safeRelativePath(base, relativePath);
    }

    private Path safeRelativePath(Path base, String relative) {
        if (relative == null || relative.isBlank()) return null;
        Path normalizedBase = base.toAbsolutePath().normalize();
        Path resolved = normalizedBase.resolve(relative).normalize();
        return resolved.startsWith(normalizedBase) ? resolved : null;
    }

    private void serveRange(Path filePath, String rangeHeader, jakarta.servlet.http.HttpServletResponse response) throws IOException {
        long fileSize = Files.size(filePath);
        if (!rangeHeader.startsWith("bytes=") || rangeHeader.contains(",")) {
            response.setStatus(416);
            response.setHeader("Content-Range", "bytes */" + fileSize);
            return;
        }
        String[] parts = rangeHeader.substring(6).split("-", -1);
        if (parts.length != 2) {
            response.setStatus(416);
            response.setHeader("Content-Range", "bytes */" + fileSize);
            return;
        }
        long start;
        long end;
        try {
            if (parts[0].isEmpty()) {
                long suffix = Long.parseLong(parts[1]);
                start = Math.max(0, fileSize - suffix);
                end = fileSize - 1;
            } else {
                start = Long.parseLong(parts[0]);
                end = parts[1].isEmpty() ? fileSize - 1 : Long.parseLong(parts[1]);
            }
        } catch (NumberFormatException ex) {
            response.setStatus(416);
            response.setHeader("Content-Range", "bytes */" + fileSize);
            return;
        }
        if (start < 0 || start >= fileSize || end < start) {
            response.setStatus(416);
            response.setHeader("Content-Range", "bytes */" + fileSize);
            return;
        }
        end = Math.min(end, fileSize - 1);
        long contentLength = end - start + 1;
        response.setStatus(206);
        response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + fileSize);
        response.setContentLengthLong(contentLength);
        try (var channel = java.nio.channels.FileChannel.open(filePath, StandardOpenOption.READ)) {
            channel.position(start);
            var output = response.getOutputStream();
            var buffer = java.nio.ByteBuffer.allocate(8192);
            long remaining = contentLength;
            while (remaining > 0) {
                buffer.clear();
                buffer.limit((int) Math.min(buffer.capacity(), remaining));
                int read = channel.read(buffer);
                if (read < 0) break;
                output.write(buffer.array(), 0, read);
                remaining -= read;
            }
        }
    }

    private boolean canAccessResume(mediafile mediaFile, UUID userId) {
        if (userId == null) return false;
        if (userId.equals(mediaFile.getUploadedBy())) return true;
        var application = applicationRepository.findByResumeFileId(mediaFile.getId()).orElse(null);
        if (application == null) return false;
        var job = jobRepository.findById(application.getJobId()).orElse(null);
        if (job == null) return false;
        return companyMemberRepository.findByCompanyIdAndUserId(job.getCompanyId(), userId)
                .filter(member -> "ACTIVE".equals(member.getStatus()))
                .filter(member -> "ADMIN".equals(member.getMemberRole()) || "RECRUITER".equals(member.getMemberRole()))
                .isPresent();
    }

    private boolean canAccessFile(mediafile mediaFile, UUID userId) {
        if ("PUBLIC".equals(mediaFile.getFileCategory())) return true;
        if (mediaFile.getUploadedBy() == null) return false;
        UUID ownerId = mediaFile.getUploadedBy();
        if (userId != null && ownerId.equals(userId)) return true;

        String relatedType = mediaFile.getRelatedEntityType();
        UUID relatedId = mediaFile.getRelatedEntityId();
        if (userId == null) {
            if (!"POST".equalsIgnoreCase(relatedType) || relatedId == null) return false;
            var publicPost = postRepository.findByIdAndDeletedFalse(relatedId).orElse(null);
            return publicPost != null && "PUBLIC".equals(publicPost.getVisibility());
        }
        if (blockRepository.existsByBlockerIdAndBlockedId(userId, ownerId)
                || blockRepository.existsByBlockerIdAndBlockedId(ownerId, userId)) return false;

        if (relatedType == null || relatedId == null) return false;

        if ("COMPANY".equalsIgnoreCase(relatedType)) {
            return companyMemberRepository.findByCompanyIdAndUserId(relatedId, userId)
                    .filter(member -> "ACTIVE".equals(member.getStatus())).isPresent();
        }
        if ("CONVERSATION".equalsIgnoreCase(relatedType) || "MESSAGE".equalsIgnoreCase(relatedType)) {
            return participantRepository.findByConversationIdAndUserId(relatedId, userId)
                    .filter(participant -> participant.getLeftAt() == null).isPresent();
        }
        if ("RESUME".equalsIgnoreCase(relatedType)) {
            return canAccessResume(mediaFile, userId);
        }
        if ("POST".equalsIgnoreCase(relatedType)) {
            var post = postRepository.findByIdAndDeletedFalse(relatedId).orElse(null);
            if (post == null
                    || blockRepository.existsByBlockerIdAndBlockedId(userId, post.getAuthorId())
                    || blockRepository.existsByBlockerIdAndBlockedId(post.getAuthorId(), userId)) return false;
            if ("PUBLIC".equals(post.getVisibility())) return true;
            if (!"CONNECTIONS".equals(post.getVisibility())) return false;
            return connectionRepository.findByRequesterIdAndAddresseeIdAndStatus(userId, post.getAuthorId(), "ACCEPTED").isPresent()
                    || connectionRepository.findByRequesterIdAndAddresseeIdAndStatus(post.getAuthorId(), userId, "ACCEPTED").isPresent();
        }
        return false;
    }

    private void checkDiskSpace(long requiredBytes) throws IOException {
        var store = Files.getFileStore(getStorageRoot());
        long usableSpace = store.getUsableSpace();
        long totalSpace = store.getTotalSpace();
        long minimumFreeSpace = Math.max(requiredBytes * 2, (long) (totalSpace * 0.15));
        if (usableSpace < minimumFreeSpace) throw new IOException("Insufficient disk space");
    }

    private String getExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return dotIndex > 0 ? filename.substring(dotIndex + 1) : "";
    }

    private String getTypeCategory(String mimeType) {
        if (mimeType.startsWith("image/")) return "image";
        if (mimeType.startsWith("video/")) return "video";
        if ("application/pdf".equals(mimeType)) return "pdf";
        return "document";
    }

    private String buildFileUrl(String category, String relativePath) {
        if ("PUBLIC".equals(category)) {
            String baseUrl = properties.getPublicFilesBaseUrl();
            String prefix = baseUrl == null || baseUrl.isBlank() ? "" : baseUrl.replaceAll("/+$", "");
            return prefix + "/files/public/" + relativePath.replace("\\", "/");
        }
        throw new IllegalArgumentException("Private file URLs must be signed");
    }

    private String signToken(String data) {
        try {
            var mac = javax.crypto.Mac.getInstance("HmacSHA256");
            var key = new javax.crypto.spec.SecretKeySpec(
                    properties.getFileUrlSecret().getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(key);
            byte[] hash = mac.doFinal(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign token", e);
        }
    }

    @Scheduled(cron = "0 0 3 * * *")
    public void cleanupOrphanedFiles() {
        if (!isStorageConfigured()) return;
        try {
            Files.createDirectories(getStorageRoot().resolve("tmp"));
            var cutoff = Instant.now().minusSeconds(7L * 86400);
            for (mediafile deletedFile : mediaFileRepository.findDeletedBefore(cutoff)) {
                Path deletedPath = safeStoredPath(deletedFile);
                if (deletedPath != null) Files.deleteIfExists(deletedPath);
                if (deletedFile.getThumbPath() != null) {
                    Path deletedBase = "PUBLIC".equals(deletedFile.getFileCategory()) ? getPublicDir() : getPrivateDir();
                    Path deletedThumb = safeRelativePath(deletedBase, deletedFile.getThumbPath());
                    if (deletedThumb != null) Files.deleteIfExists(deletedThumb);
                }
                mediaFileRepository.delete(deletedFile);
            }
            var referenced = new HashSet<Path>();
            for (mediafile file : mediaFileRepository.findAll()) {
                if (file.getDeletedAt() != null) continue;
                Path stored = safeStoredPath(file);
                if (stored != null) referenced.add(stored.toAbsolutePath().normalize());
                if (file.getThumbPath() != null) {
                    Path base = "PUBLIC".equals(file.getFileCategory()) ? getPublicDir() : getPrivateDir();
                    Path thumb = safeRelativePath(base, file.getThumbPath());
                    if (thumb != null) referenced.add(thumb.toAbsolutePath().normalize());
                }
            }
            for (Path directory : List.of(getPublicDir(), getPrivateDir())) {
                if (!Files.exists(directory)) continue;
                try (var paths = Files.walk(directory)) {
                    paths.filter(Files::isRegularFile).forEach(path -> {
                        try {
                            boolean oldEnough = Files.getLastModifiedTime(path).toInstant().isBefore(Instant.now().minusSeconds(86400));
                            if (oldEnough && !referenced.contains(path.toAbsolutePath().normalize())) Files.deleteIfExists(path);
                        } catch (IOException ignored) { }
                    });
                }
            }
            Path tempDirectory = getStorageRoot().resolve("tmp");
            try (var paths = Files.list(tempDirectory)) {
                paths.filter(Files::isRegularFile).forEach(path -> {
                    try {
                        if (Files.getLastModifiedTime(path).toInstant().isBefore(Instant.now().minusSeconds(86400))) {
                            Files.deleteIfExists(path);
                        }
                    } catch (IOException ignored) { }
                });
            }
        } catch (IOException ignored) {
        }
    }

    public record uploadresponse(
            UUID id,
            String originalFilename,
            String mimeType,
            long fileSize,
            String url,
            String thumbUrl,
            Integer width,
            Integer height
    ) {}

    public record fileresponse(
            UUID id,
            String originalFilename,
            String mimeType,
            long fileSize,
            String url,
            String thumbUrl,
            Integer width,
            Integer height
    ) {}

    public record signedurlresponse(
            String url,
            String token,
            long expiresAt
    ) {}
}