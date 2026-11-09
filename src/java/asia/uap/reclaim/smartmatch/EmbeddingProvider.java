package asia.uap.reclaim.smartmatch;

public interface EmbeddingProvider {
    /** Returns an L2-normalised vector, or throws. Never returns null. */
    float[] embed(String text) throws Exception;
    /** Stored in item_reports.embedding_model so vectors from different models are never compared. */
    String modelId();
}
