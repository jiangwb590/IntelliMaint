package com.llmops.knowledge.parser;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

public interface DocumentParser {

    boolean supports(String fileType);

    ParseResult parse(byte[] fileContent, String fileName);

    @Data
    @Builder
    class ParseResult {
        private String text;
        private List<Table> tables;
        private List<Image> images;
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    class Table {
        private int pageNumber;
        private List<List<String>> rows;
        private String caption;
    }

    @Data
    @Builder
    class Image {
        private int pageNumber;
        private byte[] data;
        private String caption;
    }
}
