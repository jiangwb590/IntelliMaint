package com.llmops.knowledge.service;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.ResultCode;
import com.llmops.knowledge.dto.EquipmentTypeDictDTO;
import com.llmops.knowledge.dto.EquipmentTypeOptionDTO;
import com.llmops.knowledge.entity.EquipmentTypeDict;
import com.llmops.knowledge.repository.EquipmentTypeDictRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EquipmentTypeDictService {

    private final EquipmentTypeDictRepository repository;

    /** 获取活跃设备类型选项（下拉选择用） */
    public List<EquipmentTypeOptionDTO> listActiveOptions() {
        return repository.findByIsActiveTrueOrderBySortOrderAsc()
                .stream()
                .map(e -> new EquipmentTypeOptionDTO(e.getCode(), e.getLabel()))
                .collect(Collectors.toList());
    }

    /** 获取所有设备类型（管理用） */
    public List<EquipmentTypeDictDTO> listAll() {
        return repository.findAllByOrderBySortOrderAsc()
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    /** 按 code 查询 */
    public EquipmentTypeDictDTO getByCode(String code) {
        return repository.findByCode(code)
                .map(this::toDTO)
                .orElse(null);
    }

    /** 创建设备类型 */
    @Transactional
    public EquipmentTypeDictDTO create(CreateEquipmentTypeRequest req) {
        if (repository.existsByCode(req.getCode())) {
            throw new BusinessException(ResultCode.RESOURCE_ALREADY_EXISTS,
                    "设备类型编码 " + req.getCode() + " 已存在");
        }
        EquipmentTypeDict entity = new EquipmentTypeDict();
        entity.setCode(req.getCode());
        entity.setLabel(req.getLabel());
        entity.setDescription(req.getDescription());
        entity.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        entity.setIsActive(req.getIsActive() != null ? req.getIsActive() : true);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        repository.save(entity);
        log.info("设备类型已创建: code={}", req.getCode());
        return toDTO(entity);
    }

    /** 更新设备类型 */
    @Transactional
    public EquipmentTypeDictDTO update(String code, UpdateEquipmentTypeRequest req) {
        EquipmentTypeDict entity = repository.findByCode(code)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND,
                        "设备类型 " + code + " 不存在"));
        if (req.getLabel() != null) entity.setLabel(req.getLabel());
        if (req.getDescription() != null) entity.setDescription(req.getDescription());
        if (req.getSortOrder() != null) entity.setSortOrder(req.getSortOrder());
        if (req.getIsActive() != null) entity.setIsActive(req.getIsActive());
        entity.setUpdatedAt(LocalDateTime.now());
        repository.save(entity);
        log.info("设备类型已更新: code={}", code);
        return toDTO(entity);
    }

    /** 删除设备类型 */
    @Transactional
    public void delete(String code) {
        EquipmentTypeDict entity = repository.findByCode(code)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND,
                        "设备类型 " + code + " 不存在"));
        repository.delete(entity);
        log.info("设备类型已删除: code={}", code);
    }

    private EquipmentTypeDictDTO toDTO(EquipmentTypeDict entity) {
        EquipmentTypeDictDTO dto = new EquipmentTypeDictDTO();
        dto.setId(entity.getId());
        dto.setCode(entity.getCode());
        dto.setLabel(entity.getLabel());
        dto.setDescription(entity.getDescription());
        dto.setSortOrder(entity.getSortOrder());
        dto.setIsActive(entity.getIsActive());
        return dto;
    }

    @Data
    public static class CreateEquipmentTypeRequest {
        private String code;
        private String label;
        private String description;
        private Integer sortOrder;
        private Boolean isActive;
    }

    @Data
    public static class UpdateEquipmentTypeRequest {
        private String label;
        private String description;
        private Integer sortOrder;
        private Boolean isActive;
    }
}
