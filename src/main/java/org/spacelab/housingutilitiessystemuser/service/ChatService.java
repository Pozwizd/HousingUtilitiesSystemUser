package org.spacelab.housingutilitiessystemuser.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Сервис чата для User модуля.
 * Использует ту же схему данных что и Chairman модуль.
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
         * Для User: показывает диалоги с Chairman, самого Chairman и других жителей
         * дома.
         */
        public ChatSidebarResponse getChatSidebar() {
                User user = getCurrentUser();
                log.debug("Building chat sidebar for user: {}", user.getId());

                // 1. Получить все диалоги пользователя
                List<Conversation> conversations = conversationRepository.findByUser(user.getId());
                log.debug("Found {} conversations for user", conversations.size());

                // 2. Преобразовать диалоги в DTO
                List<ChatConversationResponse> conversationResponses = conversations.stream()
                                .map(conv -> toConversationResponse(conv, user.getId()))
                                .collect(Collectors.toList());

                // 3. Собрать ID участников, которые уже есть в диалогах (Chairman IDs)
                java.util.Set<String> participantsInConversations = conversations.stream()
                                .map(Conversation::getChairman)
                                .filter(java.util.Objects::nonNull)
                                .map(Chairman::getId)
                                .collect(Collectors.toSet());

                // 4. Получить Chairman дома пользователя (фильтруем если уже есть в диалогах)
                ChatContactResponse chairman = null;
                if (user.getHouse() != null) {
                        chairman = chairmanRepository.findByHouseId(user.getHouse().getId())
                                        .filter(ch -> !participantsInConversations.contains(ch.getId())) // Исключить
                                                                                                         // если есть
                                                                                                         // диалог
                                        .map(ch -> ChatContactResponse.builder()
                                                        .id(ch.getId())
                                                        .name(ch.getFullName())
                                                        .avatar(ch.getPhoto())
                                                        .isOnline(ch.isOnline())
                                                        .build())
                                        .orElse(null);
                }

                // 5. Получить других жителей дома (без фильтрации, так как диалоги только с
                // Chairman)
                List<ChatContactResponse> contacts = new ArrayList<>();
                if (user.getHouse() != null) {
                        contacts = userRepository.findAllByHouseId(user.getHouse().getId()).stream()
                                        .filter(u -> !u.getId().equals(user.getId()))
                                        .map(u -> ChatContactResponse.builder()
                                                        .id(u.getId())
                                                        .name(u.getFullName())
                                                        .avatar(u.getPhoto())
                                                        .isOnline(u.isOnline())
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

                // 2. Проверить что User участвует в диалоге
                if (conversation.getUser() == null || !conversation.getUser().getId().equals(sender.getId())) {
                        throw new OperationException("отправке сообщения",
                                        "Нет доступа к диалогу", HttpStatus.FORBIDDEN);
                }

                // 3. Создать и сохранить сообщение
                ChatMessage message = new ChatMessage();
                message.setConversation(conversation);
                message.setContent(content);
                message.setSenderId(sender.getId());
                message.setSenderType("USER");
                message.setCreatedAt(Instant.now());

                ChatMessage savedMessage = chatMessageRepository.save(message);
                log.info("✅ Message saved: {}", savedMessage.getId());

                // 4. Обновить время последнего сообщения в диалоге
                conversation.setUpdatedAt(Instant.now());
                conversationRepository.save(conversation);

                // 5. Получить получателя (Chairman)
                Chairman recipient = conversation.getChairman();

                // 6. Отправить событие через Redis если получатель онлайн
                if (recipient != null && recipient.isOnline()) {
                        log.info("📨 Recipient {} is online, publishing event via Redis", recipient.getLogin());
                        ChatEvent event = buildChatEvent(savedMessage, recipient, sender);
                        chatEventPublisher.publishMessageEvent(event);
                } else {
                        log.debug("📴 Recipient is offline, message saved to DB only");
                }

                return toMessageResponse(savedMessage, sender.getId());
        }

        /**
         * Создать или получить существующий диалог с Chairman.
         */
        public Conversation getOrCreateConversation(String chairmanId) {
                User user = getCurrentUser();

                // Проверить, существует ли диалог
                return conversationRepository.findByChairmanIdAndUserId(chairmanId, user.getId())
                                .orElseGet(() -> {
                                        log.info("Creating new conversation between user {} and chairman {}",
                                                        user.getId(), chairmanId);

                                        Chairman chairman = chairmanRepository.findById(chairmanId)
                                                        .orElseThrow(() -> new OperationException("создании диалога",
                                                                        "Председатель не найден: " + chairmanId,
                                                                        HttpStatus.NOT_FOUND));

                                        Conversation newConversation = Conversation.builder()
                                                        .chairman(chairman)
                                                        .user(user)
                                                        .createdAt(Instant.now())
                                                        .updatedAt(Instant.now())
                                                        .build();

                                        return conversationRepository.save(newConversation);
                                });
        }

        /**
         * Получить сообщения диалога с пагинацией.
         */
        public List<ChatMessageResponse> getConversationMessages(String conversationId, int limit) {
                log.info("📥 Loading messages for conversation: {}, limit: {}", conversationId, limit);

                User user = getCurrentUser();

                // Проверить, что диалог принадлежит текущему user
                Conversation conversation = conversationRepository.findById(conversationId)
                                .orElseThrow(() -> new OperationException("загрузке сообщений",
                                                "Диалог не найден: " + conversationId, HttpStatus.NOT_FOUND));

                if (conversation.getUser() == null || !conversation.getUser().getId().equals(user.getId())) {
                        throw new OperationException("загрузке сообщений",
                                        "Нет доступа к диалогу", HttpStatus.FORBIDDEN);
                }

                // Загрузить сообщения (новые первыми, но вернуть в правильном порядке)
                List<ChatMessage> messages = chatMessageRepository.findByConversationId(
                                conversationId, PageRequest.of(0, limit));

                log.info("📨 Found {} messages for conversation {}", messages.size(), conversationId);

                // Развернуть список чтобы старые были первыми
                Collections.reverse(messages);

                return messages.stream()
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

                if (conversation.getUser() == null || !conversation.getUser().getId().equals(user.getId())) {
                        throw new OperationException("получении диалога",
                                        "Нет доступа к диалогу", HttpStatus.FORBIDDEN);
                }

                return toConversationResponse(conversation, user.getId());
        }

        /**
         * Преобразовать Conversation в DTO.
         */
        private ChatConversationResponse toConversationResponse(Conversation conversation, String currentUserId) {
                Chairman chairman = conversation.getChairman();
                List<ChatMessage> lastMessages = chatMessageRepository.findLatestByConversationId(conversation.getId());
                ChatMessage lastMessage = lastMessages.isEmpty() ? null : lastMessages.get(0);

                return ChatConversationResponse.builder()
                                .id(conversation.getId())
                                .participantId(chairman != null ? chairman.getId() : null)
                                .name(chairman != null ? chairman.getFullName() : "Неизвестный")
                                .avatar(chairman != null ? chairman.getPhoto() : null)
                                .lastMessage(lastMessage != null ? lastMessage.getContent() : "")
                                .lastMessageTime(lastMessage != null ? lastMessage.getCreatedAt().toString() : "")
                                .isOnline(chairman != null && chairman.isOnline())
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
                log.debug("Message {} senderId={}, currentUserId={}, isOwn={}",
                                message.getId(), message.getSenderId(), currentUserId, isOwn);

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
         * Построить ChatEvent для Redis Pub/Sub.
         */
        private ChatEvent buildChatEvent(ChatMessage message, Chairman recipient, User sender) {
                return ChatEvent.builder()
                                .eventType("MESSAGE_SENT")
                                .targetUserId(recipient.getId())
                                .targetUserRole("CHAIRMAN")
                                .conversationId(message.getConversation().getId())
                                .senderId(sender.getId())
                                .senderName(sender.getFullName())
                                .senderAvatar(sender.getPhoto())
                                .lastMessage(message.getContent())
                                .timestamp(message.getCreatedAt())
                                .isOnline(sender.isOnline()) // Sender's online status
                                .build();
        }
}
