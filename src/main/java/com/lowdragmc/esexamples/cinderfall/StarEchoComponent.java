package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * What a perfect dodge leaves behind, on every client: the wielder as a figure of dark star glass, the bow drawn in full,
 * standing where the blow would have landed. When its wielder lets go of the counter it turns to the same place, shoots
 * a moment later and falls apart; with no counter it does so by itself.
 */
public class StarEchoComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":star_echo";

    /** The object with its body, its blueprint and its bow. */
    public static final String FIGURE = "figure";
    /** Where it lets its arrow go flashes. */
    public static final String GRIP = "grip";

    /** The nocked arrow's mesh, gone once it is shot. */
    public static final String NOCKED = "Stellar_Geo";

    /** Its blueprint's variables: the string is let go; the bend of its back, as the bow's stance has it. */
    public static final String FIRED = "Fired";

    /** The material's parameter: 0 all of it is there, 1 none of it. */
    public static final String PROGRESS = "Progress";

    // ---- its arrow's tip, from its feet and along the way it shoots, blocks

    private static final double SHOULDERS = 1.33;
    private static final double ASIDE = 0.2;
    private static final double AHEAD = 1.1;

    // ---- the times, seconds

    /** It is there at once and takes shape so quickly. */
    private static final float APPEARS = 0.09f;

    private static final float TURNS = 0.1f;
    /** Once it has shot, how long it stands, and how long it takes to fall apart. */
    private static final float STANDS = 0.4f;

    private static final float FALLS_APART = 0.5f;
    /** Left alone it stands this long. */
    private static final float WAITS = BowMoves.COUNTER_WINDOW + 0.25f;

    private transient float age;
    /** Seconds since it was told to shoot; below 0, it has not been. */
    private transient float since = -1f;

    private transient boolean fired;
    private transient float yawFrom;
    private transient float yaw;
    private transient float yawTo;
    private transient float pitch;
    private transient float leavesAt = WAITS;

    private final transient List<MeshRendererBase> meshes = new ArrayList<>();

    @Override
    public String type() {
        return TYPE;
    }

    /** Where the echo standing at {@code echo} holds its bow from. */
    static Vec3 shoulders(Vec3 echo) {
        return echo.add(0, SHOULDERS, 0);
    }

    /** Where the last echo {@code wielder} left holds its bow from. */
    static Vec3 shouldersOf(Entity wielder) {
        StarBowComponent bow = StarBowComponent.of(wielder);
        return bow == null ? wielder.getEyePosition() : shoulders(bow.echoAt());
    }

    /** Where the echo standing at {@code echo} lets an arrow go from, to land at {@code at}: alike on both sides. */
    public static Vec3 arrowTip(Vec3 echo, Vec3 at) {
        Vec3 shoulders = shoulders(echo);
        Vec3 way = at.subtract(shoulders);
        if (way.lengthSqr() < 1e-6) {
            return shoulders;
        }
        way = way.normalize();
        double flat = way.horizontalDistance();
        Vec3 right = flat < 1e-3 ? Vec3.ZERO : new Vec3(-way.z / flat, 0, way.x / flat);
        return shoulders.add(way.scale(AHEAD)).add(right.scale(ASIDE));
    }

    /** An echo left at a place, on a client, facing {@code yaw}, Minecraft's degrees. */
    @Nullable
    public static StarEchoComponent leave(Level level, Vec3 at, float yaw) {
        PrefabInstance echo = LocalPrefabs.spawn(level, BowMoves.ECHO, at, new Quaternionf(), tree -> {
            StarEchoComponent component = tree.root().getComponent(StarEchoComponent.class);
            if (component != null) {
                component.yaw = yaw;
            }
        });
        return echo == null ? null : echo.root().getComponent(StarEchoComponent.class);
    }

    /** It shoots along {@code way}, as the wielder has. */
    public void shoots(Vec3 way) {
        if (since >= 0f || owner() == null) {
            return;
        }
        since = 0f;
        yawFrom = yaw;
        yawTo = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        pitch = (float) -Math.toDegrees(Math.asin(Mth.clamp(way.normalize().y, -1, 1)));
        leavesAt = age + BowMoves.ECHO_DELAY + STANDS;
    }

    @Override
    public void onBeginPlay() {
        ESObject self = owner();
        if (self == null) {
            return;
        }
        meshes.clear();
        self.getComponentsInChildren(MeshRendererBase.class, meshes);
        dissolved(1f);
        turned();
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        ESObject self = owner();
        Level level = level();
        if (self == null || level == null || !level.isClientSide()) {
            return;
        }
        age += deltaSeconds;
        if (since >= 0f) {
            since += deltaSeconds;
            float t = Mth.clamp(since / TURNS, 0f, 1f);
            yaw = Mth.rotLerp(t * t * (3f - 2f * t), yawFrom, yawTo);
            turned();
            bent(t);
            if (!fired && since >= BowMoves.ECHO_DELAY) {
                fire(self);
            }
        }
        dissolved(age < leavesAt
                ? 1f - Math.min(1f, age / APPEARS)
                : Math.min(1f, (age - leavesAt) / FALLS_APART));
        if (age > leavesAt + FALLS_APART) {
            self.destroyPrefab();
        }
    }

    private void fire(ESObject self) {
        fired = true;
        AnimGraphInstance pose = pose();
        int slot = pose == null ? -1 : BlueprintJavaUpdates.slot(pose, FIRED, VarType.BOOL);
        if (slot >= 0) {
            pose.setParamRaw(slot, 1f);
        }
        ESObject nocked = self.findByName(NOCKED);
        if (nocked != null) {
            nocked.setVisible(false);
        }
        ESObject grip = self.findByName(GRIP);
        if (grip != null) {
            PlacedFx.play(self, BowMoves.Shot.ECHO.flash(), grip.levelPosition(1f), grip.levelRotation(1f));
        }
    }

    private void turned() {
        ESObject figure = child(FIGURE);
        if (figure != null) {
            Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(180 - yaw));
            figure.transform().setLocalRotationDegrees(ESTransform.degrees(turn), true);
        }
    }

    /** The back bent for the arrow to point up or down as it shoots. */
    private void bent(float t) {
        AnimGraphInstance pose = pose();
        if (pose != null) {
            XingqiStanceUpdate.bend(pose, t * pitch + XingqiStanceUpdate.HELD_RISE, 0f);
        }
    }

    private void dissolved(float gone) {
        meshes.forEach(mesh -> mesh.setScalarParameterValueOnMaterials(PROGRESS, gone));
    }

    @Nullable
    private AnimGraphInstance pose() {
        ESObject figure = child(FIGURE);
        AnimationBlueprintComponent animation =
                figure == null ? null : figure.getComponent(AnimationBlueprintComponent.class);
        return animation == null ? null : animation.instance();
    }

    @Nullable
    private ESObject child(String name) {
        ESObject self = owner();
        return self == null ? null : self.findByName(name);
    }
}
