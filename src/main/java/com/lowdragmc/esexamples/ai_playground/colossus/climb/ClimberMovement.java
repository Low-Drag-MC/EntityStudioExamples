package com.lowdragmc.esexamples.ai_playground.colossus.climb;

import com.lowdragmc.entitystudio.core.movement.CharacterMoveBlock;
import com.lowdragmc.entitystudio.core.movement.ModeTable;
import com.lowdragmc.entitystudio.core.movement.MoveExecutor;
import com.lowdragmc.entitystudio.core.movement.MoveInput;
import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.movement.MoverTags;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.core.movement.ProposedMove;
import com.lowdragmc.entitystudio.core.movement.instant.ApplyVelocityEffect;
import com.lowdragmc.entitystudio.core.movement.instant.TeleportEffect;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementRole;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climber;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Tuning;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Want;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Ground;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Moves a player in the arena: on the ground and in the air as everywhere, and over the giant ({@link Climber}). Their
 * place there is kept in the bone's own space, and each of their ticks is run against the giant as they saw it, so
 * neither the giant's walking nor a slow line moves them on it.
 */
public final class ClimberMovement extends CharacterMovementComponent {

    public static final String TYPE = ColossusExample.NS + ":mover";

    /** How far back, and ahead of its own, the server lets a player's giant be. */
    private static final int PAST = 20;

    private static final int AHEAD = 4;

    /** Further from where the giant had them than this, they have been moved by something else. */
    private static final float ELSEWHERE = 2f;

    @Nullable
    private transient Climber climber;

    @Nullable
    private transient ArenaComponent arena;

    /** What the tick being run is of: worked out as each begins, a replayed one's too. */
    private final transient Want want = new Want();

    private transient int tick;

    private final transient Quaternionf drawn = new Quaternionf();
    private final transient Quaternionf drawnBefore = new Quaternionf();
    private transient boolean tilted;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected ModeTable buildModes(ModeTable table) {
        return super.buildModes(table)
                .put(new BesideGiant.OnFoot(this))
                .put(new BesideGiant.InAir(this))
                .put(new OnGiant(this, OnGiant.STAND, MoverTags.IS_ON_GROUND))
                .put(new OnGiant(this, OnGiant.CLIMB, MoverTags.IS_CLIMBING));
    }

    /** Where they are on the giant, how strong, and what they do. Not to be changed by who reads it. */
    public Climb climb() {
        ClimbBlock block = state.peek(ClimbBlock.TYPE);
        return block == null ? ClimbBlock.TYPE.defaults().climb : block.climb;
    }

    @Nullable
    public ArenaComponent arena() {
        return arena == null || arena.hostEntity() == null ? null : arena; // it may be gone since the last tick
    }

    /** The giant's tick the body is drawn at here: that of the last request run, or for somebody else the present one. */
    int giantTick() {
        return role() == MovementRole.SIMULATED && arena != null ? arena.clock() : climb().tick;
    }

    private void findArena() {
        KitComponent kit = owner() == null ? null : owner().getComponent(KitComponent.class);
        ArenaComponent found = kit == null ? null : kit.arena();
        if (found != null && !found.isReady()) {
            found = null;
        }
        if (found != arena) {
            arena = found;
            climber = found == null ? null : new Climber(found);
        }
    }

    @Override
    protected void onPreSimulationTick(MoveInput input) {
        findArena();
        if (arena == null) {
            super.onPreSimulationTick(input);
            return;
        }
        Climb c = state.block(ClimbBlock.TYPE).climb;
        ClimbIntent asked = input.peekIntentBlock(ClimbIntent.TYPE);
        want.copyFrom(asked == null ? ClimbIntent.TYPE.defaults().want : asked.want);
        tick = asked == null ? Math.max(c.tick + 1, arena.clock() - PAST) : asked.tick;
        if (role() == MovementRole.AUTHORITY) {
            tick = Math.clamp(tick, arena.clock() - PAST, arena.clock() + AHEAD);
        }
        if (c.tick == 0 || tick - c.tick > 2 * PAST) {
            c.tick = tick - 1; // the first, or after a long silence
        }
        if (c.on() && climber.stands(c).distance(inArena()) > ELSEWHERE) {
            climber.throwOff(c); // something else has put them there
            c.cooldown = 0;
        }
        struck(c);
        if (!c.on()) {
            super.onPreSimulationTick(input);
        }
    }

    /** What the giant has done to them since their last tick. */
    private void struck(Climb c) {
        Vector3f feet = inArena();
        boolean braced = want.hold && c.grip > 0f;
        Blows.Blow blow = arena.blows()
                .against(new Blows.Whom(feet, c.on(), braced, c.roll > 0, c.blow), c.tick, tick);
        if (blow == null) {
            return;
        }
        Blows.take(c, blow);
        if (c.on() && !blow.loosens()) {
            return;
        }
        climber.throwOff(c);
        Vector3f v = blow.throwing();
        queueInstantEffect(ApplyVelocityEffect.of(v.x, v.y, v.z).forcing(MovementModes.FALLING));
    }

    /** Server: struck down, and up again at the edge of the arena they were nearest to. */
    public void restart() {
        Vector3f at = inArena();
        at.y = 0f;
        if (at.lengthSquared() < 0.01f) {
            at.set(0f, 0f, 1f);
        }
        at.normalize(Ground.RADIUS - 5f);
        Climb c = state.block(ClimbBlock.TYPE).climb;
        climber.throwOff(c);
        c.grip = Tuning.GRIP;
        c.roll = 0;
        Vec3 origin = arena.origin();
        queueInstantEffect(TeleportEffect.to(origin.x + at.x, origin.y + 0.1, origin.z + at.z));
        queueInstantEffect(ApplyVelocityEffect.of(0f, 0f, 0f).forcing(MovementModes.FALLING));
    }

    private Vector3f inArena() {
        Vec3 origin = arena.origin();
        return new Vector3f(
                (float) (state.locationX() - origin.x),
                (float) (state.locationY() - origin.y),
                (float) (state.locationZ() - origin.z));
    }

    /** Puts the body where the climber has worked out, through whatever is there: on the giant only the giant counts. */
    private void go(MoveExecutor executor, MoveExecutor.SweepResult scratch) {
        Vec3 origin = arena.origin();
        Vector3f way = new Vector3f(
                (float) (origin.x + climber.feet.x - state.locationX()),
                (float) (origin.y + climber.feet.y - state.locationY()),
                (float) (origin.z + climber.feet.z - state.locationZ()));
        Entity body = hostEntity();
        boolean passes = body.noPhysics;
        body.noPhysics = true;
        try {
            scratch.reset();
            executor.sweep(way, scratch);
        } finally {
            body.noPhysics = passes;
        }
        body.fallDistance = 0f;
    }

    /** One tick on the giant. */
    void ride(
            MoveState state,
            MoveInput input,
            ProposedMove proposed,
            MoveExecutor executor,
            MoveExecutor.SweepResult scratch) {
        CharacterMoveBlock legs = state.block(CharacterMoveBlock.TYPE);
        Climb c = state.block(ClimbBlock.TYPE).climb;
        still(proposed);
        if (climber == null || !c.on()) {
            c.phase = Climb.Phase.OFF;
            legs.grounded = false;
            proposed.requestMode(MovementModes.FALLING, input.dt);
            return;
        }
        climber.step(c, want, tick);
        go(executor, scratch);
        if (climber.left == Climber.Left.NO) {
            stay(legs, c, proposed);
            return;
        }
        legs.grounded = false;
        state.velocity.set(climber.velocity);
        faceAs(climber.body);
        boolean ground = climber.left == Climber.Left.GROUND;
        proposed.requestMode(ground ? MovementModes.WALKING : MovementModes.FALLING, 0f);
    }

    private void stay(CharacterMoveBlock legs, Climb c, ProposedMove proposed) {
        legs.land(1f);
        legs.groundNormal.set(0f, 1f, 0f);
        state.velocity.set(climber.own);
        faceAs(climber.body);
        boolean stands = c.phase == Climb.Phase.STAND;
        hostEntity().setOnGround(stands);
        proposed.requestMode(stands ? OnGiant.STAND : OnGiant.CLIMB, 0f);
    }

    private static void still(ProposedMove proposed) {
        proposed.angularYaw = 0f;
        proposed.angularPitch = 0f;
        proposed.angularRoll = 0f;
    }

    private void faceAs(Quaternionf body) {
        Vector3f front = body.transform(new Vector3f(0f, 0f, -1f));
        if (Math.abs(front.y) > 0.8f) {
            body.transform(front.set(0f, front.y < 0f ? 1f : -1f, 0f));
        }
        if (front.x * front.x + front.z * front.z > 1e-4f) {
            state.yaw = Orientation.yawOf(front.x, front.z);
        }
        state.pitch = 0f;
        state.roll = 0f;
    }

    /** Before a tick on the ground or in the air. */
    void beforeFree(MoveState state, MoveInput input, ProposedMove proposed, boolean air) {
        if (climber == null) {
            return;
        }
        Climb c = state.block(ClimbBlock.TYPE).climb;
        c.phase = Climb.Phase.OFF;
        Vector3f rolling = climber.roll(c, want, air);
        float most = rolling != null || air || c.charge == 0 && c.recover == 0 ? Float.MAX_VALUE : Tuning.RAISED_SPEED;
        float level = (float) Math.sqrt(proposed.velocity.x * proposed.velocity.x + proposed.velocity.z * proposed.velocity.z);
        if (rolling != null) {
            proposed.velocity.x = rolling.x;
            proposed.velocity.z = rolling.z;
        } else if (level > most) {
            proposed.velocity.x *= most / level;
            proposed.velocity.z *= most / level;
        }
        proposed.delta.x = proposed.velocity.x * input.dt;
        proposed.delta.z = proposed.velocity.z * input.dt;
    }

    /** And after it: lands them, takes hold of the giant, or keeps them out of it. */
    void afterFree(
            MoveState state,
            MoveInput input,
            ProposedMove proposed,
            MoveExecutor executor,
            MoveExecutor.SweepResult scratch,
            float falling) {
        if (climber == null) {
            return;
        }
        CharacterMoveBlock legs = state.block(CharacterMoveBlock.TYPE);
        Climb c = state.block(ClimbBlock.TYPE).climb;
        Vector3f at = inArena();
        if (falling > 0f && legs.grounded) {
            climber.land(c, want, falling, Ground.soft(at.x, at.z) != null);
        }
        if (climber.meet(c, want, tick, at, state.velocity, !legs.grounded)) {
            if (climber.impact > 0f && c.phase == Climb.Phase.STAND) {
                climber.land(c, want, climber.impact, false);
                c.roll = 0;
            }
            go(executor, scratch);
            stay(legs, c, proposed);
            return;
        }
        state.velocity.set(climber.velocity);
        if (climber.push.lengthSquared() > 0f) {
            boolean stood = legs.grounded;
            scratch.reset();
            executor.sweep(climber.push, scratch);
            scratch.onGround |= stood;
        }
    }

    // ---- how it is drawn ----

    @Override
    public void updateTick(float deltaSeconds) {
        super.updateTick(deltaSeconds);
        if (level() == null || !level().isClientSide()) {
            return;
        }
        findArena();
        Climb c = climb();
        Quaternionf upright = Orientation.toRotation(state.yaw, state.pitch, state.roll, new Quaternionf());
        drawnBefore.set(tilted ? drawn : upright);
        if (arena != null && c.on()) {
            hostEntity().setOnGround(c.phase == Climb.Phase.STAND); // for who watches: no mode sets it there
            drawn.set(arena.frame(giantTick()).turn[c.bone]).mul(c.turn).normalize();
            tilted = true;
        } else if (tilted) {
            drawn.slerp(upright, 0.35f).normalize();
            tilted = Math.abs(drawn.dot(upright)) < 0.9995f;
        }
    }

    /** Along the giant's side while on it, and back upright over some ticks after. */
    @Override
    public Quaternionf renderLocalOrientation(float partialTicks, Quaternionf dest) {
        if (!tilted) {
            return super.renderLocalOrientation(partialTicks, dest);
        }
        drawnBefore.slerp(drawn, partialTicks, dest);
        return Orientation.asBody(new Quaternionf(dest), dest);
    }
}
