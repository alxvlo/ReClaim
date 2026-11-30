package asia.uap.reclaim.smartmatch;

import com.google.gson.*;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.*;

/**
 * A fake OpenAI-compatible server for the smoke script (F7, F9 to F13). No key, no network, same answers every time.
 * Embeddings are hashed bags of words, so reports that share words end up close. Ranking returns the first (most similar) candidate.
 * Control: GET /mode?m=ok|xss|401   GET /stats -> "embed=N chat=M". Every request body is appended to the log file.
 * Run: java -cp classes;gson.jar asia.uap.reclaim.smartmatch.FakeAiServer <port> <logfile>
 */
public final class FakeAiServer {
    static volatile String mode = "ok";
    static final AtomicInteger embeds = new AtomicInteger(), chats = new AtomicInteger();

    public static void main(String[] a) throws Exception {
        Path log = Path.of(a[1]);
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(a[0])), 0);
        srv.createContext("/v1/embeddings", ex -> handle(ex, log, true));
        srv.createContext("/v1/chat/completions", ex -> handle(ex, log, false));
        srv.createContext("/mode", ex -> { mode = query(ex, "m"); send(ex, 200, mode); });
        srv.createContext("/stats", ex -> send(ex, 200, "embed=" + embeds + " chat=" + chats));
        srv.setExecutor(Executors.newCachedThreadPool());
        srv.start();
        System.out.println("fake AI server on " + srv.getAddress().getPort());
    }

    static void handle(HttpExchange ex, Path log, boolean embedding) throws java.io.IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        synchronized (FakeAiServer.class) { Files.writeString(log, body + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
        if (mode.equals("401")) { send(ex, 401, "{\"error\":\"invalid key\"}"); return; }
        JsonObject req = JsonParser.parseString(body).getAsJsonObject();
        if (embedding) {
            embeds.incrementAndGet();
            float[] v = new float[32];
            for (String w : req.get("input").getAsString().toLowerCase().split("\\W+")) if (!w.isEmpty()) v[Math.floorMod(w.hashCode(), 32)] += 1;
            JsonArray arr = new JsonArray(); for (float x : Vectors.normalise(v)) arr.add(x);
            send(ex, 200, "{\"data\":[{\"embedding\":" + arr + "}]}");
        } else {
            chats.incrementAndGet();
            String user = req.getAsJsonArray("messages").get(1).getAsJsonObject().get("content").getAsString();
            Matcher m = Pattern.compile("- id (\\d+):").matcher(user);
            String reason = mode.equals("xss") ? "<img src=x onerror=alert(1)>" : "Same object.";
            JsonObject match = new JsonObject();
            JsonArray matches = new JsonArray();
            if (m.find()) { match.addProperty("item_id", Integer.parseInt(m.group(1))); match.addProperty("confidence", 90); match.addProperty("reason", reason); matches.add(match); }
            JsonObject content = new JsonObject(); content.add("matches", matches);
            JsonObject msg = new JsonObject(); msg.addProperty("content", content.toString());
            JsonObject choice = new JsonObject(); choice.add("message", msg);
            JsonObject out = new JsonObject(); JsonArray choices = new JsonArray(); choices.add(choice); out.add("choices", choices);
            send(ex, 200, out.toString());
        }
    }

    static String query(HttpExchange ex, String key) {
        String q = ex.getRequestURI().getQuery();
        if (q != null) for (String kv : q.split("&")) if (kv.startsWith(key + "=")) return kv.substring(key.length() + 1);
        return "";
    }

    static void send(HttpExchange ex, int code, String body) throws java.io.IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, b.length); try (OutputStream o = ex.getResponseBody()) { o.write(b); }
    }
}
