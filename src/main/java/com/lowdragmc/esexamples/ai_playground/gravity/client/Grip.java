package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * How everybody else sees a player hold their gun: before the chest, along their look, with both arms reaching for it. The
 * arms are the last layer of the player's own body, each bent to a point ({@code dev.KitAssets}).
 */
final class Grip {

    /** Where the right hand holds it, off the feet: aside, up and ahead, blocks; and how much larger than in the view. */
    private static final Vector3f RIGHT = new Vector3f(0.15f, 1.20f, 0.40f);
    private static final Vector3f LEFT = new Vector3f(-0.01f, 1.17f, 0.62f);
    private static final float SIZE = 1.55f;

    private final KitComponent kit;
    private final ESObject held;
    private final Vector3f up = new Vector3f(0f, 1f, 0f);
    private float kicked;

    Grip(KitComponent kit, ESObject held) {
        this.kit = kit;
        this.held = held;
    }

    void kick(Weapon weapon) {
        kicked = weapon == Weapon.ORB ? 1f : 0.45f;
    }

    void frame(float seconds) {
        kicked *= (float) Math.exp(-seconds * 11f);
        Entity host = kit.hostEntity();
        AnimationBlueprintComponent body = ESEntityRuntime.find(host, AnimationBlueprintComponent.class);
        AnimLayerOverlayComponent overlay = kit.owner().root().getComponent(AnimLayerOverlayComponent.class);
        ESObject rig = body == null ? null : body.poseRoot();
        AnimGraphInstance arms = body == null || overlay == null ? null : body.linkedInstances().get(overlay.blueprintRef());
        if (rig == null || arms == null) {
            return;
        }
        set(arms, Parts.AIMS, kit.isUp() ? 1f : 0f);
        float partial = FrameTime.partialTicks();
        Vec3 feet = host.getPosition(partial);
        Matrix4f toLevel = rig.levelMatrix(new Matrix4f(), partial, feet.x, feet.y, feet.z);
        // as the body stands, which comes over in a turn, and not as it is about to
        toLevel.transformDirection(up.set(0f, 1f, 0f)).normalize();
        Quaternionf look = look(host, partial);
        Vector3f right = place(RIGHT, look).add(look.transform(new Vector3f(0f, 0.03f, 0.13f).mul(kicked)));
        Matrix4f toRig = new Matrix4f(toLevel).invert();
        set(arms, Parts.RIGHT_HAND, toRig.transformPosition(new Vector3f(right)));
        set(arms, Parts.LEFT_HAND, toRig.transformPosition(place(LEFT, look)));

        Matrix4f wanted = new Matrix4f().translate(right).rotate(look).rotateX(0.35f * kicked).scale(SIZE);
        Matrix4f local = held.parent().levelMatrix(new Matrix4f(), partial, feet.x, feet.y, feet.z).invert().mul(wanted);
        held.transform().setLocalPosition(local.getTranslation(new Vector3f()), true);
        held.transform().setLocalRotationDegrees(ESTransform.degrees(local.getNormalizedRotation(new Quaternionf())), true);
        held.transform().localScale(local.getScale(new Vector3f()));
    }

    /** −Z along the player's look, +Y as near to their up as it goes. */
    private Quaternionf look(Entity host, float partial) {
        Vec3 way = host.getViewVector(partial);
        Vector3f ahead = new Vector3f((float) way.x, (float) way.y, (float) way.z);
        Vector3f over = Math.abs(ahead.dot(up)) > 0.99f ? new Vector3f(up.y, up.z, up.x) : up;
        return new Quaternionf().lookAlong(ahead, over).conjugate();
    }

    /** Off the feet: up as the body stands, aside and ahead as it looks. */
    private Vector3f place(Vector3f at, Quaternionf look) {
        return look.transform(new Vector3f(at.x, 0f, -at.z)).fma(at.y, up);
    }

    /** Where {@code weapon} ends in the level. */
    Vector3d muzzle(Weapon weapon) {
        Entity host = kit.hostEntity();
        float partial = FrameTime.partialTicks();
        Vec3 feet = host.getPosition(partial);
        ESObject gun = held.findByName(weapon.name().toLowerCase());
        ESObject end = gun == null ? null : gun.findByName(Parts.MUZZLE);
        Quaternionf look = look(host, partial);
        Vector3f tip = place(RIGHT, look);
        if (end != null) {
            tip.add(look.transform(new Vector3f(end.transform().localPosition()).mul(SIZE)));
        }
        return new Vector3d(tip).add(feet.x, feet.y, feet.z);
    }

    private static void set(AnimGraphInstance arms, String name, float value) {
        int slot = arms.paramIndex(name);
        if (slot >= 0) {
            arms.setFloat(slot, value);
        }
    }

    private static void set(AnimGraphInstance arms, String name, @Nullable Vector3f value) {
        int slot = arms.paramIndex(name);
        if (slot >= 0 && value != null) {
            arms.setFloat(slot, value.x);
            arms.setFloat(slot + 1, value.y);
            arms.setFloat(slot + 2, value.z);
        }
    }
}
