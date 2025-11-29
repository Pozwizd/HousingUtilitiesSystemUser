package org.spacelab.housingutilitiessystemuser.models.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.spacelab.housingutilitiessystemuser.entity.chat.MessageDeliveryStatus;
import org.spacelab.housingutilitiessystemuser.entity.chat.MessageType;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageResponse {
    private String id;
    private String conversationId;
    private String senderId;
    private String senderName;
    private MessageType messageType;
    private String content;
    private Instant createdAt;
    private Map<String, MessageDeliveryStatus> deliveryStatuses;
}
