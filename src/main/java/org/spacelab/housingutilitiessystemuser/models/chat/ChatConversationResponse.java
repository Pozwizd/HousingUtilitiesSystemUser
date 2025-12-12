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
    String participantId; // Chairman ID для presence tracking
    String name; // Имя собеседника (Chairman)
    String avatar;
    String lastMessage;
    String lastMessageTime;
    boolean isOnline;
}
