package com.llmops.knowledge.parser;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class PDFParser implements DocumentParser {

    @Override
    public boolean supports(String fileType) {
        return "pdf".equalsIgnoreCase(fileType);
    }

    @Override
    public ParseResult parse(byte[] fileContent, String fileName) {
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(fileContent))) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("pages", document.getNumberOfPages());
            metadata.put("fileName", fileName);

            return ParseResult.builder()
                .text(text)
                .tables(new ArrayList<>())
                .images(new ArrayList<>())
                .metadata(metadata)
                .build();
        } catch (Exception e) {
            log.error("Failed to parse PDF: {}", fileName, e);
            throw new RuntimeException("Failed to parse PDF", e);
        }
    }
}
