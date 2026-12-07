package com.example.intern_service.controller;

import com.example.intern_service.dto.AdminNoticeResponse;
import com.example.intern_service.dto.NoticeRequest;
import com.example.intern_service.dto.PublishNoticeRequest;
import com.example.intern_service.service.NoticeService;
import io.jsonwebtoken.Claims;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/notices")
public class AdminNoticeController {
    private final NoticeService noticeService;

    @GetMapping
    public List<AdminNoticeResponse> list() {
        return noticeService.findAllForAdmin();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminNoticeResponse create(@Valid @RequestBody NoticeRequest request,
                                      Authentication authentication) {
        Claims claims = authentication != null && authentication.getDetails() instanceof Claims c ? c : null;
        String creator = claims != null
                ? claims.get("name", String.class) != null
                    ? claims.get("name", String.class)
                    : claims.get("email", String.class)
                : "Staff";
        return noticeService.create(request, creator);
    }

    @PutMapping("/{noticeId}")
    public AdminNoticeResponse update(@PathVariable String noticeId,
                                      @Valid @RequestBody NoticeRequest request) {
        return noticeService.update(noticeId, request);
    }

    @PatchMapping("/{noticeId}/publish")
    public AdminNoticeResponse publish(@PathVariable String noticeId,
                                       @Valid @RequestBody PublishNoticeRequest confirmation) {
        return noticeService.publish(noticeId, confirmation);
    }

    @PatchMapping("/{noticeId}/close")
    public AdminNoticeResponse close(@PathVariable String noticeId) {
        return noticeService.close(noticeId);
    }

    @DeleteMapping("/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String noticeId) {
        noticeService.deleteDraft(noticeId);
    }
}
