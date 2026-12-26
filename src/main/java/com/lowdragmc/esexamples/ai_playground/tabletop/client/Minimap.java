package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.client.simulation.GameSelection;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Goods;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Ground;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Layout;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Pile;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.slf4j.Logger;

/** The floor as a small picture, painted anew every tick: whose is what, and which part of it one looks at. */
final class Minimap {

    private static final Logger LOGGER = LogUtils.getLogger();
    static final ResourceLocation TEXTURE = TabletopExample.id("minimap");
    /** Dots along a block, and along the picture's edges: one is one of the screen's where the interface is largest. */
    private static final int DOTS = 27;
    static final int WIDE = (int) FloorPlan.WIDE * DOTS;
    static final int HIGH = (int) FloorPlan.DEEP * DOTS;
    private static final int DARK = 0x1A1412;

    private final NativeImage picture = new NativeImage(WIDE, HIGH, false);
    private final DynamicTexture texture = new DynamicTexture(picture);
    /** The floor with nothing on it. */
    private final NativeImage floor = new NativeImage(WIDE, HIGH, false);

    Minimap() {
        Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
        texture.setFilter(true, false);
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(TabletopExample.id("textures/gui/floor.png"));
                NativeImage read = NativeImage.read(NativeImage.Format.RGBA, in)) {
            read.resizeSubRectTo(0, 0, read.getWidth(), read.getHeight(), floor);
        } catch (IOException e) {
            LOGGER.error("could not read the small floor", e);
            floor.fillRect(0, 0, WIDE, HIGH, 0xFF28384A);
        }
    }

    void close() {
        // takes the texture and its picture with it
        Minecraft.getInstance().getTextureManager().release(TEXTURE);
        floor.close();
    }

    void paint(Scene scene) {
        picture.copyFrom(floor);
        for (Layout.Obstacle obstacle : FloorPlan.LAYOUT.obstacles()) {
            cells(obstacle.column(), obstacle.row(), obstacle.what().across, obstacle.what().down, 2, 0xA58F70);
        }
        Picture now = scene.picture();
        for (Picture.Heap heap : now.heaps()) {
            cells(heap.column(), heap.row(), Pile.CELLS, Pile.CELLS, 1, heap.goods() == Goods.BUTTONS ? 0x64B4F0 : 0xF4C850);
        }
        for (int i = 0; i < FloorPlan.LAYOUT.camps().size() && i < now.reels().size(); i++) {
            Layout.Spot camp = FloorPlan.LAYOUT.camps().get(i);
            int rgb = Scene.colour(now.reels().get(i).owner());
            float x = camp.column() * Ground.CELL * DOTS;
            float z = camp.row() * Ground.CELL * DOTS;
            disc(x, z, 15.5f, 11.5f, DARK);
            disc(x, z, 14.5f, 12.5f, rgb);
            disc(x, z, 6f, 0f, DARK);
            disc(x, z, 5f, 0f, rgb);
        }
        for (Picture.House house : now.houses()) {
            int rgb = Scene.colour(house.side());
            cells(house.column(), house.row(), house.type().cells, house.type().cells, 1, house.isFinished() ? rgb : dim(rgb));
        }
        for (Figurine one : scene.figurines()) {
            float r = one.type.beds > 2 ? 5.5f : 4f;
            disc(one.x() * DOTS, one.z() * DOTS, r + 1.5f, 0f, DARK);
            disc(one.x() * DOTS, one.z() * DOTS, r, 0f, scene.baton().isChosen(one.id) ? 0x7CFF88 : bright(Scene.colour(one.side())));
        }
        Scene.Notice alarm = scene.alarm();
        if (alarm != null && scene.ticks() - alarm.tick() < 80) {
            float wide = 36 - 2.4f * ((scene.ticks() - alarm.tick()) % 14);
            disc(alarm.x() * DOTS, alarm.z() * DOTS, wide, wide - 3f, 0xFF4030);
        }
        view(scene);
        texture.upload();
    }

    /** The part of the floor that is in the picture. */
    private void view(Scene scene) {
        float[][] corners = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        Vector3f[] at = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            Vec3[] ray = GameSelection.ray(corners[i][0], corners[i][1]);
            Vector3f floor = ray == null ? null : scene.place().ray(ray[0], ray[1]).floor(0f);
            if (floor == null) {
                return;
            }
            at[i] = floor.mul(DOTS);
        }
        for (int i = 0; i < 4; i++) {
            line(at[i], at[(i + 1) % 4]);
        }
    }

    private void line(Vector3f from, Vector3f to) {
        int steps = Math.min(1600, 1 + (int) Math.max(Math.abs(to.x - from.x), Math.abs(to.z - from.z)));
        for (int i = 0; i <= steps; i++) {
            float x = from.x + (to.x - from.x) * i / steps;
            float z = from.z + (to.z - from.z) * i / steps;
            for (int j = 0; j < 4; j++) {
                dot((int) Math.floor(x) + (j & 1), (int) Math.floor(z) + (j >> 1), 0xFFF3D8, 0.85f);
            }
        }
    }

    /** A disc, or a ring where {@code hole} is larger than nothing; its rim is smooth. */
    private void disc(float x, float z, float r, float hole, int rgb) {
        for (int j = (int) Math.floor(z - r - 1); j <= z + r + 1; j++) {
            for (int i = (int) Math.floor(x - r - 1); i <= x + r + 1; i++) {
                float away = (float) Math.hypot(i + 0.5f - x, j + 0.5f - z);
                float inside = Math.clamp(r + 0.5f - away, 0f, 1f);
                dot(i, j, rgb, hole > 0f ? Math.min(inside, Math.clamp(away - hole + 0.5f, 0f, 1f)) : inside);
            }
        }
    }

    /** Cells of the ground with a dark line round them, so many dots within their edges. */
    private void cells(int column, int row, int across, int down, int within, int rgb) {
        float dots = DOTS * Ground.CELL;
        int x0 = Math.round(column * dots) + within;
        int z0 = Math.round(row * dots) + within;
        int x1 = Math.round((column + across) * dots) - within;
        int z1 = Math.round((row + down) * dots) - within;
        for (int j = z0; j < z1; j++) {
            for (int i = x0; i < x1; i++) {
                int edge = Math.min(Math.min(i - x0, x1 - 1 - i), Math.min(j - z0, z1 - 1 - j));
                // a crayon is too thin for lines round it
                dot(i, j, z1 - z0 < 8 ? rgb : edge < 1 ? DARK : edge < 3 ? bright(rgb) : rgb, 1f);
            }
        }
    }

    private static int dim(int rgb) {
        return rgb >> 1 & 0x7F7F7F;
    }

    private static int bright(int rgb) {
        return (rgb >> 1 & 0x7F7F7F) + 0x7F7F7F;
    }

    /** Lays {@code part} of a colour over what is there. */
    private void dot(int x, int z, int rgb, float part) {
        if (part <= 0f || x < 0 || z < 0 || x >= WIDE || z >= HIGH) {
            return;
        }
        // the picture keeps blue first
        int was = picture.getPixelRGBA(x, z);
        int red = Math.round((was & 255) + ((rgb >> 16 & 255) - (was & 255)) * part);
        int green = Math.round((was >> 8 & 255) + ((rgb >> 8 & 255) - (was >> 8 & 255)) * part);
        int blue = Math.round((was >> 16 & 255) + ((rgb & 255) - (was >> 16 & 255)) * part);
        picture.setPixelRGBA(x, z, 0xFF000000 | blue << 16 | green << 8 | red);
    }
}
