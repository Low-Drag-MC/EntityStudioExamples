package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigSetter;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * An effect laid on the ground under a point — a blade's tip dragged along — while its wearer walks: this object is
 * kept on the ground straight below {@link #point}, turned as the point is (the frame the effect was made in), and the
 * FX Player on it plays while the wearer moves along on their own feet (not riding) with none of their moves playing
 * and there is ground within reach below the point. Lifted off it (a jump, a ledge), the effect stops at once and what
 * it laid fades where it lies; a move's own effects show its swings. A sound on it (an Audio component) is heard for as
 * long as the effect is laid.
 *
 * <p>The ground is blocks and whatever collider is of the world's type ({@code es:world}, as a model's Solid floor is),
 * looked for from a little above the point, so a point the walk has dipped into a step or a slab finds that block's
 * top; a point inside a block finds none.
 *
 * <p>The object belongs where the pose does not move it (under the prefab's root), not under the point: placed from
 * the point before this frame's pose is out, under it the pose would carry it off the ground by however far the point
 * moves in a frame. Its parent's place is known when it is placed, so it is drawn on the ground exactly.
 *
 * <p>Each client lays its own from the wearer's movement, which every client has, so nothing is sent for it; a body
 * not drawn lays none, its pose standing still.
 */
public class GroundTrailComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":ground_trail";

    /** A stop this short is still the same walk: a tick standing still does not start a new trail. */
    private static final float GRACE_SECONDS = 0.15f;

    /** Above the ground, so the effect is not half under it. */
    private static final float LIFT = 0.02f;

    /** Seconds its sound takes to come up and to go. */
    private static final float SOUND_FADE = 0.15f;

    @Configurable(name = "es_examples_cinderfall.ground_trail.point",
            tips = "es_examples_cinderfall.ground_trail.point.tips")
    private ESObjectRef point = new ESObjectRef();

    @Configurable(name = "es_examples_cinderfall.ground_trail.reach",
            tips = "es_examples_cinderfall.ground_trail.reach.tips")
    @ConfigNumber(range = {0f, 4f}, wheel = 0.1f)
    private float reach = 0.5f;

    @Configurable(name = "es_examples_cinderfall.ground_trail.rise",
            tips = "es_examples_cinderfall.ground_trail.rise.tips")
    @ConfigNumber(range = {0f, 2f}, wheel = 0.1f)
    private float rise = 0.6f;

    @Configurable(name = "es_examples_cinderfall.ground_trail.min_speed",
            tips = "es_examples_cinderfall.ground_trail.min_speed.tips")
    @ConfigNumber(range = {0f, 10f}, wheel = 0.1f)
    private float minSpeed = 0.2f;

    @Nullable
    private transient ESObject followed;

    private transient boolean laying;
    private transient float sinceOn = GRACE_SECONDS;

    /** Where it was last laid, in the level: what it laid fades there, so it stays there until it is laid again. */
    @Nullable
    private transient Vec3 laidAt;

    private final transient Quaternionf laidTurn = new Quaternionf();

    @Override
    public String type() {
        return TYPE;
    }

    /** The object the trail is laid under. */
    public ESObjectRef point() {
        return point;
    }

    public void setPoint(@Nullable ESObject point) {
        setPointRef(new ESObjectRef(point));
    }

    @ConfigSetter(field = "point")
    public void setPointRef(@Nullable ESObjectRef ref) {
        point = ref == null ? new ESObjectRef() : ref;
        followed = null;
    }

    /** {@link #point} in this tree; looked up again only once it has left it, not by a search every frame. */
    @Nullable
    private ESObject followed(ESObject self) {
        ESObject root = self.root();
        if (followed == null || followed.root() != root || !followed.uuid().equals(point.target())) {
            followed = point.isSet() ? point.resolve(root) : null;
        }
        return followed;
    }

    public float reach() {
        return reach;
    }

    public void setReach(float reach) {
        this.reach = Math.max(0f, reach);
    }

    public float rise() {
        return rise;
    }

    public void setRise(float rise) {
        this.rise = Math.max(0f, rise);
    }

    public float minSpeed() {
        return minSpeed;
    }

    public void setMinSpeed(float minSpeed) {
        this.minSpeed = Math.max(0f, minSpeed);
    }

    /** Whether the effect is being laid now, as this client sees it. */
    public boolean isLaying() {
        return laying;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        ESObject self = owner();
        ESObject parent = self == null ? null : self.parent();
        ESObject at = parent == null ? null : followed(self);
        Entity host = hostEntity();
        if (at == null || host == null || !host.level().isClientSide()) {
            return;
        }
        boolean swept = moving(host);
        boolean wanted = drawn(host)
                && !host.isPassenger()
                && walking(host)
                && !swept
                // looking out of it, the blade is carried before the eyes and drags along nothing
                && !FirstPersonView.isOutOf(host);
        // a walk that stops for a moment is the same walk; lifted off the ground or swept up by a move, the trail
        // ends there and then
        boolean grounded = (wanted || laying && !swept) && toTheGround(self, parent, at, host);
        sinceOn = wanted && grounded ? 0f : sinceOn + deltaSeconds;
        lay(self, grounded && (wanted || sinceOn < GRACE_SECONDS));
        if (!grounded) {
            stayWhereLaid(self, parent);
        }
    }

    /** Switched off mid-walk, the trail ends there, as when the walk does. */
    @Override
    public void onDisable() {
        ESObject self = owner();
        if (self != null) {
            lay(self, false);
        }
        laying = false;
        sinceOn = GRACE_SECONDS;
        laidAt = null;
    }

    /**
     * Puts this object on the ground below {@code at}, turned as it is; false, and left where it was, when there is
     * none in reach.
     */
    private boolean toTheGround(ESObject self, ESObject parent, ESObject at, Entity host) {
        PrefabInstance tree = self.tree();
        if (tree == null) {
            return false;
        }
        float partialTicks = FrameTime.partialTicks();
        Vec3 origin = tree.levelOrigin(partialTicks);
        Matrix4f pointToLevel = at.levelMatrix(new Matrix4f(), partialTicks, origin.x, origin.y, origin.z);
        Vector3f tip = pointToLevel.getTranslation(new Vector3f());
        Vec3 from = origin.add(tip.x, tip.y + rise, tip.z);
        Vec3 to = origin.add(tip.x, tip.y - reach, tip.z);
        // the ground is what the world is made of, the blocks and the colliders of a model's floor alike
        HitResult hit = Collision.trace(host.level(), from, to)
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(host)
                .single();
        if (hit == null || hit.startPenetrating()) {
            return false;
        }
        laidAt = new Vec3(origin.x + tip.x, hit.impactPoint().y + LIFT, origin.z + tip.z);
        pointToLevel.getNormalizedRotation(laidTurn);
        place(self, parent, tree, partialTicks);
        return true;
    }

    /** Off the ground or not laying, kept where it was last laid while the body goes on. */
    private void stayWhereLaid(ESObject self, ESObject parent) {
        PrefabInstance tree = self.tree();
        if (laidAt != null && tree != null) {
            place(self, parent, tree, FrameTime.partialTicks());
        }
    }

    /** Puts this object at {@link #laidAt}, turned {@link #laidTurn}, as its parent is drawn this frame. */
    private void place(ESObject self, ESObject parent, PrefabInstance tree, float partialTicks) {
        Vec3 origin = tree.levelOrigin(partialTicks);
        Matrix4f there = new Matrix4f()
                .translation((float) (laidAt.x - origin.x), (float) (laidAt.y - origin.y), (float) (laidAt.z - origin.z))
                .rotate(laidTurn);
        Matrix4f local = parent.levelMatrix(new Matrix4f(), partialTicks, origin.x, origin.y, origin.z)
                .invertAffine()
                .mul(there);
        // set every frame as a jump, so drawn where it is set rather than eased there from the tick before
        self.transform().setLocalPosition(local.getTranslation(new Vector3f()), true);
        self.transform().setLocalRotationDegrees(
                ESTransform.degrees(local.getNormalizedRotation(new Quaternionf())), true);
    }

    /** Started as the trail starts, let go as it ends, so what was laid stays on the ground and fades. */
    private void lay(ESObject self, boolean on) {
        if (on == laying) {
            return;
        }
        laying = on;
        FxPlayer player = self.getComponent(FxPlayer.class);
        if (player != null) {
            if (on) {
                player.play();
            } else {
                player.stop(false);
            }
        }
        AudioComponent scrape = self.getComponent(AudioComponent.class);
        if (scrape != null) {
            if (on) {
                scrape.fadeIn(SOUND_FADE, 1f);
            } else {
                scrape.fadeOut(SOUND_FADE, 0f);
            }
        }
    }

    /** Whether the wearer's body has been drawn just now: one not drawn is not posed, and its point stands still. */
    private static boolean drawn(Entity host) {
        ESEntityRuntime runtime = ESEntityRuntime.of(host);
        return runtime != null && Util.getNanos() - runtime.lastDrawnNanos() < ESEntityRuntime.SEEN_WINDOW_NANOS;
    }

    /** Moving along the ground faster than {@link #minSpeed}, blocks a second, over the last tick. */
    private boolean walking(Entity host) {
        double dx = host.getX() - host.xo;
        double dz = host.getZ() - host.zo;
        return Math.sqrt(dx * dx + dz * dz) * 20.0 > minSpeed;
    }

    /**
     * Whether one of the wearer's moves is playing on their body, until it has blended out: its own effects show it,
     * and a trail laid under a point still on its way back from it is flung along the ground.
     */
    private static boolean moving(Entity host) {
        PrefabInstance body = ESEntityRuntime.instance(host, ESMount.BODY);
        AnimationBlueprintComponent animation = body == null ? null : MontagePlays.blueprintOf(body.root());
        if (animation == null) {
            return false;
        }
        return !animation.montages().instances().isEmpty();
    }
}
