package com.llmops.auth.service;

import com.llmops.auth.dto.WorkspaceDTO;
import com.llmops.auth.entity.Workspace;
import com.llmops.auth.repository.WorkspaceRepository;
import com.llmops.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 工作空间服务
 */
@Service
@RequiredArgsConstructor
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;

    /**
     * 创建工作空间
     */
    @Transactional
    public WorkspaceDTO createWorkspace(WorkspaceDTO dto, UUID userId) {
        Workspace workspace = new Workspace();
        workspace.setName(dto.getName());
        workspace.setOwnerId(userId);
        workspace.setSettings(dto.getSettings());
        workspace.setCreatedAt(LocalDateTime.now());
        workspace.setUpdatedAt(LocalDateTime.now());
        workspace.setCreatedBy(userId.toString());
        workspace.setUpdatedBy(userId.toString());

        workspace = workspaceRepository.save(workspace);
        return convertToDTO(workspace);
    }

    /**
     * 获取工作空间详情
     */
    public WorkspaceDTO getWorkspace(UUID id) {
        Workspace workspace = workspaceRepository.findById(id)
                .orElseThrow(() -> new BusinessException("工作空间不存在"));
        return convertToDTO(workspace);
    }

    /**
     * 获取用户的工作空间列表
     */
    public List<WorkspaceDTO> listUserWorkspaces(UUID userId) {
        return workspaceRepository.findByOwnerId(userId).stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 转换为DTO
     */
    private WorkspaceDTO convertToDTO(Workspace workspace) {
        WorkspaceDTO dto = new WorkspaceDTO();
        dto.setId(workspace.getId());
        dto.setName(workspace.getName());
        dto.setOwnerId(workspace.getOwnerId());
        dto.setSettings(workspace.getSettings());
        dto.setCreatedAt(workspace.getCreatedAt());
        dto.setUpdatedAt(workspace.getUpdatedAt());
        return dto;
    }
}
