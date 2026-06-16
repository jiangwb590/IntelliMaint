package com.llmops.knowledge.parser;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ParserFactory {

    private final List<DocumentParser> parsers;

    public DocumentParser getParser(String fileType) {
        return parsers.stream()
            .filter(parser -> parser.supports(fileType))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unsupported file type: " + fileType));
    }

    public String getFileType(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot == -1) {
            throw new IllegalArgumentException("No file extension found");
        }
        return fileName.substring(lastDot + 1).toLowerCase();
    }
}
