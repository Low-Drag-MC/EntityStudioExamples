package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * A thing that lies about and falls to whichever side is down: a crate, a barrel, or an orb out of the launcher. It is a
 * rigid body on the server, pulled by the room and not by the world, and hurts the foes it falls on.
 */
public final class LooseComponent extends Actor implements Mark, Resident {

    public static final String TYPE = "es_examples_gravity:loose";

    public enum Kind {
        CRATE,
        /** Goes off when it is shot, thrown at something or falls on a foe. */
        BARREL,
        ORB
    }

    /** A blow changes its speed by more than this in one tick, blocks/s; falling does by less than two. */
    private static final float BLOW = 4f;
    /** Ticks a barrel burns that another set on fire: one after the other, not all in one. */
    private static final int FUSE = 12;

    @Configurable(name = "es_examples_gravity.loose.kind", tips = "es_examples_gravity.loose.kind.tips")
    public Kind kind = Kind.CRATE;

    @Configurable(name = "es_examples_gravity.loose.radius", tips = "es_examples_gravity.loose.radius.tips")
    @ConfigNumber(range = {0.05f, 4f})
    public float radius = 0.6f;

    @Nullable
    private transient Round round;
    @Nullable
    private transient KitComponent holder;
    /** Whose it was when it was last shot, thrown or set rolling by a turn of theirs. */
    @Nullable
    private transient ServerPlayer by;
    /** Thrown by a player and not at rest since. */
    private transient boolean thrown;
    @Nullable
    private transient Vector3f start;
    private transient int age;
    private transient int fuse = -1;
    /** It goes off because it fell on somebody: that is gravity's doing. */
    private transient boolean fellOnThem;

    private final transient Vector3f before = new Vector3f();
    @Nullable
    private transient Vector3d was;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void moveIn(Round round) {
        this.round = round;
    }

    /** Before it ticks: how fast it sets out, and whose it is. */
    void startWith(Vector3f velocity, ServerPlayer by) {
        start = velocity;
        this.by = by;
        thrown = true;
    }

    @Nullable
    private RigidBodyComponent rigid() {
        return owner().root().getComponentInChildren(RigidBodyComponent.class);
    }

    @Override
    protected void play() {
        RigidBodyComponent rigid = rigid();
        if (rigid == null || round == null) {
            return;
        }
        age++;
        if (start != null) {
            rigid.setPhysicsLinearVelocity(start, false);
            before.set(start);
            start = null;
        }
        Vector3d now = feet();
        if (!Room.contains(round.arena().toRoom(now), -Room.WALL)) {
            comeBack(rigid, now);
            return;
        }
        Vector3f velocity = rigid.getPhysicsLinearVelocity();
        boolean blow = velocity.distance(before) > BLOW;
        float speed = before.length();
        if (was != null && speed > Harm.SAFE_KNOCK) {
            knock(was, now);
        }
        if (blow && kind != Kind.ORB && holder == null) {
            round.arena().cue(Cue.KNOCK, now, now, hostEntity(), velocity.distance(before));
        }
        if (kind == Kind.ORB && (blow && age > 1 || age > Weapon.ORB_FUSE)) {
            fuse = 0;
        }
        if (kind == Kind.BARREL && thrown && blow && speed > Harm.BARREL_BREAKS && fuse < 0) {
            fuse = 0;
        }
        if (thrown && velocity.length() < 1f) {
            thrown = false;
        }
        if (fuse >= 0 && fuse-- == 0) {
            goOff();
            return;
        }
        before.set(velocity);
        was = now;
        if (holder == null) {
            float weight = kind == Kind.ORB ? Weapon.ORB_WEIGHT : 1f;
            rigid.addForce(round.gravity().mul(weight), true);
        }
    }

    /**
     * From {@code at}, outside, to the nearest place in the room that is off its sides and the cover on them. At more than
     * some 50 blocks/s a step of the physics may end behind the middle of a wall, and it looks ahead only for the level's
     * own blocks.
     */
    private void comeBack(RigidBodyComponent rigid, Vector3d at) {
        Vector3d back = round.arena().toLevel(Room.nearest(round.arena().toRoom(at), 2));
        hostEntity().moveTo(back.x, back.y, back.z);
        rigid.setPhysicsLinearVelocity(new Vector3f(), false);
        before.zero();
        was = null;
        thrown = false;
    }

    /** Hurts the foes between where it was a tick ago and where it is. */
    private void knock(Vector3d from, Vector3d to) {
        for (FoeComponent foe : List.copyOf(round.foes())) {
            if (Reach.between(from, to, foe.feet(), foe.head()) > radius + foe.radius() + 0.1f) {
                continue;
            }
            if (kind == Kind.ORB) {
                fuse = 0;
                return;
            }
            float harm = Harm.knock(before.distance(foe.velocity()));
            if (harm > 0f && foe.mayBeKnocked()) {
                if (kind == Kind.BARREL && fuse < 0) {
                    fuse = 0;
                    fellOnThem = true;
                }
                foe.hurt(harm, Harm.Cause.CRUSHED, by != null ? by : round.turnedBy());
            }
        }
    }

    private void goOff() {
        Vector3d at = feet();
        float damage = kind == Kind.ORB ? Weapon.ORB.damage() : Harm.BARREL_DAMAGE;
        hostEntity().discard();
        round.burst(kind == Kind.ORB ? Cue.BURST : Cue.FIREWORK, at, damage, fellOnThem ? Harm.Cause.CRUSHED : Harm.Cause.BURST, by != null ? by : round.turnedBy());
    }

    /** Hit by a pulse from {@code way}. */
    void shot(Vector3f way, ServerPlayer by) {
        this.by = by;
        if (kind == Kind.CRATE) {
            push(new Vector3f(way).mul(4f));
        } else {
            fuse = 0;
        }
    }

    void caughtInBurst(@Nullable ServerPlayer by) {
        if (kind != Kind.CRATE && fuse < 0) {
            this.by = by;
            fuse = kind == Kind.ORB ? 4 : FUSE + hostEntity().getRandom().nextInt(5);
            if (kind == Kind.BARREL) {
                round.arena().cue(Cue.FUSE, feet(), feet(), hostEntity(), fuse);
            }
        }
    }

    /** Changes its speed by {@code change}, blocks/s. */
    void push(Vector3f change) {
        RigidBodyComponent rigid = rigid();
        if (rigid != null && holder == null) {
            rigid.addImpulse(change, true);
        }
    }

    // ---- in the tether ----

    boolean isTakeable() {
        return kind != Kind.ORB && holder == null;
    }

    void heldBy(KitComponent kit) {
        holder = kit;
        thrown = false;
    }

    /** Draws it towards {@code at}: at once when it is near, never faster than what the eye can follow. */
    void carryTo(Vector3d at) {
        RigidBodyComponent rigid = rigid();
        if (rigid == null) {
            return;
        }
        Vector3f way = Reach.way(feet(), at).mul(10f);
        if (way.length() > 24f) {
            way.normalize(24f);
        }
        rigid.setPhysicsLinearVelocity(way, false);
        rigid.setPhysicsAngularVelocityInDegrees(rigid.getPhysicsAngularVelocityInDegrees().mul(0.8f), false);
        rigid.wakeRigidBody();
    }

    void letGo(@Nullable Vector3f velocity, ServerPlayer by) {
        holder = null;
        this.by = by;
        RigidBodyComponent rigid = rigid();
        if (rigid != null && velocity != null) {
            rigid.setPhysicsLinearVelocity(velocity, false);
            before.set(velocity);
            thrown = true;
        }
    }

    // ---- as a mark ----

    /** Its middle: it has no up of its own. */
    @Override
    public Vector3d feet() {
        Entity host = hostEntity();
        return new Vector3d(host.getX(), host.getY(), host.getZ());
    }

    @Override
    public Vector3d head() {
        return feet();
    }

    @Override
    public float radius() {
        return radius;
    }

    @Override
    public boolean isThere() {
        return hostEntity() != null && !hostEntity().isRemoved() && holder == null;
    }
}
