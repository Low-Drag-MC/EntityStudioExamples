package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.client.camera.GravityView;
import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.client.render.iris.IrisCompat;
import com.lowdragmc.entitystudio.client.runtime.FirstPersonBody;
import com.lowdragmc.entitystudio.core.effects.EffectQuery;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.camera.CameraShakes;
import com.lowdragmc.entitystudio.runtime.fx.FirstPersonEffect;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.FirstPersonView;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Jolts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;

/** The client's half of the example's setup. */
public final class CinderfallClient {

    /** The blade's weight on a body, as this client was sent it. */
    private static final EffectQuery WEIGHT =
            new EffectQuery(null, null, null, null, null, null, HeldWeapons.ZUIJIN_WEIGHT, List.of(), null);

    /** A blow is felt in full this near, and no more from the second on; blocks. */
    private static final float FELT_WITHIN = 3f;

    private static final float FELT_UP_TO = 14f;

    private CinderfallClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterClientExtensionsEvent.class, event -> event.registerItem(
                new IClientItemExtensions() {
                    // the weapon's prefab poses the arm; a plain hold would be laid over it at half weight
                    @Override
                    public HumanoidModel.ArmPose getArmPose(
                            LivingEntity entity, InteractionHand hand, ItemStack stack) {
                        return HumanoidModel.ArmPose.EMPTY;
                    }
                },
                CinderfallItems.ZUIJIN.get(),
                CinderfallItems.XINGQI.get()));
        NeoForge.EVENT_BUS.addListener(ComputeFovModifierEvent.class, CinderfallClient::unweighted);
        Jolts.install((at, shake, scale) -> {
            Player player = Minecraft.getInstance().player;
            if (player != null && !player.isSpectator()) {
                float off = (float) player.position().distanceTo(at);
                ViewOverlays.shake(shake, scale * CameraShakes.falloff(off, FELT_WITHIN, FELT_UP_TO));
            }
        });
        FirstPersonView.install(new OwnView());
        DownedView.register();
        FighterHud.register();
        WindedSprint.register(NeoForge.EVENT_BUS);
        BladeCues.register();
        BowCues.register();
        Crosshair.register();
        SkillSlots.register();
        BowView.register();
        BossMusic.register(NeoForge.EVENT_BUS);
    }

    /**
     * The view as it would be without the blade's weight: vanilla narrows it with the movement speed, as it does for a
     * Slowness potion, and carrying the blade is not being slowed by one. Only the weight's share is taken out, so
     * anything else that changes the speed changes the view as it would.
     */
    private static void unweighted(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        float walking = player.getAbilities().getWalkingSpeed();
        if (walking == 0f || !weighted(player)) {
            return;
        }
        // vanilla's share of the speed in the view is (speed / walking + 1) / 2 (AbstractClientPlayer); the event starts
        // from the whole modifier scaled by the FOV Effects option, 1 + scale * (modifier - 1)
        float speed = (float) player.getAttributeValue(Attributes.MOVEMENT_SPEED) / walking;
        float without = speed / HeldWeapons.ZUIJIN_SPEED;
        float scale = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        event.setNewFovModifier(event.getNewFovModifier()
                + scale * event.getFovModifier() * ((without + 1f) / (speed + 1f) - 1f));
    }

    private static boolean weighted(Player player) {
        AbilitySystemComponent abilities = AbilitySystems.of(player);
        return abilities != null && !abilities.getActiveEffects(WEIGHT).isEmpty();
    }

    private static final class OwnView implements FirstPersonView.Client {
        @Override
        public boolean isLookedOutOf(Entity body) {
            return FirstPersonBody.isLookedOutOf(body);
        }

        @Override
        public boolean isDoll(Entity body) {
            Minecraft minecraft = Minecraft.getInstance();
            return body == minecraft.player && minecraft.screen instanceof EffectRenderingInventoryScreen;
        }

        @Override
        public void stands(float partialTicks, Quaternionf dest) {
            if (GravityView.frame(partialTicks, dest) == null) {
                dest.identity();
            }
        }

        @Override
        public void showEffects(ESObject under, boolean shown) {
            FirstPersonEffect how = shown ? FirstPersonEffect.WORLD : FirstPersonEffect.HIDE;
            for (PhotonFxPlayerComponent each :
                    under.getComponentsInChildren(PhotonFxPlayerComponent.class, new ArrayList<>())) {
                each.perspectiveSettings().firstPerson = how;
            }
        }

        @Override
        public float sunk(float partialTicks) {
            return DownedView.sunk(partialTicks);
        }

        @Override
        public boolean isNear(Entity body, double reach) {
            // a cutscene looks out of a stand-in
            Entity eyes = Minecraft.getInstance().getCameraEntity();
            return eyes instanceof Player
                    && FirstPersonBody.isLookedOutOf(eyes)
                    && !IrisCompat.isUsingShaderPack()
                    && eyes.distanceToSqr(body) < reach * reach;
        }
    }
}
