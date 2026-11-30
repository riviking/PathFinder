package com.example.intern_service.service;

import com.example.intern_service.dto.CategoryResponse;
import com.example.intern_service.dto.FlyerResponse;
import com.example.intern_service.dto.NoticeResponse;
import com.example.intern_service.model.Flyer;
import com.example.intern_service.model.JobCategory;
import com.example.intern_service.model.Notice;
import com.example.intern_service.repository.FlyerRepository;
import com.example.intern_service.repository.JobCategoryRepository;
import com.example.intern_service.repository.NoticeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NoticeService {
    private static final String PUBLISHED = "PUBLISHED";

    private final NoticeRepository notices;
    private final JobCategoryRepository categories;
    private final FlyerRepository flyers;

    public List<NoticeResponse> findPublished() {
        Map<String, String> categoryNames = categories.findByActiveTrueOrderByNameAsc().stream()
                .collect(Collectors.toMap(JobCategory::getId, JobCategory::getName));
        return notices.findByStatusOrderByPublishedAtDesc(PUBLISHED).stream()
                .map(notice -> toResponse(notice, categoryNames))
                .toList();
    }

    public NoticeResponse findPublished(String noticeId) {
        Notice notice = notices.findByIdAndStatus(noticeId, PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Internship not found."));
        String categoryName = categories.findById(notice.getCategoryId())
                .filter(JobCategory::isActive)
                .map(JobCategory::getName)
                .orElse(null);
        return toResponse(notice, categoryName);
    }

    public List<CategoryResponse> findCategories() {
        return categories.findByActiveTrueOrderByNameAsc().stream()
                .map(category -> new CategoryResponse(category.getId(), category.getName()))
                .toList();
    }

    public FlyerResponse findFlyer(String noticeId) {
        findPublished(noticeId);
        Flyer flyer = flyers.findByNoticeId(noticeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Flyer not found."));
        return new FlyerResponse(noticeId, flyer.getContentType(), flyer.getSize(),
                "/api/flyers/" + noticeId + "/image");
    }

    private NoticeResponse toResponse(Notice notice, Map<String, String> categoryNames) {
        return toResponse(notice, categoryNames.get(notice.getCategoryId()));
    }

    private NoticeResponse toResponse(Notice notice, String categoryName) {
        String imageUrl = flyers.findByNoticeId(notice.getId())
                .map(flyer -> "/api/flyers/" + notice.getId() + "/image")
                .orElse(null);
        return new NoticeResponse(
                notice.getId(), notice.getTitle(), notice.getCompany(), notice.getDescription(),
                notice.getCategoryId(), categoryName, notice.getWorkMode(), notice.getLocation(),
                notice.getDuration(), notice.getCompensation(), notice.getCompensationDetail(),
                notice.getDeadline(), notice.getApplicationLink(), notice.getApplicationEmail(),
                notice.getApplicationInstructions(), notice.getEligibleYears(),
                notice.getEligibleFaculties(), notice.getPublishedAt(), imageUrl);
    }
}
