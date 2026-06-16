package com.llmops.ai.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "model_configs")
public class ModelConfig extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "provider_id", nullable = false)
    private UUID providerId;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(name = "display_name", length = 200)
    private String displayName;

    @Column(name = "model_type", length = 50)
    private String modelType;

    @Column(name = "max_tokens")
    private Integer maxTokens;

    @Column(name = "input_price")
    private Double inputPrice;

    @Column(name = "output_price")
    private Double outputPrice;

    @Column(name = "supports_function_call")
    private Boolean supportsFunctionCall = false;

    @Column(name = "supports_vision")
    private Boolean supportsVision = false;

    @Column(name = "is_enabled")
    private Boolean isEnabled = true;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "capabilities")
    private Map<String, Object> capabilities;
}
