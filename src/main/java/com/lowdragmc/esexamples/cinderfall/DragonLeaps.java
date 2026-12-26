package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.movement.layered.MontageRootMotionMove;
import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitDelayTask;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.camera.CameraShakes;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * The dragon's moves that leave the ground, or come back to it. The take has the whole way of the body: it flies
 * ({@code es:flying}) for as long as its feet are off the ground, as walking would not let it rise, and falls from where
 * it touches down. Where one ends on somebody, the last of its way is bent to end there ({@link #STRIKE}, the target of
 * the montage's Motion Warp window): where they are going as it commits itself, and not after.
 */
public final class DragonLeaps {

    /** The warp target each of these ends on. */
    public static final String STRIKE = "strike";

    // ---- when, seconds into the takes (tools/cinderfall/dreadmaw_moves.py)

    /** From here on it no longer follows whom it leaps at. */
    public static final float POUNCE_COMMITS = 0.65f;

    public static final float POUNCE_LEAVES = 0.80f;
    public static final float POUNCE_LANDS = 1.42f;
    public static final float LEAP_BACK_LANDS = 1.26f;
    /** A second and more before it lands: time to be gone from there. */
    public static final float DIVE_COMMITS = 0.95f;

    public static final float DIVE_LANDS = 2.02f;
    public static final float COME_DOWN_LANDS = 1.72f;
    /** Well up by then. */
    private static final float TAKE_OFF_FLIES = 1.5f;

    // ---- where

    /**
     * Its forefeet are so far ahead of the middle of it: that much short of them it comes down, and that much ahead of
     * it is the middle of what it strikes. Blocks.
     */
    public static final float FOREFEET = 4.2f;

    /** How far round its forefeet a pounce and a dive strike. */
    public static final float POUNCE_REACH = 4.5f;

    public static final float DIVE_REACH = 6.5f;

    /** The nearest and the furthest it comes down from where it left, along the ground. */
    private static final float POUNCE_LEAST = 3f;

    private static final float POUNCE_MOST = 15f;
    /** Up or down. */
    private static final float POUNCE_CLIMBS = 3f;

    /** So far back a leap back takes it, the take's own way, and so far under it there there has to be a floor. */
    private static final float LEAP_BACK_FAR = 10.4f;

    private static final double FOOTING = 3;

    private static final float DIVE_LEAST = 5f;
    private static final float DIVE_MOST = 26f;
    /** How much of the way they would make till then it leads them by. */
    private static final float LEADS_BY = 0.6f;

    /** Its home is come down on from no further off than this; from further, it comes down where it is. */
    private static final float OVER_HOME = 7f;
    /** And no further than this. */
    private static final double COMES_DOWN_MOST = 48;

    /** Plays where a dive is about to come down, as soon as that is settled. */
    public static final GameplayTag DIVE_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".dreadmaw.dive");

    /** Off the ground, so the ground does not cover it. */
    private static final double MARK_OVER = 0.1;

    /** Felt by whoever is near as it lands. */
    static final CameraShake THUD = CameraShake.builder()
            .duration(0.6f)
            .blend(0.01f, 0.45f)
            .frequency(17f)
            .position(0.03f, 0.09f, 0f)
            .rotation(1.5f, 0.6f, 0.9f)
            .build();

    private static final float FELT_WITHIN = 8f;
    private static final float FELT_UP_TO = 30f;

    private DragonLeaps() {}

    /** {@code shake} on the camera of everybody near {@code self}, less the further off they are. On the server. */
    static void felt(@Nullable LivingEntity self, CameraShake shake, float much) {
        if (much > 0f && self != null && self.level() instanceof ServerLevel level) {
            CameraShakes.playAt(level, self.position(), shake, FELT_WITHIN, FELT_UP_TO, much);
        }
    }

    @Nullable
    static LivingEntity host(AbilityActivation run) {
        return run.system().hostEntity() instanceof LivingEntity living ? living : null;
    }

    @Nullable
    static MovementComponent mover(AbilityActivation run) {
        LivingEntity self = host(run);
        return self == null ? null : ESEntityRuntime.find(self, MovementComponent.class);
    }

    @Nullable
    static MotionWarpingComponent warping(AbilityActivation run) {
        LivingEntity self = host(run);
        return self == null ? null : ESEntityRuntime.find(self, MotionWarpingComponent.class);
    }

    /** {@code then} so long into the run, unless it is over by then. */
    static void after(AbilityActivation run, float seconds, Runnable then) {
        if (seconds <= 0f) {
            then.run();
            return;
        }
        WaitDelayTask wait = WaitDelayTask.waitDelay(run, seconds);
        wait.onFinish.add(done -> then.run());
        run.beginTask(wait);
    }

    /** Whether there is dry floor under {@code at}, the blocks' or a model's, no more than {@code within} down. */
    static boolean hasFloor(LivingEntity self, Vec3 at, double within) {
        HitResult floor = Collision.trace(self.level(), at.add(0, 0.5, 0), at.subtract(0, within, 0))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(self)
                .single();
        return floor != null && floor.blocking() && isDry(self, at) && isDry(self, floor.impactPoint().add(0, 0.05, 0));
    }

    private static boolean isDry(LivingEntity self, Vec3 at) {
        return self.level().getFluidState(BlockPos.containing(at)).isEmpty();
    }

    /** Whether it is up in the air: about to leap it is on its wings before its feet leave the ground. */
    static boolean isAloft(LivingEntity self) {
        CharacterMovementComponent mover = ESEntityRuntime.find(self, CharacterMovementComponent.class);
        return mover != null && mover.isAirborne() && !hasFloor(self, self.position(), 1);
    }

    /** Down to the ground, if it was on its wings or about to be. */
    static void offItsWings(LivingEntity self) {
        CharacterMovementComponent mover = ESEntityRuntime.find(self, CharacterMovementComponent.class);
        if (mover != null && mover.isAirborne()) {
            mover.queueNextMode(MovementModes.FALLING);
        }
    }

    /** Whether a leap back ends on its own ground, and on a floor. */
    private static boolean hasRoomBehind(LivingEntity self) {
        Vec3 to = self.position().subtract(Vec3.directionFromRotation(0f, self.yBodyRot).scale(LEAP_BACK_FAR));
        LairComponent lair = ESEntityRuntime.find(self, LairComponent.class);
        return (lair == null || lair.within(to, 0f).equals(to)) && hasFloor(self, to, FOOTING);
    }

    static GameplayAbility pounce() {
        return new Leap(DragonMoves.POUNCE.montage(), null, POUNCE_COMMITS,
                (self, prey) -> level(self, onto(
                        self, prey, POUNCE_LANDS - POUNCE_COMMITS, POUNCE_LEAST, POUNCE_MOST, POUNCE_LEAST)),
                null, POUNCE_LANDS, 0.7f);
    }

    static GameplayAbility leapBack() {
        return new Leap(DragonMoves.LEAP_BACK.montage(), DragonLeaps::hasRoomBehind, 0f, null, null, LEAP_BACK_LANDS, 0.35f);
    }

    static GameplayAbility takeOff() {
        return new Leap(DragonMoves.TAKE_OFF.montage(), null, 0f, null, null, 0f, 0f);
    }

    /** Asleep up on its perch one moment, off it the next. */
    static GameplayAbility springUp() {
        return new Leap(DragonMoves.SPRING_UP_MONTAGE, null, 0f, null, null, 0f, 0f);
    }

    static GameplayAbility dive() {
        return new Leap(DragonMoves.DIVE.montage(), null, DIVE_COMMITS,
                (self, prey) -> onto(self, prey, DIVE_LANDS - DIVE_COMMITS, DIVE_LEAST, DIVE_MOST, 0f),
                DIVE_CUE, DIVE_LANDS, 1.2f);
    }

    static GameplayAbility comeDown() {
        return new Leap(DragonMoves.COME_DOWN_MONTAGE, null, 0f, DragonLeaps::home, null, COME_DOWN_LANDS, 0.35f);
    }

    /** Where the body is to be, and the way it is to face. */
    private record Spot(Vec3 place, float yaw) {}

    @FunctionalInterface
    private interface Aim {
        /** Null for nowhere in particular: the take's own way. */
        @Nullable
        Spot at(LivingEntity self, @Nullable LivingEntity prey);
    }

    /**
     * Its forefeet on {@code prey}, by where they are going, and no further out than it roams; or than {@code further}
     * from where it is, as it may have walked out there after them.
     */
    @Nullable
    private static Spot onto(
            LivingEntity self, @Nullable LivingEntity prey, float seconds, float least, float most, float further) {
        if (prey == null) {
            return null;
        }
        Vec3 way = prey.getKnownMovement().multiply(1, 0, 1).scale(20 * seconds * LEADS_BY);
        Vec3 to = prey.position().add(way).subtract(self.position()).multiply(1, 0, 1);
        double far = to.length();
        Vec3 ahead = far < 1e-3 ? Vec3.directionFromRotation(0f, self.yBodyRot) : to.scale(1 / far);
        Vec3 place = self.position().add(ahead.scale(Mth.clamp(far - FOREFEET, least, most)));
        LairComponent lair = ESEntityRuntime.find(self, LairComponent.class);
        if (lair != null) {
            double out = self.position().subtract(lair.centre()).horizontalDistance();
            place = lair.within(place, (float) Math.min(0, lair.roamRadius() - out - further));
        }
        return new Spot(new Vec3(place.x, prey.getY(), place.z), (float) Math.toDegrees(Mth.atan2(-ahead.x, ahead.z)));
    }

    /** No higher and no lower than a leap goes: whoever is up on something it leaps under. */
    @Nullable
    private static Spot level(LivingEntity self, @Nullable Spot spot) {
        if (spot == null) {
            return null;
        }
        Vec3 place = spot.place();
        double height = Mth.clamp(place.y, self.getY() - POUNCE_CLIMBS, self.getY() + POUNCE_CLIMBS);
        return new Spot(new Vec3(place.x, height, place.z), spot.yaw());
    }

    /** Where it lives, the way it lies there; from too far off it, the floor it is over. */
    @Nullable
    private static Spot home(LivingEntity self, @Nullable LivingEntity prey) {
        LairComponent lair = ESEntityRuntime.find(self, LairComponent.class);
        if (lair == null) {
            return null;
        }
        Vec3 home = lair.home();
        return home.subtract(self.position()).horizontalDistance() > OVER_HOME
                ? under(self)
                : new Spot(home, lair.homeYaw());
    }

    @Nullable
    private static Spot under(LivingEntity self) {
        HitResult floor = Collision.trace(self.level(), self.position(), self.position().subtract(0, COMES_DOWN_MOST, 0))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(self)
                .single();
        if (floor == null || !floor.blocking()) {
            return null;
        }
        return new Spot(new Vec3(self.getX(), floor.impactPoint().y, self.getZ()), self.yBodyRot);
    }

    /**
     * @param montage what it plays
     * @param room    whether there is room for it from where the body is; null for anywhere
     * @param commits seconds in: where it ends is settled then, by {@code aim}
     * @param aim     null for the take's own way
     * @param mark    played on the ground its forefeet will come down on, once that is settled; null for nothing
     * @param lands   seconds in; 0 for one that leaves it up in the air
     * @param thud    how much its landing is felt
     */
    private record Leap(
            @ESAssetRef(ESAssetKinds.MONTAGE_ID) String montage,
            @Nullable Predicate<LivingEntity> room,
            float commits,
            @Nullable Aim aim,
            @Nullable GameplayTag mark,
            float lands,
            float thud)
            implements GameplayAbility {

        @Override
        public void preload(PreloadContext context) {
            context.cue(mark);
        }

        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            LivingEntity self = host(source);
            return room == null || self != null && room.test(self);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            MovementComponent mover = mover(run);
            if (mover == null || !run.commitAbility()) {
                run.end(true);
                return;
            }
            mover.queueNextMode(MovementModes.FLYING);
            PlayMontageAndWaitTask playing =
                    DragonMoves.montageTask(run, montage, "", true, MoveMixMode.OVERRIDE_ALL);
            playing.onCompleted.add(event -> run.end(false));
            playing.onInterrupted.add(event -> run.end(true));
            playing.onCancelled.add(event -> run.end(true));
            if (aim != null) {
                // whatever it aimed at last is nothing to this one
                MotionWarpingComponent warping = warping(run);
                if (warping != null) {
                    warping.removeWarpTarget(STRIKE);
                }
                after(run, commits, () -> settle(run));
            }
            if (lands > 0f) {
                after(run, lands, () -> land(run, mover));
            } else {
                after(run, TAKE_OFF_FLIES, () -> fliesOn(mover));
            }
            run.beginTask(playing);
        }

        /** Over, a montage's travel leaves the body at rest: this one leaves it going as it goes, for the flight to take over. */
        private static void fliesOn(MovementComponent mover) {
            // the one it runs: the mover's own look-up hands out a copy
            MontageRootMotionMove travel = mover.state().layered.findActive(MontageRootMotionMove.class);
            if (travel != null) {
                travel.finish.maintain();
            }
        }

        private void settle(AbilityActivation run) {
            LivingEntity self = host(run);
            MotionWarpingComponent warping = warping(run);
            LairComponent lair = self == null ? null : ESEntityRuntime.find(self, LairComponent.class);
            Spot spot = self == null ? null : aim.at(self, lair == null ? null : lair.target());
            if (spot == null || warping == null) {
                return;
            }
            Vec3 place = spot.place();
            warping.addOrUpdateWarpTargetFromLocationAndYaw(STRIKE, place.x, place.y, place.z, spot.yaw());
            if (mark != null) {
                Vec3 at = place.add(Vec3.directionFromRotation(0f, spot.yaw()).scale(FOREFEET));
                run.system().executeGameplayCue(mark, new GameplayCueParameters(1f, 0f, EffectContext.NONE,
                        new Vector3d(at.x, at.y + MARK_OVER, at.z), new Vector3d(0, 1, 0), 1, 1,
                        null, null, null, null, null));
            }
        }

        private void land(AbilityActivation run, MovementComponent mover) {
            mover.queueNextMode(MovementModes.FALLING);
            felt(host(run), THUD, thud);
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            fallsIfCut(run, cancelled);
        }
    }

    /** Cut short in the air it falls. */
    static void fallsIfCut(AbilityActivation run, boolean cancelled) {
        MovementComponent mover = mover(run);
        if (cancelled && mover != null) {
            mover.queueNextMode(MovementModes.FALLING);
        }
    }
}
