package com.example.intern_service.service;

import com.example.intern_service.dto.AdminFlyerResponse;
import com.example.intern_service.model.Flyer;
import com.example.intern_service.model.Notice;
import com.example.intern_service.repository.FlyerRepository;
import com.example.intern_service.repository.NoticeRepository;
import com.mongodb.client.gridfs.model.GridFSFile;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

@Service
public class FlyerService {
    private static final String PDF = "application/pdf";
    private static final String JPEG = "image/jpeg";
    private static final String PNG = "image/png";

    private final FlyerRepository flyers;
    private final NoticeRepository notices;
    private final GridFsTemplate gridFsTemplate;
    private final DataSize maxFileSize;

    public FlyerService(
            FlyerRepository flyers,
            NoticeRepository notices,
            GridFsTemplate gridFsTemplate,
            @Value("${intern-service.flyer.max-file-size:10MB}") DataSize maxFileSize) {
        this.flyers = flyers;
        this.notices = notices;
        this.gridFsTemplate = gridFsTemplate;
        this.maxFileSize = maxFileSize;
    }

    public Flyer getMetadata(String noticeId) {
        return flyers.findByNoticeId(noticeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flyer not found."));
    }

    public AdminFlyerResponse getAdminFlyer(String noticeId) {
        requireNotice(noticeId);
        return toAdminResponse(noticeId, getMetadata(noticeId));
    }

    public AdminFlyerResponse uploadToDraft(String noticeId, MultipartFile file, String uploader) {
        requireDraft(noticeId);
        if (flyers.findByNoticeId(noticeId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A flyer already exists; replace it instead.");
        }

        StoredUpload stored = storeValidated(file, noticeId, uploader);
        try {
            return toAdminResponse(noticeId, flyers.save(stored.metadata()));
        } catch (DataAccessException exception) {
            cleanupStoredFile(stored.metadata(), exception);
            throw storageFailure("Flyer metadata could not be saved.", exception);
        }
    }

    public AdminFlyerResponse replaceDraftFlyer(String noticeId, MultipartFile file, String uploader) {
        requireDraft(noticeId);
        Flyer previous = getMetadata(noticeId);
        StoredUpload stored = storeValidated(file, noticeId, uploader);
        Flyer replacement = stored.metadata();
        replacement.setId(previous.getId());

        try {
            flyers.save(replacement);
        } catch (DataAccessException exception) {
            cleanupStoredFile(replacement, exception);
            throw storageFailure("Flyer metadata could not be replaced.", exception);
        }

        try {
            deleteStoredFile(previous);
        } catch (DataAccessException exception) {
            try {
                flyers.save(previous);
            } catch (DataAccessException rollbackException) {
                exception.addSuppressed(rollbackException);
            }
            cleanupStoredFile(replacement, exception);
            throw storageFailure("Flyer replacement failed; the previous flyer was restored where possible.", exception);
        }

        return toAdminResponse(noticeId, replacement);
    }

    public void deleteDraftFlyer(String noticeId) {
        requireDraft(noticeId);
        Flyer flyer = getMetadata(noticeId);
        flyers.delete(flyer);
        try {
            deleteStoredFile(flyer);
        } catch (DataAccessException exception) {
            try {
                flyers.save(flyer);
            } catch (DataAccessException rollbackException) {
                exception.addSuppressed(rollbackException);
            }
            throw storageFailure("Flyer deletion failed; metadata was restored where possible.", exception);
        }
    }

    /** Cheap check (no GridFS query) used when listing many notices. */
    public boolean hasValidMetadata(Flyer flyer) {
        return flyer != null && isSupportedContentType(flyer.getContentType())
                && flyer.getSize() > 0 && flyer.getSize() <= maxFileSize.toBytes();
    }

    public boolean isAvailable(Flyer flyer) {
        if (flyer == null || !isSupportedContentType(flyer.getContentType())
                || flyer.getSize() <= 0 || flyer.getSize() > maxFileSize.toBytes()) {
            return false;
        }
        GridFSFile file = findStoredFile(flyer);
        return isValidStoredFile(flyer, file);
    }

    public FlyerFile openFile(String noticeId) throws IOException {
        Flyer flyer = getMetadata(noticeId);
        GridFSFile file = findStoredFile(flyer);
        if (!isValidStoredFile(flyer, file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Flyer file is not available.");
        }

        GridFsResource resource = gridFsTemplate.getResource(file);
        return new FlyerFile(resource.getInputStream(), flyer.getContentType(),
                file.getLength(), safeDownloadName(flyer));
    }

    private Notice requireDraft(String noticeId) {
        Notice notice = requireNotice(noticeId);
        if (!"DRAFT".equals(notice.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Flyers can only be changed on draft notices.");
        }
        return notice;
    }

    private Notice requireNotice(String noticeId) {
        return notices.findById(noticeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Internship notice not found."));
    }

    private StoredUpload storeValidated(MultipartFile file, String noticeId, String uploader) {
        ValidatedUpload upload = validate(file);
        String extension = extensionFor(upload.contentType());
        String storedFileName = UUID.randomUUID() + extension;
        ObjectId fileId;
        try {
            fileId = gridFsTemplate.store(
                    new ByteArrayInputStream(upload.bytes()), storedFileName, upload.contentType());
        } catch (DataAccessException exception) {
            throw storageFailure("Flyer could not be stored.", exception);
        }

        Flyer metadata = new Flyer();
        metadata.setNoticeId(noticeId);
        metadata.setFileName(storedFileName);
        metadata.setFileId(fileId.toHexString());
        metadata.setOriginalFileName(upload.originalFileName());
        metadata.setContentType(upload.contentType());
        metadata.setSize(upload.bytes().length);
        metadata.setUploadedAt(Instant.now());
        metadata.setUploadedBy(StringUtils.hasText(uploader) ? uploader : "Staff");
        return new StoredUpload(metadata);
    }

    private ValidatedUpload validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a non-empty flyer file.");
        }
        if (file.getSize() > maxFileSize.toBytes()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Flyer exceeds the configured file-size limit.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded flyer could not be read.", exception);
        }
        if (bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a non-empty flyer file.");
        }
        if (bytes.length > maxFileSize.toBytes()) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Flyer exceeds the configured file-size limit.");
        }

        String contentType = sniffContentType(bytes);
        if (contentType == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Only PDF, JPEG, and PNG flyers are supported.");
        }
        String originalFileName = safeOriginalFileName(file.getOriginalFilename(), contentType);
        return new ValidatedUpload(bytes, contentType, originalFileName);
    }

    private boolean hasMatchingSignature(Flyer flyer, GridFSFile file) {
        try (InputStream input = gridFsTemplate.getResource(file).getInputStream()) {
            byte[] prefix = input.readNBytes(8);
            return flyer.getContentType().equals(sniffContentType(prefix));
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Flyer storage could not be verified.", exception);
        }
    }

    private boolean isValidStoredFile(Flyer flyer, GridFSFile file) {
        return file != null
                && file.getLength() == flyer.getSize()
                && file.getLength() > 0
                && file.getLength() <= maxFileSize.toBytes()
                && hasMatchingSignature(flyer, file);
    }

    private GridFSFile findStoredFile(Flyer flyer) {
        if (StringUtils.hasText(flyer.getFileId())) {
            try {
                return gridFsTemplate.findOne(
                        Query.query(Criteria.where("_id").is(new ObjectId(flyer.getFileId()))));
            } catch (IllegalArgumentException exception) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR, "Stored flyer reference is invalid.", exception);
            }
        }
        if (!StringUtils.hasText(flyer.getFileName())) {
            return null;
        }
        return gridFsTemplate.findOne(
                Query.query(Criteria.where("filename").is(flyer.getFileName())));
    }

    private void deleteStoredFile(Flyer flyer) {
        if (StringUtils.hasText(flyer.getFileId())) {
            try {
                ObjectId fileId = new ObjectId(flyer.getFileId());
                gridFsTemplate.delete(Query.query(Criteria.where("_id").is(fileId)));
                return;
            } catch (IllegalArgumentException exception) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR, "Stored flyer reference is invalid.", exception);
            }
        }
        GridFSFile storedFile = findStoredFile(flyer);
        if (storedFile != null) {
            gridFsTemplate.delete(Query.query(Criteria.where("_id").is(storedFile.getObjectId())));
        }
    }

    private void cleanupStoredFile(Flyer flyer, DataAccessException failure) {
        try {
            deleteStoredFile(flyer);
        } catch (DataAccessException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private AdminFlyerResponse toAdminResponse(String noticeId, Flyer flyer) {
        String encodedNoticeId = UriUtils.encodePathSegment(noticeId, StandardCharsets.UTF_8);
        return new AdminFlyerResponse(
                noticeId,
                safeDownloadName(flyer),
                flyer.getContentType(),
                flyer.getSize(),
                flyer.getUploadedAt(),
                flyer.getUploadedBy(),
                "/api/admin/notices/" + encodedNoticeId + "/flyer/content",
                "/api/admin/notices/" + encodedNoticeId + "/flyer/download");
    }

    private String safeDownloadName(Flyer flyer) {
        String fileName = StringUtils.hasText(flyer.getOriginalFileName())
                ? flyer.getOriginalFileName()
                : flyer.getFileName();
        return isSupportedContentType(flyer.getContentType())
                ? safeOriginalFileName(fileName, flyer.getContentType())
                : sanitizeFileName(fileName);
    }

    private String safeOriginalFileName(String fileName, String contentType) {
        String candidate = sanitizeFileName(fileName);
        int extensionStart = candidate.lastIndexOf('.');
        if (extensionStart > 0) {
            candidate = candidate.substring(0, extensionStart);
        }
        return candidate + extensionFor(contentType);
    }

    private String sanitizeFileName(String fileName) {
        String candidate = StringUtils.hasText(fileName) ? fileName.replace('\\', '/') : "";
        candidate = candidate.substring(candidate.lastIndexOf('/') + 1)
                .replaceAll("[\\p{Cntrl}]", "")
                .trim();
        if (!StringUtils.hasText(candidate) || ".".equals(candidate) || "..".equals(candidate)) {
            return "flyer";
        }
        return candidate;
    }

    private String extensionFor(String contentType) {
        return switch (contentType) {
            case PDF -> ".pdf";
            case JPEG -> ".jpg";
            case PNG -> ".png";
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Only PDF, JPEG, and PNG flyers are supported.");
        };
    }

    private String sniffContentType(byte[] bytes) {
        if (bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P'
                && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-') {
            return PDF;
        }
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff) {
            return JPEG;
        }
        if (bytes.length >= 8 && (bytes[0] & 0xff) == 0x89
                && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && (bytes[4] & 0xff) == 0x0d && (bytes[5] & 0xff) == 0x0a
                && (bytes[6] & 0xff) == 0x1a && (bytes[7] & 0xff) == 0x0a) {
            return PNG;
        }
        return null;
    }

    private boolean isSupportedContentType(String contentType) {
        return PDF.equals(contentType) || JPEG.equals(contentType) || PNG.equals(contentType);
    }

    private ResponseStatusException storageFailure(String message, DataAccessException exception) {
        String details = exception.getSuppressed().length == 0
                ? message
                : message + " Storage cleanup or rollback also failed; contact support.";
        return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, details, exception);
    }

    public record FlyerFile(InputStream inputStream, String contentType, long size, String fileName) {}

    private record ValidatedUpload(byte[] bytes, String contentType, String originalFileName) {}

    private record StoredUpload(Flyer metadata) {}
}
