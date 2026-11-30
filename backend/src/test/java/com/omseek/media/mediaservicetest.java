package com.omseek.media;

import com.omseek.block.blockrepository;
import com.omseek.company.companymemberrepository;
import com.omseek.connection.connectionrepository;
import com.omseek.job.jobapplicationrepository;
import com.omseek.job.jobrepository;
import com.omseek.common.auditservice;
import com.omseek.config.omseekproperties;
import com.omseek.messaging.conversationparticipantrepository;
import com.omseek.post.postrepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

class mediaservicetest {
    @TempDir
    Path temporaryDirectory;

    private mediafilerepository mediaRepository;
    private blockrepository blockRepository;
    private companymemberrepository companyMemberRepository;
    private conversationparticipantrepository participantRepository;
    private postrepository postRepository;
    private omseekproperties properties;
    private mediaservice mediaService;
    private UUID ownerId;
    private UUID otherUserId;

    @BeforeEach
    void setUp() {
        mediaRepository = mock(mediafilerepository.class);
        blockRepository = mock(blockrepository.class);
        companyMemberRepository = mock(companymemberrepository.class);
        var connectionRepository = mock(connectionrepository.class);
        var applicationRepository = mock(jobapplicationrepository.class);
        var jobRepository = mock(jobrepository.class);
        participantRepository = mock(conversationparticipantrepository.class);
        postRepository = mock(postrepository.class);
        properties = new omseekproperties();
        properties.setStoragePath(temporaryDirectory.toString());
        properties.setFileUrlSecret(UUID.randomUUID() + UUID.randomUUID().toString());
        properties.setFrontendUrl("http://localhost:8082");
        mediaService = new mediaservice(mediaRepository, properties, mock(auditservice.class),
                blockRepository, companyMemberRepository, connectionRepository, participantRepository, postRepository,
                applicationRepository, jobRepository);
        ownerId = UUID.randomUUID();
        otherUserId = UUID.randomUUID();
    }

    @Test
    void rejectsPathTraversal() throws Exception {
        Method method = mediaservice.class.getDeclaredMethod("safeRelativePath", Path.class, String.class);
        method.setAccessible(true);
        Path result = (Path) method.invoke(mediaService, temporaryDirectory.resolve("private"), "../../outside.txt");
        assertNull(result);
    }

    @Test
    void rejectsWrongRealFileType() {
        var file = new MockMultipartFile("file", "photo.png", "image/png", "not an image".getBytes(StandardCharsets.UTF_8));
        var result = mediaService.upload(file, "PRIVATE", null, null, ownerId, new MockHttpServletRequest());
        assertFalse(result.success());
        assertTrue(result.message().contains("content"));
        verify(mediaRepository, never()).save(any());
    }

    @Test
    void rejectsExpiredSignedLink() throws Exception {
        var fileId = UUID.randomUUID();
        String expiry = Long.toString(Instant.now().minusSeconds(60).toEpochMilli());
        String payload = fileId + "." + expiry;
        String signature = sign(payload);
        var result = mediaService.downloadFile(payload + "." + signature,
                new MockHttpServletRequest(), new MockHttpServletResponse());
        assertFalse(result.success());
    }

    @Test
    void rejectsTamperedSignature() {
        var fileId = UUID.randomUUID();
        String expiry = Long.toString(Instant.now().plusSeconds(300).toEpochMilli());
        var result = mediaService.downloadFile(fileId + "." + expiry + ".not-a-valid-signature",
                new MockHttpServletRequest(), new MockHttpServletResponse());
        assertFalse(result.success());
    }

    @Test
    void deniesUserWithoutPermission() {
        var file = privateFile(UUID.randomUUID(), ownerId, "PRIVATE", null, null);
        when(mediaRepository.findById(file.getId())).thenReturn(Optional.of(file));
        when(blockRepository.existsByBlockerIdAndBlockedId(otherUserId, ownerId)).thenReturn(false);
        when(blockRepository.existsByBlockerIdAndBlockedId(ownerId, otherUserId)).thenReturn(false);
        var result = mediaService.createSignedUrl(file.getId(), otherUserId, 10, new MockHttpServletRequest());
        assertFalse(result.success());
        assertEquals("Access denied", result.message());
    }

    @Test
    void deniesBlockedUser() {
        UUID companyId = UUID.randomUUID();
        var file = privateFile(UUID.randomUUID(), ownerId, "PRIVATE", "COMPANY", companyId);
        when(mediaRepository.findById(file.getId())).thenReturn(Optional.of(file));
        when(blockRepository.existsByBlockerIdAndBlockedId(otherUserId, ownerId)).thenReturn(true);
        var result = mediaService.createSignedUrl(file.getId(), otherUserId, 10, new MockHttpServletRequest());
        assertFalse(result.success());
        verify(companyMemberRepository, never()).findByCompanyIdAndUserId(any(), any());
    }

    @Test
    void supportsByteRangeRequests() throws Exception {
        Files.createDirectories(temporaryDirectory.resolve("private/ab"));
        Path filePath = temporaryDirectory.resolve("private/ab/video.mp4");
        Files.write(filePath, "0123456789".getBytes(StandardCharsets.UTF_8));
        UUID fileId = UUID.randomUUID();
        var file = privateFile(fileId, ownerId, "PRIVATE", null, null);
        file.setFilePath("ab/video.mp4");
        file.setStoredFilename("video.mp4");
        file.setMimeType("video/mp4");
        file.setFileSize(10);
        when(mediaRepository.findById(fileId)).thenReturn(Optional.of(file));
        var signed = mediaService.createSignedUrl(fileId, ownerId, 10, new MockHttpServletRequest());
        assertTrue(signed.success());
        var request = new MockHttpServletRequest();
        request.addHeader("Range", "bytes=2-5");
        var response = new MockHttpServletResponse();
        mediaService.downloadFile(signed.data().token(), request, response);
        assertEquals(206, response.getStatus());
        assertEquals("2345", response.getContentAsString());
    }

    @Test
    void removesOrphanedFilesAndOldTemporaryFiles() throws Exception {
        Path publicDirectory = temporaryDirectory.resolve("public/aa");
        Path privateDirectory = temporaryDirectory.resolve("private");
        Path temporaryFiles = temporaryDirectory.resolve("tmp");
        Files.createDirectories(publicDirectory);
        Files.createDirectories(privateDirectory);
        Files.createDirectories(temporaryFiles);
        Path orphan = Files.writeString(publicDirectory.resolve("orphan.png"), "orphan");
        Path oldTemporary = Files.writeString(temporaryFiles.resolve("old.tmp"), "temporary");
        var oldTime = java.nio.file.attribute.FileTime.from(Instant.now().minusSeconds(90000));
        Files.setLastModifiedTime(orphan, oldTime);
        Files.setLastModifiedTime(oldTemporary, oldTime);
        when(mediaRepository.findDeletedBefore(any())).thenReturn(java.util.List.of());
        when(mediaRepository.findAll()).thenReturn(java.util.List.of());
        mediaService.cleanupOrphanedFiles();
        assertFalse(Files.exists(orphan));
        assertFalse(Files.exists(oldTemporary));
    }

    private mediafile privateFile(UUID id, UUID uploadedBy, String category, String relatedType, UUID relatedId) {
        var file = new mediafile();
        file.setId(id);
        file.setUploadedBy(uploadedBy);
        file.setFileCategory(category);
        file.setFilePath("ab/file.bin");
        file.setStoredFilename("file.bin");
        file.setOriginalFilename("file.bin");
        file.setMimeType("application/octet-stream");
        file.setFileSize(0);
        file.setRelatedEntityType(relatedType);
        file.setRelatedEntityId(relatedId);
        return file;
    }

    private String sign(String payload) throws Exception {
        Method method = mediaservice.class.getDeclaredMethod("signToken", String.class);
        method.setAccessible(true);
        return (String) method.invoke(mediaService, payload);
    }
}
