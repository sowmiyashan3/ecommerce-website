// src/services/chatService.js
import api from './api';

export const chatService = {
  /**
   * Send a chat message
   * @param {Object} messageData - Message data
   * @returns {Promise} Chat response
   */
  async sendMessage(messageData) {
    try {
      const response = await api.post('/api/chat/message', messageData);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to send message' };
    }
  },

  /**
   * Get conversation history
   * @param {number|null} userId - User ID (null for guests)
   * @param {string|null} guestId - Guest ID (null for logged-in users)
   * @param {string} sessionId - Session ID
   * @returns {Promise} Conversation history
   */
  async getConversation(userId, guestId, sessionId) {
    try {
      const params = { sessionId };
      if (userId) params.userId = userId;
      if (guestId) params.guestId = guestId;
      
      const response = await api.get('/api/chat/conversation', { params });
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to get conversation' };
    }
  },

  /**
   * Get all user conversations (only for logged-in users)
   * @param {number} userId - User ID
   * @returns {Promise} List of conversations
   */
  async getUserConversations(userId) {
    try {
      const response = await api.get(`/api/chat/conversations/${userId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to get conversations' };
    }
  },

  /**
   * Delete a conversation
   * @param {number|null} userId - User ID (null for guests)
   * @param {string|null} guestId - Guest ID (null for logged-in users)
   * @param {string} sessionId - Session ID
   * @returns {Promise} Success confirmation
   */
  async deleteConversation(userId, guestId, sessionId) {
    try {
      const params = { sessionId };
      if (userId) params.userId = userId;
      if (guestId) params.guestId = guestId;
      
      const response = await api.delete('/api/chat/conversation', { params });
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to delete conversation' };
    }
  }
};