package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.core.clip.BlendSpace;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.ClipBinding;
import com.lowdragmc.entitystudio.core.clip.Interpolation;
import com.lowdragmc.entitystudio.core.clip.SampleCursors;
import com.lowdragmc.entitystudio.core.clip.Track;
import com.lowdragmc.entitystudio.core.clip.TrackPath;
import com.lowdragmc.entitystudio.core.skeleton.LocalPose;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.runtime.player.PlayerBlendSpaces;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The steps under the bow: the built-in player's walks, runs and sneaks with the hips straight, what they turned given
 * to the legs and the back. The bow's takes are made so ({@code tools/cinderfall/build_xingqi.py}): a trunk that plays
 * over the legs hangs from the hips, and hips turned with a stride would swing the arrow off the aim.
 *
 * <p>The art's own steps are not used: they crouch with the knees out whichever way they go, and read as a crab's.
 */
final class BowSteps {

    /** The built-in player's names for eight ways, from straight back, by the left, round to straight back again. */
    private static final String[] WAYS = {
        "backward", "backward_left", "left", "forward_left", "forward", "forward_right", "right", "backward_right",
        "backward"
    };

    private static final float FPS = 30f;

    private BowSteps() {}

    /** Walking and running, by speed and way as the built-in player's own space. */
    static String moving() {
        List<BlendSpace.Sample> samples = new ArrayList<>();
        for (int i = 0; i < WAYS.length; i++) {
            samples.add(new BlendSpace.Sample(straight("walk_" + WAYS[i]), PlayerBlendSpaces.WALK, angle(i)));
            String run = WAYS[i].equals("forward") ? "sprint_forward" : "run_" + WAYS[i];
            samples.add(new BlendSpace.Sample(straight(run), PlayerBlendSpaces.SPRINT, angle(i)));
        }
        return space("xingqi_steps", PlayerBlendSpaces.WALK, PlayerBlendSpaces.SPRINT, samples);
    }

    /** One row of steps, twice: a space needs two to stand on. */
    static String sneaking() {
        List<BlendSpace.Sample> samples = new ArrayList<>();
        for (int i = 0; i < WAYS.length; i++) {
            String step = straight("sneak_" + WAYS[i]);
            samples.add(new BlendSpace.Sample(step, PlayerBlendSpaces.SNEAK_SPEED / 2f, angle(i)));
            samples.add(new BlendSpace.Sample(step, PlayerBlendSpaces.SNEAK_SPEED, angle(i)));
        }
        return space("xingqi_sneaking", PlayerBlendSpaces.SNEAK_SPEED / 2f, PlayerBlendSpaces.SNEAK_SPEED, samples);
    }

    static String crouched() {
        return straight("sneak_idle");
    }

    private static float angle(int way) {
        return way * 45f - 180f;
    }

    private static String space(String name, float slow, float fast, List<BlendSpace.Sample> samples) {
        return BowAssets.writeSpace(new BlendSpace(
                name,
                new BlendSpace.Axis("Speed", slow, fast,
                        BlendSpace.Smoothing.of(0.3f, BlendSpace.SmoothingType.EXPONENTIAL)),
                new BlendSpace.Axis("Direction", -180f, 180f,
                                BlendSpace.Smoothing.of(0.4f, BlendSpace.SmoothingType.EXPONENTIAL))
                        .withWrapInput(true),
                samples));
    }

    /** The built-in player's {@code name}, its hips turned nowhere and all that hangs from them where it was. */
    static String straight(String name) {
        Clip clip = AssetLookup.findByRef(ClipResource.INSTANCE, PlayerModelAssets.clipRef(name));
        if (clip == null) {
            throw new IllegalStateException("the built-in player has no clip " + name);
        }
        Skeleton skeleton = PlayerModelAssets.INSTANCE.skeleton();
        int hips = skeleton.indexOf("hips");
        List<Integer> hung = new ArrayList<>();
        for (int i = 0; i < skeleton.jointCount(); i++) {
            if (skeleton.joint(i).parent() == hips) {
                hung.add(i);
            }
        }
        List<String> own = new ArrayList<>();
        hung.forEach(each -> own.add(skeleton.joint(each).name()));

        int frames = Math.max(1, Math.round(clip.duration() * FPS));
        float[] times = new float[frames + 1];
        float[][] places = new float[hung.size()][3 * (frames + 1)];
        float[][] turns = new float[hung.size()][4 * (frames + 1)];
        ClipBinding binding = ClipBinding.bind(clip, skeleton);
        SampleCursors cursors = new SampleCursors(clip.trackCount());
        LocalPose pose = new LocalPose(skeleton.jointCount());
        Quaternionf turned = new Quaternionf();
        Quaternionf last = new Quaternionf();
        Quaternionf turn = new Quaternionf();
        Vector3f place = new Vector3f();
        for (int f = 0; f <= frames; f++) {
            times[f] = f * clip.duration() / frames;
            skeleton.copyBindPoseTo(pose);
            clip.sample(times[f], binding, pose, cursors);
            pose.getRotation(hips, turned);
            for (int i = 0; i < hung.size(); i++) {
                turned.transform(pose.getTranslation(hung.get(i), place));
                places[i][3 * f] = place.x;
                places[i][3 * f + 1] = place.y;
                places[i][3 * f + 2] = place.z;
                turned.mul(pose.getRotation(hung.get(i), turn), turn);
                if (f > 0) {
                    float[] before = turns[i];
                    last.set(before[4 * f - 4], before[4 * f - 3], before[4 * f - 2], before[4 * f - 1]);
                    if (last.dot(turn) < 0f) {
                        turn.set(-turn.x, -turn.y, -turn.z, -turn.w);
                    }
                }
                turns[i][4 * f] = turn.x;
                turns[i][4 * f + 1] = turn.y;
                turns[i][4 * f + 2] = turn.z;
                turns[i][4 * f + 3] = turn.w;
            }
        }

        List<Track> tracks = new ArrayList<>();
        for (int i = 0; i < clip.trackCount(); i++) {
            Track track = clip.track(i);
            boolean hipsTurn = track.jointName().equals("hips") && track.path() == TrackPath.ROTATION;
            boolean remade = own.contains(track.jointName()) && track.path() != TrackPath.SCALE;
            if (!hipsTurn && !remade) {
                tracks.add(track);
            }
        }
        for (int i = 0; i < hung.size(); i++) {
            tracks.add(new Track(own.get(i), TrackPath.TRANSLATION, Interpolation.LINEAR, times.clone(), places[i]));
            tracks.add(new Track(own.get(i), TrackPath.ROTATION, Interpolation.LINEAR, times.clone(), turns[i]));
        }
        return BowMoveAssets.writeClip("xq_step_" + name, clip.withTracks(tracks.toArray(Track[]::new), clip.duration()));
    }
}
