package com.llmops.conversation.service;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.PageResult;
import com.llmops.conversation.dto.*;
import com.llmops.conversation.entity.Conversation;
import com.llmops.conversation.entity.Message;
import com.llmops.conversation.repository.ConversationRepository;
import com.llmops.conversation.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 会话服务
 */
@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;

    /**
     * 创建会话
     */
    @Transactional
    public ConversationDTO createConversation(CreateConversationRequest request, UUID userId) {
        Conversation conversation = new Conversation();
        conversation.setUserId(userId);
        conversation.setWorkspaceId(request.getWorkspaceId() != null ?
                request.getWorkspaceId() : UUID.randomUUID());
        conversation.setAppId(request.getAppId());
        conversation.setTitle(request.getTitle() != null ? request.getTitle() : "新对话");
        conversation.setModelName(request.getModelName());
        conversation.setMessageCount(0);
        conversation.setTokenUsage(0L);
        conversation.setIsPinned(false);
        conversation.setLastMessageAt(LocalDateTime.now());

        conversation = conversationRepository.save(conversation);
        return convertToDTO(conversation);
    }

    /**
     * 获取会话详情
     */
    public ConversationDTO getConversation(UUID conversationId, UUID userId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException("会话不存在"));

        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权访问此会话");
        }

        return convertToDTO(conversation);
    }

    /**
     * 删除会话
     */
    @Transactional
    public void deleteConversation(UUID conversationId, UUID userId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException("会话不存在"));

        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权删除此会话");
        }

        // 删除会话及所有消息
        messageRepository.deleteByConversationId(conversationId);
        conversationRepository.delete(conversation);
    }

    /**
     * 获取用户会话列表
     */
    public PageResult<ConversationDTO> listConversations(UUID userId, UUID appId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Conversation> conversations = conversationRepository
                .findByUserIdAndAppIdOrderByIsPinnedDescLastMessageAtDesc(userId, appId, pageable);

        List<ConversationDTO> dtos = conversations.getContent().stream()
                .map(this::convertToDTO)
                .toList();

        return PageResult.of(page, size, conversations.getTotalElements(), dtos);
    }

    /**
     * 置顶/取消置顶会话
     */
    @Transactional
    public void togglePin(UUID conversationId, UUID userId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException("会话不存在"));

        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权操作此会话");
        }

        conversation.setIsPinned(!conversation.getIsPinned());
        conversationRepository.save(conversation);
    }

    /**
     * 更新会话标题
     */
    @Transactional
    public void updateTitle(UUID conversationId, UUID userId, String title) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException("会话不存在"));

        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权操作此会话");
        }

        conversation.setTitle(title);
        conversationRepository.save(conversation);
    }

    /**
     * 转换为DTO
     */
    private ConversationDTO convertToDTO(Conversation conversation) {
        ConversationDTO dto = new ConversationDTO();
        dto.setId(conversation.getId());
        dto.setUserId(conversation.getUserId());
        dto.setWorkspaceId(conversation.getWorkspaceId());
        dto.setAppId(conversation.getAppId());
        dto.setTitle(conversation.getTitle());
        dto.setModelName(conversation.getModelName());
        dto.setMessageCount(conversation.getMessageCount());
        dto.setTokenUsage(conversation.getTokenUsage());
        dto.setIsPinned(conversation.getIsPinned());
        dto.setLastMessageAt(conversation.getLastMessageAt());
        dto.setCreatedAt(conversation.getCreatedAt());
        return dto;
    }
}
