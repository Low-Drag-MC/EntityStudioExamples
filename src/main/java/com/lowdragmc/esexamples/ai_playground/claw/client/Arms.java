package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Both arms about a toy. They are the last layer of the player's own body ({@code dev.ArmsAssets}), which this tells where the hands go. */
final class Arms {

    /** Where a hand is, off the toy's middle, in blocks: how far to its own side, how far ahead; one is a little higher. */
    private static final float ASIDE = 0.05f;
    private static final float AHEAD = 0.16f;
    private static final float HIGHER = 0.06f;
    private static final float LOW = -0.08f;

    private Arms() {}

    /** Has {@code player} hold what is at {@code toy}, seen at a part of the tick. */
    static void hold(Player player, Vec3 toy, float partialTicks) {
        AnimationBlueprintComponent body = ESEntityRuntime.find(player, AnimationBlueprintComponent.class);
        AnimLayerOverlayComponent overlay = ESEntityRuntime.find(player, AnimLayerOverlayComponent.class);
        ESObject rig = body == null ? null : body.poseRoot();
        AnimGraphInstance arms = body == null || overlay == null ? null : body.linkedInstances().get(overlay.blueprintRef());
        if (rig == null || arms == null) {
            return;
        }
        Vec3 feet = player.getPosition(partialTicks);
        Matrix4f toRig = rig.levelMatrix(new Matrix4f(), partialTicks, feet.x, feet.y, feet.z).invert();
        double yaw = Math.toRadians(player.getViewYRot(partialTicks));
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)).scale(AHEAD);
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)).scale(ASIDE);
        Vec3 middle = toy.subtract(feet).add(ahead).add(0, LOW, 0);
        set(arms, ClawRoom.RIGHT_HAND, toRig.transformPosition(middle.add(right).add(0, HIGHER, 0).toVector3f()));
        set(arms, ClawRoom.LEFT_HAND, toRig.transformPosition(middle.subtract(right).subtract(0, HIGHER, 0).toVector3f()));
        int holds = arms.paramIndex(ClawRoom.HOLDS);
        if (holds >= 0) {
            arms.setFloat(holds, 1f);
        }
    }

    private static void set(AnimGraphInstance arms, String name, Vector3f value) {
        int slot = arms.paramIndex(name);
        if (slot >= 0) {
            arms.setFloat(slot, value.x);
            arms.setFloat(slot + 1, value.y);
            arms.setFloat(slot + 2, value.z);
        }
    }
}
