package com.llmops.knowledge.chunking;

import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class FixedSizeChunking implements ChunkingStrategy {

    @Override
    public List<Chunk> chunk(String text, ChunkConfig config) {
        List<Chunk> chunks = new ArrayList<>();
        int chunkSize = config.getChunkSize();
        int overlap = config.getOverlap();

        int start = 0;
        int chunkIndex = 0;

        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());
            String chunkText = text.substring(start, end);

            chunks.add(Chunk.builder()
                .id(UUID.randomUUID().toString())
                .text(chunkText)
                .startIndex(start)
                .endIndex(end)
                .chunkIndex(chunkIndex++)
                .build());

            start += (chunkSize - overlap);
        }

        return chunks;
    }
}
