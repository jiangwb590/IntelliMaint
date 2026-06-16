package com.llmops.gateway.filter;

import com.llmops.common.result.ResultCode;
import com.llmops.gateway.util.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * JWT认证过滤器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final JwtUtil jwtUtil;

    private final List<String> whiteList = Arrays.asList(
            "/api/v1/auth/**",
            "/api/v1/public/**",
            "/api/v1/mock/**",
            "/actuator/**",
            "/swagger-ui/**",
            "/v3/api-docs/**"
    );

    private final List<String> apiKeyPaths = Arrays.asList(
            "/v1/chat/completions",
            "/v1/completions",
            "/v1/embeddings",
            "/v1/models"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (isWhiteList(path)) {
            log.debug("Path {} is in whitelist, skipping auth", path);
            return chain.filter(exchange);
        }

        if (isApiKeyPath(path)) {
            return handleApiKeyAuth(exchange, chain);
        }

        String token = getToken(request);
        log.debug("Processing request to {}, token present: {}", path, StringUtils.hasText(token));
        if (!StringUtils.hasText(token)) {
            log.warn("No token found for request to {}", path);
            return unauthorized(exchange.getResponse(), ResultCode.UNAUTHORIZED.getMessage());
        }

        try {
            log.debug("Parsing token: {}", token.substring(0, Math.min(20, token.length())) + "...");
            Claims claims = jwtUtil.parseToken(token);
            String userId = claims.getSubject();
            String username = claims.get("username", String.class);
            log.debug("Token parsed successfully, userId: {}", userId);

            if (hasConflictingIdentityHeaders(request, userId, username)) {
                log.warn("Identity header spoofing detected for path {}", path);
                return unauthorized(exchange.getResponse(), "身份请求头与令牌不匹配");
            }

            // 从JWT claims中提取当前workspace的角色
            String userRole = resolveRole(claims, request);

            // 将用户信息规范化后传递到下游服务，避免客户端伪造同名头
            ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                    .headers(headers -> {
                        headers.remove("X-User-Id");
                        headers.remove("X-Username");
                        headers.remove("X-User-Role");
                        headers.set("X-User-Id", userId);
                        if (StringUtils.hasText(username)) {
                            headers.set("X-Username", username);
                        }
                        if (StringUtils.hasText(userRole)) {
                            headers.set("X-User-Role", userRole);
                        }
                    })
                    .build();

            ServerWebExchange mutatedExchange = exchange.mutate()
                    .request(mutatedRequest)
                    .build();

            return chain.filter(mutatedExchange);
        } catch (ExpiredJwtException e) {
            log.warn("Token已过期: {}", e.getMessage());
            return unauthorized(exchange.getResponse(), ResultCode.TOKEN_EXPIRED.getMessage());
        } catch (JwtException e) {
            log.warn("Token无效: {}, token: {}", e.getMessage(), token.substring(0, Math.min(20, token.length())) + "...");
            return unauthorized(exchange.getResponse(), ResultCode.TOKEN_INVALID.getMessage());
        } catch (Exception e) {
            log.error("Unexpected error parsing token: {}", e.getMessage(), e);
            return unauthorized(exchange.getResponse(), "Token解析失败: " + e.getMessage());
        }
    }

    private Mono<Void> handleApiKeyAuth(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String apiKey = request.getHeaders().getFirst("Authorization");

        if (!StringUtils.hasText(apiKey) || !apiKey.startsWith("Bearer ")) {
            return unauthorized(exchange.getResponse(), "Missing or invalid API Key");
        }

        apiKey = apiKey.substring(7);

        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header("X-API-Key", apiKey)
                .build();

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    private boolean isWhiteList(String path) {
        return whiteList.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private boolean isApiKeyPath(String path) {
        return apiKeyPaths.stream().anyMatch(path::startsWith);
    }

    private String getToken(ServerHttpRequest request) {
        String bearerToken = request.getHeaders().getFirst("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }

    private boolean hasConflictingIdentityHeaders(ServerHttpRequest request, String userId, String username) {
        HttpHeaders headers = request.getHeaders();
        String forwardedUserId = headers.getFirst("X-User-Id");
        if (StringUtils.hasText(forwardedUserId) && !forwardedUserId.equals(userId)) {
            return true;
        }

        String forwardedUsername = headers.getFirst("X-Username");
        if (StringUtils.hasText(forwardedUsername)
                && StringUtils.hasText(username)
                && !forwardedUsername.equals(username)) {
            return true;
        }

        // 客户端禁止伪造 X-User-Role，由网关从JWT中提取设置
        String forwardedRole = headers.getFirst("X-User-Role");
        if (StringUtils.hasText(forwardedRole)) {
            return true;
        }

        return false;
    }

    /**
     * 从JWT claims中解析用户在当前workspace的角色
     */
    @SuppressWarnings("unchecked")
    private String resolveRole(Claims claims, ServerHttpRequest request) {
        Object rolesObj = claims.get("workspaceRoles");
        if (rolesObj == null) {
            return null;
        }

        String workspaceId = request.getHeaders().getFirst("X-Workspace-Id");
        if (!StringUtils.hasText(workspaceId)) {
            return null;
        }

        try {
            Map<String, String> workspaceRoles;
            if (rolesObj instanceof Map) {
                workspaceRoles = (Map<String, String>) rolesObj;
            } else {
                return null;
            }
            return workspaceRoles.get(workspaceId);
        } catch (ClassCastException e) {
            log.warn("Failed to cast workspaceRoles from JWT claims: {}", e.getMessage());
            return null;
        }
    }

    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = String.format("{\"code\":%d,\"message\":\"%s\",\"data\":null}",
                ResultCode.UNAUTHORIZED.getCode(), message);
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
