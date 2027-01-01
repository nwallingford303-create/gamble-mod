package dev.donuthost;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Saved settings and history, plus the event that is running now. */
public class State {
    public static class Tx { public String date, time, player; public double amount; public long at; }
    public static class Save {
        public boolean sounds = true, record = true, calm, cursor = true, decor = true, eventBox = true, reminders = true;
        public List<Labels.Label> texts = new ArrayList<>();
        public int theme = 0, position = 0;
        public String twitch = "", youtubeLink = "", youtubeKey = "";
        public String screenText = "";
        public long sessionStart;
        public boolean textMiddle, text3d;
        public List<String> dates = new ArrayList<>(), sessions = new ArrayList<>();
        public boolean showChat = true, showProfit = true;
        public List<Tx> history = new ArrayList<>();
        public Map<String, Double> bids = new LinkedHashMap<>();    // current auction payments
        public Map<String, Double> refunds = new LinkedHashMap<>(); // money still owed back
    }

    public static Save save = new Save();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("donuthost.json");

    public static long timerEnds;
    public static ItemStack prize = ItemStack.EMPTY;
    public static int amount;
    public static boolean auction, hidden;
    public static long endsAt, resultUntil, length;
    public static String result = "";
    public static final Map<String, String> entries = new LinkedHashMap<>();
    public static String topBidder = "";
    public static double topBid, minBid;
    public static Map<String, Double> lastBids = new LinkedHashMap<>();

    public static void load() {
        try {
            if (Files.exists(FILE)) save = new Gson().fromJson(Files.readString(FILE), Save.class);
            // Game closed during an auction: everyone who paid is owed a refund.
            save.bids.forEach((n, v) -> save.refunds.merge(n, v, Double::sum));
            save.bids.clear();
        } catch (Exception e) {
            DonutHost.LOG.warn("Could not read settings", e);
        }
    }

    public static void store() {
        try { Files.writeString(FILE, new Gson().toJson(save)); }
        catch (Exception e) { DonutHost.LOG.warn("Could not save settings", e); }
    }

    public static boolean running() { return endsAt > 0; }

    public static void start(ItemStack item, int count, int seconds, boolean isAuction) {
        prize = item.copy(); amount = count; auction = isAuction;
        entries.clear(); topBidder = ""; topBid = 0; result = ""; resultUntil = 0;
        length = seconds;
        endsAt = System.currentTimeMillis() + seconds * 1000L;
    }

    public static void finish() {
        if (!running()) return;
        endsAt = 0;
        if (auction) {
            save.bids.forEach((n, v) -> { if (!n.equals(topBidder)) save.refunds.merge(n, v, Double::sum); });
            lastBids = new LinkedHashMap<>(save.bids);
            save.bids.clear();
            store();
            result = topBidder.isEmpty() ? "No bids" : topBidder + " wins for $" + money(topBid);
        } else if (entries.isEmpty()) {
            result = "Nobody joined";
        } else {
            List<String> names = new ArrayList<>(entries.values());
            result = "Winner: " + names.get(new Random().nextInt(names.size()));
        }
        resultUntil = System.currentTimeMillis() + 30_000;
    }

    public static void paidMe(String who, double v) {
        record(who, v);
        if (running() && auction) {
            double total = save.bids.merge(who, v, Double::sum); // several payments add up
            if (total > topBid && total >= minBid) { topBid = total; topBidder = who; }
        } else if (auction && System.currentTimeMillis() < resultUntil) {
            save.refunds.merge(who, v, Double::sum); // paid too late
        }
        store();
    }

    public static void iPaid(String who, double v) {
        record(who, -v);
        save.refunds.computeIfPresent(who, (n, owed) -> owed - v > 0.01 ? owed - v : null);
        store();
    }

    public static void record(String player, double value) {
        if (!save.record) return;
        Tx t = new Tx();
        t.date = LocalDate.now().toString();
        t.time = LocalTime.now().toString().substring(0, 5);
        t.player = player; t.amount = value; t.at = System.currentTimeMillis();
        save.history.add(t);
        store();
    }

    public static double session() {
        return save.history.stream().filter(t -> t.at >= save.sessionStart).mapToDouble(t -> t.amount).sum();
    }

    public static double today() {
        String d = LocalDate.now().toString();
        return save.history.stream().filter(t -> d.equals(t.date)).mapToDouble(t -> t.amount).sum();
    }

    public static String money(double v) {
        double a = Math.abs(v);
        if (a >= 1e12) return trim(v / 1e12) + "T";
        if (a >= 1e9) return trim(v / 1e9) + "B";
        if (a >= 1e6) return trim(v / 1e6) + "M";
        if (a >= 1e3) return trim(v / 1e3) + "K";
        return trim(v);
    }

    private static String trim(double v) {
        return new java.math.BigDecimal(String.format(Locale.ROOT, "%.2f", v)).stripTrailingZeros().toPlainString();
    }

    public static double parseMoney(String s) {
        try {
            s = s.replace(",", "").toUpperCase(Locale.ROOT);
            int unit = "KMBT".indexOf(s.charAt(s.length() - 1));
            if (unit >= 0) return Double.parseDouble(s.substring(0, s.length() - 1)) * Math.pow(1000, unit + 1);
            return Double.parseDouble(s);
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
