package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionMix;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionTurn;
import com.lowdragmc.entitystudio.core.warp.OffsetDirection;
import com.lowdragmc.entitystudio.gui.editor.resource.SequenceResource;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.sequence.Sequence;
import com.lowdragmc.entitystudio.runtime.sequence.SequenceBinding;
import com.lowdragmc.entitystudio.runtime.sequence.SequenceCodec;
import com.lowdragmc.entitystudio.runtime.sequence.track.AnimationTrack;
import com.lowdragmc.entitystudio.runtime.sequence.track.AttachTrack;
import com.lowdragmc.entitystudio.runtime.sequence.track.FxTrack;
import com.lowdragmc.entitystudio.runtime.sequence.track.TransformTrack;
import com.lowdragmc.esexamples.cinderfall.BowFinish;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.BowSounds;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import java.util.List;
import java.util.function.Consumer;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The sequences the bow finishes the dragon with ({@link BowFinish}), one for each way it comes to the ground: laid out
 * round the mark it lies on, facing +Z to whoever shot it. Those stand anywhere: what is about them goes with them, by
 * the same axes, the dragon −Z of them.
 */
final class BowFinishStage {

    /** What the shooter's montage has them face. */
    static final String WHOLE = "finish_dragon";

    /** The shot that killed it goes on for so long before the rest of it is played. */
    static final float SHOOTER_FROM = 0.3f;

    static final float SECONDS = 11.5f;

    /** The arrow leaves the string; the gate opens; the spear shows in it, hangs, falls, and is down as the dragon dies. */
    static final float LOOSED = SHOOTER_FROM + BowFinish.LOOSES;

    private static final float DOWN_AT = DragonMoveAssets.FINISH_CUT;
    private static final float OPENS = LOOSED + 0.3f;
    private static final float SHOWS = DOWN_AT - 1.55f;
    private static final float HANGS = SHOWS + 1.2f;
    /** Into their sounds and the spear's own effect at which it is down. */
    private static final float SPEAR_HEARD_DOWN = 1.2f;

    /** It lies still from here on, and is the death's to do with as it does. */
    private static final float DOWN = DragonMoveAssets.FINISH_LIES + 0.3f;

    // when each of the cameras after the first has the view from

    private static final float DRAWS = 2.3f;
    private static final float LOOKS_UP = LOOSED - 0.12f;
    private static final float DIVES = LOOSED + 0.85f;
    private static final float STRIKES = DOWN_AT - 0.06f;
    private static final float FALLS = DragonMoveAssets.FINISH_FALLS + 0.1f;
    private static final float BURNS = DragonMoveAssets.FINISH_LIES + 0.3f;

    // over the middle of it, blocks

    private static final float MIDDLE = 3.2f;
    private static final float GATE_UP = 16f;
    /** As far as the spear sinks out of the gate before it falls. */
    private static final float SINKS_TO = 9.5f;

    private static final float SIZE = 1.45f;
    /** The arrow sent up: blocks over whoever shot it, and in the art's scale how fast. */
    private static final float ARROW_UP = 2.6f;

    private static final float ARROW_GONE = 24f;
    private static final float ARROW_FLIES = 0.42f;

    // the lights its effects are on, each in its place
    private static final String GATE = "gate";
    private static final String SPEAR = "spear";
    private static final String GROUND = "ground";
    private static final String ARROW = "arrow";

    private static final int STARLIGHT = 0x7FA8FF;

    private static final CameraShake BLOW = CameraShake.builder()
            .duration(0.9f)
            .blend(0.01f, 0.7f)
            .frequency(15f)
            .position(0.05f, 0.13f, 0.05f)
            .rotation(1.8f, 0.7f, 1.2f)
            .build();

    private static final CameraShake SHOT = CameraShake.builder()
            .duration(0.22f)
            .blend(0.01f, 0.18f)
            .frequency(20f)
            .position(0.02f, 0.05f, 0.02f)
            .rotation(0.9f, 0.3f, 0.5f)
            .build();

    private BowFinishStage() {}

    static void build() {
        for (BowFinish.Fall fall : BowFinish.Fall.values()) {
            DragonMoveAssets.expect(fall.sequence(), BladeAssets.write(
                    "sequence/" + fall.file() + ".es_sequence.nbt",
                    SequenceResource.INSTANCE.getName(), SequenceCodec.write(finish(fall))));
        }
    }

    private static Sequence finish(BowFinish.Fall fall) {
        Sequence.Builder s = Sequence.builder().duration(SECONDS);
        s.role(BowFinish.DRAGON, DragonMoves.DREADMAW.toString(), dragon -> dragon
                .standIn(0f, 0f, 0f, 0f)
                .animation("", sections -> sections.section(AnimationTrack.Section
                        .montage(fall.montage(), 0f, SECONDS)
                        .withMix(new RootMotionMix(MoveMixMode.OVERRIDE_ALL, RootMotionTurn.MOVER_SETTING)))));
        s.role(BowFinish.STRIKER, HeldWeapons.XINGQI.toString(), shooter -> shooter
                .standIn(0f, 0f, 16f, 180f)
                .animation("", sections -> sections.section(AnimationTrack.Section
                        .montage(BowFinish.STRIKER_MONTAGE, SHOOTER_FROM, SECONDS - SHOOTER_FROM)
                        .withMix(new RootMotionMix(
                                MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY, RootMotionTurn.LOCKED))
                        .withWarps(List.of(AnimationTrack.Warp.at(WHOLE, SequenceBinding.idOf(BowFinish.DRAGON))
                                .offset(OffsetDirection.TARGET_FORWARD, new Vector3f())))))
                .fx(FxTrack.Section.burst(LOOSED, BowMoves.fx("rain/loose")).at(StarBowComponent.GRIP).detached())
                .sound(LOOSED, BowSounds.RAIN_CAST));
        sky(s);
        cameras(s);

        s.shake(shakes -> shakes.shake(LOOSED, SHOT)
                .shake(DOWN_AT, BLOW)
                .shake(DragonMoveAssets.FINISH_REARS, DragonStage.ROAR)
                .shake(DragonMoveAssets.FINISH_LIES, DragonStage.THUD));
        s.fade(keys -> keys.color(0xE6EEFF)
                .key(DOWN_AT - 0.04f, 0f)
                .key(DOWN_AT, 0.9f)
                .key(DOWN_AT + 0.22f, 0f));
        s.postEffect("vignette", keys -> keys.weight(0f, 0f)
                .weight(0.4f, 1f)
                .weight(SECONDS - 1.2f, 1f)
                .weight(SECONDS, 0f)
                .param("Darkness", 1.2f));
        s.event(DOWN, DragonMoves.DOWN_EVENT);
        return s.build();
    }

    /** What comes of the arrow, as in the rain it is the last of: the same effects, larger, on lights of their own. */
    private static void sky(Sequence.Builder s) {
        light(s, ARROW, 14f, keys -> keys.at(LOOSED, 0f, ARROW_UP, 0f)
                        .at(LOOSED + ARROW_FLIES, 0f, ARROW_UP + ARROW_GONE, 0f),
                new float[][] {{LOOSED - 0.02f, 0f}, {LOOSED, 10f}, {LOOSED + ARROW_FLIES, 0f}},
                arrow -> arrow
                        .attach(AttachTrack.Section.of(0f, SECONDS, BowFinish.STRIKER).placeOnly())
                        .fx(FxTrack.Section.of(LOOSED, ARROW_FLIES, BowMoves.fx("rain/ascend"))));
        light(s, GATE, 34f, keys -> keys.at(0f, 0f, GATE_UP, MIDDLE),
                new float[][] {{OPENS, 0f}, {OPENS + 0.4f, 12f}, {DOWN_AT + 0.5f, 14f}, {DOWN_AT + 2f, 0f}},
                gate -> gate
                        .fx(FxTrack.Section.burst(OPENS, BowMoves.fx("rain/heaven")).scale(SIZE))
                        .sound(OPENS, BowSounds.RAIN_OPEN));
        light(s, SPEAR, 18f, keys -> keys.at(SHOWS, 0f, GATE_UP, MIDDLE)
                        .at(HANGS, 0f, SINKS_TO, MIDDLE)
                        .at(HANGS + (DOWN_AT - HANGS) * 0.6f, 0f, SINKS_TO * 0.7f, MIDDLE)
                        .at(DOWN_AT, 0f, 0f, MIDDLE),
                new float[][] {{SHOWS, 0f}, {HANGS, 9f}, {DOWN_AT, 22f}, {DOWN_AT + 0.35f, 0f}},
                spear -> spear
                        .fx(FxTrack.Section.of(SHOWS, DOWN_AT + 0.25f - SHOWS, BowMoves.fx("rain/judgement"))
                                .scale(SIZE)
                                .destroyedAtEnd())
                        .sound(DOWN_AT - SPEAR_HEARD_DOWN, BowSounds.RAIN_SPEAR));
        light(s, GROUND, 30f, keys -> keys.at(0f, 0f, 0.06f, MIDDLE),
                new float[][] {{DOWN_AT - 0.02f, 0f}, {DOWN_AT + 0.04f, 26f}, {DOWN_AT + 0.9f, 8f}, {DOWN, 3f}, {SECONDS, 0f}},
                ground -> ground
                        .fx(FxTrack.Section.burst(OPENS, BowMoves.fx("rain/zone")).scale(SIZE))
                        .fx(FxTrack.Section.burst(DOWN_AT, BowMoves.fx("rain/verdict")).scale(SIZE))
                        .sound(DOWN_AT, BowSounds.RAIN_VERDICT));
    }

    private static void light(
            Sequence.Builder s,
            String name,
            float range,
            Consumer<TransformTrack.Builder> way,
            float[][] intensity,
            Consumer<Sequence.BindingBuilder> more) {
        s.light(name, light -> {
            light.transform(way)
                    .property("light", "range", keys -> keys.key(0f, range))
                    .property("light", "intensity", keys -> {
                        keys.key(0f, 0f);
                        for (float[] key : intensity) {
                            keys.key(key[0], key[1]);
                        }
                    })
                    .color("light", "color", keys -> keys.key(0f, STARLIGHT));
            more.accept(light);
        });
    }

    private static void cameras(Sequence.Builder s) {
        // thrown or shot down out of the sky, and into the ground
        shot(s, "felled", 60f, BowFinish.DRAGON, "Chest", 0f, false, BowFinish.MARK_CAMERAS.get(0),
                new Vector3f(8.8f, 1.1f, 14.4f), 0f, DRAWS);
        // whoever shot it, the last arrow drawn at the sky
        shot(s, "draws", 50f, BowFinish.STRIKER, "", 0.05f, true, BowFinish.SHOOTER_CAMERAS.get(0),
                new Vector3f(-1.6f, 0.7f, -1.9f), DRAWS, LOOKS_UP);
        // and gone up over their shoulder, where the sky opens
        shot(s, "looks_up", 74f, GATE, "", -1.5f, true, BowFinish.SHOOTER_CAMERAS.get(1),
                new Vector3f(-1.1f, 0.5f, 3.8f), LOOKS_UP, DIVES);
        // down through the gate onto it, behind the spear
        shot(s, "dives", 62f, BowFinish.DRAGON, "Chest", 0f, false, new Vector3f(2.4f, GATE_UP + 9f, 7.5f),
                new Vector3f(1.9f, GATE_UP - 1.5f, 7.5f), DIVES, STRIKES);
        // struck, it goes up on its hind legs in the light
        shot(s, "struck", 66f, BowFinish.DRAGON, "Neck_01", 1.2f, false, BowFinish.MARK_CAMERAS.get(1),
                new Vector3f(-9.4f, 1.3f, 12.4f), STRIKES, FALLS);
        // from where its head comes down
        shot(s, "falls", 55f, BowFinish.DRAGON, "Head", 0f, false, BowFinish.MARK_CAMERAS.get(2),
                new Vector3f(-4.5f, 0.75f, 11.3f), FALLS, BURNS);
        // over their shoulder, burning away
        shot(s, "burns", 50f, BowFinish.DRAGON, "Chest", 0.6f, true, BowFinish.SHOOTER_CAMERAS.get(2),
                new Vector3f(1.8f, 2.4f, 4.6f), BURNS, SECONDS);
        s.cameraCut(shots -> shots
                .shot("felled", 0f, DRAWS).blendIn(0.35f)
                .shot("draws", DRAWS, LOOKS_UP)
                .shot("looks_up", LOOKS_UP, DIVES)
                .shot("dives", DIVES, STRIKES)
                .shot("struck", STRIKES, FALLS)
                .shot("falls", FALLS, BURNS)
                .shot("burns", BURNS, SECONDS).blendOut(1.2f));
    }

    /** A camera going from one place to the other while it has the view; {@code along} with whoever shot it, or laid out. */
    private static void shot(
            Sequence.Builder s,
            String name,
            float fieldOfView,
            String whom,
            String part,
            float height,
            boolean along,
            Vector3fc first,
            Vector3fc last,
            float from,
            float until) {
        DragonStage.shot(s, name, fieldOfView, whom, part, height, along
                        ? AttachTrack.Section.of(0f, SECONDS, BowFinish.STRIKER).placeOnly()
                        : null,
                keys -> keys.at(from, first.x(), first.y(), first.z()).at(until, last.x(), last.y(), last.z()));
    }
}
