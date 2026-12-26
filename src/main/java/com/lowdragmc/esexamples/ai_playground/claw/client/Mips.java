package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.ClawExample;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/**
 * One of the example's pictures with smaller copies of it for when it is seen from afar, which Minecraft makes for blocks
 * only: without them small things flicker as they move. It is read beside the game, and shows one grey pixel until then.
 */
final class Mips extends AbstractTexture {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** A model's picture is many patches: in ever smaller copies these would run into each other. */
    private static final int PATCHES = 4;

    /** The interface is drawn for its largest size, and is smaller on most screens. */
    private static final List<String> GUI = List.of("coin", "purse", "had", "says", "under", "beat", "card", "card_broke",
            "button", "button_on", "button_down", "bar_time", "bar_tilt", "bar_spirit");

    private static boolean read;

    private final ResourceLocation id;
    private final int most;
    /** Counts the times it was asked for: an answer to an earlier one comes too late. */
    private int asked;

    private Mips(ResourceLocation id, int most) {
        this.id = id;
        this.most = most;
    }

    /** Has all of them read, the first time an arcade is seen. */
    static void readAll() {
        if (read) {
            return;
        }
        read = true;
        List<String> models = new ArrayList<>(List.of("room/works", "room/turntable"));
        ClawLook.SETS.forEach(name -> models.add("room/" + name));
        for (ToyKind kind : ToyTable.kinds()) {
            models.add("toy/" + kind.id());
            read("gui/toy_" + kind.id(), 31);
        }
        for (String model : models) {
            read(model, PATCHES);
            read(model + "_normal", PATCHES - 1);
            read(model + "_orm", PATCHES - 1);
        }
        // what goes on and on, and what is to be seen blurred
        for (String name : List.of("carpet", "wallpaper", "round_room", "round_machine")) {
            read("room/" + name, 31);
        }
        for (String name : GUI) {
            read("gui/" + name, 31);
        }
    }

    private static void read(String name, int levels) {
        ResourceLocation id = ClawExample.id("textures/" + name + ".png");
        Minecraft.getInstance().getTextureManager().register(id, new Mips(id, levels));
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
        if (!id.getPath().contains("/round_")) {
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, -0.25f);
        }
        if (id.getPath().startsWith("textures/gui/")) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        }
        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) {
            // the floor is seen from the side
            float sharpest = GL11.glGetFloat(EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT);
            GL11.glTexParameterf(
                    GL11.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, Math.min(8f, sharpest));
        }
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
    }
}
