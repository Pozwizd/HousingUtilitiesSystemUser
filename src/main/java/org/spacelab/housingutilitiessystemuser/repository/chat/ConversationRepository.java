package org.spacelab.housingutilitiessystemuser.repository.chat;

import org.spacelab.housingutilitiessystemuser.entity.chat.Conversation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationRepository extends MongoRepository<Conversation, String> {

    // User хранится как ObjectId reference
    @Query(value = "{'user': ObjectId(?0)}", sort = "{updatedAt: -1}")
    List<Conversation> findByUser(String userId);

    // Chairman хранится как plain string
    @Query(value = "{'chairman': ?0}", sort = "{updatedAt: -1}")
    List<Conversation> findByChairman(String chairmanId);

    /**
     * Найти существующий диалог между председателем и пользователем.
     * Chairman = plain string, User = ObjectId
     */
    @Query("{'chairman': ?0, 'user': ObjectId(?1)}")
    Optional<Conversation> findByChairmanIdAndUserId(String chairmanId, String userId);
}
