package com.llmops.knowledge.processor;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 文本分块器
 * 支持多种分块策略和TF-IDF关键词提取
 */
@Component
public class TextChunker {

    // 中文停用词
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "的", "了", "在", "是", "我", "有", "和", "就", "不", "人", "都", "一", "一个", "上", "也",
            "很", "到", "说", "要", "去", "你", "会", "着", "没有", "看", "好", "自己", "这", "那",
            "这个", "那个", "这些", "那些", "之", "与", "及", "等", "或", "但", "而", "因为", "所以",
            "如果", "虽然", "但是", "然而", "因此", "于是", "而且", "并且", "或者", "还是", "要么",
            "the", "a", "an", "is", "are", "was", "were", "be", "been", "being", "have", "has",
            "had", "do", "does", "did", "will", "would", "could", "should", "may", "might",
            "of", "in", "on", "at", "to", "for", "with", "by", "from", "up", "about", "into"
    ));

    // 默认分块大小
    private static final int DEFAULT_CHUNK_SIZE = 1000;
    // 默认重叠大小
    private static final int DEFAULT_OVERLAP_SIZE = 200;
    // 最小块大小
    private static final int MIN_CHUNK_SIZE = 100;

    /**
     * 固定大小分块（带重叠）
     */
    public List<String> chunkByFixedSize(String text, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();

        if (text == null || text.isEmpty()) {
            return chunks;
        }

        // 按句子或段落预处理
        List<String> sentences = splitIntoSentences(text);
        StringBuilder currentChunk = new StringBuilder();

        for (String sentence : sentences) {
            if (currentChunk.length() + sentence.length() > chunkSize) {
                // 保存当前块
                if (currentChunk.length() >= MIN_CHUNK_SIZE) {
                    chunks.add(currentChunk.toString().trim());
                }

                // 创建重叠部分
                if (overlap > 0 && currentChunk.length() > overlap) {
                    String overlapText = getOverlapText(currentChunk.toString(), overlap);
                    currentChunk = new StringBuilder(overlapText);
                } else {
                    currentChunk = new StringBuilder();
                }
            }

            currentChunk.append(sentence).append(" ");
        }

        // 添加最后一个块
        if (currentChunk.length() >= MIN_CHUNK_SIZE) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }

    /**
     * 固定大小分块（使用默认值）
     */
    public List<String> chunkByFixedSize(String text) {
        return chunkByFixedSize(text, DEFAULT_CHUNK_SIZE, DEFAULT_OVERLAP_SIZE);
    }

    /**
     * 按段落分块
     */
    public List<String> chunkByParagraph(String text, int maxChunkSize) {
        List<String> chunks = new ArrayList<>();

        if (text == null || text.isEmpty()) {
            return chunks;
        }

        String[] paragraphs = text.split("\\n\\s*\\n");
        StringBuilder currentChunk = new StringBuilder();

        for (String paragraph : paragraphs) {
            paragraph = paragraph.trim();
            if (paragraph.isEmpty()) continue;

            // 如果单个段落超过最大大小，需要进一步分割
            if (paragraph.length() > maxChunkSize) {
                // 先保存当前累积的块
                if (currentChunk.length() > 0) {
                    chunks.add(currentChunk.toString().trim());
                    currentChunk = new StringBuilder();
                }

                // 分割大段落
                List<String> subChunks = chunkByFixedSize(paragraph, maxChunkSize, DEFAULT_OVERLAP_SIZE);
                chunks.addAll(subChunks);
                continue;
            }

            // 检查累积后是否超过最大大小
            if (currentChunk.length() + paragraph.length() > maxChunkSize) {
                chunks.add(currentChunk.toString().trim());
                currentChunk = new StringBuilder();
            }

            currentChunk.append(paragraph).append("\n\n");
        }

        // 添加最后一个块
        if (currentChunk.length() > 0) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }

    /**
     * 递归字符分块
     * 优先按段落、句子、词语的层次结构分割
     */
    public List<String> chunkRecursive(String text, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();

        if (text == null || text.isEmpty()) {
            return chunks;
        }

        // 如果文本本身小于块大小，直接返回
        if (text.length() <= chunkSize) {
            chunks.add(text);
            return chunks;
        }

        // 尝试按段落分割
        String[] separators = {"\n\n", "\n", "。", "！", "？", "；", ".", "!", "?", ";", " "};

        return splitBySeparators(text, chunkSize, overlap, separators, 0);
    }

    /**
     * 递归按分隔符分割
     */
    private List<String> splitBySeparators(String text, int chunkSize, int overlap, String[] separators, int level) {
        List<String> chunks = new ArrayList<>();

        if (level >= separators.length) {
            // 最后的手段：强制按字符分割
            for (int i = 0; i < text.length(); i += chunkSize - overlap) {
                int end = Math.min(i + chunkSize, text.length());
                chunks.add(text.substring(i, end));
                if (end == text.length()) break;
            }
            return chunks;
        }

        String separator = separators[level];
        String[] parts = text.split(java.util.regex.Pattern.quote(separator));

        StringBuilder currentChunk = new StringBuilder();

        for (String part : parts) {
            part = part.trim();
            if (part.isEmpty()) continue;

            String partWithSep = part + separator;

            if (currentChunk.length() + partWithSep.length() > chunkSize) {
                // 如果当前块不为空，保存它
                if (currentChunk.length() > 0) {
                    if (currentChunk.length() >= MIN_CHUNK_SIZE) {
                        chunks.add(currentChunk.toString().trim());
                    }

                    // 创建重叠
                    if (overlap > 0) {
                        String overlapText = getOverlapText(currentChunk.toString(), overlap);
                        currentChunk = new StringBuilder(overlapText);
                    } else {
                        currentChunk = new StringBuilder();
                    }
                }

                // 如果单个部分超过大小，递归处理
                if (part.length() > chunkSize) {
                    List<String> subChunks = splitBySeparators(part, chunkSize, overlap, separators, level + 1);
                    chunks.addAll(subChunks);
                    continue;
                }
            }

            currentChunk.append(partWithSep);
        }

        // 添加最后一个块
        if (currentChunk.length() >= MIN_CHUNK_SIZE) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }

    /**
     * 将文本分割成句子
     */
    private List<String> splitIntoSentences(String text) {
        List<String> sentences = new ArrayList<>();

        // 匹配中文和英文句子结束符
        String[] parts = text.split("(?<=[。！？；.!?;])\\s*");

        for (String part : parts) {
            part = part.trim();
            if (!part.isEmpty()) {
                sentences.add(part);
            }
        }

        return sentences;
    }

    /**
     * 获取重叠文本
     */
    private String getOverlapText(String text, int overlapSize) {
        if (text.length() <= overlapSize) {
            return text;
        }

        // 从结尾开始找，优先在句子边界处截断
        String overlap = text.substring(text.length() - overlapSize);

        // 尝试找到最近的句子开始位置
        int lastPeriod = Math.max(
                Math.max(overlap.indexOf("。"), overlap.indexOf(".")),
                Math.max(overlap.indexOf("！"), overlap.indexOf("!"))
        );

        if (lastPeriod > 0) {
            return overlap.substring(lastPeriod + 1).trim();
        }

        return overlap.trim();
    }

    /**
     * 按自定义分隔符分块
     * @param text 原始文本
     * @param separator 分隔符（支持正则表达式）
     * @param maxLength 最大分块长度
     * @return 分块列表
     */
    public List<String> chunkBySeparator(String text, String separator, int maxLength) {
        List<String> chunks = new ArrayList<>();

        if (text == null || text.isEmpty()) {
            return chunks;
        }

        // 处理转义字符
        String actualSeparator = separator.replace("\\n", "\n").replace("\\t", "\t");

        // 按分隔符分割
        String[] parts = text.split(Pattern.quote(actualSeparator));

        StringBuilder currentChunk = new StringBuilder();

        for (String part : parts) {
            part = part.trim();
            if (part.isEmpty()) continue;

            // 如果当前累积内容加上新部分超过最大长度
            if (currentChunk.length() + part.length() + actualSeparator.length() > maxLength) {
                // 保存当前块
                if (currentChunk.length() > 0) {
                    chunks.add(currentChunk.toString().trim());
                    currentChunk = new StringBuilder();
                }

                // 如果单个部分超过最大长度，需要进一步分割
                if (part.length() > maxLength) {
                    List<String> subChunks = chunkByFixedSize(part, maxLength, 0);
                    chunks.addAll(subChunks);
                    continue;
                }
            }

            if (currentChunk.length() > 0) {
                currentChunk.append(actualSeparator);
            }
            currentChunk.append(part);
        }

        // 添加最后一个块
        if (currentChunk.length() > 0) {
            chunks.add(currentChunk.toString().trim());
        }

        return chunks;
    }

    /**
     * 使用TF-IDF算法提取关键词
     * @param text 文本内容
     * @param topK 返回关键词数量
     * @return 关键词列表
     */
    public List<String> extractKeywords(String text, int topK) {
        if (text == null || text.isEmpty()) {
            return Collections.emptyList();
        }

        // 1. 分词（简化处理，使用字符和短词）
        Map<String, Integer> termFreq = new HashMap<>();
        Map<String, Integer> docFreq = new HashMap<>();

        // 提取中文词汇（2-4个字符）
        List<String> words = extractWords(text);

        // 计算词频
        for (String word : words) {
            if (isStopWord(word)) continue;
            termFreq.put(word, termFreq.getOrDefault(word, 0) + 1);
        }

        // 计算文档频率（简化处理，假设当前词出现的段落数）
        String[] paragraphs = text.split("\\n\\s*\\n");
        for (String paragraph : paragraphs) {
            Set<String> wordsInPara = new HashSet<>();
            List<String> paraWords = extractWords(paragraph);
            wordsInPara.addAll(paraWords);

            for (String word : wordsInPara) {
                if (isStopWord(word)) continue;
                docFreq.put(word, docFreq.getOrDefault(word, 0) + 1);
            }
        }

        // 计算TF-IDF分数
        Map<String, Double> tfidfScores = new HashMap<>();
        int totalTerms = words.size();
        int totalDocs = paragraphs.length;

        for (Map.Entry<String, Integer> entry : termFreq.entrySet()) {
            String term = entry.getKey();
            int tf = entry.getValue();
            int df = docFreq.getOrDefault(term, 1);

            // TF = 词频 / 总词数
            double tfScore = (double) tf / totalTerms;
            // IDF = log(文档总数 / (文档频率 + 1))
            double idfScore = Math.log((double) totalDocs / (df + 1)) + 1;
            // TF-IDF
            double tfidf = tfScore * idfScore;

            tfidfScores.put(term, tfidf);
        }

        // 按分数排序并返回topK
        return tfidfScores.entrySet()
                .stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(topK)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * 提取词汇（中英文混合）
     * 使用更科学的分词方法：
     * 1. 基于词典和规则的中文分词
     * 2. 提取有意义的词组（名词、动词等）
     * 3. 过滤停用词和无意义的组合
     */
    private List<String> extractWords(String text) {
        List<String> words = new ArrayList<>();

        // 1. 首先提取中文短语（基于标点符号和常见搭配）
        List<String> phrases = extractChinesePhrases(text);
        words.addAll(phrases);

        // 2. 提取英文单词
        Pattern englishPattern = Pattern.compile("[a-zA-Z]{2,}");
        java.util.regex.Matcher matcher = englishPattern.matcher(text);
        while (matcher.find()) {
            String word = matcher.group().toLowerCase();
            if (!isStopWord(word)) {
                words.add(word);
            }
        }

        // 3. 提取数字和字母组合（如2024年、AI技术）
        Pattern mixedPattern = Pattern.compile("[0-9]+[年月日]|\\d{4}");
        java.util.regex.Matcher mixedMatcher = mixedPattern.matcher(text);
        while (mixedMatcher.find()) {
            words.add(mixedMatcher.group());
        }

        return words;
    }

    /**
     * 提取中文短语
     * 基于语义边界和常见搭配
     */
    private List<String> extractChinesePhrases(String text) {
        List<String> phrases = new ArrayList<>();

        // 定义常见的有意义词组模式
        // 模式1: 形容词+名词（如：红色基因、劳动精神）
        Pattern pattern1 = Pattern.compile("[一-龥]{2,4}(?:精神|文化|思想|主义|理念|价值|意义|作用|影响|特色|风格|传统|历史)");
        java.util.regex.Matcher m1 = pattern1.matcher(text);
        while (m1.find()) {
            String phrase = m1.group();
            if (phrase.length() >= 3 && !containsStopWord(phrase)) {
                phrases.add(phrase);
            }
        }

        // 模式2: 动词+名词（如：参与课程、体验标准）
        Pattern pattern2 = Pattern.compile("(?:参与|体验|学习|实践|探索|发现|了解|掌握|建设|发展|创新|改革)[一-龥]{2,4}");
        java.util.regex.Matcher m2 = pattern2.matcher(text);
        while (m2.find()) {
            String phrase = m2.group();
            if (phrase.length() >= 3 && !containsStopWord(phrase)) {
                phrases.add(phrase);
            }
        }

        // 模式3: 名词+名词（如：生态绿洲、园林搭建）
        Pattern pattern3 = Pattern.compile("[一-龥]{2}(?:公园|森林|园林|课程|技能|大赛|标准|布局|世界|双手|智慧|汗水)");
        java.util.regex.Matcher m3 = pattern3.matcher(text);
        while (m3.find()) {
            String phrase = m3.group();
            if (phrase.length() >= 3 && !containsStopWord(phrase)) {
                phrases.add(phrase);
            }
        }

        // 模式4: 专有名词（地名、机构名等）
        Pattern pattern4 = Pattern.compile("(?:安徽|滨湖|巢湖|西溪|徽派)[一-龥]{2,4}");
        java.util.regex.Matcher m4 = pattern4.matcher(text);
        while (m4.find()) {
            String phrase = m4.group();
            if (!containsStopWord(phrase)) {
                phrases.add(phrase);
            }
        }

        // 模式5: 提取引号内的内容
        Pattern pattern5 = Pattern.compile("\"([^\"]{2,20})\"");
        java.util.regex.Matcher m5 = pattern5.matcher(text);
        while (m5.find()) {
            String phrase = m5.group(1);
            if (phrase.length() >= 3 && !containsStopWord(phrase)) {
                phrases.add(phrase);
            }
        }

        // 模式6: 书名号内的内容
        Pattern pattern6 = Pattern.compile("《([^》]{2,30})》");
        java.util.regex.Matcher m6 = pattern6.matcher(text);
        while (m6.find()) {
            String phrase = m6.group(1);
            if (!containsStopWord(phrase)) {
                phrases.add(phrase);
            }
        }

        return phrases;
    }

    /**
     * 检查词组是否包含停用词
     */
    private boolean containsStopWord(String phrase) {
        for (String stopWord : STOP_WORDS) {
            if (phrase.contains(stopWord)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断是否为中文字符
     */
    private boolean isChinese(char c) {
        return c >= 0x4E00 && c <= 0x9FA5;
    }

    /**
     * 判断是否为停用词
     */
    private boolean isStopWord(String word) {
        if (word == null || word.isEmpty()) return true;
        if (word.length() < 2) return true;
        return STOP_WORDS.contains(word.toLowerCase());
    }
}
