package dev.donuthost;

import java.util.regex.*;

/** Reads chat lines. Adjust these patterns if DonutSMP formats messages differently. */
public class Chat {
    private static final String NAME = "(\\.?[A-Za-z0-9_]{3,16})";
    private static final Pattern PAID_ME = Pattern.compile("^" + NAME + " paid you \\$([\\d.,]+[KMBTkmbt]?)");
    private static final Pattern I_PAID = Pattern.compile("^You paid " + NAME + " \\$([\\d.,]+[KMBTkmbt]?)");
    // "<rank> Name: message" (also accepts » or >)
    private static final Pattern LINE = Pattern.compile("^[^:»>]*?" + NAME + "\\s*[:»>]\\s*(.*)$");
    private static final Pattern JOIN = Pattern.compile("^!join(?:\\s+" + NAME + ")?\\s*$", Pattern.CASE_INSENSITIVE);

    public static void game(String line) {
        Matcher m = PAID_ME.matcher(line);
        if (m.find()) { State.paidMe(m.group(1), State.parseMoney(m.group(2))); return; }
        m = I_PAID.matcher(line);
        if (m.find()) { State.iPaid(m.group(1), State.parseMoney(m.group(2))); return; }
        m = LINE.matcher(line);
        if (m.find()) said(m.group(1), m.group(2), false);
    }

    public static void said(String who, String text, boolean stream) {
        if (!State.running()) return;
        Matcher m = JOIN.matcher(text.trim());
        if (!State.auction && m.find()) {
            // In game you can only enter yourself. Stream viewers must give their Minecraft name.
            String name = stream ? m.group(1) : who;
            if (name != null) State.entries.putIfAbsent(name.toLowerCase(), name);
            return;
        }
    }
}
