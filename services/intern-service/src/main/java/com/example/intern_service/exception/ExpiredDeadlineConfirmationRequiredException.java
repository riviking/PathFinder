package com.example.intern_service.exception;

import java.time.Instant;

public final class ExpiredDeadlineConfirmationRequiredException extends RuntimeException {
    private final Instant deadline;

    public ExpiredDeadlineConfirmationRequiredException(Instant deadline) {
        super("The application deadline has expired. Confirm publication to proceed.");
        this.deadline = deadline;
    }

    public Instant getDeadline() {
        return deadline;
    }
}
