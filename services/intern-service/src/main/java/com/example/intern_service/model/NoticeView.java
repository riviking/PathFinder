package com.example.intern_service.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * First view of a notice by one student (SRS 3.8).
 * The id is "noticeId:studentId", so MongoDB itself refuses a second record for the same pair.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document("notice_views")
public class NoticeView {
    @Id
    private String id;
    private String noticeId;
    private String studentId;
    private Instant viewedAt;
}
