package com.example.intern_service.controller;

import com.example.intern_service.service.NoticeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminNoticeControllerTests {
    @Mock
    private NoticeService noticeService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminNoticeController(noticeService))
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
    void serviceErrorsUseConsistentErrorResponse() throws Exception {
        when(noticeService.publish("missing-id"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Internship notice not found."));

        mockMvc.perform(patch("/api/admin/notices/missing-id/publish"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Internship notice not found."));
    }
}
