package com.example.intern_service.service;

import com.example.intern_service.model.Notice;
import com.example.intern_service.repository.FlyerRepository;
import com.example.intern_service.repository.JobCategoryRepository;
import com.example.intern_service.repository.NoticeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class NoticeServiceTests {
    @Mock
    private NoticeRepository notices;

    @Mock
    private JobCategoryRepository categories;

    @Mock
    private FlyerRepository flyers;

    @InjectMocks
    private NoticeService noticeService;

    @Test
    void findPublishedReadsOnlyPublishedNotices() {
        Notice notice = new Notice();
        notice.setId("published-id");
        notice.setTitle("Developer Intern");
        when(categories.findByActiveTrueOrderByNameAsc()).thenReturn(List.of());
        when(notices.findByStatusOrderByPublishedAtDesc("PUBLISHED")).thenReturn(List.of(notice));
        when(flyers.findByNoticeId("published-id")).thenReturn(Optional.empty());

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
        when(notices.findById("draft-id")).thenReturn(Optional.of(notice));
        when(notices.save(any(Notice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = noticeService.publish("draft-id");

        assertEquals("PUBLISHED", result.status());
        assertEquals("draft-id", result.id());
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
}
