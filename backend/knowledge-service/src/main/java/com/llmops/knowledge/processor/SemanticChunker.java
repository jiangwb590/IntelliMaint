package com.llmops.knowledge.processor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 语义切片器
 * 基于语义边界进行智能切片，保持内容的语义完整性
 */
@Slf4j
@Component
public class SemanticChunker {

    // 默认配置
    private static final int DEFAULT_CHUNK_SIZE = 1000;
    private static final int DEFAULT_OVERLAP = 200;
    private static final int MIN_CHUNK_SIZE = 100;
    
    // 语义边界标记（优先级从高到低）
    private static final String[] SENTENCE_ENDINGS = {"。", "！", "？", "；", ".", "!", "?", ";", "……"};
    private static final String[] PARAGRAPH_MARKERS = {"\n\n", "\r\n\r\n"};
    private static final String[] SECTION_MARKERS = {"\n# ", "\n## ", "\n### ", "\n---\n"};
    
    /**
     * 语义分块（主入口）
     * 综合使用多种策略进行智能分块
     */
    public List<ChunkResult> chunkSemantic(String text, ChunkConfig config) {
        if (text == null || text.isEmpty()) {
            return Collections.emptyList();
        }
        
        if (config == null) {
            config = ChunkConfig.defaultConfig();
        }
        
        // 1. 首先按段落分割
        List<SemanticUnit> units = splitIntoSemanticUnits(text);
        
        // 2. 合并语义单元为块
        return mergeUnitsIntoChunks(units, config);
    }
    
    /**
     * 递归语义分块
     * 支持多种分隔符层级
     */
    public List<ChunkResult> chunkRecursive(String text, int chunkSize, int overlap) {
        return chunkSemantic(text, ChunkConfig.builder()
                .chunkSize(chunkSize)
                .overlap(overlap)
                .build());
    }
    
    /**
     * 按标题结构分块
     * 适合结构化文档（如 Markdown）
     */
    public List<ChunkResult> chunkByStructure(String text, int maxChunkSize) {
        List<ChunkResult> chunks = new ArrayList<>();
        
        // 检测标题结构
        Pattern headingPattern = Pattern.compile("^(#{1,6})\\s+(.+)$", Pattern.MULTILINE);
        Matcher matcher = headingPattern.matcher(text);
        
        List<HeadingPosition> headings = new ArrayList<>();
        while (matcher.find()) {
            HeadingPosition heading = new HeadingPosition();
            heading.level = matcher.group(1).length();
            heading.title = matcher.group(2);
            heading.start = matcher.start();
            headings.add(heading);
        }
        
        // 按标题分割
        int lastEnd = 0;
        String lastTitle = "文档开头";
        int chunkIndex = 0;
        
        for (HeadingPosition heading : headings) {
            // 添加前一个段落
            if (heading.start > lastEnd) {
                String content = text.substring(lastEnd, heading.start).trim();
                if (!content.isEmpty()) {
                    // 如果内容太大，进一步分割
                    if (content.length() > maxChunkSize) {
                        List<ChunkResult> subChunks = chunkRecursive(content, maxChunkSize, 100);
                        for (ChunkResult sub : subChunks) {
                            sub.setSectionTitle(lastTitle);
                            sub.setChunkIndex(chunkIndex++);
                            chunks.add(sub);
                        }
                    } else {
                        ChunkResult chunk = new ChunkResult();
                        chunk.setContent(content);
                        chunk.setSectionTitle(lastTitle);
                        chunk.setChunkIndex(chunkIndex++);
                        chunks.add(chunk);
                    }
                }
            }
            
            lastEnd = heading.start;
            lastTitle = heading.title;
        }
        
        // 添加最后一个段落
        if (text.length() > lastEnd) {
            String content = text.substring(lastEnd).trim();
            if (!content.isEmpty()) {
                if (content.length() > maxChunkSize) {
                    List<ChunkResult> subChunks = chunkRecursive(content, maxChunkSize, 100);
                    for (ChunkResult sub : subChunks) {
                        sub.setSectionTitle(lastTitle);
                        sub.setChunkIndex(chunkIndex++);
                        chunks.add(sub);
                    }
                } else {
                    ChunkResult chunk = new ChunkResult();
                    chunk.setContent(content);
                    chunk.setSectionTitle(lastTitle);
                    chunk.setChunkIndex(chunkIndex++);
                    chunks.add(chunk);
                }
            }
        }
        
        return chunks;
    }
    
    /**
     * 将文本分割成语义单元
     */
    private List<SemanticUnit> splitIntoSemanticUnits(String text) {
        List<SemanticUnit> units = new ArrayList<>();
        
        // 1. 首先按双换行分割段落
        String[] paragraphs = text.split("\\n\\s*\\n");
        
        int unitIndex = 0;
        for (String paragraph : paragraphs) {
            paragraph = paragraph.trim();
            if (paragraph.isEmpty()) continue;
            
            // 检测段落类型
            String unitType = detectUnitType(paragraph);
            
            // 检测是否包含代码块
            if (paragraph.contains("```")) {
                // 处理代码块
                List<SemanticUnit> codeUnits = extractCodeBlocks(paragraph, unitIndex);
                units.addAll(codeUnits);
                unitIndex += codeUnits.size();
            } else if (paragraph.length() > 2000) {
                // 大段落需要进一步分割
                List<SemanticUnit> subUnits = splitLargeParagraph(paragraph, unitIndex);
                units.addAll(subUnits);
                unitIndex += subUnits.size();
            } else {
                SemanticUnit unit = new SemanticUnit();
                unit.text = paragraph;
                unit.type = unitType;
                unit.index = unitIndex++;
                unit.length = paragraph.length();
                units.add(unit);
            }
        }
        
        return units;
    }
    
    /**
     * 检测语义单元类型
     */
    private String detectUnitType(String text) {
        if (text.startsWith("#")) return "heading";
        if (text.startsWith("- ") || text.startsWith("* ") || text.startsWith("+ ")) return "list";
        if (text.startsWith(">")) return "quote";
        if (text.matches("^[0-9]+[.．].*")) return "numbered_list";
        if (text.contains("|") && text.split("\\|").length > 2) return "table";
        return "paragraph";
    }
    
    /**
     * 提取代码块
     */
    private List<SemanticUnit> extractCodeBlocks(String paragraph, int startIndex) {
        List<SemanticUnit> units = new ArrayList<>();
        
        Pattern codePattern = Pattern.compile("```(\\w*)\\n?([\\s\\S]*?)```");
        Matcher matcher = codePattern.matcher(paragraph);
        
        int lastEnd = 0;
        int index = startIndex;
        
        while (matcher.find()) {
            // 添加代码块之前的文本
            if (matcher.start() > lastEnd) {
                String before = paragraph.substring(lastEnd, matcher.start()).trim();
                if (!before.isEmpty()) {
                    SemanticUnit textUnit = new SemanticUnit();
                    textUnit.text = before;
                    textUnit.type = "paragraph";
                    textUnit.index = index++;
                    textUnit.length = before.length();
                    units.add(textUnit);
                }
            }
            
            // 添加代码块
            SemanticUnit codeUnit = new SemanticUnit();
            codeUnit.text = "```" + matcher.group(1) + "\n" + matcher.group(2) + "\n```";
            codeUnit.type = "code";
            codeUnit.language = matcher.group(1);
            codeUnit.index = index++;
            codeUnit.length = codeUnit.text.length();
            units.add(codeUnit);
            
            lastEnd = matcher.end();
        }
        
        // 添加剩余文本
        if (lastEnd < paragraph.length()) {
            String remaining = paragraph.substring(lastEnd).trim();
            if (!remaining.isEmpty()) {
                SemanticUnit remainingUnit = new SemanticUnit();
                remainingUnit.text = remaining;
                remainingUnit.type = "paragraph";
                remainingUnit.index = index;
                remainingUnit.length = remaining.length();
                units.add(remainingUnit);
            }
        }
        
        return units;
    }
    
    /**
     * 分割大段落
     */
    private List<SemanticUnit> splitLargeParagraph(String paragraph, int startIndex) {
        List<SemanticUnit> units = new ArrayList<>();
        
        // 按句子分割
        List<String> sentences = splitIntoSentences(paragraph);
        
        int index = startIndex;
        StringBuilder currentUnit = new StringBuilder();
        
        for (String sentence : sentences) {
            if (currentUnit.length() + sentence.length() > 1500) {
                // 保存当前单元
                if (currentUnit.length() > 0) {
                    SemanticUnit unit = new SemanticUnit();
                    unit.text = currentUnit.toString().trim();
                    unit.type = "paragraph";
                    unit.index = index++;
                    unit.length = unit.text.length();
                    units.add(unit);
                }
                currentUnit = new StringBuilder();
            }
            currentUnit.append(sentence).append(" ");
        }
        
        // 添加最后一个单元
        if (currentUnit.length() > 0) {
            SemanticUnit unit = new SemanticUnit();
            unit.text = currentUnit.toString().trim();
            unit.type = "paragraph";
            unit.index = index;
            unit.length = unit.text.length();
            units.add(unit);
        }
        
        return units;
    }
    
    /**
     * 将句子分割成列表
     */
    private List<String> splitIntoSentences(String text) {
        List<String> sentences = new ArrayList<>();
        
        // 中文句子结束符
        Pattern pattern = Pattern.compile("([^。！？；.!?;]+[。！？；.!?;])");
        Matcher matcher = pattern.matcher(text);
        
        int lastEnd = 0;
        while (matcher.find()) {
            sentences.add(matcher.group(1));
            lastEnd = matcher.end();
        }
        
        // 添加剩余内容
        if (lastEnd < text.length()) {
            String remaining = text.substring(lastEnd).trim();
            if (!remaining.isEmpty()) {
                sentences.add(remaining);
            }
        }
        
        return sentences;
    }
    
    /**
     * 将语义单元合并为块
     */
    private List<ChunkResult> mergeUnitsIntoChunks(List<SemanticUnit> units, ChunkConfig config) {
        List<ChunkResult> chunks = new ArrayList<>();
        
        if (units.isEmpty()) return chunks;
        
        StringBuilder currentChunk = new StringBuilder();
        int currentTokens = 0;
        int chunkIndex = 0;
        String currentSection = "";
        
        for (SemanticUnit unit : units) {
            int unitLength = unit.text.length();
            
            // 标题更新当前节
            if ("heading".equals(unit.type)) {
                currentSection = unit.text.replaceAll("^#+\\s*", "");
            }
            
            // 检查是否需要创建新块
            if (currentTokens + unitLength > config.chunkSize && currentTokens >= config.minChunkSize) {
                // 保存当前块
                ChunkResult chunk = new ChunkResult();
                chunk.setContent(currentChunk.toString().trim());
                chunk.setChunkIndex(chunkIndex++);
                chunk.setSectionTitle(currentSection);
                chunk.setTokenCount(estimateTokens(currentChunk.toString()));
                chunks.add(chunk);
                
                // 创建重叠
                if (config.overlap > 0 && currentChunk.length() > config.overlap) {
                    String overlapText = getOverlapText(currentChunk.toString(), config.overlap);
                    currentChunk = new StringBuilder(overlapText);
                    currentTokens = overlapText.length();
                } else {
                    currentChunk = new StringBuilder();
                    currentTokens = 0;
                }
            }
            
            currentChunk.append(unit.text).append("\n\n");
            currentTokens += unitLength + 2;
        }
        
        // 添加最后一个块
        if (currentTokens >= config.minChunkSize) {
            ChunkResult chunk = new ChunkResult();
            chunk.setContent(currentChunk.toString().trim());
            chunk.setChunkIndex(chunkIndex);
            chunk.setSectionTitle(currentSection);
            chunk.setTokenCount(estimateTokens(currentChunk.toString()));
            chunks.add(chunk);
        }
        
        return chunks;
    }
    
    /**
     * 获取重叠文本
     */
    private String getOverlapText(String text, int overlapSize) {
        if (text.length() <= overlapSize) return text;
        
        String overlap = text.substring(text.length() - overlapSize);
        
        // 尝试在句子边界处截断
        for (String ending : SENTENCE_ENDINGS) {
            int idx = overlap.indexOf(ending);
            if (idx > 0 && idx < overlap.length() - 10) {
                return overlap.substring(idx + ending.length()).trim();
            }
        }
        
        return overlap.trim();
    }
    
    /**
     * 估算 Token 数量
     */
    private int estimateTokens(String text) {
        if (text == null) return 0;
        
        // 简单估算：中文字符约 1.5 tokens，英文单词约 1 token
        int chineseCount = 0;
        int englishWordCount = 0;
        
        for (char c : text.toCharArray()) {
            if (c >= 0x4E00 && c <= 0x9FA5) {
                chineseCount++;
            }
        }
        
        String[] words = text.split("[\\s\\p{Punct}]+");
        for (String word : words) {
            if (word.matches("[a-zA-Z]+")) {
                englishWordCount++;
            }
        }
        
        return (int) (chineseCount * 1.5 + englishWordCount);
    }
    
    // ============ 内部类 ============
    
    /**
     * 语义单元
     */
    private static class SemanticUnit {
        String text;
        String type;     // paragraph, heading, code, list, table, quote
        String language; // 代码语言
        int index;
        int length;
    }
    
    /**
     * 标题位置
     */
    private static class HeadingPosition {
        int level;
        String title;
        int start;
    }
    
    /**
     * 分块结果
     */
    @lombok.Data
    public static class ChunkResult {
        private int chunkIndex;
        private String content;
        private String sectionTitle;
        private int tokenCount;
        private Map<String, Object> metadata;
    }
    
    /**
     * 分块配置
     */
    @lombok.Data
    @lombok.Builder
    public static class ChunkConfig {
        private int chunkSize;
        private int overlap;
        private int minChunkSize;
        private boolean preserveStructure;
        private boolean includeMetadata;
        
        public static ChunkConfig defaultConfig() {
            return ChunkConfig.builder()
                    .chunkSize(DEFAULT_CHUNK_SIZE)
                    .overlap(DEFAULT_OVERLAP)
                    .minChunkSize(MIN_CHUNK_SIZE)
                    .preserveStructure(true)
                    .includeMetadata(true)
                    .build();
        }
    }
}
