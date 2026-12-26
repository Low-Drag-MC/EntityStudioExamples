package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.entitystudio.client.prefab.ComponentIcons;
import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawExample;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages.Action;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.PrizeComponent;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * What a guest does with the keys while they walk about the arcade: the using key steps up to the machine, takes a prize,
 * puts it on the shelf or into the change machine, and hugs it; the attacking key throws it.
 */
public final class ClawClient {

    private static final double KNOWN = 14;

    enum Kind {
        MACHINE,
        PRIZE,
        SHELF,
        CHANGER,
        /** Nothing one looks at, but there is something in one's arms. */
        ARMS
    }

    /** What the using key is for now. */
    record Aim(@Nullable ClawStage stage, Kind kind, @Nullable PrizeStage prize) {}

    /** The using key does one thing for each time it goes down. */
    private static boolean pressed;

    private ClawClient() {}

    public static void init(IEventBus modBus) {
        ClawComponent.views = ClawStage::new;
        PrizeComponent.views = PrizeStage::new;
        // after common setup, which registered the types the icons are for
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> {
            ComponentIcons.register(ClawExample.arcade(), Parts.picture("coin"));
            ComponentIcons.register(ClawExample.prize(), Parts.picture("toy_owl"));
            UIProviders.register(ClawRoom.HUD, ClawHud::build);
            UIProviders.register(ClawRoom.SIGN, Ticker::build);
        }));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, ClawClient::onKey);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> pressed &= Minecraft.getInstance().options.keyUse.isDown());
        // the arcade has a music of its own
        NeoForge.EVENT_BUS.addListener(SelectMusicEvent.class, event -> {
            if (nearest() != null) {
                event.overrideMusic(null);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderLivingEvent.Pre.class, event -> {
            if (isHidden(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderNameTagEvent.class, event -> {
            if (isHidden(event.getEntity())) {
                event.setCanRender(TriState.FALSE);
            }
        });
    }

    /** The camera at the machine stands where players do: it sees neither its own body nor those before the glass. */
    static boolean isHidden(Entity body) {
        return ClawStage.ALL.stream().map(ClawStage::camera).anyMatch(camera -> camera.isSeen()
                && (body == Minecraft.getInstance().player || body instanceof Player && camera.isBlockedBy(body.position())));
    }

    /** The arcade this player is in; null when there is none near. */
    @Nullable
    static ClawStage nearest() {
        LocalPlayer player = Minecraft.getInstance().player;
        ClawStage best = null;
        double least = KNOWN;
        for (ClawStage stage : ClawStage.ALL) {
            double far = player == null ? KNOWN : stage.place().origin().distanceTo(player.position());
            if (far < least) {
                least = far;
                best = stage;
            }
        }
        return best;
    }

    @Nullable
    private static Aim aim() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null || player.isSpectator()) {
            return null;
        }
        ClawStage stage = nearest();
        Vec3 eye = player.getEyePosition(1f);
        Vec3 look = player.getViewVector(1f);
        PrizeStage mine = PrizeStage.mine();
        if (mine == null) {
            PrizeStage best = null;
            double least = 4.2;
            for (PrizeStage each : PrizeStage.ALL) {
                double far = hit(eye, look, each.at(), 0.32);
                if (each.prize().holder() < 0 && far < least) {
                    least = far;
                    best = each;
                }
            }
            if (best != null) {
                return new Aim(stage, Kind.PRIZE, best);
            }
        } else if (stage != null) {
            ToyKind kind = mine.prize().kind();
            Round round = stage.arcade().round();
            if (round.state() == Round.State.PLAYING && !round.stands(kind) && looksAt(stage, eye, look, ClawRoom.SHELF, 1.25)) {
                return new Aim(stage, Kind.SHELF, mine);
            }
            if (round.state() == Round.State.PLAYING && round.stands(kind) && looksAt(stage, eye, look, ClawRoom.CHANGER, 0.8)) {
                return new Aim(stage, Kind.CHANGER, mine);
            }
        }
        if (stage != null && stage.arcade().isNear(player, ClawRoom.DESK, ClawRoom.AT_DESK)
                && hit(eye, look, stage.place().world(new Vector3f(0f, 1.6f, 0f)), 1.3) < 5) {
            return new Aim(stage, Kind.MACHINE, mine);
        }
        return mine == null ? null : new Aim(stage, Kind.ARMS, mine);
    }

    private static boolean looksAt(ClawStage stage, Vec3 eye, Vec3 look, Vector3fc at, double round) {
        return hit(eye, look, stage.place().world(new Vector3f(at)), round) < ClawRoom.REACHES - 0.3;
    }

    /** How far along a look it comes to a ball, or infinitely far. */
    private static double hit(Vec3 eye, Vec3 look, Vec3 middle, double radius) {
        Vec3 to = middle.subtract(eye);
        double along = to.dot(look);
        double off = to.lengthSqr() - along * along;
        if (to.lengthSqr() < radius * radius) {
            return 0;
        }
        return along <= 0 || off > radius * radius ? Double.POSITIVE_INFINITY : along - Math.sqrt(radius * radius - off);
    }

    private static void onKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack()) {
            PrizeStage mine = PrizeStage.mine();
            if (mine != null) {
                event.setCanceled(true);
                event.setSwingHand(true);
                ask(mine, Action.THROW);
            }
            return;
        }
        if (!event.isUseItem()) {
            return;
        }
        Aim aim = aim();
        if (aim == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.getHand() != InteractionHand.MAIN_HAND || pressed) {
            return;
        }
        pressed = true;
        event.setSwingHand(true);
        switch (aim.kind) {
            case MACHINE -> ClawScreen.open(aim.stage);
            case PRIZE -> ask(aim.prize, Action.TAKE);
            case SHELF -> aim.stage.ask(Action.PLACE);
            case CHANGER -> aim.stage.ask(Action.SELL);
            case ARMS -> ask(aim.prize, Minecraft.getInstance().player.isShiftKeyDown() ? Action.PUT_DOWN : Action.HUG);
        }
    }

    private static void ask(PrizeStage prize, Action action) {
        PacketDistributor.sendToServer(new ClawMessages.Act(prize.prize().hostEntity().getId(), action, 0, 0f, 0f));
    }

    /** Something the keys do: a text, and what stands in it. */
    record Prompt(String key, Object... args) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Prompt(String of, Object[] with) && key.equals(of) && Arrays.equals(args, with);
        }

        @Override
        public int hashCode() {
            return 31 * key.hashCode() + Arrays.hashCode(args);
        }
    }

    /** What the keys do now, or null when nothing. */
    @Nullable
    static Prompt prompt(ClawStage stage) {
        Aim aim = aim();
        if (aim == null) {
            return null;
        }
        Parts.Key use = new Parts.Key("key.use");
        Parts.Key hit = new Parts.Key("key.attack");
        return switch (aim.kind) {
            case MACHINE -> aim.prize == null ? new Prompt("prompt.play", use) : new Prompt("prompt.play_or_throw", use, hit);
            case PRIZE -> new Prompt("prompt.take", use, Parts.name(aim.prize.prize().kind()));
            case SHELF -> new Prompt("prompt.place", use, Parts.name(aim.prize.prize().kind()));
            case CHANGER -> new Prompt("prompt.sell", use, Parts.name(aim.prize.prize().kind()), Round.DOUBLE_PAYS);
            case ARMS -> new Prompt(stage.arcade().round().stands(aim.prize.prize().kind()) ? "prompt.arms_double" : "prompt.arms", use, hit);
        };
    }
}
