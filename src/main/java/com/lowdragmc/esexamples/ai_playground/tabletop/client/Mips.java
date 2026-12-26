package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Goods;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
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
    private static final List<String> GUI = List.of("panel_own", "panel_middle", "panel_map", "panel_selection", "panel_card", "panel_menu",
            "panel_result", "card", "card_hover", "card_on", "card_small", "card_small_hover", "card_empty", "card_portrait", "card_mode",
            "card_mode_hover", "card_mode_on", "ribbon", "ribbon_lost", "poster", "sign_attack", "sign_move", "sign_stop", "sign_hold", "sign_gather",
            "sign_build", "sign_raze", "sign_rally", "sign_beds", "sign_idle", "sign_look");

    private static boolean read;

    private final ResourceLocation id;
    private final int most;
    /** Counts the times it was asked for: an answer to an earlier one comes too late. */
    private int asked;

    private Mips(ResourceLocation id, int most) {
        this.id = id;
        this.most = most;
    }

    /** Has all of them read, the first time a board is seen. */
    static void readAll() {
        if (read) {
            return;
        }
        read = true;
        Set<String> models = new LinkedHashSet<>();
        PropLook.all().forEach(name -> models.add("thing/" + name));
        NurseryLook.models().stream().filter(name -> !name.equals("floorboards")).forEach(name -> models.add("thing/" + name));
        for (UnitType type : UnitType.values()) {
            models.add("unit/" + UnitLook.of(type).name());
        }
        models.add("unit/cat");
        for (String model : models) {
            read(model, PATCHES);
            read(model + "_normal", PATCHES);
            read(model + "_orm", PATCHES - 1);
        }
        read("thing/grain", 31);
        read("thing/chalk", 31);
        for (String name : GUI) {
            read("gui/" + name, 31);
        }
        for (UnitType type : UnitType.values()) {
            read("gui/" + type.name().toLowerCase(Locale.ROOT), 31);
        }
        for (Side side : Side.values()) {
            for (BuildingType type : BuildingType.values()) {
                read("gui/" + PropLook.of(side, type), 31);
            }
        }
        for (Goods goods : Goods.values()) {
            read("gui/" + PropLook.of(goods), 31);
        }
    }

    private static void read(String name, int levels) {
        ResourceLocation id = TabletopExample.id("textures/" + name + ".png");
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
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, -0.25f);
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
