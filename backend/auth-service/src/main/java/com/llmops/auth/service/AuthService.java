package com.llmops.auth.service;

import com.llmops.auth.dto.LoginRequest;
import com.llmops.auth.dto.LoginResponse;
import com.llmops.auth.dto.RegisterRequest;
import com.llmops.auth.dto.UserDTO;
import com.llmops.auth.entity.User;
import com.llmops.auth.entity.Workspace;
import com.llmops.auth.entity.WorkspaceMember;
import com.llmops.auth.repository.UserRepository;
import com.llmops.auth.repository.WorkspaceMemberRepository;
import com.llmops.auth.repository.WorkspaceRepository;
import com.llmops.auth.util.JwtUtil;
import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.ResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 认证服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 用户登录
     */
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new BusinessException(ResultCode.USERNAME_OR_PASSWORD_ERROR));

        if (!"active".equals(user.getStatus())) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND, "用户已被禁用");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(ResultCode.USERNAME_OR_PASSWORD_ERROR);
        }

        return generateLoginResponse(user);
    }

    /**
     * 用户注册
     */
    @Transactional
    public LoginResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS, "用户名已存在");
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS, "邮箱已被注册");
        }

        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "两次输入的密码不一致");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setStatus("active");
        user = userRepository.save(user);

        createDefaultWorkspace(user.getId());

        return generateLoginResponse(user);
    }

    /**
     * GitHub OAuth登录/注册
     */
    @Transactional
    public LoginResponse githubLogin(String githubId, String email, String username, String avatarUrl) {
        User user = userRepository.findByGithubId(githubId)
                .orElseGet(() -> {
                    User newUser = new User();
                    newUser.setUsername(generateUniqueUsername(username));
                    newUser.setEmail(email != null ? email : githubId + "@github.com");
                    newUser.setGithubId(githubId);
                    newUser.setAvatarUrl(avatarUrl);
                    newUser.setStatus("active");
                    User savedUser = userRepository.save(newUser);
                    createDefaultWorkspace(savedUser.getId());
                    return savedUser;
                });

        if (!"active".equals(user.getStatus())) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND, "用户已被禁用");
        }

        if (avatarUrl != null && !avatarUrl.equals(user.getAvatarUrl())) {
            user.setAvatarUrl(avatarUrl);
            user = userRepository.save(user);
        }

        return generateLoginResponse(user);
    }

    /**
     * 生成登录响应
     */
    private LoginResponse generateLoginResponse(User user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId().toString());

        // 收集用户在所有workspace中的角色，写入JWT供网关提取
        Map<String, String> workspaceRoles = workspaceMemberRepository.findByUserId(user.getId())
                .stream()
                .collect(Collectors.toMap(
                        m -> m.getWorkspaceId().toString(),
                        WorkspaceMember::getRole,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
        claims.put("workspaceRoles", workspaceRoles);

        String token = jwtUtil.generateToken(
                user.getId().toString(),
                user.getUsername(),
                claims
        );

        WorkspaceMember firstMember = workspaceMemberRepository.findByUserId(user.getId())
                .stream()
                .findFirst()
                .orElse(null);

        String workspaceId = firstMember != null ? firstMember.getWorkspaceId().toString() : null;
        String role = firstMember != null ? firstMember.getRole() : "member";

        return LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(86400L)
                .user(LoginResponse.UserInfo.builder()
                        .id(user.getId().toString())
                        .username(user.getUsername())
                        .email(user.getEmail())
                        .avatarUrl(user.getAvatarUrl())
                        .role(role)
                        .build())
                .workspaceId(workspaceId)
                .build();
    }

    private void createDefaultWorkspace(UUID userId) {
        Workspace workspace = new Workspace();
        workspace.setName("我的空间");
        workspace.setOwnerId(userId);
        workspace = workspaceRepository.save(workspace);

        WorkspaceMember member = new WorkspaceMember();
        member.setWorkspaceId(workspace.getId());
        member.setUserId(userId);
        member.setRole("owner");
        workspaceMemberRepository.save(member);
    }

    private String generateUniqueUsername(String baseUsername) {
        String username = baseUsername;
        int suffix = 1;
        while (userRepository.existsByUsername(username)) {
            username = baseUsername + suffix;
            suffix++;
        }
        return username;
    }

    public UserDTO getCurrentUser(String userId) {
        User user = userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new BusinessException(ResultCode.USER_NOT_FOUND));

        return UserDTO.builder()
                .id(user.getId().toString())
                .username(user.getUsername())
                .email(user.getEmail())
                .avatarUrl(user.getAvatarUrl())
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .build();
    }

    public LoginResponse refreshToken(String userId) {
        User user = userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new BusinessException(ResultCode.USER_NOT_FOUND));
        return generateLoginResponse(user);
    }
}
