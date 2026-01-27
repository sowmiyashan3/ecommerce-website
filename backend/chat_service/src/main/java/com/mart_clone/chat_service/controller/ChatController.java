package com.mart_clone.chat_service.controller;

import com.mart_clone.chat_service.dto.*;
import com.mart_clone.chat_service.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Slf4j
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/message")
    public ResponseEntity<ChatResponse> sendMessage(@RequestBody ChatRequest request) {
        log.info("Received chat message - userId: {}, guestId: {}", 
                 request.getUserId(), request.getGuestId());
        ChatResponse response = chatService.sendMessage(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/conversation")
    public ResponseEntity<ConversationDTO> getConversation(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String guestId,
            @RequestParam String sessionId) {
        ConversationDTO conversation = chatService.getConversationHistory(userId, guestId, sessionId);
        return ResponseEntity.ok(conversation);
    }

    @GetMapping("/conversations/{userId}")
    public ResponseEntity<List<ConversationDTO>> getUserConversations(
            @PathVariable Long userId) {
        List<ConversationDTO> conversations = chatService.getUserConversations(userId);
        return ResponseEntity.ok(conversations);
    }

    @DeleteMapping("/conversation")
    public ResponseEntity<Void> deleteConversation(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String guestId,
            @RequestParam String sessionId) {
        chatService.deleteConversation(userId, guestId, sessionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Chat service is running");
    }
}