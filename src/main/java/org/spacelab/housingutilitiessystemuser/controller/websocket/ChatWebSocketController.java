package org.spacelab.housingutilitiessystemuser.controller.websocket;

import lombok.RequiredArgsConstructor;
import org.spacelab.housingutilitiessystemuser.dto.ChatMessageDto;
import org.spacelab.housingutilitiessystemuser.dto.SidebarUpdateDto;
import org.spacelab.housingutilitiessystemuser.entity.chat.MessageType;
import org.spacelab.housingutilitiessystemuser.service.ChatService;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    // --- 1. ВЕБСОКЕТ ДЛЯ ОТКРЫТОГО ЧАТА ---
    // Задача: Просто переслать сообщение в комнату

    @MessageMapping("/chat/{chatId}/sendMessage")
    @SendTo("/topic/chat/{chatId}")
    public ChatMessageDto sendMessage(
            @DestinationVariable String chatId,
            @Payload ChatMessageDto message) {
        // 1. Save to DB
        var savedMessage = chatService.sendMessage(chatId, message.getContent(), MessageType.TEXT);

        // 2. Prepare response DTO
        ChatMessageDto responseDto = ChatMessageDto.builder()
                .id(savedMessage.getId())
                .conversationId(savedMessage.getConversationId())
                .senderId(savedMessage.getSenderId())
                .senderName(savedMessage.getSenderName())
                .content(savedMessage.getContent())
                .createdAt(savedMessage.getCreatedAt())
                .build();

        // 3. Send sidebar update
        // Note: In a real app, this should be targeted to specific users.
        // For now, we broadcast to /topic/sidebar as per the controller's initial
        // design.
        SidebarUpdateDto sidebarUpdate = SidebarUpdateDto.builder()
                .conversationId(chatId)
                .lastMessagePreview(savedMessage.getContent()) // Simple preview
                .lastMessageAt(savedMessage.getCreatedAt())
                .unreadCount(0) // This is tricky to calculate for everyone in a broadcast
                .build();

        messagingTemplate.convertAndSend("/topic/sidebar", sidebarUpdate);

        return responseDto; // Sends to /topic/chat/{chatId}
    }

    // --- 2. ВЕБСОКЕТ ДЛЯ БОКОВОЙ ПАНЕЛИ ---
    // Задача: Обновить превью (последнее сообщение) в списке чатов

    @MessageMapping("/chat/updateSidebar")
    @SendTo("/topic/sidebar")
    public SidebarUpdateDto updateSidebar(
            @Payload SidebarUpdateDto update) {
        // Логики тут может быть минимум, это просто ретранслятор
        // Можно добавить timestamp сервером, чтобы время было точным
        // update.setTimestamp(LocalDateTime.now().toString());

        return update; // Улетает подписчикам /topic/sidebar
    }
}
