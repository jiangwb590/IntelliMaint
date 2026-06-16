package com.llmops.knowledge.adapter;

import com.llmops.knowledge.adapter.config.AdapterConfig;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 传感器数据适配器抽象基类
 * 提供通用功能实现
 */
@Slf4j
@Getter
public abstract class AbstractSensorDataAdapter<C extends AdapterConfig> implements SensorDataAdapter<C> {

    protected C config;
    protected SensorDataHandler dataHandler;
    protected volatile boolean running = false;
    protected LocalDateTime startTime;

    // 统计信息
    protected final AtomicLong totalDataCount = new AtomicLong(0);
    protected final AtomicLong successCount = new AtomicLong(0);
    protected final AtomicLong failureCount = new AtomicLong(0);
    protected final AtomicReference<LocalDateTime> lastDataTime = new AtomicReference<>();
    protected final AtomicReference<LocalDateTime> lastFailureTime = new AtomicReference<>();
    protected final AtomicReference<String> lastErrorMessage = new AtomicReference<>();
    protected int restartCount = 0;

    @Override
    public void initialize(C config) throws AdapterException {
        try {
            config.validate();
            this.config = config;
            log.info("Adapter initialized: type={}, id={}", getType(), config.getConfigId());
        } catch (Exception e) {
            throw new AdapterException(config.getConfigId(), getType(), "Failed to initialize adapter", e);
        }
    }

    @Override
    public void start() throws AdapterException {
        if (running) {
            log.warn("Adapter is already running: type={}, id={}", getType(), config.getConfigId());
            return;
        }

        try {
            doStart();
            running = true;
            startTime = LocalDateTime.now();
            restartCount++;
            log.info("Adapter started: type={}, id={}", getType(), config.getConfigId());
        } catch (Exception e) {
            throw new AdapterException(config.getConfigId(), getType(), "Failed to start adapter", e);
        }
    }

    @Override
    public void stop() {
        if (!running) {
            return;
        }

        try {
            doStop();
            running = false;
            log.info("Adapter stopped: type={}, id={}", getType(), config.getConfigId());
        } catch (Exception e) {
            log.error("Error stopping adapter: type={}, id={}", getType(), config.getConfigId(), e);
        }
    }

    @Override
    public void updateConfig(C config) throws AdapterException {
        boolean wasRunning = running;
        if (wasRunning) {
            stop();
        }
        initialize(config);
        if (wasRunning) {
            start();
        }
        log.info("Adapter config updated: type={}, id={}", getType(), config.getConfigId());
    }

    @Override
    public void setDataHandler(SensorDataHandler handler) {
        this.dataHandler = handler;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public C getConfig() {
        return config;
    }

    @Override
    public AdapterHealthStatus healthCheck() {
        if (!running) {
            return AdapterHealthStatus.builder()
                    .status(AdapterHealthStatus.Status.DOWN)
                    .connected(false)
                    .lastErrorMessage("Adapter is not running")
                    .build();
        }

        return doHealthCheck();
    }

    @Override
    public AdapterStatistics getStatistics() {
        long runningSeconds = startTime != null ? 
                ChronoUnit.SECONDS.between(startTime, LocalDateTime.now()) : 0;
        
        double avgPerSecond = runningSeconds > 0 ? 
                (double) totalDataCount.get() / runningSeconds : 0;

        return AdapterStatistics.builder()
                .totalDataCount(totalDataCount.get())
                .successCount(successCount.get())
                .failureCount(failureCount.get())
                .lastDataTime(lastDataTime.get())
                .totalRunningSeconds(runningSeconds)
                .restartCount(restartCount)
                .avgDataPerSecond(avgPerSecond)
                .build();
    }

    /**
     * 处理接收到的数据
     */
    protected void processData(java.util.UUID workspaceId, java.util.List<com.llmops.knowledge.dto.SensorDataDTO> dataList) {
        if (dataHandler == null) {
            log.warn("No data handler set, data will be lost");
            return;
        }

        totalDataCount.addAndGet(dataList.size());
        lastDataTime.set(LocalDateTime.now());

        try {
            dataHandler.handle(workspaceId, dataList);
            successCount.addAndGet(dataList.size());
        } catch (Exception e) {
            failureCount.addAndGet(dataList.size());
            lastFailureTime.set(LocalDateTime.now());
            lastErrorMessage.set(e.getMessage());
            log.error("Failed to process sensor data: adapterId={}", config.getConfigId(), e);
        }
    }

    /**
     * 子类实现启动逻辑
     */
    protected abstract void doStart() throws Exception;

    /**
     * 子类实现停止逻辑
     */
    protected abstract void doStop();

    /**
     * 子类实现健康检查
     */
    protected abstract AdapterHealthStatus doHealthCheck();
}
