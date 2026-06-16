package com.llmops.common.feign;

import com.llmops.common.result.ResultCode;
import lombok.Getter;

/**
 * Feign调用异常
 */
@Getter
public class FeignException extends RuntimeException {

    private final Integer code;
    private final String serviceName;

    public FeignException(String serviceName, String message) {
        super(message);
        this.code = ResultCode.SERVICE_UNAVAILABLE.getCode();
        this.serviceName = serviceName;
    }

    public FeignException(String serviceName, Integer code, String message) {
        super(message);
        this.code = code;
        this.serviceName = serviceName;
    }
}
