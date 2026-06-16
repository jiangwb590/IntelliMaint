package com.llmops.knowledge.processor;

import org.apache.tika.Tika;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 文档处理器
 * 支持PDF、Word、TXT、Markdown等格式
 */
@Component
public class DocumentProcessor {

    private final Tika tika = new Tika();

    /**
     * 提取文档内容
     */
    public String extractContent(MultipartFile file) throws Exception {
        // 先将文件内容读取到字节数组，然后使用 BufferedInputStream 支持 mark/reset
        byte[] fileBytes = file.getBytes();
        try (InputStream inputStream = new java.io.BufferedInputStream(new java.io.ByteArrayInputStream(fileBytes))) {
            BodyContentHandler handler = new BodyContentHandler(-1); // -1表示无限制
            Metadata metadata = new Metadata();
            ParseContext context = new ParseContext();

            Parser parser = new AutoDetectParser();
            parser.parse(inputStream, handler, metadata, context);

            return handler.toString();
        }
    }

    /**
     * 提取文档内容（从URL）
     */
    public String extractContentFromUrl(String fileUrl) throws Exception {
        // 这里可以实现从MinIO或其他存储下载并解析
        // 简化处理：假设URL可以直接访问
        try (InputStream inputStream = new java.net.URL(fileUrl).openStream()) {
            BodyContentHandler handler = new BodyContentHandler(-1);
            Metadata metadata = new Metadata();
            ParseContext context = new ParseContext();

            Parser parser = new AutoDetectParser();
            parser.parse(inputStream, handler, metadata, context);

            return handler.toString();
        }
    }

    /**
     * 提取文档元数据
     */
    public Map<String, Object> extractMetadata(MultipartFile file) throws Exception {
        Map<String, Object> metadataMap = new HashMap<>();

        // 先将文件内容读取到内存中，避免流的问题
        byte[] fileBytes = file.getBytes();

        // 检测MIME类型
        Metadata metadata = new Metadata();
        metadata.set("resourceName", file.getOriginalFilename());
        String mimeType = tika.detect(fileBytes);
        metadataMap.put("mimeType", mimeType);

        // 解析文档获取元数据
        try (InputStream inputStream = new java.io.ByteArrayInputStream(fileBytes)) {
            BodyContentHandler handler = new BodyContentHandler(-1);
            ParseContext context = new ParseContext();
            Parser parser = new AutoDetectParser();
            parser.parse(inputStream, handler, metadata, context);

            // 提取常用元数据
            String[] metadataNames = metadata.names();
            for (String name : metadataNames) {
                metadataMap.put(name, metadata.get(name));
            }

            // 页数（PDF、Word等）
            if (metadata.get("xmpTPg:NPages") != null) {
                metadataMap.put("pageCount", Integer.parseInt(metadata.get("xmpTPg:NPages")));
            }

            // 作者
            if (metadata.get("Author") != null) {
                metadataMap.put("author", metadata.get("Author"));
            }

            // 标题
            if (metadata.get("title") != null) {
                metadataMap.put("title", metadata.get("title"));
            }
        }

        return metadataMap;
    }

    /**
     * 检测文件类型
     */
    public String detectFileType(MultipartFile file) throws Exception {
        try (InputStream inputStream = file.getInputStream()) {
            return tika.detect(inputStream);
        }
    }

    /**
     * 清理文本内容
     */
    public String cleanText(String text) {
        if (text == null) {
            return "";
        }

        return text
                // 移除多余空白
                .replaceAll("\\s+", " ")
                // 移除控制字符（保留换行）
                .replaceAll("[\\x00-\\x08\\x0B-\\x0C\\x0E-\\x1F]", "")
                // 移除多余空行
                .replaceAll("\\n\\s*\\n", "\n\n")
                .trim();
    }
}
