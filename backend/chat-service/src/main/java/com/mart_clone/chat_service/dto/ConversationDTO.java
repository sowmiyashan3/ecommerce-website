package com.mart_clone.chat_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

import com.mart_clone.chat_service.dto.ChatHistoryDTO;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationDTO {
    private Long id;
    private String sessionId;
    private LocalDateTime createdAt;
    private List<ChatHistoryDTO> messages;
}