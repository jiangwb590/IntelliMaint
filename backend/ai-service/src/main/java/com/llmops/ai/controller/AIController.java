package com.llmops.ai.controller;

import com.llmops.ai.dto.ChatRequest;
import com.llmops.ai.dto.ChatResponse;
import com.llmops.ai.service.ModelProviderService;
import com.llmops.ai.provider.ModelProviderAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AIController {

    private final ModelProviderService modelProviderService;

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        String provider = request.getExtraParams() != null
            ? (String) request.getExtraParams().get("provider")
            : "openai";

        ModelProviderAdapter adapter = modelProviderService.getProvider(provider);
        ChatResponse response = adapter.chat(request);

        return ResponseEntity.ok(response);
    }
}
