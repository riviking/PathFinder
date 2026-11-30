package com.example.intern_service.service;

import com.example.intern_service.model.Flyer;
import com.example.intern_service.repository.FlyerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlyerServiceTests {
    @Mock
    private FlyerRepository flyers;

    @Mock
    private GridFsTemplate gridFsTemplate;

    @InjectMocks
    private FlyerService flyerService;

    @Test
    void missingGridFsImageReturnsNotFoundWithoutLocalFallback() {
        Flyer flyer = new Flyer();
        flyer.setNoticeId("notice-id");
        flyer.setFileName("flyer.png");
        flyer.setContentType("image/png");
        when(flyers.findByNoticeId("notice-id")).thenReturn(Optional.of(flyer));
        when(gridFsTemplate.findOne(org.mockito.ArgumentMatchers.any())).thenReturn(null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> flyerService.openImage("notice-id"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }
}
