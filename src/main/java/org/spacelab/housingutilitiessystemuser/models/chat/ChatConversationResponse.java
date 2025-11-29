package org.spacelab.housingutilitiessystemuser.models.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.spacelab.housingutilitiessystemuser.entity.chat.ConversationType;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationResponse {
    private String id;
    private ConversationType type;
    private String houseId;
    private String currentUserId;
    private List<ChatParticipantResponse> participants;
    private String lastMessagePreview;
    private Instant lastMessageAt;
    private int unreadCount;
    private Map<String, Integer> unreadCounters;
}
