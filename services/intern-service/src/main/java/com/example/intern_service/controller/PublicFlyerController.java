package com.example.intern_service.controller;

import com.example.intern_service.dto.FlyerResponse;
import com.example.intern_service.service.FlyerService;
import com.example.intern_service.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ContentDisposition;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/flyers")
public class PublicFlyerController {
    private final FlyerService flyerService;
    private final NoticeService noticeService;

    @GetMapping("/{noticeId}")
    public FlyerResponse findFlyer(@PathVariable String noticeId) {
        return noticeService.findFlyer(noticeId);
    }

    @GetMapping("/{noticeId}/image")
    public ResponseEntity<InputStreamResource> image(@PathVariable String noticeId) throws IOException {
        noticeService.findPublished(noticeId);
        FlyerService.FlyerFile image = flyerService.openFile(noticeId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .contentLength(image.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(image.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(image.inputStream()));
    }

    @GetMapping("/{noticeId}/download")
    public ResponseEntity<InputStreamResource> download(@PathVariable String noticeId) throws IOException {
        noticeService.findPublished(noticeId);
        FlyerService.FlyerFile file = flyerService.openFile(noticeId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(file.inputStream()));
    }
}
