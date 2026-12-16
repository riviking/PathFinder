package com.pathfinder.chat;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.pathfinder.chat.ChatModels.Conversation;
import com.pathfinder.chat.ChatModels.Message;

interface ConversationRepository extends MongoRepository<Conversation, String> {
    List<Conversation> findByParticipantIdsContainingOrderByLastMessageAtDesc(String userId);
    java.util.Optional<Conversation> findByParticipantKey(String key);
}
interface MessageRepository extends MongoRepository<Message, String> {
    List<Message> findByConversationIdOrderByCreatedAtAsc(String conversationId);
    long countByConversationIdAndRecipientIdAndReadAtIsNull(String conversationId, String recipientId);
}
