package com.example.intern_service.service;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class NoticeServiceTests {
    @Mock
    private UserServiceNotifier userServiceNotifier;

    @Mock
    private NoticeRepository notices;

    @Mock
    private JobCategoryRepository categories;

    @Mock
    private FlyerRepository flyers;

    @Mock
    private FlyerService flyerService;

    @Mock
    private NoticeViewRepository noticeViews;

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private NoticeService noticeService;

    @Test
    void findPublishedReadsOnlyPublishedNotices() {
        Notice notice = new Notice();
        notice.setId("published-id");
        notice.setTitle("Developer Intern");
        when(categories.findByActiveTrueOrderByNameAsc()).thenReturn(List.of());
        when(notices.findByStatusOrderByPublishedAtDesc("PUBLISHED")).thenReturn(List.of(notice));

        var result = noticeService.findPublished();

        assertEquals(1, result.size());
        assertEquals("published-id", result.get(0).id());
        verify(notices).findByStatusOrderByPublishedAtDesc("PUBLISHED");
    }

    @Test
    void findPublishedDoesNotReturnDraftNoticeById() {
        when(notices.findByIdAndStatus("draft-id", "PUBLISHED")).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> noticeService.findPublished("draft-id"));

        assertEquals(404, error.getStatusCode().value());
    }

    @Test
    void publishChangesDraftStatusAndTimestamp() {
        Notice notice = new Notice();
        notice.setId("draft-id");
        notice.setStatus("DRAFT");
        notice.setTitle("Developer Intern");
        notice.setCategoryId("category-id");
        notice.setDeadline(Instant.now().plusSeconds(3600));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.of(validFlyer()));
        when(flyerService.isAvailable(any(Flyer.class))).thenReturn(true);
        when(notices.save(any(Notice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = noticeService.publish("draft-id", publishRequest(true, false));

        assertEquals("PUBLISHED", result.status());
        assertEquals("draft-id", result.id());
        assertNotNull(notice.getPublishedAt());
        assertNotNull(notice.getUpdatedAt());
    }

    @Test
    void expiredDraftRequiresAdditionalConfirmation() {
        Notice notice = draftNotice("expired-id");
        notice.setDeadline(Instant.now().minusSeconds(1));
        when(notices.findById("expired-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(flyers.findByNoticeId("expired-id")).thenReturn(Optional.of(validFlyer()));
        when(flyerService.isAvailable(any(Flyer.class))).thenReturn(true);

        ExpiredDeadlineConfirmationRequiredException error = assertThrows(
                ExpiredDeadlineConfirmationRequiredException.class,
                () -> noticeService.publish("expired-id", publishRequest(true, false)));

        assertEquals(notice.getDeadline(), error.getDeadline());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void draftWithoutDeadlineCannotBePublished() {
        Notice notice = draftNotice("draft-id");
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("draft-id", publishRequest(true, false)));

        assertEquals(400, error.getStatusCode().value());
        assertEquals(
                "An application deadline is required before publication. Edit the draft to assign one.",
                error.getReason());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void expiredDraftPublishesAfterBothConfirmations() {
        Notice notice = draftNotice("expired-id");
        notice.setDeadline(Instant.now().minusSeconds(1));
        when(notices.findById("expired-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(flyers.findByNoticeId("expired-id")).thenReturn(Optional.of(validFlyer()));
        when(flyerService.isAvailable(any(Flyer.class))).thenReturn(true);
        when(notices.save(any(Notice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = noticeService.publish("expired-id", publishRequest(true, true));

        assertEquals("PUBLISHED", result.status());
        assertNotNull(notice.getPublishedAt());
        verify(notices).save(notice);
    }

    @Test
    void publicationRejectsMissingOrFalseReadinessConfirmation() {
        Notice notice = draftNotice("draft-id");
        notice.setDeadline(Instant.now().plusSeconds(3600));
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.of(validFlyer()));
        when(flyerService.isAvailable(any(Flyer.class))).thenReturn(true);

        ResponseStatusException missing = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("draft-id", new PublishNoticeRequest(null, false)));
        ResponseStatusException missingDeadlineConfirmation = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("draft-id", new PublishNoticeRequest(true, null)));
        ResponseStatusException declined = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("draft-id", publishRequest(false, false)));

        assertEquals(400, missing.getStatusCode().value());
        assertEquals(400, missingDeadlineConfirmation.getStatusCode().value());
        assertEquals(400, declined.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void publicationRejectsUnexpectedExpiredDeadlineConfirmation() {
        Notice notice = draftNotice("draft-id");
        notice.setDeadline(Instant.now().plusSeconds(3600));
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.of(validFlyer()));
        when(flyerService.isAvailable(any(Flyer.class))).thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("draft-id", publishRequest(true, true)));

        assertEquals(400, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void createSavesAValidDraft() {
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(notices.save(any(Notice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = noticeService.create(request("Developer Intern", "category-id"), "Staff");

        assertEquals("DRAFT", result.status());
        assertEquals("Developer Intern", result.title());
        assertEquals("category-id", result.categoryId());
        assertEquals("Staff", result.createdBy());
        verify(notices).save(any(Notice.class));
    }

    @Test
    void createRejectsBlankTitle() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.create(request("  ", "category-id"), "Staff"));

        assertEquals(400, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void createRejectsUnknownOrInactiveCategory() {
        when(categories.findById("category-id")).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.create(request("Developer Intern", "category-id"), "Staff"));

        assertEquals(400, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void updateSavesAValidDraft() {
        Notice notice = draftNotice("draft-id");
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(notices.save(any(Notice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = noticeService.update("draft-id", request("Updated title", "category-id"));

        assertEquals("Updated title", result.title());
        assertEquals("DRAFT", result.status());
        assertNotNull(notice.getUpdatedAt());
        verify(notices).save(notice);
    }

    @Test
    void updateRejectsBlankTitle() {
        Notice notice = draftNotice("draft-id");
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.update("draft-id", request(" ", "category-id")));

        assertEquals(400, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void updateRejectsPublishedNotice() {
        Notice notice = draftNotice("published-id");
        notice.setStatus("PUBLISHED");
        when(notices.findById("published-id")).thenReturn(Optional.of(notice));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.update("published-id", request("Updated title", "category-id")));

        assertEquals(409, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void publishRejectsIncompleteDraft() {
        Notice notice = draftNotice("draft-id");
        notice.setCategoryId(null);
        notice.setDeadline(Instant.now().plusSeconds(3600));
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("draft-id", publishRequest(true, false)));

        assertEquals(400, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void publishRejectsDraftWithoutAvailableOriginalFlyer() {
        Notice notice = draftNotice("draft-id");
        notice.setDeadline(Instant.now().plusSeconds(3600));
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("draft-id", publishRequest(true, false)));

        assertEquals(400, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void publishRejectsUnavailableOriginalFlyer() {
        Notice notice = draftNotice("draft-id");
        notice.setDeadline(Instant.now().plusSeconds(3600));
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.of(validFlyer()));
        when(flyerService.isAvailable(any(Flyer.class))).thenReturn(false);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("draft-id", publishRequest(true, false)));

        assertEquals(400, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void publishRejectsAlreadyPublishedNotice() {
        Notice notice = draftNotice("published-id");
        notice.setStatus("PUBLISHED");
        when(notices.findById("published-id")).thenReturn(Optional.of(notice));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("published-id", publishRequest(true, false)));

        assertEquals(409, error.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void closeChangesPublishedNoticeToClosed() {
        Notice notice = draftNotice("published-id");
        notice.setStatus("PUBLISHED");
        when(notices.findById("published-id")).thenReturn(Optional.of(notice));
        when(notices.save(any(Notice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = noticeService.close("published-id");

        assertEquals("CLOSED", result.status());
        assertNotNull(notice.getUpdatedAt());
        verify(notices).save(notice);
    }

    @Test
    void rejectsInvalidStatusTransitions() {
        Notice draft = draftNotice("draft-id");
        Notice closed = draftNotice("closed-id");
        closed.setStatus("CLOSED");
        when(notices.findById("draft-id")).thenReturn(Optional.of(draft));
        when(notices.findById("closed-id")).thenReturn(Optional.of(closed));

        ResponseStatusException closeDraftError = assertThrows(
                ResponseStatusException.class, () -> noticeService.close("draft-id"));
        ResponseStatusException publishClosedError = assertThrows(
                ResponseStatusException.class,
                () -> noticeService.publish("closed-id", publishRequest(true, false)));

        assertEquals(409, closeDraftError.getStatusCode().value());
        assertEquals(409, publishClosedError.getStatusCode().value());
        verify(notices, never()).save(any(Notice.class));
    }

    @Test
    void missingNoticeIdsReturnNotFound() {
        when(notices.findById(any())).thenReturn(Optional.empty());

        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> noticeService.update("missing-id", request("Title", "category-id"))).getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> noticeService.publish("missing-id", publishRequest(true, false)))
                .getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> noticeService.close("missing-id")).getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> noticeService.deleteDraft("missing-id")).getStatusCode().value());
    }

    @Test
    void deleteRejectsPublishedNotice() {
        Notice notice = new Notice();
        notice.setId("published-id");
        notice.setStatus("PUBLISHED");
        when(notices.findById("published-id")).thenReturn(Optional.of(notice));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> noticeService.deleteDraft("published-id"));

        assertEquals(409, error.getStatusCode().value());
        verify(notices, times(0)).delete(any(Notice.class));
    }

    private static NoticeRequest request(String title, String categoryId) {
        return new NoticeRequest(title, null, null, categoryId, null, null, null, null, null,
                null, null, null, null, null, null);
    }

    @Test
    void firstViewByStudentIsCountedOnce() {
        Notice notice = new Notice();
        notice.setId("n1");
        when(notices.findByIdAndStatus("n1", "PUBLISHED")).thenReturn(Optional.of(notice));

        noticeService.recordView("n1", "student-1");

        verify(noticeViews).insert(any(NoticeView.class));
        verify(mongoTemplate).updateFirst(any(Query.class), any(Update.class), org.mockito.ArgumentMatchers.eq(Notice.class));
    }

    @Test
    void secondViewByTheSameStudentIsNotCounted() {
        Notice notice = new Notice();
        notice.setId("n1");
        when(notices.findByIdAndStatus("n1", "PUBLISHED")).thenReturn(Optional.of(notice));
        when(noticeViews.insert(any(NoticeView.class))).thenThrow(new DuplicateKeyException("duplicate"));

        noticeService.recordView("n1", "student-1");

        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(Update.class), org.mockito.ArgumentMatchers.eq(Notice.class));
    }

    @Test
    void viewOfANoticeThatIsNotPublishedIsRefused() {
        when(notices.findByIdAndStatus("n1", "PUBLISHED")).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () -> noticeService.recordView("n1", "student-1"));
        verify(noticeViews, never()).insert(any(NoticeView.class));
    }

    @Test
    void publishStoresTheTargetedCountReturnedByUserService() {
        Notice notice = draftNotice("draft-id");
        notice.setDeadline(Instant.now().plusSeconds(3600));
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(categories.findById("category-id")).thenReturn(Optional.of(activeCategory("category-id")));
        when(flyers.findByNoticeId("draft-id")).thenReturn(Optional.of(validFlyer()));
        when(flyerService.isAvailable(any(Flyer.class))).thenReturn(true);
        when(notices.save(any(Notice.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userServiceNotifier.noticePublished(any(), any(), any(), any(), any())).thenReturn(7);

        var result = noticeService.publish("draft-id", publishRequest(true, false));

        assertEquals(7, result.targetedCount());
        verify(notices, times(2)).save(any(Notice.class));
    }

    private static PublishNoticeRequest publishRequest(boolean confirmed, boolean confirmExpiredDeadline) {
        return new PublishNoticeRequest(confirmed, confirmExpiredDeadline);
    }

    private static Notice draftNotice(String id) {
        Notice notice = new Notice();
        notice.setId(id);
        notice.setStatus("DRAFT");
        notice.setTitle("Developer Intern");
        notice.setCategoryId("category-id");
        notice.setCreatedAt(Instant.now());
        return notice;
    }

    private static JobCategory activeCategory(String id) {
        JobCategory category = new JobCategory();
        category.setId(id);
        category.setActive(true);
        return category;
    }

    private static Flyer validFlyer() {
        Flyer flyer = new Flyer();
        flyer.setNoticeId("draft-id");
        flyer.setContentType("application/pdf");
        flyer.setSize(5);
        return flyer;
    }
}
