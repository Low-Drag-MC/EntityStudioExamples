package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.Interpolation;
import com.lowdragmc.entitystudio.core.clip.Track;
import com.lowdragmc.entitystudio.core.clip.TrackPath;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.runtime.asset.ClipCodec;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** The player's own moves in the arena, as a few turned joints: what stands in for clips until there are some. */
final class PlayerClips {

    /** A joint's turns: times, and at each how far about the body's right, up and back, degrees. */
    private record Turns(String joint, float[] times, float[][] degrees) {}

    private PlayerClips() {}

    static void build() {
        float[] raise = {0f, 0.25f, 1.2f, 12f};
        clip(Parts.RAISE, 12f, false, List.of(
                new Turns("upper_arm_r", raise, new float[][] {{0, 0, 0}, {120, 0, 12}, {172, 0, 14}, {172, 0, 14}}),
                new Turns("upper_arm_l", raise, new float[][] {{0, 0, 0}, {110, 0, -18}, {160, 0, -24}, {160, 0, -24}}),
                new Turns("lower_arm_r", raise, new float[][] {{0, 0, 0}, {20, 0, 0}, {45, 0, 0}, {45, 0, 0}}),
                new Turns("lower_arm_l", raise, new float[][] {{0, 0, 0}, {20, 0, 0}, {50, 0, 0}, {50, 0, 0}}),
                new Turns("chest", raise, new float[][] {{0, 0, 0}, {-4, 0, 0}, {-14, 0, 0}, {-14, 0, 0}})));
        float[] plunge = {0f, 0.1f, 0.35f, 0.5f};
        clip(Parts.PLUNGE, 0.5f, false, List.of(
                new Turns("upper_arm_r", plunge, new float[][] {{172, 0, 14}, {50, 0, 8}, {42, 0, 8}, {0, 0, 0}}),
                new Turns("upper_arm_l", plunge, new float[][] {{160, 0, -24}, {50, 0, -14}, {42, 0, -14}, {0, 0, 0}}),
                new Turns("lower_arm_r", plunge, new float[][] {{45, 0, 0}, {10, 0, 0}, {10, 0, 0}, {0, 0, 0}}),
                new Turns("lower_arm_l", plunge, new float[][] {{50, 0, 0}, {10, 0, 0}, {10, 0, 0}, {0, 0, 0}}),
                new Turns("chest", plunge, new float[][] {{-14, 0, 0}, {22, 0, 0}, {18, 0, 0}, {0, 0, 0}})));
        float[] cling = {0f, 0.5f, 1f};
        clip(Parts.CLING, 1f, true, List.of(
                new Turns("upper_arm_r", cling, new float[][] {{150, 0, 10}, {146, 0, 10}, {150, 0, 10}}),
                new Turns("upper_arm_l", cling, new float[][] {{146, 0, -10}, {150, 0, -10}, {146, 0, -10}}),
                new Turns("lower_arm_r", cling, new float[][] {{30, 0, 0}, {34, 0, 0}, {30, 0, 0}}),
                new Turns("lower_arm_l", cling, new float[][] {{34, 0, 0}, {30, 0, 0}, {34, 0, 0}}),
                new Turns("chest", cling, new float[][] {{12, 0, 0}, {14, 0, 0}, {12, 0, 0}})));
        float[] roll = {0f, 0.14f, 0.28f, 0.42f, 0.55f};
        clip(Parts.ROLL, 0.55f, false, List.of(
                new Turns("hips", roll, new float[][] {{0, 0, 0}, {-90, 0, 0}, {-180, 0, 0}, {-270, 0, 0}, {-360, 0, 0}}),
                new Turns("chest", roll, new float[][] {{0, 0, 0}, {-40, 0, 0}, {-45, 0, 0}, {-35, 0, 0}, {0, 0, 0}}),
                new Turns("upper_leg_r", roll, new float[][] {{0, 0, 0}, {95, 0, 0}, {105, 0, 0}, {80, 0, 0}, {0, 0, 0}}),
                new Turns("upper_leg_l", roll, new float[][] {{0, 0, 0}, {95, 0, 0}, {105, 0, 0}, {80, 0, 0}, {0, 0, 0}}),
                new Turns("lower_leg_r", roll, new float[][] {{0, 0, 0}, {-95, 0, 0}, {-105, 0, 0}, {-80, 0, 0}, {0, 0, 0}}),
                new Turns("lower_leg_l", roll, new float[][] {{0, 0, 0}, {-95, 0, 0}, {-105, 0, 0}, {-80, 0, 0}, {0, 0, 0}}),
                new Turns("upper_arm_r", roll, new float[][] {{0, 0, 0}, {70, 0, 0}, {60, 0, 0}, {50, 0, 0}, {0, 0, 0}}),
                new Turns("upper_arm_l", roll, new float[][] {{0, 0, 0}, {70, 0, 0}, {60, 0, 0}, {50, 0, 0}, {0, 0, 0}})));
    }

    private static void clip(String name, float length, boolean loops, List<Turns> all) {
        Skeleton skeleton = PlayerModelAssets.INSTANCE.skeleton();
        List<Track> tracks = new ArrayList<>();
        for (Turns turns : all) {
            int joint = skeleton.indexOf(turns.joint);
            if (joint < 0) {
                throw new IllegalStateException("the player has no joint " + turns.joint);
            }
            int parent = skeleton.joint(joint).parent();
            Quaternionf under = parent < 0 ? new Quaternionf() : turned(skeleton, parent);
            Quaternionf rest = turned(skeleton, joint);
            float[] values = new float[4 * turns.times.length];
            for (int i = 0; i < turns.times.length; i++) {
                float[] by = turns.degrees[i];
                Quaternionf turn = new Quaternionf()
                        .rotationXYZ(rad(by[0]), rad(by[1]), rad(by[2]))
                        .mul(rest)
                        .premul(new Quaternionf(under).conjugate());
                values[4 * i] = turn.x;
                values[4 * i + 1] = turn.y;
                values[4 * i + 2] = turn.z;
                values[4 * i + 3] = turn.w;
            }
            tracks.add(new Track(turns.joint, TrackPath.ROTATION, Interpolation.LINEAR, turns.times, values));
        }
        Clip clip = new Clip(name, length, loops, tracks.toArray(Track[]::new), Clip.NO_NOTIFIES, null)
                .withSkeletonRef(PlayerModelAssets.SKELETON);
        Files.write("anim/" + name + ".es_animation.nbt", ClipResource.INSTANCE.getName(), ClipCodec.write(clip));
    }

    private static Quaternionf turned(Skeleton skeleton, int joint) {
        return skeleton.bindComponentTransform(joint, new Matrix4f(), new Matrix4f())
                .getUnnormalizedRotation(new Quaternionf())
                .normalize();
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }
}
