package com.llmops.knowledge.adapter;

import com.llmops.knowledge.dto.SensorDataDTO;

import java.util.List;
import java.util.UUID;

/**
 * 传感器数据处理器接口
 * 由适配器调用，处理接收到的传感器数据
 */
@FunctionalInterface
public interface SensorDataHandler {

    /**
     * 处理传感器数据
     * @param workspaceId 工作空间ID
     * @param dataList 传感器数据列表
     */
    void handle(UUID workspaceId, List<SensorDataDTO> dataList);
}
