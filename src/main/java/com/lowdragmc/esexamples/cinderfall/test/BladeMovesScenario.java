package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.core.effects.EffectDef;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.BodyFacing;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.GroundTrailComponent;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.dev.BladeAssets;
import com.lowdragmc.esexamples.cinderfall.dev.BladeMoveAssets;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.ShaderGraphMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The blade's moves played as a player plays them, by its keys: the string tapped in its windows, a press too late and
 * the string left after one swing or two, the charge held and let go — held in full, the ground split — the guard held
 * — parrying, blocking, walking and held across its loop — and cutting the charge and a swing, and the dash, toward a
 * held key and ahead; then the blade put away. Measured on the player's
 * own client, where they play first, and on the server, which lands what they hit: which montage plays and where it
 * went on, how the body turns and moves (by ticks), the blade's FX and the blows' FX as they spawn, and the blows on a
 * body in front, each landing once.
 *
 * <p>The body struck is a bare pig, one of Minecraft's own mobs with no ability system: the FX of what it is hurt by
 * shows on it all the same.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_combat",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BladeMovesScenario implements UIScenario {

    private static final String START = "zuijin.start";
    private static final String WORE_BODY = "zuijin.wore_body";
    private static final String DIFFICULTY = "zuijin.difficulty";
    private static final String TARGET = "zuijin.target";
    private static final String BLOWS = "zuijin.blows";
    private static final String EAR = "zuijin.ear";
    private static final String FX = "zuijin.fx";
    private static final String LAST = "zuijin.last";
    private static final String SEEN = "zuijin.seen";
    private static final String FROM = "zuijin.from";
    private static final String FROM_TICK = "zuijin.from_tick";
    private static final String BODY_YAW = "zuijin.body_yaw";
    private static final String PRESSED_TICK = "zuijin.pressed_tick";
    private static final String STARTED_TICK = "zuijin.started_tick";
    private static final String BARE = "zuijin.bare";
    private static final String PARRIED = "zuijin.parried";
    private static final String BLOCKED = "zuijin.blocked";
    private static final String ALWAYS = "zuijin.always";
    private static final String STAMINA_AT_DASH = "zuijin.stamina_at_dash";
    private static final String FIRST_TURN = "zuijin.first_turn";
    private static final String FIRST_TURN_AT = "zuijin.first_turn_at";
    private static final String LAID = "zuijin.laid";
    private static final String OFF_GROUND = "zuijin.off_ground";
    private static final String TIP_RISE = "zuijin.tip_rise";
    private static final String GROUND_Y = "zuijin.ground_y";
    private static final String HOLD_SEEN = "zuijin.hold_seen";
    private static final String HOLD_GAP = "zuijin.hold_gap";
    private static final String GAP = "zuijin.gap";

    private static final KeySpec ATTACK = KeySpec.raw(BladeMoveAssets.ATTACK_KEY);
    private static final KeySpec GUARD = KeySpec.raw(BladeMoveAssets.GUARD_KEY);
    private static final KeySpec DODGE = KeySpec.raw(BladeMoveAssets.DODGE_KEY);

    private static final int BLADE_SLOT = 0;
    private static final int EMPTY_SLOT = 1;

    /** The effect the blade's tip lays on the ground while walked with. */
    private static final String TRAIL = CinderfallExample.NS + ":zuijin/" + BladeAssets.TRAIL_FX;

    /** The effect smouldering on the blade while it is held. */
    private static final String INK = CinderfallExample.NS + ":zuijin/soul_ink";

    /** How far in front of the player the struck body stands, blocks. */
    private static final double TARGET_AHEAD = 2.5;

    /** A blow on the player, from the body in front: on Normal, as much as it says. */
    private static final float BLOW = 10f;

    private static final int HALF_WIDTH = 8;
    private static final int NORTH = -8;
    private static final int SOUTH = 16;

    @Override
    public void configure(ScenarioOptions options) {
        // no pause after a step: a press is timed against the montage, a frame or two from the wait before it
        options.tags("es_examples", "world", "cinderfall")
                .scenarioTimeoutMs(300_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.setGameMode(GameType.SURVIVAL).server("level ground, a body in front to strike, the built-in player worn, the"
                + " blade in the hotbar", sc -> {
            ServerPlayer player = sc.player();
            BlockPos at = player.blockPosition();
            sc.put(START, at);
            for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
                for (int z = NORTH; z <= SOUTH; z++) {
                    sc.level().setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                    for (int y = 0; y < 6; y++) {
                        sc.level().setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            sc.put(DIFFICULTY, sc.server().getWorldData().getDifficulty());
            sc.server().setDifficulty(Difficulty.NORMAL, true);
            ESMount body = IESEntity.of(player).esMount(DefaultPlayerBody.MOUNT);
            boolean wore = body != null && body.prefab().equals(PlayerPrefab.ID);
            sc.put(WORE_BODY, wore);
            if (!wore) {
                command(sc, "es mount @s " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
            }
            command(sc, "es unmount @s " + HeldWeapons.MOUNT);
            player.getInventory().setItem(BLADE_SLOT, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.getInventory().setItem(EMPTY_SLOT, ItemStack.EMPTY);
            player.getFoodData().setFoodLevel(20);

            Pig target = EntityType.PIG.create(sc.level());
            if (target == null) {
                throw new IllegalStateException("no pig");
            }
            target.setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            target.setHealth(100);
            sc.level().addFreshEntity(target);
            sc.put(TARGET, target.getId());
            List<Float> blows = new CopyOnWriteArrayList<>();
            sc.put(BLOWS, blows);
            // every blow on it, as much as it took, and it healed back after: one count per blow, nothing lost to its
            // health running out
            Consumer<LivingDamageEvent.Post> ear = event -> {
                if (event.getEntity() == target) {
                    blows.add(event.getNewDamage());
                    target.setHealth(target.getMaxHealth());
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, ear);
            sc.put(EAR, ear);
            placeAll(sc);
        });
        s.step("hold the blade", ctx -> ctx.mc().player.getInventory().selected = BLADE_SLOT);
        // the body's blueprint runs while the body is drawn, and a blow is what the player watched land
        s.step("watch from behind", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.timeoutMs(15_000).waitUntil("the blade's moves given here", ctx -> given(ctx.mc().player));
        s.timeoutMs(5_000).waitUntilServer("and there", sc -> given(sc.player()));
        // the server lands a blow the player's client reports only as far as its own copy of the blade has reached: the
        // built-in player is posed there while a montage plays, its own default
        s.timeoutMs(5_000).waitUntil("the body in front is here", ctx -> target(ctx) != null);
        // whatever way the body faced before this ran, it starts facing the body in front
        startFacingSouth(s);

        string(s);
        lateAfterOne(s);
        leftAfterTwo(s);
        turnedByTheKeys(s);
        charge(s);
        tapThenHold(s);
        longCharge(s);
        guard(s);
        guardCuts(s);
        dash(s);
        whatIsNotTakenIsNotSeen(s);
        walkingThenPutAway(s);

        s.timeoutMs(5_000).waitUntil("⭐ the moves go here", ctx -> !given(ctx.mc().player));
        s.timeoutMs(5_000).waitUntilServer("⭐ and there, stamina with them",
                sc -> !given(sc.player()) && !AbilitySystems.of(sc.player()).attributes().has(AttributeSets.STAMINA));

        s.teardown("keys", ctx -> {
            ClientKeys.clearOverrides();
            Minecraft.getInstance().options.keyUp.setDown(false);
            Minecraft.getInstance().options.keyRight.setDown(false);
            Minecraft.getInstance().options.keyLeft.setDown(false);
        });
        s.teardown("first person", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.teardownServer("the body in front, the blade, the body, the difficulty", sc -> {
            Object ear = sc.get(EAR);
            if (ear != null) {
                NeoForge.EVENT_BUS.unregister(ear);
            }
            Integer id = sc.get(TARGET);
            Entity target = id == null ? null : sc.level().getEntity(id);
            if (target != null) {
                target.discard();
            }
            sc.player().getInventory().setItem(BLADE_SLOT, ItemStack.EMPTY);
            command(sc, "es unmount @s " + HeldWeapons.MOUNT);
            if (Boolean.FALSE.equals(sc.get(WORE_BODY))) {
                command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
            }
            Difficulty was = sc.get(DIFFICULTY);
            if (was != null) {
                sc.server().setDifficulty(was, true);
            }
        });
    }

    // ---- walking with it, then putting it away

    /**
     * Walked with, the blade's tip lays its trail on the ground under it, one for as long as it walks, on the ground the
     * whole walk though the tip rises and dips with the steps; standing, none. A jump lifts it off the ground and the
     * trail stops; landed and walking, it is laid again. Put away mid-walk, the trail goes with it.
     */
    private static void walkingThenPutAway(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.ticks(10);
        s.check("standing: no trail", ctx -> !laying(ctx) && FxSeen.playingOn(me(ctx), HeldWeapons.MOUNT, TRAIL) == 0);
        s.check("⭐ the ink smoulders on the blade held", ctx -> FxSeen.playingOn(me(ctx), HeldWeapons.MOUNT, INK) == 1);
        s.step("walk left", ctx -> ctx.mc().options.keyLeft.setDown(true));
        s.timeoutMs(3_000).waitUntil("⭐ walking, the blade's tip lays its trail", ctx -> laying(ctx)
                && FxSeen.playingOn(me(ctx), HeldWeapons.MOUNT, TRAIL) == 1);
        s.step("from here", ctx -> {
            ctx.put(FROM_TICK, me(ctx).tickCount);
            ctx.put(LAID, trailPlayer(ctx).fxInstance());
            ctx.put(OFF_GROUND, 0.0);
            ctx.put(TIP_RISE, 0.0);
        });
        s.timeoutMs(3_000).waitUntil("thirty ticks of the walk, frame by frame", ctx -> {
            if (!laying(ctx) || trailPlayer(ctx).fxInstance() != ctx.get(LAID)) {
                throw new AssertionError("the trail broke off mid-walk");
            }
            ESObject trail = trailPlayer(ctx).owner();
            ESObject tip = trail.root().findByName(BladeAssets.TIP);
            double feet = me(ctx).getY();
            float partialTicks = FrameTime.partialTicks();
            ctx.put(OFF_GROUND, Math.max(ctx.<Double>get(OFF_GROUND),
                    Math.abs(trail.levelPosition(partialTicks).y - feet)));
            ctx.put(TIP_RISE, Math.max(ctx.<Double>get(TIP_RISE), tip.levelPosition(partialTicks).y - feet));
            return me(ctx).tickCount - ctx.<Integer>get(FROM_TICK) >= 30;
        });
        // 2 cm above it, so not half under it
        s.check("⭐ one trail, on the ground the whole walk, not where the tip is", ctx -> {
            ctx.log(String.format(Locale.ROOT, "the trail at most %.3f blocks off the ground, the tip up to %.3f above it",
                    ctx.<Double>get(OFF_GROUND), ctx.<Double>get(TIP_RISE)));
            return ctx.<Double>get(OFF_GROUND) < 0.025 && ctx.<Double>get(TIP_RISE) > 0.08;
        });
        s.step("jump", ctx -> {
            ctx.put(FROM_TICK, me(ctx).tickCount);
            ctx.put(GROUND_Y, me(ctx).getY());
            ctx.mc().options.keyJump.setDown(true);
        });
        s.timeoutMs(2_000).waitUntil("⭐ lifted off the ground, the trail stops, never laid in the air", ctx -> {
            double above = trailPlayer(ctx).owner().levelPosition(FrameTime.partialTicks()).y - ctx.<Double>get(GROUND_Y);
            if (laying(ctx) && Math.abs(above) > 0.025) {
                throw new AssertionError(String.format(Locale.ROOT, "the trail laid %.3f above the ground", above));
            }
            return !laying(ctx) && trailPlayer(ctx).fxInstance() == null;
        });
        s.check("in the air", ctx -> {
            ctx.log("the trail stopped " + (me(ctx).tickCount - ctx.<Integer>get(FROM_TICK)) + " ticks into the jump");
            return !me(ctx).onGround();
        });
        s.step("no more jumps", ctx -> ctx.mc().options.keyJump.setDown(false));
        s.timeoutMs(3_000).waitUntil("⭐ landed, walking on, laid again", ctx -> me(ctx).onGround() && laying(ctx)
                && trailPlayer(ctx).fxInstance() != null && trailPlayer(ctx).fxInstance() != ctx.get(LAID));
        s.step("put the blade away, walking on", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
        s.timeoutMs(3_000).waitUntil("⭐ the trail goes with it",
                ctx -> FxSeen.playingOn(me(ctx), HeldWeapons.MOUNT, TRAIL) == 0);
        s.check("and the ink", ctx -> FxSeen.playingOn(me(ctx), HeldWeapons.MOUNT, INK) == 0);
        s.step("stop", ctx -> ctx.mc().options.keyLeft.setDown(false));
    }

    /** The FX Player on the blade that lays its trail. */
    private static PhotonFxPlayerComponent trailPlayer(TestContext ctx) {
        PrefabInstance blade = ESEntityRuntime.instance(me(ctx), HeldWeapons.MOUNT);
        ESObject trail = blade == null ? null : blade.root().findByName(BladeAssets.TRAIL_FX);
        PhotonFxPlayerComponent player = trail == null ? null : trail.getComponent(PhotonFxPlayerComponent.class);
        if (player == null) {
            throw new AssertionError("no trail on the blade held");
        }
        return player;
    }

    private static boolean laying(TestContext ctx) {
        GroundTrailComponent ground = trailPlayer(ctx).owner().getComponent(GroundTrailComponent.class);
        return ground != null && ground.isLaying();
    }

    // ---- the string

    /** Tapped in each window: the cleave, the reverse cut at the cleave's cancel point, the crash at the reverse's. */
    private static void string(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.step("count from here", ctx -> {
            ctx.put(FX, new FxSeen());
            from(ctx);
        });
        s.server("no blows yet", sc -> sc.<List<Float>>get(BLOWS).clear());
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the cleave", ctx -> look(ctx) && BladeMoves.CLEAVE_MONTAGE.equals(ref(me(ctx))));
        s.timeoutMs(2_000).waitUntilServer("⭐ the server plays it too",
                sc -> BladeMoves.CLEAVE_MONTAGE.equals(ref(sc.player())));
        s.timeoutMs(3_000).waitUntil("into its window", ctx -> look(ctx) && position(me(ctx)) >= 0.9f);
        tap(s, ATTACK);
        s.step("watch for the next", ctx -> ctx.put(LAST, 0f));
        s.timeoutMs(3_000).waitUntil("the reverse cut", ctx -> onUntil(ctx, BladeMoves.CLEAVE_MONTAGE,
                BladeMoves.REVERSE_MONTAGE));
        s.check("⭐ at the cleave's cancel point (1.16 s), not at the press (0.9 s)", ctx -> {
            ctx.log(String.format(Locale.ROOT, "the cleave last at %.3f s", ctx.<Float>get(LAST)));
            return ctx.<Float>get(LAST) >= 1.1f;
        });
        s.timeoutMs(3_000).waitUntilServer("⭐ the server goes on to it too",
                sc -> BladeMoves.REVERSE_MONTAGE.equals(ref(sc.player())));
        s.timeoutMs(3_000).waitUntil("into its window", ctx -> look(ctx) && position(me(ctx)) >= 0.75f);
        tap(s, ATTACK);
        s.step("watch for the next", ctx -> ctx.put(LAST, 0f));
        s.timeoutMs(3_000).waitUntil("the ground crash", ctx -> onUntil(ctx, BladeMoves.REVERSE_MONTAGE,
                BladeMoves.CRASH_MONTAGE));
        s.check("⭐ at the reverse cut's cancel point (0.95 s), not at the press (0.75 s)", ctx -> {
            ctx.log(String.format(Locale.ROOT, "the reverse cut last at %.3f s", ctx.<Float>get(LAST)));
            return ctx.<Float>get(LAST) >= 0.9f;
        });
        tap(s, ATTACK);
        s.timeoutMs(6_000).waitUntil("the crash played out, the string over", ctx -> {
            look(ctx);
            String now = ref(me(ctx));
            if (!now.isEmpty() && !BladeMoves.CRASH_MONTAGE.equals(now)) {
                throw new AssertionError("after the crash: " + now);
            }
            return now.isEmpty() && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.MOVES);
        });
        s.step("how far it went", ctx -> ctx.log(String.format(Locale.ROOT, "the string carried the body %.2f blocks"
                + " forward in %d ticks", ahead(ctx), me(ctx).tickCount - ctx.<Integer>get(FROM_TICK))));
        s.timeoutMs(3_000).waitUntilServer("⭐ the body in front took three blows, once each: 6, 6, 10", sc -> {
            List<Float> blows = sc.get(BLOWS);
            return blows.equals(List.of(BladeMoves.CLEAVE_DAMAGE, BladeMoves.REVERSE_DAMAGE, BladeMoves.CRASH_DAMAGE));
        });
        s.check("⭐ the blade's FX: a cleave each swing; the crash splits no ground", ctx -> {
            FxSeen fx = ctx.get(FX);
            ctx.log("seen " + fx);
            return fx.count("cleave") == 3 && fx.count("sunder") == 0;
        });
        s.check("⭐ each blow shown on the body struck", ctx -> {
            FxSeen fx = ctx.get(FX);
            return fx.onStruck(BladeMoves.HIT_CUE) == 2 && fx.onStruck(BladeMoves.HEAVY_HIT_CUE) == 1;
        });
    }

    /** Pressed after the cleave's window: the cleave plays out to the end of its recovery, and nothing follows. */
    private static void lateAfterOne(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.step("count from here", ctx -> ctx.put(FX, new FxSeen()));
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the cleave", ctx -> look(ctx) && BladeMoves.CLEAVE_MONTAGE.equals(ref(me(ctx))));
        // its turn held from 0.76 s: the view turned, the body stays
        s.timeoutMs(3_000).waitUntil("into its held turn", ctx -> look(ctx) && position(me(ctx)) >= 0.85f);
        s.step("turn the view sixty degrees", ctx -> {
            ctx.put(BODY_YAW, BodyFacing.actorYaw(me(ctx)));
            me(ctx).setYRot(me(ctx).getYRot() + 60f);
        });
        s.timeoutMs(3_000).waitUntil("a while on", ctx -> look(ctx) && position(me(ctx)) >= 1.4f);
        s.check("⭐ the body held its facing while the swing's turn is held", ctx -> {
            float turned = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "the body turned %.1f° with the view turned 60°", turned));
            return Math.abs(turned) < 3f;
        });
        s.step("the view back", ctx -> me(ctx).setYRot(me(ctx).getYRot() - 60f));
        s.timeoutMs(3_000).waitUntil("past its window (1.45 s)", ctx -> position(me(ctx)) >= 1.55f);
        tap(s, ATTACK);
        // 2.55 s long, blending out its last 0.3 s
        playedOut(s, BladeMoves.CLEAVE_MONTAGE, 2.2f, "⭐ late: the cleave played out its recovery, nothing after it");
        s.check("one cleave's FX, nothing more", ctx -> {
            ctx.log("seen " + ctx.get(FX));
            return ctx.<FxSeen>get(FX).count("cleave") == 1;
        });
    }

    /** Left after the reverse cut: it plays out to the end of its recovery, and nothing follows. */
    private static void leftAfterTwo(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the cleave", ctx -> BladeMoves.CLEAVE_MONTAGE.equals(ref(me(ctx))));
        s.timeoutMs(3_000).waitUntil("into its window", ctx -> position(me(ctx)) >= 0.9f);
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the reverse cut", ctx -> BladeMoves.REVERSE_MONTAGE.equals(ref(me(ctx))));
        // 1.85 s long, blending out its last 0.3 s
        playedOut(s, BladeMoves.REVERSE_MONTAGE, 1.5f,
                "⭐ left after two: the reverse cut played out its recovery, no crash");
    }

    /**
     * D held as a cleave winds up: the body turns toward the view's right at the blade's rate until the cut (0.76 s)
     * holds it — the swing holds jumping and crouching, not the keys that turn it. D let go before the cancel point, so
     * the cleave is not walked out of.
     */
    private static void turnedByTheKeys(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.ticks(5);
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the cleave", ctx -> BladeMoves.CLEAVE_MONTAGE.equals(ref(me(ctx))));
        s.step("note the facing, hold D (the view's right)", ctx -> {
            ctx.put(BODY_YAW, BodyFacing.actorYaw(me(ctx)));
            ctx.mc().options.keyRight.setDown(true);
        });
        s.timeoutMs(3_000).waitUntil("past its cut (0.76 s)", ctx -> position(me(ctx)) >= 0.8f);
        s.step("let go of D", ctx -> ctx.mc().options.keyRight.setDown(false));
        s.check("⭐ turned toward the key before the cut", ctx -> {
            float turned = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "the body turned %.1f° toward D", turned));
            return turned > 45f && turned < 100f;
        });
        playedOut(s, BladeMoves.CLEAVE_MONTAGE, 2.2f, "the cleave played out, D let go before its cancel point");
        startFacingSouth(s);
    }

    /**
     * Back at the start, the body facing south as the view does: a body a move turned faces that way until it walks,
     * here and on the server, and a teleport turns only the view; so a few steps south first, which turn it there.
     */
    private static void startFacingSouth(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.ticks(2);
        s.step("walk south", ctx -> ctx.mc().options.keyUp.setDown(true));
        s.timeoutMs(2_000).waitUntil("the body turned south by the walk",
                ctx -> Math.abs(Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)))) < 1f);
        s.step("stop", ctx -> ctx.mc().options.keyUp.setDown(false));
        s.timeoutMs(2_000).waitUntilServer("and there",
                sc -> Math.abs(Mth.wrapDegrees(BodyFacing.actorYaw(sc.player()))) < 1f);
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.ticks(5);
    }

    /**
     * Waits for {@code montage} to end, failing on anything after it; then checks it played to {@code atLeast}
     * seconds and the string is over here and on the server. A montage stops counting as playing when its blend out
     * starts.
     */
    private static void playedOut(ScenarioBuilder s, String montage, float atLeast, String what) {
        s.step("watch it", ctx -> ctx.put(LAST, 0f));
        // the string's run ends with its montage's blend out, after the montage stops counting as playing
        s.timeoutMs(6_000).waitUntil("it ends", ctx -> {
            look(ctx);
            String now = ref(me(ctx));
            if (montage.equals(now)) {
                ctx.put(LAST, position(me(ctx)));
                return false;
            }
            if (!now.isEmpty()) {
                throw new AssertionError("after it: " + now);
            }
            return !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.MOVES);
        });
        s.check(what, ctx -> {
            ctx.log(String.format(Locale.ROOT, "last at %.3f s", ctx.<Float>get(LAST)));
            return ctx.<Float>get(LAST) >= atLeast;
        });
        s.timeoutMs(2_000).waitUntilServer("and over on the server",
                sc -> !AbilitySystems.of(sc.player()).isAbilityActive(BladeMoves.MOVES));
    }

    // ---- the charge

    /**
     * Held: the charge starts once it is a hold, not a tap; let go in its wind-up, the rest of it hurried and then the
     * moon drop, as hard as the charge was long.
     */
    private static void charge(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.server("no blows yet", sc -> sc.<List<Float>>get(BLOWS).clear());
        s.step("hold the left button", ctx -> {
            ctx.put(FX, new FxSeen());
            ctx.put(PRESSED_TICK, me(ctx).tickCount);
            ClientKeys.hold(ATTACK, 1f);
        });
        s.timeoutMs(3_000).waitUntil("the charge", ctx -> look(ctx) && BladeMoves.CHARGE_MONTAGE.equals(ref(me(ctx))));
        s.step("when", ctx -> ctx.put(STARTED_TICK, me(ctx).tickCount));
        s.check("⭐ only once it is held past a tap (0.3 s): not a cleave first", ctx -> {
            int ticks = ctx.<Integer>get(STARTED_TICK) - ctx.<Integer>get(PRESSED_TICK);
            ctx.log("the charge started " + ticks + " ticks after the press");
            return ticks >= 5 && ticks <= 9 && ctx.<FxSeen>get(FX).count("cleave") == 0;
        });
        s.check("⭐ charging here", ctx -> AbilitySystems.of(me(ctx)).hasTag(EsGameplayTags.STATE_CHARGING));
        s.timeoutMs(2_000).waitUntilServer("⭐ and there", sc -> AbilitySystems.of(sc.player())
                .hasTag(EsGameplayTags.STATE_CHARGING));
        s.timeoutMs(3_000).waitUntil("held 0.9 s into the charge", ctx -> look(ctx)
                && me(ctx).tickCount - ctx.<Integer>get(STARTED_TICK) >= 18);
        s.step("let go in its wind-up", ctx -> {
            ClientKeys.hold(ATTACK, 0f);
            ctx.put(LAST, 0f);
            ctx.put(GAP, false);
            ctx.put(FROM_TICK, me(ctx).tickCount);
        });
        s.timeoutMs(3_000).waitUntil("the moon drop", ctx -> onUntil(ctx, BladeMoves.CHARGE_MONTAGE,
                BladeMoves.RELEASE_MONTAGE));
        // 0.55 s of wind-up left at six times its pace: two ticks, three at most
        s.check("⭐ the drop at once: the rest of the wind-up hurried", ctx -> {
            int ticks = me(ctx).tickCount - ctx.<Integer>get(FROM_TICK);
            ctx.log("the drop " + ticks + " ticks after letting go");
            return ticks <= 4;
        });
        windUpPlayedOut(s);
        s.timeoutMs(5_000).waitUntil("it plays out", ctx -> look(ctx) && ref(me(ctx)).isEmpty());
        s.serverTicks(10);
        s.checkServer("⭐ one blow on the body in front, as hard as 0.9 s of charge (16 of 10–20)", sc -> {
            List<Float> blows = sc.get(BLOWS);
            sc.log("blows " + blows);
            return blows.size() == 1 && Math.abs(blows.get(0) - BladeMoves.damageFor(0.9f)) <= 1.01f;
        });
        s.check("⭐ the charge's FX and the drop's; not full, no crack", ctx -> {
            FxSeen fx = ctx.get(FX);
            ctx.log("seen " + fx);
            return fx.count("charge") == 1
                    && fx.count("charge_ground") == 1
                    && fx.count("charge_hold") == 0
                    && fx.count("cleave") == 1
                    && fx.count("charge_release") == 1
                    && fx.count("charge_release_ground") == 1
                    && fx.count("sunder") == 0;
        });
        s.check("⭐ the drop shown on the body struck",
                ctx -> ctx.<FxSeen>get(FX).onStruck(BladeMoves.HEAVY_HIT_CUE) == 1);
    }

    /**
     * Checked as the drop takes over: the charge it took over from was at the end of its wind-up (1.5 s), the pose the
     * drop starts from — last seen here within a hurried tick of where the drop takes over; and the drop took over from
     * it, never from the stance — with neither playing for a moment, the blade was thrown back to the ground and swung
     * up again into the drop.
     */
    private static void windUpPlayedOut(ScenarioBuilder s) {
        float strike = BladeMoveAssets.CHARGE_WINDUP - BladeMoves.CHARGE_STRIKE_BEFORE_END;
        float lastSeen = strike - BladeMoves.CHARGE_RUSH_RATE / 20f - 0.01f;
        s.check("⭐ the wind-up played to its end before the drop", ctx -> {
            ctx.log(String.format(Locale.ROOT, "the charge last at %.3f s", ctx.<Float>get(LAST)));
            return ctx.<Float>get(LAST) >= lastSeen;
        });
        s.check("⭐ the drop took over from the charge, not from the stance", ctx -> !ctx.<Boolean>get(GAP));
    }

    /**
     * Tapped, then held while the cleave swings and let go before its cancel point: the charge waited for that point,
     * so the key was let go before it began. The cleave plays to its cancel point, the charge's wind-up whole after it,
     * hurried, then the drop, as hard as a charge let go at once.
     */
    private static void tapThenHold(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.server("no blows yet", sc -> sc.<List<Float>>get(BLOWS).clear());
        s.step("count from here", ctx -> ctx.put(FX, new FxSeen()));
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the cleave", ctx -> look(ctx) && BladeMoves.CLEAVE_MONTAGE.equals(ref(me(ctx))));
        s.timeoutMs(3_000).waitUntil("as it swings (0.6 s)", ctx -> look(ctx) && position(me(ctx)) >= 0.6f);
        s.step("hold the left button", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.timeoutMs(3_000).waitUntil("held into its cut (1.05 s)", ctx -> look(ctx) && position(me(ctx)) >= 1.05f);
        s.step("let go, before its cancel point (1.16 s)", ctx -> {
            ClientKeys.hold(ATTACK, 0f);
            ctx.put(LAST, 0f);
        });
        s.timeoutMs(3_000).waitUntil("the charge", ctx -> onUntil(ctx, BladeMoves.CLEAVE_MONTAGE,
                BladeMoves.CHARGE_MONTAGE));
        s.check("⭐ after the cleave reached its cancel point", ctx -> {
            ctx.log(String.format(Locale.ROOT, "the cleave last at %.3f s", ctx.<Float>get(LAST)));
            return ctx.<Float>get(LAST) >= 1.1f;
        });
        s.step("watch the charge", ctx -> {
            ctx.put(LAST, 0f);
            ctx.put(GAP, false);
            ctx.put(FROM_TICK, me(ctx).tickCount);
        });
        s.timeoutMs(4_000).waitUntil("the moon drop", ctx -> onUntil(ctx, BladeMoves.CHARGE_MONTAGE,
                BladeMoves.RELEASE_MONTAGE));
        // all 1.45 s of the wind-up at six times its pace: five ticks
        s.check("⭐ the wind-up there, but hurried", ctx -> {
            int ticks = me(ctx).tickCount - ctx.<Integer>get(FROM_TICK);
            ctx.log("the drop " + ticks + " ticks into the charge");
            return ticks >= 3 && ticks <= 7;
        });
        windUpPlayedOut(s);
        s.timeoutMs(5_000).waitUntil("it plays out", ctx -> look(ctx) && ref(me(ctx)).isEmpty());
        s.serverTicks(10);
        s.checkServer("⭐ the cleave's blow, then the drop's, as hard as a charge let go at once: 6, 10", sc -> {
            List<Float> blows = sc.get(BLOWS);
            sc.log("blows " + blows);
            return blows.equals(List.of(BladeMoves.CLEAVE_DAMAGE, BladeMoves.damageFor(0f)));
        });
        s.check("the cleave's FX, the charge's, the drop's", ctx -> {
            FxSeen fx = ctx.get(FX);
            ctx.log("seen " + fx);
            return fx.count("cleave") == 2 && fx.count("charge") == 1 && fx.count("charge_release") == 1;
        });
    }

    /**
     * Held long, the hold's FX play the whole hold, lap after lap of its loop, not only its first; let go, the drop,
     * as hard as a full charge, splitting the ground: the crack's FX, and a body put on the crack as the blade lands
     * hurt every half second until it fades.
     */
    private static void longCharge(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.server("no blows yet", sc -> sc.<List<Float>>get(BLOWS).clear());
        s.step("hold the left button", ctx -> {
            ctx.put(FX, new FxSeen());
            ClientKeys.hold(ATTACK, 1f);
        });
        s.timeoutMs(3_000).waitUntil("the charge", ctx -> look(ctx) && BladeMoves.CHARGE_MONTAGE.equals(ref(me(ctx))));
        s.step("when", ctx -> {
            ctx.put(STARTED_TICK, me(ctx).tickCount);
            ctx.put(HOLD_SEEN, -1);
            ctx.put(HOLD_GAP, 0);
        });
        // the wind-up is 30 ticks, the hold's first lap starts its FX a tick after; five seconds in, it is on its fourth
        s.timeoutMs(8_000).waitUntil("held five seconds, the hold's FX frame by frame", ctx -> {
            look(ctx);
            int into = me(ctx).tickCount - ctx.<Integer>get(STARTED_TICK);
            if (into >= 32 && FxSeen.aliveNow(me(ctx), "charge_hold") > 0
                    && FxSeen.aliveNow(me(ctx), "charge_hold_ground") > 0) {
                int last = ctx.get(HOLD_SEEN);
                if (last >= 0) {
                    ctx.put(HOLD_GAP, Math.max(ctx.<Integer>get(HOLD_GAP), into - last));
                }
                ctx.put(HOLD_SEEN, into);
            }
            return into >= 100;
        });
        s.check("⭐ the hold's FX, on the blade and on the ground, all the hold", ctx -> {
            int last = ctx.get(HOLD_SEEN);
            int gap = ctx.get(HOLD_GAP);
            ctx.log("the hold's FX last seen " + last + " ticks in, the longest gap " + gap + " ticks, seen "
                    + ctx.get(FX));
            return last >= 98 && gap <= 2;
        });
        s.step("let go", ctx -> ClientKeys.hold(ATTACK, 0f));
        s.timeoutMs(3_000).waitUntil("⭐ the moon drop, in full", ctx -> look(ctx)
                && BladeMoves.FULL_RELEASE_MONTAGE.equals(ref(me(ctx))));
        s.timeoutMs(3_000).waitUntilServer("its blow on the body in front",
                sc -> !sc.<List<Float>>get(BLOWS).isEmpty());
        s.server("the body in front put on the crack, as the blade lands", sc -> {
            BlockPos at = sc.get(START);
            Entity target = sc.level().getEntity(sc.<Integer>get(TARGET));
            target.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5 + ON_THE_CRACK, 180f, 0f);
        });
        s.timeoutMs(5_000).waitUntil("it plays out", ctx -> look(ctx) && ref(me(ctx)).isEmpty());
        // the crack stays 2.35 s from the blade's landing, half a second into the drop's 2.15
        s.serverTicks(20);
        s.checkServer("⭐ as hard as a full charge (20); then the crack's, every half second the body is on it", sc -> {
            List<Float> blows = sc.get(BLOWS);
            sc.log("blows " + blows);
            return blows.size() >= 4
                    && blows.get(0) == BladeMoves.FULL_RELEASE_DAMAGE
                    && blows.subList(1, blows.size()).stream().allMatch(b -> b == BladeMoves.RIFT_DAMAGE);
        });
        s.server("the count so far", sc -> sc.put(SEEN, sc.<List<Float>>get(BLOWS).size()));
        s.serverTicks(20);
        s.checkServer("⭐ faded, it hurts no more", sc -> sc.<List<Float>>get(BLOWS).size() == sc.<Integer>get(SEEN));
        s.check("⭐ the crack's FX", ctx -> {
            FxSeen fx = ctx.get(FX);
            ctx.log("seen " + fx);
            return fx.count("charge_release") == 1 && fx.count("sunder") == 1;
        });
    }

    /**
     * Where a body stands on the full drop's crack, blocks ahead of the start: on its first part, which runs from where
     * the blade lands, 3.17 ahead, 1.83 on.
     */
    private static final double ON_THE_CRACK = 4.4;

    // ---- the guard

    /**
     * Held: just raised, a blow from in front is parried; after, blocked to a fifth, the guard reeling; walking on
     * under it, blocking all the while across its loop; let go, lowered.
     */
    private static void guard(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.server("a blow with no guard, for what a blow is", sc -> sc.put(BARE, blowOn(sc)));
        s.checkServer("it lands", sc -> {
            float bare = sc.get(BARE);
            sc.log("a bare blow took " + bare);
            return bare > 5f;
        });
        s.step("hold the right button", ctx -> {
            ctx.put(FX, new FxSeen());
            ctx.put(PRESSED_TICK, me(ctx).tickCount);
            ClientKeys.hold(GUARD, 1f);
        });
        s.timeoutMs(3_000).waitUntilServer("⭐ raised on the server, parrying: a blow now", sc -> {
            AbilitySystemComponent system = AbilitySystems.of(sc.player());
            if (!system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW)) {
                return false;
            }
            sc.put(PARRIED, blowOn(sc));
            return true;
        });
        s.checkServer("⭐ parried: none of it", sc -> sc.<Float>get(PARRIED) == 0f);
        s.timeoutMs(3_000).waitUntil("⭐ the guard played here, on the upper body", ctx -> look(ctx)
                && BladeMoves.GUARD_MONTAGE.equals(ref(me(ctx))));
        s.timeoutMs(3_000).waitUntil("raised", ctx -> BladeMoves.GUARD_LOOP.equals(section(me(ctx))));
        // the take's 0.85 s at 1.5 times: 0.57 s
        s.check("⭐ raised quick, in some 0.6 s", ctx -> {
            int ticks = me(ctx).tickCount - ctx.<Integer>get(PRESSED_TICK);
            ctx.log("raised " + ticks + " ticks after the press");
            return ticks <= 14;
        });
        s.timeoutMs(3_000).waitUntil("⭐ the parry shown at the blade", ctx -> look(ctx)
                && ctx.<FxSeen>get(FX).onWielder(BladeMoves.PARRIED_CUE) == 1);
        s.timeoutMs(3_000).waitUntilServer("held, past the parry", sc -> {
            AbilitySystemComponent system = AbilitySystems.of(sc.player());
            return !system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW)
                    && system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING)
                    && BladeMoves.GUARD_LOOP.equals(section(sc.player()));
        });
        s.server("a blow now", sc -> sc.put(BLOCKED, blowOn(sc)));
        s.checkServer("⭐ blocked: a fifth of it", sc -> {
            float blocked = sc.get(BLOCKED);
            float bare = sc.get(BARE);
            sc.log("blocked took " + blocked + " of " + bare);
            return Math.abs(blocked - bare * BladeMoves.GUARD_TAKES) < 0.05f;
        });
        s.timeoutMs(3_000).waitUntil("⭐ the guard reels in its hit here", ctx -> look(ctx)
                && BladeMoves.GUARD_HIT_SECTION.equals(section(me(ctx))));
        s.timeoutMs(3_000).waitUntil("⭐ and the block shown at the blade", ctx -> look(ctx)
                && ctx.<FxSeen>get(FX).onWielder(BladeMoves.BLOCKED_CUE) == 1);
        s.timeoutMs(3_000).waitUntil("back to holding", ctx -> BladeMoves.GUARD_LOOP.equals(section(me(ctx))));

        s.step("walk forward under it", ctx -> {
            from(ctx);
            ctx.put(ALWAYS, true);
            ctx.mc().options.keyUp.setDown(true);
        });
        s.timeoutMs(6_000).waitUntil("three seconds, past its loop's end", ctx -> {
            if (!AbilitySystems.of(me(ctx)).hasTag(EsGameplayTags.STATE_GUARD_BLOCKING)) {
                ctx.put(ALWAYS, false);
            }
            return me(ctx).tickCount - ctx.<Integer>get(FROM_TICK) >= 60;
        });
        s.step("stop", ctx -> ctx.mc().options.keyUp.setDown(false));
        s.check("⭐ blocking the whole while", ctx -> ctx.<Boolean>get(ALWAYS));
        s.check("⭐ walking on under it", ctx -> {
            float speed = (float) ahead(ctx) * 20f / Math.max(1, me(ctx).tickCount - ctx.<Integer>get(FROM_TICK));
            ctx.log(String.format(Locale.ROOT, "walked %.2f blocks a second guarding", speed));
            return speed > 1f;
        });
        s.checkServer("still up on the server", sc -> AbilitySystems.of(sc.player())
                .hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
        s.step("let go", ctx -> ClientKeys.hold(GUARD, 0f));
        s.timeoutMs(2_000).waitUntil("⭐ lowered", ctx -> BladeMoves.GUARD_OUT.equals(section(me(ctx))));
        s.timeoutMs(3_000).waitUntil("⭐ and over", ctx -> ref(me(ctx)).isEmpty()
                && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.GUARD));
        s.timeoutMs(2_000).waitUntilServer("over on the server, blocking nothing", sc -> {
            AbilitySystemComponent system = AbilitySystems.of(sc.player());
            return !system.isAbilityActive(BladeMoves.GUARD) && !system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING);
        });
    }

    /**
     * The guard cuts what the blade is doing, on the player's own client as pressed and on the server: the charge in
     * its wind-up, a swing at its start, long before the swing's cancel point.
     */
    private static void guardCuts(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.step("hold the left button", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.timeoutMs(3_000).waitUntil("the charge", ctx -> look(ctx) && BladeMoves.CHARGE_MONTAGE.equals(ref(me(ctx))));
        s.timeoutMs(3_000).waitUntil("into its wind-up (0.4 s)", ctx -> look(ctx) && position(me(ctx)) >= 0.4f);
        s.step("hold the right button too", ctx -> ClientKeys.hold(GUARD, 1f));
        s.timeoutMs(2_000).waitUntil("⭐ the guard cut the charge", ctx -> look(ctx)
                && BladeMoves.GUARD_MONTAGE.equals(ref(me(ctx)))
                && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.CHARGE));
        s.timeoutMs(2_000).waitUntilServer("⭐ and there", sc -> BladeMoves.GUARD_MONTAGE.equals(ref(sc.player()))
                && !AbilitySystems.of(sc.player()).isAbilityActive(BladeMoves.CHARGE));
        s.step("let go of both", ctx -> {
            ClientKeys.hold(ATTACK, 0f);
            ClientKeys.hold(GUARD, 0f);
        });
        guardOver(s);
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the cleave", ctx -> look(ctx) && BladeMoves.CLEAVE_MONTAGE.equals(ref(me(ctx))));
        s.timeoutMs(3_000).waitUntil("at its start (0.2 s)", ctx -> look(ctx) && position(me(ctx)) >= 0.2f);
        s.step("hold the right button", ctx -> ClientKeys.hold(GUARD, 1f));
        s.timeoutMs(2_000).waitUntil("⭐ the guard cut the cleave, long before its cancel point (1.16 s)", ctx -> look(ctx)
                && BladeMoves.GUARD_MONTAGE.equals(ref(me(ctx)))
                && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.MOVES));
        s.timeoutMs(2_000).waitUntilServer("⭐ and there", sc -> BladeMoves.GUARD_MONTAGE.equals(ref(sc.player()))
                && !AbilitySystems.of(sc.player()).isAbilityActive(BladeMoves.MOVES));
        s.step("let go", ctx -> ClientKeys.hold(GUARD, 0f));
        guardOver(s);
    }

    private static void guardOver(ScenarioBuilder s) {
        s.timeoutMs(3_000).waitUntil("the guard over", ctx -> ref(me(ctx)).isEmpty()
                && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.GUARD));
        s.timeoutMs(2_000).waitUntilServer("and there",
                sc -> !AbilitySystems.of(sc.player()).isAbilityActive(BladeMoves.GUARD));
    }

    // ---- the dash

    /**
     * Toward a held key: turned that way, then on; with none held, ahead; pressed again in its tail with a key held, a
     * dash of its own that way. Its FX, and its stamina, on both sides.
     */
    private static void dash(ScenarioBuilder s) {
        s.server("stamina full", sc -> AbilitySystems.of(sc.player()).attributes()
                .setBase(AttributeSets.STAMINA, BladeMoves.STAMINA));
        s.timeoutMs(3_000).waitUntil("full here", ctx -> stamina(me(ctx)) == BladeMoves.STAMINA);
        startFacingSouth(s);
        // the dodge reads the keys as they are this frame: D pressed with it, not ahead of it
        s.step("hold D (the view's right) and press the dodge, together", ctx -> {
            ctx.put(FX, new FxSeen());
            from(ctx);
            ctx.mc().options.keyRight.setDown(true);
            ClientKeys.hold(DODGE, 1f);
        });
        // the first frame it plays in, watched from the press: by the end of its turn the body is round, so only then
        // can a snap be told apart
        s.timeoutMs(2_000).waitUntil("the dash", ctx -> {
            if (!look(ctx) || !BladeMoves.DASH_MONTAGE.equals(ref(me(ctx)))) {
                return false;
            }
            ctx.put(FIRST_TURN, Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW)));
            ctx.put(FIRST_TURN_AT, position(me(ctx)));
            return true;
        });
        s.step("let go of the dodge", ctx -> ClientKeys.hold(DODGE, 0f));
        s.step("its stamina", ctx -> ctx.put(STAMINA_AT_DASH, stamina(me(ctx))));
        s.check("⭐ turning to the right, not there at once", ctx -> {
            float turned = ctx.get(FIRST_TURN);
            ctx.log(String.format(Locale.ROOT, "%.2f s into the dash the body has turned %.1f°",
                    ctx.<Float>get(FIRST_TURN_AT), turned));
            return turned >= 0f && turned < 80f;
        });
        s.check("⭐ paid for here as it starts", ctx -> ctx.<Float>get(STAMINA_AT_DASH)
                == BladeMoves.STAMINA - BladeMoves.DODGE_COST);
        s.timeoutMs(2_000).waitUntilServer("⭐ and there", sc -> {
            float stamina = AbilitySystems.of(sc.player()).attributes().current(AttributeSets.STAMINA);
            return stamina >= BladeMoves.STAMINA - BladeMoves.DODGE_COST - 0.01f
                    && stamina < BladeMoves.STAMINA - BladeMoves.DODGE_COST + 5.01f;
        });
        s.timeoutMs(3_000).waitUntil("it plays out", ctx -> look(ctx) && ref(me(ctx)).isEmpty());
        s.step("let go of D", ctx -> ctx.mc().options.keyRight.setDown(false));
        s.check("⭐ to the view's right: the body turned that way and went", ctx -> {
            double right = toRight(ctx);
            double ahead = ahead(ctx);
            float facing = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "dashed %.2f to the right, %.2f ahead; the body turned %.1f°", right,
                    ahead, facing));
            return right > 1.5 && Math.abs(ahead) < 0.5 * right && Math.abs(facing - 90f) < 15f;
        });
        // their graph reads the mesh's own coordinates, which only a mesh drawn instanced has: not so, the shade is there
        // or not by which way one looks
        s.check("⭐ the shade it leaves is drawn instanced", ctx -> {
            int shades = 0;
            for (String name : List.of("dash_ghost", "dash_echo")) {
                FX fx = FXHelper.getFX(ResourceLocation.fromNamespaceAndPath(CinderfallExample.NS, "zuijin/" + name));
                for (Object part : fx.getFxData().objects()) {
                    if (part instanceof ParticleEmitter emitter
                            && emitter.config.renderer.getMaterials().stream()
                                    .anyMatch(slot -> slot.getMaterial() instanceof ShaderGraphMaterial graph
                                            && graph.getGraphPath().getPath().contains("dash_ghost"))) {
                        shades++;
                        if (!emitter.config.renderer.isUseGPUInstance()) {
                            ctx.log(name + ": " + emitter.getName() + " is not");
                            return false;
                        }
                    }
                }
            }
            return shades >= 2;
        });
        s.check("⭐ the dash's FX", ctx -> {
            FxSeen fx = ctx.get(FX);
            ctx.log("seen " + fx);
            return fx.count("dash_launch") == 1
                    && fx.count("dash_ghost") == 1
                    && fx.count("dash_wisp") == 1
                    && fx.count("dash_echo") == 1
                    && fx.count("dash_brake") == 1;
        });

        startFacingSouth(s);
        s.step("press the dodge, no key held", ctx -> {
            from(ctx);
            ClientKeys.hold(DODGE, 1f);
        });
        s.ticks(2);
        s.step("let go of it", ctx -> ClientKeys.hold(DODGE, 0f));
        s.timeoutMs(2_000).waitUntil("the dash", ctx -> BladeMoves.DASH_MONTAGE.equals(ref(me(ctx))));
        s.timeoutMs(3_000).waitUntil("it plays out", ctx -> ref(me(ctx)).isEmpty());
        s.check("⭐ ahead, the body unturned", ctx -> {
            double right = toRight(ctx);
            double ahead = ahead(ctx);
            float facing = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "dashed %.2f ahead, %.2f to the right; the body turned %.1f°", ahead,
                    right, facing));
            return ahead > 1.5 && Math.abs(right) < 0.5 * ahead && Math.abs(facing) < 15f;
        });

        // back: the longest turn, through before the dash has gone anywhere much
        s.server("stamina full", sc -> AbilitySystems.of(sc.player()).attributes()
                .setBase(AttributeSets.STAMINA, BladeMoves.STAMINA));
        s.timeoutMs(3_000).waitUntil("full here", ctx -> stamina(me(ctx)) == BladeMoves.STAMINA);
        startFacingSouth(s);
        s.step("hold S (the view's back) and press the dodge", ctx -> {
            from(ctx);
            ctx.mc().options.keyDown.setDown(true);
            ClientKeys.hold(DODGE, 1f);
        });
        s.timeoutMs(2_000).waitUntil("the dash", ctx -> BladeMoves.DASH_MONTAGE.equals(ref(me(ctx))));
        s.step("let go of the dodge", ctx -> ClientKeys.hold(DODGE, 0f));
        s.timeoutMs(3_000).waitUntil("it plays out", ctx -> ref(me(ctx)).isEmpty());
        s.step("let go of S", ctx -> ctx.mc().options.keyDown.setDown(false));
        s.check("⭐ back: the body turned round and went", ctx -> {
            double right = toRight(ctx);
            double back = -ahead(ctx);
            float facing = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "dashed %.2f back, %.2f to the right; the body turned %.1f°", back,
                    right, facing));
            return back > 1.5 && Math.abs(right) < 0.5 * back && Math.abs(Math.abs(facing) - 180f) < 15f;
        });

        // pressed again in its tail with D held: a dash of its own, turned to D — the dash holds jumping and crouching,
        // not the keys a dash goes by
        s.server("stamina full", sc -> AbilitySystems.of(sc.player()).attributes()
                .setBase(AttributeSets.STAMINA, BladeMoves.STAMINA));
        startFacingSouth(s);
        s.step("press the dodge, no key held", ctx -> {
            from(ctx);
            ClientKeys.hold(DODGE, 1f);
        });
        s.ticks(2);
        s.step("let go of it", ctx -> ClientKeys.hold(DODGE, 0f));
        s.timeoutMs(2_000).waitUntil("into its tail", ctx -> BladeMoves.DASH_MONTAGE.equals(ref(me(ctx)))
                && position(me(ctx)) >= BladeMoveAssets.DASH_CUT_FROM + 0.1f);
        s.step("hold D and press the dodge again", ctx -> {
            ctx.mc().options.keyRight.setDown(true);
            ClientKeys.hold(DODGE, 1f);
        });
        s.ticks(2);
        s.step("let go of the dodge", ctx -> ClientKeys.hold(DODGE, 0f));
        s.timeoutMs(2_000).waitUntil("⭐ a dash of its own", ctx -> BladeMoves.DASH_MONTAGE.equals(ref(me(ctx)))
                && position(me(ctx)) < 0.4f);
        s.timeoutMs(3_000).waitUntil("it plays out", ctx -> ref(me(ctx)).isEmpty());
        s.step("let go of D", ctx -> ctx.mc().options.keyRight.setDown(false));
        s.check("⭐ turned to D for it", ctx -> {
            float facing = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "the second dash turned the body %.1f°", facing));
            return Math.abs(facing - 90f) < 15f;
        });
    }

    // ---- struck as the dragon strikes

    /**
     * The dragon's bite, by the body in front, wounds the player where it is taken: whole, and a fifth of it past the
     * guard. Parried, dodged or on a player nothing hurts, no wound is seen: the parry alone.
     */
    private static void whatIsNotTakenIsNotSeen(ScenarioBuilder s) {
        s.server("back at the start, stamina full", sc -> {
            placeAll(sc);
            AbilitySystems.of(sc.player()).attributes().setBase(AttributeSets.STAMINA, BladeMoves.STAMINA);
        });
        s.timeoutMs(3_000).waitUntil("full here", ctx -> stamina(me(ctx)) == BladeMoves.STAMINA);
        startFacingSouth(s);

        watch(s);
        s.server("bitten", BladeMovesScenario::bite);
        wounds(s, "⭐ the wound seen", 1);

        watch(s);
        s.step("hold the right button", ctx -> ClientKeys.hold(GUARD, 1f));
        s.timeoutMs(3_000).waitUntilServer("bitten as it parries", sc -> {
            if (!AbilitySystems.of(sc.player()).hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW)) {
                return false;
            }
            bite(sc);
            return true;
        });
        wounds(s, "⭐ parried: no wound, the parry seen", 0);
        s.check("the parry", ctx -> ctx.<FxSeen>get(FX).onWielder(BladeMoves.PARRIED_CUE) == 1);
        s.timeoutMs(3_000).waitUntilServer("held, past the parry", sc -> {
            AbilitySystemComponent system = AbilitySystems.of(sc.player());
            return !system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW)
                    && BladeMoves.GUARD_LOOP.equals(section(sc.player()));
        });
        watch(s);
        s.server("bitten", BladeMovesScenario::bite);
        wounds(s, "⭐ blocked, a fifth of it taken: the wound seen", 1);
        s.check("and the block", ctx -> ctx.<FxSeen>get(FX).onWielder(BladeMoves.BLOCKED_CUE) == 1);
        s.step("let go", ctx -> ClientKeys.hold(GUARD, 0f));
        guardOver(s);

        watch(s);
        s.step("press the dodge", ctx -> ClientKeys.hold(DODGE, 1f));
        s.timeoutMs(3_000).waitUntilServer("bitten as it slips by", sc -> {
            if (!AbilitySystems.of(sc.player()).hasTag(EsGameplayTags.STATE_INVULNERABLE)) {
                return false;
            }
            bite(sc);
            return true;
        });
        s.step("let go of it", ctx -> ClientKeys.hold(DODGE, 0f));
        wounds(s, "⭐ dodged: no wound", 0);
        s.timeoutMs(3_000).waitUntil("the dash over", ctx -> ref(me(ctx)).isEmpty());

        s.setGameMode(GameType.CREATIVE);
        watch(s);
        s.server("bitten, in creative", BladeMovesScenario::bite);
        wounds(s, "⭐ nothing hurts it: no wound", 0);
        s.setGameMode(GameType.SURVIVAL);
    }

    /** Watches from here on, once what was seen before has played out. */
    private static void watch(ScenarioBuilder s) {
        s.timeoutMs(5_000).waitUntil("the last one's FX played out", ctx -> FxSeen.noCues(me(ctx)));
        s.step("watch", ctx -> ctx.put(FX, new FxSeen()));
    }

    /** After ten ticks of looking: that many of the bite's wounds seen on the player since the watch began. */
    private static void wounds(ScenarioBuilder s, String what, int many) {
        s.step("from here", ctx -> ctx.put(FROM_TICK, me(ctx).tickCount));
        s.timeoutMs(3_000).waitUntil("a while", ctx -> look(ctx)
                && me(ctx).tickCount - ctx.<Integer>get(FROM_TICK) >= 10);
        s.check(what, ctx -> {
            ctx.log("seen " + ctx.get(FX));
            return ctx.<FxSeen>get(FX).onWielder(DragonMoves.HIT_REND) == many;
        });
    }

    /** The effect the dragon's jaws put on whom they shut on, put on the player by the body in front. */
    private static void bite(ServerContext sc) {
        ServerPlayer player = sc.player();
        Entity from = sc.level().getEntity(sc.<Integer>get(TARGET));
        AbilitySystemComponent system = AbilitySystems.of(player);
        EffectDef bite = GameplayAssets.get(ESAssetKinds.EFFECT, system, DragonMoves.DAMAGE);
        HitResult hit = HitResult.found(player, null, from.position(), null, false);
        player.setHealth(player.getMaxHealth());
        system.applyEffect(system.makeOutgoingSpec(bite, 1, EffectContext.from(from, from).withHitResult(hit))
                .setByCaller(EsGameplayTags.DATA_DAMAGE, BLOW), from.getId());
    }

    // ---- the pieces

    /** The player back at the start, at rest and looking south; the body in front of them where it stands. */
    private static void placeAll(ServerContext sc) {
        BlockPos at = sc.get(START);
        ServerPlayer player = sc.player();
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.teleport(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
        player.setHealth(player.getMaxHealth());
        Integer id = sc.get(TARGET);
        Entity target = id == null ? null : sc.level().getEntity(id);
        if (target != null) {
            target.setDeltaMovement(Vec3.ZERO);
            target.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5 + TARGET_AHEAD, 180f, 0f);
            target.setYHeadRot(180f);
            target.setYBodyRot(180f);
        }
    }

    /** A blow of {@link #BLOW} on the player from the body in front; how much of it they lost, and healed back. */
    private static float blowOn(ServerContext sc) {
        ServerPlayer player = sc.player();
        Entity target = sc.level().getEntity(sc.<Integer>get(TARGET));
        if (!(target instanceof Pig from)) {
            throw new IllegalStateException("no body in front");
        }
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        float before = player.getHealth();
        player.hurt(player.damageSources().mobAttack(from), BLOW);
        float lost = before - player.getHealth();
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        return lost;
    }

    private static void tap(ScenarioBuilder s, KeySpec key) {
        s.step("press", ctx -> ClientKeys.hold(key, 1f));
        s.ticks(2);
        s.step("let go", ctx -> ClientKeys.hold(key, 0f));
    }

    /** Where the body is and which way it faces, from here: what {@link #ahead} and {@link #toRight} measure from. */
    private static void from(TestContext ctx) {
        ctx.put(FROM, me(ctx).position());
        ctx.put(FROM_TICK, me(ctx).tickCount);
        ctx.put(BODY_YAW, BodyFacing.actorYaw(me(ctx)));
    }

    /** Blocks the body went the way the view faced at {@link #from}. */
    private static double ahead(TestContext ctx) {
        Vec3 moved = me(ctx).position().subtract(ctx.<Vec3>get(FROM));
        double yaw = Math.toRadians(ctx.<Float>get(BODY_YAW));
        return -Math.sin(yaw) * moved.x + Math.cos(yaw) * moved.z;
    }

    /** Blocks the body went to the right of the way it faced at {@link #from}. */
    private static double toRight(TestContext ctx) {
        Vec3 moved = me(ctx).position().subtract(ctx.<Vec3>get(FROM));
        double yaw = Math.toRadians(ctx.<Float>get(BODY_YAW));
        return -Math.cos(yaw) * moved.x - Math.sin(yaw) * moved.z;
    }

    /**
     * Frame by frame, while {@code from} plays: its position; true once {@code to} does. Anything else playing between
     * the two fails.
     */
    private static boolean onUntil(TestContext ctx, String from, String to) {
        look(ctx);
        String now = ref(me(ctx));
        if (from.equals(now)) {
            ctx.put(LAST, position(me(ctx)));
            return false;
        }
        if (to.equals(now)) {
            return true;
        }
        if (!now.isEmpty()) {
            throw new AssertionError("between: " + now);
        }
        if (ctx.<Float>get(LAST) > 0f) {
            ctx.put(GAP, true); // neither: the body back in its stance between the two
        }
        return false;
    }

    private static Entity me(TestContext ctx) {
        return ctx.mc().player;
    }

    @Nullable
    private static Entity target(TestContext ctx) {
        Integer id = ctx.get(TARGET);
        return id == null || ctx.mc().level == null ? null : ctx.mc().level.getEntity(id);
    }

    private static boolean given(Entity body) {
        AbilitySystemComponent system = AbilitySystems.of(body);
        return system != null && system.abilityNamed(BladeMoves.MOVES) != null
                && ESEntityRuntime.instance(body, HeldWeapons.MOUNT) != null;
    }

    private static float stamina(Entity body) {
        AbilitySystemComponent system = AbilitySystems.of(body);
        return system == null ? Float.NaN : system.attributes().current(AttributeSets.STAMINA);
    }

    /** The montage the body plays and is not blending out of. */
    @Nullable
    private static MontageInstance playing(Entity body) {
        AbilitySystemComponent system = AbilitySystems.of(body);
        AnimationBlueprintComponent animation = system == null ? null : MontagePlays.blueprintOf(system.owner());
        if (animation == null) {
            return null;
        }
        for (MontageInstance each : animation.montages().instances()) {
            if (each.isActive()) {
                return each;
            }
        }
        return null;
    }

    private static String ref(Entity body) {
        MontageInstance playing = playing(body);
        return playing == null ? "" : playing.assetRef();
    }

    private static float position(Entity body) {
        MontageInstance playing = playing(body);
        return playing == null ? -1f : playing.position();
    }

    private static String section(Entity body) {
        MontageInstance playing = playing(body);
        return playing == null ? "" : playing.currentSection();
    }

    /** Looks at the FX alive this frame; always true, to sit in a wait's condition. */
    private static boolean look(TestContext ctx) {
        FxSeen fx = ctx.get(FX);
        if (fx != null) {
            fx.look(me(ctx), target(ctx));
        }
        return true;
    }

    static void command(ServerContext sc, String command) {
        sc.server().getCommands().performPrefixedCommand(
                sc.player().createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }
}
