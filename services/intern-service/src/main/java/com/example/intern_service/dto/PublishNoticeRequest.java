package com.example.intern_service.dto;

import jakarta.validation.constraints.NotNull;

public record PublishNoticeRequest(
        @NotNull(message = "Confirm that this draft is ready for publication.") Boolean confirmed,
        @NotNull(message = "Specify whether expired-deadline publication is confirmed.")
                Boolean confirmExpiredDeadline) {}
