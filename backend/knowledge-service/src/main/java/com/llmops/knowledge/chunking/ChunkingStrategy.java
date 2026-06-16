package com.llmops.knowledge.chunking;

import lombok.Builder;
import lombok.Data;
import java.util.List;

public interface ChunkingStrategy {

    List<Chunk> chunk(String text, ChunkConfig config);

    @Data
    @Builder
    class Chunk {
        private String id;
        private String text;
        private int startIndex;
        private int endIndex;
        private int chunkIndex;
    }

    @Data
    @Builder
    class ChunkConfig {
        private int chunkSize;
        private int overlap;
        private String separator;
    }
}
