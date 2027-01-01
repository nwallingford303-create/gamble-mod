package dev.donuthost;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import org.slf4j.*;

public class DonutHost implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("donuthost");

    @Override
    public void onInitializeClient() {
        State.load();
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("donuthost", "main"));
        KeyMapping menu = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, cat);
        KeyMapping end = key("end", InputConstants.UNKNOWN.getValue(), cat);
        KeyMapping hide = key("hide", InputConstants.UNKNOWN.getValue(), cat);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (State.topBid > heardBid && State.save.sounds)
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f));
            heardBid = State.topBid;
            while (menu.consumeClick()) mc.setScreen(new Menu());
            while (end.consumeClick()) State.finish();
            while (hide.consumeClick()) State.hidden = !State.hidden;
            if (State.running() && System.currentTimeMillis() >= State.endsAt) State.finish();
        });
        ClientReceiveMessageEvents.GAME.register((msg, actionBar) -> {
            if (!actionBar) Chat.game(ChatFormatting.stripFormatting(msg.getString()));
        });
        ClientReceiveMessageEvents.CHAT.register((msg, signed, sender, params, time) ->
                Chat.game(ChatFormatting.stripFormatting(msg.getString())));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("donuthost", "overlay"),
                (g, delta) -> hud(g));
    }

    private static double heardBid;
    private static KeyMapping key(String id, int code, KeyMapping.Category cat) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.donuthost." + id, InputConstants.Type.KEYSYM, code, cat));
    }

    /** Large text, with stacked darker copies behind it for the 3D style. */
    private static void big(GuiGraphics g, String s, int cx, int y, int color, boolean depth) {
        if (s.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(2.5f, 2.5f);
        int x = -font.width(s) / 2;
        if (depth) for (int i = 3; i > 0; i--)
            g.drawString(font, s, x + i, i, 0xFF000000 | (color >> 1 & 0x7F7F7F), false);
        g.drawString(font, s, x, 0, 0xFF000000 | color);
        g.pose().popMatrix();
    }

    private static void card(GuiGraphics g, Minecraft mc, Theme t, int x, int y, long now) {
        Menu.round(g, x, y, 160, 82, 0xD0000000 | t.panel);
        g.drawString(mc.font, "AUCTION", x + 8, y + 6, 0xFF9A9DA6);
        int bidders = State.running() ? State.save.bids.size() : State.lastBids.size();
        String count = bidders + " bidders";
        g.drawString(mc.font, count, x + 152 - mc.font.width(count), y + 6, 0xFF9A9DA6);
        g.renderItem(State.prize, x + 8, y + 19);
        g.drawString(mc.font, mc.font.plainSubstrByWidth(State.prize.getHoverName().getString(), 122), x + 30, y + 18, 0xFFFFFFFF);
        g.drawString(mc.font, "min bid " + State.money(State.minBid), x + 30, y + 28, 0xFF9A9DA6);
        long s = Math.max(0, (State.endsAt - now + 999) / 1000);
        String time = State.running() ? String.format("%d:%02d", s / 60, s % 60) : "SOLD";
        if (!State.running() && State.topBidder.isEmpty()) time = "NO BIDS";
        g.drawString(mc.font, time, x + 8, y + 43, 0xFF000000 | t.accent);
        int bar = State.running() ? (int) (144 * s / Math.max(1, State.length)) : 0;
        g.fill(x + 8, y + 55, x + 152, y + 57, 0x40FFFFFF);
        g.fill(x + 8, y + 55, x + 8 + bar, y + 57, 0xFF000000 | t.accent);
        String who = State.topBidder.isEmpty() ? "/pay " + mc.getUser().getName() + " <amount>"
                : State.topBidder + "  $" + State.money(State.topBid);
        g.drawString(mc.font, mc.font.plainSubstrByWidth(who, 148), x + 8, y + 66, 0xFFFFFFFF);
    }

    private static void hud(GuiGraphics g) {
        if (State.hidden) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        Theme t = Theme.current();

        double p = State.today();
        if (State.save.showProfit) g.drawString(mc.font, "Profit today: " + (p < 0 ? "-$" : "+$") + State.money(Math.abs(p)),
                4, 4, p < 0 ? 0xFFFF5555 : 0xFF55FF55);

        int y = h / 2 - 40;
        if (State.save.showChat) for (String line : Twitch.lines) {
            g.drawString(mc.font, mc.font.plainSubstrByWidth(line, 140), 4, y, 0xFFFFFFFF);
            y += 10;
        }

        long now = System.currentTimeMillis();
        int ty = State.save.textMiddle ? h / 2 + 24 : 72; // below the event box
        big(g, State.save.screenText, w / 2, ty, t.accent, State.save.text3d);
        long left = (State.timerEnds - now + 999) / 1000;
        if (left > 0) big(g, String.format("%d:%02d", left / 60, left % 60), w / 2, ty + 28, 0xFFFFFF, State.save.text3d);
        Labels.Label[] labels = State.save.texts.toArray(new Labels.Label[0]);
        for (Labels.Label l : labels) Labels.draw(g, l, w, h);
        if (State.save.reminders && State.save.dates.contains(java.time.LocalDate.now().toString()))
            g.drawString(mc.font, "Reminder: today is a date you marked", 4, 16, 0xFFFFE066);
        if (!State.save.eventBox || !State.running() && now >= State.resultUntil) return;
        if (State.auction) { card(g, mc, t, 4, h / 2 + 46, now); return; }
        int bw = 190, bh = 58;
        int pos = State.save.position;
        int x = pos == 1 ? 4 : pos == 2 ? w - bw - 4 : (w - bw) / 2;
        int by = pos == 3 ? h / 2 - bh - 10 : pos == 1 ? 16 : 4;
        Menu.round(g, x, by, bw, bh, 0xE0000000 | t.panel);
        g.fill(x + 3, by, x + bw - 3, by + 2, 0xFF000000 | t.accent);
        g.renderItem(State.prize, x + 6, by + 8);
        String title = (State.auction ? "Auction: " : "Giveaway: ") + State.amount + "x "
                + State.prize.getHoverName().getString();
        g.drawString(mc.font, mc.font.plainSubstrByWidth(title, bw - 34), x + 28, by + 8, 0xFF000000 | t.accent);
        long s = Math.max(0, (State.endsAt - now + 999) / 1000);
        String status = State.running() ? String.format("%d:%02d left", s / 60, s % 60) : State.result;
        g.drawString(mc.font, status, x + 28, by + 20, 0xFFFFFFFF);
        String info = State.auction
                ? (State.topBidder.isEmpty() ? "/pay " + mc.getUser().getName() + " <amount>" : "Top: " + State.topBidder + " $" + State.money(State.topBid))
                : State.entries.size() + " joined - type !join [IGN name]";
        g.drawString(mc.font, info, x + 6, by + 33, 0xFFFFFFFF);
        if (!State.auction) {
            String names = String.join(", ", State.entries.values().stream()
                    .skip(Math.max(0, State.entries.size() - 4)).toList());
            g.drawString(mc.font, mc.font.plainSubstrByWidth(names, bw - 12), x + 6, by + 45, 0xFFAAAAAA);
        }
    }
}
