package com.pathfinder.user.internal;

import com.pathfinder.user.user.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NoticeMailer {
    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a").withZone(ZoneId.of("Asia/Colombo"));

    private final JavaMailSender mailSender;
    private final EmailDispatchRepository dispatches;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Async
    public void sendNoticeEmails(EmailDispatch d, List<User> students) {
        int sent = 0;
        int failed = 0;
        for (User s : students) {
            try {
                SimpleMailMessage m = new SimpleMailMessage();
                m.setFrom("no-reply@pathfinder.local");
                m.setTo(s.getEmail());
                m.setSubject("New internship: " + d.getTitle());
                m.setText(buildBody(s, d));
                mailSender.send(m);
                sent++;
            } catch (Exception e) {
                log.warn("Email to {} failed: {}", s.getEmail(), e.getMessage());
                failed++;
            }
        }
        d.setSentCount(sent);
        d.setFailedCount(failed);
        d.setStatus("DONE");
        d.setFinishedAt(Instant.now());
        dispatches.save(d);
    }

    private String buildBody(User s, EmailDispatch d) {
        StringBuilder b = new StringBuilder();
        b.append("Hi ").append(s.getName()).append(",\n\n")
                .append("A new internship matching your interests was posted.\n\n")
                .append("Title: ").append(d.getTitle()).append("\n");
        if (d.getCompany() != null && !d.getCompany().isBlank()) {
            b.append("Company: ").append(d.getCompany()).append("\n");
        }
        if (d.getDeadline() != null) {
            b.append("Application deadline: ").append(FMT.format(d.getDeadline())).append("\n");
        }
        b.append("\nView the notice: ").append(frontendUrl).append("/internships/").append(d.getNoticeId())
                .append("\n\nCareer Guidance Unit");
        return b.toString();
    }
}
