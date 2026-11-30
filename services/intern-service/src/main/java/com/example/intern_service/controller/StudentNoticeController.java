package com.example.intern_service.controller;

import com.example.intern_service.dto.NoticeResponse;
import com.example.intern_service.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/notices")
public class StudentNoticeController {
    private final NoticeService noticeService;

    @GetMapping
    public List<NoticeResponse> findPublished() {
        return noticeService.findPublished();
    }

    @GetMapping("/{noticeId}")
    public NoticeResponse findPublished(@PathVariable String noticeId) {
        return noticeService.findPublished(noticeId);
    }
}
