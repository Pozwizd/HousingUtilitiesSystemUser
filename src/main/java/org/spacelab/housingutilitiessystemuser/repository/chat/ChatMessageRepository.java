package org.spacelab.housingutilitiessystemuser.repository.chat;

import org.spacelab.housingutilitiessystemuser.entity.chat.ChatMessage;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;

public interface ChatMessageRepository extends MongoRepository<ChatMessage, String> {

    @Query(value = "{conversationId: ?0}", sort = "{createdAt: -1}")
    List<ChatMessage> findLatestByConversationId(String conversationId);
}
