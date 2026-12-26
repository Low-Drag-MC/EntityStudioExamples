package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.animgraph.ir.VarType;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.target.PlayerViewPoints;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.BodyFacing;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.BlueprintJavaUpdates;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.preload.ESPreload;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BowFinish;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.BowSounds;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import com.lowdragmc.esexamples.cinderfall.StarArrowComponent;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import com.lowdragmc.esexamples.cinderfall.StarEchoComponent;
import com.lowdragmc.esexamples.cinderfall.StarHuntComponent;
import com.lowdragmc.esexamples.cinderfall.StarRainComponent;
import com.lowdragmc.esexamples.cinderfall.WeaponAim;
import com.lowdragmc.esexamples.cinderfall.XingqiStanceUpdate;
import com.lowdragmc.esexamples.cinderfall.dev.BowMoveAssets;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.photon.client.fx.FXPreloader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The bow's moves played as a player plays them, by its keys, watched frame by frame on the player's own client, where
 * they play first, and on the server, which hurts what they hit: how many frames after a press the body moves, that an
 * arrow is there in the frame the string is let go, and that it ends where the crosshair was; the string of three, an
 * arrow drawn in full at three pitches, the closer view, the dodge that neither turns the body nor lets the string
 * down, a blow dodged as it lands and its counter, the hunt, the rain, the dragon finished behind the player's back,
 * and the bow put away with nothing of it left;
 * and of each of these every sound of the bow's that is asked for, as often as it should be and no other.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_bow",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BowMovesScenario implements UIScenario {

    private static final String START = "xingqi.start";
    private static final String WORE_BODY = "xingqi.wore_body";
    private static final String DIFFICULTY = "xingqi.difficulty";
    private static final String TARGET = "xingqi.target";
    private static final String BLOWS = "xingqi.blows";
    private static final String EAR = "xingqi.ear";
    private static final String WATCH = "xingqi.watch";
    private static final String HEARD = "xingqi.heard";
    private static final String FROM = "xingqi.from";
    private static final String CAMERA_WAS = "xingqi.camera_was";
    private static final String OFF_STANDING = "xingqi.off_standing";
    private static final String SHAFT = "xingqi.shaft";
    private static final String DRAGON = "xingqi.dragon";

    private static final KeySpec SHOOT = KeySpec.raw(BowMoves.SHOOT_KEY);
    private static final KeySpec FOCUS = KeySpec.raw(BowMoves.FOCUS_KEY);
    private static final KeySpec DODGE = KeySpec.raw(BowMoveAssets.DODGE_KEY);
    private static final KeySpec HUNT = KeySpec.raw(BowMoves.HUNT_KEY);
    private static final KeySpec RAIN = KeySpec.raw(BowMoves.RAIN_KEY);

    private static final int BOW_SLOT = 0;
    private static final int EMPTY_SLOT = 1;
    /** How far in front of the player the struck body stands, blocks, and the wall behind it. */
    private static final double TARGET_AHEAD = 10;

    private static final int WALL_AHEAD = 22;

    private static final double DRAGON_BEHIND = 14;

    /** Clicks in a row, and the ticks between two: just under {@link BowMoves#CHAIN}. */
    private static final int CLICKS = 6;

    private static final int CLICKS_APART = 8;

    /** How far off the crosshair's line an arrow may end, blocks: its own thickness. */
    private static final double OFF_LINE = 0.13;

    @Override
    public void configure(ScenarioOptions options) {
        // no pause after a step: what follows a press is counted in frames
        options.tags("es_examples", "world", "cinderfall")
                .scenarioTimeoutMs(300_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("an empty hand", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
        s.timeoutMs(5_000).waitUntilServer("there too", sc -> sc.player().getInventory().selected == EMPTY_SLOT);
        s.setGameMode(GameType.SURVIVAL).server("level ground, a body in front and a wall behind it, the built-in"
                + " player worn, the bow in the hotbar", BowMovesScenario::prepare);
        s.check("the bow's sounds are registered, without which its takes and its string are silent", ctx -> {
            List<String> missing = BowMovesScenario.missingSounds();
            ctx.log("missing " + missing);
            return missing.isEmpty();
        });
        s.timeoutMs(5_000).waitUntil("the body in front is here", ctx -> target(ctx) != null);
        // loaded as the world is entered: a frame long enough to load in can pass over a whole quick take
        s.timeoutMs(60_000).waitUntil("what the bow plays loaded",
                ctx -> ESPreload.client().isPreloaded(HeldWeapons.XINGQI)
                        && ESPreload.client().pendingJobs() + FXPreloader.pendingJobs() == 0);
        // and in hand once before anything is counted: the frame it is first worn in is as long as the take it plays
        s.step("the bow, for the first time", ctx -> ctx.mc().player.getInventory().selected = BOW_SLOT);
        s.timeoutMs(15_000).waitUntil("worn", ctx -> given(ctx.mc().player));
        s.ticks(20);
        s.step("and away", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
        s.timeoutMs(5_000).waitUntil("not worn", ctx -> !given(ctx.mc().player));
        s.timeoutMs(5_000).waitUntilServer("nor there", sc -> !given(sc.player()));
        s.ticks(20);

        s.step("watch every frame, from behind", ctx -> {
            ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Watch watch = new Watch();
            ctx.put(WATCH, watch);
            NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, watch);
            ctx.put(HEARD, new SoundsHeard());
        });
        s.step("take the bow", ctx -> ctx.mc().player.getInventory().selected = BOW_SLOT);
        s.timeoutMs(15_000).waitUntil("the bow's moves given here", ctx -> given(ctx.mc().player));
        s.timeoutMs(5_000).waitUntilServer("and there", sc -> given(sc.player()));

        s.timeoutMs(3_000).waitUntil("⭐ taken in hand", ctx -> watch(ctx).seen(BowMoves.EQUIP_MONTAGE) == 1);
        s.ticks(3);
        heard(s, Map.of("equip", 1));
        back(s, 0f);

        facesTheCamera(s);
        string(s);
        everyClick(s);
        for (float pitch : new float[] {0f, -14f, 9f}) {
            drawnInFull(s, pitch);
        }
        closer(s);
        dodge(s);
        dodgedAsItLands(s);
        hunt(s);
        rain(s);
        finish(s);
        putAway(s);

        s.teardown("keys, the view, the watch", ctx -> {
            ClientKeys.clearOverrides();
            release(ctx);
            ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
            Watch watch = ctx.get(WATCH);
            if (watch != null) {
                NeoForge.EVENT_BUS.unregister(watch);
            }
            SoundsHeard heard = ctx.get(HEARD);
            if (heard != null) {
                heard.close();
            }
        });
        s.teardownServer("the body in front, the bow, the body, the difficulty", BowMovesScenario::clear);
    }

    // ---- facing

    /**
     * Held, the bow has the body face as the camera does, standing and walking to either side. As it is rendered the
     * hips and the legs go with the walk, the head, or with the string drawn the arrow, with the view.
     */
    private static void facesTheCamera(ScenarioBuilder s) {
        s.step("look to the right", ctx -> ctx.mc().player.setYRot(70f));
        s.timeoutMs(2_000).waitUntil("⭐ the body turns with the view", ctx -> offTheView(ctx) < 3f);
        s.step("walk left", ctx -> ctx.mc().options.keyLeft.setDown(true));
        s.ticks(12);
        s.check("⭐ and stays with it sidestepping", ctx -> {
            ctx.log(String.format(Locale.ROOT, "%.1f degrees off the view, %.2f blocks a tick", offTheView(ctx),
                    ctx.mc().player.getDeltaMovement().horizontalDistance()));
            return offTheView(ctx) < 5f && ctx.mc().player.getDeltaMovement().horizontalDistance() > 0.05;
        });
        s.check("⭐ as it is drawn, the hips go with the walk and the head with the view", ctx -> {
            float hips = drawnTo(ctx, "hips");
            float head = drawnTo(ctx, "head");
            float steps = steps(ctx);
            ctx.log(String.format(Locale.ROOT, "right of the view: the hips %.1f degrees, the head %.1f; the steps "
                    + "%.1f right of the hips", hips, head, steps));
            return hips < -40f && hips > -60f && Math.abs(head) < 20f && Math.abs(steps + 40f) < 8f;
        });
        s.step("stop", BowMovesScenario::release);
        s.step("draw", ctx -> ClientKeys.hold(SHOOT, 1f));
        s.timeoutMs(3_000).waitUntil("drawn in full", ctx -> bow(ctx).drawnFor() >= BowMoves.FULL_AT + 0.05f);
        s.ticks(6);
        s.check("⭐ the arrow with the aim, standing", ctx -> {
            double off = offItsAim(ctx);
            ctx.put(OFF_STANDING, off);
            ctx.log(String.format(Locale.ROOT, "%.1f degrees off", off));
            return off < 5;
        });
        for (boolean left : new boolean[] {true, false}) {
            s.step(left ? "walk left" : "walk right", ctx -> {
                release(ctx);
                (left ? ctx.mc().options.keyLeft : ctx.mc().options.keyRight).setDown(true);
            });
            s.ticks(14);
            s.check("⭐ the hips and the steps with the walk, the arrow with the aim", ctx -> {
                double off = offItsAim(ctx);
                double standing = ctx.get(OFF_STANDING);
                float hips = drawnTo(ctx, "hips");
                float steps = steps(ctx);
                ctx.log(String.format(Locale.ROOT, "the hips %.1f degrees right of the view, the steps %.1f of the "
                        + "hips, the arrow %.1f off its aim", hips, steps, off));
                return (left ? hips < -15f : hips > 60f)
                        && Math.abs(steps - (left ? -70f : 20f)) < 8f
                        && off < standing + 1.5;
            });
        }
        s.step("stop", BowMovesScenario::release);
        s.step("lower it", ctx -> ClientKeys.hold(SHOOT, 0f));
        s.timeoutMs(3_000).waitUntil("the string let down", ctx -> playing(me(ctx)).isEmpty());
        // off the ground first: on it a tick lets nobody fly
        s.step("up", ctx -> ctx.mc().options.keyJump.setDown(true));
        s.timeoutMs(2_000).waitUntil("off the ground", ctx -> !ctx.mc().player.onGround());
        s.server("let it fly", sc -> fly(sc, true));
        s.timeoutMs(3_000).waitUntil("flying", ctx -> ctx.mc().player.getAbilities().flying);
        s.ticks(8);
        s.step("and to the left", ctx -> {
            ctx.mc().options.keyJump.setDown(false);
            ctx.mc().options.keyLeft.setDown(true);
        });
        s.ticks(12);
        s.check("⭐ in flight the hips are the flight's own", ctx -> {
            double going = ctx.mc().player.getDeltaMovement().horizontalDistance();
            ctx.log(String.format(Locale.ROOT, "%.2f blocks a tick, the hips turned %.1f degrees", going,
                    hipsTurn(ctx)));
            return ctx.mc().player.getAbilities().flying && going > 0.05 && Math.abs(hipsTurn(ctx)) < 1f;
        });
        s.step("stop", BowMovesScenario::release);
        s.server("down again", sc -> fly(sc, false));
        s.timeoutMs(5_000).waitUntil("on the ground", ctx -> ctx.mc().player.onGround());
    }

    private static void fly(ServerContext sc, boolean flies) {
        sc.player().getAbilities().mayfly = flies;
        sc.player().getAbilities().flying = flies;
        sc.player().onUpdateAbilities();
    }

    /** Degrees right of the view a bone of the body is turned, as it is drawn. */
    private static float drawnTo(TestContext ctx, String bone) {
        ESObject body = ESEntityRuntime.instance(me(ctx), ESMount.BODY).root();
        Vector3f ahead = body.findByName(bone).levelRotation(1f).transform(new Vector3f(0f, 0f, 1f));
        return Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z)) - me(ctx).getYRot());
    }

    /** Degrees right of where the hips are going that the legs step. */
    private static float steps(TestContext ctx) {
        AnimGraphInstance stance = stance(ctx);
        return stance.getParam(BlueprintJavaUpdates.slot(stance, XingqiStanceUpdate.DIRECTION, VarType.FLOAT));
    }

    /** Degrees to the right the bow's stance turns the hips. */
    private static float hipsTurn(TestContext ctx) {
        AnimGraphInstance stance = stance(ctx);
        return -stance.getParam(BlueprintJavaUpdates.slot(stance, XingqiStanceUpdate.HIPS, VarType.VECTOR) + 1);
    }

    private static AnimGraphInstance stance(TestContext ctx) {
        return ESEntityRuntime.instance(me(ctx), ESMount.BODY)
                .root()
                .getComponentInChildren(AnimationBlueprintComponent.class)
                .linkedInstances()
                .values()
                .stream()
                .filter(each -> BlueprintJavaUpdates.slot(each, XingqiStanceUpdate.STEPPING, VarType.FLOAT) >= 0)
                .findFirst()
                .orElseThrow();
    }

    /** Degrees between where the arrow on the string points, as it is drawn, and what the crosshair is on. */
    private static double offItsAim(TestContext ctx) {
        ESObject tip = ESEntityRuntime.instance(me(ctx), HeldWeapons.MOUNT).root().findByName(StarBowComponent.TIP);
        Vec3 points = new Vec3(tip.levelRotation(1f).transform(new Vector3f(0f, 0f, 1f)));
        Vec3 to = WeaponAim.of(me(ctx)).point().subtract(tip.levelPosition(1f)).normalize();
        return Math.toDegrees(Math.acos(Math.clamp(points.dot(to), -1, 1)));
    }

    private static float offTheView(TestContext ctx) {
        return Math.abs(Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - me(ctx).getYRot()));
    }

    // ---- shooting

    /** Three presses: each moves the body at once, lets an arrow go in its take, and hurts the one in front once. */
    private static void string(ScenarioBuilder s) {
        back(s, 0f);
        s.check("⭐ the crosshair is on the body in front", ctx -> {
            return WeaponAim.of(me(ctx)).target() == target(ctx) && bow(ctx).isOnTarget();
        });
        for (int i = 0; i < BowMoves.QUICK_MONTAGES.length; i++) {
            String take = BowMoves.QUICK_MONTAGES[i];
            s.step("press", ctx -> {
                watch(ctx).begin();
                ClientKeys.hold(SHOOT, 1f);
            });
            s.timeoutMs(2_000).waitUntil("⭐ its take begins", ctx -> watch(ctx).began(take) >= 0);
            s.check("⭐ in the frame after the press at the latest", ctx -> {
                ctx.log("the take is there after " + watch(ctx).began(take) + " frames");
                return watch(ctx).began(take) <= 1;
            });
            s.step("let go", ctx -> ClientKeys.hold(SHOOT, 0f));
            s.timeoutMs(2_000).waitUntil("its arrow flies", ctx -> watch(ctx).loosed() != null);
            s.ticks(9);
        }
        s.timeoutMs(3_000).waitUntil("the string played out", ctx -> playing(me(ctx)).isEmpty());
        s.timeoutMs(3_000).waitUntilServer("⭐ three arrows, each its own damage",
                sc -> blows(sc).equals(List.of(2.5f, 2.5f, 3.5f)));
        s.check("⭐ an arrow drawn for each, ending on the body", ctx -> {
            ctx.log("landed " + watch(ctx).landings());
            return watch(ctx).landings().size() == 3
                    && watch(ctx).landings().stream().allMatch(each -> each.offLine() < OFF_LINE
                            && target(ctx).getBoundingBox().inflate(0.2).contains(each.at()));
        });
        heard(s, Map.of("draw", 3, "loose_light", 3, "fly", 3, "hit_flesh", 3));
    }

    /**
     * Clicking a little faster than the bow shoots: each click is an arrow, also one that falls between the end of a
     * take, which comes with a frame, and the next arrow's time, which comes with a tick.
     */
    private static void everyClick(ScenarioBuilder s) {
        back(s, 0f);
        s.step("begin", ctx -> watch(ctx).begin());
        for (int i = 0; i < CLICKS; i++) {
            s.step("press", ctx -> ClientKeys.hold(SHOOT, 1f));
            s.ticks(2);
            s.step("let go", ctx -> ClientKeys.hold(SHOOT, 0f));
            s.ticks(CLICKS_APART - 2);
        }
        s.timeoutMs(3_000).waitUntil("played out", ctx -> playing(me(ctx)).isEmpty());
        s.ticks(6);
        s.check("⭐ an arrow for every click", ctx -> {
            ctx.log(watch(ctx).landings().size() + " arrows of " + CLICKS + " clicks");
            return watch(ctx).landings().size() == CLICKS;
        });
        s.checkServer("⭐ and there", sc -> blows(sc).size() == CLICKS);
    }

    /** Held to the full and let go: the arrow is there in that frame and ends on the crosshair's line, on the wall. */
    private static void drawnInFull(ScenarioBuilder s, float pitch) {
        back(s, pitch);
        s.server("nobody in the way", sc -> body(sc).setPos(body(sc).position().add(6, 0, 0)));
        s.ticks(3);
        s.step("draw", ctx -> {
            watch(ctx).begin();
            ClientKeys.hold(SHOOT, 1f);
        });
        s.timeoutMs(3_000).waitUntil("drawn in full", ctx -> bow(ctx).drawnFor() >= BowMoves.FULL_AT + 0.05f);
        s.step("let go", ctx -> {
            watch(ctx).begin();
            ClientKeys.hold(SHOOT, 0f);
        });
        s.timeoutMs(2_000).waitUntil("its arrow flies", ctx -> watch(ctx).loosed() != null);
        s.check("⭐ from the frame after the button came up at the latest", ctx -> {
            ctx.log("the arrow is there after " + watch(ctx).loosed().frame() + " frames, "
                    + String.format(Locale.ROOT, "%.2f blocks from the bow's", watch(ctx).loosed().offTheTip()));
            return watch(ctx).loosed().frame() <= 1 && watch(ctx).loosed().offTheTip() < 0.35;
        });
        s.timeoutMs(2_000).waitUntil("it lands", ctx -> !watch(ctx).landings().isEmpty());
        s.check("⭐ where the crosshair was", ctx -> {
            Landing landing = watch(ctx).landings().getFirst();
            ctx.log(String.format(Locale.ROOT, "pitch %.0f: %.3f blocks off the crosshair's line, %.1f from the eyes",
                    pitch, landing.offLine(), landing.at().distanceTo(me(ctx).getEyePosition())));
            return landing.offLine() < OFF_LINE && landing.at().distanceTo(me(ctx).getEyePosition()) > 5;
        });
        s.timeoutMs(2_000).waitUntil("the string let down", ctx -> playing(me(ctx)).isEmpty());
        s.check("⭐ one arrow", ctx -> watch(ctx).landings().size() == 1);
        heard(s, Map.of("draw", 1, "draw_full", 1, "hold", 1, "loose_perfect", 1, "fly", 1, "hit_stone", 1));
    }

    /** The other button brings the view closer over the shoulder, and lets it back. */
    private static void closer(ScenarioBuilder s) {
        back(s, 0f);
        s.ticks(10);
        s.step("as it is", ctx -> ctx.put(CAMERA_WAS, cameraBack(ctx)));
        s.step("hold", ctx -> ClientKeys.hold(FOCUS, 1f));
        s.timeoutMs(2_000).waitUntil("⭐ closer", ctx -> cameraBack(ctx) < ctx.<Double>get(CAMERA_WAS) - 1.3);
        s.ticks(8);
        s.step("how close", ctx -> ctx.log(String.format(Locale.ROOT, "the camera %.2f blocks from the eyes, %.2f before",
                cameraBack(ctx), ctx.<Double>get(CAMERA_WAS))));
        s.server("knocked down", sc -> WeaponYard.knocksDown(sc.player(), sc.player()));
        s.timeoutMs(3_000).waitUntil("no longer", ctx -> WeaponYard.isDown(me(ctx))
                && !system(ctx).isAbilityActive(BowMoves.FOCUS));
        s.timeoutMs(4_000).waitUntil("⭐ up again, and closer again, its button held all along",
                ctx -> system(ctx).isAbilityActive(BowMoves.FOCUS)
                        && cameraBack(ctx) < ctx.<Double>get(CAMERA_WAS) - 1.3);
        s.step("let go", ctx -> ClientKeys.hold(FOCUS, 0f));
        s.timeoutMs(2_000).waitUntil("⭐ and back",
                ctx -> Math.abs(cameraBack(ctx) - ctx.<Double>get(CAMERA_WAS)) < 0.05);
    }

    private static double cameraBack(TestContext ctx) {
        return ctx.mc().gameRenderer.getMainCamera().getPosition().distanceTo(me(ctx).getEyePosition());
    }

    // ---- dodging

    /** To the side its key says, facing as before, the string still drawn; here and on the server alike. */
    private static void dodge(ScenarioBuilder s) {
        back(s, 0f);
        s.step("draw", ctx -> {
            watch(ctx).begin();
            ClientKeys.hold(SHOOT, 1f);
        });
        s.timeoutMs(3_000).waitUntil("drawn", ctx -> bow(ctx).drawnFor() >= BowMoves.HALF_AT);
        s.step("left, and dodge", ctx -> {
            ctx.mc().options.keyLeft.setDown(true);
            ctx.put(FROM, me(ctx).position());
            watch(ctx).begin();
            ClientKeys.hold(DODGE, 1f);
        });
        s.timeoutMs(2_000).waitUntil("⭐ on its way", ctx -> watch(ctx).began(BowMoves.DODGE_MONTAGE) >= 0);
        s.check("⭐ in the frame after the press at the latest", ctx -> {
            ctx.log("the take is there after " + watch(ctx).began(BowMoves.DODGE_MONTAGE) + " frames");
            return watch(ctx).began(BowMoves.DODGE_MONTAGE) <= 1;
        });
        s.ticks(3);
        s.check("⭐ the hips as its take has them, the walk still held", ctx -> {
            float hips = drawnTo(ctx, "hips");
            ctx.log(String.format(Locale.ROOT, "the hips %.1f degrees right of the view", hips));
            return Math.abs(hips) < 10f;
        });
        s.step("let the keys go", ctx -> {
            ClientKeys.hold(DODGE, 0f);
            release(ctx);
        });
        s.timeoutMs(2_000).waitUntil("over", ctx -> !system(ctx).hasTag(BowMoves.DODGING));
        s.ticks(4);
        s.check("⭐ four blocks to the left, facing as before, still drawn", ctx -> {
            Vec3 off = me(ctx).position().subtract(ctx.<Vec3>get(FROM));
            ctx.log(String.format(Locale.ROOT, "%.2f to the left, %.2f ahead, %.1f degrees off the view, %.1f stamina",
                    off.x, off.z, offTheView(ctx), system(ctx).attributes().current(AttributeSets.STAMINA)));
            return Math.abs(off.x - 4) < 0.7
                    && Math.abs(off.z) < 0.3
                    && offTheView(ctx) < 3f
                    && bow(ctx).isDrawn();
        });
        s.checkServer("⭐ and there", sc -> sc.player().position().x - startOf(sc).x > 3.3
                && AbilitySystems.of(sc.player()).attributes().current(AttributeSets.STAMINA) < Stamina.MAX);
        s.step("let go", ctx -> ClientKeys.hold(SHOOT, 0f));
        s.timeoutMs(2_000).waitUntil("the string let down", ctx -> playing(me(ctx)).isEmpty());
    }

    /** A blow as the dodge begins: none of it lands, an echo stays, and the next press is the counter, the echo's too. */
    private static void dodgedAsItLands(ScenarioBuilder s) {
        back(s, 0f);
        s.step("dodge", ctx -> {
            watch(ctx).begin();
            ClientKeys.hold(DODGE, 1f);
        });
        s.timeoutMs(2_000).waitUntilServer("⭐ struck as it begins: nothing of it", sc -> {
            ServerPlayer player = sc.player();
            if (!AbilitySystems.of(player).hasTag(BowMoves.DODGING_JUST)) {
                return false;
            }
            float before = player.getHealth();
            player.invulnerableTime = 0;
            player.hurt(player.damageSources().mobAttack(body(sc)), 6f);
            if (player.getHealth() != before) {
                throw new AssertionError("it lost " + (before - player.getHealth()));
            }
            return true;
        });
        s.step("let go", ctx -> ClientKeys.hold(DODGE, 0f));
        s.timeoutMs(1_000).waitUntil("⭐ the counter is open here", ctx -> bow(ctx).mayCounter());
        s.timeoutMs(1_000).waitUntil("⭐ an echo stands where it was", ctx -> count(ctx, StarEchoComponent.class) == 1);
        s.ticks(5);
        s.step("press", ctx -> {
            watch(ctx).begin();
            ClientKeys.hold(SHOOT, 1f);
        });
        s.timeoutMs(1_000).waitUntil("⭐ the counter", ctx -> watch(ctx).began(BowMoves.COUNTER_MONTAGE) >= 0);
        s.step("let go", ctx -> ClientKeys.hold(SHOOT, 0f));
        s.timeoutMs(3_000).waitUntilServer("⭐ its arrow and the echo's",
                sc -> blows(sc).equals(List.of(BowMoves.COUNTER_DAMAGE, 5.4f)));
        s.timeoutMs(3_000).waitUntil("⭐ the echo gone", ctx -> count(ctx, StarEchoComponent.class) == 0);
        s.check("⭐ two arrows drawn", ctx -> watch(ctx).landings().size() == 2);
        s.timeoutMs(3_000).waitUntil("over", ctx -> playing(me(ctx)).isEmpty() && !bow(ctx).mayCounter());
        heard(s, Map.of(
                "dodge", 1, "perfect_dodge", 1, "hold", 1, "loose_perfect", 1, "loose_heavy", 1, "fly", 2,
                "hit_heavy", 1, "hit_flesh", 1));
    }

    // ---- the skills

    /** The hunt, aimed beside the body in front: thirteen arrows, all on it. */
    private static void hunt(ScenarioBuilder s) {
        back(s, 0f);
        s.server("with stamina enough", sc -> AbilitySystems.of(sc.player()).attributes()
                .setBase(AttributeSets.STAMINA, Stamina.MAX));
        s.step("aim beside it, and press", ctx -> {
            me(ctx).setYRot(-5f);
            watch(ctx).begin();
            ClientKeys.hold(HUNT, 1f);
        });
        s.timeoutMs(1_000).waitUntil("⭐ its take begins", ctx -> watch(ctx).began(BowMoves.HUNT_MONTAGE) >= 0);
        s.step("let go", ctx -> ClientKeys.hold(HUNT, 0f));
        s.timeoutMs(3_000).waitUntil("⭐ its arrows fly", ctx -> count(ctx, StarHuntComponent.class) == 1);
        s.timeoutMs(6_000).waitUntilServer("⭐ thirteen, all on the body in front",
                sc -> blows(sc).size() == StarHuntComponent.RAYS);
        s.check("⭐ cooling down, as its slot shows", ctx -> system(ctx)
                .cooldownTimeRemaining(system(ctx).abilityNamed(BowMoves.HUNT).handle()).remaining() > 5f);
        s.step("press again, too soon", ctx -> ClientKeys.hold(HUNT, 1f));
        s.ticks(3);
        s.step("let go", ctx -> ClientKeys.hold(HUNT, 0f));
        s.timeoutMs(6_000).waitUntil("⭐ nothing of it left",
                ctx -> count(ctx, StarHuntComponent.class) == 0 && playing(me(ctx)).isEmpty());
        heard(s, Map.of(
                "hunt_draw", 1, "hunt_loose", 1, "hunt_split", 1, "hunt_hit", StarHuntComponent.RAYS - 1,
                "hit_heavy", 1, "deny", 1));
    }

    /**
     * The rain: a circle under the crosshair, on the ground whoever stands in it; the right button takes it away, the
     * left has it rain there, and over the void does nothing.
     */
    private static void rain(ScenarioBuilder s) {
        back(s, 9f);
        choose(s);
        s.check("⭐ under the crosshair, on the ground", ctx -> {
            Vec3 at = circle(ctx);
            Vec3 aimed = WeaponAim.of(me(ctx)).point();
            ctx.log(String.format(Locale.ROOT, "%.2f blocks beside it, %.2f under it, %.1f ahead",
                    at.subtract(aimed).horizontalDistance(), aimed.y - at.y, at.z - me(ctx).getZ()));
            return at.subtract(aimed).horizontalDistance() < 0.6 && Math.abs(at.y - me(ctx).getY()) < 0.1;
        });
        s.screenshot("place");
        press(s, FOCUS, 3);
        s.check("⭐ taken away by the right button, which does nothing else", ctx -> circle(ctx) == null
                && !system(ctx).isAbilityActive(BowMoves.RAIN) && !system(ctx).isAbilityActive(BowMoves.FOCUS));
        s.checkServer("⭐ over there too, and nothing spent", sc -> !AbilitySystems.of(sc.player())
                .isAbilityActive(BowMoves.RAIN)
                && AbilitySystems.of(sc.player()).cooldownTimeRemaining(
                        AbilitySystems.of(sc.player()).abilityNamed(BowMoves.RAIN).handle()).remaining() <= 0f);
        press(s, FOCUS, 0);
        s.server("no ground to the left", BowMovesScenario::dig);
        s.ticks(4);
        s.step("look there", ctx -> ctx.mc().player.setYRot(-90f));
        choose(s);
        s.screenshot("nowhere");
        press(s, SHOOT, 2);
        press(s, SHOOT, 0);
        s.ticks(4);
        s.check("⭐ where nothing can be a click is no answer", ctx -> circle(ctx) != null
                && system(ctx).isAbilityActive(BowMoves.RAIN) && playing(me(ctx)).isEmpty());
        s.step("look back", ctx -> ctx.mc().player.setYRot(0f));
        s.server("the ground again", BowMovesScenario::fill);
        s.ticks(6);
        press(s, SHOOT, 2);
        press(s, SHOOT, 0);
        s.timeoutMs(2_000).waitUntil("⭐ its take begins", ctx -> watch(ctx).began(BowMoves.RAIN_MONTAGE) >= 0);
        s.timeoutMs(3_000).waitUntil("⭐ its arrow goes up", ctx -> count(ctx, StarRainComponent.class) == 1);
        s.check("⭐ the circle chosen gone", ctx -> circle(ctx) == null);
        s.timeoutMs(12_000).waitUntilServer("⭐ eighteen waves and the end on whoever stands there",
                sc -> blows(sc).size() == StarRainComponent.WAVES + 1);
        s.timeoutMs(6_000).waitUntil("⭐ nothing of it left",
                ctx -> count(ctx, StarRainComponent.class) == 0 && playing(me(ctx)).isEmpty());
        heard(s, Map.of(
                "draw", 1, "rain_cast", 1, "rain_open", 1, "rain_arrow", StarRainComponent.WAVES,
                "rain_land", StarRainComponent.WAVES, "rain_spear", 1, "rain_verdict", 1,
                "hit_flesh", StarRainComponent.WAVES, "hit_heavy", 1));
    }

    private static void choose(ScenarioBuilder s) {
        s.step("the key, once", ctx -> {
            watch(ctx).begin();
            ClientKeys.hold(RAIN, 1f);
        });
        s.ticks(1);
        s.step("up", ctx -> ClientKeys.hold(RAIN, 0f));
        s.timeoutMs(1_000).waitUntil("⭐ a circle", ctx -> circle(ctx) != null);
        s.ticks(4);
    }

    /** {@code key} down for so many ticks and on, or up for none. */
    private static void press(ScenarioBuilder s, KeySpec key, int ticks) {
        s.step(ticks > 0 ? "press" : "let go", ctx -> ClientKeys.hold(key, ticks > 0 ? 1f : 0f));
        if (ticks > 0) {
            s.ticks(ticks);
        }
    }

    // ---- the finish

    /** The dragon dead behind whoever shot it, by the rain say: they turn to it before they send the last arrow up. */
    private static void finish(ScenarioBuilder s) {
        back(s, 0f);
        s.server("the dragon behind", sc -> {
            Vec3 at = startOf(sc);
            body(sc).moveTo(at.x + 9, at.y, at.z + TARGET_AHEAD, 180f, 0f);
            StudioLivingEntity dragon = StudioEntities.spawnLiving(sc.level(), DragonMoves.DREADMAW,
                    at.subtract(0, 0, DRAGON_BEHIND), new Quaternionf().rotateY((float) Math.PI),
                    StudioEntities.Options.DEFAULT, null);
            sc.put(DRAGON, dragon.getId());
        });
        s.ticks(2);
        s.server("which does nothing", sc -> DreadmawGameTest.standsStill(dragon(sc)));
        s.timeoutMs(60_000).waitUntil("what it plays loaded", ctx -> ESPreload.client().pendingJobs()
                + FXPreloader.pendingJobs() == 0);
        s.ticks(20);
        s.check("the back to it", ctx -> offTheDragon(ctx) > 150f);
        s.server("killed", sc -> {
            AbilitySystemComponent by = AbilitySystems.of(sc.player());
            AbilitySystems.of(dragon(sc)).applyEffect(
                    by.makeOutgoingSpec(GameplayAssets.get(ESAssetKinds.EFFECT, by, BowMoves.Shot.FULL.damage()), 1,
                                    EffectContext.from(sc.player(), sc.player()))
                            .setByCaller(EsGameplayTags.DATA_DAMAGE, 1e5f),
                    sc.player().getId());
        });
        s.timeoutMs(5_000).waitUntil("⭐ its finish begins",
                ctx -> watch(ctx).began(BowFinish.STRIKER_MONTAGE) >= 0);
        s.timeoutMs(5_000).waitUntil("the arrow about to go", ctx -> active(me(ctx)).stream()
                .anyMatch(each -> BowFinish.STRIKER_MONTAGE.equals(each.assetRef())
                        && each.position() > BowFinish.LOOSES - 0.3f));
        s.check("⭐ turned to it here", ctx -> {
            ctx.log(String.format(Locale.ROOT, "%.1f degrees off it", offTheDragon(ctx)));
            return offTheDragon(ctx) < 5f;
        });
        s.checkServer("⭐ and there", sc -> offTheDragon(sc.player(), dragon(sc)) < 5f);
        s.screenshot("finish");
        s.timeoutMs(20_000).waitUntil("⭐ and has their moves again", ctx -> playing(me(ctx)).isEmpty()
                && !system(ctx).hasTag(EsGameplayTags.STATE_ACTING));
        s.server("the dragon gone", sc -> {
            if (dragon(sc) != null) {
                dragon(sc).discard();
            }
        });
    }

    private static float offTheDragon(TestContext ctx) {
        return offTheDragon(me(ctx), ctx.mc().level.getEntity(ctx.<Integer>get(DRAGON)));
    }

    /** Degrees between where the body faces and where the dragon is. */
    private static float offTheDragon(Entity body, Entity dragon) {
        Vec3 to = dragon.position().subtract(body.position());
        float yaw = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
        return Math.abs(Mth.wrapDegrees(BodyFacing.actorYaw(body) - yaw));
    }

    @Nullable
    private static StudioLivingEntity dragon(ServerContext sc) {
        return (StudioLivingEntity) sc.level().getEntity(sc.<Integer>get(DRAGON));
    }

    // ---- away

    private static void putAway(ScenarioBuilder s) {
        back(s, 0f);
        s.step("draw", ctx -> ClientKeys.hold(SHOOT, 1f));
        s.timeoutMs(3_000).waitUntil("drawn", ctx -> bow(ctx).drawnFor() >= BowMoves.HALF_AT);
        s.step("put it away, the string drawn", ctx -> {
            watch(ctx).begin();
            ctx.mc().player.getInventory().selected = EMPTY_SLOT;
        });
        s.timeoutMs(5_000).waitUntil("⭐ the moves go here", ctx -> !given(me(ctx)));
        s.timeoutMs(5_000).waitUntilServer("⭐ and there", sc -> !given(sc.player()));
        s.step("let go", ctx -> ClientKeys.hold(SHOOT, 0f));
        s.ticks(10);
        s.check("⭐ nothing of it left: no arrow, no take, its own step", ctx -> watch(ctx).loosed() == null
                && playing(me(ctx)).isEmpty()
                && !system(ctx).hasTag(BowMoves.HELD)
                && !system(ctx).hasTag(EsGameplayTags.STATE_MOVEMENT_STOPPED));
        s.checkServer("⭐ nobody hurt", sc -> blows(sc).isEmpty());
    }

    // ---- what is heard

    private static List<String> missingSounds() {
        return Stream.of(BowSounds.DRAW, BowSounds.DRAW_FULL, BowSounds.HOLD, BowSounds.FLY, BowSounds.DODGE,
                        BowSounds.HUNT_DRAW, BowSounds.EQUIP)
                .filter(each -> !BuiltInRegistries.SOUND_EVENT.containsKey(ResourceLocation.parse(each)))
                .toList();
    }

    /** That these of the bow's sounds have been asked for since {@link #back}, each so many times, and no others. */
    private static void heard(ScenarioBuilder s, Map<String, Integer> sounds) {
        s.check("⭐ heard: " + new TreeMap<>(sounds), ctx -> {
            Map<String, Integer> asked = new TreeMap<>();
            String prefix = CinderfallSounds.id("bow.");
            for (ResourceLocation each : ctx.<SoundsHeard>get(HEARD).all()) {
                if (each.toString().startsWith(prefix)) {
                    asked.merge(each.toString().substring(prefix.length()), 1, Integer::sum);
                }
            }
            ctx.log("asked for " + asked);
            return asked.equals(sounds);
        });
    }

    // ---- what is watched

    /** Where an arrow ended, and how far that is off the line the crosshair was on as it was let go. */
    private record Landing(Vec3 at, double offLine) {}

    /** The frame an arrow was first there, since {@link Watch#begin}, and how far from the bow's own arrow's tip. */
    private record Loosed(int frame, double offTheTip) {}

    /** What each frame shows of the wielder's takes and arrows, counted from the last {@link #begin}. */
    private static final class Watch implements Consumer<RenderFrameEvent.Post> {
        private final Map<String, Integer> began = new HashMap<>();
        private final Map<String, Integer> seen = new HashMap<>();
        private final Set<MontageInstance> known = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Map<StarArrowComponent, Vec3> flying = new IdentityHashMap<>();
        private final Map<StarArrowComponent, PlayerViewPoints.ViewPoint> lines = new IdentityHashMap<>();
        private final Map<StarArrowComponent, Boolean> landed = new IdentityHashMap<>();
        private final List<Landing> landings = new ArrayList<>();

        private int frame;

        @Nullable
        private Loosed loosed;

        private Vec3 tip = Vec3.ZERO;

        @Nullable
        private PlayerViewPoints.ViewPoint view;

        void begin() {
            frame = 0;
            began.clear();
            loosed = null;
        }

        void forgetLandings() {
            landings.clear();
        }

        /** How many frames after {@link #begin} {@code montage} was first there; -1 for not yet. */
        int began(String montage) {
            return began.getOrDefault(montage, -1);
        }

        /** How often {@code montage} has been started, ever. */
        int seen(String montage) {
            return seen.getOrDefault(montage, 0);
        }

        @Nullable
        Loosed loosed() {
            return loosed;
        }

        List<Landing> landings() {
            return landings;
        }

        @Override
        public void accept(RenderFrameEvent.Post event) {
            LocalPlayer me = Minecraft.getInstance().player;
            if (me == null) {
                return;
            }
            for (MontageInstance each : active(me)) {
                if (known.add(each)) {
                    began.putIfAbsent(each.assetRef(), frame);
                    seen.merge(each.assetRef(), 1, Integer::sum);
                }
            }
            for (PrefabInstance tree : List.copyOf(LocalPrefabs.in(me.level()))) {
                StarArrowComponent arrow = tree.root() == null ? null
                        : tree.root().getComponent(StarArrowComponent.class);
                if (arrow != null) {
                    follow(arrow, tree.root());
                }
            }
            StarBowComponent bow = StarBowComponent.of(me);
            if (bow != null) {
                tip = bow.arrowTip();
            }
            view = PlayerViewPoints.of(me);
            frame++;
        }

        private void follow(StarArrowComponent arrow, ESObject root) {
            ESObject model = root.findByName(StarArrowComponent.MODEL);
            Vec3 at = root.findByName(StarArrowComponent.FLYING).levelPosition(1f);
            boolean there = model != null && model.isVisible();
            Vec3 was = flying.put(arrow, at);
            if (was == null) {
                // the view of the frame before it, which it was let go by
                lines.put(arrow, view);
                if (loosed == null) {
                    loosed = new Loosed(frame, root.levelPosition(1f).distanceTo(tip));
                }
            } else if (!there
                    && was.equals(at)
                    && root.levelPosition(1f).distanceTo(at) > 0.01
                    && landed.put(arrow, true) == null) {
                PlayerViewPoints.ViewPoint line = lines.get(arrow);
                Vec3 off = at.subtract(line.origin());
                landings.add(new Landing(at, off.subtract(line.direction().scale(off.dot(line.direction()))).length()));
            }
        }
    }

    // ---- the fixtures

    private static void prepare(ServerContext sc) {
        ServerPlayer player = sc.player();
        BlockPos at = player.blockPosition();
        sc.put(START, at);
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= WALL_AHEAD; z++) {
                sc.level().setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                for (int y = 0; y <= 10; y++) {
                    sc.level().setBlock(at.offset(x, y, z), z == WALL_AHEAD ? Blocks.STONE.defaultBlockState()
                            : Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        sc.put(DIFFICULTY, sc.server().getWorldData().getDifficulty());
        sc.server().setDifficulty(Difficulty.NORMAL, true);
        ESMount body = IESEntity.of(player).esMount(DefaultPlayerBody.MOUNT);
        boolean wore = body != null && body.prefab().equals(PlayerPrefab.ID);
        sc.put(WORE_BODY, wore);
        if (!wore) {
            BladeMovesScenario.command(sc, "es mount @s " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
        }
        BladeMovesScenario.command(sc, "es unmount @s " + HeldWeapons.MOUNT);
        player.getInventory().setItem(BOW_SLOT, new ItemStack(CinderfallItems.XINGQI.get()));
        player.getInventory().setItem(EMPTY_SLOT, ItemStack.EMPTY);
        player.getFoodData().setFoodLevel(20);

        IronGolem target = EntityType.IRON_GOLEM.create(sc.level());
        if (target == null) {
            throw new IllegalStateException("no golem");
        }
        target.setNoAi(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        target.setHealth(100);
        sc.level().addFreshEntity(target);
        sc.put(TARGET, target.getId());
        List<Float> blows = new CopyOnWriteArrayList<>();
        sc.put(BLOWS, blows);
        Consumer<LivingDamageEvent.Post> ear = event -> {
            if (event.getEntity() == target) {
                blows.add(Math.round(event.getNewDamage() * 100f) / 100f);
                target.setHealth(target.getMaxHealth());
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, ear);
        sc.put(EAR, ear);
        placeAll(sc, 0f);
    }

    private static void clear(ServerContext sc) {
        Object ear = sc.get(EAR);
        if (ear != null) {
            NeoForge.EVENT_BUS.unregister(ear);
        }
        if (sc.<Integer>get(TARGET) != null && body(sc) != null) {
            body(sc).discard();
        }
        sc.player().getInventory().setItem(BOW_SLOT, ItemStack.EMPTY);
        BladeMovesScenario.command(sc, "es unmount @s " + HeldWeapons.MOUNT);
        if (Boolean.FALSE.equals(sc.get(WORE_BODY))) {
            BladeMovesScenario.command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
        }
        Difficulty was = sc.get(DIFFICULTY);
        if (was != null) {
            sc.server().setDifficulty(was, true);
        }
    }

    /** A shaft through the world, to the left of the start. */
    private static void dig(ServerContext sc) {
        BlockPos at = sc.get(START);
        Map<BlockPos, BlockState> was = new HashMap<>();
        for (BlockPos each : BlockPos.betweenClosed(
                at.offset(5, -1, -4), at.offset(14, 0, 4).atY(sc.level().getMinBuildHeight()))) {
            was.put(each.immutable(), sc.level().getBlockState(each));
            sc.level().setBlock(each, Blocks.AIR.defaultBlockState(), 2);
        }
        sc.put(SHAFT, was);
    }

    private static void fill(ServerContext sc) {
        sc.<Map<BlockPos, BlockState>>get(SHAFT).forEach((at, was) -> sc.level().setBlock(at, was, 2));
    }

    /** Everything where it began, the player looking south, {@code pitch} down, and no blow counted. */
    private static void back(ScenarioBuilder s, float pitch) {
        s.step("no keys", ctx -> {
            ClientKeys.clearOverrides();
            release(ctx);
        });
        s.timeoutMs(4_000).waitUntil("at rest", ctx -> playing(me(ctx)).isEmpty());
        s.server("back at the start", sc -> {
            placeAll(sc, pitch);
            blows(sc).clear();
        });
        s.ticks(14);
        s.step("watch from here", ctx -> {
            watch(ctx).begin();
            watch(ctx).forgetLandings();
            ctx.<SoundsHeard>get(HEARD).clear();
        });
    }

    private static void placeAll(ServerContext sc, float pitch) {
        Vec3 at = startOf(sc);
        ServerPlayer player = sc.player();
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.teleport(at.x, at.y, at.z, 0f, pitch);
        player.setHealth(player.getMaxHealth());
        Entity target = body(sc);
        target.setDeltaMovement(Vec3.ZERO);
        // the crosshair is over the right shoulder
        target.moveTo(at.x - StarBowComponent.SHOULDER.x, at.y, at.z + TARGET_AHEAD, 180f, 0f);
        target.setYHeadRot(180f);
        target.setYBodyRot(180f);
    }

    private static Vec3 startOf(ServerContext sc) {
        return Vec3.atBottomCenterOf(sc.<BlockPos>get(START));
    }

    private static IronGolem body(ServerContext sc) {
        return (IronGolem) sc.level().getEntity(sc.<Integer>get(TARGET));
    }

    private static List<Float> blows(ServerContext sc) {
        return sc.get(BLOWS);
    }

    private static Watch watch(TestContext ctx) {
        return ctx.get(WATCH);
    }

    private static LocalPlayer me(TestContext ctx) {
        return ctx.mc().player;
    }

    private static StarBowComponent bow(TestContext ctx) {
        return StarBowComponent.of(me(ctx));
    }

    private static AbilitySystemComponent system(TestContext ctx) {
        return AbilitySystems.of(me(ctx));
    }

    @Nullable
    private static Entity target(TestContext ctx) {
        Integer id = ctx.get(TARGET);
        return id == null || ctx.mc().level == null ? null : ctx.mc().level.getEntity(id);
    }

    private static void release(TestContext ctx) {
        ctx.mc().options.keyLeft.setDown(false);
        ctx.mc().options.keyRight.setDown(false);
        ctx.mc().options.keyUp.setDown(false);
        ctx.mc().options.keyDown.setDown(false);
    }

    private static boolean given(Entity body) {
        AbilitySystemComponent system = AbilitySystems.of(body);
        return system != null && system.abilityNamed(BowMoves.SHOOT) != null
                && ESEntityRuntime.instance(body, HeldWeapons.MOUNT) != null;
    }

    /** How many of the things the bow shows on this client, of one kind, there are now. */
    private static int count(TestContext ctx, Class<? extends ESComponent> kind) {
        int found = 0;
        for (PrefabInstance tree : LocalPrefabs.in(ctx.mc().level)) {
            found += tree.root() != null && tree.root().getComponent(kind) != null ? 1 : 0;
        }
        return found;
    }

    /** Where the circle of the rain being aimed lies; null for none. */
    @Nullable
    private static Vec3 circle(TestContext ctx) {
        for (PrefabInstance tree : LocalPrefabs.in(ctx.mc().level)) {
            if (BowMoves.CIRCLE.equals(tree.prefabRef()) && tree.root() != null) {
                return tree.root().levelPosition(1f);
            }
        }
        return null;
    }

    private static List<MontageInstance> active(Entity body) {
        AbilitySystemComponent system = AbilitySystems.of(body);
        AnimationBlueprintComponent animation = system == null ? null : MontagePlays.blueprintOf(system.owner());
        return animation == null
                ? List.of()
                : animation.montages().instances().stream().filter(each -> each.isActive() && !each.isAside()).toList();
    }

    private static List<String> playing(Entity body) {
        return active(body).stream().map(MontageInstance::assetRef).toList();
    }
}
