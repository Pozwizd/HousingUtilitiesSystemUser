package org.spacelab.housingutilitiessystemuser.models.chat.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Event DTO для Redis Pub/Sub коммуникации между модулями.
 * Используется для передачи событий чата (новые сообщения, онлайн-статус) между
 * User и Chairman модулями через Redis.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatEvent implements Serializable {

    /**
     * Тип события: MESSAGE_SENT, USER_ONLINE, USER_OFFLINE
     */
    private String eventType;

    /**
     * ID пользователя, который должен получить уведомление
     */
    private String targetUserId;

    /**
     * Роль целевого пользователя: CHAIRMAN или USER
     */
    private String targetUserRole;

    /**
     * ID беседы (для событий сообщений)
     */
    private String conversationId;

    /**
     * ID сообщения (для событий сообщений)
     */
    private String messageId;

    /**
     * ID отправителя сообщения
     */
    private String senderId;

    /**
     * Имя отправителя
     */
    private String senderName;

    /**
     * Аватар отправителя (путь к изображению)
     */
    private String senderAvatar;

    /**
     * Тип отправителя: CHAIRMAN или USER
     */
    private String senderType;

    /**
     * Превью последнего сообщения
     */
    private String lastMessage;

    /**
     * Время события
     */
    private Instant timestamp;

    /**
     * Статус онлайн (для событий присутствия)
     */
    private boolean isOnline;

    /**
     * Количество непрочитанных сообщений
     */
    private int unreadCount;
}
