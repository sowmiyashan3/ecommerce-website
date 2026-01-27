package com.mart_clone.chat_service.repository;

import com.mart_clone.chat_service.model.ChatConversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatConversationRepository extends JpaRepository<ChatConversation, Long> {
    Optional<ChatConversation> findByUserIdAndSessionId(Long userId, String sessionId);
    Optional<ChatConversation> findByGuestIdAndSessionId(String guestId, String sessionId);
    List<ChatConversation> findByUserIdOrderByUpdatedAtDesc(Long userId);
    void deleteByUserIdAndSessionId(Long userId, String sessionId);
    void deleteByGuestIdAndSessionId(String guestId, String sessionId);
}