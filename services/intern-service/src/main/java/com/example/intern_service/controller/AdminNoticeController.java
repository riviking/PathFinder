package com.example.intern_service.controller;

import com.example.intern_service.dto.AdminFlyerResponse;
import com.example.intern_service.dto.AdminNoticeResponse;
import com.example.intern_service.dto.NoticeRequest;
import com.example.intern_service.dto.PublishNoticeRequest;
import com.example.intern_service.service.FlyerService;
import com.example.intern_service.service.NoticeService;
import io.jsonwebtoken.Claims;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/notices")
public class AdminNoticeController {
    private final NoticeService noticeService;
    private final FlyerService flyerService;

    @GetMapping
    public List<AdminNoticeResponse> list() {
        return noticeService.findAllForAdmin();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminNoticeResponse create(@Valid @RequestBody NoticeRequest request,
                                      Authentication authentication) {
        return noticeService.create(request, requesterName(authentication));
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

    @GetMapping("/{noticeId}/flyer")
    public AdminFlyerResponse getFlyer(@PathVariable String noticeId) {
        return flyerService.getAdminFlyer(noticeId);
    }

    @PostMapping(value = "/{noticeId}/flyer", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AdminFlyerResponse uploadFlyer(@PathVariable String noticeId,
                                          @RequestPart("file") MultipartFile file,
                                          Authentication authentication) {
        return flyerService.uploadToDraft(noticeId, file, requesterName(authentication));
    }

    @PutMapping(value = "/{noticeId}/flyer", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminFlyerResponse replaceFlyer(@PathVariable String noticeId,
                                           @RequestPart("file") MultipartFile file,
                                           Authentication authentication) {
        return flyerService.replaceDraftFlyer(noticeId, file, requesterName(authentication));
    }

    @DeleteMapping("/{noticeId}/flyer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFlyer(@PathVariable String noticeId) {
        flyerService.deleteDraftFlyer(noticeId);
    }

    @GetMapping("/{noticeId}/flyer/content")
    public ResponseEntity<InputStreamResource> previewFlyer(@PathVariable String noticeId) throws IOException {
        return flyerContent(noticeId, true);
    }

    @GetMapping("/{noticeId}/flyer/download")
    public ResponseEntity<InputStreamResource> downloadFlyer(@PathVariable String noticeId) throws IOException {
        return flyerContent(noticeId, false);
    }

    private ResponseEntity<InputStreamResource> flyerContent(String noticeId, boolean inline) throws IOException {
        FlyerService.FlyerFile file = flyerService.openFile(noticeId);
        ContentDisposition disposition = (inline
                ? ContentDisposition.inline()
                : ContentDisposition.attachment())
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new InputStreamResource(file.inputStream()));
    }

    private String requesterName(Authentication authentication) {
        Claims claims = authentication != null && authentication.getDetails() instanceof Claims c ? c : null;
        if (claims == null) {
            return "Staff";
        }
        String name = claims.get("name", String.class);
        return name != null ? name : claims.get("email", String.class);
    }
}
