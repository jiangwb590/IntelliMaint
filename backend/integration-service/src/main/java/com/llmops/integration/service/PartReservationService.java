package com.llmops.integration.service;

import com.llmops.common.feign.SparePartClient;
import com.llmops.integration.entity.PartReservationEntity;
import com.llmops.integration.entity.PartReservationEntity.ReservationStatus;
import com.llmops.integration.entity.WorkOrderEntity;
import com.llmops.integration.repository.PartReservationRepository;
import com.llmops.integration.repository.WorkOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * 备件预留服务
 * 管理工单与备件的预留/使用/归还全流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartReservationService {

    private final PartReservationRepository reservationRepository;
    private final WorkOrderRepository workOrderRepository;
    private final SparePartClient sparePartClient;

    /**
     * 为工单预留备件
     */
    @Transactional
    public PartReservationEntity reservePart(UUID workOrderId, UUID partId, String partCode,
                                              String partName, String partCategory,
                                              int quantity, BigDecimal unitPrice,
                                              String reason, String reservedByName) {
        // 校验工单存在
        WorkOrderEntity wo = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new RuntimeException("工单不存在: " + workOrderId));

        // 检查库存
        String stockStatus = "CONFIRMED";
        try {
            var stockResult = sparePartClient.getStock(partId, wo.getWorkspaceId() != null ? wo.getWorkspaceId().toString() : "");
            if (stockResult != null && stockResult.getData() != null) {
                var stock = stockResult.getData();
                if (stock.availableQuantity() < quantity) {
                    stockStatus = "UNAVAILABLE";
                    log.warn("备件[{}]库存不足: 需求={}, 可用={}", partCode, quantity, stock.availableQuantity());
                }
            }
        } catch (Exception e) {
            log.warn("查询备件库存失败，默认允许预留: {}", e.getMessage());
            stockStatus = "PENDING";
        }

        // 尝试远程预留库存
        if ("CONFIRMED".equals(stockStatus)) {
            try {
                sparePartClient.reserveStock(partId,
                        wo.getWorkspaceId() != null ? wo.getWorkspaceId().toString() : "",
                        new SparePartClient.ReserveRequest(quantity, reason, workOrderId.toString()));
            } catch (Exception e) {
                log.warn("远程预留库存失败: {}", e.getMessage());
                stockStatus = "PENDING";
            }
        }

        PartReservationEntity reservation = PartReservationEntity.builder()
                .workOrderId(workOrderId)
                .partId(partId)
                .partCode(partCode)
                .partName(partName)
                .partCategory(partCategory)
                .reservedQuantity(quantity)
                .usedQuantity(0)
                .returnedQuantity(0)
                .unitPrice(unitPrice)
                .status(ReservationStatus.RESERVED)
                .reason(reason)
                .reservedByName(reservedByName)
                .stockStatus(stockStatus)
                .workspaceId(wo.getWorkspaceId())
                .build();

        reservation = reservationRepository.save(reservation);
        log.info("工单[{}] 已预留备件[{}] x{}, 库存状态={}", wo.getOrderNumber(), partCode, quantity, stockStatus);
        return reservation;
    }

    /**
     * 记录备件使用
     */
    @Transactional
    public PartReservationEntity usePart(UUID reservationId, int usedQuantity) {
        PartReservationEntity reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("预留记录不存在: " + reservationId));

        int totalUsed = reservation.getUsedQuantity() + usedQuantity;
        if (totalUsed > reservation.getReservedQuantity()) {
            throw new IllegalArgumentException(
                    String.format("使用数量(%d)超过预留数量(%d)", totalUsed, reservation.getReservedQuantity()));
        }

        reservation.setUsedQuantity(totalUsed);
        if (totalUsed == reservation.getReservedQuantity()) {
            reservation.setStatus(ReservationStatus.USED);
        } else {
            reservation.setStatus(ReservationStatus.PARTIALLY_USED);
        }

        return reservationRepository.save(reservation);
    }

    /**
     * 归还备件
     */
    @Transactional
    public PartReservationEntity returnPart(UUID reservationId, int returnedQuantity) {
        PartReservationEntity reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("预留记录不存在: " + reservationId));

        int maxReturnable = reservation.getReservedQuantity() - reservation.getReturnedQuantity();
        if (returnedQuantity > maxReturnable) {
            throw new IllegalArgumentException(
                    String.format("归还数量(%d)超过可归还数量(%d)", returnedQuantity, maxReturnable));
        }

        reservation.setReturnedQuantity(reservation.getReturnedQuantity() + returnedQuantity);

        // 释放远程库存
        try {
            sparePartClient.releaseStock(reservation.getPartId(),
                    reservation.getWorkspaceId() != null ? reservation.getWorkspaceId().toString() : "",
                    new SparePartClient.ReleaseRequest(returnedQuantity, "工单备件归还"));
        } catch (Exception e) {
            log.warn("远程释放库存失败: {}", e.getMessage());
        }

        if (reservation.getReturnedQuantity() + reservation.getUsedQuantity() >= reservation.getReservedQuantity()) {
            reservation.setStatus(ReservationStatus.RETURNED);
        }

        return reservationRepository.save(reservation);
    }

    /**
     * 取消预留
     */
    @Transactional
    public void cancelReservation(UUID reservationId) {
        PartReservationEntity reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("预留记录不存在: " + reservationId));

        if (reservation.getStatus() == ReservationStatus.USED ||
                reservation.getStatus() == ReservationStatus.RETURNED) {
            throw new IllegalStateException("备件已使用或已归还，无法取消");
        }

        // 释放远程库存
        int toRelease = reservation.getReservedQuantity() - reservation.getUsedQuantity();
        if (toRelease > 0) {
            try {
                sparePartClient.releaseStock(reservation.getPartId(),
                        reservation.getWorkspaceId() != null ? reservation.getWorkspaceId().toString() : "",
                        new SparePartClient.ReleaseRequest(toRelease, "取消预留"));
            } catch (Exception e) {
                log.warn("远程释放库存失败: {}", e.getMessage());
            }
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(reservation);
        log.info("已取消预留[{}], 备件[{}], 释放数量={}", reservationId, reservation.getPartCode(), toRelease);
    }

    /**
     * 获取工单的备件预留列表
     */
    public List<PartReservationEntity> getWorkOrderReservations(UUID workOrderId) {
        return reservationRepository.findByWorkOrderIdOrderByCreatedAtAsc(workOrderId);
    }

    /**
     * 计算工单备件总费用
     */
    public BigDecimal calculateTotalPartsCost(UUID workOrderId) {
        List<PartReservationEntity> reservations = reservationRepository.findByWorkOrderIdOrderByCreatedAtAsc(workOrderId);
        return reservations.stream()
                .filter(r -> r.getStatus() != ReservationStatus.CANCELLED)
                .filter(r -> r.getUnitPrice() != null)
                .map(r -> r.getUnitPrice().multiply(BigDecimal.valueOf(r.getUsedQuantity() != null ? r.getUsedQuantity() : 0)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * 搜索备件（代理给 knowledge-service）
     */
    public List<SparePartClient.SparePartInfo> searchParts(String keyword, UUID workspaceId) {
        try {
            var result = sparePartClient.searchParts(keyword, workspaceId.toString());
            return result != null && result.getData() != null ? result.getData() : List.of();
        } catch (Exception e) {
            log.warn("搜索备件失败: {}", e.getMessage());
            return List.of();
        }
    }
}
