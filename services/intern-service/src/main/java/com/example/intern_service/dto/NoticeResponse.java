package com.example.intern_service.dto;

import java.time.Instant;
import java.util.List;

public record NoticeResponse(
        String id,
        String title,
        String company,
        String description,
        String categoryId,
        String categoryName,
        String workMode,
        String location,
        String duration,
        String compensation,
        String compensationDetail,
        Instant deadline,
        String applicationLink,
        String applicationEmail,
        String applicationInstructions,
        List<Integer> eligibleYears,
        List<String> eligibleFaculties,
        Instant publishedAt,
        String flyerImageUrl,
        String flyerContentType,
        String flyerDownloadUrl) {}
