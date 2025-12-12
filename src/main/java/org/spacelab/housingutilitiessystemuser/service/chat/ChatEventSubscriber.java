package org.spacelab.housingutilitiessystemuser.service.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.spacelab.housingutilitiessystemuser.entity.User;
import org.spacelab.housingutilitiessystemuser.models.chat.event.ChatEvent;
import org.spacelab.housingutilitiessystemuser.repository.UserRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Подписчик Redis Pub/Sub для получения событий чата от других модулей.
 * Когда Chairman модуль отправляет сообщение User'у, этот сервис получает
 * событие через Redis и пересылает его через WebSocket если User онлайн.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatEventSubscriber {

    private final SimpMessagingTemplate messagingTemplate;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    /**
     * Обрабатывает события о новых сообщениях из Redis канала 'chat_events'.
     * Проверяет, является ли целевой пользователь User'ом и онлайн ли он,
     * затем отправляет WebSocket обновление для sidebar.
     *
     * @param message JSON-сообщение из Redis
     */
    public void handleMessage(String message) {
        try {
            log.debug("Received message event from Redis: {}", message);
            ChatEvent event = objectMapper.readValue(message, ChatEvent.class);

            // Проверяем, предназначено ли сообщение для User (не CHAIRMAN)
            if ("CHAIRMAN".equals(event.getTargetUserRole())) {
                log.debug("Event for Chairman, skipping in User module. TargetRole: {}", event.getTargetUserRole());
                return;
            }

            // Ищем User по ID
            Optional<User> userOpt = userRepository.findById(event.getTargetUserId());
            if (userOpt.isEmpty()) {
                log.warn("User not found for ID: {}", event.getTargetUserId());
                return;
            }

            User user = userOpt.get();

            // Проверяем, онлайн ли User
            if (!user.isOnline()) {
                log.debug("User {} is offline, skipping WebSocket notification", user.getLogin());
                return;
            }

            // Определяем username для WebSocket
            String username = user.getLogin() != null ? user.getLogin() : user.getEmail();

            // Отправляем обновление через WebSocket в персональную очередь
            log.info("📨 Sending sidebar update to User {} via WebSocket", username);
            messagingTemplate.convertAndSendToUser(
                    username,
                    "/queue/sidebar",
                    event);

            // ДОБАВЛЕНО: Broadcast сообщение в топик чата для тех, у кого чат открыт
            if (event.getConversationId() != null && "MESSAGE_SENT".equals(event.getEventType())) {
                log.info("📨 Broadcasting message to /topic/chat/{}", event.getConversationId());

                // Создаём DTO сообщения для отображения в чате (HashMap вместо Map.of -
                // допускает null)
                java.util.Map<String, Object> chatMessageResponse = new java.util.HashMap<>();
                chatMessageResponse.put("id", java.util.UUID.randomUUID().toString());
                chatMessageResponse.put("conversationId", event.getConversationId());
                chatMessageResponse.put("senderId", event.getSenderId());
                chatMessageResponse.put("senderName", event.getSenderName());
                chatMessageResponse.put("senderAvatar", event.getSenderAvatar());
                chatMessageResponse.put("senderType", "CHAIRMAN");
                chatMessageResponse.put("content", event.getLastMessage());
                chatMessageResponse.put("timestamp",
                        event.getTimestamp() != null ? event.getTimestamp().toString() : null);
                chatMessageResponse.put("isOwn", false);

                messagingTemplate.convertAndSend(
                        "/topic/chat/" + event.getConversationId(),
                        chatMessageResponse);
            }

        } catch (Exception e) {
            log.error("❌ Failed to handle message event from Redis: {}", e.getMessage(), e);
        }
    }

    /**
     * Обрабатывает события о изменении статуса присутствия из Redis канала
     * 'presence_events'.
     * Обновляет UI User'а когда другой пользователь или Chairman становится
     * онлайн/офлайн.
     *
     * @param message JSON-сообщение из Redis
     */
    public void handlePresence(String message) {
        try {
            log.debug("Received presence event from Redis: {}", message);
            ChatEvent event = objectMapper.readValue(message, ChatEvent.class);

            // Отправляем всем онлайн User'ам обновление статуса пользователя
            // Используем broadcast топик для уведомления об изменении статуса
            messagingTemplate.convertAndSend("/topic/presence", event);

            log.info("📡 Broadcasted presence event: userId={} is now {}",
                    event.getTargetUserId(), event.isOnline() ? "ONLINE" : "OFFLINE");

        } catch (Exception e) {
            log.error("❌ Failed to handle presence event from Redis: {}", e.getMessage(), e);
        }
    }
}
