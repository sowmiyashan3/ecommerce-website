package com.mart_clone.chat_service.service;

import com.mart_clone.chat_service.dto.*;
import com.mart_clone.chat_service.model.ChatConversation;
import com.mart_clone.chat_service.model.ChatMessage;
import com.mart_clone.chat_service.repository.ChatConversationRepository;
import com.mart_clone.chat_service.repository.ChatMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final BedrockService bedrockService;
    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;

    @Transactional
    public ChatResponse sendMessage(ChatRequest request) {
        log.info("Processing chat message - userId: {}, guestId: {}, session: {}", 
                 request.getUserId(), request.getGuestId(), request.getSessionId());

        // Get or create conversation (works for both users and guests)
        ChatConversation conversation = getOrCreateConversation(request);

        // Save user message
        ChatMessage userMessage = ChatMessage.builder()
                .conversation(conversation)
                .role(ChatMessage.MessageRole.USER)
                .content(request.getMessage())
                .build();
        messageRepository.save(userMessage);

        // Get conversation history
        List<Map<String, String>> history = buildConversationHistory(conversation);

        // Generate AI response (it can search the catalogue and, for signed-in users, their orders)
        BedrockService.Reply reply = bedrockService.generateResponse(
            request.getMessage(),
            history,
            request.getUserId()
        );
        String aiResponse = reply.text();

        // Save assistant message
        ChatMessage assistantMessage = ChatMessage.builder()
                .conversation(conversation)
                .role(ChatMessage.MessageRole.ASSISTANT)
                .content(aiResponse)
                .build();
        messageRepository.save(assistantMessage);

        // Generate suggested actions
        List<String> suggestedActions = bedrockService.generateSuggestedActions(aiResponse);

        return ChatResponse.builder()
                .message(aiResponse)
                .sessionId(request.getSessionId())
                .timestamp(LocalDateTime.now())
                .suggestedActions(suggestedActions)
                .products(reply.products().stream()
                        .map(p -> new ChatProduct(p.id(), p.name(), p.price(), p.originalPrice(), p.primaryImage(),
                                p.stockLabel()))
                        .toList())
                .build();
    }

    public ConversationDTO getConversationHistory(Long userId, String guestId, String sessionId) {
        ChatConversation conversation;
        
        if (userId != null) {
            conversation = conversationRepository
                    .findByUserIdAndSessionId(userId, sessionId)
                    .orElse(null);
        } else {
            conversation = conversationRepository
                    .findByGuestIdAndSessionId(guestId, sessionId)
                    .orElse(null);
        }

        if (conversation == null) {
            return ConversationDTO.builder()
                    .sessionId(sessionId)
                    .messages(new ArrayList<>())
                    .build();
        }

        List<ChatHistoryDTO> messages = conversation.getMessages().stream()
                .map(msg -> ChatHistoryDTO.builder()
                        .id(msg.getId())
                        .role(msg.getRole().name())
                        .content(msg.getContent())
                        .timestamp(msg.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        return ConversationDTO.builder()
                .id(conversation.getId())
                .sessionId(conversation.getSessionId())
                .createdAt(conversation.getCreatedAt())
                .messages(messages)
                .build();
    }

    public List<ConversationDTO> getUserConversations(Long userId) {
        List<ChatConversation> conversations = conversationRepository
                .findByUserIdOrderByUpdatedAtDesc(userId);

        return conversations.stream()
                .map(conv -> ConversationDTO.builder()
                        .id(conv.getId())
                        .sessionId(conv.getSessionId())
                        .createdAt(conv.getCreatedAt())
                        .messages(conv.getMessages().stream()
                                .map(msg -> ChatHistoryDTO.builder()
                                        .id(msg.getId())
                                        .role(msg.getRole().name())
                                        .content(msg.getContent())
                                        .timestamp(msg.getCreatedAt())
                                        .build())
                                .collect(Collectors.toList()))
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public void deleteConversation(Long userId, String guestId, String sessionId) {
        if (userId != null) {
            conversationRepository.deleteByUserIdAndSessionId(userId, sessionId);
        } else {
            conversationRepository.deleteByGuestIdAndSessionId(guestId, sessionId);
        }
    }

    private ChatConversation getOrCreateConversation(ChatRequest request) {
        Optional<ChatConversation> existing;
        
        if (request.getUserId() != null) {
            // Logged-in user
            existing = conversationRepository
                    .findByUserIdAndSessionId(request.getUserId(), request.getSessionId());
        } else {
            // Guest user
            existing = conversationRepository
                    .findByGuestIdAndSessionId(request.getGuestId(), request.getSessionId());
        }
        
        return existing.orElseGet(() -> {
            ChatConversation newConversation = ChatConversation.builder()
                    .userId(request.getUserId())
                    .guestId(request.getGuestId())
                    .sessionId(request.getSessionId())
                    .build();
            return conversationRepository.save(newConversation);
        });
    }

    private List<Map<String, String>> buildConversationHistory(ChatConversation conversation) {
        // Get last 10 messages for context
        List<ChatMessage> recentMessages = conversation.getMessages().stream()
                .sorted(Comparator.comparing(ChatMessage::getCreatedAt).reversed())
                .limit(10)
                .sorted(Comparator.comparing(ChatMessage::getCreatedAt))
                .collect(Collectors.toList());

        List<Map<String, String>> history = new ArrayList<>();
        String lastRole = null;
        
        for (ChatMessage msg : recentMessages) {
            String role = msg.getRole() == ChatMessage.MessageRole.USER ? "user" : "assistant";
            
            // Skip if first message would be assistant (Claude requires user first)
            if (history.isEmpty() && "assistant".equals(role)) {
                log.debug("Skipping first assistant message to comply with Claude requirements");
                continue;
            }
            
            // Skip consecutive messages with the same role to ensure alternation
            if (lastRole != null && lastRole.equals(role)) {
                log.debug("Skipping consecutive {} message to maintain alternation", role);
                continue;
            }
            
            history.add(Map.of(
                "role", role,
                "content", msg.getContent()
            ));
            lastRole = role;
        }
        
        return history;
    }
}