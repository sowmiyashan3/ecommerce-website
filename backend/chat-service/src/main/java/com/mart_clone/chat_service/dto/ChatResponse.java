
package com.mart_clone.chat_service.dto;

import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {
    private String message;
    private String sessionId;
    private LocalDateTime timestamp;
    private List<String> suggestedActions;
    // Products shown as cards under the answer
    private List<ChatProduct> products;
}