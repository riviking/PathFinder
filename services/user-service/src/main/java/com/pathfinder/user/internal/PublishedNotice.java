package com.pathfinder.user.internal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.time.Instant;
import java.util.List;

public record PublishedNotice(
        @NotBlank String noticeId,
        @NotBlank String title,
        String company,
        Instant deadline,
        @NotEmpty List<String> categoryIds) {}
