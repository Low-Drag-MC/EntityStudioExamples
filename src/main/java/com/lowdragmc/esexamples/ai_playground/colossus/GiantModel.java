package com.lowdragmc.esexamples.ai_playground.colossus;

import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.ClipBinding;
import com.lowdragmc.entitystudio.core.clip.SampleCursors;
import com.lowdragmc.entitystudio.core.skeleton.LocalPose;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssets;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Hull;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Rig;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Take;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Takes;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The giant's model as the game reckons with it: its skeleton, its clips a tick at a time, and the solid pieces the
 * table hangs on its bones. Read from the files the imported model was cut into, on both sides.
 *
 * @param half whether the model looks the other way than the arena does: its root turned round
 */
public record GiantModel(Body body, Rig rig, Hull hull, Takes takes, boolean half) {

    /** The model's file, and what its import is kept under. */
    public static final String MODEL = "colossus";

    public static final UUID IMPORT =
            UUID.nameUUIDFromBytes((ColossusExample.NS + ":" + MODEL).getBytes(StandardCharsets.UTF_8));

    /** How far a clip of the model may be from the length the table gives it, seconds. */
    private static final float NEAR = 0.051f;

    private static String file(String path) {
        return "file(./ldlib2/assets/" + ColossusExample.NS + "/es/cache/" + IMPORT + "/" + path + ")";
    }

    public static String clip(String name) {
        return file("animation/" + name + ".es_animation.nbt");
    }

    public static String skeleton() {
        return file("skeleton/" + MODEL + ".es_skeleton.nbt");
    }

    /** Null while the files are not there. */
    @Nullable
    static GiantModel load(ESAssets assets) {
        Body body = Body.shipped();
        Skeleton skeleton = assets.get(ESAssetKinds.SKELETON, skeleton());
        if (skeleton == null) {
            return null;
        }
        Map<String, Clip> clips = new HashMap<>();
        for (String name : body.clips.keySet()) {
            Clip clip = assets.get(ESAssetKinds.CLIP, clip(name));
            if (clip == null) {
                return null;
            }
            if (Math.abs(clip.duration() - body.clip(name).length()) > NEAR) {
                ESExamples.LOGGER.warn(
                        "the giant's {} takes {} s in the model, {} s in body.json", name, clip.duration(), body.clip(name).length());
            }
            clips.put(name, clip);
        }
        boolean half = looksBack(skeleton);
        Rig rig = rig(skeleton, half);
        Map<String, Take[]> takes = new HashMap<>();
        for (Map.Entry<String, Clip> each : clips.entrySet()) {
            takes.put(each.getKey(), takes(each.getValue(), skeleton, body.clip(each.getKey()).ticks(), half));
        }
        return new GiantModel(body, rig, new Hull(body, rig), (name, frame) -> takes.get(name)[frame], half);
    }

    private static boolean looksBack(Skeleton skeleton) {
        int right = skeleton.indexOf("shoulder.R");
        if (right < 0) {
            throw new IllegalStateException("the giant's skeleton has no bone shoulder.R");
        }
        return skeleton.bindComponentTransform(right, new Matrix4f(), new Matrix4f()).getTranslation(new Vector3f()).x < 0f;
    }

    private static Quaternionf round(boolean half) {
        return half ? new Quaternionf().rotationY((float) Math.PI) : new Quaternionf();
    }

    private static Rig rig(Skeleton skeleton, boolean half) {
        int bones = skeleton.jointCount();
        String[] names = new String[bones];
        int[] parents = new int[bones];
        Vector3f[] at = new Vector3f[bones];
        Quaternionf[] turn = new Quaternionf[bones];
        for (int i = 0; i < bones; i++) {
            Matrix4f bind = skeleton.bindComponentTransform(i, new Matrix4f(), new Matrix4f());
            names[i] = skeleton.joint(i).name();
            parents[i] = skeleton.joint(i).parent();
            at[i] = round(half).transform(bind.getTranslation(new Vector3f()));
            turn[i] = round(half).mul(bind.getUnnormalizedRotation(new Quaternionf())).normalize();
        }
        return new Rig(names, parents, at, turn);
    }

    private static Take[] takes(Clip clip, Skeleton skeleton, int ticks, boolean half) {
        ClipBinding binding = ClipBinding.bind(clip, skeleton);
        SampleCursors cursors = new SampleCursors(clip);
        LocalPose pose = new LocalPose(skeleton.jointCount());
        Take[] takes = new Take[ticks + 1];
        for (int tick = 0; tick <= ticks; tick++) {
            skeleton.copyBindPoseTo(pose);
            clip.sampleWithin(Math.min(tick / 20f, clip.duration()), binding, pose, cursors);
            Take take = takes[tick] = new Take(skeleton.jointCount());
            for (int i = 0; i < skeleton.jointCount(); i++) {
                pose.getTranslation(i, take.at[i]);
                pose.getRotation(i, take.turn[i]).normalize();
            }
            round(half).transform(take.at[0]);
            take.turn[0].premul(round(half));
        }
        return takes;
    }
}
