package com.example.intern_service.repository;

import com.example.intern_service.model.JobCategory;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface JobCategoryRepository extends MongoRepository<JobCategory, String> {
    List<JobCategory> findByActiveTrueOrderByNameAsc();
}
