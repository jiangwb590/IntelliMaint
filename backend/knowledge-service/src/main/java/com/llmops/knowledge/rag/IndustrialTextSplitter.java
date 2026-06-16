package com.llmops.knowledge.rag;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class IndustrialTextSplitter {

    private static final int DEFAULT_CHUNK_SIZE = 512;
    private static final int DEFAULT_OVERLAP = 64;
    private static final Pattern SOP_STEP_PATTERN = Pattern.compile(
            "(?:步骤|Step|第[一二三四五六七八九十\\d]+步|\\d+[.、)]\\s*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SECTION_PATTERN = Pattern.compile(
            "(?:^#{1,3}\\s|^\\d+\\.\\d*\\s|^第[一二三四五六七八九十]+[章节])", Pattern.MULTILINE);

    public List<String> splitByStructure(String content) {
        if (content == null || content.isBlank()) return List.of();

        if (isSopDocument(content)) {
            return splitBySopSteps(content);
        }
        if (hasChapterStructure(content)) {
            return splitByChapters(content);
        }
        return splitByFixedSize(content, DEFAULT_CHUNK_SIZE, DEFAULT_OVERLAP);
    }

    private boolean isSopDocument(String content) {
        Matcher m = SOP_STEP_PATTERN.matcher(content);
        int count = 0;
        while (m.find() && ++count >= 3) return true;
        return false;
    }

    private boolean hasChapterStructure(String content) {
        Matcher m = SECTION_PATTERN.matcher(content);
        int count = 0;
        while (m.find() && ++count >= 2) return true;
        return false;
    }

    private List<String> splitBySopSteps(String content) {
        List<String> chunks = new ArrayList<>();
        String[] lines = content.split("\n");
        StringBuilder currentStep = new StringBuilder();

        for (String line : lines) {
            if (SOP_STEP_PATTERN.matcher(line).find() && !currentStep.isEmpty()) {
                chunks.add(currentStep.toString().trim());
                currentStep = new StringBuilder();
            }
            currentStep.append(line).append("\n");
        }
        if (!currentStep.isEmpty()) {
            chunks.add(currentStep.toString().trim());
        }
        return mergeSmallChunks(chunks, DEFAULT_CHUNK_SIZE / 2);
    }

    private List<String> splitByChapters(String content) {
        List<String> chunks = new ArrayList<>();
        Matcher m = SECTION_PATTERN.matcher(content);
        int lastStart = 0;

        while (m.find()) {
            if (m.start() > lastStart) {
                String section = content.substring(lastStart, m.start()).trim();
                if (!section.isEmpty()) {
                    if (section.length() > DEFAULT_CHUNK_SIZE * 2) {
                        chunks.addAll(splitByFixedSize(section, DEFAULT_CHUNK_SIZE, DEFAULT_OVERLAP));
                    } else {
                        chunks.add(section);
                    }
                }
            }
            lastStart = m.start();
        }
        if (lastStart < content.length()) {
            String remaining = content.substring(lastStart).trim();
            if (!remaining.isEmpty()) {
                if (remaining.length() > DEFAULT_CHUNK_SIZE * 2) {
                    chunks.addAll(splitByFixedSize(remaining, DEFAULT_CHUNK_SIZE, DEFAULT_OVERLAP));
                } else {
                    chunks.add(remaining);
                }
            }
        }
        return chunks;
    }

    public List<String> splitByFixedSize(String content, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (content.length() <= chunkSize) {
            chunks.add(content);
            return chunks;
        }

        int start = 0;
        while (start < content.length()) {
            int end = Math.min(start + chunkSize, content.length());
            chunks.add(content.substring(start, end));
            start += chunkSize - overlap;
        }
        return chunks;
    }

    private List<String> mergeSmallChunks(List<String> chunks, int minSize) {
        List<String> merged = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();

        for (String chunk : chunks) {
            if (buffer.length() + chunk.length() < minSize) {
                buffer.append(chunk).append("\n");
            } else {
                if (!buffer.isEmpty()) {
                    merged.add(buffer.toString().trim());
                    buffer = new StringBuilder();
                }
                if (chunk.length() < minSize) {
                    buffer.append(chunk).append("\n");
                } else {
                    merged.add(chunk);
                }
            }
        }
        if (!buffer.isEmpty()) {
            merged.add(buffer.toString().trim());
        }
        return merged;
    }
}
