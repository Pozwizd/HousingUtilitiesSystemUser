package org.spacelab.housingutilitiessystemuser.controller.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.spacelab.housingutilitiessystemuser.entity.chat.MessageType;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatConversationResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatMessageResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatResidentResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatSendMessageRequest;
import org.spacelab.housingutilitiessystemuser.service.ChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Slf4j
public class ChatRestController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    @GetMapping("/residents")
    public ResponseEntity<List<ChatResidentResponse>> residents() {
        return ResponseEntity.ok(chatService.getResidentsForCurrentUser());
    }

    @GetMapping("/chairman")
    public ResponseEntity<ChatResidentResponse> chairman() {
        return ResponseEntity.ok(chatService.getChairmanForCurrentUser());
    }

    @GetMapping("/list")
    public ResponseEntity<List<ChatConversationResponse>> conversations() {
        return ResponseEntity.ok(chatService.getConversationsForCurrentUserDto());
    }

    @GetMapping("/get/{conversationId}")
    public ResponseEntity<ChatConversationResponse> conversation(@PathVariable String conversationId) {
        return ResponseEntity.ok(chatService.getConversationResponse(conversationId));
    }

    @GetMapping("/get/{conversationId}/messages")
    public ResponseEntity<List<ChatMessageResponse>> messages(@PathVariable String conversationId) {
        return ResponseEntity.ok(chatService.getMessagesResponses(conversationId));
    }

    @PostMapping("/conversations/direct")
    public ResponseEntity<ChatConversationResponse> createDirectConversation(@RequestBody Map<String, String> request) {
        String targetUserId = request.get("residentId");
        ChatConversationResponse conversation = chatService.getOrCreateDirectConversationDto(targetUserId);
        return ResponseEntity.ok(conversation);
    }

    @PostMapping("/messages")
    public ResponseEntity<ChatMessageResponse> sendMessage(@Valid @RequestBody ChatSendMessageRequest request) {
        MessageType type = request.getMessageType() == null ? MessageType.TEXT : request.getMessageType();
        ChatMessageResponse message = chatService.sendMessage(request.getConversationId(), request.getContent(), type);

        String destination = "/topic/chat." + request.getConversationId();
        messagingTemplate.convertAndSend(destination, message);

        return ResponseEntity.ok(message);
    }
}
