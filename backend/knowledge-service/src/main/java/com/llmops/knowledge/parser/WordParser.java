package com.llmops.knowledge.parser;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class WordParser implements DocumentParser {

    @Override
    public boolean supports(String fileType) {
        return "docx".equalsIgnoreCase(fileType) || "doc".equalsIgnoreCase(fileType);
    }

    @Override
    public ParseResult parse(byte[] fileContent, String fileName) {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(fileContent))) {
            StringBuilder text = new StringBuilder();

            for (XWPFParagraph paragraph : document.getParagraphs()) {
                text.append(paragraph.getText()).append("\n");
            }

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("fileName", fileName);
            metadata.put("paragraphs", document.getParagraphs().size());

            return ParseResult.builder()
                .text(text.toString())
                .tables(new ArrayList<>())
                .images(new ArrayList<>())
                .metadata(metadata)
                .build();
        } catch (Exception e) {
            log.error("Failed to parse Word: {}", fileName, e);
            throw new RuntimeException("Failed to parse Word", e);
        }
    }
}
