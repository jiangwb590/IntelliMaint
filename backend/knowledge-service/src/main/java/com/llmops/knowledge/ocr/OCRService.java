package com.llmops.knowledge.ocr;

import lombok.Builder;
import lombok.Data;
import java.util.List;

public interface OCRService {

    OCRResult recognize(byte[] imageData);

    @Data
    @Builder
    class OCRResult {
        private String text;
        private List<TextBlock> blocks;
        private double confidence;
    }

    @Data
    @Builder
    class TextBlock {
        private String text;
        private double confidence;
        private BoundingBox box;
    }

    @Data
    @Builder
    class BoundingBox {
        private int x;
        private int y;
        private int width;
        private int height;
    }
}
