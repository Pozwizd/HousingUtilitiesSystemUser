package org.spacelab.housingutilitiessystemuser.entity.chat;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.spacelab.housingutilitiessystemuser.entity.Chairman;
import org.spacelab.housingutilitiessystemuser.entity.User;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DocumentReference;

import java.time.Instant;
import java.util.Set;

/**
 * Диалог между Chairman и User.
 * Используется та же схема что и в Chairman модуле для совместимости.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "conversation")
public class Conversation {
    @Id
    private String id;

    @DocumentReference(lazy = true)
    @JsonManagedReference
    private Chairman chairman;

    @DocumentReference(lazy = true)
    @JsonManagedReference
    private User user;

    @Indexed
    @DocumentReference(lazy = true)
    @JsonManagedReference
    private Set<ChatMessage> messages;

    @CreatedDate
    private Instant createdAt;

    private Instant updatedAt;
}
