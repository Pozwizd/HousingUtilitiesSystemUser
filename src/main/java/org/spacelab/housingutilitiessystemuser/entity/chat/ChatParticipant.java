package org.spacelab.housingutilitiessystemuser.entity.chat;

import lombok.*;

/**
 * Участник чата - может быть Chairman или User.
 * Embedded document в Conversation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
public class ChatParticipant {

    /**
     * ID участника (Chairman ID или User ID)
     */
    private String id;

    /**
     * Тип участника: "CHAIRMAN" или "USER"
     */
    private String type;

    /**
     * Полное имя (денормализовано для быстрого доступа)
     */
    private String fullName;

    /**
     * URL аватара (денормализовано)
     */
    private String avatar;

    // === Константы типов ===
    public static final String TYPE_CHAIRMAN = "CHAIRMAN";
    public static final String TYPE_USER = "USER";

    public boolean isChairman() {
        return TYPE_CHAIRMAN.equals(type);
    }

    public boolean isUser() {
        return TYPE_USER.equals(type);
    }
}
