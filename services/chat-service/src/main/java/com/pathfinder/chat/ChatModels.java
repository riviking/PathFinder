package com.pathfinder.chat;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

public final class ChatModels {
    private ChatModels() {}
    @Document("conversations")
    public static class Conversation {
        @Id public String id;
        public List<String> participantIds;
        public String lastMessage;
        public Instant lastMessageAt;
        public String participantKey;
        public long unreadForA;
        public long unreadForB;
    }
    @Document("messages")
    public static class Message {
        @Id public String id;
        public String conversationId;
        public String senderId;
        public String recipientId;
        public String content;
        public Instant createdAt;
        public Instant readAt;
    }
    public record UserSummary(String id, String name, String email, String role) {}
    public record SendMessage(String conversationId, String content) {}
}
