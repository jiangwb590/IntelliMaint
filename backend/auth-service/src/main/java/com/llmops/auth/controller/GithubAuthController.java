package com.llmops.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.auth.dto.LoginResponse;
import com.llmops.auth.service.AuthService;
import com.llmops.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * GitHub OAuth 认证控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth/github")
@RequiredArgsConstructor
@Tag(name = "GitHub OAuth", description = "GitHub第三方登录接口")
public class GithubAuthController {

    private final AuthService authService;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${github.oauth.client-id:}")
    private String clientId;

    @Value("${github.oauth.client-secret:}")
    private String clientSecret;

    @Value("${github.oauth.redirect-uri:http://localhost:8080/api/v1/auth/github/callback}")
    private String redirectUri;

    /**
     * 获取 GitHub 授权 URL
     */
    @GetMapping("/authorize")
    @Operation(summary = "获取GitHub授权URL", description = "返回GitHub OAuth授权页面地址")
    public Result<String> getAuthorizeUrl() {
        String state = generateState();
        String authorizeUrl = String.format(
                "https://github.com/login/oauth/authorize?client_id=%s&redirect_uri=%s&state=%s&scope=user:email",
                clientId,
                URLEncoder.encode(redirectUri, StandardCharsets.UTF_8),
                state
        );
        return Result.success(authorizeUrl);
    }

    /**
     * GitHub OAuth 回调
     */
    @GetMapping("/callback")
    @Operation(summary = "GitHub OAuth回调", description = "处理GitHub授权回调")
    public void callback(@RequestParam("code") String code,
                         @RequestParam(value = "state", required = false) String state,
                         HttpServletResponse response) throws IOException {
        try {
            // 1. 使用 code 换取 access_token
            String accessToken = exchangeCodeForToken(code);

            // 2. 使用 access_token 获取用户信息
            GithubUserInfo userInfo = getGithubUserInfo(accessToken);

            // 3. 登录或注册
            LoginResponse loginResponse = authService.githubLogin(
                    userInfo.getId(),
                    userInfo.getEmail(),
                    userInfo.getLogin(),
                    userInfo.getAvatarUrl()
            );

            // 4. 重定向到前端，携带 token
            String redirectUrl = String.format(
                    "http://localhost:3000/auth/callback?token=%s&tokenType=%s",
                    loginResponse.getToken(),
                    loginResponse.getTokenType()
            );
            response.sendRedirect(redirectUrl);

        } catch (Exception e) {
            log.error("GitHub OAuth 回调处理失败", e);
            // 重定向到前端错误页面
            response.sendRedirect("http://localhost:3000/login?error=github_auth_failed");
        }
    }

    /**
     * 前端直接调用：使用 GitHub code 登录
     */
    @PostMapping("/login")
    @Operation(summary = "GitHub Code登录", description = "前端获取到code后调用此接口完成登录")
    public Result<LoginResponse> loginWithCode(@RequestParam("code") String code) {
        try {
            // 1. 使用 code 换取 access_token
            String accessToken = exchangeCodeForToken(code);

            // 2. 使用 access_token 获取用户信息
            GithubUserInfo userInfo = getGithubUserInfo(accessToken);

            // 3. 登录或注册
            LoginResponse loginResponse = authService.githubLogin(
                    userInfo.getId(),
                    userInfo.getEmail(),
                    userInfo.getLogin(),
                    userInfo.getAvatarUrl()
            );

            return Result.success(loginResponse);
        } catch (Exception e) {
            log.error("GitHub 登录失败", e);
            return Result.error("GitHub 登录失败: " + e.getMessage());
        }
    }

    /**
     * 使用 code 换取 access_token
     */
    private String exchangeCodeForToken(String code) throws Exception {
        String tokenUrl = "https://github.com/login/oauth/access_token";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.set("Accept", "application/json");

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("client_id", clientId);
        body.add("client_secret", clientSecret);
        body.add("code", code);
        body.add("redirect_uri", redirectUri);

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

        ResponseEntity<String> response = restTemplate.exchange(
                tokenUrl,
                HttpMethod.POST,
                request,
                String.class
        );

        JsonNode jsonNode = objectMapper.readTree(response.getBody());
        if (jsonNode.has("error")) {
            throw new RuntimeException("获取 GitHub access_token 失败: " + jsonNode.get("error_description").asText());
        }

        return jsonNode.get("access_token").asText();
    }

    /**
     * 获取 GitHub 用户信息
     */
    private GithubUserInfo getGithubUserInfo(String accessToken) throws Exception {
        String userUrl = "https://api.github.com/user";

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.set("Accept", "application/vnd.github.v3+json");

        HttpEntity<String> request = new HttpEntity<>(headers);

        ResponseEntity<String> response = restTemplate.exchange(
                userUrl,
                HttpMethod.GET,
                request,
                String.class
        );

        JsonNode userNode = objectMapper.readTree(response.getBody());

        GithubUserInfo userInfo = new GithubUserInfo();
        userInfo.setId(userNode.get("id").asText());
        userInfo.setLogin(userNode.get("login").asText());
        userInfo.setAvatarUrl(userNode.has("avatar_url") ? userNode.get("avatar_url").asText() : null);

        // 获取邮箱
        String email = null;
        if (userNode.has("email") && !userNode.get("email").isNull()) {
            email = userNode.get("email").asText();
        }

        // 如果用户没有公开邮箱，获取主要邮箱
        if (email == null || email.isEmpty()) {
            email = getPrimaryEmail(accessToken);
        }
        userInfo.setEmail(email);

        return userInfo;
    }

    /**
     * 获取用户主要邮箱
     */
    private String getPrimaryEmail(String accessToken) throws Exception {
        String emailUrl = "https://api.github.com/user/emails";

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.set("Accept", "application/vnd.github.v3+json");

        HttpEntity<String> request = new HttpEntity<>(headers);

        ResponseEntity<String> response = restTemplate.exchange(
                emailUrl,
                HttpMethod.GET,
                request,
                String.class
        );

        JsonNode emailsNode = objectMapper.readTree(response.getBody());
        if (emailsNode.isArray()) {
            for (JsonNode emailNode : emailsNode) {
                if (emailNode.has("primary") && emailNode.get("primary").asBoolean()) {
                    return emailNode.get("email").asText();
                }
            }
            // 如果没有主邮箱，返回第一个
            if (emailsNode.size() > 0) {
                return emailsNode.get(0).get("email").asText();
            }
        }

        return null;
    }

    /**
     * 生成随机 state
     */
    private String generateState() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * GitHub 用户信息内部类
     */
    private static class GithubUserInfo {
        private String id;
        private String login;
        private String email;
        private String avatarUrl;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getLogin() { return login; }
        public void setLogin(String login) { this.login = login; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getAvatarUrl() { return avatarUrl; }
        public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    }
}