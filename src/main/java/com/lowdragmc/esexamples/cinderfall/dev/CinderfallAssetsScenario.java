package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.runtime.ESFrameDriver;
import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.animgraph.nodes.InertializationNode;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.Track;
import com.lowdragmc.entitystudio.core.clip.TrackPath;
import com.lowdragmc.entitystudio.core.skeleton.LocalPose;
import com.lowdragmc.entitystudio.core.skeleton.Skeleton;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerAnimLayers;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacing;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacingComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate;
import com.lowdragmc.entitystudio.runtime.player.VanillaPlayerAnimUpdate.BaseState;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The blade's files made again ({@link BladeAssets}), then the blade held: taking it into the hand puts its prefab on
 * and its weight and its turn with it, the body goes over to the blade's stance across its fade and stands in it with
 * the blade in its grip, walks on the built-in player's legs with the blade's run over them and sprints the blade's
 * run, jumps (on the spot, sneaking, at a sprint, off a step and off a ledge) on the player's legs with the blade's idle
 * over them, its tip off the ground all the while and its feet where the player's own jump puts them but for the
 * landing, turns round to walk back rather than stepping backward, and putting it away fades the body back and takes
 * the prefab, the weight and the turn off.
 *
 * <p>Run it after changing the builder; it rewrites the committed files. The blueprint and the prefab come out different
 * from one run to the next all the same, as their objects and graph nodes are given new ids each time.
 *
 * <p>Times of the body's pose are on the clock the animation runs on (each frame's seconds as the frame driver hands
 * them to the blueprints, what a fade counts), speeds by ticks; neither by the wall clock between steps.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class CinderfallAssetsScenario implements UIScenario {

    private static final String BUILT = "cinderfall.built";
    private static final String WORE_BODY = "cinderfall.wore_body";
    private static final String START = "cinderfall.start";
    private static final String ARM_ERROR = "cinderfall.arm_error";
    private static final String LEG_ERROR = "cinderfall.leg_error";
    private static final String SWUNG = "cinderfall.swung";
    private static final String FRAMES = "cinderfall.frames";
    private static final String SET_OFF = "cinderfall.set_off";
    private static final String SET_OFF_TICK = "cinderfall.set_off_tick";
    private static final String TURNING_BEFORE = "cinderfall.turning_before";
    private static final String STANDING_BLADE = "cinderfall.standing_blade";
    private static final String STANDING_TIP = "cinderfall.standing_tip";
    private static final String FADE_IN = "cinderfall.fade_in";
    private static final String FADE_OUT = "cinderfall.fade_out";
    /** About half a second of frames: most of a stride. */
    private static final int FRAMES_SEEN = 30;

    /** Vanilla's walking speed, as Minecraft's attribute has it. */
    private static final double WALKING = 0.1;

    /** The hotbar slots the test holds: the blade, and nothing. */
    private static final int BLADE_SLOT = 0;

    private static final int EMPTY_SLOT = 1;

    /**
     * Bones the body's blueprint leaves as the stance gives them while the hands hold nothing that poses them: the
     * right arm (whose grip is the blade's) and the legs. The spine and the head lean and look after the stance.
     */
    private static final List<String> ARM = List.of("upper_arm_r", "lower_arm_r", "grip_r");

    private static final List<String> LEGS = List.of("upper_leg_l", "lower_leg_l", "upper_leg_r", "lower_leg_r");
    private static final List<String> COMPARED =
            Stream.concat(ARM.stream(), LEGS.stream()).toList();
    private static final List<String> HIPS = List.of("hips");

    /** The built-in player's walk forward and sprint, whose legs the blade's walk and sprint go on, and its idle. */
    private static final String PLAYER_WALK = "walk_forward";

    private static final String PLAYER_SPRINT = "sprint_forward";

    private static final String PLAYER_IDLE = "idle";

    /** How far the body may be from the take at the nearest moment of it: blending and float noise, not a pose. */
    private static final float MATCH = (float) Math.toRadians(3);

    /** The blade's own bone, under the grip, and its tip in that bone's space: the mesh's farthest point from it. */
    private static final String BLADE_BONE = "ZuiJin";

    private static final Vector3f TIP = new Vector3f(0f, 2.27f, 0.198f);

    /** Seconds watched after a fade has had its time: it is over and the body stays put. */
    private static final float WATCHED_AFTER_FADE = 0.4f;

    // ---- jumping

    /** The jumps watched, by what each is. */
    private static final String REFERENCE = "the built-in player's own jump, empty-handed";
    /**
     * Taking the blade asks every layer it fills for its fade, and a call site hands the request on when it next runs:
     * the first jump after it fades into each of its states as well.
     */
    private static final String FIRST = "the first jump with the blade";

    private static final String IN_PLACE = "jumping on the spot";
    private static final String SNEAKING = "jumping sneaking";
    private static final String RUNNING = "jumping at a sprint";
    private static final String OFF_A_STEP = "walking off a step";
    private static final String OFF_A_LEDGE = "walking off a ledge";
    private static final List<String> JUMPS =
            List.of(REFERENCE, FIRST, IN_PLACE, SNEAKING, RUNNING, OFF_A_STEP, OFF_A_LEDGE);

    private static final Set<BaseState> JUMPING = EnumSet.of(BaseState.JUMP_START, BaseState.JUMP_AIR, BaseState.JUMP_LAND);
    /**
     * The states of a jump that last past their blend for sure. A jump's air does not: it starts 0.35 s after taking off,
     * the blend into it takes 0.2 and the body lands at about 0.6.
     */
    private static final Set<BaseState> TAKE_OFF_AND_LANDING = EnumSet.of(BaseState.JUMP_START, BaseState.JUMP_LAND);

    /** The built-in player's take of each jump state, which the blade's jump plays for the hips and the legs. */
    private static final Map<BaseState, String> JUMP_TAKES = Map.of(
            BaseState.JUMP_START, "jump_start", BaseState.JUMP_AIR, "jump_air", BaseState.JUMP_LAND, "jump_land");

    /**
     * How long the built-in player's blueprint takes to blend into each jump state: until then a frame is partly the
     * state before, which at a sprint is the blade's run.
     */
    private static final Map<BaseState, Float> BLEND_IN =
            Map.of(BaseState.JUMP_START, 0.08f, BaseState.JUMP_AIR, 0.2f, BaseState.JUMP_LAND, 0.06f);

    /**
     * Landing, the legs hang from the blade idle's hips ({@link BladeAssets}), higher than the jump's crouch, which keeps
     * the blade's tip off the ground: the feet are lifted off where the built-in player's own landing puts them, by
     * about an eighth of a block. They may come no lower than its, give or take {@link #FEET}, and be lifted no further
     * than this, blocks. Taking off and in the air the hips and the legs are held to the take itself.
     */
    private static final float LANDING_LIFT = 0.2f;

    private static final float FEET = 0.03f;

    /** Seconds back on the ground before a jump is taken as over: the landing and the blend out of it. */
    private static final float ON_GROUND = 0.4f;

    /**
     * The ground: blocks either side of the start and south of it, where the walks go. The running jump's run-up starts
     * {@link #RUN_UP} north of the start; a step one block high and a ledge {@link #LEDGE_HEIGHT} high stand across the
     * way further south, each {@link #EDGE_DEPTH} blocks deep.
     */
    private static final int HALF_WIDTH = 6;

    private static final int NORTH = -6;
    private static final int SOUTH = 40;
    private static final int RUN_UP = -5;
    private static final int STEP_Z = 18;
    private static final int LEDGE_Z = 30;
    private static final int LEDGE_HEIGHT = 4;
    private static final int EDGE_DEPTH = 2;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "cinderfall").scenarioTimeoutMs(300_000).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the blade's files", ctx -> {
            BladeAssets.Built built = BladeAssets.build();
            ctx.put(BUILT, built);
            ctx.log("clips " + built.clips().keySet());
            ctx.log("stance " + built.stance());
        });
        s.check("the prefab is a file", ctx -> PrefabLoader.fileFor(HeldWeapons.ZUIJIN).isFile());

        s.setGameMode(GameType.CREATIVE).server("level ground with a step and a ledge on it, the built-in player worn, the"
                + " blade in the hotbar", sc -> {
            ServerPlayer player = sc.player();
            BlockPos at = player.blockPosition();
            sc.put(START, at);
            for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
                for (int z = NORTH; z <= SOUTH; z++) {
                    sc.level().setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                    for (int y = 0; y < 8; y++) {
                        sc.level().setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            stepAndLedge(sc, Blocks.STONE.defaultBlockState());
            moveTo(sc, 0, 0);
            ESMount body = IESEntity.of(player).esMount(DefaultPlayerBody.MOUNT);
            boolean wore = body != null && body.prefab().equals(PlayerPrefab.ID);
            sc.put(WORE_BODY, wore);
            if (!wore) {
                command(sc, "es mount @s " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
            }
            // whatever an earlier run left on the weapon's mount, which a weapon of ours does not take off
            command(sc, "es unmount @s " + HeldWeapons.MOUNT);
            player.getInventory().setItem(BLADE_SLOT, new ItemStack(CinderfallItems.ZUIJIN.get()));
            player.getInventory().setItem(EMPTY_SLOT, ItemStack.EMPTY);
        });
        s.step("hold nothing", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
        s.timeoutMs(5_000).waitUntilServer("no weapon is worn", sc -> IESEntity.of(sc.player())
                .esMount(HeldWeapons.MOUNT) == null);
        s.step("how the body turns without it", ctx -> ctx.put(TURNING_BEFORE, turningRate(ctx.mc().player)));
        // the body's blueprint runs only while the body is drawn, which the player's own is not in first person
        s.step("watch from the front", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        s.timeoutMs(15_000).waitUntil("the body is posed", ctx -> base(ctx.mc().player) == BaseState.STAND);

        // what the blade's jump is held to: the feet where the built-in player's own jump puts them
        watchJump(s, REFERENCE, ctx -> ctx.mc().options.keyJump.setDown(true), CinderfallAssetsScenario::letGoOfJump);
        s.check("the built-in player's own jump went through all three states, its hips and legs its takes' (what"
                + " the blade's jump is measured by, measuring the real thing)", ctx -> {
            Map<BaseState, Seen> seen = states(ctx, REFERENCE);
            return seen.keySet().containsAll(JUMPING)
                    && TAKE_OFF_AND_LANDING.stream().allMatch(state -> seen.get(state).settledFrames > 0)
                    && jumpStates(seen).allMatch(state -> seen.get(state).legsOff < MATCH
                            && seen.get(state).hipsOff < MATCH);
        });

        s.timeoutMs(5_000).waitUntil("standing", ctx -> base(ctx.mc().player) == BaseState.STAND);
        s.waitMs(500).check("standing empty-handed, the body is the built-in player's idle (what putting the blade"
                + " away comes back to)", ctx -> {
            float error = nearest(ctx.mc().player, builtInClip(PLAYER_IDLE), COMPARED);
            ctx.log(String.format(Locale.ROOT, "%.2f° from the built-in idle at its nearest", Math.toDegrees(error)));
            return error < MATCH;
        });

        s.step("watch the legs: the arms draw the blade the while", ctx -> ctx.put(FADE_IN, new Fade(ctx, LEGS)));
        s.step("take the blade", ctx -> ctx.mc().player.getInventory().selected = BLADE_SLOT);
        s.timeoutMs(10_000).waitUntil("frame by frame, until a while after the blade's stance is linked", ctx -> ctx
                .<Fade>get(FADE_IN)
                .sample(ctx, bladeClip(ctx, BladeAssets.IDLE)));
        s.checkServer("⭐ the blade's prefab is put on", sc -> {
            ESMount worn = IESEntity.of(sc.player()).esMount(HeldWeapons.MOUNT);
            return worn != null && worn.prefab().equals(HeldWeapons.ZUIJIN);
        });
        s.timeoutMs(15_000).waitUntil("and here, the blade running its own blueprint beside the body's",
                ctx -> following(ctx));
        s.check("the body's blueprint plays the blade's stance", ctx -> {
            AnimationBlueprintComponent body = body(ctx.mc().player);
            return body != null && body.linkedLayerRefs().contains(ctx.<BladeAssets.Built>get(BUILT).stance());
        });
        s.check("⭐ taking it, the legs go over to the stance across its fade, never in one frame", ctx ->
                ctx.<Fade>get(FADE_IN).faded(ctx, "taking it"));
        s.check("⭐ and are in the stance once the fade has had its time", ctx -> ctx.<Fade>get(FADE_IN).arrived(ctx));
        s.timeoutMs(3_000).waitUntil("the blade drawn", ctx -> !drawing(ctx.mc().player));
        s.waitMs(200);
        s.check("⭐ standing: the body is the blade's idle", ctx -> {
            float error = nearest(ctx.mc().player, bladeClip(ctx, BladeAssets.IDLE), COMPARED);
            ctx.log(String.format(Locale.ROOT, "%.2f° from the idle at its nearest", Math.toDegrees(error)));
            return error < MATCH;
        });
        s.check("⭐ the blade's grip is the body's", ctx -> gripGap(ctx.mc().player) < 1e-3f);
        s.step("how the blade hangs standing", ctx -> {
            ctx.put(STANDING_BLADE, bladeUnderSpine(ctx.mc().player));
            ctx.put(STANDING_TIP, tipHeight(ctx.mc().player));
        });
        // set on the server by the blade's prefab, and sent here with the body
        s.timeoutMs(3_000).waitUntil("⭐ the body turns to its walk, as slowly as the blade says", ctx ->
                mode(ctx.mc().player) == PlayerFacingComponent.Mode.MOVEMENT
                        && turningRate(ctx.mc().player) == BladeAssets.TURNING_RATE);
        // the attribute reaches this client a tick or two after the server grants the weight
        s.timeoutMs(3_000).waitUntil("⭐ the blade weighs on the body: its speed times the blade's", ctx -> {
            double speed = ctx.mc().player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            return Math.abs(speed - WALKING * HeldWeapons.ZUIJIN_SPEED) < 1e-4;
        });
        s.checkServer("and on the server, which moves nothing of it but checks it", sc -> {
            double speed = sc.player().getAttributeValue(Attributes.MOVEMENT_SPEED);
            sc.log(String.format(Locale.ROOT, "server movement speed %.4f", speed));
            return Math.abs(speed - WALKING * HeldWeapons.ZUIJIN_SPEED) < 1e-4;
        });
        s.check("⭐ and the view is as wide as without it", ctx -> {
            float fov = ctx.mc().player.getFieldOfViewModifier();
            ctx.log(String.format(Locale.ROOT, "view modifier %.3f (vanilla's %.3f)", fov,
                    (HeldWeapons.ZUIJIN_SPEED + 1f) / 2f));
            return Math.abs(fov - 1f) < 0.005f;
        });
        s.check("⭐ whatever the FOV Effects option is", ctx -> {
            OptionInstance<Double> effects = ctx.mc().options.fovEffectScale();
            double was = effects.get();
            try {
                for (double scale : new double[] {0.0, 0.5}) {
                    effects.set(scale);
                    float fov = ctx.mc().player.getFieldOfViewModifier();
                    ctx.log(String.format(Locale.ROOT, "FOV Effects %.1f: view modifier %.3f", scale, fov));
                    if (Math.abs(fov - 1f) >= 0.005f) {
                        return false;
                    }
                }
                return true;
            } finally {
                effects.set(was);
            }
        });
        s.screenshot("standing");

        s.step("walk forward", ctx -> ctx.mc().options.keyUp.setDown(true));
        // past the blend from standing and up to speed
        s.waitMs(800);
        countFrames(s);
        s.check("⭐ walking: the legs are the built-in player's walk", ctx -> {
            float error = ctx.get(LEG_ERROR);
            ctx.log(String.format(Locale.ROOT, "legs %.2f° from its walk at the nearest, at most", Math.toDegrees(error)));
            return error < MATCH;
        });
        s.check("⭐ and the arm and the blade the blade's run, in step", ctx -> {
            float error = ctx.get(ARM_ERROR);
            ctx.log(String.format(Locale.ROOT, "arm %.2f° from the run at its nearest, at most", Math.toDegrees(error)));
            return error < MATCH;
        });
        s.check(
                "⭐ the chain and the seals swing as it goes, where a rigid rig holds them as the art hangs them, and"
                        + " no further than their limits let them",
                ctx -> {
                    float swung = ctx.get(SWUNG);
                    ctx.log(String.format(Locale.ROOT, "swung up to %.1f° from how the art hangs them",
                            Math.toDegrees(swung)));
                    return swung > Math.toRadians(5) && swung < Math.toRadians(75);
                });
        s.check("⭐ at the blade's walk", ctx -> {
            float speed = measuredSpeed(ctx);
            ctx.log(String.format(Locale.ROOT, "%.2f blocks a second, %.2f wanted", speed, BladeAssets.WALKING));
            return Math.abs(speed - BladeAssets.WALKING) < 0.25f;
        });
        s.screenshot("walking");

        s.step("sprint", ctx -> sprint(ctx, true));
        s.waitMs(800);
        countFrames(s);
        s.check(
                "⭐ sprinting: the legs are the built-in player's sprint, the arm and the blade the blade's run",
                ctx -> {
                    float legs = ctx.get(LEG_ERROR);
                    float arm = ctx.get(ARM_ERROR);
                    ctx.log(String.format(Locale.ROOT, "legs %.2f° from its sprint, arm %.2f° from the run, at most",
                            Math.toDegrees(legs), Math.toDegrees(arm)));
                    return ctx.mc().player.isSprinting() && legs < MATCH && arm < MATCH;
                });
        s.check("⭐ at the blade's sprint", ctx -> {
            float speed = measuredSpeed(ctx);
            ctx.log(String.format(Locale.ROOT, "%.2f blocks a second, %.2f wanted (movement speed %.4f)", speed,
                    BladeAssets.SPRINTING, ctx.mc().player.getAttributeValue(Attributes.MOVEMENT_SPEED)));
            return Math.abs(speed - BladeAssets.SPRINTING) < 0.3f;
        });
        s.screenshot("sprinting");
        s.step("stop", ctx -> {
            sprint(ctx, false);
            ctx.mc().options.keyUp.setDown(false);
        });

        s.waitMs(600);
        s.check("⭐ held, the body turns to its walk",
                ctx -> mode(ctx.mc().player) == PlayerFacingComponent.Mode.MOVEMENT);
        s.step("walk back, toward the camera", ctx -> ctx.mc().options.keyDown.setDown(true));
        s.waitMs(1000).check("⭐ walking back, the body turns round to the walk rather than stepping backward", ctx -> {
            float off = Math.abs(Mth.wrapDegrees(ctx.mc().player.yBodyRot - 180f));
            ctx.log(String.format(Locale.ROOT, "body %.1f° from north, the view south", off));
            return off < 20f && Math.abs(Mth.wrapDegrees(ctx.mc().player.getYRot())) < 1f;
        });
        s.checkServer("and the server's body, whose hits come from where it faces", sc -> {
            float off = Math.abs(Mth.wrapDegrees(sc.player().yBodyRot - 180f));
            sc.log(String.format(Locale.ROOT, "server body %.1f° from north", off));
            return off < 30f;
        });
        countFrames(s);
        s.check("⭐ walking back is the same walk, turned round", ctx -> {
            float legs = ctx.get(LEG_ERROR);
            float arm = ctx.get(ARM_ERROR);
            ctx.log(String.format(Locale.ROOT, "legs %.2f° from the walk, arm %.2f° from the run, at most",
                    Math.toDegrees(legs), Math.toDegrees(arm)));
            return legs < MATCH && arm < MATCH;
        });
        s.step("stop", ctx -> ctx.mc().options.keyDown.setDown(false));
        s.timeoutMs(3_000).waitUntil("stopped", ctx -> ctx.mc().player.getDeltaMovement().horizontalDistanceSqr() < 1e-4);

        // ---- the jumps

        s.waitMs(600);
        watchJump(s, FIRST, ctx -> ctx.mc().options.keyJump.setDown(true), CinderfallAssetsScenario::letGoOfJump);
        s.check(FIRST + ": the layers' fades come in on it", ctx -> {
            Map<BaseState, Seen> seen = states(ctx, FIRST);
            return seen.containsKey(BaseState.JUMP_START) && seen.get(BaseState.JUMP_START).faded;
        });
        // past the fade, which takes the landing's whole time
        jumpChecks(s, FIRST, JUMPING, EnumSet.of(BaseState.JUMP_START));
        allThrough(s, FIRST);

        s.waitMs(600);
        watchJump(s, IN_PLACE, ctx -> ctx.mc().options.keyJump.setDown(true), CinderfallAssetsScenario::letGoOfJump,
                // past the take-off, all of whose frames count; the screenshot takes some
                air -> {
                    air.timeoutMs(2_000).waitUntil("in the air past the take-off", ctx -> {
                        see(ctx, IN_PLACE);
                        return base(ctx.mc().player) == BaseState.JUMP_AIR;
                    });
                    air.check("⭐ jumping, the arm and the blade are the blade's idle, the blade in the grip", ctx -> {
                        see(ctx, IN_PLACE);
                        Entity me = ctx.mc().player;
                        float arm = nearest(me, bladeClip(ctx, BladeAssets.IDLE), ARM);
                        ctx.log(String.format(Locale.ROOT, "arm %.2f° from the idle at its nearest",
                                Math.toDegrees(arm)));
                        return arm < MATCH && gripGap(me) < 1e-3f;
                    });
                    air.screenshot("jumping");
                });
        jumpChecks(s, IN_PLACE, JUMPING, TAKE_OFF_AND_LANDING);
        allThrough(s, IN_PLACE);
        s.check("⭐ " + IN_PLACE + ": landing on the idle's hips, past the blend, the feet come no lower than in the"
                + " built-in player's own landing, and are lifted off it by less than " + LANDING_LIFT, ctx -> {
            Seen landing = states(ctx, IN_PLACE).get(BaseState.JUMP_LAND);
            Seen own = states(ctx, REFERENCE).get(BaseState.JUMP_LAND);
            if (landing == null || own == null || landing.settledFrames == 0 || own.settledFrames == 0) {
                return false;
            }
            ctx.log(String.format(Locale.ROOT, "landing, past the blend: ankles %.3f to %.3f, the built-in player's"
                            + " %.3f to %.3f", landing.lowestSettledAnkle, landing.highestSettledAnkle,
                    own.lowestSettledAnkle, own.highestSettledAnkle));
            return landing.lowestSettledAnkle > own.lowestSettledAnkle - FEET
                    && landing.highestSettledAnkle - own.highestSettledAnkle < LANDING_LIFT;
        });

        s.step("sneak", ctx -> ctx.mc().options.keyShift.setDown(true));
        s.timeoutMs(3_000).waitUntil("sneaking", ctx -> base(ctx.mc().player) == BaseState.SNEAK_STAND);
        s.waitMs(500);
        watchJump(s, SNEAKING, ctx -> ctx.mc().options.keyJump.setDown(true), CinderfallAssetsScenario::letGoOfJump);
        // crouching, the built-in player does not land: it goes back to sneaking
        jumpChecks(s, SNEAKING, EnumSet.of(BaseState.JUMP_START, BaseState.JUMP_AIR), EnumSet.of(BaseState.JUMP_START));
        allThrough(s, SNEAKING);
        s.step("stand up", ctx -> ctx.mc().options.keyShift.setDown(false));

        s.server("to the run-up", sc -> moveTo(sc, 0, RUN_UP));
        s.step("sprint", ctx -> {
            ctx.mc().options.keyUp.setDown(true);
            sprint(ctx, true);
        });
        s.waitMs(1000);
        watchJump(s, RUNNING, ctx -> ctx.mc().options.keyJump.setDown(true), CinderfallAssetsScenario::letGoOfJump);
        // too fast to land: the built-in player runs on
        jumpChecks(s, RUNNING, EnumSet.of(BaseState.JUMP_START, BaseState.JUMP_AIR), EnumSet.of(BaseState.JUMP_START));
        s.step("stop", ctx -> {
            sprint(ctx, false);
            ctx.mc().options.keyUp.setDown(false);
        });
        s.timeoutMs(3_000).waitUntil("stopped", ctx -> ctx.mc().player.getDeltaMovement().horizontalDistanceSqr() < 1e-4);

        s.server("onto the step", sc -> moveTo(sc, 1, STEP_Z));
        s.waitMs(500);
        watchJump(s, OFF_A_STEP, ctx -> ctx.mc().options.keyUp.setDown(true), null);
        jumpChecks(s, OFF_A_STEP, EnumSet.noneOf(BaseState.class), EnumSet.noneOf(BaseState.class));
        s.step("stop", ctx -> ctx.mc().options.keyUp.setDown(false));
        s.timeoutMs(3_000).waitUntil("stopped", ctx -> ctx.mc().player.getDeltaMovement().horizontalDistanceSqr() < 1e-4);

        s.server("onto the ledge", sc -> moveTo(sc, LEDGE_HEIGHT, LEDGE_Z));
        s.waitMs(500);
        // let go off the edge: walked on in the air, the body gathers speed (the blade slows it on the ground only),
        // and the built-in player does not land from a fall at a run
        watchJump(s, OFF_A_LEDGE, ctx -> ctx.mc().options.keyUp.setDown(true), ctx -> ctx.mc().options.keyUp
                .setDown(false));
        jumpChecks(s, OFF_A_LEDGE, EnumSet.of(BaseState.JUMP_AIR, BaseState.JUMP_LAND),
                EnumSet.of(BaseState.JUMP_AIR, BaseState.JUMP_LAND));
        s.step("stop", ctx -> ctx.mc().options.keyUp.setDown(false));
        s.timeoutMs(3_000).waitUntil("stopped", ctx -> ctx.mc().player.getDeltaMovement().horizontalDistanceSqr() < 1e-4);

        s.step("what the jumps did", ctx -> {
            ctx.log(String.format(Locale.ROOT, "standing: tip %.2f above the feet", ctx.<Float>get(STANDING_TIP)));
            for (String kind : JUMPS) {
                states(ctx, kind).forEach((state, seen) -> ctx.log(kind + ", " + state + ": " + seen));
            }
        });

        // ---- putting it away

        // walked off the ledge facing the view, so the built-in player's own way does not turn the body on the spot
        s.timeoutMs(5_000).waitUntil("standing", ctx -> base(ctx.mc().player) == BaseState.STAND);
        s.waitMs(500);
        s.step("watch the body", ctx -> ctx.put(FADE_OUT, new Fade(ctx, COMPARED)));
        s.step("put the blade away", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
        s.timeoutMs(10_000).waitUntil("frame by frame, until a while after the blade's stance is unlinked", ctx -> ctx
                .<Fade>get(FADE_OUT)
                .sample(ctx, builtInClip(PLAYER_IDLE)));
        s.check("⭐ putting it away, the body goes back across the fade, never in one frame", ctx ->
                ctx.<Fade>get(FADE_OUT).faded(ctx, "putting it away"));
        s.check("⭐ and is the built-in player's idle once the fade has had its time", ctx ->
                ctx.<Fade>get(FADE_OUT).arrived(ctx));
        s.timeoutMs(3_000).waitUntil("⭐ the weight goes with it", ctx -> Math.abs(
                        ctx.mc().player.getAttributeValue(Attributes.MOVEMENT_SPEED) - WALKING)
                < 1e-4);
        s.check("and the view is as it was", ctx -> Math.abs(ctx.mc().player.getFieldOfViewModifier() - 1f) < 0.005f);
        s.timeoutMs(5_000).waitUntilServer("⭐ its prefab is taken off", sc -> IESEntity.of(sc.player())
                .esMount(HeldWeapons.MOUNT) == null);
        s.timeoutMs(5_000).waitUntil("and here, the stance with it", ctx -> {
            AnimationBlueprintComponent body = body(ctx.mc().player);
            return ESEntityRuntime.instance(ctx.mc().player, HeldWeapons.MOUNT) == null
                    && body != null
                    && !body.linkedLayerRefs().contains(ctx.<BladeAssets.Built>get(BUILT).stance());
        });
        s.timeoutMs(5_000).waitUntil(
                "⭐ and the body is on the built-in player's own way again, turning as it did",
                ctx -> mode(ctx.mc().player) == PlayerFacingComponent.Mode.VANILLA
                        && turningRate(ctx.mc().player) == ctx.<Float>get(TURNING_BEFORE));

        s.teardown("keys", ctx -> {
            Minecraft.getInstance().options.keyUp.setDown(false);
            Minecraft.getInstance().options.keyDown.setDown(false);
            Minecraft.getInstance().options.keyJump.setDown(false);
            Minecraft.getInstance().options.keySprint.setDown(false);
            Minecraft.getInstance().options.keyShift.setDown(false);
        });
        s.teardown("first person", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.teardownServer("the blade and the body", sc -> {
            sc.player().getInventory().setItem(BLADE_SLOT, ItemStack.EMPTY);
            command(sc, "es unmount @s " + HeldWeapons.MOUNT);
            if (Boolean.FALSE.equals(sc.get(WORE_BODY))) {
                command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
            }
        });
        // the next scenario starts where this one did: a car driven south ran into the step
        s.teardownServer("the step and the ledge", sc -> {
            if (sc.get(START) != null) {
                stepAndLedge(sc, Blocks.AIR.defaultBlockState());
            }
        });
    }

    /** The step and the ledge across the way south of the start, made of {@code state}: stone, or air to take away. */
    private static void stepAndLedge(ServerContext sc, BlockState state) {
        BlockPos at = sc.get(START);
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z < EDGE_DEPTH; z++) {
                sc.level().setBlock(at.offset(x, 0, STEP_Z + z), state, 2);
                for (int y = 0; y < LEDGE_HEIGHT; y++) {
                    sc.level().setBlock(at.offset(x, y, LEDGE_Z + z), state, 2);
                }
            }
        }
    }

    static void command(ServerContext sc, String command) {
        sc.server().getCommands().performPrefixedCommand(
                sc.player().createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }

    /** The player {@code up} blocks over the ground and {@code south} of the start, at rest, looking south. */
    private static void moveTo(ServerContext sc, int up, int south) {
        BlockPos at = sc.get(START);
        sc.player().setDeltaMovement(Vec3.ZERO);
        sc.player().connection.teleport(at.getX() + 0.5, at.getY() + up, at.getZ() + south + 0.5, 0f, 0f);
    }

    private static void sprint(TestContext ctx, boolean on) {
        ctx.mc().options.keySprint.setDown(on);
        ctx.mc().player.setSprinting(on);
    }

    private static void letGoOfJump(TestContext ctx) {
        ctx.mc().options.keyJump.setDown(false);
    }

    // ---- what the trees are doing

    /** Whether the blade runs its own blueprint, the one written for it, beside the body's running one. */
    private static boolean following(TestContext ctx) {
        Entity me = ctx.mc().player;
        PrefabInstance blade = ESEntityRuntime.instance(me, HeldWeapons.MOUNT);
        AnimationBlueprintComponent own =
                blade == null ? null : blade.root().getComponentInChildren(AnimationBlueprintComponent.class);
        AnimationBlueprintComponent body = body(me);
        return own != null
                && own != body
                && own.instance() != null
                && own.blueprintRef().equals(ctx.<BladeAssets.Built>get(BUILT).rig())
                && body != null
                && body.instance() != null;
    }

    /**
     * The most any link of what hangs off the blade points away from where the take holds it, radians: the way from it
     * to the next link, against the same under the blade as posed with the links as the art hangs them (the skeleton's
     * rest pose, which no take moves). A rigid rig keeps them exactly there; the limits are measured from there too.
     */
    private static float swung(Entity me) {
        PrefabInstance blade = ESEntityRuntime.instance(me, HeldWeapons.MOUNT);
        AnimationBlueprintComponent own =
                blade == null ? null : blade.root().getComponentInChildren(AnimationBlueprintComponent.class);
        Skeleton skeleton = own == null ? null : own.poseSkeleton();
        if (skeleton == null) {
            return 0f;
        }
        float most = 0f;
        for (BladeAssets.Dangling each : BladeAssets.DANGLING) {
            int link = skeleton.indexOf(each.root());
            int tip = skeleton.indexOf(each.tip());
            ESObject at = bone(me, HeldWeapons.MOUNT, each.root());
            Matrix4f held = new Matrix4f(at.parent().transform().localToWorld())
                    .mul(skeleton.bindTransform(link, new Matrix4f()));
            while (link != tip) {
                int next = -1;
                for (int i = 0; i < skeleton.jointCount() && next < 0; i++) {
                    next = skeleton.joint(i).parent() == link ? i : -1;
                }
                Matrix4f step = skeleton.bindTransform(next, new Matrix4f());
                Vector3f art = held.transformDirection(step.getTranslation(new Vector3f()));
                ESObject following = bone(me, HeldWeapons.MOUNT, skeleton.joint(next).name());
                Vector3f now = following.transform().worldPosition().sub(at.transform().worldPosition());
                most = Math.max(most, now.angle(art));
                held.mul(step);
                link = next;
                at = following;
            }
        }
        return most;
    }

    @Nullable
    private static PlayerFacingComponent.Mode mode(Entity me) {
        PlayerFacingComponent facing = PlayerFacing.of(me);
        return facing == null ? null : facing.mode();
    }

    private static float turningRate(Entity me) {
        PlayerFacingComponent facing = PlayerFacing.of(me);
        return facing == null ? Float.NaN : facing.turningRate();
    }

    @Nullable
    private static AnimationBlueprintComponent body(Entity me) {
        PrefabInstance body = ESEntityRuntime.instance(me, ESMount.BODY);
        return body == null ? null : body.root().getComponent(AnimationBlueprintComponent.class);
    }

    @Nullable
    private static LocalPose pose(Entity me) {
        AnimationBlueprintComponent body = body(me);
        return body == null ? null : body.animationPose();
    }

    /** What runs the body's Idle: the blade's stance, or nothing when the body's own does. */
    @Nullable
    private static AnimGraphInstance linkedIdle(Entity me) {
        AnimationBlueprintComponent body = body(me);
        AnimGraphInstance instance = body == null ? null : body.instance();
        return instance == null ? null : instance.linkedImplementation(PlayerAnimLayers.IDLE);
    }

    /** The body's Inertialization this frame: how far into its blend, or null while it is not blending. */
    @Nullable
    private static float[] inertialization(Entity me) {
        AnimationBlueprintComponent body = body(me);
        AnimGraphInstance instance = body == null ? null : body.instance();
        if (instance == null) {
            return null;
        }
        for (InertializationNode node : instance.nodesOf(InertializationNode.class)) {
            if (node.isBlending(instance)) {
                return new float[] {node.elapsed(instance), node.duration(instance)};
            }
        }
        return null;
    }

    /**
     * Frames one after another while the body moves, each compared with what moving plays: the arm with the blade's
     * run, the legs with the built-in player's sprint when sprinting and with its walk when not. Where the body is at
     * the start is kept, to measure its speed by.
     */
    private static void countFrames(ScenarioBuilder s) {
        s.step("count the frames", ctx -> {
            ctx.put(ARM_ERROR, 0f);
            ctx.put(LEG_ERROR, 0f);
            ctx.put(SWUNG, 0f);
            ctx.put(FRAMES, 0);
            ctx.put(SET_OFF, ctx.mc().player.position());
            ctx.put(SET_OFF_TICK, ctx.mc().player.tickCount);
        });
        s.timeoutMs(5_000).waitUntil("the frames, one after another", ctx -> {
            Entity me = ctx.mc().player;
            Clip run = bladeClip(ctx, BladeAssets.RUN);
            Clip legs = builtInClip(ctx.mc().player.isSprinting() ? PLAYER_SPRINT : PLAYER_WALK);
            ctx.put(ARM_ERROR, Math.max(ctx.<Float>get(ARM_ERROR), nearest(me, run, ARM)));
            ctx.put(LEG_ERROR, Math.max(ctx.<Float>get(LEG_ERROR), nearest(me, legs, LEGS)));
            ctx.put(SWUNG, Math.max(ctx.<Float>get(SWUNG), swung(me)));
            ctx.put(FRAMES, ctx.<Integer>get(FRAMES) + 1);
            return ctx.<Integer>get(FRAMES) >= FRAMES_SEEN;
        });
    }

    /**
     * Blocks a second over the ground since {@link #countFrames} set off, by ticks rather than the clock: the position
     * only moves in a tick, and over a few of them a clock's part tick is a fifth of the speed.
     */
    private static float measuredSpeed(TestContext ctx) {
        Vec3 from = ctx.get(SET_OFF);
        Vec3 to = ctx.mc().player.position();
        int ticks = ctx.mc().player.tickCount - ctx.<Integer>get(SET_OFF_TICK);
        return (float) Math.hypot(to.x - from.x, to.z - from.z) * 20f / Math.max(1, ticks);
    }

    private static Clip bladeClip(TestContext ctx, String name) {
        return clip(ctx.<BladeAssets.Built>get(BUILT).clips().get(name));
    }

    private static Clip builtInClip(String name) {
        return clip(PlayerModelAssets.clipRef(name));
    }

    private static Clip clip(String ref) {
        Clip clip = AssetLookup.findByRef(ClipResource.INSTANCE, ref);
        if (clip == null) {
            throw new IllegalStateException("no clip " + ref);
        }
        return clip;
    }

    /**
     * How far the body's {@code bones} are, at most, from {@code clip} at the moment of it they are nearest to;
     * radians. The moment is searched for, so a take at any rate and phase matches itself.
     */
    private static float nearest(Entity me, Clip clip, List<String> bones) {
        Map<String, Quaternionf> now = new HashMap<>();
        for (String bone : bones) {
            now.put(bone, local(me, ESMount.BODY, bone));
        }
        float best = Float.MAX_VALUE;
        for (float t = 0f; t <= clip.duration(); t += 1f / 240f) {
            float worst = 0f;
            for (String bone : bones) {
                worst = Math.max(worst, angle(now.get(bone), sample(clip, bone, t)));
            }
            best = Math.min(best, worst);
        }
        return best;
    }

    private static Quaternionf sample(Clip clip, String bone, float t) {
        for (int i = 0; i < clip.trackCount(); i++) {
            Track track = clip.track(i);
            if (track.jointName().equals(bone) && track.path() == TrackPath.ROTATION) {
                float[] q = new float[4];
                track.sample(t, -1, q);
                return new Quaternionf(q[0], q[1], q[2], q[3]);
            }
        }
        throw new IllegalStateException("the take has no rotation for " + bone);
    }

    /** Whether the draw is playing, blending out included. */
    private static boolean drawing(Entity me) {
        AnimationBlueprintComponent body = body(me);
        return body != null
                && body.montages().instances().stream()
                        .anyMatch(each -> BladeMoves.DRAW_MONTAGE.equals(each.assetRef()));
    }

    // ---- fading over

    /**
     * The body's pose each frame, from just before the blade is taken or put away until {@link #WATCHED_AFTER_FADE}
     * after the fade has had its time, with the seconds since the stance was linked or unlinked on the animation's
     * clock.
     */
    private static final class Fade {
        @Nullable
        private final AnimGraphInstance before;

        /** The bones watched. */
        private final List<String> bones;

        private final List<float[]> frames = new ArrayList<>();
        /** Seconds since the switch at each frame; NaN before it. */
        private final List<Float> since = new ArrayList<>();

        private float sinceSwitch = Float.NaN;
        /** The Inertialization's time into its blend and the blend's length, at the first frame it was blending. */
        @Nullable
        private float[] node;
        /** How far the body was from where it goes, at the first frame the fade had had its time; and when. */
        private float error = Float.NaN;

        private float errorAt = Float.NaN;

        Fade(TestContext ctx, List<String> bones) {
            this.bones = bones;
            before = linkedIdle(ctx.mc().player);
            record(ctx.mc().player);
        }

        boolean sample(TestContext ctx, Clip target) {
            Entity me = ctx.mc().player;
            if (Float.isNaN(sinceSwitch) && linkedIdle(me) != before) {
                sinceSwitch = 0f;
            }
            if (!Float.isNaN(sinceSwitch)) {
                // the frame the switch is in counts, as it does to the fade
                sinceSwitch += ESFrameDriver.lastDeltaSeconds();
            }
            record(me);
            if (node == null) {
                node = inertialization(me);
            }
            if (Float.isNaN(error) && sinceSwitch >= BladeAssets.FADE) {
                error = nearest(me, target, bones);
                errorAt = sinceSwitch;
            }
            return sinceSwitch >= BladeAssets.FADE + WATCHED_AFTER_FADE;
        }

        private void record(Entity me) {
            LocalPose pose = pose(me);
            AnimationBlueprintComponent body = body(me);
            if (pose == null || body == null || body.poseSkeleton() == null) {
                return;
            }
            float[] rotations = new float[bones.size() * 4];
            for (int i = 0; i < bones.size(); i++) {
                int joint = body.poseSkeleton().indexOf(bones.get(i));
                rotations[i * 4] = pose.rx(joint);
                rotations[i * 4 + 1] = pose.ry(joint);
                rotations[i * 4 + 2] = pose.rz(joint);
                rotations[i * 4 + 3] = pose.rw(joint);
            }
            // a frame that drew the pose the last one did was not posed again
            if (!frames.isEmpty() && Arrays.equals(frames.getLast(), rotations)) {
                return;
            }
            frames.add(rotations);
            since.add(sinceSwitch);
        }

        /**
         * Over its time: the most any bone goes in a frame is well short of how far the bone that goes furthest goes in
         * all, which a cut goes in one frame; several frames draw it part of the way; and the request was the blade's.
         */
        boolean faded(TestContext ctx, String what) {
            float[] first = frames.getFirst();
            float[] last = frames.getLast();
            int joints = first.length / 4;
            int joint = 0;
            float travel = 0f;
            for (int j = 0; j < joints; j++) {
                float angle = angle(first, last, j);
                if (angle > travel) {
                    travel = angle;
                    joint = j;
                }
            }
            float biggest = 0f;
            float biggestAny = 0f;
            for (int i = 1; i < frames.size(); i++) {
                biggest = Math.max(biggest, angle(frames.get(i - 1), frames.get(i), joint));
                for (int j = 0; j < joints; j++) {
                    biggestAny = Math.max(biggestAny, angle(frames.get(i - 1), frames.get(i), j));
                }
            }
            float left = Float.NaN;
            float arrived = Float.NaN;
            int between = 0;
            for (int i = 0; i < frames.size(); i++) {
                float gone = angle(first, frames.get(i), joint);
                float toGo = angle(frames.get(i), last, joint);
                if (gone > 0.1f * travel && toGo > 0.1f * travel) {
                    between++;
                }
                if (Float.isNaN(left) && gone > 0.1f * travel) {
                    left = since.get(i);
                }
                if (!Float.isNaN(left) && Float.isNaN(arrived) && toGo < 0.1f * travel) {
                    arrived = since.get(i);
                }
            }
            ctx.log(String.format(
                    Locale.ROOT,
                    "%s: %s went %.1f°, at most %.1f° in one frame (any bone %.1f°), %d frames part of the way, from a"
                            + " tenth gone at %.3f s to a tenth left at %.3f s after the switch (%d frames watched);"
                            + " the Inertialization %s",
                    what,
                    bones.get(joint),
                    travel,
                    biggest,
                    biggestAny,
                    between,
                    left,
                    arrived,
                    frames.size(),
                    node == null ? "never blended" : String.format(Locale.ROOT, "at %.3f s of %.3f s", node[0], node[1])));
            return travel > 10f
                    && biggestAny < 0.5f * travel
                    && between >= 3
                    && arrived <= BladeAssets.FADE + 1e-3f
                    && node != null
                    && Math.abs(node[1] - BladeAssets.FADE) < 1e-4f;
        }

        /** Where it goes once the fade has had its time: the take's pose at its nearest moment. */
        boolean arrived(TestContext ctx) {
            ctx.log(String.format(Locale.ROOT, "%.2f° from where it goes, %.3f s after the switch",
                    Math.toDegrees(error), errorAt));
            return error < MATCH;
        }

        private static float angle(float[] a, float[] b, int joint) {
            int at = joint * 4;
            float dot = a[at] * b[at] + a[at + 1] * b[at + 1] + a[at + 2] * b[at + 2] + a[at + 3] * b[at + 3];
            return (float) Math.toDegrees(2.0 * Math.acos(Math.min(1.0, Math.abs(dot))));
        }
    }

    // ---- jumping

    /**
     * Watches one jump, or one fall, frame by frame: {@code setOff} starts it, {@code letGo} (if any) lets go of what
     * started it once off the ground, {@code midAir} (if any) adds steps while in the air, and it ends a while back on
     * the ground.
     */
    private static void watchJump(
            ScenarioBuilder s, String kind, Consumer<TestContext> setOff, @Nullable Consumer<TestContext> letGo) {
        watchJump(s, kind, setOff, letGo, null);
    }

    private static void watchJump(
            ScenarioBuilder s,
            String kind,
            Consumer<TestContext> setOff,
            @Nullable Consumer<TestContext> letGo,
            @Nullable Consumer<ScenarioBuilder> midAir) {
        s.step(kind + ": set off", ctx -> {
            ctx.put(jumpKey(kind), new Jumped(ctx.get(STANDING_BLADE)));
            setOff.accept(ctx);
        });
        s.timeoutMs(3_000).waitUntil(kind + ": off the ground", ctx -> {
            see(ctx, kind);
            return !ctx.mc().player.onGround();
        });
        if (letGo != null) {
            s.step(kind + ": let go", letGo);
        }
        if (midAir != null) {
            midAir.accept(s);
        }
        s.timeoutMs(4_000).waitUntil(kind + ": down again", ctx -> {
            see(ctx, kind);
            return ctx.mc().player.onGround();
        });
        s.timeoutMs(4_000).waitUntil(kind + ": and on the ground a while", ctx -> {
            see(ctx, kind);
            return ctx.<Jumped>get(jumpKey(kind)).grounded >= ON_GROUND;
        });
    }

    /**
     * The blade through a jump: its tip above the feet in every frame watched, from setting off to a while back on the
     * ground, the blends into the jump and out of it too; past the blend into each jump state, the blade where it hangs
     * from the upper body standing, and the legs the built-in player's jump, taking off and in the air its hips too.
     * {@code went} are the states it must have gone through, and {@code settled} those of them it must have been in
     * past the blend, so the last two are not true of nothing.
     */
    private static void jumpChecks(ScenarioBuilder s, String kind, Set<BaseState> went, Set<BaseState> settled) {
        s.check(kind + ": it went through the states it goes through, past the blend into some", ctx -> {
            Map<BaseState, Seen> seen = states(ctx, kind);
            ctx.log(kind + ": " + seen.keySet());
            return seen.keySet().containsAll(went)
                    && settled.stream().allMatch(state -> seen.get(state).settledFrames > 0);
        });
        s.check("⭐ " + kind + ": the blade's tip stays above the feet in every frame, from setting off to back on the"
                + " ground", ctx -> {
            Map<BaseState, Seen> seen = states(ctx, kind);
            return !seen.isEmpty() && seen.values().stream().allMatch(state -> state.lowestTip > 0f);
        });
        s.check("⭐ " + kind + ": past the blends into it, the blade hangs from the upper body as it does standing",
                ctx -> {
                    Map<BaseState, Seen> seen = states(ctx, kind);
                    return jumpStates(seen).allMatch(state -> seen.get(state).farthestSettled < MATCH);
                });
        s.check("⭐ " + kind + ": and the legs are the built-in player's jump, taking off and in the air its hips too",
                ctx -> {
                    Map<BaseState, Seen> seen = states(ctx, kind);
                    return jumpStates(seen).allMatch(state -> seen.get(state).legsOff < MATCH
                            && (state == BaseState.JUMP_LAND || seen.get(state).hipsOff < MATCH));
                });
    }

    /** From standing, where the blade's stance is its idle too, nothing but the blade's jump moves it under the spine. */
    private static void allThrough(ScenarioBuilder s, String kind) {
        s.check("⭐ " + kind + ": the blade hangs from the upper body as it does standing all through, the blends"
                + " into each state too", ctx -> {
            Map<BaseState, Seen> seen = states(ctx, kind);
            return jumpStates(seen).allMatch(state -> seen.get(state).farthest < MATCH);
        });
    }

    private static Stream<BaseState> jumpStates(Map<BaseState, Seen> seen) {
        return JUMPING.stream().filter(seen::containsKey);
    }

    private static String jumpKey(String kind) {
        return "cinderfall.jump." + kind;
    }

    private static Map<BaseState, Seen> states(TestContext ctx, String kind) {
        Jumped jumped = ctx.get(jumpKey(kind));
        return jumped == null ? Map.of() : jumped.states;
    }

    private static void see(TestContext ctx, String kind) {
        ctx.<Jumped>get(jumpKey(kind)).see(ctx.mc().player);
    }

    /** What a jump did, state by state of the body's. */
    private static final class Jumped {
        /** How the blade hangs under the spine standing; null for the built-in player's own jump, without one. */
        @Nullable
        private final Quaternionf standing;

        private final Map<BaseState, Seen> states = new EnumMap<>(BaseState.class);

        @Nullable
        private BaseState last;
        /** Seconds the body has been in its state, and on the ground out of the jump's states. */
        private float inState;

        private float grounded;

        Jumped(@Nullable Quaternionf standing) {
            this.standing = standing;
        }

        void see(Entity me) {
            BaseState state = base(me);
            if (state == null) {
                return;
            }
            float seconds = ESFrameDriver.lastDeltaSeconds();
            if (state != last) {
                last = state;
                inState = 0f;
            }
            inState += seconds;
            grounded = me.onGround() && !JUMPING.contains(state) ? grounded + seconds : 0f;
            boolean fading = inertialization(me) != null;
            boolean settled = inState >= BLEND_IN.getOrDefault(state, 0f) && !fading;

            Seen seen = states.computeIfAbsent(state, k -> new Seen());
            seen.frames++;
            seen.faded |= fading;
            if (standing != null) {
                float tip = tipHeight(me);
                seen.lowestTip = Math.min(seen.lowestTip, tip);
                seen.highestTip = Math.max(seen.highestTip, tip);
                float blade = angle(bladeUnderSpine(me), standing);
                seen.farthest = Math.max(seen.farthest, blade);
                if (settled) {
                    seen.farthestSettled = Math.max(seen.farthestSettled, blade);
                }
            }
            float left = height(me, "foot_l");
            float right = height(me, "foot_r");
            seen.lowestAnkle = Math.min(seen.lowestAnkle, Math.min(left, right));
            seen.highestAnkle = Math.max(seen.highestAnkle, Math.max(left, right));
            if (settled) {
                seen.settledFrames++;
                seen.lowestSettledAnkle = Math.min(seen.lowestSettledAnkle, Math.min(left, right));
                seen.highestSettledAnkle = Math.max(seen.highestSettledAnkle, Math.max(left, right));
                String take = JUMP_TAKES.get(state);
                if (take != null) {
                    Clip clip = builtInClip(take);
                    seen.legsOff = Math.max(seen.legsOff, nearest(me, clip, LEGS));
                    seen.hipsOff = Math.max(seen.hipsOff, nearest(me, clip, HIPS));
                }
            }
        }
    }

    /** What the blade and the feet did in one state of a jump. */
    private static final class Seen {
        int frames;
        /** Frames past the blend into the state, the body's Inertialization not blending. */
        int settledFrames;

        float lowestTip = Float.MAX_VALUE;
        float highestTip = -Float.MAX_VALUE;
        /** The farthest the blade turned under the spine from how it hangs standing; and past the blend. */
        float farthest;

        float farthestSettled;
        float lowestAnkle = Float.MAX_VALUE;
        float highestAnkle = -Float.MAX_VALUE;
        float lowestSettledAnkle = Float.MAX_VALUE;
        float highestSettledAnkle = -Float.MAX_VALUE;
        /** The legs, and the hips, from the built-in player's take of the state at its nearest moment, past the blend. */
        float legsOff;

        float hipsOff;
        /** Whether the body's Inertialization was blending in a frame of it. */
        boolean faded;

        @Override
        public String toString() {
            String blade = lowestTip == Float.MAX_VALUE
                    ? ""
                    : String.format(
                            Locale.ROOT,
                            "tip %.2f to %.2f above the feet, blade at most %.2f° from standing under the spine (%.2f°"
                                    + " past the blend), ",
                            lowestTip,
                            highestTip,
                            Math.toDegrees(farthest),
                            Math.toDegrees(farthestSettled));
            return String.format(
                    Locale.ROOT,
                    "%d frames (%d past the blend%s), %sankles %.3f to %.3f (%.3f to %.3f past the blend), legs %.2f°"
                            + " and hips %.2f° from the built-in take",
                    frames,
                    settledFrames,
                    faded ? ", the Inertialization blending in some" : "",
                    blade,
                    lowestAnkle,
                    highestAnkle,
                    lowestSettledAnkle,
                    highestSettledAnkle,
                    Math.toDegrees(legsOff),
                    Math.toDegrees(hipsOff));
        }
    }

    /** {@code bone} of the body over its feet. */
    private static float height(Entity me, String bone) {
        return new Matrix4f(bone(me, ESMount.BODY, bone).transform().localToWorld())
                .getTranslation(new Vector3f())
                .y;
    }

    /** The state the body's blueprint is told the body is in. */
    @Nullable
    private static BaseState base(Entity me) {
        AnimationBlueprintComponent body = body(me);
        AnimGraphInstance instance = body == null ? null : body.instance();
        int index = instance == null ? -1 : instance.paramIndex(VanillaPlayerAnimUpdate.BASE);
        if (index < 0) {
            return null;
        }
        int ordinal = Math.round(instance.getParam(index));
        return ordinal >= 0 && ordinal < BaseState.values().length ? BaseState.values()[ordinal] : null;
    }

    /** The blade's tip over the body's feet, in the body's own space. */
    private static float tipHeight(Entity me) {
        return new Matrix4f(bone(me, HeldWeapons.MOUNT, BLADE_BONE).transform().localToWorld())
                .transformPosition(new Vector3f(TIP))
                .y;
    }

    /** The blade's rotation in the spine's space: what the upper body does with it. */
    private static Quaternionf bladeUnderSpine(Entity me) {
        return new Matrix4f(bone(me, ESMount.BODY, "spine").transform().localToWorld())
                .invert()
                .mul(new Matrix4f(bone(me, HeldWeapons.MOUNT, BLADE_BONE).transform().localToWorld()))
                .getNormalizedRotation(new Quaternionf());
    }

    private static float gripGap(Entity me) {
        return bone(me, HeldWeapons.MOUNT, "grip_r")
                .transform()
                .worldPosition()
                .distance(bone(me, ESMount.BODY, "grip_r").transform().worldPosition());
    }

    /** {@code name}'s rotation under its parent, as it is drawn. */
    private static Quaternionf local(Entity me, String mount, String name) {
        ESObject object = bone(me, mount, name);
        return new Matrix4f(object.parent().transform().localToWorld())
                .invert()
                .mul(new Matrix4f(object.transform().localToWorld()))
                .getNormalizedRotation(new Quaternionf());
    }

    private static ESObject bone(Entity me, String mount, String name) {
        Map<String, ESObject> byName = new HashMap<>();
        PrefabInstance tree = ESEntityRuntime.instance(me, mount);
        if (tree != null) {
            ESObject.collectByName(tree.root(), byName);
        }
        ESObject found = byName.get(name);
        if (found == null) {
            throw new IllegalStateException("no " + name + " on " + mount);
        }
        return found;
    }

    private static float angle(Quaternionf a, Quaternionf b) {
        return 2f * (float) Math.acos(Math.min(1f, Math.abs(a.dot(b))));
    }
}
