package com.example.intern_service.dto;

import java.time.Instant;

public record AdminNoticeResponse(
        String id,
        String title,
        String company,
        String status,
        Instant deadline,
        String description,
        String categoryId,
        String workMode,
        String location,
        String duration,
        String compensation,
        String compensationDetail,
        String applicationLink,
        String applicationEmail,
        String applicationInstructions,
        java.util.List<Integer> eligibleYears,
        java.util.List<String> eligibleFaculties,
        Instant createdAt,
        Instant updatedAt,
        String createdBy,
        int targetedCount,
        int viewedCount,
        boolean flyerAvailable) {}
