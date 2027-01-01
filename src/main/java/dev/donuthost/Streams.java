package dev.donuthost;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletionStage;
import java.util.regex.*;

/** YouTube live chat (official API, needs your key) and TikTok (through the TikFinity desktop app). */
public class Streams {
    public static volatile String youtube = "Not connected", tiktok = "Not connected";
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static volatile int ytRun, ttRun;
    private static volatile WebSocket socket;

    private static void post(String user, String text) {
        Minecraft.getInstance().execute(() -> {
            Twitch.lines.addLast(user + ": " + text);
            while (Twitch.lines.size() > 8) Twitch.lines.removeFirst();
            Chat.said(user, text, true);
        });
    }

    public static void stopYouTube() { ytRun++; youtube = "Not connected"; }

    public static void startYouTube(String link, String key) {
        int run = ++ytRun;
        Matcher m = Pattern.compile("(?:v=|youtu\\.be/|live/|^)([A-Za-z0-9_-]{11})(?:[?&#/]|$)").matcher(link.trim());
        if (!m.find() || key.isBlank()) { youtube = "Need stream link and API key"; return; }
        String video = m.group(1), k = URLEncoder.encode(key.trim(), StandardCharsets.UTF_8);
        youtube = "Connecting...";
        Thread t = new Thread(() -> {
            try {
                String api = "https://www.googleapis.com/youtube/v3/";
                JsonArray items = get(api + "videos?part=liveStreamingDetails&id=" + video + "&key=" + k)
                        .getAsJsonArray("items");
                String chat = items.get(0).getAsJsonObject().getAsJsonObject("liveStreamingDetails")
                        .get("activeLiveChatId").getAsString();
                String page = "";
                boolean first = true; // skip messages sent before connecting
                while (run == ytRun) {
                    JsonObject res = get(api + "liveChat/messages?part=snippet,authorDetails&liveChatId="
                            + URLEncoder.encode(chat, StandardCharsets.UTF_8) + "&key=" + k + page);
                    if (run != ytRun) return;
                    youtube = "Connected";
                    if (!first) for (JsonElement e : res.getAsJsonArray("items")) {
                        JsonObject o = e.getAsJsonObject();
                        JsonElement text = o.getAsJsonObject("snippet").get("displayMessage");
                        if (text != null) post(o.getAsJsonObject("authorDetails").get("displayName").getAsString(),
                                text.getAsString());
                    }
                    first = false;
                    page = "&pageToken=" + res.get("nextPageToken").getAsString();
                    // At least 10 seconds apart, to save the daily API quota.
                    Thread.sleep(Math.max(10_000, res.get("pollingIntervalMillis").getAsLong()));
                }
            } catch (Exception e) {
                // Don't log the exception: request addresses contain the key.
                if (run == ytRun) youtube = "Failed: check live link and key";
            }
        }, "donuthost-youtube");
        t.setDaemon(true);
        t.start();
    }

    private static JsonObject get(String url) throws Exception {
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
        return JsonParser.parseString(r.body()).getAsJsonObject();
    }

    public static void stopTikTok() {
        ttRun++;
        if (socket != null) socket.abort();
        socket = null;
        tiktok = "Not connected";
    }

    public static void startTikTok() {
        stopTikTok();
        int run = ttRun;
        tiktok = "Connecting...";
        HTTP.newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:21213/"), new WebSocket.Listener() {
            private final StringBuilder buffer = new StringBuilder();

            @Override
            public CompletionStage<?> onText(WebSocket ws, CharSequence part, boolean last) {
                buffer.append(part);
                if (last) {
                    try {
                        JsonObject o = JsonParser.parseString(buffer.toString()).getAsJsonObject();
                        if (run == ttRun && "chat".equals(o.get("event").getAsString())) {
                            JsonObject d = o.getAsJsonObject("data");
                            post(d.get("uniqueId").getAsString(), d.get("comment").getAsString());
                        }
                    } catch (RuntimeException ignored) { }
                    buffer.setLength(0);
                }
                ws.request(1);
                return null;
            }

            @Override
            public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
                if (run == ttRun) tiktok = "TikFinity disconnected";
                return null;
            }

            @Override
            public void onError(WebSocket ws, Throwable error) {
                if (run == ttRun) tiktok = "Connection lost";
            }
        }).whenComplete((ws, error) -> {
            if (run != ttRun) { if (ws != null) ws.abort(); return; }
            socket = ws;
            tiktok = error == null ? "Connected to TikFinity" : "Open TikFinity first";
        });
    }
}
