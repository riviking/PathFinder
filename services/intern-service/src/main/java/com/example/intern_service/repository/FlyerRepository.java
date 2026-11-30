package com.example.intern_service.repository;

import com.example.intern_service.model.Flyer;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface FlyerRepository extends MongoRepository<Flyer, String> {
    Optional<Flyer> findByNoticeId(String noticeId);
}
