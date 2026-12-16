package com.pathfinder.chat;

import com.pathfinder.chat.ChatModels.Conversation;
import com.pathfinder.chat.ChatModels.Message;
import com.pathfinder.chat.ChatModels.SendMessage;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final SimpMessagingTemplate websocket;
    public ChatController(ConversationRepository c, MessageRepository m, SimpMessagingTemplate w) { conversations=c; messages=m; websocket=w; }
    private String me(Authentication a) { return a.getName(); }
    private Conversation owned(String id, String user) {
        Conversation c = conversations.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (c.participantIds == null || !c.participantIds.contains(user)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return c;
    }
    @GetMapping("/conversations")
    public List<Conversation> list(Authentication a) { return conversations.findByParticipantIdsContainingOrderByLastMessageAtDesc(me(a)); }
    @PostMapping("/conversations")
    public Conversation open(@RequestParam String participantId, Authentication a) {
        if (participantId == null || participantId.isBlank() || participantId.equals(me(a))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid participant");
        String[] ids = {me(a), participantId}; java.util.Arrays.sort(ids); String key = ids[0] + ":" + ids[1];
        return conversations.findByParticipantKey(key).orElseGet(() -> { Conversation c=new Conversation(); c.id=UUID.randomUUID().toString(); c.participantIds=List.of(ids); c.participantKey=key; c.lastMessageAt=Instant.now(); return conversations.save(c); });
    }
    @GetMapping("/conversations/{id}/messages")
    public List<Message> history(@PathVariable String id, Authentication a) { owned(id, me(a)); return messages.findByConversationIdOrderByCreatedAtAsc(id); }
    @PostMapping("/conversations/{id}/read")
    public void read(@PathVariable String id, Authentication a) { Conversation c=owned(id, me(a)); messages.findByConversationIdOrderByCreatedAtAsc(id).stream().filter(m -> me(a).equals(m.recipientId) && m.readAt == null).forEach(m -> {m.readAt=Instant.now(); messages.save(m);}); if (c.participantIds.get(0).equals(me(a))) c.unreadForA=0; else c.unreadForB=0; conversations.save(c); }
    public Message send(SendMessage body, String sender) {
        Conversation c=owned(body.conversationId(), sender); if(body.content()==null || body.content().isBlank() || body.content().length()>5000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Message must be 1-5000 characters");
        String recipient=c.participantIds.stream().filter(id -> !id.equals(sender)).findFirst().orElseThrow(); Message m=new Message(); m.id=UUID.randomUUID().toString(); m.conversationId=c.id; m.senderId=sender; m.recipientId=recipient; m.content=body.content().trim(); m.createdAt=Instant.now(); messages.save(m); c.lastMessage=m.content; c.lastMessageAt=m.createdAt; if(c.participantIds.get(0).equals(recipient)) c.unreadForA++; else c.unreadForB++; conversations.save(c); websocket.convertAndSendToUser(recipient,"/queue/messages",m); return m;
    }
    @PostMapping("/conversations/{id}/messages") public Message sendRest(@PathVariable String id, @RequestBody java.util.Map<String,String> body, Authentication a) { return send(new SendMessage(id, body.get("content")), me(a)); }
    @org.springframework.messaging.handler.annotation.MessageMapping("chat.send") public void sendSocket(SendMessage body, java.security.Principal p) { send(body, p.getName()); }
}
