package com.example.intern_service.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Document("flyers")
public class Flyer {
    @Id
    private String id;
    private String noticeId;
    private String fileName;
    private String contentType;
    private long size;
}
