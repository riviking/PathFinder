package com.example.intern_service.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Document("job_categories")
public class JobCategory {
    @Id
    private String id;
    private String name;
    private boolean active;
}
