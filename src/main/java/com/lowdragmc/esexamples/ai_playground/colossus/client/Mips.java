package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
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
import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL;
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
    private static final List<String> STUFFS = List.of("stone", "wood", "rope", "red", "bronze", "steel", "meadow", "earth");
    private static final List<String> SINGLE = List.of("paper", "charm", "fur", "clouds");
    /** Many small pictures in one: small copies of these would run into each other. */
    private static final List<String> SHEETS = List.of("leaves", "twigs", "blossom");

    private static boolean read;

    private final ResourceLocation id;
    private final int most;
    /** Counts the times it was asked for: an answer to an earlier one comes too late. */
    private int asked;

    private Mips(ResourceLocation id, int most) {
        this.id = id;
        this.most = most;
    }

    /** Has all of them read, the first time a valley is seen. */
    static void readAll() {
        if (read) {
            return;
        }
        read = true;
        for (String stuff : STUFFS) {
            read(stuff, 31);
            read(stuff + "_relief", 31);
        }
        SINGLE.forEach(name -> read(name, 31));
        SHEETS.forEach(name -> read(name, 4));
    }

    private static void read(String name, int levels) {
        ResourceLocation id = ColossusExample.id("textures/world/" + name + ".png");
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        textures.register(id, new Mips(id, levels));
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
        int levels = Math.min(most, 31 - Integer.numberOfLeadingZeros(Math.max(image.getWidth(), image.getHeight())));
        TextureUtil.prepareImage(getId(), levels, image.getWidth(), image.getHeight());
        image.upload(0, 0, 0, false);
        bind();
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, -0.25f);
        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) {
            // the ground is mostly seen from the side
            float sharpest = GL11.glGetFloat(EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT);
            GL11.glTexParameterf(
                    GL11.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, Math.min(8f, sharpest));
        }
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
    }
}
