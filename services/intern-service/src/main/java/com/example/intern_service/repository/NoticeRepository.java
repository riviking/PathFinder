package com.example.intern_service.repository;

import com.example.intern_service.model.Notice;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface NoticeRepository extends MongoRepository<Notice, String> {
    List<Notice> findByStatusOrderByPublishedAtDesc(String status);

    Optional<Notice> findByIdAndStatus(String id, String status);

    List<Notice> findAllByOrderByCreatedAtDesc();
}
