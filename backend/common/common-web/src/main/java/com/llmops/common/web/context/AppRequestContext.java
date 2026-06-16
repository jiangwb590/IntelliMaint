package com.llmops.common.web.context;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

/**
 * 请求上下文，统一承载网关透传的用户与工作区信息。
 */
@Getter
@Builder
public class AppRequestContext {

    private final UUID workspaceId;
    private final String userId;
    private final String username;
    private final String role;
}
