package com.example.intern_service.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Document("flyers")
public class Flyer {
    @Id
    private String id;
    private String noticeId;
    private String fileName;
    private String fileId;
    private String originalFileName;
    private String contentType;
    private long size;
    private Instant uploadedAt;
    private String uploadedBy;
}
