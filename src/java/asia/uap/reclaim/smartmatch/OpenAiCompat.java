package asia.uap.reclaim.smartmatch;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

/**
 * Minimal client for the OpenAI-compatible REST shape (/embeddings, /chat/completions).
 * One class covers Gemini (…/v1beta/openai/), Groq, Cerebras, OpenRouter and GitHub Models.
 * Switching provider = changing 3 properties. Remote APIs only: no model runs on our server.
 * Every request goes through the shared {@link AiGovernor}.
 */
final class OpenAiCompat {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final String baseUrl, apiKey; private final Duration timeout; private final AiGovernor governor;

    OpenAiCompat(String baseUrl, String apiKey, Duration timeout, AiGovernor governor) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        this.apiKey = apiKey; this.timeout = timeout; this.governor = governor;
    }

    JsonObject post(String path, JsonObject body) throws Exception {
        return governor.call(() -> {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
            if (apiKey != null && !apiKey.isBlank()) b.header("Authorization", "Bearer " + apiKey);
            HttpResponse<String> r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
            int code = r.statusCode();
            if (code == 429 || code == 503) {
                long ra = r.headers().firstValue("Retry-After").map(s -> { try { return Long.parseLong(s.trim()) * 1000; } catch (NumberFormatException e) { return -1L; } }).orElse(-1L);
                throw new AiGovernor.RateLimited("HTTP " + code, ra);
            }
            if (code / 100 != 2) throw new IllegalStateException("HTTP " + code);
            return JsonParser.parseString(r.body()).getAsJsonObject();
        });
    }
}
