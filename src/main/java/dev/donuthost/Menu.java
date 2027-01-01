package dev.donuthost;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public class Menu extends Screen {
    private static final String[] TABS = {"Overview", "Giveaway", "Streamer", "Themes", "Settings", "Auction", "Timer", "Text on screen", "HUD", "Graph", "Sessions", "Calendar", "Schematics"};
    private static final String[] FOLDERS = {"farms", "stashes", "decorations", "others"};
    private static int folder;
    private static String note = "";
    private long toolsAt;
    private final Deque<int[]> trail = new ArrayDeque<>();
    private static final String[] POSITIONS = {"Top middle", "Top left", "Top right", "Middle"};
    private static final Set<String> BANNED = Set.of("air", "command_block", "chain_command_block",
            "repeating_command_block", "command_block_minecart", "structure_block", "structure_void",
            "jigsaw", "barrier", "light", "debug_stick", "knowledge_book", "dragon_egg",
            "test_block", "test_instance_block");
    private static final int W = 480, H = 260, ROWS = 5;
    private static int tab, page, platform;
    private static String search = "", qty = "1", minutes = "5";
    private static Item selected;
    private int left, top;
    private boolean tools;
    private final long opened = System.currentTimeMillis();

    private record Hit(int x, int y, int w, String label, Runnable action) {
        boolean over(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + 18; }
    }
    private final List<Hit> hits = new ArrayList<>(), menu = new ArrayList<>();

    public Menu() { super(Component.literal("Donut Host")); }

    private void button(String label, int x, int y, int w, Runnable action) {
        hits.add(new Hit(left + x, top + y, w, label, action));
    }

    private EditBox box(String value, int x, int y, int w) {
        EditBox e = new EditBox(font, left + x, top + y, w, 16, Component.empty());
        e.setMaxLength(60);
        e.setValue(value);
        return addRenderableWidget(e);
    }

    private List<Item> matches() {
        String q = search.toLowerCase(Locale.ROOT);
        return BuiltInRegistries.ITEM.stream().filter(i -> !BANNED.contains(BuiltInRegistries.ITEM.getKey(i).getPath())
                && new ItemStack(i).getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    private void open(int n) { tab = n; tools = false; rebuildWidgets(); }

    private void toggle(Runnable change) { change.run(); State.store(); rebuildWidgets(); }

    @Override
    protected void init() {
        hits.clear();
        menu.clear();
        left = (width - W) / 2;
        top = (height - H) / 2;
        String[] bar = {"Overview", "Graph", "Calendar", "Sessions", "Giveaway", "Streamer", "Tools v", "Schematics", "Themes", "Settings"};
        int[] ids = {0, 9, 11, 10, 1, 2, -1, 12, 3, 4};
        int x = 6;
        for (int i = 0; i < bar.length; i++) {
            int n = ids[i], bw = font.width(bar[i]) + 4;
            button(bar[i], x, 4, bw, () -> { if (n < 0) { tools = !tools; toolsAt = System.currentTimeMillis(); } else open(n); });
            x += bw + 3;
        }
        for (int i = 5; i < 9; i++) {
            int n = i;
            menu.add(new Hit(left + 210, top + 27 + (i - 5) * 19, 170, TABS[i], () -> open(n)));
        }
        if (tab == 1 || tab == 5) picker();
        if (tab == 2) {
            String[] names = {"Twitch", "YouTube", "TikTok"};
            for (int i = 0; i < 3; i++) {
                int n = i;
                button((i == platform ? "> " : "") + names[i], 20 + i * 62, 30, 58,
                        () -> { platform = n; rebuildWidgets(); });
            }
            if (platform == 0) {
                EditBox ch = box(State.save.twitch, 20, 66, 180);
                button("Connect", 20, 120, 88, () -> {
                    State.save.twitch = ch.getValue(); State.store(); Twitch.connect(ch.getValue());
                });
                button("Disconnect", 112, 120, 88, Twitch::disconnect);
            } else if (platform == 1) {
                EditBox link = box("", 20, 66, 180);
                link.setMaxLength(100);
                link.setValue(State.save.youtubeLink);
                EditBox key = box("", 20, 100, 180); // left empty so the key never shows on stream
                button("Connect", 20, 120, 88, () -> {
                    State.save.youtubeLink = link.getValue();
                    if (!key.getValue().isBlank()) State.save.youtubeKey = key.getValue().trim();
                    key.setValue("");
                    State.store();
                    Streams.startYouTube(State.save.youtubeLink, State.save.youtubeKey);
                });
                button("Disconnect", 112, 120, 88, Streams::stopYouTube);
            } else {
                button("Connect", 20, 120, 88, Streams::startTikTok);
                button("Disconnect", 112, 120, 88, Streams::stopTikTok);
            }
            button("Streamer text on screen", 20, 188, 180, () -> minecraft.setScreen(new Labels(this)));
            button("Chat on screen: " + (State.save.showChat ? "On" : "Off"), 20, 164, 180,
                    () -> toggle(() -> State.save.showChat = !State.save.showChat));
        }
        if (tab == 0) {
            button("New session", 270, 45, 92, () -> toggle(() -> {
                if (State.save.sessionStart > 0) State.save.sessions.add(0,
                        java.time.LocalDate.now() + "   $" + State.money(State.session()));
                State.save.sessionStart = System.currentTimeMillis();
            }));
            button("End session", 368, 45, 92, () -> toggle(() -> {
                if (State.save.sessionStart > 0) State.save.sessions.add(0,
                        java.time.LocalDate.now() + "   $" + State.money(State.session()));
                State.save.sessionStart = 0;
            }));
        }
        if (tab == 10) button("New session", 280, 34, 120, () -> toggle(() -> {
            if (State.save.sessionStart > 0) State.save.sessions.add(0,
                    java.time.LocalDate.now() + "   $" + State.money(State.session()));
            State.save.sessionStart = System.currentTimeMillis();
        }));
        if (tab == 11) {
            java.time.YearMonth month = java.time.YearMonth.now();
            int skip = month.atDay(1).getDayOfWeek().getValue() - 1;
            for (int d = 1; d <= month.lengthOfMonth(); d++) {
                String date = month.atDay(d).toString();
                int cell = skip + d - 1;
                button((State.save.dates.contains(date) ? "*" : "") + d, 66 + cell % 7 * 42, 52 + cell / 7 * 22, 38,
                        () -> toggle(() -> { if (!State.save.dates.remove(date)) State.save.dates.add(date); }));
            }
        }
        if (tab == 6 || tab == 7) {
            button("Position: " + (State.save.textMiddle ? "Middle" : "Top"), 20, 110, 140,
                    () -> toggle(() -> State.save.textMiddle = !State.save.textMiddle));
            button("3D text: " + (State.save.text3d ? "On" : "Off"), 170, 110, 110,
                    () -> toggle(() -> State.save.text3d = !State.save.text3d));
        }
        if (tab == 12) schematics();
        if (tab == 3) for (Theme t : Theme.values())
            button(t.label, 40, 40 + t.ordinal() * 24, 130, () -> toggle(() -> State.save.theme = t.ordinal()));
        if (tab == 4) {
            var s = State.save;
            flag("Record payments", s.record, 0, () -> s.record = !s.record);
            flag("Profit counter", s.showProfit, 1, () -> s.showProfit = !s.showProfit);
            flag("Stream chat", s.showChat, 2, () -> s.showChat = !s.showChat);
            flag("Sounds", s.sounds, 3, () -> s.sounds = !s.sounds);
            flag("Date reminders", s.reminders, 4, () -> s.reminders = !s.reminders);
            flag("Event box", s.eventBox, 5, () -> s.eventBox = !s.eventBox);
            flag("Decorations", s.decor, 6, () -> s.decor = !s.decor);
            flag("Mouse trail", s.cursor, 7, () -> s.cursor = !s.cursor);
            flag("Reduce motion", s.calm, 8, () -> s.calm = !s.calm);
            flag("Timer in middle", s.textMiddle, 9, () -> s.textMiddle = !s.textMiddle);
            flag("3D timer", s.text3d, 10, () -> s.text3d = !s.text3d);
            button("Giveaway box: " + POSITIONS[Math.floorMod(s.position, 4)], 248, 166, 214,
                    () -> toggle(() -> s.position = (s.position + 1) % 4));
            button("Clear money history", 16, 196, 214, () -> toggle(() -> s.history.clear()));
        }
        if (tab == 6) {
            int[] secs = {30, 60, 120, 300, 600};
            String[] names = {"30s", "1m", "2m", "5m", "10m"};
            for (int i = 0; i < secs.length; i++) {
                int s = secs[i];
                button(names[i], 20 + i * 52, 50, 48, () -> State.timerEnds = System.currentTimeMillis() + s * 1000L);
            }
            button("Stop timer", 20, 76, 100, () -> State.timerEnds = 0);
        }
        if (tab == 7) {
            EditBox msg = box(State.save.screenText, 20, 50, 260);
            button("Show", 20, 74, 80, () -> toggle(() -> State.save.screenText = msg.getValue()));
            button("Hide", 106, 74, 80, () -> toggle(() -> State.save.screenText = ""));
        }
        if (tab == 8) {
            button("Event box: " + POSITIONS[Math.floorMod(State.save.position, 4)], 20, 40, 180,
                    () -> toggle(() -> State.save.position = (State.save.position + 1) % 4));
            button("Profit counter: " + (State.save.showProfit ? "On" : "Off"), 20, 64, 180,
                    () -> toggle(() -> State.save.showProfit = !State.save.showProfit));
        }
    }

    private void flag(String name, boolean on, int i, Runnable change) {
        button(name + ": " + (on ? "On" : "Off"), i % 2 == 0 ? 16 : 248, 36 + i / 2 * 26, 214, () -> toggle(change));
    }

    /** Moves .litematic files you downloaded into Litematica's schematics folder. */
    private void schematics() {
        for (int i = 0; i < 4; i++) {
            int n = i;
            button((i == folder ? "> " : "") + FOLDERS[i], 12 + i * 100, 32, 96, () -> { folder = n; rebuildWidgets(); });
        }
        button("Browse donut.build", 12, 222, 130,
                () -> ConfirmLinkScreen.confirmLinkNow(this, "https://donut.build/schematics"));
        java.io.File[] files = new java.io.File(System.getProperty("user.home"), "Downloads")
                .listFiles((dir, name) -> name.endsWith(".litematic"));
        if (files == null) return;
        for (int i = 0; i < Math.min(7, files.length); i++) {
            java.io.File file = files[i];
            button("Install " + font.plainSubstrByWidth(file.getName(), 300), 12, 58 + i * 22, 396, () -> {
                try {
                    java.nio.file.Path to = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir()
                            .resolve("schematics").resolve(FOLDERS[folder]);
                    java.nio.file.Files.createDirectories(to);
                    java.nio.file.Files.move(file.toPath(), to.resolve(file.getName()));
                    note = "Installed to schematics/" + FOLDERS[folder];
                } catch (java.io.IOException e) {
                    note = "Could not move it. Is it already installed?";
                }
                rebuildWidgets();
            });
        }
    }

    private static String min = "";
    private static int scroll;
    private List<Item> found = List.of();
    private boolean live;

    private void picker() {
        live = tab == 5 && (State.running() && State.auction || System.currentTimeMillis() < State.resultUntil && State.auction);
        if (tab == 5) button("Next refund (" + State.save.refunds.size() + ")", 118, 68, 98, this::refund);
        if (live) {
            button(State.running() ? "End now" : "New auction", 16, 150, 200, () -> {
                if (State.running()) State.finish(); else State.resultUntil = 0;
                rebuildWidgets();
            });
            return;
        }
        found = matches();
        box(search, 240, 36, 226).setResponder(v -> { search = v; scroll = 0; found = matches(); });
        box(minutes, 16, 104, 74).setResponder(v -> minutes = v);
        box(qty, 96, 104, 52).setResponder(v -> qty = v);
        if (tab == 5) box(min, 154, 104, 62).setResponder(v -> min = v);
        String[] mins = {"0.5", "1", "2", "5", "10"};
        for (int i = 0; i < mins.length; i++) {
            String m = mins[i];
            button(i == 0 ? "30s" : m + "m", 16 + i * 41, 126, 38, () -> { minutes = m; rebuildWidgets(); });
        }
        button(tab == 5 ? "Start auction" : "Start giveaway", 16, 152, 200, this::start);
        button("Use held item", 16, 68, 96, () -> {
            ItemStack held = minecraft.player.getMainHandItem();
            if (!held.isEmpty() && !BANNED.contains(BuiltInRegistries.ITEM.getKey(held.getItem()).getPath()))
                selected = held.getItem();
        });
        if (tab == 5) {
            button("Sounds: " + (State.save.sounds ? "On" : "Off"), 16, 230, 88, () -> {
                State.save.sounds = !State.save.sounds; State.store(); rebuildWidgets();
            });
        }
        if (State.running()) button("End now", 16, 176, 200, State::finish);
    }

    private void panels(GuiGraphics g, int mx, int my) {
        if (live != (tab == 5 && State.auction && (State.running() || System.currentTimeMillis() < State.resultUntil))) {
            rebuildWidgets();
        }
        round(g, left + 8, top + 30, 218, 222, 0x50000000);
        round(g, left + 232, top + 30, 240, 222, 0x50000000);
        if (live) {
            long sec = Math.max(0, (State.endsAt - System.currentTimeMillis() + 999) / 1000);
            text(g, State.running() ? "Ends in " + sec / 60 + ":" + String.format("%02d", sec % 60)
                    : State.topBidder.isEmpty() ? "NO BIDS" : "SOLD", 20, 42);
            g.renderItem(State.prize, left + 20, top + 62);
            text(g, State.amount + "x " + State.prize.getHoverName().getString(), 42, 66);
            text(g, State.topBidder.isEmpty() ? "Waiting for /pay" : State.topBidder, 20, 96);
            text(g, "$" + State.money(State.topBid), 20, 112);
            text(g, "Bids", 244, 42);
            var bids = State.running() ? State.save.bids : State.lastBids;
            int row = 0;
            for (var e : bids.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(12).toList())
                text(g, e.getKey() + "   $" + State.money(e.getValue()), 244, 60 + row++ * 14);
            return;
        }
        if (selected != null) g.renderItem(new ItemStack(selected), left + 20, top + 46);
        text(g, selected == null ? "Pick an item" : font.plainSubstrByWidth(new ItemStack(selected).getHoverName().getString(), 170), 42, 50);
        text(g, "Duration (minutes)", 16, 92);
        text(g, "Count", 96, 92);
        if (tab == 5) text(g, "Min", 154, 92);
        text(g, tab == 5 ? "/pay the host to bid." : "viewers in live chat say", 16, 198);
        if (tab != 5) text(g, "!join [In game name]", 16, 210);
        scroll = Math.max(0, Math.min(scroll, found.size() - 11));
        for (int r = 0; r < 11 && scroll + r < found.size(); r++) {
            Item item = found.get(scroll + r);
            int y = top + 58 + r * 17;
            boolean over = mx >= left + 238 && mx < left + 462 && my >= y && my < y + 17;
            if (over || item == selected) round(g, left + 238, y, 224, 17, over ? 0x40FFFFFF : 0x28FFFFFF);
            ItemStack stack = new ItemStack(item);
            g.renderItem(stack, left + 242, y);
            text(g, font.plainSubstrByWidth(stack.getHoverName().getString(), 195), 264, 62 + r * 17);
        }
        if (found.size() > 11) round(g, left + 465, top + 58 + scroll * 165 / (found.size() - 11), 4, 22, 0x80FFFFFF);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sideways, double amount) {
        scroll -= (int) Math.signum(amount) * 3;
        return true;
    }

    /** Fills in the chat box. You press Enter, so no money moves by itself. */
    private void refund() {
        State.save.refunds.entrySet().stream().findFirst().ifPresent(e -> {
            String sum = java.math.BigDecimal.valueOf(e.getValue())
                    .setScale(2, java.math.RoundingMode.DOWN).stripTrailingZeros().toPlainString();
            minecraft.setScreen(new ChatScreen("/pay " + e.getKey() + " " + sum, false));
        });
    }

    private void start() {
        if (selected == null || State.running()) return;
        try {
            int count = Integer.parseInt(qty.trim());
            double mins = Double.parseDouble(minutes.trim());
            if (count < 1 || !(mins > 0 && mins <= 1440)) return;
            State.minBid = tab == 5 ? State.parseMoney(min.trim()) : 0;
            State.start(new ItemStack(selected), count, (int) Math.max(1, mins * 60), tab == 5);
            minecraft.setScreen(null);
        } catch (NumberFormatException ignored) { }
    }

    private void text(GuiGraphics g, String s, int x, int y) {
        g.drawString(font, s, left + x, top + y, 0xFFFFFFFF);
    }

    /** Smooth oval-ended box, drawn at four times the GUI resolution. */
    static void round(GuiGraphics g, int x, int y, int w, int h, int color) {
        float r = Math.min(h / 2f, 9f) * 4;
        g.pose().pushMatrix();
        g.pose().scale(0.25f, 0.25f);
        for (int row = 0; row < h * 4; row++) {
            float d = r - Math.min(row + .5f, h * 4 - row - .5f);
            int inset = d > 0 ? Math.round(r - (float) Math.sqrt(r * r - d * d)) : 0;
            g.fill(x * 4 + inset, y * 4 + row, (x + w) * 4 - inset, y * 4 + row + 1, color);
        }
        g.pose().popMatrix();
    }

    private void draw(GuiGraphics g, Hit b, int mx, int my) {
        boolean over = b.over(mx, my), nav = b.y == top + 4;
        boolean active = nav && (tab >= 5 && tab <= 8 ? b.label.startsWith("Tools") : b.label.equals(TABS[tab]));
        if (!nav) round(g, b.x, b.y, b.w, 18, over ? 0x40FFFFFF : 0x18FFFFFF);
        else if (active || over) round(g, b.x, b.y, b.w, 18, active ? 0x38FFFFFF : 0x18FFFFFF);
        boolean main = b.label.startsWith("Start");
        if (main) round(g, b.x, b.y, b.w, 18, 0xFF000000 | Theme.current().accent);
        g.drawCenteredString(font, b.label, b.x + b.w / 2, b.y + 5,
                main || active || over || !nav ? 0xFFFFFFFF : 0xFFAAAAB4);
    }

    private void dropdown(GuiGraphics g, int mx, int my) {
        round(g, left + 205, top + 23, 180, 82, 0xFF3A3D46);
        round(g, left + 206, top + 24, 178, 80, 0xFF15171D);
        String[] status = {
                State.running() && State.auction ? "Running" : "Idle",
                State.timerEnds > System.currentTimeMillis() ? "Running" : "Idle",
                State.save.screenText.isEmpty() ? "None" : "Shown",
                State.save.showProfit ? "On" : "Off"};
        for (int i = 0; i < menu.size(); i++) {
            Hit b = menu.get(i);
            if (b.over(mx, my)) round(g, b.x, b.y, b.w, 18, 0x28FFFFFF);
            g.drawString(font, b.label, b.x + 6, b.y + 5, 0xFFFFFFFF);
            g.drawString(font, status[i], b.x + b.w - 6 - font.width(status[i]), b.y + 5, 0xFF8A8D96);
        }
    }

    private void card(GuiGraphics g, int x, int y, int w, int h, String title, String value) {
        round(g, left + x, top + y, w, h, 0x60000000);
        text(g, title, x + 8, y + 7);
        text(g, value, x + 8, y + 22);
    }

    private void overview(GuiGraphics g) {
        double in = 0, out = 0, all = 0;
        String day = java.time.LocalDate.now().toString();
        for (State.Tx x : State.save.history) {
            all += x.amount;
            if (!day.equals(x.date)) continue;
            if (x.amount > 0) in += x.amount; else out -= x.amount;
        }
        card(g, 12, 32, 456, 44, "SESSION " + (State.save.sessions.size() + 1), "$" + State.money(State.session()));
        card(g, 12, 82, 112, 44, "IN", "$" + State.money(in));
        card(g, 130, 82, 112, 44, "OUT", "$" + State.money(out));
        card(g, 12, 132, 112, 44, "ALL TIME", "$" + State.money(all));
        card(g, 130, 132, 112, 44, "JOINED", "" + State.entries.size());
        card(g, 248, 82, 220, 150, "Recent", "");
        card(g, 12, 182, 230, 50, "Last payments", "");
        int n = State.save.history.size();
        for (int i = 0; i < Math.min(9, n); i++) {
            State.Tx x = State.save.history.get(n - 1 - i);
            text(g, x.time + "  " + x.player + "  $" + State.money(x.amount), 256, 104 + i * 13);
        }
        for (int i = 0; i < Math.min(4, n); i++)
            text(g, "$" + State.money(State.save.history.get(n - 1 - i).amount), 20 + i * 56, 210);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (tools) for (Hit b : menu) if (b.over(event.x(), event.y())) { b.action.run(); return true; }
        if ((tab == 1 || tab == 5) && !live && event.x() >= left + 238 && event.x() < left + 462 && event.y() >= top + 58) {
            int row = (int) (event.y() - top - 58) / 17;
            if (row < 11 && scroll + row < found.size()) { selected = found.get(scroll + row); return true; }
        }
        for (Hit b : List.copyOf(hits)) if (b.over(event.x(), event.y())) { b.action.run(); return true; }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Theme t = Theme.current();
        float p = Math.min(1f, (System.currentTimeMillis() - opened) / 300f);
        g.pose().pushMatrix();
        g.pose().translate(0f, State.save.calm ? 0 : (1 - p) * (1 - p) * (1 - p) * height); // slide up, easing out
        round(g, left, top, W, H, 0xEC000000 | t.panel);
        Cubes.headYaw = Math.max(-1.35, Math.min(0.75, -0.7 + (mouseX - left - 20) / 220.0));
        t.scenery(g, left, top, W, H);
        round(g, left + 2, top + 2, W - 4, 22, 0x70000000);
        if (t == Theme.CHRISTMAS) {
            int[] bulbs = {0xFFE0455A, 0xFFF5D247, 0xFF4CC46A, 0xFF4AA3F0};
            long beat = System.currentTimeMillis() / 500;
            g.fill(left + 6, top - 5, left + W - 6, top - 4, 0xFF3A4A40);
            for (int i = 0; i < 26; i++) {
                int x = left + 10 + i * 16;
                if ((i + beat) % 2 == 0) g.fill(x - 1, top - 5, x + 4, top + 1, 0x50FFFFFF);
                g.fill(x, top - 4, x + 3, top, bulbs[i % 4]);
            }
        }
        if (tab == 1 || tab == 5) g.fill(left, top + 28, left + W, top + H, 0x50000000);
        for (Hit b : hits) draw(g, b, mouseX, mouseY);
        super.render(g, mouseX, mouseY, delta);

        if (tab == 1 || tab == 5) panels(g, mouseX, mouseY);

        if (tab == 0) overview(g);
        if (tab == 2) {
            String status = platform == 0 ? Twitch.status : platform == 1 ? Streams.youtube : Streams.tiktok;
            if (platform == 0) text(g, "Twitch channel name", 20, 54);
            if (platform == 1) {
                text(g, "Live stream link", 20, 54);
                text(g, State.save.youtubeKey.isEmpty() ? "API key" : "API key (saved)", 20, 88);
            }
            if (platform == 2) {
                text(g, "1. Open TikFinity on this PC", 20, 58);
                text(g, "2. Connect it to your TikTok", 20, 72);
                text(g, "3. Go live, then press Connect", 20, 86);
            }
            text(g, font.plainSubstrByWidth(status, 190), 20, 146);
            g.fill(left + 215, top + 30, left + W - 10, top + 190, 0x80000000);
            int y = 38;
            for (String line : Twitch.lines) { text(g, font.plainSubstrByWidth(line, 185), 220, y); y += 12; }
            if (Twitch.lines.isEmpty()) text(g, "No messages yet.", 270, 100);
        }
        if (tab == 3) for (Theme th : Theme.values())
            g.fill(left + 20, top + 41 + th.ordinal() * 24, left + 36, top + 57 + th.ordinal() * 24, 0xFF000000 | th.accent);
        if (tab == 4) text(g, "Keys: Options > Controls > Key Binds > Donut Host", 16, 230);
        if (tab >= 6 && tab <= 8) text(g, TABS[tab], 20, 30);
        if (tab == 9) {
            double[] days = new double[7];
            double max = 1;
            for (int i = 0; i < 7; i++) {
                String day = java.time.LocalDate.now().minusDays(6 - i).toString();
                days[i] = State.save.history.stream().filter(x -> day.equals(x.date)).mapToDouble(x -> x.amount).sum();
                max = Math.max(max, Math.abs(days[i]));
            }
            text(g, "Profit, last 7 days", 20, 32);
            g.fill(left + 20, top + 140, left + 400, top + 141, 0x60FFFFFF);
            for (int i = 0; i < 7; i++) {
                int bx = left + 30 + i * 54, bh = (int) (days[i] / max * 80);
                g.fill(bx, top + 140 - Math.max(0, bh), bx + 30, top + 140 - Math.min(0, bh), bh < 0 ? 0xFFE0455A : 0xFF4CC46A);
                text(g, "$" + State.money(days[i]), 30 + i * 54, 228);
            }
        }
        if (tab == 10) {
            text(g, "This session: $" + State.money(State.session()), 20, 39);
            for (int i = 0; i < Math.min(12, State.save.sessions.size()); i++)
                text(g, State.save.sessions.get(i), 20, 62 + i * 14);
        }
        if (tab == 11) {
            text(g, java.time.YearMonth.now().getMonth() + "  (Monday first)", 66, 32);
            text(g, "Click a date to get a reminder on that day", 66, 200);
        }
        if (tab == 12) text(g, note.isEmpty() ? "Download a .litematic, pick a folder, then Install" : note, 12, 210);

        t.flyers(g, width, height);
        if (tools) {
            g.nextStratum();
            float roll = Math.min(1f, (System.currentTimeMillis() - toolsAt) / 220f);
            g.enableScissor(left + 200, top + 22, left + 392, top + 22 + (int) (86 * roll * (2 - roll)));
            dropdown(g, mouseX, mouseY);
            g.disableScissor();
        }
        if (State.save.cursor) t.cursor(g, trail, mouseX, mouseY);
        g.pose().popMatrix();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
