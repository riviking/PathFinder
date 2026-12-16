package com.example.intern_service.service;

import com.example.intern_service.dto.CategoryResponse;
import com.example.intern_service.dto.FlyerResponse;
import com.example.intern_service.dto.NoticeResponse;
import com.example.intern_service.dto.AdminNoticeResponse;
import com.example.intern_service.dto.NoticeRequest;
import com.example.intern_service.dto.PublishNoticeRequest;
import com.example.intern_service.exception.ExpiredDeadlineConfirmationRequiredException;
import com.example.intern_service.model.Flyer;
import com.example.intern_service.model.JobCategory;
import com.example.intern_service.model.Notice;
import com.example.intern_service.repository.FlyerRepository;
import com.example.intern_service.repository.JobCategoryRepository;
import com.example.intern_service.model.NoticeView;
import com.example.intern_service.repository.NoticeRepository;
import com.example.intern_service.repository.NoticeViewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.time.Instant;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NoticeService {
    private static final String PUBLISHED = "PUBLISHED";

    private final NoticeRepository notices;
    private final JobCategoryRepository categories;
    private final FlyerRepository flyers;
    private final FlyerService flyerService;
    private final UserServiceNotifier userServiceNotifier;
    private final NoticeViewRepository noticeViews;
    private final MongoTemplate mongoTemplate;

    public List<NoticeResponse> findPublished() {
        Map<String, String> categoryNames = categories.findByActiveTrueOrderByNameAsc().stream()
                .collect(Collectors.toMap(JobCategory::getId, JobCategory::getName));
        Instant now = Instant.now();
        List<Notice> visible = notices.findByStatusOrderByPublishedAtDesc(PUBLISHED).stream()
                .filter(notice -> notice.getDeadline() == null || !notice.getDeadline().isBefore(now))
                .toList();
        Map<String, Flyer> flyerByNotice = flyersFor(visible);
        return visible.stream()
                .map(notice -> toResponse(notice, categoryNames.get(notice.getCategoryId()),
                        flyerByNotice.get(notice.getId())))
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

    /** SRS 3.8: count the first view of a published notice by a student; later views do nothing. */
    public void recordView(String noticeId, String studentId) {
        notices.findByIdAndStatus(noticeId, PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Internship not found."));
        try {
            noticeViews.insert(new NoticeView(noticeId + ":" + studentId, noticeId, studentId, Instant.now()));
        } catch (DuplicateKeyException alreadyCounted) {
            return;
        }
        mongoTemplate.updateFirst(Query.query(Criteria.where("id").is(noticeId)),
                new Update().inc("viewedCount", 1), Notice.class);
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
        if (!flyerService.isAvailable(flyer)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Flyer file is not available.");
        }
        return new FlyerResponse(noticeId, flyer.getContentType(), flyer.getSize(),
                "/api/flyers/" + noticeId + "/image",
                "/api/flyers/" + noticeId + "/download");
    }

    public List<AdminNoticeResponse> findAllForAdmin() {
        List<Notice> all = notices.findAllByOrderByCreatedAtDesc();
        Map<String, Flyer> flyerByNotice = flyersFor(all);
        return all.stream()
                .map(notice -> toAdminResponse(notice, flyerByNotice.containsKey(notice.getId())))
                .toList();
    }

    public AdminNoticeResponse create(NoticeRequest request, String creator) {
        validateDraftFields(request.title(), request.categoryId());
        Notice notice = new Notice();
        applyRequest(notice, request);
        Instant now = Instant.now();
        notice.setStatus("DRAFT");
        notice.setCreatedAt(now);
        notice.setUpdatedAt(now);
        notice.setCreatedBy(creator);
        notice.setTargetedCount(0);
        notice.setViewedCount(0);
        return toAdminResponse(notices.save(notice));
    }

    public AdminNoticeResponse update(String noticeId, NoticeRequest request) {
        Notice notice = findAny(noticeId);
        if (!"DRAFT".equals(notice.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft notices can be edited.");
        }
        validateDraftFields(request.title(), request.categoryId());
        applyRequest(notice, request);
        notice.setUpdatedAt(Instant.now());
        return toAdminResponse(notices.save(notice));
    }

    public AdminNoticeResponse publish(String noticeId, PublishNoticeRequest confirmation) {
        Notice notice = findAny(noticeId);
        if (!"DRAFT".equals(notice.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft notices can be published.");
        }
        validateDraftFields(notice.getTitle(), notice.getCategoryId());
        if (notice.getDeadline() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "An application deadline is required before publication. Edit the draft to assign one.");
        }
        Flyer flyer = flyers.findByNoticeId(noticeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Upload a valid original flyer before publication."));
        if (!flyerService.isAvailable(flyer)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "The original flyer is missing or invalid. Upload it again before publication.");
        }
        if (confirmation == null || !Boolean.TRUE.equals(confirmation.confirmed())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Confirm that this draft is ready for publication.");
        }
        if (confirmation.confirmExpiredDeadline() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Specify whether expired-deadline publication is confirmed.");
        }
        Instant now = Instant.now();
        boolean deadlineExpired = notice.getDeadline().isBefore(now);
        if (deadlineExpired && !confirmation.confirmExpiredDeadline()) {
            throw new ExpiredDeadlineConfirmationRequiredException(notice.getDeadline());
        }
        if (!deadlineExpired && confirmation.confirmExpiredDeadline()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Expired-deadline confirmation is only valid for an expired deadline.");
        }
        notice.setStatus("PUBLISHED");
        notice.setPublishedAt(now);
        notice.setUpdatedAt(now);
        Notice saved = notices.save(notice);
        Integer targeted = userServiceNotifier.noticePublished(saved.getId(), saved.getTitle(), saved.getCompany(),
                saved.getDeadline(), saved.getCategoryId());
        if (targeted != null && targeted != saved.getTargetedCount()) {
            saved.setTargetedCount(targeted);          // SRS 3.8: how many students the email was sent to
            saved = notices.save(saved);
        }
        return toAdminResponse(saved);

    }

    public AdminNoticeResponse close(String noticeId) {
        Notice notice = findAny(noticeId);
        if (!"PUBLISHED".equals(notice.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only published notices can be closed.");
        }
        notice.setStatus("CLOSED");
        notice.setUpdatedAt(Instant.now());
        return toAdminResponse(notices.save(notice));
    }

    public void deleteDraft(String noticeId) {
        Notice notice = findAny(noticeId);
        if (!"DRAFT".equals(notice.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft notices can be deleted.");
        }
        if (flyers.findByNoticeId(noticeId).isPresent()) {
            flyerService.deleteDraftFlyer(noticeId);
        }
        notices.delete(notice);
    }

    private Notice findAny(String noticeId) {
        return notices.findById(noticeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Internship notice not found."));
    }

    private void applyRequest(Notice notice, NoticeRequest request) {
        notice.setTitle(request.title());
        notice.setCompany(request.company());
        notice.setDescription(request.description());
        notice.setCategoryId(request.categoryId());
        notice.setWorkMode(request.workMode());
        notice.setLocation(request.location());
        notice.setDuration(request.duration());
        notice.setCompensation(request.compensation());
        notice.setCompensationDetail(request.compensationDetail());
        notice.setDeadline(request.deadline());
        notice.setApplicationLink(request.applicationLink());
        notice.setApplicationEmail(request.applicationEmail());
        notice.setApplicationInstructions(request.applicationInstructions());
        notice.setEligibleYears(request.eligibleYears());
        notice.setEligibleFaculties(request.eligibleFaculties());
    }

    private void validateDraftFields(String title, String categoryId) {
        if (!StringUtils.hasText(title)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title is required.");
        }
        if (!StringUtils.hasText(categoryId)
                || categories.findById(categoryId).filter(JobCategory::isActive).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an active job category.");
        }
    }

    private AdminNoticeResponse toAdminResponse(Notice notice) {
        boolean flyerAvailable = flyers.findByNoticeId(notice.getId())
                .filter(flyerService::isAvailable)
                .isPresent();
        return toAdminResponse(notice, flyerAvailable);
    }

    /** One query for all flyers of the given notices (avoids one Atlas round trip per notice). */
    private Map<String, Flyer> flyersFor(List<Notice> list) {
        if (list.isEmpty()) {
            return Map.of();
        }
        return flyers.findByNoticeIdIn(list.stream().map(Notice::getId).toList()).stream()
                .filter(flyerService::hasValidMetadata)
                .collect(Collectors.toMap(Flyer::getNoticeId, f -> f, (a, b) -> a));
    }

    private AdminNoticeResponse toAdminResponse(Notice notice, boolean flyerAvailable) {
        return new AdminNoticeResponse(
                notice.getId(), notice.getTitle(), notice.getCompany(), notice.getStatus(),
                notice.getDeadline(), notice.getDescription(), notice.getCategoryId(),
                notice.getWorkMode(), notice.getLocation(), notice.getDuration(),
                notice.getCompensation(), notice.getCompensationDetail(),
                notice.getApplicationLink(), notice.getApplicationEmail(),
                notice.getApplicationInstructions(), notice.getEligibleYears(),
                notice.getEligibleFaculties(), notice.getCreatedAt(), notice.getUpdatedAt(),
                notice.getCreatedBy(), notice.getTargetedCount(), notice.getViewedCount(), flyerAvailable);
    }

    private NoticeResponse toResponse(Notice notice, String categoryName) {
        Flyer flyer = flyers.findByNoticeId(notice.getId())
                .filter(flyerService::isAvailable)
                .orElse(null);
        return toResponse(notice, categoryName, flyer);
    }

    private NoticeResponse toResponse(Notice notice, String categoryName, Flyer flyer) {
        String imageUrl = flyer == null ? null : "/api/flyers/" + notice.getId() + "/image";
        String downloadUrl = flyer == null ? null : "/api/flyers/" + notice.getId() + "/download";
        return new NoticeResponse(
                notice.getId(), notice.getTitle(), notice.getCompany(), notice.getDescription(),
                notice.getCategoryId(), categoryName, notice.getWorkMode(), notice.getLocation(),
                notice.getDuration(), notice.getCompensation(), notice.getCompensationDetail(),
                notice.getDeadline(), notice.getApplicationLink(), notice.getApplicationEmail(),
                notice.getApplicationInstructions(), notice.getEligibleYears(),
                notice.getEligibleFaculties(), notice.getPublishedAt(), imageUrl,
                flyer == null ? null : flyer.getContentType(), downloadUrl);
    }
}
