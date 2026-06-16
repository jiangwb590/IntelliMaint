package com.llmops.knowledge.embedding;

import java.util.List;

public interface EmbeddingService {

    List<Float> embed(String text);

    List<List<Float>> embedBatch(List<String> texts);

    int getDimension();

    String getModelName();
}
