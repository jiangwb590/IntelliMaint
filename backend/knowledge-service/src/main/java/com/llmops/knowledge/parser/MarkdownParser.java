package com.llmops.knowledge.parser;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class MarkdownParser implements DocumentParser {

    @Override
    public boolean supports(String fileType) {
        return "md".equalsIgnoreCase(fileType) || "markdown".equalsIgnoreCase(fileType);
    }

    @Override
    public ParseResult parse(byte[] fileContent, String fileName) {
        try {
            String text = new String(fileContent, "UTF-8");

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("fileName", fileName);
            metadata.put("length", text.length());

            return ParseResult.builder()
                .text(text)
                .tables(new ArrayList<>())
                .images(new ArrayList<>())
                .metadata(metadata)
                .build();
        } catch (Exception e) {
            log.error("Failed to parse Markdown: {}", fileName, e);
            throw new RuntimeException("Failed to parse Markdown", e);
        }
    }
}
