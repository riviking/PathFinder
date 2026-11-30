package com.example.intern_service.service;

import com.example.intern_service.model.Flyer;
import com.example.intern_service.repository.FlyerRepository;
import com.mongodb.client.gridfs.model.GridFSFile;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;

@Service
@RequiredArgsConstructor
public class FlyerService {
    private final FlyerRepository flyers;
    private final GridFsTemplate gridFsTemplate;

    public Flyer getMetadata(String noticeId) {
        return flyers.findByNoticeId(noticeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flyer not found."));
    }

    public FlyerImage openImage(String noticeId) throws IOException {
        Flyer flyer = getMetadata(noticeId);
        if (flyer.getFileName() == null || flyer.getFileName().isBlank()
                || flyer.getContentType() == null || !flyer.getContentType().startsWith("image/")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Flyer image is not available.");
        }

        GridFSFile file = gridFsTemplate.findOne(
                Query.query(Criteria.where("filename").is(flyer.getFileName())));
        if (file == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Flyer image is not stored in MongoDB.");
        }

        GridFsResource resource = gridFsTemplate.getResource(file);
        return new FlyerImage(resource.getInputStream(), flyer.getContentType(), file.getLength());
    }

    public record FlyerImage(InputStream inputStream, String contentType, long size) {}
}
