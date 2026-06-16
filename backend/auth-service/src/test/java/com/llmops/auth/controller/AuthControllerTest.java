package com.llmops.auth.controller;

import com.llmops.auth.BaseServiceTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for AuthController.
 */
@AutoConfigureMockMvc
@DisplayName("AuthController Integration Tests")
public class AuthControllerTest extends BaseServiceTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("POST /api/v1/auth/login should return 200 with valid credentials")
    void shouldLoginSuccessfully() throws Exception {
        // TODO: Implement test with actual request
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content("{\"username\":\"test\",\"password\":\"test\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/v1/auth/register should create new user")
    void shouldRegisterUser() throws Exception {
        // TODO: Implement test
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType("application/json")
                .content("{\"username\":\"newuser\",\"email\":\"test@test.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/v1/auth/me should return current user")
    void shouldGetCurrentUser() throws Exception {
        // TODO: Implement test with authentication
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/v1/auth/refresh should refresh token")
    void shouldRefreshToken() throws Exception {
        // TODO: Implement test
        mockMvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isOk());
    }
}
