package com.example.intern_service.controller;

import com.example.intern_service.dto.CategoryResponse;
import com.example.intern_service.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/categories")
public class CategoryController {
    private final NoticeService noticeService;

    @GetMapping
    public List<CategoryResponse> findCategories() {
        return noticeService.findCategories();
    }
}
