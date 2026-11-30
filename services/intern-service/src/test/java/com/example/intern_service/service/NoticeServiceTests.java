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
}
