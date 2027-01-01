package dev.donuthost;

import net.minecraft.client.Minecraft;
import javax.net.ssl.SSLSocketFactory;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Read-only, anonymous Twitch chat. No login or password needed. */
public class Twitch {
    public static final Deque<String> lines = new ArrayDeque<>();
    public static volatile String status = "Not connected";
    private static volatile Socket socket;
    private static final Pattern MSG = Pattern.compile("^:(\\w+)!\\S+ PRIVMSG #\\w+ :(.*)$");

    public static void disconnect() {
        Socket s = socket;
        socket = null;
        status = "Not connected";
        try { if (s != null) s.close(); } catch (IOException ignored) { }
        lines.clear();
    }

    public static void connect(String channel) {
        disconnect();
        String ch = channel.trim().toLowerCase(Locale.ROOT);
        if (!ch.matches("\\w{3,25}")) { status = "Enter a channel name"; return; }
        status = "Connecting...";
        Thread t = new Thread(() -> run(ch), "donuthost-twitch");
        t.setDaemon(true);
        t.start();
    }

    private static void run(String ch) {
        try (Socket s = SSLSocketFactory.getDefault().createSocket("irc.chat.twitch.tv", 6697)) {
            socket = s;
            Writer out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.write("NICK justinfan" + (10000 + new Random().nextInt(80000)) + "\r\nJOIN #" + ch + "\r\n");
            out.flush();
            status = "Connected to " + ch;
            String line;
            while (socket == s && (line = in.readLine()) != null) {
                if (line.startsWith("PING")) { out.write("PONG :tmi.twitch.tv\r\n"); out.flush(); continue; }
                Matcher m = MSG.matcher(line);
                if (!m.find()) continue;
                String user = m.group(1), text = m.group(2);
                Minecraft.getInstance().execute(() -> {
                    if (socket != s) return;
                    lines.addLast(user + ": " + text);
                    while (lines.size() > 8) lines.removeFirst();
                    Chat.said(user, text, true);
                });
            }
            if (socket == s) status = "Disconnected";
        } catch (IOException e) {
            if (socket != null) status = "Connection failed";
        }
    }
}
