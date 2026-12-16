package com.example.intern_service.repository;

import com.example.intern_service.model.NoticeView;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface NoticeViewRepository extends MongoRepository<NoticeView, String> {
}
