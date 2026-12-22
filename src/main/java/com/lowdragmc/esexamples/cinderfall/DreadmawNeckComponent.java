package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * Turns the dragon's neck on the server as every client draws it turned. Between its moves a server has no pose of it
 * ({@code ServerPoseEvaluation.WHILE_MONTAGE_PLAYING}) and its bones are where they rest, which is how it stands but for
 * the neck: its head, turned after somebody, would be struck where it is drawn and found blocks away from there.
 *
 * <p>During a move the montage's pose has the bones, on both sides, and what is set here is not seen.
 */
public class DreadmawNeckComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":dreadmaw_neck";

    /** From the root of the neck out, each on the one before, with its share of the turn: the look poses' own. */
    private static final String[] BONES = {"Neck_01", "Neck_02", "Neck_03", "Neck_04", "Head"};

    private static final float[] SHARES = {0.105f, 0.155f, 0.19f, 0.23f, 0.32f};

    /** A turn smaller than this is not written, degrees. */
    private static final float LEAST = 0.05f;

    private transient DreadmawLook look = new DreadmawLook();

    /** Null until it has been looked up, or when the body has no such neck. */
    @Nullable
    private transient ESObject[] bones;
    /** How each bone lies on its parent at rest. */
    private final transient Quaternionf[] resting = new Quaternionf[BONES.length];
    /** How what the neck stands on, and then each bone, is turned in the prefab at rest. */
    private final transient Quaternionf[] placed = new Quaternionf[BONES.length + 1];

    private transient float yaw;
    private transient float pitch;

    private final transient Quaternionf turned = new Quaternionf();
    private final transient Quaternionf before = new Quaternionf();
    private final transient Quaternionf local = new Quaternionf();

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void onEnable() {
        if (!(hostEntity() instanceof LivingEntity body) || body.level().isClientSide()) {
            return;
        }
        ESObject root = owner();
        ESObject[] found = new ESObject[BONES.length];
        for (int i = 0; i < BONES.length; i++) {
            found[i] = root.findByName(BONES[i]);
            if (found[i] == null || i > 0 && found[i].parent() != found[i - 1]) {
                return;
            }
        }
        placed[0] = new Quaternionf();
        for (ESObject each = found[0].parent(); each != null && each != root; each = each.parent()) {
            placed[0].premul(each.transform().localRotation());
        }
        for (int i = 0; i < BONES.length; i++) {
            resting[i] = new Quaternionf(found[i].transform().localRotation());
            placed[i + 1] = new Quaternionf(placed[i]).mul(resting[i]);
        }
        bones = found;
        look = new DreadmawLook();
        yaw = 0f;
        pitch = 0f;
    }

    @Override
    public void onDisable() {
        if (bones == null) {
            return;
        }
        for (int i = 0; i < bones.length; i++) {
            bones[i].transform().localRotation(resting[i]);
        }
        bones = null;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        if (bones == null || !(hostEntity() instanceof LivingEntity body)) {
            return;
        }
        look.follow(body, deltaSeconds);
        if (Math.abs(look.yaw() - yaw) < LEAST && Math.abs(look.pitch() - pitch) < LEAST) {
            return;
        }
        yaw = look.yaw();
        pitch = look.pitch();
        float share = 0f;
        before.identity();
        for (int i = 0; i < bones.length; i++) {
            share += SHARES[i];
            // in the prefab's space, its front -Z and its right +X: down about its right, then round about the vertical
            turned.rotationY(-yaw * share * Mth.DEG_TO_RAD).rotateX(-pitch * share * Mth.DEG_TO_RAD);
            local.set(before).mul(placed[i]).conjugate().mul(turned).mul(placed[i + 1]);
            bones[i].transform().localRotation(local);
            before.set(turned);
        }
    }
}
