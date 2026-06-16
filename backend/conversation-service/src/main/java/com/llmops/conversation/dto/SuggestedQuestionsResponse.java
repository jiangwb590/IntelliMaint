package com.llmops.conversation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 建议问题响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuggestedQuestionsResponse {

    /**
     * 建议问题列表
     */
    private List<String> questions;
}
