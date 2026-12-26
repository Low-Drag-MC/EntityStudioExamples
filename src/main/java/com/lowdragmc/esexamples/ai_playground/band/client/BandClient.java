package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.entitystudio.client.prefab.ComponentIcons;
import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.esexamples.ai_playground.band.BandExample;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What the example is on a client: its views, its keys, and the snail that is asked for a show. */
public final class BandClient {

    /** From how far off the snail can be spoken to. */
    private static final float TALKS = 5f;
    /** Nearer to the stage's middle than this the game's own music is quiet. */
    private static final double QUIET = 34;

    private BandClient() {}

    public static void init(IEventBus modBus) {
        StageComponent.views = BandStage::new;
        modBus.addListener(BandKeys::register);
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> {
            UIProviders.register(StageRoom.SIGN, Sign::build);
            ComponentIcons.register(BandExample.stage(), Parts.picture("stage"));
        }));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, BandClient::onKey);
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, event -> {
            if (Minecraft.getInstance().level != null) {
                BandStage.ALL.forEach(BandStage::glows);
            }
        });
        // nobody stands between the strings and who plays on them
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderLivingEvent.Pre.class, event -> {
            LivingEntity body = event.getEntity();
            if (body instanceof Player && BandStage.ALL.stream().anyMatch(stage -> stage.hides(body))) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderNameTagEvent.class, event -> {
            if (event.getEntity() instanceof Player body && BandStage.ALL.stream().anyMatch(stage -> stage.hides(body))) {
                event.setCanRender(TriState.FALSE);
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderGuiLayerEvent.Pre.class, event -> {
            if (BandStage.ALL.stream().anyMatch(stage -> stage.camera().isSeen())) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(SelectMusicEvent.class, event -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && BandStage.ALL.stream().anyMatch(stage -> stage.place().origin().distanceTo(player.position()) < QUIET)) {
                event.overrideMusic(null);
            }
        });
    }

    /** The stage whose snail is under the crosshair, or null. */
    @Nullable
    static BandStage aimed() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null || player.isSpectator() || player.isPassenger()) {
            return null;
        }
        Vec3 look = player.getEyePosition(1f);
        for (BandStage stage : BandStage.ALL) {
            Place place = stage.place();
            Vector3f eye = place.local(look);
            Vector3f way = place.local(look.add(player.getViewVector(1f))).sub(eye);
            float free = mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK
                    ? TALKS : Math.min(TALKS, (float) mc.hitResult.getLocation().distanceTo(look) + 0.2f);
            for (Vector3f part : new Vector3f[] {StageRoom.SNAIL_MIDDLE, StageRoom.HORN}) {
                Vector3f to = new Vector3f(part).sub(eye);
                float along = to.dot(way);
                if (along > 0f && along < free && to.lengthSquared() - along * along < 0.62f * 0.62f) {
                    return stage;
                }
            }
        }
        return null;
    }

    private static void onKey(InputEvent.InteractionKeyMappingTriggered event) {
        BandStage stage = event.isUseItem() ? aimed() : null;
        if (stage != null) {
            event.setCanceled(true);
            event.setSwingHand(event.getHand() == InteractionHand.MAIN_HAND);
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                stage.talk();
            }
        }
    }
}
