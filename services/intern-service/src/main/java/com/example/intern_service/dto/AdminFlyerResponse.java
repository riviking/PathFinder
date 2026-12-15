package com.example.intern_service.dto;

import java.time.Instant;

public record AdminFlyerResponse(
        String noticeId,
        String fileName,
        String contentType,
        long size,
        Instant uploadedAt,
        String uploadedBy,
        String previewUrl,
        String downloadUrl) {}
