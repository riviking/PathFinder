package com.example.intern_service.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.List;

public record NoticeRequest(
        @NotBlank String title,
        String company,
        String description,
        String categoryId,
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
        List<String> eligibleFaculties) {}
