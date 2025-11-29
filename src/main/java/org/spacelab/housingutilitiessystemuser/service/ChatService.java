package org.spacelab.housingutilitiessystemuser.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
import org.spacelab.housingutilitiessystemuser.entity.Role;
import org.spacelab.housingutilitiessystemuser.entity.User;
import org.spacelab.housingutilitiessystemuser.entity.chat.ChatMessage;
import org.spacelab.housingutilitiessystemuser.entity.chat.Conversation;
import org.spacelab.housingutilitiessystemuser.entity.chat.ConversationParticipant;
import org.spacelab.housingutilitiessystemuser.entity.chat.ConversationType;
import org.spacelab.housingutilitiessystemuser.entity.chat.MessageDeliveryStatus;
import org.spacelab.housingutilitiessystemuser.entity.chat.MessageType;
import org.spacelab.housingutilitiessystemuser.exception.OperationException;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatConversationResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatMessageResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatParticipantResponse;
import org.spacelab.housingutilitiessystemuser.repository.UserRepository;
import org.spacelab.housingutilitiessystemuser.repository.chat.ChatMessageRepository;
import org.spacelab.housingutilitiessystemuser.repository.chat.ConversationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatResidentResponse;
import org.spacelab.housingutilitiessystemuser.entity.Chairman;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private static final int LAST_MESSAGE_PREVIEW_LIMIT = 120;

    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;
    private final org.spacelab.housingutilitiessystemuser.repository.ChairmanRepository chairmanRepository;

    /**
     * Возвращает список чатов пользователя, отсортированных по последнему
     * сообщению.
     */
    public List<Conversation> getConversationsForCurrentUser() {
        return conversationRepository.findAllByParticipant(getCurrentUser().getId());
    }

    public List<ChatConversationResponse> getConversationsForCurrentUserDto() {
        User user = getCurrentUser();
        return conversationRepository.findAllByParticipant(user.getId()).stream()
                .map(conversation -> toConversationResponse(conversation, user.getId()))
                .collect(Collectors.toList());
    }

    public ChatResidentResponse getChairmanForCurrentUser() {
        User user = getCurrentUser();
        if (user.getHouse() == null) {
            throw new OperationException("получении председателя", "У пользователя не указан дом",
                    HttpStatus.BAD_REQUEST);
        }
        Chairman chairman = chairmanRepository.findByHouseId(user.getHouse().getId())
                .orElseThrow(() -> new OperationException("получении председателя", "Председатель не найден",
                        HttpStatus.NOT_FOUND));

        return ChatResidentResponse.builder()
                .id(chairman.getId())
                .fullName(chairman.getFullName())
                .email(chairman.getEmail())
                .phone(chairman.getPhone())
                .photo(chairman.getPhoto())
                .build();
    }

    public List<ChatResidentResponse> getResidentsForCurrentUser() {
        User user = getCurrentUser();
        if (user.getHouse() == null) {
            return Collections.emptyList();
        }
        return userRepository.findAllByHouseId(user.getHouse().getId()).stream()
                .filter(u -> !u.getId().equals(user.getId()))
                .map(u -> ChatResidentResponse.builder()
                        .id(u.getId())
                        .fullName(u.getFullName())
                        .apartmentNumber(u.getApartmentNumber())
                        .phone(u.getPhone())
                        .email(u.getEmail())
                        .photo(u.getPhoto())
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * Находит или создаёт прямой чат между текущим пользователем и другим
     * пользователем.
     */
    public Conversation getOrCreateDirectConversation(String targetUserId) {
        User currentUser = getCurrentUser();
        User targetUser = findUserById(targetUserId);

        // TODO: Добавить проверку, что пользователи могут общаться (например, живут в
        // одном доме)
        // verifySameHouse(currentUser, targetUser);

        String houseId = "default"; // TODO: Получать реальный ID дома
        if (currentUser.getHouse() != null) {
            houseId = currentUser.getHouse().getId();
        }

        Optional<Conversation> existing = conversationRepository
                .findDirectByHouseAndParticipants(houseId, currentUser.getId(), targetUser.getId());

        if (existing.isPresent()) {
            return existing.get();
        }

        ConversationParticipant currentParticipant = buildParticipant(currentUser.getId(), currentUser.getFullName(),
                currentUser.getPhoto(), currentUser.getRole(), true, Instant.now());
        ConversationParticipant targetParticipant = buildParticipant(targetUser.getId(), targetUser.getFullName(),
                targetUser.getPhoto(), targetUser.getRole(), false, null);

        Map<String, Integer> unreadCounters = new HashMap<>();
        unreadCounters.put(currentUser.getId(), 0);
        unreadCounters.put(targetUser.getId(), 0);

        Conversation conversation = Conversation.builder()
                .type(ConversationType.DIRECT)
                .houseId(houseId)
                .participants(new ArrayList<>(List.of(currentParticipant, targetParticipant)))
                .unreadCounters(unreadCounters)
                .lastMessageAt(Instant.now())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        Conversation saved = conversationRepository.save(conversation);
        log.info("Создан новый чат {} между {} и {}", saved.getId(), currentUser.getId(), targetUser.getId());
        return saved;
    }

    public ChatConversationResponse getOrCreateDirectConversationDto(String targetUserId) {
        var conversation = getOrCreateDirectConversation(targetUserId);
        return toConversationResponse(conversation, getCurrentUser().getId());
    }

    /**
     * Отправляет сообщение текущего пользователя в указанный чат.
     */
    public ChatMessage sendMessageAsUser(String conversationId, String content, MessageType messageType) {
        User user = getCurrentUser();
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new OperationException("отправке сообщения",
                        "Чат с ID " + conversationId + " не найден", HttpStatus.NOT_FOUND));

        // проверяем, что пользователь участвует в беседе
        boolean participant = conversation.getParticipants().stream()
                .anyMatch(part -> Objects.equals(part.getUserId(), user.getId()));
        if (!participant) {
            throw new OperationException("отправке сообщения",
                    "У пользователя нет доступа к этому чату", HttpStatus.FORBIDDEN);
        }

        if (content == null || content.trim().isEmpty()) {
            throw new OperationException("отправке сообщения",
                    "Сообщение не может быть пустым", HttpStatus.BAD_REQUEST);
        }

        MessageType resolvedType = messageType == null ? MessageType.TEXT : messageType;
        Instant now = Instant.now();
        ChatMessage message = ChatMessage.builder()
                .conversationId(conversation.getId())
                .houseId(conversation.getHouseId())
                .senderId(user.getId())
                .senderName(user.getFullName())
                .messageType(resolvedType)
                .content(content)
                .deliveryStatuses(initialDeliveryStatuses(conversation, user.getId()))
                .createdAt(now)
                .build();

        ChatMessage savedMessage = chatMessageRepository.save(message);

        updateConversationMetadata(conversation, content, now, user.getId());
        conversationRepository.save(conversation);

        log.debug("Пользователь {} отправил сообщение {} в чат {}", user.getId(), savedMessage.getId(), conversationId);
        return savedMessage;
    }

    public Conversation getConversationForCurrentUser(String conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new OperationException("получении чата",
                        "Чат с ID " + conversationId + " не найден", HttpStatus.NOT_FOUND));

        User user = getCurrentUser();
        verifyParticipant(conversation, user.getId());
        return conversation;
    }

    public List<ChatMessage> getMessages(String conversationId) {
        Conversation conversation = getConversationForCurrentUser(conversationId);
        List<ChatMessage> messages = chatMessageRepository.findLatestByConversationId(conversation.getId());
        Collections.reverse(messages);
        return messages;
    }

    public ChatConversationResponse getConversationResponse(String conversationId) {
        Conversation conversation = getConversationForCurrentUser(conversationId);
        return toConversationResponse(conversation, getCurrentUser().getId());
    }

    public List<ChatMessageResponse> getMessagesResponses(String conversationId) {
        return getMessages(conversationId).stream()
                .map(this::toMessageResponse)
                .collect(Collectors.toList());
    }

    public ChatMessageResponse sendMessage(String conversationId, String content, MessageType messageType) {
        ChatMessage message = sendMessageAsUser(conversationId, content, messageType);
        return toMessageResponse(message);
    }

    private Map<String, MessageDeliveryStatus> initialDeliveryStatuses(Conversation conversation, String senderId) {
        Map<String, MessageDeliveryStatus> statuses = new HashMap<>();
        conversation.getParticipants().forEach(participant -> statuses.put(participant.getUserId(),
                Objects.equals(participant.getUserId(), senderId)
                        ? MessageDeliveryStatus.READ
                        : MessageDeliveryStatus.SENT));
        return statuses;
    }

    private void updateConversationMetadata(Conversation conversation, String content, Instant timestamp,
            String senderId) {
        conversation.setLastMessageAt(timestamp);
        conversation.setUpdatedAt(timestamp);
        conversation.setLastMessagePreview(buildPreview(content));

        Map<String, Integer> counters = conversation.getUnreadCounters();
        if (counters == null) {
            counters = new HashMap<>();
            conversation.setUnreadCounters(counters);
        }

        // Ensure all participants are tracked
        Map<String, Integer> finalCounters = counters;
        conversation.getParticipants().forEach(participant -> finalCounters.putIfAbsent(participant.getUserId(), 0));

        for (String participantId : counters.keySet()) {
            if (!Objects.equals(participantId, senderId)) {
                counters.put(participantId, counters.getOrDefault(participantId, 0) + 1);
            } else {
                counters.put(participantId, 0);
            }
        }
    }

    private String buildPreview(String content) {
        if (content == null) {
            return null;
        }
        return content.length() <= LAST_MESSAGE_PREVIEW_LIMIT
                ? content
                : content.substring(0, LAST_MESSAGE_PREVIEW_LIMIT) + "…";
    }

    private void verifyParticipant(Conversation conversation, String userId) {
        boolean participant = conversation.getParticipants().stream()
                .anyMatch(participant1 -> Objects.equals(participant1.getUserId(), userId));
        if (!participant) {
            throw new OperationException("доступе к чату",
                    "Пользователь не является участником беседы", HttpStatus.FORBIDDEN);
        }
    }

    private ConversationParticipant buildParticipant(String userId,
            String fullName,
            String avatarUrl,
            Role role,
            boolean online,
            Instant lastActiveAt) {
        return ConversationParticipant.builder()
                .userId(userId)
                .fullName(fullName)
                .avatarUrl(avatarUrl)
                .role(role)
                .online(online)
                .lastActiveAt(lastActiveAt)
                .build();
    }

    private User findUserById(String userId) {
        try {
            ObjectId objectId = new ObjectId(userId);
            return userRepository.findById(userId)
                    .orElseThrow(() -> new OperationException("создании чата",
                            "Пользователь с ID " + userId + " не найден", HttpStatus.NOT_FOUND));
        } catch (IllegalArgumentException ex) {
            throw new OperationException("создании чата",
                    "Некорректный идентификатор пользователя", HttpStatus.BAD_REQUEST);
        }
    }

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new OperationException("работе с чатом", "Аутентификация не выполнена", HttpStatus.UNAUTHORIZED);
        }

        String login = authentication.getName();
        return userRepository.findByEmail(login)
                .orElseThrow(() -> new OperationException("работе с чатом",
                        "Пользователь " + login + " не найден", HttpStatus.UNAUTHORIZED));
    }

    private ChatConversationResponse toConversationResponse(Conversation conversation, String currentUserId) {
        List<ChatParticipantResponse> participants = conversation.getParticipants().stream()
                .map(this::toParticipantResponse)
                .collect(Collectors.toList());

        int unreadCount = conversation.getUnreadCounters() == null
                ? 0
                : conversation.getUnreadCounters().getOrDefault(currentUserId, 0);

        return ChatConversationResponse.builder()
                .id(conversation.getId())
                .type(conversation.getType())
                .houseId(conversation.getHouseId())
                .currentUserId(currentUserId)
                .participants(participants)
                .lastMessagePreview(conversation.getLastMessagePreview())
                .lastMessageAt(conversation.getLastMessageAt())
                .unreadCount(unreadCount)
                .unreadCounters(conversation.getUnreadCounters())
                .build();
    }

    private ChatParticipantResponse toParticipantResponse(ConversationParticipant participant) {
        return ChatParticipantResponse.builder()
                .userId(participant.getUserId())
                .fullName(participant.getFullName())
                .avatarUrl(participant.getAvatarUrl())
                .role(participant.getRole())
                .online(participant.isOnline())
                .lastActiveAt(participant.getLastActiveAt())
                .build();
    }

    private ChatMessageResponse toMessageResponse(ChatMessage message) {
        return ChatMessageResponse.builder()
                .id(message.getId())
                .conversationId(message.getConversationId())
                .senderId(message.getSenderId())
                .senderName(message.getSenderName())
                .messageType(message.getMessageType())
                .content(message.getContent())
                .createdAt(message.getCreatedAt())
                .deliveryStatuses(message.getDeliveryStatuses())
                .build();
    }
}
