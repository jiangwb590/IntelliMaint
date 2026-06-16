package com.llmops.knowledge.adapter;

import com.llmops.knowledge.adapter.config.AdapterConfig;

/**
 * 适配器工厂接口
 */
@FunctionalInterface
public interface AdapterFactory {

    /**
     * 创建适配器实例
     * @param config 配置
     * @return 适配器实例
     * @throws RuntimeException 创建失败时抛出
     */
    SensorDataAdapter<?> create(AdapterConfig config);
}
