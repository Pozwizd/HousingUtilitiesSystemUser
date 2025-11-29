package org.spacelab.housingutilitiessystemuser.entity.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Builder.Default;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "conversations")
@CompoundIndexes({
        @CompoundIndex(name = "conversation_type_house_idx", def = "{type:1, houseId:1}"),
        @CompoundIndex(name = "conversation_active_idx", def = "{lastMessageAt:-1}"),
        @CompoundIndex(name = "conversation_participants_idx", def = "{'participants.userId':1}")
})
public class Conversation {
    @Id
    private String id;

    private ConversationType type;

    @Indexed
    private String houseId;

    @Default
    private List<ConversationParticipant> participants = new ArrayList<>();

    @Default
    private Map<String, Integer> unreadCounters = new HashMap<>();

    private String lastMessagePreview;

    @Indexed
    private Instant lastMessageAt;

    @CreatedDate
    private Instant createdAt;

    private Instant updatedAt;
}
