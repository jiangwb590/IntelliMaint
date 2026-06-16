package com.llmops.integration.service;

import com.llmops.integration.dto.EdgeDTO;
import com.llmops.integration.entity.EdgeCommandEntity;
import com.llmops.integration.entity.EdgeDataStreamEntity;
import com.llmops.integration.entity.EdgeDeviceEntity;
import com.llmops.integration.repository.EdgeCommandRepository;
import com.llmops.integration.repository.EdgeDataStreamRepository;
import com.llmops.integration.repository.EdgeDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 边缘计算管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EdgeService {

    private final EdgeDeviceRepository deviceRepository;
    private final EdgeDataStreamRepository streamRepository;
    private final EdgeCommandRepository commandRepository;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 设备管理 ====================

    @Transactional
    public EdgeDTO.DeviceDetail createDevice(UUID workspaceId, EdgeDTO.CreateDeviceRequest request) {
        deviceRepository.findByDeviceCode(request.getDeviceCode()).ifPresent(d -> {
            throw new IllegalArgumentException("Device code already exists: " + request.getDeviceCode());
        });

        EdgeDeviceEntity entity = EdgeDeviceEntity.builder()
                .workspaceId(workspaceId)
                .name(request.getName())
                .deviceCode(request.getDeviceCode())
                .type(request.getType())
                .status("OFFLINE")
                .ipAddress(request.getIpAddress())
                .macAddress(request.getMacAddress())
                .protocol(request.getProtocol())
                .firmwareVersion(request.getFirmwareVersion())
                .configData(request.getConfigData())
                .location(request.getLocation())
                .description(request.getDescription())
                .build();
        entity = deviceRepository.save(entity);
        return toDeviceDetail(entity, Collections.emptyList());
    }

    public List<EdgeDTO.DeviceSummary> getDevices(UUID workspaceId, String type, String status) {
        List<EdgeDeviceEntity> devices;
        if (type != null) {
            devices = deviceRepository.findByWorkspaceIdAndTypeOrderByCreatedAtDesc(workspaceId, type);
        } else if (status != null) {
            devices = deviceRepository.findByWorkspaceIdAndStatusOrderByCreatedAtDesc(workspaceId, status);
        } else {
            devices = deviceRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        }
        // Batch load stream counts to avoid N+1
        Map<UUID, Long> streamCounts = devices.stream()
                .collect(Collectors.toMap(EdgeDeviceEntity::getId,
                        d -> (long) streamRepository.findByDeviceIdOrderByCreatedAtDesc(d.getId()).size()));
        return devices.stream().map(d -> toDeviceSummary(d, streamCounts.getOrDefault(d.getId(), 0L).intValue()))
                .collect(Collectors.toList());
    }

    public EdgeDTO.DeviceDetail getDeviceDetail(UUID workspaceId, UUID deviceId) {
        EdgeDeviceEntity device = findDeviceOrFail(deviceId);
        if (!device.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Device does not belong to this workspace");
        }
        List<EdgeDataStreamEntity> streams = streamRepository.findByDeviceIdOrderByCreatedAtDesc(deviceId);
        return toDeviceDetail(device, streams);
    }

    @Transactional
    public EdgeDTO.DeviceDetail updateDevice(UUID workspaceId, UUID deviceId, EdgeDTO.UpdateDeviceRequest request) {
        EdgeDeviceEntity entity = findDeviceOrFail(deviceId);
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Device does not belong to this workspace");
        }
        if (request.getName() != null) entity.setName(request.getName());
        if (request.getType() != null) entity.setType(request.getType());
        if (request.getIpAddress() != null) entity.setIpAddress(request.getIpAddress());
        if (request.getMacAddress() != null) entity.setMacAddress(request.getMacAddress());
        if (request.getProtocol() != null) entity.setProtocol(request.getProtocol());
        if (request.getFirmwareVersion() != null) entity.setFirmwareVersion(request.getFirmwareVersion());
        if (request.getConfigData() != null) entity.setConfigData(request.getConfigData());
        if (request.getLocation() != null) entity.setLocation(request.getLocation());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getStatus() != null) entity.setStatus(request.getStatus());
        entity = deviceRepository.save(entity);

        List<EdgeDataStreamEntity> streams = streamRepository.findByDeviceIdOrderByCreatedAtDesc(deviceId);
        return toDeviceDetail(entity, streams);
    }

    @Transactional
    public void deleteDevice(UUID workspaceId, UUID deviceId) {
        EdgeDeviceEntity entity = findDeviceOrFail(deviceId);
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Device does not belong to this workspace");
        }
        // Delete associated streams
        List<EdgeDataStreamEntity> streams = streamRepository.findByDeviceIdOrderByCreatedAtDesc(deviceId);
        streamRepository.deleteAll(streams);
        deviceRepository.delete(entity);
    }

    // ==================== 数据流 ====================

    @Transactional
    public EdgeDTO.DataStreamItem createStream(UUID workspaceId, EdgeDTO.CreateStreamRequest request) {
        EdgeDeviceEntity device = findDeviceOrFail(request.getDeviceId());
        if (!device.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Device does not belong to this workspace");
        }

        EdgeDataStreamEntity entity = EdgeDataStreamEntity.builder()
                .workspaceId(workspaceId)
                .deviceId(request.getDeviceId())
                .name(request.getName())
                .streamCode(request.getStreamCode())
                .dataType(request.getDataType())
                .unitOfMeasure(request.getUnitOfMeasure())
                .samplingIntervalMs(request.getSamplingIntervalMs())
                .alertRules(request.getAlertRules())
                .isEnabled(request.getIsEnabled() != null ? request.getIsEnabled() : true)
                .build();
        entity = streamRepository.save(entity);
        return toStreamItem(entity);
    }

    public List<EdgeDTO.DataStreamItem> getStreams(UUID workspaceId, UUID deviceId) {
        if (deviceId != null) {
            return streamRepository.findByWorkspaceIdAndDeviceIdOrderByCreatedAtDesc(workspaceId, deviceId)
                    .stream().map(this::toStreamItem).collect(Collectors.toList());
        }
        return streamRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId)
                .stream().map(this::toStreamItem).collect(Collectors.toList());
    }

    @Transactional
    public void deleteStream(UUID workspaceId, UUID streamId) {
        EdgeDataStreamEntity entity = streamRepository.findById(streamId)
                .orElseThrow(() -> new IllegalArgumentException("Stream not found: " + streamId));
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Stream does not belong to this workspace");
        }
        streamRepository.delete(entity);
    }

    // ==================== 命令 ====================

    @Transactional
    public EdgeDTO.CommandDetail sendCommand(UUID workspaceId, UUID userId, String userName,
                                              EdgeDTO.SendCommandRequest request) {
        EdgeDeviceEntity device = findDeviceOrFail(request.getDeviceId());
        if (!device.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Device does not belong to this workspace");
        }
        if (!"ONLINE".equals(device.getStatus())) {
            throw new IllegalArgumentException("Device is not online: " + device.getDeviceCode());
        }

        EdgeCommandEntity entity = EdgeCommandEntity.builder()
                .workspaceId(workspaceId)
                .deviceId(request.getDeviceId())
                .name(request.getName() != null ? request.getName() : request.getCommandType() + "-" + device.getDeviceCode())
                .commandType(request.getCommandType())
                .payload(request.getPayload())
                .status("PENDING")
                .sentBy(userId)
                .sentByName(userName)
                .build();
        entity = commandRepository.save(entity);

        // Simulate async command dispatch
        entity.setStatus("SENT");
        entity.setSentAt(LocalDateTime.now());
        entity = commandRepository.save(entity);
        log.info("Edge command sent: {} -> device {}", request.getName(), device.getDeviceCode());

        return toCommandDetail(entity, device.getName());
    }

    public List<EdgeDTO.CommandSummary> getCommands(UUID workspaceId, UUID deviceId, String status) {
        List<EdgeCommandEntity> commands;
        if (deviceId != null) {
            commands = commandRepository.findByWorkspaceIdAndDeviceIdOrderByCreatedAtDesc(workspaceId, deviceId);
        } else if (status != null) {
            commands = commandRepository.findByWorkspaceIdAndStatusOrderByCreatedAtDesc(workspaceId, status);
        } else {
            commands = commandRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        }
        // Batch load device names to avoid N+1
        Set<UUID> deviceIds = commands.stream().map(EdgeCommandEntity::getDeviceId).collect(Collectors.toSet());
        Map<UUID, String> deviceNames = deviceRepository.findAllById(deviceIds).stream()
                .collect(Collectors.toMap(EdgeDeviceEntity::getId, EdgeDeviceEntity::getName));
        return commands.stream().map(c ->
                toCommandSummary(c, deviceNames.getOrDefault(c.getDeviceId(), "Unknown"))
        ).collect(Collectors.toList());
    }

    public EdgeDTO.CommandDetail getCommandDetail(UUID workspaceId, UUID commandId) {
        EdgeCommandEntity entity = commandRepository.findById(commandId)
                .orElseThrow(() -> new IllegalArgumentException("Command not found: " + commandId));
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Command does not belong to this workspace");
        }
        String deviceName = deviceRepository.findById(entity.getDeviceId())
                .map(EdgeDeviceEntity::getName).orElse("Unknown");
        return toCommandDetail(entity, deviceName);
    }

    // ==================== Private Helpers ====================

    private EdgeDeviceEntity findDeviceOrFail(UUID deviceId) {
        return deviceRepository.findById(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("Device not found: " + deviceId));
    }

    private EdgeDTO.DeviceSummary toDeviceSummary(EdgeDeviceEntity e, int streamCount) {
        return EdgeDTO.DeviceSummary.builder()
                .id(e.getId())
                .name(e.getName())
                .deviceCode(e.getDeviceCode())
                .type(e.getType())
                .status(e.getStatus())
                .ipAddress(e.getIpAddress())
                .protocol(e.getProtocol())
                .firmwareVersion(e.getFirmwareVersion())
                .location(e.getLocation())
                .streamCount(streamCount)
                .lastHeartbeatAt(e.getLastHeartbeatAt() != null ? e.getLastHeartbeatAt().format(FMT) : null)
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .build();
    }

    private EdgeDTO.DeviceDetail toDeviceDetail(EdgeDeviceEntity e, List<EdgeDataStreamEntity> streams) {
        return EdgeDTO.DeviceDetail.builder()
                .id(e.getId())
                .name(e.getName())
                .deviceCode(e.getDeviceCode())
                .type(e.getType())
                .status(e.getStatus())
                .ipAddress(e.getIpAddress())
                .macAddress(e.getMacAddress())
                .protocol(e.getProtocol())
                .firmwareVersion(e.getFirmwareVersion())
                .configData(e.getConfigData())
                .lastHeartbeatAt(e.getLastHeartbeatAt() != null ? e.getLastHeartbeatAt().format(FMT) : null)
                .location(e.getLocation())
                .description(e.getDescription())
                .streams(streams.stream().map(this::toStreamItem).collect(Collectors.toList()))
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .updatedAt(e.getUpdatedAt() != null ? e.getUpdatedAt().format(FMT) : null)
                .build();
    }

    private EdgeDTO.DataStreamItem toStreamItem(EdgeDataStreamEntity e) {
        return EdgeDTO.DataStreamItem.builder()
                .id(e.getId())
                .deviceId(e.getDeviceId())
                .name(e.getName())
                .streamCode(e.getStreamCode())
                .dataType(e.getDataType())
                .unitOfMeasure(e.getUnitOfMeasure())
                .samplingIntervalMs(e.getSamplingIntervalMs())
                .alertRules(e.getAlertRules())
                .isEnabled(e.getIsEnabled())
                .lastValue(e.getLastValue())
                .lastValueAt(e.getLastValueAt() != null ? e.getLastValueAt().format(FMT) : null)
                .build();
    }

    private EdgeDTO.CommandSummary toCommandSummary(EdgeCommandEntity e, String deviceName) {
        return EdgeDTO.CommandSummary.builder()
                .id(e.getId())
                .deviceId(e.getDeviceId())
                .deviceName(deviceName)
                .name(e.getName())
                .commandType(e.getCommandType())
                .status(e.getStatus())
                .sentByName(e.getSentByName())
                .sentAt(e.getSentAt() != null ? e.getSentAt().format(FMT) : null)
                .completedAt(e.getCompletedAt() != null ? e.getCompletedAt().format(FMT) : null)
                .errorMessage(e.getErrorMessage())
                .build();
    }

    private EdgeDTO.CommandDetail toCommandDetail(EdgeCommandEntity e, String deviceName) {
        return EdgeDTO.CommandDetail.builder()
                .id(e.getId())
                .deviceId(e.getDeviceId())
                .deviceName(deviceName)
                .name(e.getName())
                .commandType(e.getCommandType())
                .payload(e.getPayload())
                .status(e.getStatus())
                .sentByName(e.getSentByName())
                .sentAt(e.getSentAt() != null ? e.getSentAt().format(FMT) : null)
                .acknowledgedAt(e.getAcknowledgedAt() != null ? e.getAcknowledgedAt().format(FMT) : null)
                .completedAt(e.getCompletedAt() != null ? e.getCompletedAt().format(FMT) : null)
                .resultData(e.getResultData())
                .errorMessage(e.getErrorMessage())
                .build();
    }
}
