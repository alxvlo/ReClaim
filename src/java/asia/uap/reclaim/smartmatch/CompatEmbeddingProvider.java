package asia.uap.reclaim.smartmatch;

import com.google.gson.*;
import java.time.Duration;

public final class CompatEmbeddingProvider implements EmbeddingProvider {
    private final OpenAiCompat api; private final String model; private final Integer dims;

    public CompatEmbeddingProvider(String baseUrl, String apiKey, String model, Integer dims, Duration timeout, AiGovernor governor) {
        this.api = new OpenAiCompat(baseUrl, apiKey, timeout, governor); this.model = model; this.dims = dims;
    }

    @Override public float[] embed(String text) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("input", text);
        if (dims != null) body.addProperty("dimensions", dims);
        JsonArray arr = api.post("embeddings", body).getAsJsonArray("data")
                .get(0).getAsJsonObject().getAsJsonArray("embedding");
        float[] v = new float[arr.size()];
        for (int i = 0; i < v.length; i++) v[i] = arr.get(i).getAsFloat();
        return Vectors.normalise(v);   // truncated (MRL) vectors are not unit length; fix it once, here
    }

    @Override public String modelId() { return model + (dims != null ? "@" + dims : ""); }
}
