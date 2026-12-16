package com.example.intern_service.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class UserServiceNotifier {
    private final RestClient client;
    private final String internalKey;

    public UserServiceNotifier(
            @Value("${app.user-service.url:http://localhost:8081}") String baseUrl,
            @Value("${app.internal-key:dev-internal-key-change-me}") String internalKey) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
        this.internalKey = internalKey;
    }

    /** Returns how many students the notice email was targeted at, or null if user-service could not be reached. */
    public Integer noticePublished(String noticeId, String title, String company, Instant deadline, String categoryId) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("noticeId", noticeId);
            body.put("title", title);
            body.put("company", company);
            body.put("deadline", deadline == null ? null : deadline.toString());
            body.put("categoryIds", List.of(categoryId));

            Map<?, ?> response = client.post()
                    .uri("/internal/notices/published")
                    .header("X-Internal-Key", internalKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            Object targeted = response == null ? null : response.get("targetedCount");
            return targeted instanceof Number number ? number.intValue() : null;
        } catch (Exception e) {
            log.warn("Could not notify user-service for notice {}: {}", noticeId, e.getMessage());
            return null;
        }
    }
}
