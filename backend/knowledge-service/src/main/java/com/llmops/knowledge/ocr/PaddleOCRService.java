package com.llmops.knowledge.ocr;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Slf4j
@Service
public class PaddleOCRService implements OCRService {

    @Override
    public OCRResult recognize(byte[] imageData) {
        // TODO: 集成 PaddleOCR
        // 需要通过 HTTP 调用 PaddleOCR 服务或使用 JNI
        log.warn("PaddleOCR not implemented yet");

        return OCRResult.builder()
            .text("")
            .blocks(new ArrayList<>())
            .confidence(0.0)
            .build();
    }
}
