package dev.donuthost;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import java.util.*;

/** Streamer text on screen: any number of texts, each moved, sized and coloured on its own. */
public class Labels extends Screen {
    public static class Label {
        String text = "New text", colors = "#FF5555 #FFAA00";
        float x = .35f, y = .3f, size = 2;
        int style, font;
        boolean bold;
    }

    private static final String[] STYLES = {"Solid", "Per letter", "Gradient", "Rainbow", "Rolling /"};
    private static final String[] FONTS = {"default", "uniform", "alt", "illageralt"};
    private static final int[] RAINBOW = {0xFF4040, 0xFFA020, 0xFFE040, 0x40E060, 0x40A0FF, 0xB060FF};
    private static int chosen;
    private final Screen back;
    private boolean dragging;
    private double grabX, grabY;

    Labels(Screen back) { super(Component.literal("Streamer text")); this.back = back; }

    private static int[] hex(String s) {
        int[] found = java.util.regex.Pattern.compile("[0-9a-fA-F]{6}").matcher(s).results()
                .mapToInt(m -> Integer.parseInt(m.group(), 16)).toArray();
        return found.length == 0 ? new int[]{0xFFFFFF} : found;
    }

    private static int mix(int[] c, double t, boolean loop) {
        double at = loop ? (t - Math.floor(t)) * c.length : Math.max(0, Math.min(1, t)) * (c.length - 1);
        int a = c[(int) at % c.length], b = c[((int) at + 1) % c.length], out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8)
            out |= (int) ((a >> shift & 255) + ((b >> shift & 255) - (a >> shift & 255)) * (at - (int) at)) << shift;
        return out;
    }

    private static Component styled(Label l, String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withBold(l.bold)
                .withFont(new FontDescription.Resource(Identifier.withDefaultNamespace(FONTS[l.font % 4]))));
    }

    static void draw(GuiGraphics g, Label l, int w, int h) {
        var font = Minecraft.getInstance().font;
        int[] colors = hex(l.colors);
        int total = Math.max(1, font.width(styled(l, l.text))), x = 0;
        double time = System.currentTimeMillis() / 2000.0;
        g.pose().pushMatrix();
        g.pose().translate(l.x * w, l.y * h);
        g.pose().scale(l.size, l.size);
        for (int i = 0; i < l.text.length(); i++) {
            Component c = styled(l, l.text.substring(i, i + 1));
            int cw = font.width(c);
            if (l.style == 4) {
                // Each row is shifted one pixel from the next, so the colour bands lean like a /
                for (int row = 0; row < 9; row++) {
                    g.enableScissor(x, row, x + cw, row + 1);
                    g.drawString(font, c, x, 0, mix(colors, (x + row) / 40.0 - time, true));
                    g.disableScissor();
                }
            } else {
                int color = l.style == 1 ? 0xFF000000 | colors[i % colors.length]
                        : l.style == 2 ? mix(colors, x / (double) total, false)
                        : l.style == 3 ? mix(RAINBOW, x / 80.0 - time, true) : 0xFF000000 | colors[0];
                g.drawString(font, c, x, 0, color);
            }
            x += cw;
        }
        g.pose().popMatrix();
    }

    private Label current() {
        List<Label> all = State.save.texts;
        return all.isEmpty() ? null : all.get(Math.floorMod(chosen, all.size()));
    }

    private void button(String name, int x, int y, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(name), b -> {
            action.run(); State.store(); rebuildWidgets();
        }).bounds(x, y, 74, 18).build());
    }

    @Override
    protected void init() {
        int x = width / 2 - 190, y = height - 48;
        button("Make new text", x, y + 22, () -> { State.save.texts.add(new Label()); chosen = State.save.texts.size() - 1; });
        button("Done", x + 306, y + 22, () -> minecraft.setScreen(back));
        Label l = current();
        if (l == null) return;
        EditBox text = new EditBox(font, x, y, 180, 18, Component.empty());
        text.setMaxLength(80);
        text.setValue(l.text);
        text.setResponder(v -> l.text = v);
        addRenderableWidget(text);
        EditBox colors = new EditBox(font, x + 184, y, 196, 18, Component.empty());
        colors.setMaxLength(80);
        colors.setValue(l.colors); // paste hex codes here, separated by spaces
        colors.setResponder(v -> l.colors = v);
        addRenderableWidget(colors);
        button(STYLES[l.style % 5], x, y - 22, () -> l.style = (l.style + 1) % 5);
        button("Bold: " + (l.bold ? "On" : "Off"), x + 76, y - 22, () -> l.bold = !l.bold);
        button("Font: " + FONTS[l.font % 4], x + 152, y - 22, () -> l.font = (l.font + 1) % 4);
        button("Smaller", x + 228, y - 22, () -> l.size = Math.max(1, l.size - .25f));
        button("Bigger", x + 304, y - 22, () -> l.size = Math.min(8, l.size + .25f));
        button("Delete", x + 76, y + 22, () -> State.save.texts.remove(l));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        for (int i = State.save.texts.size() - 1; i >= 0; i--) {
            Label l = State.save.texts.get(i);
            double dx = event.x() - l.x * width, dy = event.y() - l.y * height;
            if (dx >= 0 && dy >= 0 && dx < font.width(styled(l, l.text)) * l.size && dy < 9 * l.size) {
                chosen = i; dragging = true; grabX = dx; grabY = dy;
                rebuildWidgets();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double moveX, double moveY) {
        if (!dragging) return super.mouseDragged(event, moveX, moveY);
        Label l = current();
        l.x = (float) ((event.x() - grabX) / width);
        l.y = (float) ((event.y() - grabY) / height);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        State.store();
        return super.mouseReleased(event);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        for (Label l : State.save.texts) draw(g, l, width, height);
        g.drawString(font, "Drag a text to move it. Hex codes go in the right-hand box.", 8, 8, 0xFFFFFFFF);
    }

    @Override
    public void onClose() { State.store(); minecraft.setScreen(back); }

    @Override
    public boolean isPauseScreen() { return false; }
}
