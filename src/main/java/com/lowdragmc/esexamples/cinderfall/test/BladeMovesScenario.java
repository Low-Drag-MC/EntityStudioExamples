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
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.preload.ESPreload;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BladeEclipse;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.EclipseComponent;
import com.lowdragmc.esexamples.cinderfall.GroundTrailComponent;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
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
import com.lowdragmc.photon.client.fx.FXPreloader;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.ShaderGraphMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
 * The blade's moves played as a player plays them, by its keys: the string tapped through, a press too late, the string
 * left after two, a blow aimed by the keys and by the view, the lunge and the cut in the air, the charge held and let
 * go — held in full, the ground split — the guard held — parrying, blocking, walking and held across its loop — its
 * riposte, what it cuts, the dash, toward a held key and ahead, and the skill; then the blade put away. Measured on the
 * player's own client, where they play first, and on the server, which lands what they hit: which montage plays and
 * where it went on, how the body turns and moves (by ticks), the blade's FX and the blows' FX as they spawn, and the
 * blows on a body in front, each landing once.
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

    private static final String STARTED_TICK = "zuijin.started_tick";
    private static final String BARE = "zuijin.bare";
    private static final String PARRIED = "zuijin.parried";
    private static final String BLOCKED = "zuijin.blocked";
    private static final String ALWAYS = "zuijin.always";
    private static final String STAMINA_AT_DASH = "zuijin.stamina_at_dash";
    /** The moves this player's blade was held in something by, and the pace of what it played last. */
    private static final String HELD_IN = "zuijin.held_in";

    private static final String PACE = "zuijin.pace";
    private static final String LAID = "zuijin.laid";
    private static final String OFF_GROUND = "zuijin.off_ground";
    private static final String TIP_RISE = "zuijin.tip_rise";
    private static final String GROUND_Y = "zuijin.ground_y";
    private static final String HOLD_SEEN = "zuijin.hold_seen";
    private static final String HOLD_GAP = "zuijin.hold_gap";
    private static final String GAP = "zuijin.gap";
    private static final String HEARD = "zuijin.heard";

    private static final String CHARGE_HEARD = "blade.charge";
    private static final String CHARGE_FULL_HEARD = "blade.charge_full";
    private static final String CHARGE_LOOP_HEARD = "blade.charge_loop";
    private static final String DRAG_HEARD = "blade.drag_loop";
    private static final String HURT_HEAVY = "player.hurt_heavy";

    private static final KeySpec ATTACK = KeySpec.raw(BladeMoveAssets.ATTACK_KEY);
    private static final KeySpec GUARD = KeySpec.raw(BladeMoveAssets.GUARD_KEY);
    private static final KeySpec DODGE = KeySpec.raw(BladeMoveAssets.DODGE_KEY);
    private static final KeySpec SKILL = KeySpec.raw(BladeEclipse.KEY);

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
        s.step("listen", ctx -> ctx.put(HEARD, new SoundsHeard()));
        // loaded as the world is entered: a frame long enough to load in can pass over a whole blow
        s.timeoutMs(60_000).waitUntil("what the blade plays loaded",
                ctx -> ESPreload.client().isPreloaded(HeldWeapons.ZUIJIN)
                        && ESPreload.client().pendingJobs() + FXPreloader.pendingJobs() == 0);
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
        byWhatTheBodyDoes(s);
        charge(s);
        longCharge(s);
        guard(s);
        guardCuts(s);
        dash(s);
        skill(s);
        whatIsNotTakenIsNotSeen(s);
        walkingThenPutAway(s);
        s.step("⭐ every sound of the blade heard in all this", ctx -> {
            Set<String> silent = BuiltInRegistries.SOUND_EVENT.keySet().stream()
                    .filter(id -> id.getNamespace().equals(CinderfallExample.NS) && id.getPath().startsWith("blade."))
                    .map(ResourceLocation::getPath)
                    .collect(Collectors.toCollection(TreeSet::new));
            silent.removeAll(heard(ctx).ever());
            ctx.check("⭐ all of them", silent.isEmpty(), Set.of(), silent);
        });

        s.timeoutMs(5_000).waitUntil("⭐ the moves go here", ctx -> !given(ctx.mc().player));
        s.timeoutMs(5_000).waitUntilServer("⭐ and there, the stamina staying with the blade still carried",
                sc -> !given(sc.player()) && AbilitySystems.of(sc.player()).attributes().has(AttributeSets.STAMINA));

        s.teardown("keys", ctx -> {
            if (heard(ctx) != null) {
                heard(ctx).close();
            }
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
        s.timeoutMs(2_000).waitUntil("⭐ heard scraping", ctx -> heard(ctx).volume(DRAG_HEARD) > 0f);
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
        s.timeoutMs(1_000).waitUntil("⭐ nor heard there", ctx -> {
            if (me(ctx).onGround()) {
                throw new AssertionError("landed, still scraping");
            }
            return heard(ctx).volume(DRAG_HEARD) == 0f;
        });
        s.step("no more jumps", ctx -> ctx.mc().options.keyJump.setDown(false));
        s.timeoutMs(3_000).waitUntil("⭐ landed, walking on, laid again", ctx -> me(ctx).onGround() && laying(ctx)
                && trailPlayer(ctx).fxInstance() != null && trailPlayer(ctx).fxInstance() != ctx.get(LAID));
        s.step("put the blade away, walking on", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
        s.timeoutMs(3_000).waitUntil("⭐ the trail goes with it",
                ctx -> FxSeen.playingOn(me(ctx), HeldWeapons.MOUNT, TRAIL) == 0);
        s.check("and the ink", ctx -> FxSeen.playingOn(me(ctx), HeldWeapons.MOUNT, INK) == 0);
        s.timeoutMs(1_000).waitUntil("⭐ and its sound", ctx -> heard(ctx).volume(DRAG_HEARD) == 0f);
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

    /**
     * Tapped ahead of each blow's end: the four of them, each at the last one's cancel point; struck, the blade is held
     * in the body for a moment here.
     */
    private static void string(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.step("count from here", ctx -> {
            ctx.put(FX, new FxSeen());
            ctx.put(HELD_IN, new HashSet<String>());
            from(ctx);
        });
        s.server("no blows yet", sc -> sc.<List<Float>>get(BLOWS).clear());
        tap(s, ATTACK);
        for (int i = 0; i < STRING.size(); i++) {
            String blow = STRING.get(i);
            if (i == 0) {
                s.timeoutMs(3_000).waitUntil("the first blow", ctx -> look(ctx) && blow.equals(ref(me(ctx))));
                s.timeoutMs(2_000).waitUntilServer("⭐ the server plays it too", sc -> blow.equals(ref(sc.player())));
            } else {
                String before = STRING.get(i - 1);
                float cancel = STRING_CANCELS[i - 1];
                // the tap watched too: a few slow frames of it reach the cancel point
                s.step("press", ctx -> {
                    ctx.put(LAST, 0f);
                    ctx.put(FROM_TICK, me(ctx).tickCount);
                    ClientKeys.hold(ATTACK, 1f);
                });
                s.timeoutMs(3_000).waitUntil("a tick later", ctx -> onUntil(ctx, before, blow)
                        || me(ctx).tickCount > ctx.<Integer>get(FROM_TICK));
                s.step("let go", ctx -> ClientKeys.hold(ATTACK, 0f));
                s.timeoutMs(3_000).waitUntil("blow " + (i + 1), ctx -> onUntil(ctx, before, blow));
                s.check("⭐ at the last one's cancel point, not at the press", ctx -> {
                    ctx.log(String.format(Locale.ROOT, "it was last at %.3f s", ctx.<Float>get(LAST)));
                    return ctx.<Float>get(LAST) >= cancel - 0.06f;
                });
                s.timeoutMs(3_000).waitUntilServer("⭐ the server goes on to it too",
                        sc -> blow.equals(ref(sc.player())));
            }
            if (i < STRING.size() - 1) {
                s.timeoutMs(3_000).waitUntil("into its window", ctx -> look(ctx) && position(me(ctx)) >= 0.21f);
            }
        }
        s.timeoutMs(6_000).waitUntil("the last one played out, the string over", ctx -> {
            look(ctx);
            String now = ref(me(ctx));
            if (!now.isEmpty() && !STRING.getLast().equals(now)) {
                throw new AssertionError("after the last: " + now);
            }
            return now.isEmpty() && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.MOVES);
        });
        s.step("how far it went", ctx -> ctx.log(String.format(Locale.ROOT, "the string carried the body %.2f blocks"
                + " forward", ahead(ctx))));
        s.timeoutMs(3_000).waitUntilServer("⭐ the body in front took five blows, one a swing: 5, 5, 4, 4, 10",
                sc -> sc.<List<Float>>get(BLOWS).equals(List.of(BladeMoves.REND_DAMAGE, BladeMoves.REVERSE_DAMAGE,
                        BladeMoves.WHIRL_DAMAGE, BladeMoves.WHIRL_DAMAGE, BladeMoves.CRASH_DAMAGE)));
        s.check("⭐ the blade's FX: a cleave each swing; the ground whole", ctx -> {
            FxSeen fx = ctx.get(FX);
            ctx.log("seen " + fx);
            return fx.count("cleave") == 4 && fx.count("sunder") == 0;
        });
        s.check("⭐ each blow shown on the body struck", ctx -> {
            FxSeen fx = ctx.get(FX);
            return fx.onStruck(BladeMoves.HIT_CUE) == 4 && fx.onStruck(BladeMoves.HEAVY_HIT_CUE) == 1;
        });
        s.check("⭐ the blade held in what it struck, by each blow, and let go of", ctx -> {
            ctx.log("held in " + ctx.get(HELD_IN) + ", last played at " + ctx.get(PACE));
            return ctx.<Set<String>>get(HELD_IN).equals(Set.copyOf(STRING)) && ctx.<Float>get(PACE) == 1f;
        });
    }

    private static final List<String> STRING = Stream.of(BladeMoves.REND, BladeMoves.REVERSE, BladeMoves.WHIRL,
                    BladeMoves.CRASH)
            .map(BladeMoves::montage)
            .toList();
    /** Seconds into each but the last at which the next goes on: its montage's cancel point. */
    private static final float[] STRING_CANCELS = {0.40f, 0.39f, 0.66f};

    /** Struck at nothing, the blade is held in nothing; pressed after its window, the string starts over at once. */
    private static void lateAfterOne(ScenarioBuilder s) {
        s.server("back at the start, nothing in front", sc -> {
            placeAll(sc);
            targetAside(sc);
        });
        s.step("count from here", ctx -> {
            ctx.put(FX, new FxSeen());
            ctx.put(HELD_IN, new HashSet<String>());
        });
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the first blow", ctx -> look(ctx) && REND.equals(ref(me(ctx))));
        // the blade going through: the view turned, the body stays
        s.timeoutMs(3_000).waitUntil("into its held turn", ctx -> look(ctx) && position(me(ctx)) >= 0.2f);
        s.step("turn the view sixty degrees", ctx -> {
            ctx.put(BODY_YAW, BodyFacing.actorYaw(me(ctx)));
            me(ctx).setYRot(me(ctx).getYRot() + 60f);
        });
        s.timeoutMs(3_000).waitUntil("past its window (0.72 s)", ctx -> look(ctx) && position(me(ctx)) >= 0.76f);
        s.check("⭐ the body held its facing", ctx -> {
            float turned = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "the body turned %.1f° with the view turned 60°", turned));
            return Math.abs(turned) < 3f;
        });
        s.check("⭐ nothing struck, nothing held", ctx -> ctx.<Set<String>>get(HELD_IN).isEmpty());
        s.step("the view back", ctx -> me(ctx).setYRot(me(ctx).getYRot() - 60f));
        tap(s, ATTACK);
        s.timeoutMs(1_000).waitUntil("⭐ late: the first blow again, from its start", ctx -> look(ctx)
                && REND.equals(ref(me(ctx))) && position(me(ctx)) < 0.4f);
        s.timeoutMs(2_000).waitUntilServer("⭐ and there",
                sc -> REND.equals(ref(sc.player())) && position(sc.player()) < 0.4f);
        playedOut(s, REND, 0.9f, "it plays out, nothing after it");
        s.check("two blows' FX", ctx -> {
            ctx.log("seen " + ctx.get(FX));
            return ctx.<FxSeen>get(FX).count("cleave") == 2;
        });
    }

    private static final String REND = BladeMoves.montage(BladeMoves.REND);

    /** Left after the second blow: it plays out to the end of its recovery, and nothing follows. */
    private static void leftAfterTwo(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the first blow", ctx -> REND.equals(ref(me(ctx))));
        s.timeoutMs(3_000).waitUntil("into its window", ctx -> position(me(ctx)) >= 0.2f);
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the second", ctx -> STRING.get(1).equals(ref(me(ctx))));
        playedOut(s, STRING.get(1), 0.75f, "⭐ left after two: the second played out its recovery, nothing after it");
    }

    /**
     * D held as the attack is pressed: the blow goes to the view's right, the body round before the blade is through.
     * No key held, the blow after it goes where the view looks.
     */
    private static void turnedByTheKeys(ScenarioBuilder s) {
        s.server("back at the start, nothing in front", sc -> {
            placeAll(sc);
            targetAside(sc);
        });
        s.ticks(5);
        s.step("hold D (the view's right) and press the attack, together", ctx -> {
            from(ctx);
            ctx.mc().options.keyRight.setDown(true);
            ClientKeys.hold(ATTACK, 1f);
        });
        s.timeoutMs(3_000).waitUntil("the first blow, its blade going through", ctx -> REND.equals(ref(me(ctx)))
                && position(me(ctx)) >= 0.18f);
        s.step("let go of both", ctx -> {
            ctx.mc().options.keyRight.setDown(false);
            ClientKeys.hold(ATTACK, 0f);
        });
        s.check("⭐ turned to the key before the blade goes through", ctx -> {
            float turned = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "the body turned %.1f° toward D", turned));
            return Math.abs(turned - 90f) < 10f;
        });
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the second, its blade going through", ctx -> STRING.get(1).equals(ref(me(ctx)))
                && position(me(ctx)) >= 0.18f);
        s.check("⭐ it went to the key's side; the second goes where the view looks", ctx -> {
            float turned = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "%.2f to the right; then the body %.1f° from the view", toRight(ctx),
                    turned));
            return toRight(ctx) > 0.4 && Math.abs(turned) < 10f;
        });
        playedOut(s, STRING.get(1), 0.75f, "it plays out");
        startFacingSouth(s);
    }

    /** Running, the attack is the lunge; off the ground, the cut in the air: here as the key is pressed, and there. */
    private static void byWhatTheBodyDoes(ScenarioBuilder s) {
        s.server("back at the start, nothing in front", sc -> {
            placeAll(sc);
            targetAside(sc);
        });
        s.step("run", ctx -> {
            ctx.mc().options.keyUp.setDown(true);
            ctx.mc().options.keySprint.setDown(true);
        });
        s.timeoutMs(3_000).waitUntil("running", ctx -> me(ctx).isSprinting());
        s.ticks(4);
        s.step("from here", BladeMovesScenario::from);
        blowOf(s, BladeMoves.LUNGE, "⭐ running: the lunge");
        s.step("stop", ctx -> {
            ctx.mc().options.keyUp.setDown(false);
            ctx.mc().options.keySprint.setDown(false);
        });
        playedOut(s, BladeMoves.montage(BladeMoves.LUNGE), 0.7f, "it plays out");
        s.check("⭐ carried far", ctx -> {
            ctx.log(String.format(Locale.ROOT, "the lunge went %.2f", ahead(ctx)));
            return ahead(ctx) > 1.8;
        });

        s.server("back at the start, nothing in front", sc -> {
            placeAll(sc);
            targetAside(sc);
        });
        s.ticks(5);
        s.step("jump", ctx -> ctx.mc().options.keyJump.setDown(true));
        s.timeoutMs(2_000).waitUntil("up", ctx -> !me(ctx).onGround());
        s.step("no more jumps", ctx -> ctx.mc().options.keyJump.setDown(false));
        s.ticks(4);
        blowOf(s, BladeMoves.AIR, "⭐ off the ground: the cut in the air");
        s.timeoutMs(3_000).waitUntil("over", ctx -> ref(me(ctx)).isEmpty() && me(ctx).onGround());
    }

    /** The attack pressed: {@code move} on this client, and on the server as well. */
    private static void blowOf(ScenarioBuilder s, String move, String what) {
        String montage = BladeMoves.montage(move);
        s.step("press the attack", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.timeoutMs(2_000).waitUntil(what, ctx -> {
            String now = ref(me(ctx));
            if (!now.isEmpty() && !montage.equals(now)) {
                throw new AssertionError("not " + move + ": " + now);
            }
            return montage.equals(now);
        });
        s.step("let go", ctx -> ClientKeys.hold(ATTACK, 0f));
        s.timeoutMs(2_000).waitUntilServer("⭐ and there", sc -> {
            String now = ref(sc.player());
            if (!now.isEmpty() && !montage.equals(now)) {
                throw new AssertionError("not " + move + " on the server: " + now);
            }
            return montage.equals(now);
        });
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

    /** The button kept down: the first blow, then the charge; let go before it is full, the drop, the ground whole. */
    private static void charge(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.server("no blows yet", sc -> sc.<List<Float>>get(BLOWS).clear());
        s.step("hold the left button", ctx -> {
            ctx.put(FX, new FxSeen());
            ctx.put(LAST, 0f);
            ClientKeys.hold(ATTACK, 1f);
        });
        s.timeoutMs(3_000).waitUntil("⭐ the first blow, then the charge", ctx -> onUntil(ctx, REND, CHARGE));
        s.check("⭐ charging here", ctx -> AbilitySystems.of(me(ctx)).hasTag(EsGameplayTags.STATE_CHARGING));
        s.timeoutMs(2_000).waitUntilServer("⭐ and there", sc -> AbilitySystems.of(sc.player())
                .hasTag(EsGameplayTags.STATE_CHARGING));
        s.timeoutMs(3_000).waitUntil("0.3 s into it", ctx -> look(ctx) && position(me(ctx)) >= 0.3f);
        s.step("let go in its wind-up", ctx -> {
            ClientKeys.hold(ATTACK, 0f);
            ctx.put(LAST, 0f);
            ctx.put(GAP, false);
            ctx.put(FROM_TICK, me(ctx).tickCount);
        });
        s.timeoutMs(3_000).waitUntil("the drop", ctx -> onUntil(ctx, CHARGE, BladeMoves.montage(BladeMoves.DROP)));
        s.check("⭐ as the wind-up ends, out of the charge, not out of the stance", ctx -> {
            int ticks = me(ctx).tickCount - ctx.<Integer>get(FROM_TICK);
            ctx.log("the drop " + ticks + " ticks after letting go, the charge last at " + ctx.get(LAST));
            return ticks <= 6 && ctx.<Float>get(LAST) >= 0.38f && !ctx.<Boolean>get(GAP);
        });
        s.timeoutMs(5_000).waitUntil("it plays out", ctx -> look(ctx) && ref(me(ctx)).isEmpty());
        s.serverTicks(10);
        s.checkServer("⭐ the first blow, then the drop's", sc -> {
            List<Float> blows = sc.get(BLOWS);
            sc.log("blows " + blows);
            return blows.equals(List.of(BladeMoves.REND_DAMAGE, BladeMoves.DROP_DAMAGE));
        });
        s.check("⭐ the charge's FX and the drop's; not full, no crack", ctx -> {
            FxSeen fx = ctx.get(FX);
            ctx.log("seen " + fx);
            return fx.count("charge") == 1
                    && fx.count("charge_ground") == 1
                    && fx.count("charge_hold") == 0
                    && fx.count("cleave") == 2
                    && fx.count("charge_release") == 1
                    && fx.count("charge_release_ground") == 1
                    && fx.count("sunder") == 0;
        });
        s.check("⭐ the drop shown on the body struck",
                ctx -> ctx.<FxSeen>get(FX).onStruck(BladeMoves.HEAVY_HIT_CUE) == 1);
    }

    private static final String CHARGE = BladeMoves.montage(BladeMoves.CHARGE);

    /**
     * Held long, full after a second; the hold's FX play the whole hold, lap after lap of its loop, not only its first.
     * Let go, the full drop at once, splitting the ground: the crack's FX, and a body put on the crack as the blade
     * lands hurt every half second until it fades.
     */
    private static void longCharge(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.server("no blows yet", sc -> sc.<List<Float>>get(BLOWS).clear());
        s.step("hold the left button", ctx -> {
            heard(ctx).clear();
            ctx.put(FX, new FxSeen());
            ctx.put(LAST, 0f);
            ClientKeys.hold(ATTACK, 1f);
        });
        s.timeoutMs(3_000).waitUntil("the charge", ctx -> onUntil(ctx, REND, CHARGE));
        s.step("when", ctx -> {
            ctx.put(STARTED_TICK, me(ctx).tickCount);
            ctx.put(LAST, 0f);
        });
        s.timeoutMs(3_000).waitUntil("⭐ full", ctx -> onUntil(ctx, CHARGE, BladeMoves.montage(BladeMoves.CHARGED)));
        s.step("how long it took", ctx -> {
            ctx.log("full " + (me(ctx).tickCount - ctx.<Integer>get(STARTED_TICK)) + " ticks into the charge");
            ctx.put(STARTED_TICK, me(ctx).tickCount);
            ctx.put(HOLD_SEEN, -1);
            ctx.put(HOLD_GAP, 0);
        });
        s.timeoutMs(8_000).waitUntil("held four seconds more, the hold's FX frame by frame", ctx -> {
            look(ctx);
            int into = me(ctx).tickCount - ctx.<Integer>get(STARTED_TICK);
            if (FxSeen.aliveNow(me(ctx), "charge_hold") > 0 && FxSeen.aliveNow(me(ctx), "charge_hold_ground") > 0) {
                int last = ctx.get(HOLD_SEEN);
                if (last >= 0) {
                    ctx.put(HOLD_GAP, Math.max(ctx.<Integer>get(HOLD_GAP), into - last));
                }
                ctx.put(HOLD_SEEN, into);
            }
            return into >= 80;
        });
        s.check("⭐ the hold's FX, on the blade and on the ground, all the hold", ctx -> {
            int last = ctx.get(HOLD_SEEN);
            int gap = ctx.get(HOLD_GAP);
            ctx.log("the hold's FX last seen " + last + " ticks in, the longest gap " + gap + " ticks, seen "
                    + ctx.get(FX));
            return last >= 78 && gap <= 2;
        });
        s.check("⭐ heard rising once, full once, and held on since", ctx -> {
            SoundsHeard heard = heard(ctx);
            return heard.count(CHARGE_HEARD) == 1
                    && heard.count(CHARGE_FULL_HEARD) == 1
                    && heard.volume(CHARGE_HEARD) == 0f
                    && heard.volume(CHARGE_LOOP_HEARD) == 1f;
        });
        s.step("let go", ctx -> {
            ClientKeys.hold(ATTACK, 0f);
            ctx.put(FROM_TICK, me(ctx).tickCount);
        });
        s.timeoutMs(3_000).waitUntil("⭐ the full drop", ctx -> look(ctx)
                && BladeMoves.montage(BladeMoves.FULL_DROP).equals(ref(me(ctx))));
        s.check("⭐ at once", ctx -> me(ctx).tickCount - ctx.<Integer>get(FROM_TICK) <= 1);
        s.timeoutMs(1_000).waitUntil("⭐ what was held no longer heard",
                ctx -> heard(ctx).volume(CHARGE_LOOP_HEARD) == 0f);
        s.timeoutMs(3_000).waitUntilServer("its blow on the body in front",
                sc -> sc.<List<Float>>get(BLOWS).size() >= 2);
        s.server("the body in front put on the crack, as the blade lands", sc -> {
            ServerPlayer player = sc.player();
            Entity target = sc.level().getEntity(sc.<Integer>get(TARGET));
            target.moveTo(player.getX(), player.getY(), player.getZ() + ON_THE_CRACK, 180f, 0f);
        });
        s.timeoutMs(5_000).waitUntil("it plays out", ctx -> look(ctx) && ref(me(ctx)).isEmpty());
        // the crack stays 2.35 s from the blade's landing
        s.serverTicks(45);
        s.checkServer("⭐ the full drop's blow; then the crack's, every half second the body is on it", sc -> {
            List<Float> blows = sc.get(BLOWS);
            sc.log("blows " + blows);
            return blows.size() >= 5
                    && blows.get(0) == BladeMoves.REND_DAMAGE
                    && blows.get(1) == BladeMoves.FULL_DROP_DAMAGE
                    && blows.subList(2, blows.size()).stream().allMatch(b -> b == BladeMoves.RIFT_DAMAGE);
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

    /** On the full drop's crack, blocks ahead of the body: on its first part, 1.83 long from where the blade lands. */
    private static final double ON_THE_CRACK = 4.1;

    // ---- the guard

    /**
     * Held: just raised, a blow from in front is parried and struck aside; held on, one is blocked to a fifth, the
     * guard reeling; walking on under it, blocking all the while across its loop; let go, lowered. Parried again and
     * the attack pressed, the riposte.
     */
    private static void guard(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.server("a blow with no guard, for what a blow is", sc -> sc.put(BARE, blowOn(sc)));
        s.checkServer("it lands", sc -> {
            float bare = sc.get(BARE);
            sc.log("a bare blow took " + bare);
            return bare > 5f;
        });
        parry(s);
        s.timeoutMs(3_000).waitUntil("⭐ the parry shown at the blade", ctx -> look(ctx)
                && ctx.<FxSeen>get(FX).onWielder(BladeMoves.PARRIED_CUE) == 1);
        s.timeoutMs(3_000).waitUntil("back to holding", ctx -> BladeMoves.GUARD_LOOP.equals(section(me(ctx))));
        s.timeoutMs(3_000).waitUntilServer("and there, past the parry", sc -> {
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

        s.server("knocked down", sc -> WeaponYard.knocksDown(sc.player(), sc.player()));
        s.timeoutMs(3_000).waitUntil("the guard over", ctx -> WeaponYard.isDown(me(ctx))
                && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.GUARD));
        s.timeoutMs(4_000).waitUntil("⭐ up again, and the guard with them, its key held all along",
                ctx -> BladeMoves.GUARD_LOOP.equals(section(me(ctx))));
        s.timeoutMs(3_000).waitUntilServer("⭐ and there", sc -> AbilitySystems.of(sc.player())
                .hasTag(EsGameplayTags.STATE_GUARD_BLOCKING) && BladeMoves.GUARD_LOOP.equals(section(sc.player())));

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
        guardOver(s);
        s.checkServer("⭐ blocking nothing", sc -> !AbilitySystems.of(sc.player())
                .hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));

        s.server("back at the start", BladeMovesScenario::placeAll);
        s.server("no blows yet", sc -> sc.<List<Float>>get(BLOWS).clear());
        parry(s);
        blowOf(s, BladeMoves.RIPOSTE, "⭐ the attack now: the riposte");
        s.step("the guard let go", ctx -> ClientKeys.hold(GUARD, 0f));
        s.timeoutMs(3_000).waitUntilServer("⭐ its blow lands", sc -> sc.<List<Float>>get(BLOWS)
                .equals(List.of(BladeMoves.RIPOSTE_DAMAGE)));
        s.timeoutMs(3_000).waitUntil("over", ctx -> ref(me(ctx)).isEmpty());
    }

    /** The guard pressed and held, struck as it is raised: parried, struck aside here, the riposte open. */
    private static void parry(ScenarioBuilder s) {
        s.step("hold the right button", ctx -> {
            ctx.put(FX, new FxSeen());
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
        s.timeoutMs(3_000).waitUntil("⭐ struck aside here, on the upper body", ctx -> look(ctx)
                && BladeMoves.GUARD_MONTAGE.equals(ref(me(ctx)))
                && BladeMoves.GUARD_PARRY.equals(section(me(ctx))));
        s.check("⭐ the riposte open", ctx -> BladeMoves.ripostes(AbilitySystems.of(me(ctx))));
    }

    /**
     * The guard cuts a charge and a blow at its start, on the player's own client as pressed and on the server; and its
     * key kept down through a dash, it is up again after it.
     */
    private static void guardCuts(ScenarioBuilder s) {
        s.server("back at the start", BladeMovesScenario::placeAll);
        s.step("hold the left button", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.timeoutMs(3_000).waitUntil("the charge, 0.2 s in", ctx -> look(ctx) && CHARGE.equals(ref(me(ctx)))
                && position(me(ctx)) >= 0.2f);
        s.step("hold the right button too", ctx -> ClientKeys.hold(GUARD, 1f));
        guardCut(s, "⭐ the guard cut the charge");
        s.timeoutMs(1_000).waitUntil("⭐ and what is heard of it",
                ctx -> heard(ctx).volume(CHARGE_HEARD) == 0f);
        s.step("let go of both", ctx -> {
            ClientKeys.hold(ATTACK, 0f);
            ClientKeys.hold(GUARD, 0f);
        });
        guardOver(s);
        tap(s, ATTACK);
        s.timeoutMs(3_000).waitUntil("the first blow", ctx -> look(ctx) && REND.equals(ref(me(ctx))));
        s.step("hold the right button", ctx -> ClientKeys.hold(GUARD, 1f));
        guardCut(s, "⭐ the guard cut the blow, long before its cancel point");
        s.ticks(6);
        s.step("a dash, the guard's key kept down", ctx -> ClientKeys.hold(DODGE, 1f));
        s.timeoutMs(2_000).waitUntil("the dash", ctx -> BladeMoves.DASH_MONTAGE.equals(ref(me(ctx))));
        s.step("the dodge let go", ctx -> ClientKeys.hold(DODGE, 0f));
        guardCut(s, "⭐ the guard up again after it");
        s.step("let go", ctx -> ClientKeys.hold(GUARD, 0f));
        guardOver(s);
    }

    private static void guardCut(ScenarioBuilder s, String what) {
        s.timeoutMs(2_000).waitUntil(what, ctx -> look(ctx)
                && BladeMoves.GUARD_MONTAGE.equals(ref(me(ctx)))
                && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.MOVES));
        s.timeoutMs(2_000).waitUntilServer("⭐ and there", sc -> BladeMoves.GUARD_MONTAGE.equals(ref(sc.player()))
                && !AbilitySystems.of(sc.player()).isAbilityActive(BladeMoves.MOVES));
    }

    /** The body in front out of the way of a blow meant to meet nothing. */
    private static void targetAside(ServerContext sc) {
        BlockPos at = sc.get(START);
        sc.level().getEntity(sc.<Integer>get(TARGET)).moveTo(at.getX() + 0.5, at.getY(), at.getZ() - 6, 0f, 0f);
    }

    private static void guardOver(ScenarioBuilder s) {
        s.timeoutMs(3_000).waitUntil("the guard over", ctx -> ref(me(ctx)).isEmpty()
                && !AbilitySystems.of(me(ctx)).isAbilityActive(BladeMoves.GUARD));
        s.timeoutMs(2_000).waitUntilServer("and there",
                sc -> !AbilitySystems.of(sc.player()).isAbilityActive(BladeMoves.GUARD));
    }

    // ---- the skill

    /**
     * Aimed beside a body some way off: two crescents fly to it, drawn here as they are let go, the first cutting into it
     * until the second bursts there; and not again until its slot has cooled down.
     */
    private static void skill(ScenarioBuilder s) {
        startFacingSouth(s);
        s.server("the body some way off, stamina enough, no blows yet", sc -> {
            BlockPos at = sc.get(START);
            sc.level().getEntity(sc.<Integer>get(TARGET)).moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 9, 180f, 0f);
            AbilitySystems.of(sc.player()).attributes().setBase(AttributeSets.STAMINA, Stamina.MAX);
            sc.<List<Float>>get(BLOWS).clear();
        });
        s.timeoutMs(3_000).waitUntil("full here, the body there", ctx -> stamina(me(ctx)) == Stamina.MAX
                && target(ctx).distanceTo(me(ctx)) > 6);
        s.step("aim beside it, and press", ctx -> {
            heard(ctx).clear();
            ctx.put(FX, new FxSeen());
            me(ctx).setYRot(-8f);
            ClientKeys.hold(SKILL, 1f);
        });
        s.timeoutMs(1_000).waitUntil("⭐ its take begins", ctx -> look(ctx) && BladeEclipse.MONTAGE.equals(ref(me(ctx))));
        s.step("let go", ctx -> ClientKeys.hold(SKILL, 0f));
        s.check("⭐ paid for here as it starts", ctx -> stamina(me(ctx)) == Stamina.MAX - BladeEclipse.COST);
        s.timeoutMs(2_000).waitUntil("⭐ the first crescent", ctx -> look(ctx) && crescents(ctx) == 1);
        s.timeoutMs(2_000).waitUntil("⭐ the second after it", ctx -> look(ctx) && crescents(ctx) == 2);
        s.timeoutMs(3_000).waitUntilServer("⭐ the burst",
                sc -> sc.<List<Float>>get(BLOWS).contains(BladeEclipse.BURST_DAMAGE));
        s.check("⭐ cooling down here", ctx -> {
            AbilitySystemComponent system = AbilitySystems.of(me(ctx));
            return system.cooldownTimeRemaining(system.abilityNamed(BladeEclipse.ID).handle()).remaining()
                    > BladeEclipse.COOLDOWN - 3;
        });
        s.timeoutMs(3_000).waitUntil("it plays out, nothing left in the air",
                ctx -> look(ctx) && ref(me(ctx)).isEmpty() && crescents(ctx) == 0);
        s.checkServer("⭐ gone into, bitten, gone into again and the burst", sc -> {
            List<Float> blows = sc.get(BLOWS);
            sc.log("blows " + blows);
            int bites = Collections.frequency(blows, BladeEclipse.BITE_DAMAGE);
            return bites >= 2 && blows.size() == bites + 3
                    && blows.getFirst() == BladeEclipse.PASS_DAMAGE
                    && blows.getLast() == BladeEclipse.BURST_DAMAGE;
        });
        s.check("⭐ its FX on the blade", ctx -> {
            FxSeen fx = ctx.get(FX);
            ctx.log("seen " + fx);
            return fx.count("crescent_gather") == 1 && fx.count("cleave") == 2;
        });
        s.check("⭐ heard: let go twice, cutting on, the burst", ctx -> {
            SoundsHeard heard = heard(ctx);
            return heard.count("blade.eclipse_cast") == 2
                    && heard.count("blade.eclipse_bites") == 1
                    && heard.count("blade.eclipse") == 1;
        });
        s.step("press again, too soon", ctx -> ClientKeys.hold(SKILL, 1f));
        s.ticks(3);
        s.step("let go", ctx -> ClientKeys.hold(SKILL, 0f));
        s.ticks(3);
        s.check("⭐ nothing", ctx -> ref(me(ctx)).isEmpty());
    }

    private static int crescents(TestContext ctx) {
        int found = 0;
        for (PrefabInstance tree : LocalPrefabs.in(ctx.mc().level)) {
            found += tree.root() != null && tree.root().getComponent(EclipseComponent.class) != null ? 1 : 0;
        }
        return found;
    }

    // ---- the dash

    /**
     * Toward a held key: turned that way, then on; with none held, ahead; pressed again in its tail with a key held, a
     * dash of its own that way. Its FX, and its stamina, on both sides.
     */
    private static void dash(ScenarioBuilder s) {
        s.server("stamina full", sc -> AbilitySystems.of(sc.player()).attributes()
                .setBase(AttributeSets.STAMINA, Stamina.MAX));
        s.timeoutMs(3_000).waitUntil("full here", ctx -> stamina(me(ctx)) == Stamina.MAX);
        startFacingSouth(s);
        // the dodge reads the keys as they are this frame: D pressed with it, not ahead of it
        s.step("hold D (the view's right) and press the dodge, together", ctx -> {
            ctx.put(FX, new FxSeen());
            from(ctx);
            ctx.mc().options.keyRight.setDown(true);
            ClientKeys.hold(DODGE, 1f);
        });
        s.timeoutMs(2_000).waitUntil("the dash", ctx -> look(ctx) && BladeMoves.DASH_MONTAGE.equals(ref(me(ctx))));
        s.step("let go of the dodge", ctx -> ClientKeys.hold(DODGE, 0f));
        s.step("its stamina", ctx -> ctx.put(STAMINA_AT_DASH, stamina(me(ctx))));
        s.check("⭐ paid for here as it starts", ctx -> ctx.<Float>get(STAMINA_AT_DASH)
                == Stamina.MAX - Stamina.DODGE_COST);
        s.timeoutMs(2_000).waitUntilServer("⭐ and there", sc -> {
            float stamina = AbilitySystems.of(sc.player()).attributes().current(AttributeSets.STAMINA);
            return stamina >= Stamina.MAX - Stamina.DODGE_COST - 0.01f
                    && stamina < Stamina.MAX - Stamina.DODGE_COST + 5.01f;
        });
        s.timeoutMs(3_000).waitUntil("it plays out", ctx -> look(ctx) && ref(me(ctx)).isEmpty());
        s.step("let go of D", ctx -> ctx.mc().options.keyRight.setDown(false));
        s.check("⭐ to the view's right: the body turned that way and went", ctx -> {
            double right = toRight(ctx);
            double ahead = ahead(ctx);
            float facing = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - ctx.<Float>get(BODY_YAW));
            ctx.log(String.format(Locale.ROOT, "dashed %.2f to the right, %.2f ahead; the body turned %.1f°", right,
                    ahead, facing));
            return right > 4.3 && Math.abs(ahead) < 0.1 * right && Math.abs(facing - 90f) < 5f;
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
            return ahead > 4.3 && Math.abs(right) < 0.1 * ahead && Math.abs(facing) < 5f;
        });

        // back: the longest turn, round before the dash has gone anywhere much
        s.server("stamina full", sc -> AbilitySystems.of(sc.player()).attributes()
                .setBase(AttributeSets.STAMINA, Stamina.MAX));
        s.timeoutMs(3_000).waitUntil("full here", ctx -> stamina(me(ctx)) == Stamina.MAX);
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
            return back > 4.3 && Math.abs(right) < 0.1 * back && Math.abs(Math.abs(facing) - 180f) < 5f;
        });

        // pressed again in its tail with D held: a dash of its own, turned to D — the dash holds jumping and crouching,
        // not the keys a dash goes by
        s.server("stamina full", sc -> AbilitySystems.of(sc.player()).attributes()
                .setBase(AttributeSets.STAMINA, Stamina.MAX));
        startFacingSouth(s);
        s.step("press the dodge, no key held", ctx -> {
            from(ctx);
            ClientKeys.hold(DODGE, 1f);
        });
        s.ticks(2);
        s.step("let go of it", ctx -> ClientKeys.hold(DODGE, 0f));
        s.timeoutMs(2_000).waitUntil("into its tail", ctx -> BladeMoves.DASH_MONTAGE.equals(ref(me(ctx)))
                && position(me(ctx)) >= BladeMoveAssets.DASH_CUT_FROM);
        s.step("hold D and press the dodge again", ctx -> {
            ctx.mc().options.keyRight.setDown(true);
            ClientKeys.hold(DODGE, 1f);
        });
        s.ticks(2);
        s.step("let go of the dodge", ctx -> ClientKeys.hold(DODGE, 0f));
        s.timeoutMs(2_000).waitUntil("⭐ a dash of its own", ctx -> BladeMoves.DASH_MONTAGE.equals(ref(me(ctx)))
                && position(me(ctx)) < 0.3f);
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
            AbilitySystems.of(sc.player()).attributes().setBase(AttributeSets.STAMINA, Stamina.MAX);
        });
        s.timeoutMs(3_000).waitUntil("full here", ctx -> stamina(me(ctx)) == Stamina.MAX);
        startFacingSouth(s);

        watch(s);
        s.step("listen", ctx -> heard(ctx).clear());
        s.server("bitten", BladeMovesScenario::bite);
        wounds(s, "⭐ the wound seen", 1);
        s.check("⭐ and heard, half of what the player has", ctx -> heard(ctx).count(HURT_HEAVY) == 1);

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
        s.check("⭐ not heard as a heavy one, nor was the one parried", ctx -> heard(ctx).count(HURT_HEAVY) == 1);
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

    private static SoundsHeard heard(TestContext ctx) {
        return ctx.get(HEARD);
    }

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

    /** Looks at the FX alive this frame, and at how fast the move plays; always true, to sit in a wait's condition. */
    private static boolean look(TestContext ctx) {
        FxSeen fx = ctx.get(FX);
        if (fx != null) {
            fx.look(me(ctx), target(ctx));
        }
        MontageInstance playing = playing(me(ctx));
        Set<String> heldIn = ctx.get(HELD_IN);
        if (playing != null && heldIn != null) {
            ctx.put(PACE, playing.playRate());
            if (playing.playRate() < 0.1f) {
                heldIn.add(playing.assetRef());
            }
        }
        return true;
    }

    static void command(ServerContext sc, String command) {
        sc.server().getCommands().performPrefixedCommand(
                sc.player().createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }
}
