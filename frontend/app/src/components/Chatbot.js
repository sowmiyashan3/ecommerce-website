// src/components/Chatbot.js
import React, { useCallback, useState, useEffect, useRef } from 'react';
import { MessageCircle, X, Send, Loader, Trash2, LogIn } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useNavigate } from 'react-router-dom';
import { chatService } from '../services/chatService';
import ProductImage from './ProductImage';
import { formatPrice } from '../utils/format';

const Chatbot = () => {
  const { user, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [isOpen, setIsOpen] = useState(false);
  const [messages, setMessages] = useState([]);
  const [inputMessage, setInputMessage] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [sessionId] = useState(() => `session_${Date.now()}`);
  const [guestId] = useState(() => {
    // Get or create guest ID from localStorage
    let id = localStorage.getItem('guestId');
    if (!id) {
      id = `guest_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;
      localStorage.setItem('guestId', id);
    }
    return id;
  });
  const messagesEndRef = useRef(null);

  const loadConversation = useCallback(async () => {
    try {
      const userId = isAuthenticated && user?.id ? user.id : null;
      const guestIdParam = !isAuthenticated ? guestId : null;
      
      const conversation = await chatService.getConversation(userId, guestIdParam, sessionId);
      
      if (conversation.messages && conversation.messages.length > 0) {
        setMessages(conversation.messages.map(msg => ({
          text: msg.content,
          isUser: msg.role === 'USER',
          timestamp: new Date(msg.timestamp)
        })));
      } else {
        // Welcome message
        const welcomeText = isAuthenticated 
          ? `Hello ${user?.firstName || 'there'}! I'm your T-mart assistant. How can I help you today?`
          : "Hello! I'm your T-mart assistant. How can I help you today? (Sign in for personalized recommendations!)";
        
        setMessages([
          {
            text: welcomeText,
            isUser: false,
            timestamp: new Date()
          }
        ]);
      }
    } catch (error) {
      console.error('Failed to load conversation:', error);
      const welcomeText = isAuthenticated 
        ? `Hello ${user?.firstName || 'there'}! I'm your T-mart assistant. How can I help you today?`
        : "Hello! I'm your T-mart assistant. How can I help you today?";
      
      setMessages([
        {
          text: welcomeText,
          isUser: false,
          timestamp: new Date()
        }
      ]);
    }
  }, [isAuthenticated, user, guestId, sessionId]);

  useEffect(() => {
    if (isOpen) {
      loadConversation();
    }
  }, [isOpen, loadConversation]);

  useEffect(() => {
    scrollToBottom();
  }, [messages]);

  const scrollToBottom = () => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  };

  

  const handleSendMessage = async (e) => {
    e.preventDefault();
    if (!inputMessage.trim()) return;

    const userMessage = {
      text: inputMessage,
      isUser: true,
      timestamp: new Date()
    };

    setMessages(prev => [...prev, userMessage]);
    setInputMessage('');
    setIsLoading(true);

    try {
      const requestData = {
        message: inputMessage,
        sessionId: sessionId,
        userId: isAuthenticated && user?.id ? user.id : null,
        guestId: !isAuthenticated ? guestId : null
      };

      const response = await chatService.sendMessage(requestData);

      const botMessage = {
        text: response.message,
        isUser: false,
        timestamp: new Date(response.timestamp),
        suggestedActions: response.suggestedActions,
        products: response.products || []
      };

      setMessages(prev => [...prev, botMessage]);
    } catch (error) {
      console.error('Failed to send message:', error);
      const errorMessage = {
        text: "I'm sorry, I'm having trouble responding right now. Please try again.",
        isUser: false,
        timestamp: new Date()
      };
      setMessages(prev => [...prev, errorMessage]);
    } finally {
      setIsLoading(false);
    }
  };

  const handleClearChat = async () => {
    if (window.confirm('Clear this conversation?')) {
      try {
        const userId = isAuthenticated && user?.id ? user.id : null;
        const guestIdParam = !isAuthenticated ? guestId : null;
        
        await chatService.deleteConversation(userId, guestIdParam, sessionId);
        
        const welcomeText = isAuthenticated 
          ? `Hello ${user?.firstName || 'there'}! I'm your T-mart assistant. How can I help you today?`
          : "Hello! I'm your T-mart assistant. How can I help you today?";
        
        setMessages([
          {
            text: welcomeText,
            isUser: false,
            timestamp: new Date()
          }
        ]);
      } catch (error) {
        console.error('Failed to clear chat:', error);
      }
    }
  };

  const handleSuggestedAction = (action) => {
    setInputMessage(action);
  };

  const handleLoginPrompt = () => {
    setIsOpen(false);
    navigate('/login');
  };

  return (
    <>
      {/* Chat Button */}
      {!isOpen && (
        <button
          onClick={() => setIsOpen(true)}
          className="fixed bottom-6 right-6 bg-lavender-500 text-white p-4 rounded-full shadow-soft-lg hover:bg-lavender-600 transition z-50 group"
        >
          <MessageCircle size={28} />
          <span className="absolute -top-2 -left-2 bg-mint-500 w-4 h-4 rounded-full animate-pulse"></span>
          {!isAuthenticated && (
            <span className="absolute -top-10 right-0 bg-ink-800 text-white text-xs px-2 py-1 rounded-xl opacity-0 group-hover:opacity-100 transition whitespace-nowrap">
              Chat with us!
            </span>
          )}
        </button>
      )}

      {/* Chat Window */}
      {isOpen && (
        <div className="fixed bottom-6 right-6 w-96 h-[600px] bg-white rounded-3xl shadow-2xl flex flex-col z-50">
          {/* Header */}
          <div className="bg-lavender-500 text-white p-4 rounded-t-lg flex items-center justify-between">
            <div className="flex items-center gap-2">
              <MessageCircle size={24} />
              <div>
                <h3 className="font-bold">T-mart Assistant</h3>
                <p className="text-xs opacity-90">
                  {isAuthenticated ? 'Always here to help' : 'Ask me anything!'}
                </p>
              </div>
            </div>
            <div className="flex items-center gap-2">
              {messages.length > 1 && (
                <button
                  onClick={handleClearChat}
                  className="hover:bg-lavender-600 p-2 rounded-xl transition"
                  title="Clear chat"
                >
                  <Trash2 size={18} />
                </button>
              )}
              <button
                onClick={() => setIsOpen(false)}
                className="hover:bg-lavender-600 p-2 rounded-xl transition"
              >
                <X size={20} />
              </button>
            </div>
          </div>

          {/* Login Banner for Guests */}
          {!isAuthenticated && (
            <div className="bg-butter-50 border-b border-butter-200 p-3">
              <div className="flex items-center justify-between">
                <p className="text-xs text-butter-800">
                  Sign in for personalized help
                </p>
                <button
                  onClick={handleLoginPrompt}
                  className="flex items-center gap-1 bg-blush-300 text-blush-700 px-3 py-1 rounded-xl text-xs font-semibold hover:bg-blush-400 hover:text-white transition"
                >
                  <LogIn size={14} />
                  Sign In
                </button>
              </div>
            </div>
          )}

          {/* Messages */}
          <div className="flex-1 overflow-y-auto p-4 space-y-4 bg-ink-50">
            {messages.map((msg, idx) => (
              <div key={idx}>
                <div
                  className={`flex ${msg.isUser ? 'justify-end' : 'justify-start'}`}
                >
                  <div
                    className={`max-w-[80%] p-3 rounded-3xl ${
                      msg.isUser
                        ? 'bg-lavender-500 text-white rounded-br-none'
                        : 'bg-white text-ink-800 rounded-bl-none shadow'
                    }`}
                  >
                    <p className="text-sm whitespace-pre-wrap">{msg.text}</p>
                    <p
                      className={`text-xs mt-1 ${
                        msg.isUser ? 'text-lavender-100' : 'text-ink-500'
                      }`}
                    >
                      {msg.timestamp.toLocaleTimeString([], {
                        hour: '2-digit',
                        minute: '2-digit'
                      })}
                    </p>
                  </div>
                </div>

                {/* Products the assistant talked about, from the real catalogue */}
                {!msg.isUser && msg.products?.length > 0 && (
                  <div className="mt-2 ml-2 space-y-2">
                    {msg.products.map((p) => (
                      <button
                        key={p.id}
                        onClick={() => { setIsOpen(false); navigate(`/product/${p.id}`); }}
                        className="flex w-[85%] items-center gap-3 rounded-2xl bg-white p-2 text-left shadow-soft transition hover:bg-lavender-50"
                      >
                        <ProductImage src={p.image} alt={p.name} className="h-12 w-12 rounded-xl bg-ink-50" />
                        <div className="min-w-0">
                          <p className="truncate text-sm font-semibold text-ink-800">{p.name}</p>
                          <p className="text-xs text-ink-500">
                            {formatPrice(p.price)}
                            {p.stock && p.stock !== 'in stock' && <span className="ml-2 text-peach-600">{p.stock}</span>}
                          </p>
                        </div>
                      </button>
                    ))}
                  </div>
                )}

                {/* Suggested Actions */}
                {!msg.isUser && msg.suggestedActions && (
                  <div className="flex flex-wrap gap-2 mt-2 ml-2">
                    {msg.suggestedActions.map((action, i) => (
                      <button
                        key={i}
                        onClick={() => handleSuggestedAction(action)}
                        className="text-xs bg-lavender-100 text-lavender-700 px-3 py-1 rounded-full hover:bg-lavender-200 transition"
                      >
                        {action}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ))}

            {isLoading && (
              <div className="flex justify-start">
                <div className="bg-white text-ink-800 p-3 rounded-3xl rounded-bl-none shadow-soft">
                  <Loader className="animate-spin" size={20} />
                </div>
              </div>
            )}
            <div ref={messagesEndRef} />
          </div>

          {/* Input */}
          <form onSubmit={handleSendMessage} className="p-4 border-t border-ink-100">
            <div className="flex gap-2">
              <input
                type="text"
                value={inputMessage}
                onChange={(e) => setInputMessage(e.target.value)}
                placeholder="Type your message..."
                className="flex-1 px-4 py-2 border border-ink-200 rounded-full focus:outline-none focus:ring-2 focus:ring-lavender-200 focus:border-lavender-400"
                disabled={isLoading}
              />
              <button
                type="submit"
                disabled={isLoading || !inputMessage.trim()}
                className="bg-lavender-500 text-white p-2 rounded-full hover:bg-lavender-600 transition disabled:opacity-50 disabled:cursor-not-allowed"
              >
                <Send size={20} />
              </button>
            </div>
            {!isAuthenticated && (
              <p className="text-xs text-ink-500 mt-2 text-center">
                💬 Chatting as guest
              </p>
            )}
          </form>
        </div>
      )}
    </>
  );
};

export default Chatbot;