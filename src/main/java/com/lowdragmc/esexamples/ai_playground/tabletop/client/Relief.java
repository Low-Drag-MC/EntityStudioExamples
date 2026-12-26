package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

/**
 * How high everything on the floor is, seen from above and drawn anew each frame: the shaders look in it for what stands
 * between a place and a light. Each model has a small picture of its own heights ({@code heights/}, made with it).
 */
final class Relief {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int FINE = NurseryLook.RELIEF_FINE;

    /** The heights of one model over a square about its middle, its front at the foot. */
    private record Stamp(int size, byte[] high) {}

    private static final Stamp NONE = new Stamp(0, new byte[0]);
    private static final Map<String, Stamp> STAMPS = new HashMap<>();

    private final Slate.Greys now;
    /** What does not move; copied before the rest is put on it. */
    private final byte[] still;
    private final byte[] drawn;
    private final Slate.Greys shades;
    private final Shade shade;
    private final byte[] shaded;
    /** Works out the shadows of what was last put down: they are seen a frame later. */
    private CompletableFuture<Void> work = CompletableFuture.completedFuture(null);

    Relief(int board) {
        now = new Slate.Greys("relief", board, Math.round(NurseryLook.COVERS_X * FINE), Math.round(NurseryLook.COVERS_Z * FINE), false, 6);
        still = new byte[now.wide * now.high];
        drawn = new byte[still.length];
        shades = new Slate.Greys("shade", board, now.wide, now.high, true, 0);
        shade = new Shade(now.wide, now.high);
        shaded = new byte[4 * drawn.length];
    }

    Slate slate() {
        return now;
    }

    Slate shades() {
        return shades;
    }

    private static Stamp stamp(String name) {
        return STAMPS.computeIfAbsent(name, n -> {
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(TabletopExample.id("heights/" + n + ".png"));
                    NativeImage image = NativeImage.read(in)) {
                int size = image.getWidth();
                byte[] high = new byte[size * size];
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        high[y * size + x] = (byte) (image.getPixelRGBA(x, y) & 255);
                    }
                }
                return new Stamp(size, high);
            } catch (IOException e) {
                LOGGER.error("no heights of {}", n, e);
                return NONE;
            }
        });
    }

    /** Puts down what stays for good. */
    void settle(String name, float x, float z, float turn) {
        put(still, name, x, z, turn, 1f, 1f, 0f);
    }

    /** What is put down after this is seen for this frame. */
    void begin() {
        work.join();
        System.arraycopy(still, 0, drawn, 0, still.length);
    }

    /**
     * @param x    from the floor's middle, as {@code z}
     * @param turn of a model that looks along -z, to the left
     * @param size how large it is, and {@code grown} how much of its height is there
     * @param lift how far it is over the floor, or under it
     */
    void put(String name, float x, float z, float turn, float size, float grown, float lift) {
        put(drawn, name, x, z, turn, size, grown, lift);
    }

    private void put(byte[] on, String name, float x, float z, float turn, float size, float grown, float lift) {
        Stamp stamp = stamp(name);
        if (stamp.size == 0 || grown <= 0f) {
            return;
        }
        float cx = (x + NurseryLook.COVERS_X / 2) * FINE - 0.5f;
        float cz = (z + NurseryLook.COVERS_Z / 2) * FINE - 0.5f;
        float half = stamp.size / 2f;
        float c = (float) Math.cos(turn);
        float s = (float) Math.sin(turn);
        float far = half * size * (Math.abs(c) + Math.abs(s));
        int x0 = Math.max(0, (int) Math.floor(cx - far));
        int x1 = Math.min(now.wide - 1, (int) Math.ceil(cx + far));
        int z0 = Math.max(0, (int) Math.floor(cz - far));
        int z1 = Math.min(now.high - 1, (int) Math.ceil(cz + far));
        float high = size * grown;
        float raised = lift * 255f / NurseryLook.HIGHEST;
        for (int j = z0; j <= z1; j++) {
            float dz = (j - cz) / size;
            for (int i = x0; i <= x1; i++) {
                float dx = (i - cx) / size;
                float u = half - 0.5f - (dx * c - dz * s);
                float v = half - 0.5f - (dx * s + dz * c);
                int a = (int) Math.floor(u);
                int b = (int) Math.floor(v);
                if (a < 0 || b < 0 || a >= stamp.size - 1 || b >= stamp.size - 1) {
                    continue;
                }
                int at = b * stamp.size + a;
                float fu = u - a;
                float fv = v - b;
                float top = (stamp.high[at] & 255) * (1 - fu) * (1 - fv) + (stamp.high[at + 1] & 255) * fu * (1 - fv)
                        + (stamp.high[at + stamp.size] & 255) * (1 - fu) * fv + (stamp.high[at + stamp.size + 1] & 255) * fu * fv;
                if (top < 1f) {
                    continue;
                }
                int is = Math.min(255, Math.round(top * high + raised));
                int cell = j * now.wide + i;
                if (is > (on[cell] & 255)) {
                    on[cell] = (byte) is;
                }
            }
        }
    }

    void write() {
        now.greys.put(0, drawn);
        now.write();
        shades.greys.put(0, shaded);
        shades.write();
        work = CompletableFuture.allOf(
                CompletableFuture.runAsync(() -> shade.lamp(drawn, shaded), Util.backgroundExecutor()),
                CompletableFuture.runAsync(() -> shade.moon(drawn, shaded), Util.backgroundExecutor()));
    }

    void gone() {
        now.gone();
        shades.gone();
    }

    /** Files may have changed. */
    static void forget() {
        STAMPS.clear();
    }
}
