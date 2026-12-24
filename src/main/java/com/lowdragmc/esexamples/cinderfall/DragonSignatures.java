package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.effects.GameplayCueEvent;
import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataHandle;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitGameplayTagRemovedTask;
import com.lowdragmc.entitystudio.runtime.ability.tasks.WaitMovementModeChangeTask;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.combat.AttackExclusion;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueManager;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueNotify;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * What the dragon's fight is remembered by: its poise breaking and the time it lies there, its catching fire half way
 * through, and the one great move of each half, both made with the arena ({@link CourtComponent}): along the ground and,
 * with luck, into a stone; and under the fire of the great head, with only its own wings to stand behind.
 *
 * <p>Times are seconds into the takes ({@code tools/cinderfall/dreadmaw_moves.py}).
 */
public final class DragonSignatures {

    private DragonSignatures() {}

    static void register() {
        GameplayCueManager.register(LANCE_CUE, new LaneCue());
    }

    /** Dead or gone to rest: its ground is as it was before. Whoever it called goes too ({@link RetinueComponent}). */
    static void fightIsOver(LivingEntity self) {
        LairComponent lair = ESEntityRuntime.find(self, LairComponent.class);
        CourtComponent court = lair == null ? null : lair.court();
        if (court != null) {
            court.restore();
        }
    }

    // ---- its poise broken

    /** On it while its poise is emptied by what it ran into, so that its collapse begins there. */
    private static final GameplayTag CRASHED = GameplayTag.of("state.dreadmaw.crashed");

    public static final float COLLAPSE_SECONDS = 1.6f;
    public static final float CRASH_SECONDS = 1.7f;
    /** Thrown back off the stone, it is down on its feet again by then. */
    private static final float CRASH_LANDS = 0.62f;

    /** Falling, it goes down there if it has not landed by then: there may be no ground. */
    private static final float FALLS_AT_MOST = 6f;

    static GameplayAbility collapse() {
        return new Collapse();
    }

    /**
     * Down it goes, out of the air first if that is where it was, and lies there for as long as its poise is broken
     * ({@link DragonMoves#BROKEN_EFFECT}). Then it gets up.
     */
    private static final class Collapse implements GameplayAbility {
        private boolean falling;
        private boolean lies;
        private boolean mended;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DragonMoves.COLLAPSE_MONTAGE);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            LivingEntity self = DragonLeaps.host(run);
            CharacterMovementComponent mover =
                    self == null ? null : ESEntityRuntime.find(self, CharacterMovementComponent.class);
            if (mover == null || !run.commitAbility()) {
                run.end(true);
                return;
            }
            boolean crashed = run.system().hasTag(CRASHED);
            falling = !crashed && DragonLeaps.isAloft(self);
            mover.queueNextMode(crashed ? MovementModes.FLYING : MovementModes.FALLING);
            DragonMoves.endsWith(run, crashed
                    ? DragonMoves.montageTask(run, DragonMoves.COLLAPSE_MONTAGE, DragonMoves.SECTION_CRASH, true,
                            MoveMixMode.OVERRIDE_ALL)
                    : DragonMoves.montageTask(run, DragonMoves.COLLAPSE_MONTAGE,
                            falling ? DragonMoves.SECTION_FALL : DragonMoves.SECTION_COLLAPSE, true));
            if (crashed) {
                DragonLeaps.after(run, CRASH_LANDS, () -> mover.queueNextMode(MovementModes.FALLING));
                DragonLeaps.after(run, CRASH_SECONDS, () -> lies(run));
            } else if (falling) {
                WaitMovementModeChangeTask landing =
                        WaitMovementModeChangeTask.createWaitMovementModeChange(run, MovementModes.WALKING);
                landing.onChange.add(change -> comesDown(run));
                run.beginTask(landing);
                DragonLeaps.after(run, FALLS_AT_MOST, () -> comesDown(run));
            } else {
                DragonLeaps.after(run, COLLAPSE_SECONDS, () -> lies(run));
            }
            WaitGameplayTagRemovedTask mends = WaitGameplayTagRemovedTask.waitGameplayTagRemove(
                    run, EsGameplayTags.STATE_POISE_BROKEN, null, true);
            mends.removed.add(gone -> {
                mended = true;
                rises(run);
            });
            run.beginTask(mends);
        }

        private void comesDown(AbilityActivation run) {
            if (falling) {
                falling = false;
                DragonLeaps.felt(DragonLeaps.host(run), DragonLeaps.THUD, 1f);
                run.montageJumpToSection(DragonMoves.SECTION_COLLAPSE);
                DragonLeaps.after(run, COLLAPSE_SECONDS, () -> lies(run));
            }
        }

        private void lies(AbilityActivation run) {
            lies = true;
            rises(run);
        }

        private void rises(AbilityActivation run) {
            if (lies && mended) {
                run.montageJumpToSection(DragonMoves.SECTION_RISE);
            }
        }
    }

    // ---- its second phase

    /** Its wings flung open, and it is on fire. */
    public static final float KINDLE_BURSTS = 2.45f;
    /** Its fire at the sky: whom it calls comes up out of the ground. */
    private static final float KINDLE_CALLS = 3.2f;

    private static final CameraShake ROAR = CameraShake.builder()
            .duration(2.4f)
            .blend(0.05f, 1.2f)
            .frequency(14f)
            .position(0.03f, 0.05f, 0f)
            .rotation(1f, 0.6f, 0.9f)
            .build();

    static GameplayAbility kindle() {
        return new Kindle();
    }

    /** It catches fire, and is so until it rests ({@link DragonMoves#ABLAZE_EFFECT}). */
    private static final class Kindle implements GameplayAbility {
        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DragonMoves.KINDLE_MONTAGE);
            context.asset(ESAssetKinds.EFFECT, DragonMoves.ABLAZE_EFFECT);
            context.cue(RetinueComponent.CUE);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            if (!run.commitAbility()) {
                run.end(true);
                return;
            }
            DragonLeaps.after(run, KINDLE_BURSTS, () -> {
                run.applyGameplayEffectToOwner(
                        GameplayAssets.get(ESAssetKinds.EFFECT, run.system(), DragonMoves.ABLAZE_EFFECT), 1, 1);
                DragonLeaps.felt(DragonLeaps.host(run), ROAR, 1.4f);
            });
            DragonLeaps.after(run, KINDLE_CALLS, () -> {
                LivingEntity self = DragonLeaps.host(run);
                RetinueComponent retinue = self == null ? null : ESEntityRuntime.find(self, RetinueComponent.class);
                if (retinue != null) {
                    retinue.summon();
                }
            });
            DragonMoves.play(run, DragonMoves.KINDLE_MONTAGE);
        }
    }

    // ---- along the ground, from the air

    /** It hangs over the floor and turns after them until here; from then on its way is settled, and shown. */
    public static final float LANCE_LOCKS = 2.6f;

    public static final float LANCE_STRIKES = 3.8f;
    public static final float LANCE_LANDS = 5f;

    /** Half as wide as the way it cuts, blocks. */
    public static final float LANE_HALF_WIDTH = 2.7f;
    /** From the middle of it to the end of its jaws, laid out for the strike. */
    static final float JAWS = 9f;
    /** Aimed past a stone by no more than this it goes for the stone. */
    static final float SNAPS_WITHIN = 2.2f;
    /** From the middle of a stone to its face. */
    private static final float STONE_THICK = 1f;

    /** So far on from where it began it takes aim, blocks. */
    private static final float DIVES_AHEAD = 4.5f;
    /** The shortest way from there worth its while: nearer the edge of its ground than that it does something else. */
    private static final float LANE_LEAST = 9.5f;
    /** The same with a stone at the end of it, which is worth more. */
    private static final float LANE_LEAST_TO_STONE = 5f;

    private static final float LANE_MOST = 36f;
    /** It slides so far on after it has touched down. */
    private static final float SLIDES = 3.6f;

    /** Shows its way along the ground: from where, the way there, and how far, as the cue's magnitude. */
    public static final GameplayTag LANCE_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".dreadmaw.lance");

    /** The effect {@link #LANCE_CUE} plays, and how long the way is that it is drawn for. */
    public static final String LANE_FX = CinderfallExample.NS + ":dreadmaw/lane_mark";

    public static final float LANE_FX_LENGTH = 24f;
    /** Where the lane starts to show, ahead of where the dragon hangs. */
    private static final float LANE_SHOWS_FROM = 3f;

    private static final double MARK_OVER = 0.08;

    static GameplayAbility lance() {
        return new Lance();
    }

    /**
     * Its way along the ground.
     *
     * @param ahead  the way it goes, one long
     * @param length to the end of its jaws as it lands
     * @param stone  the stone at the end of it, or −1
     */
    private record Lane(Vec3 from, Vec3 ahead, float length, int stone) {

        /**
         * From {@code self}, once it is {@code on} blocks further the way it faces, at {@code prey}: through them to
         * the edge of its ground, or to a stone behind them it would go close by.
         */
        static Lane at(
                LivingEntity self, float on, LivingEntity prey, LairComponent lair, @Nullable CourtComponent court) {
            Vec3 faces = Vec3.directionFromRotation(0f, self.yBodyRot);
            Vec3 from = new Vec3(self.getX(), floorUnder(prey).y, self.getZ()).add(faces.scale(on));
            Vec3 to = prey.position().subtract(from).multiply(1, 0, 1);
            double far = to.length();
            Vec3 ahead = far < 1 ? faces : to.scale(1 / far);
            int stone = -1;
            double least = SNAPS_WITHIN;
            double behind = Math.max(far, LANE_LEAST_TO_STONE + JAWS + STONE_THICK);
            for (int i = 0; court != null && i < court.stoneCount(); i++) {
                Vec3 off = court.stoneAt(i).subtract(from).multiply(1, 0, 1);
                double aside = Math.abs(off.x * ahead.z - off.z * ahead.x);
                if (court.stone(i) != CourtComponent.Stone.BROKEN && off.dot(ahead) > behind && aside <= least) {
                    least = aside;
                    stone = i;
                }
            }
            if (stone >= 0) {
                Vec3 off = court.stoneAt(stone).subtract(from).multiply(1, 0, 1);
                double length = off.length();
                return new Lane(from, off.scale(1 / length), (float) length - STONE_THICK, stone);
            }
            // where the way leaves the circle it comes down in
            Vec3 middle = lair.centre().subtract(from).multiply(1, 0, 1);
            double along = middle.dot(ahead);
            double radius = Math.max(0, lair.roamRadius() - SLIDES);
            double inside = radius * radius - middle.lengthSqr() + along * along;
            double edge = inside <= 0 ? 0 : along + Math.sqrt(inside);
            return new Lane(from, ahead, (float) Mth.clamp(edge, 0, LANE_MOST) + JAWS, -1);
        }

        boolean isWorthIt() {
            return stone >= 0 || length - JAWS >= LANE_LEAST;
        }
    }

    /**
     * Down out of the air to just over the floor, its wings holding it there while it takes aim; then low along the
     * ground at somebody, right across the arena. The stones round the floor show themselves as it aims. Whoever has one
     * behind them as its way is settled brings it up: the dragon runs into it, and its poise is gone.
     */
    private static final class Lance implements GameplayAbility {
        private int stone = -1;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DragonMoves.LANCE.montage());
            context.cue(LANCE_CUE);
        }

        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            LivingEntity self = DragonLeaps.host(source);
            LairComponent lair = self == null ? null : ESEntityRuntime.find(self, LairComponent.class);
            LivingEntity prey = lair == null ? null : lair.target();
            return prey != null && Lane.at(self, DIVES_AHEAD, prey, lair, lair.court()).isWorthIt();
        }

        @Override
        public void onActivate(AbilityActivation run) {
            MovementComponent mover = DragonLeaps.mover(run);
            if (mover == null || !run.commitAbility()) {
                run.end(true);
                return;
            }
            mover.queueNextMode(MovementModes.FLYING);
            MotionWarpingComponent warping = DragonLeaps.warping(run);
            if (warping != null) {
                warping.removeWarpTarget(DragonLeaps.STRIKE);
            }
            CourtComponent court = court(run);
            if (court != null) {
                court.stir();
            }
            DragonLeaps.after(run, LANCE_LOCKS, () -> locks(run));
            DragonLeaps.after(run, LANCE_LANDS, () -> lands(run, mover));
            DragonMoves.endsWith(run, DragonMoves.montageTask(
                    run, DragonMoves.LANCE.montage(), "", true, MoveMixMode.OVERRIDE_ALL));
        }

        private void locks(AbilityActivation run) {
            LivingEntity self = DragonLeaps.host(run);
            LairComponent lair = self == null ? null : ESEntityRuntime.find(self, LairComponent.class);
            MotionWarpingComponent warping = DragonLeaps.warping(run);
            LivingEntity prey = lair == null ? null : lair.target();
            if (prey == null || warping == null) {
                run.end(true);
                return;
            }
            CourtComponent court = lair.court();
            Lane lane = Lane.at(self, 0f, prey, lair, court);
            stone = lane.stone();
            if (court != null) {
                court.raise(stone);
            }
            Vec3 end = lane.from().add(lane.ahead().scale(lane.length() - JAWS));
            warping.addOrUpdateWarpTargetFromLocationAndYaw(DragonLeaps.STRIKE, end.x, end.y, end.z,
                    (float) Math.toDegrees(Mth.atan2(-lane.ahead().x, lane.ahead().z)));
            Vec3 shown = lane.from().add(lane.ahead().scale(LANE_SHOWS_FROM)).add(0, MARK_OVER, 0);
            run.system().executeGameplayCue(LANCE_CUE, new GameplayCueParameters(1f, lane.length() - LANE_SHOWS_FROM,
                    EffectContext.NONE, new Vector3d(shown.x, shown.y, shown.z),
                    new Vector3d(lane.ahead().x, 0, lane.ahead().z), 1, 1, null, null, null, null, null));
        }

        private void lands(AbilityActivation run, MovementComponent mover) {
            CourtComponent court = court(run);
            LivingEntity self = DragonLeaps.host(run);
            if (court != null && stone >= 0 && court.stone(stone) == CourtComponent.Stone.RAISED) {
                court.shatter(stone);
                DragonLeaps.felt(self, DragonLeaps.THUD, 2f);
                runsIntoIt(run.system());
                if (run.hasEnded()) {
                    return;
                }
            }
            mover.queueNextMode(MovementModes.FALLING);
            DragonLeaps.felt(self, DragonLeaps.THUD, 0.8f);
        }

        /** All its poise at once: the framework's own break cuts this short with its collapse. */
        private static void runsIntoIt(AbilitySystemComponent system) {
            system.addLooseTag(CRASHED);
            put(system, List.of(system.hostEntity()), StandardEffects.POISE_DAMAGE, EsGameplayTags.DATA_POISE_DAMAGE,
                    system.attribute(AttributeSets.MAX_POISE));
            system.removeLooseTag(CRASHED);
        }

        /** Cut short in the air it falls. The stones that are left go back down. */
        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            CourtComponent court = court(run);
            if (court != null) {
                court.raise(-1);
            }
            DragonLeaps.fallsIfCut(run, cancelled);
        }

        @Nullable
        private static CourtComponent court(AbilityActivation run) {
            LivingEntity self = DragonLeaps.host(run);
            LairComponent lair = self == null ? null : ESEntityRuntime.find(self, LairComponent.class);
            return lair == null ? null : lair.court();
        }
    }

    /** The lance's way on the ground: one effect, turned the way it goes and drawn out to its length. */
    private static final class LaneCue implements GameplayCueNotify {
        @Override
        public void preload(PreloadContext context) {
            context.fx(LANE_FX);
        }

        @Override
        public void handle(ESObject target, GameplayCueEvent event, GameplayCueParameters parameters) {
            FxPlayback playback = FxPlaybacks.current();
            PrefabInstance tree = target.root().tree();
            if (event != GameplayCueEvent.EXECUTED || playback == null || tree == null) {
                return;
            }
            Vector3d at = parameters.location();
            Vector3d ahead = parameters.normal();
            playback.spawnAtLocation(tree, LANE_FX, new Vec3(at.x, at.y, at.z), new Vector3f(), new Vector3f(),
                    new Vector3f(0f, (float) Math.toDegrees(Math.atan2(ahead.x, ahead.z)), 0f),
                    new Vector3f(1f, 1f, parameters.rawMagnitude() / LANE_FX_LENGTH), LANCE_CUE.name());
        }
    }

    // ---- fire out of the sky

    /** When each ball of fire is seen to be coming down on somebody, and how long after that it does. */
    public static final List<Float> EMBERS_AT = List.of(0.85f, 1.25f, 1.65f);

    public static final float EMBER_FALLS_FOR = 1.4f;

    public static final float EMBER_REACH = 2.6f;
    private static final float EMBER_HIGH = 3f;

    /** Plays where a ball of fire is coming down, from its being seen to be until it has. */
    public static final GameplayTag EMBER_CUE = GameplayTag.of(EsGameplayTags.CUE.name() + ".dreadmaw.ember");

    static GameplayAbility emberRain() {
        return new EmberRain();
    }

    /** Three times over, on everybody there: where they are as each is thrown. */
    private static final class EmberRain implements GameplayAbility {
        /** The montage is over, and the last of it has come down. */
        private boolean cast;

        private int falling;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DragonMoves.EMBER_RAIN.montage());
            context.asset(ESAssetKinds.EFFECT, DragonMoves.FIRE_DAMAGE);
            context.cue(EMBER_CUE);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            if (!run.commitAbility()) {
                run.end(true);
                return;
            }
            falling = EMBERS_AT.size();
            for (float at : EMBERS_AT) {
                DragonLeaps.after(run, at, () -> throwsOne(run));
            }
            PlayMontageAndWaitTask playing =
                    DragonMoves.montageTask(run, DragonMoves.EMBER_RAIN.montage(), "", true);
            playing.onCompleted.add(event -> {
                cast = true;
                over(run);
            });
            playing.onInterrupted.add(event -> run.end(true));
            playing.onCancelled.add(event -> run.end(true));
            run.beginTask(playing);
        }

        private void throwsOne(AbilityActivation run) {
            List<Vec3> marks = new ArrayList<>();
            for (LivingEntity body : fought(DragonLeaps.host(run))) {
                Vec3 at = floorUnder(body);
                marks.add(at);
                run.system().executeGameplayCue(EMBER_CUE, new GameplayCueParameters(1f, 0f, EffectContext.NONE,
                        new Vector3d(at.x, at.y + MARK_OVER, at.z), new Vector3d(0, 1, 0), 1, 1,
                        null, null, null, null, null));
            }
            DragonLeaps.after(run, EMBER_FALLS_FOR, () -> {
                burnAround(run, marks);
                falling--;
                over(run);
            });
        }

        private void burnAround(AbilityActivation run, List<Vec3> marks) {
            LivingEntity self = DragonLeaps.host(run);
            List<Entity> hit = new ArrayList<>();
            for (Vec3 at : marks) {
                for (LivingEntity body : struckIn(self,
                        AABB.ofSize(at, 2 * EMBER_REACH, 2 * EMBER_HIGH, 2 * EMBER_REACH))) {
                    if (body.position().subtract(at).horizontalDistance() <= EMBER_REACH && !hit.contains(body)) {
                        hit.add(body);
                    }
                }
            }
            burn(run.system(), hit, DragonMoves.EMBER_DAMAGE);
        }

        private void over(AbilityActivation run) {
            if (cast && falling == 0) {
                run.end(false);
            }
        }
    }

    // ---- under the great head's fire

    /** Its leap into the middle of the floor, which comes first. */
    public static final float COURT_LEAP_SECONDS = 3f;

    public static final float COURT_LEAP_LEAVES = 0.76f;
    public static final float COURT_LEAP_LANDS = 2f;
    /** The fire is on the floor between these two, seconds into the whole of it. */
    public static final float PYRE_FROM = COURT_LEAP_SECONDS + 4.8f;

    public static final float PYRE_TO = COURT_LEAP_SECONDS + 7.3f;

    /** So far before the floor's middle it comes down on it. */
    public static final float PYRE_COMES_DOWN = 14.5f;
    /** Out of the great head's mouth it is on the floor that much later, and so far round where it comes down at once. */
    private static final float PYRE_FALLS_FOR = 0.2f;

    private static final float PYRE_BREAKS = 8f;
    /** From there it runs on over the floor, blocks a second. */
    private static final float PYRE_SPREADS = 40f;

    /**
     * How far round where it comes down the fire is on the floor, blocks, {@code since} it left the mouth
     * ({@link #PYRE_FROM}), seconds. Negative before it is down.
     */
    public static float pyreReaches(float since) {
        return since < PYRE_FALLS_FOR ? -1f : PYRE_BREAKS + PYRE_SPREADS * (since - PYRE_FALLS_FOR);
    }

    /** Over the floor's middle, how far the fire goes and how high it burns. */
    private static final float PYRE_REACH = 30f;

    private static final float PYRE_HIGH = 5f;

    /** Behind its wings: so far to either side of it, and so far back from the middle of it. */
    public static final float SHELTER_WIDE = 12.5f;

    public static final float SHELTER_FAR = 17f;
    private static final float SHELTER_SLACK = 0.5f;

    static GameplayAbility pyre() {
        return new Pyre();
    }

    /**
     * Into the middle of its arena, its back to whoever it fights, and down behind its own wings as the great head
     * breathes fire over all of it. There is shelter there for them as well.
     */
    private static final class Pyre implements GameplayAbility {

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.MONTAGE, DragonMoves.PYRE.montage());
            context.asset(ESAssetKinds.EFFECT, DragonMoves.FIRE_DAMAGE);
        }

        @Override
        public boolean canActivateAbility(AbilityActivation source, GameplayTagContainer relevantTags) {
            LivingEntity self = DragonLeaps.host(source);
            LairComponent lair = self == null ? null : ESEntityRuntime.find(self, LairComponent.class);
            CourtComponent court = lair == null ? null : lair.court();
            return court != null && court.fireFrom() != null;
        }

        @Override
        public void onActivate(AbilityActivation run) {
            LivingEntity self = DragonLeaps.host(run);
            MovementComponent mover = DragonLeaps.mover(run);
            MotionWarpingComponent warping = DragonLeaps.warping(run);
            LairComponent lair = self == null ? null : ESEntityRuntime.find(self, LairComponent.class);
            CourtComponent court = lair == null ? null : lair.court();
            Vec3 from = court == null ? null : court.fireFrom();
            if (mover == null || warping == null || from == null || !run.commitAbility()) {
                run.end(true);
                return;
            }
            Vec3 middle = lair.centre();
            Vec3 toIt = from.subtract(middle);
            warping.addOrUpdateWarpTargetFromLocationAndYaw(DragonLeaps.STRIKE, middle.x, middle.y, middle.z,
                    (float) Math.toDegrees(Mth.atan2(-toIt.x, toIt.z)));
            mover.queueNextMode(MovementModes.FLYING);
            DragonLeaps.after(run, COURT_LEAP_LANDS, () -> {
                mover.queueNextMode(MovementModes.FALLING);
                DragonLeaps.felt(self, DragonLeaps.THUD, 0.8f);
            });
            DragonLeaps.after(run, PYRE_FROM, () -> DragonLeaps.felt(self, ROAR, 1.2f));
            Vec3 down = middle.add(new Vec3(toIt.x, 0, toIt.z).normalize().scale(PYRE_COMES_DOWN));
            for (float since = PYRE_FALLS_FOR; PYRE_FROM + since < PYRE_TO; since += DragonMoves.BREATH_PERIOD) {
                float reach = pyreReaches(since);
                DragonLeaps.after(run, PYRE_FROM + since, () -> burns(run, middle, down, reach));
            }
            DragonMoves.endsWith(run, DragonMoves.montageTask(
                    run, DragonMoves.PYRE.montage(), "", true, MoveMixMode.OVERRIDE_ALL));
        }

        /** Burns whoever the fire has come to, {@code reach} round where it comes {@code down}. */
        private static void burns(AbilityActivation run, Vec3 middle, Vec3 down, float reach) {
            LivingEntity self = DragonLeaps.host(run);
            if (self == null) {
                return;
            }
            List<Entity> caught = new ArrayList<>();
            for (LivingEntity body : struckIn(self,
                    AABB.ofSize(middle, 2 * PYRE_REACH, 2 * PYRE_HIGH, 2 * PYRE_REACH))) {
                Vec3 at = body.position();
                if (at.subtract(down).horizontalDistance() <= reach && !isSheltered(self, at)) {
                    caught.add(body);
                }
            }
            burn(run.system(), caught, DragonMoves.PYRE_DAMAGE);
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            DragonLeaps.fallsIfCut(run, cancelled);
        }

        /** Whether that place is behind its wings, as it stands. */
        private static boolean isSheltered(LivingEntity self, Vec3 at) {
            Vec3 ahead = Vec3.directionFromRotation(0f, self.yBodyRot);
            Vec3 off = at.subtract(self.position());
            double behind = -(off.x * ahead.x + off.z * ahead.z);
            double aside = Math.abs(off.x * ahead.z - off.z * ahead.x);
            return aside <= SHELTER_WIDE + SHELTER_SLACK
                    && behind >= -SHELTER_SLACK
                    && behind <= SHELTER_FAR + SHELTER_SLACK;
        }
    }

    // ---- whom it strikes

    /** What is under somebody who jumps is not looked for further down than this, blocks. */
    private static final double JUMPS = 4;

    /** The floor under {@code body}, or where it is when there is none near. */
    private static Vec3 floorUnder(LivingEntity body) {
        Vec3 at = body.position();
        HitResult floor = Collision.trace(body.level(), at.add(0, 0.5, 0), at.subtract(0, JUMPS, 0))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(body)
                .single();
        return floor == null ? at : new Vec3(at.x, floor.location().y, at.z);
    }

    /** Everybody it fights: whoever is on its ground, and whom it is after. */
    private static List<LivingEntity> fought(@Nullable LivingEntity self) {
        List<LivingEntity> all = new ArrayList<>();
        LairComponent lair = self == null ? null : ESEntityRuntime.find(self, LairComponent.class);
        if (lair == null) {
            return all;
        }
        for (ServerPlayer player : lair.visitors()) {
            if (player.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player)) {
                all.add(player);
            }
        }
        LivingEntity target = lair.target();
        if (target != null && !all.contains(target)) {
            all.add(target);
        }
        return all;
    }

    /** Whoever is in the box and can be struck, and is not on its side, as its blows would leave them out. */
    private static List<LivingEntity> struckIn(@Nullable LivingEntity self, AABB box) {
        if (self == null) {
            return List.of();
        }
        AttackExclusion spared = new AttackExclusion(self, false, false, false);
        return self.level().getEntitiesOfClass(LivingEntity.class, box, body -> body.isAlive()
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(body) && !spared.excludes(body));
    }

    /** Each as if struck in the middle: where the fire is seen to catch it. */
    private static void burn(AbilitySystemComponent system, List<Entity> bodies, float damage) {
        EffectDef def = GameplayAssets.get(ESAssetKinds.EFFECT, system, DragonMoves.FIRE_DAMAGE);
        if (def == null) {
            return;
        }
        Vector3f up = new Vector3f(0, 1, 0);
        EffectContext from = EffectContext.from(system.hostEntity(), system.hostEntity());
        for (Entity body : bodies) {
            Vec3 middle = body.getBoundingBox().getCenter();
            Vector3d at = new Vector3d(middle.x, middle.y, middle.z);
            HitResult hit = HitResult.make(false, false, 1f, 0f, at, at, up, up, body, null, null, at, at, null);
            system.applySpecToTargets(TargetDataHandle.fromActor(body),
                    system.makeOutgoingSpec(def, 1, from.withHitResult(hit))
                            .setByCaller(EsGameplayTags.DATA_DAMAGE, damage), null);
        }
    }

    private static void put(
            AbilitySystemComponent system, List<Entity> bodies, String effect, GameplayTag value, float much) {
        EffectDef def = bodies.isEmpty() ? null : GameplayAssets.get(ESAssetKinds.EFFECT, system, effect);
        if (def != null) {
            system.applySpecToTargets(TargetDataHandle.fromActors(bodies, false),
                    system.makeOutgoingSpec(def, 1, null).setByCaller(value, much), null);
        }
    }
}
