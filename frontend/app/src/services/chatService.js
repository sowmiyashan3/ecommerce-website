// src/services/chatService.js
import api from './api';

export const chatService = {
  // Send a chat message
  async sendMessage(messageData) {
    try {
      const response = await api.post('/api/chat/message', messageData);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to send message' };
    }
  },

  // Get conversation history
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

  // Get all conversations (logged in users only)
  async getUserConversations(userId) {
    try {
      const response = await api.get(`/api/chat/conversations/${userId}`);
      return response.data;
    } catch (error) {
      throw error.response?.data || { message: 'Failed to get conversations' };
    }
  },

  // Delete a conversation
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