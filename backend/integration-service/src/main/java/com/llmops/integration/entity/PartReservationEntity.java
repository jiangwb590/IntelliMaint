package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 备件预留实体
 * 记录工单对备件的预留/使用/归还全流程
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "part_reservation")
public class PartReservationEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /** 关联工单ID */
    @Column(name = "work_order_id", nullable = false)
    private UUID workOrderId;

    /** 备件ID */
    @Column(name = "part_id", nullable = false)
    private UUID partId;

    /** 备件编码 */
    @Column(name = "part_code", length = 50)
    private String partCode;

    /** 备件名称 */
    @Column(name = "part_name", length = 200)
    private String partName;

    /** 备件分类 */
    @Column(name = "part_category", length = 100)
    private String partCategory;

    /** 预留数量 */
    @Column(name = "reserved_quantity", nullable = false)
    private Integer reservedQuantity;

    /** 实际使用数量 */
    @Column(name = "used_quantity")
    private Integer usedQuantity;

    /** 归还数量 */
    @Column(name = "returned_quantity")
    private Integer returnedQuantity;

    /** 单价 */
    @Column(name = "unit_price")
    private java.math.BigDecimal unitPrice;

    /** 预留状态: RESERVED / PARTIALLY_USED / USED / RETURNED / CANCELLED */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20)
    private ReservationStatus status;

    /** 预留原因 */
    @Column(name = "reason", length = 500)
    private String reason;

    /** 预留人ID */
    @Column(name = "reserved_by")
    private UUID reservedBy;

    /** 预留人姓名 */
    @Column(name = "reserved_by_name", length = 100)
    private String reservedByName;

    /** 库存确认状态: PENDING / CONFIRMED / UNAVAILABLE */
    @Column(name = "stock_status", length = 20)
    private String stockStatus;

    /** 工作空间ID */
    @Column(name = "workspace_id")
    private UUID workspaceId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum ReservationStatus {
        RESERVED,       // 已预留
        PARTIALLY_USED, // 部分使用
        USED,           // 已使用
        RETURNED,       // 已归还
        CANCELLED       // 已取消
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (status == null) status = ReservationStatus.RESERVED;
        if (usedQuantity == null) usedQuantity = 0;
        if (returnedQuantity == null) returnedQuantity = 0;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
