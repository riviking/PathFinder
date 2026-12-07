package com.example.intern_service.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Data
@Document("notices")
public class Notice {
    @Id
    private String id;
    private String title;
    private String company;
    private String description;
    private String categoryId;
    private String workMode;
    private String location;
    private String duration;
    private String compensation;
    private String compensationDetail;
    private Instant deadline;
    private String applicationLink;
    private String applicationEmail;
    private String applicationInstructions;
    private List<Integer> eligibleYears;
    private List<String> eligibleFaculties;
    private String status;
    private Instant publishedAt;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private int targetedCount;
    private int viewedCount;
}
