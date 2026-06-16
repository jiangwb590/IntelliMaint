package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 设备导入结果DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EquipmentImportResultDTO {
    
    /**
     * 总行数
     */
    private Integer totalRows;
    
    /**
     * 成功导入数量
     */
    private Integer successCount;
    
    /**
     * 失败数量
     */
    private Integer failedCount;
    
    /**
     * 更新数量（已存在的设备）
     */
    private Integer updatedCount;
    
    /**
     * 失败详情
     */
    @Builder.Default
    private List<ImportError> errors = new ArrayList<>();
    
    /**
     * 导入的设备ID列表
     */
    @Builder.Default
    private List<String> importedIds = new ArrayList<>();
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImportError {
        /**
         * 行号
         */
        private Integer rowNumber;
        
        /**
         * 设备名称
         */
        private String equipmentName;
        
        /**
         * 设备编码
         */
        private String equipmentCode;
        
        /**
         * 错误信息
         */
        private String errorMessage;
    }
}
