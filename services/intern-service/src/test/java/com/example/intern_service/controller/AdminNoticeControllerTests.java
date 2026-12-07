package com.example.intern_service.controller;

import com.example.intern_service.dto.PublishNoticeRequest;
import com.example.intern_service.exception.ExpiredDeadlineConfirmationRequiredException;
import com.example.intern_service.service.FlyerService;
import com.example.intern_service.service.NoticeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminNoticeControllerTests {
    @Mock
    private NoticeService noticeService;

    @Mock
    private FlyerService flyerService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminNoticeController(noticeService, flyerService))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void createKeepsExistingRouteAndCreatedStatus() throws Exception {
        mockMvc.perform(post("/api/admin/notices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Developer Intern\",\"categoryId\":\"category-id\"}"))
                .andExpect(status().isCreated());

        verify(noticeService).create(any(), eq("Staff"));
    }

    @Test
    void invalidCreateReturnsConsistentValidationError() throws Exception {
        mockMvc.perform(post("/api/admin/notices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"categoryId\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Title is required.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Select an active job category.")));

        verifyNoInteractions(noticeService);
    }

    @Test
    void publishRequiresBothConfirmationFields() throws Exception {
        mockMvc.perform(patch("/api/admin/notices/draft-id/publish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmed\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(noticeService);
    }

    @Test
    void publishPassesExplicitConfirmationToService() throws Exception {
        mockMvc.perform(patch("/api/admin/notices/draft-id/publish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmed\":true,\"confirmExpiredDeadline\":false}"))
                .andExpect(status().isOk());

        verify(noticeService).publish("draft-id", new PublishNoticeRequest(true, false));
    }

    @Test
    void serviceErrorsUseConsistentErrorResponse() throws Exception {
        Instant deadline = Instant.parse("2025-01-01T00:00:00Z");
        when(noticeService.publish(eq("expired-id"), any(PublishNoticeRequest.class)))
                .thenThrow(new ExpiredDeadlineConfirmationRequiredException(deadline));

        mockMvc.perform(patch("/api/admin/notices/expired-id/publish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmed\":true,\"confirmExpiredDeadline\":false}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "The application deadline has expired. Confirm publication to proceed."))
                .andExpect(jsonPath("$.code").value("EXPIRED_DEADLINE_CONFIRMATION_REQUIRED"))
                .andExpect(jsonPath("$.deadline").value("2025-01-01T00:00:00Z"));
    }

    @Test
    void flyerUploadUsesMultipartContractAndCreatedStatus() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "flyer.pdf", "application/pdf", "%PDF-1.7".getBytes());

        mockMvc.perform(multipart("/api/admin/notices/draft-id/flyer").file(file))
                .andExpect(status().isCreated());

        verify(flyerService).uploadToDraft(eq("draft-id"), any(), eq("Staff"));
    }
}
