package dev.donuthost;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import java.util.*;

/** Tiny software 3D: spinning block models. A box is {x, y, z, width, height, depth, colour}; y points up. */
class Cubes {
    private record Face(float[] xs, float[] ys, float depth, int color) {}
    private static final int[][] SIDES = {{4, 5, 6, 7}, {1, 0, 3, 2}, {5, 1, 2, 6}, {0, 4, 7, 3}, {7, 6, 2, 3}};
    private static final float[] LIGHT = {1f, .6f, .8f, .72f, 1.12f};

    static void draw(GuiGraphics g, int[][] boxes, int sx, int sy, double yaw) {
        List<Face> faces = new ArrayList<>();
        for (int[] b : boxes) {
            float[] px = new float[8], py = new float[8], pz = new float[8];
            for (int i = 0; i < 8; i++) {
                double x = b[0] + ((i & 3) == 1 || (i & 3) == 2 ? b[3] : -b[3]) / 2.0;
                double y = b[1] + ((i & 3) >= 2 ? b[4] : -b[4]) / 2.0;
                double z = b[2] + (i >= 4 ? b[5] : -b[5]) / 2.0;
                pz[i] = (float) (-x * Math.sin(yaw) + z * Math.cos(yaw));
                px[i] = (float) (x * Math.cos(yaw) + z * Math.sin(yaw)) * 2;
                py[i] = (float) (-y + pz[i] * 0.35) * 2;
            }
            for (int s = 0; s < 5; s++) {
                float[] xs = new float[4], ys = new float[4];
                float depth = 0;
                for (int k = 0; k < 4; k++) {
                    int i = SIDES[s][k];
                    xs[k] = px[i]; ys[k] = py[i]; depth += pz[i] / 4;
                }
                float turn = (xs[1] - xs[0]) * (ys[2] - ys[0]) - (ys[1] - ys[0]) * (xs[2] - xs[0]);
                if (turn >= 0) continue; // facing away
                int c = b[6];
                int shaded = Math.min(255, (int) ((c >> 16 & 255) * LIGHT[s])) << 16
                        | Math.min(255, (int) ((c >> 8 & 255) * LIGHT[s])) << 8
                        | Math.min(255, (int) ((c & 255) * LIGHT[s]));
                faces.add(new Face(xs, ys, depth, 0xFF000000 | shaded));
            }
        }
        faces.sort(Comparator.comparingDouble(Face::depth));
        g.pose().pushMatrix();
        g.pose().translate((float) sx, (float) sy);
        g.pose().scale(0.5f, 0.5f);
        for (Face f : faces) {
            float top = Math.min(Math.min(f.ys[0], f.ys[1]), Math.min(f.ys[2], f.ys[3]));
            float bottom = Math.max(Math.max(f.ys[0], f.ys[1]), Math.max(f.ys[2], f.ys[3]));
            for (int row = (int) Math.floor(top); row < bottom; row++) {
                float y = row + .5f, lo = 1e9f, hi = -1e9f;
                for (int k = 0; k < 4; k++) {
                    float y1 = f.ys[k], y2 = f.ys[(k + 1) % 4];
                    if ((y1 <= y) == (y2 <= y)) continue;
                    float x = f.xs[k] + (y - y1) / (y2 - y1) * (f.xs[(k + 1) % 4] - f.xs[k]);
                    lo = Math.min(lo, x); hi = Math.max(hi, x);
                }
                if (hi > lo) g.fill(Math.round(lo), row, Math.round(hi), row + 1, f.color);
            }
        }
        g.pose().popMatrix();
    }

    // Textured models: {x, y, z, width, height, depth, block}. 0 snow, 1 carved pumpkin, 2 jack o'lantern, 3 log
    static final int[][] LANTERN = {{0, 10, 0, 20, 20, 20, 2}};
    // The vanilla snow golem at 1.5x: 10 head, 11 middle, 12 bottom. 9 is a solid stick: {x1, y1, x2, y2, thickness, 0, 9}
    static final int[][] SNOWMAN = {{0, 9, 0, 18, 18, 18, 12}, {0, 25, 0, 15, 15, 15, 11}, {0, 39, 0, 12, 12, 12, 10}};

    /** A walking zombie. 5 head, 6 body, 7 arm, 8 leg, all cut from the zombie skin. */
    static int[][] zombie(long time) {
        int step = (int) Math.round(Math.sin(time / 180.0) * 3);
        return new int[][]{{-2, 6, step, 4, 12, 4, 8}, {2, 6, -step, 4, 12, 4, 8}, {0, 18, 0, 8, 12, 4, 6},
                {0, 28, 0, 8, 8, 8, 5}, {-6, 22, 4, 4, 4, 12, 7}, {6, 22, 4, 4, 4, 12, 7}};
    }

    private record Quad(Matrix3x2f place, float depth, String texture, int[] cut, int tint) {}

    private static void arm(GuiGraphics g, String name, float x, float y) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.1773f, 0.1773f); // one picture pixel in menu units
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("donuthost", "textures/gui/" + name + ".png"),
                0, 0, 0f, 0f, 44, 98, 176, 392, 176, 392);
        g.pose().popMatrix();
    }

    /** Draws boxes with the game's own block textures. Each visible face is one skewed square. */
    static double headYaw = -0.7; // the snowman looks at the mouse

    static void textured(GuiGraphics g, int[][] boxes, int sx, int sy, double yaw) {
        List<Quad> quads = new ArrayList<>();
        float tilt = boxes == SNOWMAN ? 0.55f : 0.35f;
        for (int[] b : boxes) {
            double face = boxes == SNOWMAN && b[6] == 10 ? headYaw : yaw;
            float[] px = new float[8], py = new float[8], pz = new float[8];
            for (int i = 0; i < 8; i++) {
                double x = b[0] + ((i & 3) == 1 || (i & 3) == 2 ? b[3] : -b[3]) / 2.0;
                double y = b[1] + ((i & 3) >= 2 ? b[4] : -b[4]) / 2.0;
                double z = b[2] + (i >= 4 ? b[5] : -b[5]) / 2.0;
                if (b[6] == 9) { // bottom corners at the hand, top corners at the shoulder
                    boolean upper = (i & 3) >= 2;
                    double dx = ((i & 3) == 1 || (i & 3) == 2 ? b[4] : -b[4]) / 2.0;
                    double dz = (i >= 4 ? b[4] : -b[4]) / 2.0;
                    double twist = 0.75; // turns the stick so two of its sides show
                    x = (upper ? b[0] : b[2]) + dx * Math.cos(twist) - dz * Math.sin(twist);
                    y = upper ? b[1] : b[3];
                    z = dx * Math.sin(twist) + dz * Math.cos(twist);
                }
                pz[i] = (float) (-x * Math.sin(face) + z * Math.cos(face));
                px[i] = sx + (float) (x * Math.cos(face) + z * Math.sin(face));
                py[i] = sy + (float) (-y + pz[i] * tilt);
            }
            for (int s = 0; s < 5; s++) {
                int[] v = SIDES[s];
                float ax = px[v[2]] - px[v[3]], ay = py[v[2]] - py[v[3]]; // texture's top edge
                float bx = px[v[0]] - px[v[3]], by = py[v[0]] - py[v[3]]; // texture's left edge
                if (ax * by - ay * bx <= 0.01f) continue; // facing away
                String texture;
                int[] cut = {0, 0, 16, 16, 16}; // u, v, width, height, texture size
                if (b[6] >= 10) { // snow faces cut from a reference picture, lighting included
                    String part = b[6] == 10 ? "head" : b[6] == 11 ? "mid" : "low";
                    int size = b[6] == 10 ? 64 : b[6] == 11 ? 80 : 96;
                    texture = "donuthost:textures/gui/snow_" + part + (s == 0 ? "_front" : s == 4 ? "_top" : "_side") + ".png";
                    cut = new int[]{0, 0, size, size, size};
                } else if (b[6] == 9) { // stick wood cut from a reference picture
                    texture = "donuthost:textures/gui/arm_front.png";
                    cut = new int[]{0, 0, 96, 96, 96};
                } else if (b[6] >= 5) {
                    texture = "entity/zombie/zombie";
                    // skin origin and box size: width, height, depth
                    int[] k = switch (b[6]) {
                        case 5 -> new int[]{0, 0, 8, 8, 8};
                        case 6 -> new int[]{16, 16, 8, 12, 4};
                        case 7 -> new int[]{40, 16, 4, 12, 4};
                        default -> new int[]{0, 16, 4, 12, 4};
                    };
                    int u = k[0], w = k[2], h = k[3], d = k[4], v0 = k[1] + d;
                    cut = switch (s) { // front, back, right, left, top
                        case 0 -> new int[]{u + d, v0, w, h, 64};
                        case 1 -> new int[]{u + 2 * d + w, v0, w, h, 64};
                        case 2 -> new int[]{u + d + w, v0, d, h, 64};
                        case 3 -> new int[]{u, v0, d, h, 64};
                        default -> new int[]{u + d, k[1], w, d, 64};
                    };
                    if (b[6] == 7) { // the arm points forward, so the hand is at the front
                        if (s == 0) cut = new int[]{u + d + w, k[1], w, d, 64};
                        else if (s == 4) cut = new int[]{u + d, v0, w, h, 64};
                        else if (s != 1) cut = new int[]{u, v0, d, h, 64};
                    }
                } else {
                    texture = "block/" + switch (b[6]) {
                        case 0 -> "snow";
                        case 3 -> "oak_log";
                        case 4 -> "coal_block";
                        default -> s == 4 ? "pumpkin_top" : s != 0 ? "pumpkin_side" : "jack_o_lantern";
                    };
                }
                Matrix3x2f place = new Matrix3x2f(ax / 16, ay / 16, bx / 16, by / 16, px[v[3]], py[v[3]]);
                if (b[6] == 7 && (s == 2 || s == 3)) // turn the arm's side texture a quarter
                    place = new Matrix3x2f(-bx / 16, -by / 16, ax / 16, ay / 16, px[v[0]], py[v[0]]);
                int light = Math.min(255, (int) (LIGHT[s] * (boxes == SNOWMAN ? 210 : 235)));
                if (b[6] >= 9) light = 255;
                if (b[6] == 9 && s != 0) light = s == 4 ? 255 : 145; // shaded side so the arm reads as solid // already shaded
                // The face and buttons sit on the snow, so draw them after it.
                float depth = (pz[v[0]] + pz[v[2]]) / 2 + (b[6] == 4 ? 8 : 0);
                if (boxes == SNOWMAN) // stacked blocks draw bottom to top, with one arm behind and one in front
                    depth += b[6] == 9 ? (-b[0] * Math.sin(yaw) > 0 ? 1000 : -1000) : (12 - b[6]) * 100;
                quads.add(new Quad(place, depth, texture, cut, 0xFF000000 | light << 16 | light << 8 | light));
            }
        }
        // Arms are cut from a reference picture and placed where they are in it. The far one goes first.
        float sway = (float) (yaw + 0.7) * 6;
        if (boxes == SNOWMAN) arm(g, "arm_left", sx - 13.4f + sway, sy - 36.5f);
        quads.sort(Comparator.comparingDouble(Quad::depth));
        for (Quad q : quads) {
            g.pose().pushMatrix();
            g.pose().mul(q.place);
            g.blit(RenderPipelines.GUI_TEXTURED, Identifier.parse(q.texture.startsWith("donuthost:") ? q.texture : "textures/" + q.texture + ".png"),
                    0, 0, q.cut[0], q.cut[1], 16, 16, q.cut[2], q.cut[3], q.cut[4], q.cut[4], q.tint);
            g.pose().popMatrix();
        }
        if (boxes == SNOWMAN) arm(g, "arm_right", sx + 5.6f + sway, sy - 25.2f);
    }

    static final int[][] TURKEY = {{0, 9, 0, 14, 12, 14, 0x7A4A24}, {0, 14, -9, 24, 18, 2, 0xC8702A},
            {0, 19, 7, 7, 7, 7, 0x96603A}, {0, 18, 12, 3, 2, 3, 0xF2C230}, {0, 15, 11, 2, 4, 2, 0xC0392B},
            {-4, 1, 0, 2, 4, 2, 0xF2C230}, {4, 1, 0, 2, 4, 2, 0xF2C230}};
    static final int[][] BUNNY = {{0, 6, -2, 12, 12, 14, 0xF0ECE8}, {0, 17, 3, 10, 10, 9, 0xF6F2EE},
            {-3, 27, 2, 3, 11, 2, 0xF4B0C8}, {3, 27, 2, 3, 11, 2, 0xF4B0C8}, {-2, 19, 8, 2, 2, 1, 0x222222},
            {2, 19, 8, 2, 2, 1, 0x222222}, {0, 16, 8, 2, 2, 1, 0xF07AA0}, {0, 6, -10, 5, 5, 4, 0xFFFFFF}};
}
