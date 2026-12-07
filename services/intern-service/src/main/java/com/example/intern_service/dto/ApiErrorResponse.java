package com.example.intern_service.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorResponse(int status, String message, String code, Instant deadline) {
    public ApiErrorResponse(int status, String message) {
        this(status, message, null, null);
    }
}
