package dev.donuthost;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public enum Theme {
    MIDNIGHT("Midnight", 0x14161C, 0xD4AF6A),
    HALLOWEEN("Halloween", 0x1C1108, 0xFF7A1A),
    CHRISTMAS("Christmas", 0x0D1C16, 0xE0455A);

    public final String label;
    public final int panel, accent;

    Theme(String label, int panel, int accent) {
        this.label = label; this.panel = panel; this.accent = accent;
    }

    public static Theme current() {
        return values()[Math.floorMod(State.save.theme, values().length)];
    }

    private static void art(GuiGraphics g, String name, int x, int y, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("donuthost", "textures/gui/" + name + ".png"),
                x, y, 0f, 0f, w, h, w, h);
    }

    /** Falling particles behind the mouse, plus an icicle at the pointer on Christmas. */
    public void cursor(GuiGraphics g, java.util.Deque<int[]> trail, int mx, int my) {
        if (this == MIDNIGHT) return;
        g.nextStratum();
        trail.addFirst(new int[]{mx, my});
        while (trail.size() > 18) trail.removeLast();
        int color = this == CHRISTMAS ? 0xFFFFFF : accent, i = 0;
        for (int[] p : trail) {
            int x = p[0] + (i * 7 % 9) - 4, y = p[1] + i + 6, a = 255 - i * 13;
            g.fill(x, y, x + 2, y + 2, a << 24 | color);
            i++;
        }
        if (this == CHRISTMAS) for (int r = 0; r < 12; r++)
            g.fill(mx + r / 3, my + r, mx + r / 3 + Math.max(1, 5 - r / 3), my + r + 1, 0xE0BFE8FF);
    }

    /** Scenery behind the buttons. x, y, w, h is the menu panel. */
    public void scenery(GuiGraphics g, int x, int y, int w, int h) {
        if (!State.save.decor) return;
        long t = System.currentTimeMillis();
        int f = y + h - 2;
        if (this == CHRISTMAS) {
            for (int i = 0; i < w; i += 3) // snow along the bottom edge
                g.fill(x + i, f - 3 - (int) (Math.sin(i / 14.0) * 2), Math.min(x + w, x + i + 3), f + 2, 0xFFEEF3F8);
            art(g, "tree", x + w - 44, f - 58, 40, 58);
            Cubes.textured(g, Cubes.SNOWMAN, x + 20, f - 10, -0.7);
        } else if (this == HALLOWEEN) {
            for (int k = 0; k <= 4; k++) for (int i = 0; i < 44; i++)
                g.fill(x + i * (4 - k) / 4, y + i * k / 4, x + i * (4 - k) / 4 + 1, y + i * k / 4 + 1, 0x90FFFFFF);
            for (int r = 14; r <= 42; r += 14) for (int i = 0; i <= r; i++)
                g.fill(x + i, y + r - i, x + i + 1, y + r - i + 1, 0x90FFFFFF);
            int drop = 30 + (int) (Math.sin(t / 900.0) * 14), sx = x + w - 24; // spider on a thread
            g.fill(sx, y, sx + 1, y + drop, 0x80FFFFFF);
            g.fill(sx - 2, y + drop, sx + 3, y + drop + 5, 0xFF111111);
            for (int leg = 0; leg < 3; leg++) g.fill(sx - 6, y + drop + leg * 2, sx + 7, y + drop + leg * 2 + 1, 0xFF111111);
            Cubes.textured(g, Cubes.LANTERN, x + 18, f - 8, t / 900.0);
            Cubes.textured(g, Cubes.LANTERN, x + w - 18, f - 8, -t / 900.0);
        }
    }

    /** Snow or embers drifting over the whole screen. */
    public void flyers(GuiGraphics g, int width, int height) {
        if (this == MIDNIGHT || !State.save.decor) return;
        long t = System.currentTimeMillis();
        for (int i = 0; i < 60; i++) {
            int fx = i * 97 % Math.max(1, width) + (int) (Math.sin(t / 600.0 + i) * 6);
            int fy = (int) ((t / (22 + i % 4 * 9) + i * 53) % Math.max(1, height));
            if (this == HALLOWEEN) fy = height - fy; // embers rise
            g.fill(fx, fy, fx + 2, fy + 2, this == CHRISTMAS ? 0xB0FFFFFF : 0xB0FF8A20);
        }
    }
}
