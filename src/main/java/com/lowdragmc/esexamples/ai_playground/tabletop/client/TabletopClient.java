package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.client.prefab.ComponentIcons;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** For who stands before a board: the using key sits down at it. */
public final class TabletopClient {

    /** How far off one still sits down. */
    private static final double REACH = 12;
    /** How wide the board is beyond its floor. */
    private static final float RIM = 0.5f;
    /** What one is told while looking at a board, again after so many ticks: the line over the hotbar fades. */
    private static final int AGAIN = 30;

    private TabletopClient() {}

    public static void init(IEventBus modBus) {
        BoardComponent.views = Scene::new;
        // after common setup, which registered the type the icon is for
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> ComponentIcons.register(
                TabletopExample.board(), SpriteTexture.of(TabletopExample.NS + ":textures/gui/soldier.png"))));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, TabletopClient::onUse);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> onTick());
        // who commands hears the board's own music, and sees nothing of the level round it but the dark
        NeoForge.EVENT_BUS.addListener(SelectMusicEvent.class, event -> {
            if (Minecraft.getInstance().screen instanceof CommandScreen) {
                event.overrideMusic(null);
            }
        });
        NeoForge.EVENT_BUS.addListener(ViewportEvent.RenderFog.class, event -> {
            float dark = commands();
            if (dark > 0f) {
                float ends = Mth.lerp(dark, event.getFarPlaneDistance(), 2f);
                event.setNearPlaneDistance(Mth.lerp(dark, event.getNearPlaneDistance(), 0f));
                event.setFarPlaneDistance(ends);
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFogColor.class, event -> {
            float dark = commands();
            event.setRed(Mth.lerp(dark, event.getRed(), 0.012f));
            event.setGreen(Mth.lerp(dark, event.getGreen(), 0.014f));
            event.setBlue(Mth.lerp(dark, event.getBlue(), 0.028f));
        });
        // but what flies about over the board is not in that dark: by now the level is drawn, and next come the particles
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, event -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS && commands() > 0f) {
                RenderSystem.setShaderFogStart(Float.MAX_VALUE);
                RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
            }
        });
        // seen from above those who sit at the board would stand before it
        NeoForge.EVENT_BUS.addListener(RenderPlayerEvent.Pre.class, event -> {
            if (CommandScreen.hides(event.getEntity())) {
                event.setCanceled(true);
            }
        });
    }

    /** From a player's own eyes, 0, to who looks down at a board, 1. */
    private static float commands() {
        float most = 0f;
        for (Scene scene : Scene.ALL) {
            most = Math.max(most, scene.crane().commands());
        }
        return most;
    }

    /** The board under the crosshair. */
    @Nullable
    private static Scene aim() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null || player.isSpectator()) {
            return null;
        }
        Vec3 eye = player.getEyePosition(1f);
        Vec3 to = eye.add(player.getViewVector(1f).scale(REACH));
        double free = mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK
                ? Double.MAX_VALUE
                : mc.hitResult.getLocation().distanceTo(eye);
        for (Scene scene : Scene.ALL) {
            Place.Ray ray = scene.place().ray(eye, to);
            // from its foot up: as if the floor were as high as that
            Place.Ray raised = new Place.Ray(new Vector3f(ray.from()).add(0f, FloorPlan.TOP, 0f), ray.way());
            float at = raised.into(-RIM, -RIM, FloorPlan.WIDE + RIM, FloorPlan.DEEP + RIM, FloorPlan.TOP + 0.6f);
            // a wall of blocks may stand between
            if (at < REACH && at < free + 0.5) {
                return scene;
            }
        }
        return null;
    }

    private static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Scene scene = event.isUseItem() ? aim() : null;
        if (scene == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(event.getHand() == InteractionHand.MAIN_HAND);
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            CommandScreen.open(scene);
        }
    }

    private static void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || Scene.ALL.isEmpty() || mc.player.tickCount % AGAIN != 0) {
            return;
        }
        Scene scene = aim();
        if (scene != null) {
            String key = scene.mine() != null && scene.board().isRunning() ? "go_on" : scene.board().isRunning() ? "look_on" : "sit_down";
            mc.player.displayClientMessage(Scene.text("walk." + key, Component.keybind("key.use")), true);
        }
    }
}
