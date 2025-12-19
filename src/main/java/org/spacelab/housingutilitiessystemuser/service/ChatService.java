package org.spacelab.housingutilitiessystemuser.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.spacelab.housingutilitiessystemuser.entity.Chairman;
import org.spacelab.housingutilitiessystemuser.entity.User;
import org.spacelab.housingutilitiessystemuser.entity.chat.ChatMessage;
import org.spacelab.housingutilitiessystemuser.entity.chat.Conversation;
import org.spacelab.housingutilitiessystemuser.exception.OperationException;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatContactResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatConversationResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatMessageResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.ChatSidebarResponse;
import org.spacelab.housingutilitiessystemuser.models.chat.event.ChatEvent;
import org.spacelab.housingutilitiessystemuser.repository.ChairmanRepository;
import org.spacelab.housingutilitiessystemuser.repository.UserRepository;
import org.spacelab.housingutilitiessystemuser.repository.chat.ChatMessageRepository;
import org.spacelab.housingutilitiessystemuser.repository.chat.ConversationRepository;
import org.spacelab.housingutilitiessystemuser.service.chat.ChatEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Сервис чата для User модуля.
 * Использует новую схему: участники хранятся в User/Chairman.conversations,
 * информация об участниках определяется через ChatMessage.senderId/senderType.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

        private final ConversationRepository conversationRepository;
        private final ChatMessageRepository chatMessageRepository;
        private final UserRepository userRepository;
        private final ChairmanRepository chairmanRepository;
        private final ChatEventPublisher chatEventPublisher;

        /**
         * Получить текущего аутентифицированного User.
         */
        public User getCurrentUser() {
                Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
                if (authentication == null || !authentication.isAuthenticated()) {
                        throw new OperationException("работе с чатом", "Аутентификация не выполнена",
                                        HttpStatus.UNAUTHORIZED);
                }

                String login = authentication.getName();
                return userRepository.findByEmail(login)
                                .orElseThrow(() -> new OperationException("работе с чатом",
                                                "Пользователь " + login + " не найден", HttpStatus.UNAUTHORIZED));
        }

        /**
         * Получить сайдбар чата.
         */
        public ChatSidebarResponse getChatSidebar() {
                User user = getCurrentUser();
                log.debug("Building chat sidebar for user: {}", user.getId());

                // 1. Получить все диалоги пользователя из его сущности
                Set<Conversation> conversations = user.getConversations();
                if (conversations == null) {
                        conversations = new HashSet<>();
                }
                log.debug("Found {} conversations for user", conversations.size());

                // 2. Преобразовать диалоги в DTO (участники определяются через сообщения)
                List<ChatConversationResponse> conversationResponses = conversations.stream()
                                .map(conv -> toConversationResponse(conv, user.getId()))
                                .sorted((c1, c2) -> {
                                        // Сортировка по времени последнего сообщения (новые первыми)
                                        String t1 = c1.getLastMessageTime();
                                        String t2 = c2.getLastMessageTime();
                                        if (t1 == null || t1.isEmpty())
                                                return 1;
                                        if (t2 == null || t2.isEmpty())
                                                return -1;
                                        return t2.compareTo(t1);
                                })
                                .collect(Collectors.toList());

                // 3. Собрать ID участников из диалогов (для фильтрации контактов)
                Set<String> participantsInConversations = new HashSet<>();
                for (Conversation conv : conversations) {
                        String otherId = getOtherParticipantId(conv, user.getId());
                        if (otherId != null) {
                                participantsInConversations.add(otherId);
                        }
                }

                // 4. Получить Chairman дома пользователя (если нет диалога с ним)
                ChatContactResponse chairman = null;
                if (user.getHouse() != null) {
                        chairman = chairmanRepository.findByHouseId(user.getHouse().getId())
                                        .filter(ch -> !participantsInConversations.contains(ch.getId()))
                                        .map(ch -> ChatContactResponse.builder()
                                                        .id(ch.getId())
                                                        .name(ch.getFullName())
                                                        .avatar(ch.getPhoto())
                                                        .isOnline(ch.isOnline())
                                                        .participantType("CHAIRMAN")
                                                        .build())
                                        .orElse(null);
                }

                // 5. Получить других жителей дома (без тех кто уже в диалогах)
                List<ChatContactResponse> contacts = new ArrayList<>();
                if (user.getHouse() != null) {
                        contacts = userRepository.findByHouse(user.getHouse()).stream()
                                        .filter(u -> !u.getId().equals(user.getId()))
                                        .filter(u -> "ACTIVE".equals(u.getStatus())) // Только активные пользователи
                                        .filter(u -> !participantsInConversations.contains(u.getId()))
                                        .map(u -> ChatContactResponse.builder()
                                                        .id(u.getId())
                                                        .name(u.getFullName())
                                                        .avatar(u.getPhoto())
                                                        .isOnline(u.isOnline())
                                                        .participantType("USER")
                                                        .build())
                                        .collect(Collectors.toList());
                }

                return ChatSidebarResponse.builder()
                                .chatConversationResponses(conversationResponses)
                                .chairman(chairman)
                                .chatContactResponses(contacts)
                                .build();
        }

        /**
         * Отправить сообщение в диалог.
         */
        public ChatMessageResponse sendMessage(String conversationId, String content, User sender) {
                log.debug("Sending message to conversation {}: {}", conversationId, content);

                // 1. Найти диалог
                Conversation conversation = conversationRepository.findById(conversationId)
                                .orElseThrow(() -> new OperationException("отправке сообщения",
                                                "Диалог не найден: " + conversationId, HttpStatus.NOT_FOUND));

                // 2. Проверить что User участвует в диалоге (диалог есть в его conversations)
                if (sender.getConversations() == null ||
                                !sender.getConversations().stream().anyMatch(c -> c.getId().equals(conversationId))) {
                        throw new OperationException("отправке сообщения",
                                        "Нет доступа к диалогу", HttpStatus.FORBIDDEN);
                }

                // 3. Создать и сохранить сообщение
                ChatMessage message = ChatMessage.builder()
                                .conversation(conversation)
                                .content(content)
                                .senderId(sender.getId())
                                .senderType("USER")
                                .createdAt(Instant.now())
                                .build();

                ChatMessage savedMessage = chatMessageRepository.save(message);
                log.info("✅ Message saved: {}", savedMessage.getId());

                // 4. Обновить время последнего сообщения в диалоге
                conversation.setUpdatedAt(Instant.now());
                conversationRepository.save(conversation);

                // 5. Найти получателя через сообщения и отправить событие
                String recipientId = getOtherParticipantId(conversation, sender.getId());
                String recipientType = getOtherParticipantType(conversation, sender.getId());

                if (recipientId != null && "CHAIRMAN".equals(recipientType)) {
                        chairmanRepository.findById(recipientId).ifPresent(chairman -> {
                                if (chairman.isOnline()) {
                                        log.info("📨 Recipient {} is online, publishing event via Redis",
                                                        chairman.getLogin());
                                        ChatEvent event = buildChatEventForChairman(savedMessage, chairman, sender);
                                        chatEventPublisher.publishMessageEvent(event);
                                }
                        });
                } else if (recipientId != null && "USER".equals(recipientType)) {
                        userRepository.findById(recipientId).ifPresent(targetUser -> {
                                if (targetUser.isOnline()) {
                                        log.info("📨 Recipient {} is online, publishing event via Redis",
                                                        targetUser.getEmail());
                                        ChatEvent event = buildChatEventForUser(savedMessage, targetUser, sender);
                                        chatEventPublisher.publishMessageEvent(event);
                                }
                        });
                }

                return toMessageResponse(savedMessage, sender.getId());
        }

        /**
         * Создать или получить существующий диалог с участником.
         * 
         * @param targetId   ID целевого участника (Chairman или User)
         * @param targetType "CHAIRMAN" или "USER"
         */
        public Conversation getOrCreateConversation(String targetId, String targetType) {
                User currentUser = getCurrentUser();

                // Проверить существует ли диалог с этим участником
                Set<Conversation> myConversations = currentUser.getConversations();
                if (myConversations != null) {
                        for (Conversation conv : myConversations) {
                                String otherId = getOtherParticipantId(conv, currentUser.getId());
                                if (targetId.equals(otherId)) {
                                        log.debug("Found existing conversation with {}", targetId);
                                        return conv;
                                }
                        }
                }

                // Создать новый диалог
                log.info("Creating new conversation between user {} and {} {}",
                                currentUser.getId(), targetType, targetId);

                Conversation newConversation = Conversation.builder()
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                Conversation savedConversation = conversationRepository.save(newConversation);

                // Добавить диалог текущему пользователю
                if (currentUser.getConversations() == null) {
                        currentUser.setConversations(new HashSet<>());
                }
                currentUser.getConversations().add(savedConversation);
                userRepository.save(currentUser);

                // Добавить диалог целевому участнику
                if ("CHAIRMAN".equals(targetType)) {
                        Chairman target = chairmanRepository.findById(targetId)
                                        .orElseThrow(() -> new OperationException("создании диалога",
                                                        "Председатель не найден: " + targetId, HttpStatus.NOT_FOUND));
                        if (target.getConversations() == null) {
                                target.setConversations(new HashSet<>());
                        }
                        target.getConversations().add(savedConversation);
                        chairmanRepository.save(target);
                } else {
                        User target = userRepository.findById(targetId)
                                        .orElseThrow(() -> new OperationException("создании диалога",
                                                        "Пользователь не найден: " + targetId, HttpStatus.NOT_FOUND));
                        if (target.getConversations() == null) {
                                target.setConversations(new HashSet<>());
                        }
                        target.getConversations().add(savedConversation);
                        userRepository.save(target);
                }

                // Создать первое системное сообщение для определения участников
                ChatMessage initMessage = ChatMessage.builder()
                                .conversation(savedConversation)
                                .content("")
                                .senderId(targetId)
                                .senderType(targetType)
                                .createdAt(Instant.now())
                                .build();
                chatMessageRepository.save(initMessage);

                return savedConversation;
        }

        /**
         * Получить сообщения диалога с пагинацией.
         */
        public List<ChatMessageResponse> getConversationMessages(String conversationId, int limit) {
                log.info("📥 Loading messages for conversation: {}, limit: {}", conversationId, limit);

                User user = getCurrentUser();

                // Проверить доступ к диалогу
                if (user.getConversations() == null ||
                                !user.getConversations().stream().anyMatch(c -> c.getId().equals(conversationId))) {
                        throw new OperationException("загрузке сообщений",
                                        "Нет доступа к диалогу", HttpStatus.FORBIDDEN);
                }

                // Загрузить сообщения
                List<ChatMessage> messages = chatMessageRepository.findByConversationId(
                                conversationId, PageRequest.of(0, limit));

                log.info("📨 Found {} messages for conversation {}", messages.size(), conversationId);

                // Развернуть список чтобы старые были первыми
                Collections.reverse(messages);

                // Фильтровать пустые системные сообщения
                return messages.stream()
                                .filter(msg -> msg.getContent() != null && !msg.getContent().isEmpty())
                                .map(msg -> toMessageResponse(msg, user.getId()))
                                .collect(Collectors.toList());
        }

        /**
         * Получить информацию о диалоге.
         */
        public ChatConversationResponse getConversationInfo(String conversationId) {
                User user = getCurrentUser();

                Conversation conversation = conversationRepository.findById(conversationId)
                                .orElseThrow(() -> new OperationException("получении диалога",
                                                "Диалог не найден: " + conversationId, HttpStatus.NOT_FOUND));

                // Проверить доступ
                if (user.getConversations() == null ||
                                !user.getConversations().stream().anyMatch(c -> c.getId().equals(conversationId))) {
                        throw new OperationException("получении диалога",
                                        "Нет доступа к диалогу", HttpStatus.FORBIDDEN);
                }

                return toConversationResponse(conversation, user.getId());
        }

        // === Helper методы ===

        /**
         * Получить ID другого участника диалога через сообщения.
         */
        private String getOtherParticipantId(Conversation conversation, String currentUserId) {
                List<ChatMessage> messages = chatMessageRepository.findLatestByConversationId(conversation.getId());
                return messages.stream()
                                .map(ChatMessage::getSenderId)
                                .filter(id -> !id.equals(currentUserId))
                                .findFirst()
                                .orElse(null);
        }

        /**
         * Получить тип другого участника диалога через сообщения.
         */
        private String getOtherParticipantType(Conversation conversation, String currentUserId) {
                List<ChatMessage> messages = chatMessageRepository.findLatestByConversationId(conversation.getId());
                return messages.stream()
                                .filter(msg -> !msg.getSenderId().equals(currentUserId))
                                .map(ChatMessage::getSenderType)
                                .findFirst()
                                .orElse(null);
        }

        /**
         * Преобразовать Conversation в DTO.
         */
        private ChatConversationResponse toConversationResponse(Conversation conversation, String currentUserId) {
                List<ChatMessage> lastMessages = chatMessageRepository.findLatestByConversationId(conversation.getId());
                ChatMessage lastMessage = lastMessages.isEmpty() ? null : lastMessages.get(0);

                // Найти другого участника
                String otherId = getOtherParticipantId(conversation, currentUserId);
                String otherType = getOtherParticipantType(conversation, currentUserId);

                String name = "Новый диалог";
                String avatar = null;
                boolean online = false;
                String participantType = otherType;

                if (otherId != null && "CHAIRMAN".equals(otherType)) {
                        Chairman ch = chairmanRepository.findById(otherId).orElse(null);
                        if (ch != null) {
                                name = ch.getFullName();
                                avatar = ch.getPhoto();
                                online = ch.isOnline();
                        }
                } else if (otherId != null && "USER".equals(otherType)) {
                        User u = userRepository.findById(otherId).orElse(null);
                        if (u != null) {
                                name = u.getFullName();
                                avatar = u.getPhoto();
                                online = u.isOnline();
                        }
                }

                return ChatConversationResponse.builder()
                                .id(conversation.getId())
                                .participantId(otherId)
                                .name(name)
                                .avatar(avatar)
                                .lastMessage(lastMessage != null ? lastMessage.getContent() : "")
                                .lastMessageTime(lastMessage != null ? lastMessage.getCreatedAt().toString() : "")
                                .isOnline(online)
                                .participantType(participantType)
                                .build();
        }

        /**
         * Преобразовать ChatMessage в DTO.
         */
        private ChatMessageResponse toMessageResponse(ChatMessage message, String currentUserId) {
                String senderName;
                String senderAvatar;

                if ("CHAIRMAN".equals(message.getSenderType())) {
                        Chairman chairman = chairmanRepository.findById(message.getSenderId()).orElse(null);
                        senderName = chairman != null ? chairman.getFullName() : "Председатель";
                        senderAvatar = chairman != null ? chairman.getPhoto() : null;
                } else {
                        User user = userRepository.findById(message.getSenderId()).orElse(null);
                        senderName = user != null ? user.getFullName() : "Пользователь";
                        senderAvatar = user != null ? user.getPhoto() : null;
                }

                boolean isOwn = message.getSenderId().equals(currentUserId);

                return ChatMessageResponse.builder()
                                .id(message.getId())
                                .conversationId(message.getConversation().getId())
                                .senderId(message.getSenderId())
                                .senderName(senderName)
                                .senderAvatar(senderAvatar)
                                .senderType(message.getSenderType())
                                .content(message.getContent())
                                .timestamp(message.getCreatedAt())
                                .isOwn(isOwn)
                                .build();
        }

        /**
         * Построить ChatEvent для Chairman.
         */
        private ChatEvent buildChatEventForChairman(ChatMessage message, Chairman recipient, User sender) {
                return ChatEvent.builder()
                                .eventType("MESSAGE_SENT")
                                .targetUserId(recipient.getId())
                                .targetUserRole("CHAIRMAN")
                                .conversationId(message.getConversation().getId())
                                .messageId(message.getId())
                                .senderId(sender.getId())
                                .senderName(sender.getFullName())
                                .senderAvatar(sender.getPhoto())
                                .senderType("USER")
                                .lastMessage(message.getContent())
                                .timestamp(message.getCreatedAt())
                                .isOnline(sender.isOnline())
                                .build();
        }

        /**
         * Построить ChatEvent для User.
         */
        private ChatEvent buildChatEventForUser(ChatMessage message, User recipient, User sender) {
                return ChatEvent.builder()
                                .eventType("MESSAGE_SENT")
                                .targetUserId(recipient.getId())
                                .targetUserRole("USER")
                                .conversationId(message.getConversation().getId())
                                .messageId(message.getId())
                                .senderId(sender.getId())
                                .senderName(sender.getFullName())
                                .senderAvatar(sender.getPhoto())
                                .senderType("USER")
                                .lastMessage(message.getContent())
                                .timestamp(message.getCreatedAt())
                                .isOnline(sender.isOnline())
                                .build();
        }
}
