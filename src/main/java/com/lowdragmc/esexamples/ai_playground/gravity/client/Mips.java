package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/**
 * One of the example's pictures with smaller copies of it for when it is seen from afar, which Minecraft makes for blocks
 * only. It is read beside the game, and shows one grey pixel until it is there.
 */
final class Mips extends AbstractTexture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<String> ROOM = List.of(
            "tile_floor", "tile_ceiling", "tile_north", "tile_south", "tile_west", "tile_east",
            "lacquer", "panel", "pine", "pine_normal", "pine_orm", "stencils");
    private static final List<String> MODELS = List.of("props", "guns", "vase", "teapot", "urn");
    private static final List<String> MAPS = List.of("", "_normal", "_orm", "_glow");

    private static boolean read;

    private final ResourceLocation id;
    /** Counts the times it was asked for: an answer to an earlier one comes too late. */
    private int asked;

    private Mips(ResourceLocation id) {
        this.id = id;
    }

    /** Has all of them read, the first time a room is seen. */
    static void readAll() {
        if (read) {
            return;
        }
        read = true;
        ROOM.forEach(name -> read("room/" + name));
        for (String model : MODELS) {
            MAPS.forEach(map -> read(model + "/" + model + map));
        }
        read("urn/urn_cracks");
    }

    private static void read(String path) {
        ResourceLocation id = GravityExample.id("textures/" + path + ".png");
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        textures.register(id, new Mips(id));
    }

    @Override
    public void load(ResourceManager resources) {
        int now = ++asked;
        TextureUtil.prepareImage(getId(), 1, 1);
        try (NativeImage grey = new NativeImage(1, 1, false)) {
            grey.setPixelRGBA(0, 0, 0xFF808080);
            grey.upload(0, 0, 0, false);
        }
        Util.ioPool().execute(() -> {
            try (InputStream in = resources.open(id)) {
                NativeImage image = NativeImage.read(NativeImage.Format.RGBA, in);
                RenderSystem.recordRenderCall(() -> {
                    try (image) {
                        if (now == asked) {
                            show(image);
                        }
                    }
                });
            } catch (IOException e) {
                LOGGER.error("could not read {}", id, e);
            }
        });
    }

    private void show(NativeImage image) {
        int levels = 31 - Integer.numberOfLeadingZeros(Math.max(image.getWidth(), image.getHeight()));
        TextureUtil.prepareImage(getId(), levels, image.getWidth(), image.getHeight());
        image.upload(0, 0, 0, false);
        bind();
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, -0.25f);
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
    }
}
