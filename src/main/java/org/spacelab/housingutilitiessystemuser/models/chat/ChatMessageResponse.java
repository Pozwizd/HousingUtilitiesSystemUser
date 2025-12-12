package org.spacelab.housingutilitiessystemuser.models.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * DTO для исходящего сообщения, отправляемого клиенту.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageResponse {

    /** ID сообщения */
    private String id;

    /** ID диалога */
    private String conversationId;

    /** ID отправителя */
    private String senderId;

    /** Имя отправителя */
    private String senderName;

    /** Аватар отправителя (путь к изображению) */
    private String senderAvatar;

    /** Тип отправителя: "CHAIRMAN" или "USER" */
    private String senderType;

    /** Текст сообщения */
    private String content;

    /** Время отправки сообщения */
    private Instant timestamp;

    /** Флаг "своё сообщение" (true если отправитель - текущий пользователь) */
    private boolean isOwn;
}
