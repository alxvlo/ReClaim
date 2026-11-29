package asia.uap.reclaim.smartmatch;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * The one class that talks to the AI, like RateMyProfessor's HuggingFaceToxicityClient. It speaks Gemini's OpenAI-compatible
 * REST API (POST /embeddings and /chat/completions). Remote only: no AI model runs on our server (adviser rule). Every request
 * goes through the shared {@link AiGovernor} (spacing, daily cap, cool-down), and only {@link Report} text is ever sent.
 */
public final class GeminiClient {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    static final String SYSTEM = """
        You match campus lost-and-found reports. You receive one SOURCE report and a list of CANDIDATE
        reports of the opposite type. Decide which candidates describe the SAME physical object.
        Rules:
        - A contradiction in a concrete attribute (colour, brand, size, material, count) is strong
          evidence AGAINST a match. Vague wording is NOT a contradiction.
        - Use only candidate ids from the list. Never invent ids.
        - Omit candidates with confidence below 60.
        Reply with JSON only, no prose, no code fences:
        {"matches":[{"item_id":<int>,"confidence":<0-100>,"reason":"<one sentence, max 25 words>"}]}
        """;

    /** One row of the ranking model's answer. MatchService validates it: the model can still return garbage. */
    public record Ranked(int itemId, int confidence, String reason) {}

    private final String baseUrl, apiKey, embedModel, rankModel;
    private final Integer dimensions;
    private final Duration timeout;
    private final AiGovernor governor;

    public GeminiClient(String baseUrl, String apiKey, String embedModel, Integer dimensions, String rankModel, Duration timeout, AiGovernor governor) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        this.apiKey = apiKey;
        this.embedModel = embedModel;
        this.dimensions = dimensions;
        this.rankModel = rankModel;
        this.timeout = timeout;
        this.governor = governor;
    }

    /** baseUrl, apiKey, embed.model, embed.dimensions (optional), rank.model, timeout.ms (default 8000). */
    public static GeminiClient fromProperties(Properties p, AiGovernor governor) {
        String dims = p.getProperty("embed.dimensions", "").trim();
        return new GeminiClient(p.getProperty("baseUrl"), p.getProperty("apiKey"), p.getProperty("embed.model"),
                dims.isEmpty() ? null : Integer.valueOf(dims), p.getProperty("rank.model"),
                Duration.ofMillis(Long.parseLong(p.getProperty("timeout.ms", "8000"))), governor);
    }

    /** Stored in item_reports.embedding_model, so vectors from different models are never compared. */
    public String embedModelId() { return embedModel + (dimensions != null ? "@" + dimensions : ""); }
    public String embedModel() { return embedModel; }
    public String rankModel() { return rankModel; }

    /** A unit-length embedding of the text. Throws on any failure, including a refusal by the governor. */
    public float[] embed(String text) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", embedModel);
        body.addProperty("input", text);
        if (dimensions != null) body.addProperty("dimensions", dimensions);
        JsonArray arr = post("embeddings", body).getAsJsonArray("data").get(0).getAsJsonObject().getAsJsonArray("embedding");
        float[] v = new float[arr.size()];
        for (int i = 0; i < v.length; i++) v[i] = arr.get(i).getAsFloat();
        return Vectors.normalise(v);   // shortened (dimensions) vectors are not unit length; fix it once, here
    }

    /** Asks the ranking model which candidates are the same object as the source. Throws on any failure. */
    public List<Ranked> rank(Report source, List<Report> candidates) throws Exception {
        StringBuilder user = new StringBuilder("SOURCE (" + source.type() + "): " + source.canonicalText() + "\nCANDIDATES:\n");
        for (Report c : candidates) user.append("- id ").append(c.id()).append(": ").append(c.canonicalText()).append('\n');
        JsonArray messages = new JsonArray();
        messages.add(message("system", SYSTEM));
        messages.add(message("user", user.toString()));
        JsonObject body = new JsonObject();
        body.addProperty("model", rankModel);
        body.addProperty("temperature", 0);
        body.add("messages", messages);
        String content = post("chat/completions", body).getAsJsonArray("choices").get(0)
                .getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
        return parse(content);
    }

    /** Tolerant: strips ``` fences, accepts {"matches":[...]} or a bare array. Throws on anything else. */
    static List<Ranked> parse(String content) {
        String s = content.strip();
        if (s.startsWith("```")) s = s.replaceAll("(?s)^```[a-zA-Z]*\\s*|\\s*```$", "");
        JsonElement root = JsonParser.parseString(s);
        JsonArray arr = root.isJsonArray() ? root.getAsJsonArray() : root.getAsJsonObject().getAsJsonArray("matches");
        List<Ranked> out = new ArrayList<>();
        for (JsonElement e : arr) {
            JsonObject o = e.getAsJsonObject();
            String reason = o.has("reason") ? o.get("reason").getAsString() : "";
            if (reason.length() > 255) reason = reason.substring(0, 255);   // fits VARCHAR(255)
            out.add(new Ranked(o.get("item_id").getAsInt(), o.get("confidence").getAsInt(), reason));
        }
        return out;
    }

    private JsonObject post(String path, JsonObject body) throws Exception {
        return governor.call(() -> {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            HttpResponse<String> r = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            int code = r.statusCode();
            if (code == 429 || code == 503) {   // the provider is rate-limiting us: the governor pauses every caller
                long retryAfterMs = r.headers().firstValue("Retry-After").map(GeminiClient::seconds).orElse(-1L);
                throw new AiGovernor.RateLimited("HTTP " + code, retryAfterMs);
            }
            if (code / 100 != 2) throw new IllegalStateException("HTTP " + code);
            return JsonParser.parseString(r.body()).getAsJsonObject();
        });
    }

    private static long seconds(String header) {
        try { return Long.parseLong(header.trim()) * 1000; } catch (NumberFormatException e) { return -1; }
    }

    private static JsonObject message(String role, String content) {
        JsonObject m = new JsonObject();
        m.addProperty("role", role);
        m.addProperty("content", content);
        return m;
    }
}
