package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** What hunts the players: its health, whom it is after, and what kills it. How it moves and strikes is each kind's. */
public abstract class FoeComponent extends Actor implements Mark, Resident {

    /** What it is doing, for its looks. */
    public enum Act {
        HUNT,
        /** About to strike or shoot. */
        WINDUP,
        /** Thrown off its feet or its course by a turn. */
        FALL,
        /** Just come: out of the straw, or into the room. */
        RISE,
        /** From here on what only the General does: come down on their feet. */
        LAND,
        ROAR,
        /** Both fists on the ground: a ring runs out from them. */
        SLAM,
        SWEEP,
        /** Throws up two more. */
        SPEW,
        /** Holds on to what was the ground a moment ago. */
        HOLD,
        /** On their back, and cracked. */
        CRASH,
        /** Cracked all over: it is about to go off. */
        BURST;

        static Act at(int index) {
            return index >= 0 && index < values().length ? values()[index] : HUNT;
        }
    }

    /** From one knock to the next, ticks: a crate that rolls over it is one. */
    private static final int KNOCKED = 12;

    private float health = -1f;
    private Act act = Act.HUNT;

    @Nullable
    protected transient Round round;
    private transient long knockedAt = -KNOCKED;
    private transient boolean givenUp;
    /** Ticks until it breaks of itself, its general being gone; below 0 while there is no need to. */
    private transient int breaksIn = -1;

    public abstract FoeKind kind();

    /** How fast it is, blocks/s. */
    abstract Vector3f velocity();

    /** Throws it, {@code change} in blocks/s. */
    abstract void push(Vector3f change);

    /** Server, each tick while a game is on. */
    protected abstract void hunt(@Nullable KitComponent prey);

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(FoeComponent.class)
                .f32("health", ESStateField.NET, f -> f.health, (f, v) -> f.health = v)
                .bool("givenUp", ESStateField.NET, f -> f.givenUp, (f, v) -> f.givenUp = v)
                .varInt("act", ESStateField.NET, f -> f.act.ordinal(), (f, v) -> f.act = Act.at(v));
    }

    @Override
    public void moveIn(Round round) {
        this.round = round;
        health = kind().health();
        round.add(this);
    }

    @Override
    protected void play() {
        if (round == null) {
            return;
        }
        if (!Room.contains(round.arena().toRoom(middle()), -1)) {
            // pushed out of the world by something: counted, or the wave would never end
            hurt(Float.MAX_VALUE, Harm.Cause.FALL, null);
            return;
        }
        if (breaksIn >= 0 && breaksIn-- == 0) {
            hurt(Float.MAX_VALUE, Harm.Cause.FALL, round.turnedBy());
            return;
        }
        hunt(givenUp ? null : prey());
    }

    void breakIn(int ticks) {
        breaksIn = ticks;
    }

    /** Whether the game is over and it has nobody to hunt. */
    public boolean hasGivenUp() {
        return givenUp;
    }

    /** The nearest player on their feet. */
    @Nullable
    private KitComponent prey() {
        Vector3d at = middle();
        return round.kits().stream()
                .filter(KitComponent::isUp)
                .min(Comparator.comparingDouble(kit -> Mark.over(kit.hostEntity(), 1).distanceSquared(at)))
                .orElse(null);
    }

    /** The game is over: it stays where it is and harms nobody. */
    void giveUp() {
        givenUp = true;
        markStateDirty();
    }

    protected void act(Act act) {
        if (this.act != act) {
            this.act = act;
            markStateDirty();
        }
    }

    public Act act() {
        return act;
    }

    public float health() {
        return Math.max(0f, health);
    }

    /** Server. {@code by} is who gets the credit, or null. */
    public void hurt(float damage, Harm.Cause cause, @Nullable ServerPlayer by) {
        if (round == null || health <= 0f || damage <= 0f) {
            return;
        }
        health -= damage;
        markStateDirty();
        Vector3d at = middle();
        round.arena().cue(Cue.FOE_HURT, at, at, hostEntity(), Math.min(damage, 999f));
        if (health <= 0f) {
            die(cause, by);
        }
    }

    /** It goes to pieces, and is gone. */
    protected void die(Harm.Cause cause, @Nullable ServerPlayer by) {
        health = 0f;
        float force = switch (cause) {
            case SHOT -> 2.6f;
            case FALL -> 4.5f;
            case CRUSHED -> 5f;
            case BURST -> 7f;
        };
        round.arena().cue(Cue.BROKEN, middle(), new Vector3d(velocity()), hostEntity(), force);
        round.killed(this, cause, by);
        hostEntity().discard();
    }

    boolean mayBeKnocked() {
        long now = hostEntity().level().getGameTime();
        if (now - knockedAt < KNOCKED) {
            return false;
        }
        knockedAt = now;
        return true;
    }

    public Vector3d middle() {
        return feet().add(head()).mul(0.5);
    }

    @Override
    public boolean isThere() {
        return hostEntity() != null && !hostEntity().isRemoved() && health > 0f;
    }
}
