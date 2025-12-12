package org.spacelab.housingutilitiessystemuser.models.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Ответ для sidebar чата пользователя.
 * Содержит три секции: недавние диалоги, председатель дома и жители дома.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatSidebarResponse {

    /** Список недавних диалогов */
    private List<ChatConversationResponse> chatConversationResponses;

    /** Председатель дома пользователя */
    private ChatContactResponse chairman;

    /** Список жителей дома (кроме текущего пользователя) */
    private List<ChatContactResponse> chatContactResponses;
}
