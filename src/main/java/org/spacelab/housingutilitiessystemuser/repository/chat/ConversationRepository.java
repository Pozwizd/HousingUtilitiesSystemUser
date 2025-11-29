package org.spacelab.housingutilitiessystemuser.repository.chat;

import org.spacelab.housingutilitiessystemuser.entity.chat.Conversation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends MongoRepository<Conversation, String> {

    @Query(value = "{'participants.userId': ?0}", sort = "{lastMessageAt: -1}")
    List<Conversation> findAllByParticipant(String userId);

    @Query("{'type': 'DIRECT', 'houseId': ?0, 'participants': { $all: [ { $elemMatch: { userId: ?1 } }, { $elemMatch: { userId: ?2 } } ] }}")
    Optional<Conversation> findDirectByHouseAndParticipants(String houseId, String firstUserId, String secondUserId);
}
