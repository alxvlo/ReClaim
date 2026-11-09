package asia.uap.reclaim.smartmatch;

import com.google.gson.*;
import java.time.Duration;
import java.util.*;

public final class CompatRankingProvider implements RankingProvider {
    private final OpenAiCompat api; private final String model; private final boolean jsonMode;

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

    public CompatRankingProvider(String baseUrl, String apiKey, String model, boolean jsonMode, Duration timeout, AiGovernor governor) {
        this.api = new OpenAiCompat(baseUrl, apiKey, timeout, governor); this.model = model; this.jsonMode = jsonMode;
    }

    @Override public List<Ranked> rank(Report source, List<Report> candidates) throws Exception {
        StringBuilder user = new StringBuilder("SOURCE (" + source.type() + "): " + source.canonicalText() + "\nCANDIDATES:\n");
        for (Report c : candidates) user.append("- id ").append(c.id()).append(": ").append(c.canonicalText()).append('\n');

        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("temperature", 0);
        JsonArray msgs = new JsonArray();
        msgs.add(msg("system", SYSTEM)); msgs.add(msg("user", user.toString()));
        body.add("messages", msgs);
        if (jsonMode) { JsonObject rf = new JsonObject(); rf.addProperty("type", "json_object"); body.add("response_format", rf); }

        String content = api.post("chat/completions", body).getAsJsonArray("choices").get(0)
                .getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
        return parse(content);
    }

    /** Tolerant parse: strips ``` fences, accepts {"matches":[…]} or a bare array. Throws on garbage. */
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

    private static JsonObject msg(String role, String content) {
        JsonObject m = new JsonObject(); m.addProperty("role", role); m.addProperty("content", content); return m;
    }
}
