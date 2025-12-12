package org.spacelab.housingutilitiessystemuser.models.chat;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO для отправки сообщения.
 * Простая структура - только текстовое содержимое.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatSendMessageRequest {

    @NotBlank
    private String content;
}
