package com.llmops.knowledge.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 传感器数据DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "传感器数据接收DTO")
public class SensorDataDTO {

    @Schema(description = "设备ID")
    private String equipmentId;

    @Schema(description = "设备编码", example = "CNC-001")
    private String equipmentCode;

    @Schema(description = "传感器编码", example = "TEMP-001")
    private String sensorCode;

    @Schema(description = "传感器名称", example = "主轴温度传感器")
    private String sensorName;

    @NotBlank(message = "传感器类型不能为空")
    @Schema(description = "传感器类型: TEMPERATURE/PRESSURE/VIBRATION/VOLTAGE/CURRENT/SPEED/FLOW/LEVEL/CUSTOM")
    private String sensorType;

    @NotNull(message = "数值不能为空")
    @Schema(description = "传感器数值")
    private Double value;

    @Schema(description = "单位", example = "°C")
    private String unit;

    @Schema(description = "数据采集时间，不传则使用当前时间")
    private LocalDateTime timestamp;

    @Schema(description = "数据来源: IOT_GATEWAY/SCADA/PLC/MANUAL/API")
    private String dataSource;

    @Schema(description = "预警阈值下限")
    private Double thresholdMin;

    @Schema(description = "预警阈值上限")
    private Double thresholdMax;

    @Schema(description = "扩展数据(JSON)")
    private Map<String, Object> extraData;

    /**
     * 批量传感器数据DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchSensorDataDTO {
        @Schema(description = "设备ID或编码")
        private String equipment;

        @Schema(description = "数据来源")
        private String dataSource;

        @Schema(description = "传感器数据列表")
        private List<SensorDataDTO> sensors;
    }
}
