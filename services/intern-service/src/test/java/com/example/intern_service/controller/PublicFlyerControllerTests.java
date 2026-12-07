package com.example.intern_service.controller;

import com.example.intern_service.service.FlyerService;
import com.example.intern_service.service.NoticeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PublicFlyerControllerTests {
    @Mock
    private FlyerService flyerService;

    @Mock
    private NoticeService noticeService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new PublicFlyerController(flyerService, noticeService))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void publicDownloadRejectsNoticeThatIsNotPublishedBeforeReadingFile() throws Exception {
        when(noticeService.findPublished("draft-id"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Internship not found."));

        mockMvc.perform(get("/api/flyers/draft-id/download"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(flyerService);
    }

    @Test
    void publicDownloadServesPdfAsAnAttachment() throws Exception {
        when(flyerService.openFile("published-id")).thenReturn(new FlyerService.FlyerFile(
                new ByteArrayInputStream("%PDF-1.7".getBytes()),
                "application/pdf",
                8,
                "original.pdf"));

        mockMvc.perform(get("/api/flyers/published-id/download"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(content().bytes("%PDF-1.7".getBytes()));

        verify(noticeService).findPublished("published-id");
        verify(flyerService).openFile("published-id");
    }
}
