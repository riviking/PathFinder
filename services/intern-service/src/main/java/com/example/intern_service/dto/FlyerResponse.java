package com.example.intern_service.dto;

public record FlyerResponse(
        String noticeId,
        String contentType,
        long size,
        String imageUrl,
        String downloadUrl) {}
