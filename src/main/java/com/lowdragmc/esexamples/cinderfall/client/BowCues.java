package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.core.effects.GameplayCueEvent;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueManager;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueNotify;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.esexamples.cinderfall.BowFx;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.BowSounds;
import com.lowdragmc.esexamples.cinderfall.StarArrowComponent;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import com.lowdragmc.esexamples.cinderfall.StarEchoComponent;
import com.lowdragmc.esexamples.cinderfall.StarHuntComponent;
import com.lowdragmc.esexamples.cinderfall.StarRainComponent;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/** What the bow's cues play: an arrow leaving the string and one landing in somebody, a perfect dodge, the skills. */
final class BowCues {

    /** The bow's kick, up and back, as a full arrow leaves it; a lighter one kicks less. */
    private static final CameraShake KICK = CameraShake.builder()
            .duration(0.22f)
            .blend(0.02f, 0.16f)
            .frequency(9f)
            .position(0f, 0.02f, -0.06f)
            .rotation(-0.7f, 0.12f, 0.2f)
            .build();

    private static final float QUICK_KICK = 0.35f;

    private BowCues() {}

    static void register() {
        GameplayCueManager.register(BowMoves.LOOSE_CUE, new Loose());
        for (BowMoves.Shot shot : BowMoves.Shot.values()) {
            GameplayCueManager.register(shot.hitCue(), new Struck(shot));
        }
        GameplayCueManager.register(BowMoves.PHASE_CUE, new Phased());
        GameplayCueManager.register(BowMoves.HUNT_CUE, new Hunting());
        GameplayCueManager.register(BowMoves.CIRCLE_CUE, new Circled());
        GameplayCueManager.register(BowMoves.RAIN_CUE, new Raining());
    }

    private static Vec3 place(Vector3d at) {
        return new Vec3(at.x, at.y, at.z);
    }

    private static boolean isOwn(@Nullable Entity shooter) {
        return shooter != null && shooter == Minecraft.getInstance().player;
    }

    /** The string let go: the flash at the grip, and the arrow, on its way from this very frame. */
    private static final class Loose implements GameplayCueNotify {
        @Override
        public void preload(PreloadContext context) {
            context.prefab(BowMoves.ARROW);
            for (BowMoves.Shot shot : BowMoves.Shot.values()) {
                if (!shot.flash().isEmpty()) {
                    context.fx(shot.flash());
                }
                context.fx(shot.impact());
            }
        }

        @Override
        public void handle(ESObject target, GameplayCueEvent event, GameplayCueParameters parameters) {
            Entity shooter = target.hostEntity();
            if (event != GameplayCueEvent.EXECUTED || shooter == null) {
                return;
            }
            BowMoves.Shot shot = BowMoves.Shot.of(parameters.gameplayEffectLevel());
            Vec3 from = place(parameters.location());
            Vec3 way = place(parameters.normal());
            StarBowComponent bow = StarBowComponent.of(shooter);
            StarArrowComponent.show(shooter, from, way, parameters.rawMagnitude(), shot);
            float strength = parameters.normalizedMagnitude();
            BowFx.sound(shooter.level(), from, shot.sound(), 0.6f + 0.4f * strength);
            if (shot == BowMoves.Shot.ECHO) {
                // the echo's own: it is what flashes, not the bow
                if (bow != null) {
                    bow.echoShoots(way);
                }
                return;
            }
            if (bow != null) {
                bow.flash(shot.flash());
            }
            if (isOwn(shooter)) {
                ViewOverlays.shake(KICK, shot.isQuick() ? QUICK_KICK : strength);
            }
        }
    }

    /** A blow dodged as it landed: the echo stays where the wielder was, and their own view takes a breath. */
    private static final class Phased implements GameplayCueNotify {
        @Override
        public void preload(PreloadContext context) {
            context.prefab(BowMoves.ECHO);
        }

        @Override
        public void handle(ESObject target, GameplayCueEvent event, GameplayCueParameters parameters) {
            Entity wielder = target.hostEntity();
            if (event != GameplayCueEvent.EXECUTED || wielder == null) {
                return;
            }
            Vec3 at = place(parameters.location());
            Vector3d facing = parameters.normal();
            StarBowComponent bow = StarBowComponent.of(wielder);
            StarEchoComponent echo = StarEchoComponent.leave(
                    wielder.level(), at, (float) Math.toDegrees(Math.atan2(-facing.x, facing.z)));
            if (bow != null) {
                bow.leaves(echo, at);
            }
            BowFx.sound(wielder.level(), at, BowSounds.PERFECT_DODGE, 1f);
            if (isOwn(wielder)) {
                BowView.phased();
            }
        }
    }

    /** The hunt's arrow let go: its flash at the grip, and the arrows after whoever is hunted. */
    private static final class Hunting implements GameplayCueNotify {
        @Override
        public void preload(PreloadContext context) {
            context.prefab(BowMoves.HUNTING);
            for (String fx : new String[] {"hunt/loose", "hunt/split", "hunt/turn"}) {
                context.fx(BowMoves.fx(fx));
            }
        }

        @Override
        public void handle(ESObject target, GameplayCueEvent event, GameplayCueParameters parameters) {
            Entity shooter = target.hostEntity();
            if (event != GameplayCueEvent.EXECUTED || shooter == null) {
                return;
            }
            Vec3 from = place(parameters.location());
            List<Integer> hunted = parameters.effectContext().actorIds();
            StarBowComponent bow = StarBowComponent.of(shooter);
            if (bow != null) {
                bow.flash(BowMoves.fx("hunt/loose"));
            }
            StarHuntComponent.show(
                    shooter,
                    from,
                    place(parameters.normal()),
                    hunted.isEmpty() ? null : shooter.level().getEntity(hunted.getFirst()));
            BowFx.sound(shooter.level(), from, BowSounds.HUNT_LOOSE, 1f);
            if (isOwn(shooter)) {
                ViewOverlays.shake(KICK, 1f);
            }
        }
    }

    /** Where the rain is called down, for everybody to see, as its arrow is drawn. */
    private static final class Circled implements GameplayCueNotify {
        @Override
        public void preload(PreloadContext context) {
            context.fx(BowMoves.fx(CIRCLE));
        }

        private static final String CIRCLE = "rain/zone";

        @Override
        public void handle(ESObject target, GameplayCueEvent event, GameplayCueParameters parameters) {
            if (event == GameplayCueEvent.EXECUTED) {
                BowFx.play(
                        target.root(),
                        BowMoves.fx(CIRCLE),
                        place(parameters.location()).add(0, 0.05, 0),
                        new Quaternionf());
            }
        }
    }

    /** The rain's arrow let go, straight up; the sky opens over the circle. */
    private static final class Raining implements GameplayCueNotify {
        @Override
        public void preload(PreloadContext context) {
            context.prefab(BowMoves.RAINING);
            context.fx(BowMoves.fx("rain/loose"));
            context.fx(BowMoves.fx("rain/land"));
        }

        @Override
        public void handle(ESObject target, GameplayCueEvent event, GameplayCueParameters parameters) {
            Entity caster = target.hostEntity();
            if (event != GameplayCueEvent.EXECUTED || caster == null) {
                return;
            }
            StarBowComponent bow = StarBowComponent.of(caster);
            Vec3 tip = bow == null ? caster.getEyePosition() : bow.arrowTip();
            if (bow != null) {
                bow.flash(BowMoves.fx("rain/loose"));
            }
            StarRainComponent.show(caster, place(parameters.location()), tip);
            BowFx.sound(caster.level(), tip, BowSounds.LOOSE_PERFECT, 1f);
            if (isOwn(caster)) {
                ViewOverlays.shake(KICK, 1f);
            }
        }
    }

    /**
     * An arrow in somebody, as the server says it hurt them: its impact, turned as the arrow came, and the mark on the
     * crosshair of whoever shot it.
     */
    private record Struck(BowMoves.Shot shot) implements GameplayCueNotify {
        @Override
        public void preload(PreloadContext context) {
            context.fx(shot.impact());
        }

        @Override
        public void handle(ESObject target, GameplayCueEvent event, GameplayCueParameters parameters) {
            Entity body = target.hostEntity();
            if (event != GameplayCueEvent.EXECUTED || body == null) {
                return;
            }
            Vector3d struck = parameters.location();
            Vec3 at = struck.lengthSquared() == 0 ? body.getBoundingBox().getCenter() : place(struck);
            Entity shooter = body.level().getEntity(parameters.effectContext().instigatorId());
            Vec3 way = shot.falls()
                    ? new Vec3(0, -1, 0)
                    : shooter == null
                            ? place(parameters.normal()).scale(-1)
                            : at.subtract(shooter.getEyePosition());
            BowFx.play(target.root(), shot.impact(), at, way);
            BowFx.sound(body.level(), at, shot.isHeavy() ? BowSounds.HIT_HEAVY : BowSounds.HIT_FLESH, 1f);
            if (isOwn(shooter)) {
                Crosshair.struck(shot.isHeavy());
            }
        }
    }
}
