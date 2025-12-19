package org.spacelab.housingutilitiessystemuser.models.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO для диалога в sidebar и для информации о диалоге.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationResponse {
    String id;
    String participantId; // ID собеседника (Chairman или User)
    String name; // Имя собеседника
    String avatar;
    String lastMessage;
    String lastMessageTime;
    boolean isOnline;
    String participantType; // "CHAIRMAN" или "USER"
}
