package org.spacelab.housingutilitiessystemuser.entity.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Builder.Default;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "messages")
@CompoundIndex(name = "message_conversation_ts_idx", def = "{conversationId:1, createdAt:-1}")
public class ChatMessage {
    @Id
    private String id;

    @Indexed
    private String conversationId;

    @Indexed
    private String houseId;

    private String senderId;
    private String senderName;
    private MessageType messageType;
    private String content;

    @Default
    private Map<String, MessageDeliveryStatus> deliveryStatuses = new HashMap<>();

    @CreatedDate
    private Instant createdAt;
}
