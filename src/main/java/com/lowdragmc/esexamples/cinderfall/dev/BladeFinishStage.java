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
import com.lowdragmc.esexamples.cinderfall.BladeFinish;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import java.util.List;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The sequence the blade finishes the dragon with ({@link BladeFinish}): what each of the two plays
 * ({@link BladeMoveAssets}, {@link DragonMoveAssets}), and the cameras, laid out round the mark the dragon is thrown back
 * to, facing +Z to whoever strikes it.
 */
final class BladeFinishStage {

    /** The swing that killed it goes on for so long before the rest of it is played. */
    static final float STRIKER_FROM = 0.4f;

    /** What the striker's montage is bent to: whom it faces, what of it once it leaps, and where the leap ends. */
    static final String WHOLE = "finish_dragon";

    static final String NECK = "finish_neck";

    static final String LANDS = "finish_lands";

    /** Its neck as it lies there, and before that where the blade reaches it from: ahead of the dragon, up, to its right. */
    private static final Vector3f NECK_LIES = new Vector3f(4.63f, 0f, 1.08f);

    private static final Vector3f LANDS_BEFORE_IT = new Vector3f(7f, 0f, -1.2f);

    private static final float SECONDS = 11.5f;
    /** It lies still from here on, and is the death's to do with as it does. */
    private static final float DOWN = DragonMoveAssets.FINISH_LIES + 0.3f;

    // when each of the cameras after the first has the view from

    private static final float GATHERS = 2.7f;
    private static final float LEAPS = DragonMoveAssets.FINISH_CUT - 0.86f;
    private static final float CUTS = DragonMoveAssets.FINISH_CUT - 0.36f;
    private static final float REARS = DragonMoveAssets.FINISH_CUT + 0.3f;
    private static final float FALLS = DragonMoveAssets.FINISH_FALLS + 0.1f;
    private static final float BURNS = DragonMoveAssets.FINISH_LIES + 0.2f;

    private static final CameraShake CUT = CameraShake.builder()
            .duration(0.45f)
            .blend(0.01f, 0.35f)
            .frequency(22f)
            .position(0.08f, 0.08f, 0f)
            .rotation(1.6f, 1.2f, 1f)
            .build();

    private BladeFinishStage() {}

    static void build() {
        DragonMoveAssets.expect(BladeFinish.SEQUENCE, BladeAssets.write(
                "sequence/zuijin_finish_dreadmaw.es_sequence.nbt",
                SequenceResource.INSTANCE.getName(), SequenceCodec.write(finish())));
    }

    private static Sequence finish() {
        Sequence.Builder s = Sequence.builder().duration(SECONDS);
        s.role(BladeFinish.DRAGON, DragonMoves.DREADMAW.toString(), dragon -> dragon
                .standIn(0f, 0f, 0f, 0f)
                .animation("", sections -> sections.section(AnimationTrack.Section
                        .montage(BladeFinish.DRAGON_MONTAGE, 0f, SECONDS)
                        .withMix(new RootMotionMix(MoveMixMode.OVERRIDE_ALL, RootMotionTurn.MOVER_SETTING)))));
        s.role(BladeFinish.STRIKER, HeldWeapons.ZUIJIN.toString(), striker -> striker
                .standIn(0f, 0f, BladeFinish.APART, 180f)
                .animation("", sections -> sections.section(AnimationTrack.Section
                        .montage(BladeFinish.STRIKER_MONTAGE, STRIKER_FROM, SECONDS - STRIKER_FROM)
                        .withMix(new RootMotionMix(
                                MoveMixMode.OVERRIDE_EXCEPT_VERTICAL_VELOCITY, RootMotionTurn.LOCKED))
                        .withWarps(List.of(
                                byTheDragon(WHOLE, new Vector3f()),
                                byTheDragon(NECK, NECK_LIES),
                                byTheDragon(LANDS, LANDS_BEFORE_IT))))));

        // thrown back out of reach, and down
        shot(s, "reels", 0, 48f, BladeFinish.DRAGON, "Chest", 0f, new Vector3f(11.3f, 1.4f, 16f), 0f, GATHERS);
        // over the striker's shoulder, the blade coming up; beside them its head comes up off the ground
        shot(s, "gathers", 1, 42f, BladeFinish.DRAGON, "Head", 0.6f, new Vector3f(-1.6f, 1.1f, 15.7f), GATHERS, LEAPS);
        // up they come, from before its head
        shot(s, "leaps", 2, 50f, BladeFinish.STRIKER, "", 1.2f, new Vector3f(2.5f, 0.45f, 8f), LEAPS, CUTS);
        // and down into its neck, from behind them
        shot(s, "cuts", 3, 55f, BladeFinish.DRAGON, "Neck_03", 0.4f, new Vector3f(2.1f, 1f, 10.6f), CUTS, REARS);
        // its last fire
        shot(s, "rears", 4, 66f, BladeFinish.DRAGON, "Neck_01", 1.5f, new Vector3f(6.1f, 0.9f, 13.9f), REARS, FALLS);
        // from where its head comes down
        shot(s, "falls", 5, 55f, BladeFinish.DRAGON, "Head", 0f, new Vector3f(-4.5f, 0.75f, 11.3f), FALLS, BURNS);
        // the whole of it, burning away before them
        shot(s, "burns", 6, 56f, BladeFinish.DRAGON, "Chest", 0f, new Vector3f(2.6f, 4.6f, 16.5f), BURNS, SECONDS);
        s.cameraCut(shots -> shots
                .shot("reels", 0f, GATHERS).blendIn(0.35f)
                .shot("gathers", GATHERS, LEAPS)
                .shot("leaps", LEAPS, CUTS)
                .shot("cuts", CUTS, REARS)
                .shot("rears", REARS, FALLS)
                .shot("falls", FALLS, BURNS)
                .shot("burns", BURNS, SECONDS).blendOut(1.2f));

        float cut = DragonMoveAssets.FINISH_CUT;
        s.shake(shakes -> shakes.shake(cut, CUT)
                .shake(DragonMoveAssets.FINISH_REARS, DragonStage.ROAR)
                .shake(DragonMoveAssets.FINISH_LIES, DragonStage.THUD));
        s.fade(keys -> keys.color(0xFFF4E0)
                .key(cut - 0.03f, 0f)
                .key(cut, 0.85f)
                .key(cut + 0.14f, 0f));
        s.postEffect("vignette", keys -> keys.weight(0f, 0f)
                .weight(0.4f, 1f)
                .weight(SECONDS - 1.2f, 1f)
                .weight(SECONDS, 0f)
                .param("Darkness", 1.2f));
        s.light("wound_light", light -> light.transform(keys -> keys.at(0f, -1.1f, 3.2f, 5f))
                .property("light", "range", keys -> keys.key(0f, 16f))
                .property("light", "intensity", keys -> keys.key(0f, 0f)
                        .key(cut - 0.02f, 0f)
                        .key(cut + 0.04f, 16f)
                        .key(cut + 0.5f, 6f)
                        .key(DOWN, 4f)
                        .key(SECONDS, 0f))
                .color("light", "color", keys -> keys.key(0f, 0xFF8A3C)));
        s.event(DOWN, DragonMoves.DOWN_EVENT);
        return s.build();
    }

    private static AnimationTrack.Warp byTheDragon(String name, Vector3f offset) {
        return AnimationTrack.Warp.at(name, SequenceBinding.idOf(BladeFinish.DRAGON))
                .offset(OffsetDirection.TARGET_FORWARD, offset);
    }

    /** The camera {@code index} of {@link BladeFinish#CAMERAS}, going to {@code to} while it has the view. */
    private static void shot(
            Sequence.Builder s,
            String name,
            int index,
            float fieldOfView,
            String whom,
            String part,
            float height,
            Vector3f to,
            float from,
            float until) {
        Vector3fc first = BladeFinish.CAMERAS.get(index);
        DragonStage.shot(s, name, fieldOfView, whom, part, height, keys -> keys
                .at(from, first.x(), first.y(), first.z())
                .at(until, to.x, to.y, to.z));
    }
}
