package com.mart_clone.chat_service.controller;

import com.mart_clone.chat_service.dto.ChatRequest;
import com.mart_clone.chat_service.dto.ChatResponse;
import com.mart_clone.chat_service.dto.ConversationDTO;
import com.mart_clone.chat_service.service.ChatService;
import com.mart_clone.common.security.AuthenticatedUser;
import com.mart_clone.common.security.CurrentUser;
import com.mart_clone.common.web.ApiException;
import com.mart_clone.common.web.MessageResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Served under /api/chat. Guests can chat (identified by guestId + sessionId).
 * For logged-in users the userId always comes from the token, never from the request,
 * so nobody can read another user's conversations (issue 11).
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/message")
    public ChatResponse sendMessage(@RequestBody ChatRequest request) {
        if (request.getMessage() == null || request.getMessage().isBlank() || request.getSessionId() == null) {
            throw ApiException.badRequest("message and sessionId are required");
        }
        if (request.getMessage().length() > 2000) {
            throw ApiException.badRequest("Message is too long");
        }
        Long userId = CurrentUser.find().map(AuthenticatedUser::userId).orElse(null);
        request.setUserId(userId);
        requireIdentity(userId, request.getGuestId());
        return chatService.sendMessage(request);
    }

    @GetMapping("/conversation")
    public ConversationDTO getConversation(@RequestParam(required = false) String guestId,
                                           @RequestParam String sessionId) {
        Long userId = CurrentUser.find().map(AuthenticatedUser::userId).orElse(null);
        requireIdentity(userId, guestId);
        return chatService.getConversationHistory(userId, guestId, sessionId);
    }

    @GetMapping("/conversations/{userId}")
    public List<ConversationDTO> getUserConversations(@PathVariable Long userId) {
        CurrentUser.requireSelf(userId);
        return chatService.getUserConversations(userId);
    }

    @DeleteMapping("/conversation")
    public ResponseEntity<Void> deleteConversation(@RequestParam(required = false) String guestId,
                                                   @RequestParam String sessionId) {
        Long userId = CurrentUser.find().map(AuthenticatedUser::userId).orElse(null);
        requireIdentity(userId, guestId);
        chatService.deleteConversation(userId, guestId, sessionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/health")
    public MessageResponse health() {
        return new MessageResponse("Chat service is running");
    }

    private static void requireIdentity(Long userId, String guestId) {
        if (userId == null && (guestId == null || guestId.isBlank())) {
            throw ApiException.badRequest("guestId is required when not logged in");
        }
    }
}
