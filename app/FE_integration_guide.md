# Frontend Integration Guide - Multi-Image Conversational AI

This document provides comprehensive guidance for frontend developers to integrate with the multi-image conversational AI system.

## Table of Contents
- [API Overview](#api-overview)
- [Conversation Lifecycle Changes](#conversation-lifecycle-changes)
- [User Journey Patterns](#user-journey-patterns)  
- [Frontend Integration Patterns](#frontend-integration-patterns)
- [Code Examples](#code-examples)
- [Error Handling](#error-handling)
- [Best Practices](#best-practices)

## API Overview

### Core Endpoints

#### 🚀 **Mobile-First Flow (Primary)**
```
POST /ai/v1/vision/analyze-image-upload          - Upload image & auto-create conversation
POST /ai/v1/conversation/send-message            - Continue chat conversation  
POST /ai/v1/vision/conversation/{id}/add-image   - Add more images during chat
POST /ai/v1/vision/conversation/{id}/add-document - Add documents (receipts, warranties) during chat
POST /ai/v1/conversation/{id}/end                - Explicitly end conversation
GET  /ai/v1/conversation/active-sessions         - List active conversations
```

## Conversation Lifecycle Changes

### ⚠️ **Important Update: No More Time-Based Expiry**

**Previous Behavior (Deprecated):**
- Conversations automatically expired after 2 hours
- Active sessions were filtered by expiry time
- Frontend needed to handle time-based session recovery

**New Behavior (Current):**
- **Conversations remain active indefinitely** until explicitly completed
- No automatic expiry based on time
- `expires_at` field is now `null` in all API responses
- Conversations only end when:
  - User explicitly ends via `POST /ai/v1/conversation/{id}/end`
  - System marks as complete based on business logic
  - User manually marks as complete in UI

### Frontend Impact

```typescript
// OLD: Had to check expiry times
interface ConversationSession {
  session_id: string;
  expires_at: string; // ISO timestamp
  time_remaining_minutes: number;
}

// NEW: No expiry concerns
interface ConversationSession {
  session_id: string;
  expires_at: null; // Always null now
  time_remaining_minutes: null; // Always null
  status: 'active' | 'completed' | 'expired';
}
```

### Updated Session Management

```typescript
// No need to check expiry times anymore
const getActiveConversations = async (userId: string) => {
  const response = await fetch(`/ai/v1/conversation/active-sessions?user_id=${userId}`);
  const sessions = await response.json();
  
  // All returned sessions are guaranteed to be active
  // No need to filter by expiry time
  return sessions;
};

// Explicit conversation completion
const completeConversation = async (conversationId: string, reason = 'user_completed') => {
  const response = await fetch(`/ai/v1/conversation/${conversationId}/end`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ reason })
  });
  
  return await response.json();
};
```

#### Legacy Vision Endpoints (Backup)
```
POST /ai/v1/vision/analyze-image                 - Basic image analysis only
POST /ai/v1/vision/extract-text-upload          - Document text extraction
GET  /ai/v1/vision/health                        - Service health check
```

## User Journey Patterns

### Pattern 1: Conversation-First Mobile Flow ⭐ **Recommended**

```mermaid
graph TD
    A[User Takes Photo] --> B[analyze-image-upload]
    B --> C[Auto-Create Conversation]
    C --> D[Open Chat UI with conversation_starter]
    D --> E[User Responds or Adds More Content]
    E --> F{User Action}
    F -->|Send Text| G[Continue Chat]
    F -->|Add Image| H[Add image to conversation]
    F -->|Add Document| I[Add receipt/warranty to conversation]
    G --> J[AI Response with Follow-up Questions]
    H --> K[Enhanced Analysis + Continue Chat]
    I --> L[Document Analysis + Continue Chat]
    J --> E
    K --> E  
    L --> E
    E --> M[Complete Appliance Profile]
```

### Pattern 2: Mobile-First Progressive Workflow

1. **Image Upload Screen**: Simple camera/gallery picker
2. **Analysis Progress**: Real-time analysis with loading states  
3. **Choice Screen**: Three clear options with visual recommendations
4. **Conversation Screen**: Chat interface with suggested questions
5. **Summary Screen**: Final collected data presentation

## Frontend Integration Patterns

### 1. Session Creation and Management

```typescript
interface CreateSessionRequest {
  user_id: string;
  appliance_hint: {
    category: string;
    expected_images: string[];
    priority_areas: string[];
  };
  session_context: {
    purpose: string;
    urgency_level: 'low' | 'medium' | 'high';
  };
}

// Note: Session creation is now automatic when uploading first image
// Use /ai/v1/vision/analyze-image-upload which auto-creates conversation
```

### 2. Progressive Image Upload

```typescript
interface AddImageRequest {
  session_id: string;
  image_data: string; // base64
  image_type: string;
  filename?: string;
}

// Add image to existing conversation
const formData = new FormData();
formData.append('file', imageFile);
if (imageType) formData.append('image_type', imageType);

const response = await fetch(`/ai/v1/vision/conversation/${conversationId}/add-image`, {
  method: 'POST',
  body: formData
});
```

### 3. Session Summary and Choice Presentation

```typescript
interface SessionSummary {
  session_progress: {
    images_collected: number;
    completion_percentage: number;
    status: 'collecting' | 'analyzing' | 'analysis_complete';
  };
  analysis_summary: {
    brand: string;
    model: string;
    overall_confidence: number;
  };
  user_journey_options: {
    add_more_images: UserChoiceOption;
    continue_with_questions: UserChoiceOption;
    complete_now: UserChoiceOption;
  };
}

// Get conversation details
const details = await fetch(`/ai/v1/conversation/${conversationId}/details`);
```

### 4. Conversation Transition

```typescript
interface ConversationTransitionRequest {
  session_id: string;
  conversation_goal: 'COMPLETE_APPLIANCE_PROFILE' | 'MAINTENANCE_PLANNING';
  preferred_interaction_style: 'QUICK_EFFICIENT' | 'DETAILED_COMPREHENSIVE';
}

// Note: Conversation is created automatically when uploading first image
// No separate transition endpoint needed - conversation starts immediately
```

### 5. Chat Interface Implementation

```typescript
interface ConversationMessage {
  conversation_id: string;
  message: string;
  message_type: 'text';
}

// Send message to conversation
const response = await fetch('/ai/v1/conversation/send-message', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    conversation_id: conversationId,
    message: userMessage,
    message_type: 'text'
  })
});
```

## Code Examples

### React Component: Conversation-First Mobile Flow ⭐

```tsx
import React, { useState } from 'react';

interface ConversationChatProps {
  userId: string;
  onComplete: (data: any) => void;
}

const ConversationChat: React.FC<ConversationChatProps> = ({
  userId,
  onComplete
}) => {
  const [conversationId, setConversationId] = useState<string | null>(null);
  const [messages, setMessages] = useState<any[]>([]);
  const [isLoading, setIsLoading] = useState(false);

  // Step 1: Upload image and auto-create conversation
  const handleImageUpload = async (imageFile: File, hintCategory?: string) => {
    setIsLoading(true);
    
    const formData = new FormData();
    formData.append('file', imageFile);
    formData.append('user_id', userId);
    if (hintCategory) formData.append('hint_category', hintCategory);
    
    try {
      const response = await fetch('/ai/v1/vision/analyze-image-upload', {
        method: 'POST',
        body: formData
      });
      
      const result = await response.json();
      
      // Auto-created conversation!
      setConversationId(result.conversation_id);
      
      // Add initial AI message with conversation_starter
      if (result.conversation_starter) {
        setMessages([
          {
            id: Date.now(),
            sender: 'ai',
            content: result.conversation_starter,
            timestamp: new Date()
          }
        ]);
      }
      
    } catch (error) {
      console.error('Failed to upload image:', error);
    } finally {
      setIsLoading(false);
    }
  };

  // Step 2: Send text messages in conversation
  const handleSendMessage = async (message: string) => {
    if (!conversationId) return;
    
    setIsLoading(true);
    
    try {
      const response = await fetch('/ai/v1/conversation/send-message', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          conversation_id: conversationId,
          message: message,
          message_type: 'text'
        })
      });
      
      const result = await response.json();
      
      // Add user message
      setMessages(prev => [...prev, {
        id: Date.now(),
        sender: 'user',
        content: message,
        timestamp: new Date()
      }]);
      
      // Add AI response
      setMessages(prev => [...prev, {
        id: Date.now() + 1,
        sender: 'ai',
        content: result.ai_response,
        timestamp: new Date(),
        suggestions: result.suggested_questions
      }]);
      
    } catch (error) {
      console.error('Failed to send message:', error);
    } finally {
      setIsLoading(false);
    }
  };

  // Step 3: Add more images during conversation (Plus button)
  const handleAddImageToConversation = async (imageFile: File, imageType?: string) => {
    if (!conversationId) return;
    
    setIsLoading(true);
    
    const formData = new FormData();
    formData.append('file', imageFile);
    if (imageType) formData.append('image_type', imageType);
    
    try {
      const response = await fetch(`/ai/v1/vision/conversation/${conversationId}/add-image`, {
        method: 'POST',
        body: formData
      });
      
      const result = await response.json();
      
      // Add AI response about new image
      if (result.message) {
        setMessages(prev => [...prev, {
          id: Date.now(),
          sender: 'ai',
          content: result.message,
          timestamp: new Date(),
          imageAdded: true
        }]);
      }
      
    } catch (error) {
      console.error('Failed to add image to conversation:', error);
    } finally {
      setIsLoading(false);
    }
  };

    const formData = new FormData();
    formData.append('session_id', sessionId);
    formData.append('image_type', imageType);
    formData.append('file', file);

    const response = await fetch(`/ai/v1/vision/conversation/${conversationId}/add-image`, {
      method: 'POST',
      body: formData
    });

    const result = await response.json();
    
    // Check if we should show choice screen
    if (result.recommendations?.show_choice_screen) {
      await loadSessionSummary();
      setCurrentStage('choice');
    }
  };

  const loadSessionSummary = async () => {
    if (!sessionId) return;

    const response = await fetch(`/ai/v1/conversation/${conversationId}/details`);
    const summary = await response.json();
    setSessionSummary(summary);
  };

  const handleUserChoice = async (choice: 'add_more' | 'continue_conversation' | 'complete_now') => {
    if (choice === 'continue_conversation') {
      // Note: Conversation already exists, no transition needed
      // Continue with existing conversation

      const conversation = await response.json();
      setConversationId(conversation.conversation_id);
      setCurrentStage('conversation');
    } else if (choice === 'add_more') {
      setCurrentStage('upload');
    } else {
      onComplete(sessionSummary);
    }
  };

  if (currentStage === 'upload') {
    return <ImageUploadInterface onUpload={handleImageUpload} />;
  }

  if (currentStage === 'choice') {
    return (
      <ChoiceScreen 
        summary={sessionSummary}
        onChoice={handleUserChoice}
      />
    );
  }

  if (currentStage === 'conversation') {
    return (
      <ConversationInterface
        conversationId={conversationId}
        onComplete={onComplete}
      />
    );
  }

  return <div>Loading...</div>;
};
```

### React Component: Conversation Management Dashboard

```tsx
import React, { useState, useEffect } from 'react';

interface ConversationManagerProps {
  userId: string;
  onSelectConversation: (conversationId: string) => void;
}

const ConversationManager: React.FC<ConversationManagerProps> = ({
  userId,
  onSelectConversation
}) => {
  const [activeConversations, setActiveConversations] = useState<ConversationSession[]>([]);
  const [isLoading, setIsLoading] = useState(false);

  useEffect(() => {
    loadActiveConversations();
  }, [userId]);

  const loadActiveConversations = async () => {
    setIsLoading(true);
    try {
      const response = await fetch(`/ai/v1/conversation/active-sessions?user_id=${userId}`);
      const conversations = await response.json();
      setActiveConversations(conversations);
    } catch (error) {
      console.error('Failed to load conversations:', error);
    } finally {
      setIsLoading(false);
    }
  };

  const completeConversation = async (conversationId: string) => {
    try {
      const response = await fetch(`/ai/v1/conversation/${conversationId}/end`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason: 'user_completed' })
      });
      
      if (response.ok) {
        // Remove from active conversations
        setActiveConversations(prev => 
          prev.filter(conv => conv.session_id !== conversationId)
        );
      }
    } catch (error) {
      console.error('Failed to complete conversation:', error);
    }
  };

  const getDataCompletenessColor = (completeness: number) => {
    if (completeness >= 0.8) return '#4CAF50'; // Green
    if (completeness >= 0.5) return '#FF9800'; // Orange
    return '#F44336'; // Red
  };

  if (isLoading) {
    return <div className="loading">Loading your conversations...</div>;
  }

  return (
    <div className="conversation-manager">
      <h2>Your Active Conversations</h2>
      
      {activeConversations.length === 0 ? (
        <div className="empty-state">
          <p>No active conversations. Start by uploading an image of your appliance!</p>
        </div>
      ) : (
        <div className="conversations-list">
          {activeConversations.map((conversation) => (
            <div key={conversation.session_id} className="conversation-card">
              <div className="conversation-header">
                <h3>Conversation {conversation.session_id.slice(0, 8)}...</h3>
                <div className="conversation-meta">
                  <span className="created-date">
                    Started: {new Date(conversation.created_at).toLocaleDateString()}
                  </span>
                  <span className="message-count">
                    {conversation.message_count} messages
                  </span>
                </div>
              </div>
              
              <div className="data-completeness">
                <div className="completeness-label">
                  Profile Completeness: {Math.round(conversation.data_completeness * 100)}%
                </div>
                <div className="completeness-bar">
                  <div 
                    className="completeness-fill"
                    style={{ 
                      width: `${conversation.data_completeness * 100}%`,
                      backgroundColor: getDataCompletenessColor(conversation.data_completeness)
                    }}
                  />
                </div>
              </div>
              
              <div className="conversation-actions">
                <button 
                  onClick={() => onSelectConversation(conversation.session_id)}
                  className="resume-btn"
                >
                  Resume Conversation
                </button>
                <button 
                  onClick={() => completeConversation(conversation.session_id)}
                  className="complete-btn"
                >
                  Mark Complete
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
```

### React Component: Enhanced Conversation Interface with Document Upload

```tsx
import React, { useState, useRef } from 'react';

interface EnhancedConversationProps {
  conversationId: string;
  onComplete: (data: any) => void;
}

const EnhancedConversation: React.FC<EnhancedConversationProps> = ({
  conversationId,
  onComplete
}) => {
  const [messages, setMessages] = useState<any[]>([]);
  const [currentMessage, setCurrentMessage] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [dataCompleteness, setDataCompleteness] = useState(0);
  const fileInputRef = useRef<HTMLInputElement>(null);

  // Document upload handler
  const handleDocumentUpload = async (file: File, documentType?: string) => {
    setIsLoading(true);
    
    const formData = new FormData();
    formData.append('file', file);
    if (documentType) formData.append('document_type', documentType);
    formData.append('extraction_focus', 'comprehensive');
    
    try {
      const response = await fetch(`/ai/v1/vision/conversation/${conversationId}/add-document`, {
        method: 'POST',
        body: formData
      });
      
      const result = await response.json();
      
      if (result.success) {
        // Add AI response about the document
        setMessages(prev => [...prev, {
          id: Date.now(),
          sender: 'ai',
          content: result.message,
          timestamp: new Date(),
          documentAdded: true,
          extractedContent: result.extracted_content
        }]);
        
        setDataCompleteness(result.data_completeness);
      }
      
    } catch (error) {
      console.error('Failed to upload document:', error);
    } finally {
      setIsLoading(false);
    }
  };

  const handleFileSelect = (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (file) {
      // Determine document type based on filename or let user choose
      const documentType = determineDocumentType(file.name);
      handleDocumentUpload(file, documentType);
    }
  };

  const determineDocumentType = (filename: string): string => {
    const lower = filename.toLowerCase();
    if (lower.includes('receipt') || lower.includes('purchase')) return 'purchase_receipt';
    if (lower.includes('warranty')) return 'warranty_card';
    if (lower.includes('manual')) return 'product_manual';
    return 'general';
  };

  const triggerFileUpload = () => {
    fileInputRef.current?.click();
  };

  return (
    <div className="enhanced-conversation">
      {/* Data Completeness Indicator */}
      <div className="progress-header">
        <div className="completeness-indicator">
          <span>Profile Completeness: {Math.round(dataCompleteness * 100)}%</span>
          <div className="progress-bar">
            <div 
              className="progress-fill" 
              style={{ width: `${dataCompleteness * 100}%` }}
            />
          </div>
        </div>
      </div>

      {/* Messages Container */}
      <div className="messages-container">
        {messages.map((message) => (
          <div key={message.id} className={`message ${message.sender}`}>
            <div className="message-content">{message.content}</div>
            {message.extractedContent && (
              <div className="extracted-content-preview">
                <h4>Extracted Information:</h4>
                <ul>
                  {Object.entries(message.extractedContent.entities).map(([key, value]) => (
                    <li key={key}><strong>{key}:</strong> {value as string}</li>
                  ))}
                </ul>
              </div>
            )}
            <div className="message-time">
              {new Date(message.timestamp).toLocaleTimeString()}
            </div>
          </div>
        ))}
      </div>

      {/* Enhanced Input Area */}
      <div className="input-area">
        <div className="input-controls">
          <input
            type="text"
            value={currentMessage}
            onChange={(e) => setCurrentMessage(e.target.value)}
            onKeyPress={(e) => e.key === 'Enter' && handleSendMessage()}
            placeholder="Type your message..."
            className="message-input"
          />
          
          <button onClick={triggerFileUpload} className="attachment-btn" title="Upload Document">
            📎
          </button>
          
          <button onClick={handleSendMessage} className="send-btn">
            Send
          </button>
        </div>
        
        <div className="quick-actions">
          <button onClick={() => setCurrentMessage("Can you help me with maintenance tips?")}>
            Maintenance Tips
          </button>
          <button onClick={() => setCurrentMessage("What warranty information do I have?")}>
            Warranty Info
          </button>
          <button onClick={() => setCurrentMessage("Is my appliance profile complete?")}>
            Check Completeness
          </button>
        </div>
      </div>

      {/* Hidden file input */}
      <input
        ref={fileInputRef}
        type="file"
        accept=".pdf,.txt,.jpg,.jpeg,.png"
        onChange={handleFileSelect}
        style={{ display: 'none' }}
      />
    </div>
  );
};
```

### Vue.js Component: Conversation Interface

```vue
<template>
  <div class="conversation-interface">
    <div class="messages-container" ref="messagesContainer">
      <div
        v-for="message in messages"
        :key="message.id"
        :class="['message', message.sender]"
      >
        <div class="message-content">{{ message.content }}</div>
        <div class="message-time">{{ formatTime(message.timestamp) }}</div>
      </div>
    </div>

    <div class="suggested-questions" v-if="suggestedQuestions.length > 0">
      <h4>Suggested questions:</h4>
      <button
        v-for="question in suggestedQuestions"
        :key="question.question_id"
        @click="selectSuggestedQuestion(question.question)"
        class="suggested-question-btn"
      >
        {{ question.question }}
      </button>
    </div>

    <div class="input-area">
      <input
        v-model="currentMessage"
        @keypress.enter="sendMessage"
        placeholder="Type your message or select a suggested question..."
        class="message-input"
      />
      <button @click="sendMessage" class="send-btn">Send</button>
    </div>
  </div>
</template>

<script>
export default {
  props: {
    conversationId: String,
    onComplete: Function
  },
  data() {
    return {
      messages: [],
      suggestedQuestions: [],
      currentMessage: '',
      dataCompleteness: 0
    };
  },
  methods: {
    async sendMessage() {
      if (!this.currentMessage.trim()) return;

      const userMessage = {
        id: Date.now(),
        sender: 'user',
        content: this.currentMessage,
        timestamp: new Date()
      };

      this.messages.push(userMessage);
      const messageText = this.currentMessage;
      this.currentMessage = '';

      try {
        const response = await fetch('/ai/v1/conversation/send-message', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            conversation_id: this.conversationId,
            message: messageText,
            message_type: 'text'
          })
        });

        const result = await response.json();

        const aiMessage = {
          id: Date.now() + 1,
          sender: 'assistant',
          content: result.ai_response,
          timestamp: new Date()
        };

        this.messages.push(aiMessage);
        this.suggestedQuestions = result.suggested_questions || [];
        this.dataCompleteness = result.data_completeness || 0;

        // Check if conversation is complete
        if (this.dataCompleteness >= 0.9) {
          this.$emit('conversation-complete', result);
        }

        this.scrollToBottom();
      } catch (error) {
        console.error('Failed to send message:', error);
      }
    },

    selectSuggestedQuestion(question) {
      this.currentMessage = question;
      this.sendMessage();
    },

    scrollToBottom() {
      this.$nextTick(() => {
        const container = this.$refs.messagesContainer;
        container.scrollTop = container.scrollHeight;
      });
    },

    formatTime(timestamp) {
      return new Date(timestamp).toLocaleTimeString();
    }
  }
};
</script>
```

## Error Handling

### Common Error Scenarios

```typescript
// Session not found
{
  "status_code": 404,
  "detail": "Session {session_id} not found"
}

// Invalid file type
{
  "status_code": 400,
  "detail": "Invalid file type: {content_type}. Please upload an image file."
}

// File too large
{
  "status_code": 400,
  "detail": "File too large: {size} bytes. Maximum size: 52428800 bytes (50MB)"
}

// Conversation not found  
{
  "status_code": 404,
  "detail": "Conversation {conversation_id} not found"
}
```

### Error Handling Implementation

```typescript
class AIServiceClient {
  async uploadImage(sessionId: string, file: File, imageType: string) {
    try {
      const formData = new FormData();
      formData.append('session_id', sessionId);
      formData.append('image_type', imageType);
      formData.append('file', file);

      const response = await fetch(`/ai/v1/vision/conversation/${conversationId}/add-image`, {
        method: 'POST',
        body: formData
      });

      if (!response.ok) {
        const error = await response.json();
        throw new AIServiceError(error.detail, response.status);
      }

      return await response.json();
    } catch (error) {
      if (error instanceof AIServiceError) {
        throw error;
      }
      throw new AIServiceError('Network error occurred', 500);
    }
  }
}

class AIServiceError extends Error {
  constructor(message: string, public statusCode: number) {
    super(message);
    this.name = 'AIServiceError';
  }
}
```

## Best Practices

### 1. State Management

- Use a global state management solution (Redux, Vuex, etc.) for session and conversation state
- **Persist conversation IDs in localStorage** - conversations no longer expire automatically
- **Implement conversation resumption** - users can return to conversations anytime
- Implement optimistic updates for better user experience
- **Add explicit "Complete Conversation" UI controls** for users to end conversations

```typescript
// Enhanced state management for persistent conversations
interface ConversationState {
  activeConversations: ConversationSession[];
  currentConversationId: string | null;
  conversationHistory: Record<string, ConversationMessage[]>;
}

// Persist conversations across sessions
const saveConversationState = (state: ConversationState) => {
  localStorage.setItem('ai_conversations', JSON.stringify({
    activeConversations: state.activeConversations,
    currentConversationId: state.currentConversationId,
    lastActivity: Date.now()
  }));
};

// Resume conversations on app load
const loadConversationState = async (): Promise<ConversationState> => {
  const saved = localStorage.getItem('ai_conversations');
  if (!saved) return { activeConversations: [], currentConversationId: null, conversationHistory: {} };
  
  const parsed = JSON.parse(saved);
  
  // Verify conversations are still active (they should be, but good to check)
  const activeConversations = await fetch(`/ai/v1/conversation/active-sessions?user_id=${userId}`);
  const serverSessions = await activeConversations.json();
  
  return {
    activeConversations: serverSessions,
    currentConversationId: parsed.currentConversationId,
    conversationHistory: {}
  };
};
```

### 2. File Upload Optimization

```typescript
// Optimize images before upload
const optimizeImage = (file: File): Promise<File> => {
  return new Promise((resolve) => {
    const canvas = document.createElement('canvas');
    const ctx = canvas.getContext('2d');
    const img = new Image();

    img.onload = () => {
      // Resize if too large
      const maxWidth = 1920;
      const maxHeight = 1080;
      
      let { width, height } = img;
      
      if (width > maxWidth) {
        height = (height * maxWidth) / width;
        width = maxWidth;
      }
      
      if (height > maxHeight) {
        width = (width * maxHeight) / height;
        height = maxHeight;
      }

      canvas.width = width;
      canvas.height = height;
      
      ctx.drawImage(img, 0, 0, width, height);
      
      canvas.toBlob((blob) => {
        const optimizedFile = new File([blob], file.name, {
          type: 'image/jpeg',
          lastModified: Date.now()
        });
        resolve(optimizedFile);
      }, 'image/jpeg', 0.8);
    };

    img.src = URL.createObjectURL(file);
  });
};
```

### 3. Loading States and User Feedback

```tsx
const LoadingStates = {
  CREATING_SESSION: 'Creating your session...',
  UPLOADING_IMAGE: 'Uploading image...',
  ANALYZING_IMAGE: 'Analyzing your appliance...',
  TRANSITIONING: 'Setting up conversation...',
  SENDING_MESSAGE: 'Processing your message...'
};

const ProgressIndicator: React.FC<{ stage: string; progress?: number }> = ({ stage, progress }) => {
  return (
    <div className="progress-indicator">
      <div className="progress-message">{LoadingStates[stage] || 'Processing...'}</div>
      {progress && (
        <div className="progress-bar">
          <div className="progress-fill" style={{ width: `${progress}%` }} />
        </div>
      )}
    </div>
  );
};
```

### 4. Responsive Design Considerations

```css
.multi-image-uploader {
  display: flex;
  flex-direction: column;
  height: 100vh;
  max-width: 100%;
}

@media (min-width: 768px) {
  .multi-image-uploader {
    max-width: 800px;
    margin: 0 auto;
    height: auto;
    min-height: 600px;
  }
}

.conversation-interface {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.messages-container {
  flex: 1;
  overflow-y: auto;
  padding: 1rem;
  scroll-behavior: smooth;
}

.input-area {
  padding: 1rem;
  border-top: 1px solid #ddd;
  background: white;
  position: sticky;
  bottom: 0;
}
```

### 5. Accessibility Features

```tsx
// Screen reader announcements
const announceToScreenReader = (message: string) => {
  const announcement = document.createElement('div');
  announcement.setAttribute('aria-live', 'polite');
  announcement.setAttribute('aria-atomic', 'true');
  announcement.className = 'sr-only';
  announcement.textContent = message;
  
  document.body.appendChild(announcement);
  
  setTimeout(() => {
    document.body.removeChild(announcement);
  }, 1000);
};

// Usage
announceToScreenReader('Image uploaded successfully. Analysis in progress.');
```

### 6. Performance Monitoring

```typescript
// Track user journey metrics
const trackEvent = (eventName: string, properties: Record<string, any>) => {
  // Your analytics implementation
  analytics.track(eventName, {
    timestamp: Date.now(),
    session_id: sessionId,
    conversation_id: conversationId,
    ...properties
  });
};

// Usage
trackEvent('image_upload_completed', {
  image_type: imageType,
  file_size_kb: Math.round(file.size / 1024),
  analysis_confidence: result.analysis_confidence
});

trackEvent('conversation_message_sent', {
  message_length: message.length,
  suggested_question_used: usedSuggestedQuestion,
  data_completeness: result.data_completeness
});
```

## Integration Checklist

### Core Features
- [ ] Session creation and management implemented
- [ ] Progressive image upload with real-time feedback
- [ ] User choice screen with clear options
- [ ] Conversation interface with suggested questions
- [ ] Document upload support (receipts, warranties, manuals)
- [ ] Error handling for all API calls
- [ ] Loading states and progress indicators

### Conversation Lifecycle (Updated)
- [ ] **Persistent conversation state management** - no automatic expiry
- [ ] **Conversation resumption** - users can return to any active conversation
- [ ] **Explicit completion UI** - clear "Complete Conversation" buttons/flows
- [ ] **Active conversations list** - show all user's ongoing conversations
- [ ] **Conversation history persistence** - maintain chat history across sessions

### Technical Requirements
- [ ] Responsive design for mobile and desktop
- [ ] Accessibility features (ARIA labels, screen reader support)
- [ ] **Enhanced state persistence** (localStorage for conversation IDs and history)
- [ ] Performance monitoring and analytics
- [ ] File optimization and validation
- [ ] Offline capability (optional)

### New Recommended Features
- [ ] **Conversation management dashboard** - list, resume, or complete conversations
- [ ] **Data completeness indicators** - show progress toward complete appliance profiles
- [ ] **Multi-conversation support** - handle multiple appliances simultaneously
- [ ] **Conversation export/summary** - allow users to download conversation summaries

This guide provides a comprehensive foundation for integrating with the multi-image conversational AI system. For additional support or specific implementation questions, please refer to the API documentation or reach out to the development team.
