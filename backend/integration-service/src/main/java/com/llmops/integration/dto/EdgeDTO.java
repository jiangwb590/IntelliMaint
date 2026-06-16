package com.llmops.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 边缘计算相关DTO
 */
public class EdgeDTO {

    // ==================== 设备 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeviceSummary {
        private UUID id;
        private String name;
        private String deviceCode;
        private String type;
        private String status;
        private String ipAddress;
        private String protocol;
        private String firmwareVersion;
        private String location;
        private Integer streamCount;
        private String lastHeartbeatAt;
        private String createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeviceDetail {
        private UUID id;
        private String name;
        private String deviceCode;
        private String type;
        private String status;
        private String ipAddress;
        private String macAddress;
        private String protocol;
        private String firmwareVersion;
        private Map<String, Object> configData;
        private String lastHeartbeatAt;
        private String location;
        private String description;
        private List<DataStreamItem> streams;
        private String createdAt;
        private String updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateDeviceRequest {
        private String name;
        private String deviceCode;
        private String type;
        private String ipAddress;
        private String macAddress;
        private String protocol;
        private String firmwareVersion;
        private Map<String, Object> configData;
        private String location;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateDeviceRequest {
        private String name;
        private String type;
        private String ipAddress;
        private String macAddress;
        private String protocol;
        private String firmwareVersion;
        private Map<String, Object> configData;
        private String location;
        private String description;
        private String status;
    }

    // ==================== 数据流 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DataStreamItem {
        private UUID id;
        private UUID deviceId;
        private String name;
        private String streamCode;
        private String dataType;
        private String unitOfMeasure;
        private Integer samplingIntervalMs;
        private List<Map<String, Object>> alertRules;
        private Boolean isEnabled;
        private Double lastValue;
        private String lastValueAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateStreamRequest {
        private UUID deviceId;
        private String name;
        private String streamCode;
        private String dataType;
        private String unitOfMeasure;
        private Integer samplingIntervalMs;
        private List<Map<String, Object>> alertRules;
        private Boolean isEnabled;
    }

    // ==================== 命令 ====================

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommandSummary {
        private UUID id;
        private UUID deviceId;
        private String deviceName;
        private String name;
        private String commandType;
        private String status;
        private String sentByName;
        private String sentAt;
        private String completedAt;
        private String errorMessage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CommandDetail {
        private UUID id;
        private UUID deviceId;
        private String deviceName;
        private String name;
        private String commandType;
        private Map<String, Object> payload;
        private String status;
        private String sentByName;
        private String sentAt;
        private String acknowledgedAt;
        private String completedAt;
        private Map<String, Object> resultData;
        private String errorMessage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SendCommandRequest {
        private UUID deviceId;
        private String name;
        private String commandType;
        private Map<String, Object> payload;
    }
}
