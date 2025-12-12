package org.spacelab.housingutilitiessystemuser.repository.chat;

import org.spacelab.housingutilitiessystemuser.entity.chat.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatMessageRepository extends MongoRepository<ChatMessage, String> {

    /**
     * Получить сообщения диалога с пагинацией, отсортированные по времени создания
     * (новые первыми).
     * conversation хранится как ObjectId, не DBRef.
     */
    @Query(value = "{'conversation': ObjectId(?0)}", sort = "{'createdAt': -1}")
    List<ChatMessage> findByConversationId(String conversationId, Pageable pageable);

    /**
     * Получить последнее сообщение диалога.
     */
    @Query(value = "{'conversation': ObjectId(?0)}", sort = "{'createdAt': -1}")
    List<ChatMessage> findLatestByConversationId(String conversationId);
}
