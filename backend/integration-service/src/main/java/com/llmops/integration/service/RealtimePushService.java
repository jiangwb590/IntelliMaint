package com.llmops.integration.service;

import com.llmops.integration.websocket.RealtimePushHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 实时推送服务
 * 提供便捷的消息推送接口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RealtimePushService {

    private final RealtimePushHandler realtimePushHandler;

    /**
     * 推送设备告警
     */
    public void pushDeviceAlert(UUID workspaceId, String equipmentName, String alertMessage) {
        String alertId = UUID.randomUUID().toString();
        realtimePushHandler.pushAlert(workspaceId, alertId, "device", equipmentName, alertMessage);
        log.info("推送设备告警: workspaceId={}, equipment={}, message={}", workspaceId, equipmentName, alertMessage);
    }

    /**
     * 推送故障告警
     */
    public void pushFaultAlert(UUID workspaceId, String faultCaseId, String equipmentName, String faultDescription) {
        realtimePushHandler.pushAlert(workspaceId, faultCaseId, "fault", equipmentName, faultDescription);
        log.info("推送故障告警: workspaceId={}, faultCaseId={}, equipment={}", workspaceId, faultCaseId, equipmentName);
    }

    /**
     * 推送工单创建通知
     */
    public void pushWorkOrderCreated(UUID workspaceId, String workOrderId, String title) {
        realtimePushHandler.pushWorkOrderStatus(workspaceId, workOrderId, "CREATED", title);
        log.info("推送工单创建: workspaceId={}, workOrderId={}", workspaceId, workOrderId);
    }

    /**
     * 推送工单状态变更
     */
    public void pushWorkOrderStatusChanged(UUID workspaceId, String workOrderId, String status, String title) {
        realtimePushHandler.pushWorkOrderStatus(workspaceId, workOrderId, status, title);
        log.info("推送工单状态变更: workspaceId={}, workOrderId={}, status={}", workspaceId, workOrderId, status);
    }

    /**
     * 推送诊断完成通知
     */
    public void pushDiagnosisCompleted(UUID workspaceId, String faultCaseId, String diagnosis, Double confidence) {
        realtimePushHandler.pushDiagnosisResult(workspaceId, faultCaseId, diagnosis, confidence);
        log.info("推送诊断完成: workspaceId={}, faultCaseId={}, confidence={}", workspaceId, faultCaseId, confidence);
    }

    /**
     * 推送派工通知
     */
    public void pushDispatchNotification(UUID workspaceId, String workOrderId, String technicianName, String equipment) {
        String message = String.format(
                "{\"type\":\"dispatch\",\"data\":{\"workOrderId\":\"%s\",\"technicianName\":\"%s\",\"equipment\":\"%s\",\"timestamp\":\"%s\"}}",
                workOrderId, technicianName, equipment, java.time.Instant.now().toString()
        );
        realtimePushHandler.pushToWorkspace(workspaceId, message);
        log.info("推送派工通知: workspaceId={}, workOrderId={}, technician={}", workspaceId, workOrderId, technicianName);
    }
}
