package com.llmops.knowledge.adapter;

import com.llmops.knowledge.adapter.config.AdapterConfig;
import com.llmops.knowledge.dto.SensorDataDTO;

import java.util.List;

/**
 * 传感器数据适配器接口
 * 定义数据源接入的标准规范，支持多种数据源类型的扩展
 * 
 * @param <C> 配置类型，继承自AdapterConfig
 */
public interface SensorDataAdapter<C extends AdapterConfig> {

    /**
     * 获取适配器类型标识
     * @return 类型标识，如 REST_API, MQTT, OPC_UA, JDBC 等
     */
    String getType();

    /**
     * 获取适配器名称（用于显示）
     * @return 适配器名称
     */
    String getName();

    /**
     * 获取适配器描述
     * @return 描述信息
     */
    String getDescription();

    /**
     * 初始化适配器
     * @param config 适配器配置
     * @throws AdapterException 初始化失败时抛出
     */
    void initialize(C config) throws AdapterException;

    /**
     * 启动适配器
     * 开始接收/拉取数据
     * @throws AdapterException 启动失败时抛出
     */
    void start() throws AdapterException;

    /**
     * 停止适配器
     * 停止数据接收，释放资源
     */
    void stop();

    /**
     * 重启适配器
     */
    default void restart() throws AdapterException {
        stop();
        start();
    }

    /**
     * 检查适配器健康状态
     * @return 健康状态
     */
    AdapterHealthStatus healthCheck();

    /**
     * 获取当前配置
     * @return 配置对象
     */
    C getConfig();

    /**
     * 更新配置（热更新）
     * @param config 新配置
     */
    void updateConfig(C config) throws AdapterException;

    /**
     * 是否正在运行
     * @return 运行状态
     */
    boolean isRunning();

    /**
     * 手动触发一次数据拉取（仅适用于拉取型适配器）
     * @return 拉取到的数据列表
     * @throws AdapterException 拉取失败时抛出
     */
    default List<SensorDataDTO> pull() throws AdapterException {
        throw new UnsupportedOperationException("This adapter does not support pull operation");
    }

    /**
     * 设置数据处理器
     * 当适配器接收到数据时，调用处理器进行数据处理
     * @param handler 数据处理器
     */
    void setDataHandler(SensorDataHandler handler);

    /**
     * 获取适配器统计信息
     * @return 统计信息
     */
    AdapterStatistics getStatistics();
}
