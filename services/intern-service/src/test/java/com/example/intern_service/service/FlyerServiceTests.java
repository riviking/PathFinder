package com.example.intern_service.service;

import com.example.intern_service.model.Flyer;
import com.example.intern_service.model.Notice;
import com.example.intern_service.repository.FlyerRepository;
import com.example.intern_service.repository.NoticeRepository;
import com.mongodb.client.gridfs.model.GridFSFile;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlyerServiceTests {
    private static final byte[] PDF_BYTES = "%PDF-1.7\nvalid flyer".getBytes();

    @Mock
    private FlyerRepository flyers;

    @Mock
    private NoticeRepository notices;

    @Mock
    private GridFsTemplate gridFsTemplate;

    private FlyerService flyerService;

    @BeforeEach
    void setUp() {
        flyerService = new FlyerService(
                flyers, notices, gridFsTemplate, DataSize.ofMegabytes(10));
    }

    @Test
    void uploadStoresPdfByGridFsIdAndSanitizesDisplayFilename() {
        ObjectId storedFileId = ObjectId.get();
        when(notices.findById("draft-id")).thenReturn(Optional.of(draftNotice()));
        when(gridFsTemplate.store(any(InputStream.class), anyString(), eq("application/pdf")))
                .thenReturn(storedFileId);
        when(flyers.save(any(Flyer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = flyerService.uploadToDraft(
                "draft-id",
                new MockMultipartFile("file", "../Internship flyer.pdf", "image/png", PDF_BYTES),
                "Admin User");

        ArgumentCaptor<Flyer> metadata = ArgumentCaptor.forClass(Flyer.class);
        verify(flyers).save(metadata.capture());
        assertEquals("application/pdf", metadata.getValue().getContentType());
        assertEquals(PDF_BYTES.length, metadata.getValue().getSize());
        assertEquals(storedFileId.toHexString(), metadata.getValue().getFileId());
        assertEquals("Internship flyer.pdf", metadata.getValue().getOriginalFileName());
        assertEquals("Admin User", metadata.getValue().getUploadedBy());
        assertNotNull(metadata.getValue().getUploadedAt());
        assertEquals("draft-id", result.noticeId());
        assertEquals("Internship flyer.pdf", result.fileName());
        assertEquals("/api/admin/notices/draft-id/flyer/content", result.previewUrl());
    }

    @Test
    void uploadRejectsUnsupportedSignatureEvenWhenExtensionAndMimeClaimPdf() {
        when(notices.findById("draft-id")).thenReturn(Optional.of(draftNotice()));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> flyerService.uploadToDraft(
                        "draft-id",
                        new MockMultipartFile("file", "flyer.pdf", "application/pdf", "not a pdf".getBytes()),
                        "Admin"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(gridFsTemplate, never()).store(any(InputStream.class), anyString(), anyString());
    }

    @Test
    void uploadAcceptsJpegAndPngSignatures() {
        ObjectId jpegId = ObjectId.get();
        ObjectId pngId = ObjectId.get();
        when(notices.findById("draft-id")).thenReturn(Optional.of(draftNotice()));
        when(gridFsTemplate.store(any(InputStream.class), anyString(), anyString()))
                .thenReturn(jpegId, pngId);
        when(flyers.save(any(Flyer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var jpeg = flyerService.uploadToDraft(
                "draft-id",
                new MockMultipartFile("file", "flyer.jpg", "application/octet-stream",
                        new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff}),
                "Admin");
        var png = flyerService.uploadToDraft(
                "draft-id",
                new MockMultipartFile("file", "flyer.png", "application/octet-stream",
                        new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a}),
                "Admin");

        assertEquals("image/jpeg", jpeg.contentType());
        assertEquals("image/png", png.contentType());
        verify(flyers, org.mockito.Mockito.times(2)).save(any(Flyer.class));
    }

    @Test
    void uploadRejectsEmptyAndOversizedFiles() {
        when(notices.findById("draft-id")).thenReturn(Optional.of(draftNotice()));
        ResponseStatusException emptyError = assertThrows(
                ResponseStatusException.class,
                () -> flyerService.uploadToDraft(
                        "draft-id", new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]), "Admin"));
        assertEquals(HttpStatus.BAD_REQUEST, emptyError.getStatusCode());

        flyerService = new FlyerService(
                flyers, notices, gridFsTemplate, DataSize.ofBytes(PDF_BYTES.length - 1));
        ResponseStatusException sizeError = assertThrows(
                ResponseStatusException.class,
                () -> flyerService.uploadToDraft(
                        "draft-id", new MockMultipartFile("file", "flyer.pdf", "application/pdf", PDF_BYTES), "Admin"));

        assertEquals(HttpStatus.CONTENT_TOO_LARGE, sizeError.getStatusCode());
        verify(gridFsTemplate, never()).store(any(InputStream.class), anyString(), anyString());
    }

    @Test
    void uploadRejectsMissingOrPublishedNotice() {
        when(notices.findById("missing-id")).thenReturn(Optional.empty());
        when(notices.findById("published-id")).thenReturn(Optional.of(publishedNotice()));

        ResponseStatusException missing = assertThrows(
                ResponseStatusException.class,
                () -> flyerService.uploadToDraft("missing-id", pdfFile(), "Admin"));
        ResponseStatusException published = assertThrows(
                ResponseStatusException.class,
                () -> flyerService.uploadToDraft("published-id", pdfFile(), "Admin"));

        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
        assertEquals(HttpStatus.CONFLICT, published.getStatusCode());
        verify(gridFsTemplate, never()).store(any(InputStream.class), anyString(), anyString());
    }

    @Test
    void metadataSaveFailureCleansUpTheNewGridFsFile() {
        ObjectId storedFileId = ObjectId.get();
        when(notices.findById("draft-id")).thenReturn(Optional.of(draftNotice()));
        when(gridFsTemplate.store(any(InputStream.class), anyString(), anyString())).thenReturn(storedFileId);
        when(flyers.save(any(Flyer.class))).thenThrow(new DuplicateKeyException("metadata insert failed"));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> flyerService.uploadToDraft("draft-id", pdfFile(), "Admin"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, error.getStatusCode());
        verify(gridFsTemplate).delete(any(Query.class));
    }

    @Test
    void failedReplacementKeepsExistingFlyerAndCleansUpNewFile() {
        Flyer previous = existingFlyer("old-file-id");
        ObjectId newFileId = ObjectId.get();
        when(notices.findById("draft-id")).thenReturn(Optional.of(draftNotice()));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.of(previous));
        when(gridFsTemplate.store(any(InputStream.class), anyString(), anyString())).thenReturn(newFileId);
        when(flyers.save(any(Flyer.class))).thenThrow(new DuplicateKeyException("metadata update failed"));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> flyerService.replaceDraftFlyer("draft-id", pdfFile(), "Admin"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, error.getStatusCode());
        verify(flyers, never()).delete(any(Flyer.class));
        verify(gridFsTemplate).delete(any(Query.class));
    }

    @Test
    void successfulReplacementKeepsMetadataIdAndDeletesPreviousGridFsFile() {
        Flyer previous = existingFlyer(ObjectId.get().toHexString());
        ObjectId newFileId = ObjectId.get();
        when(notices.findById("draft-id")).thenReturn(Optional.of(draftNotice()));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.of(previous));
        when(gridFsTemplate.store(any(InputStream.class), anyString(), anyString())).thenReturn(newFileId);
        when(flyers.save(any(Flyer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = flyerService.replaceDraftFlyer("draft-id", pdfFile(), "Other Admin");

        ArgumentCaptor<Flyer> metadata = ArgumentCaptor.forClass(Flyer.class);
        verify(flyers).save(metadata.capture());
        assertEquals(previous.getId(), metadata.getValue().getId());
        assertEquals(newFileId.toHexString(), metadata.getValue().getFileId());
        assertEquals("Other Admin", metadata.getValue().getUploadedBy());
        assertEquals("draft-id", result.noticeId());
        verify(gridFsTemplate).delete(any(Query.class));
    }

    @Test
    void deleteRemovesDraftFlyerMetadataAndGridFsDocument() {
        Flyer flyer = existingFlyer(ObjectId.get().toHexString());
        when(notices.findById("draft-id")).thenReturn(Optional.of(draftNotice()));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.of(flyer));

        flyerService.deleteDraftFlyer("draft-id");

        verify(flyers).delete(flyer);
        verify(gridFsTemplate).delete(any(Query.class));
    }

    @Test
    void publishedNoticeCanOpenAValidatedPdf() throws Exception {
        ObjectId fileId = ObjectId.get();
        Flyer flyer = existingFlyer(fileId.toHexString());
        flyer.setSize(PDF_BYTES.length);
        flyer.setContentType("application/pdf");
        GridFSFile storedFile = org.mockito.Mockito.mock(GridFSFile.class);
        GridFsResource resource = org.mockito.Mockito.mock(GridFsResource.class);
        when(flyers.findByNoticeId("notice-id")).thenReturn(Optional.of(flyer));
        when(gridFsTemplate.findOne(any(Query.class))).thenReturn(storedFile);
        when(storedFile.getLength()).thenReturn((long) PDF_BYTES.length);
        when(gridFsTemplate.getResource(storedFile)).thenReturn(resource);
        when(resource.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(PDF_BYTES));

        FlyerService.FlyerFile result = flyerService.openFile("notice-id");

        assertEquals("application/pdf", result.contentType());
        assertEquals(PDF_BYTES.length, result.size());
        assertEquals("original.pdf", result.fileName());
        assertEquals("%PDF-1.7", new String(result.inputStream().readNBytes(8)).trim());
    }

    @Test
    void missingGridFsFileReturnsNotFound() {
        Flyer flyer = existingFlyer(ObjectId.get().toHexString());
        when(flyers.findByNoticeId("notice-id")).thenReturn(Optional.of(flyer));
        when(gridFsTemplate.findOne(any(Query.class))).thenReturn(null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> flyerService.openFile("notice-id"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    private static MockMultipartFile pdfFile() {
        return new MockMultipartFile("file", "original.pdf", "application/pdf", PDF_BYTES);
    }

    private static Notice draftNotice() {
        Notice notice = new Notice();
        notice.setId("draft-id");
        notice.setStatus("DRAFT");
        return notice;
    }

    private static Notice publishedNotice() {
        Notice notice = draftNotice();
        notice.setStatus("PUBLISHED");
        return notice;
    }

    private static Flyer existingFlyer(String fileId) {
        Flyer flyer = new Flyer();
        flyer.setId("metadata-id");
        flyer.setNoticeId("draft-id");
        flyer.setFileId(fileId);
        flyer.setFileName("stored.pdf");
        flyer.setOriginalFileName("original.pdf");
        flyer.setContentType("application/pdf");
        flyer.setSize(PDF_BYTES.length);
        flyer.setUploadedAt(Instant.now());
        flyer.setUploadedBy("Admin");
        return flyer;
    }
}
