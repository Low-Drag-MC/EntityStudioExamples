package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.Track;
import com.lowdragmc.entitystudio.core.clip.TrackPath;
import com.lowdragmc.entitystudio.core.skeleton.LocalPose;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ClipResource;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacing;
import com.lowdragmc.entitystudio.runtime.player.PlayerFacingComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerModelAssets;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FollowPoseComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * The blade's files made again ({@link BladeAssets}), then the blade held: taking it into the hand puts its prefab on
 * and its weight and its turn with it, the body stands in the blade's stance with the blade in its grip, walks on the
 * built-in player's legs with the blade's run over them and sprints the blade's run, jumps as the player jumps with the
 * blade still held, turns round to walk back rather than stepping backward, and putting it away takes the prefab, the
 * weight and the turn off.
 *
 * <p>Run it after changing the builder; it rewrites the committed files. The blueprint and the prefab come out different
 * from one run to the next all the same, as their objects and graph nodes are given new ids each time.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_assets",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class CinderfallAssetsScenario implements UIScenario {

    private static final String BUILT = "cinderfall.built";
    private static final String WORE_BODY = "cinderfall.wore_body";
    private static final String ARM_ERROR = "cinderfall.arm_error";
    private static final String LEG_ERROR = "cinderfall.leg_error";
    private static final String FRAMES = "cinderfall.frames";
    private static final String SET_OFF = "cinderfall.set_off";
    private static final String SET_OFF_TICK = "cinderfall.set_off_tick";
    private static final String TURNING_BEFORE = "cinderfall.turning_before";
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

    /** The built-in player's walk forward, whose legs the blade's walk walks on. */
    private static final String PLAYER_WALK = "walk_forward";

    /** How far the body may be from the take at the nearest moment of it: blending and float noise, not a pose. */
    private static final float MATCH = (float) Math.toRadians(3);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "cinderfall").scenarioTimeoutMs(180_000).settleAfterAssertions(false);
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

        s.setGameMode(GameType.CREATIVE).server("level ground, the built-in player worn, the blade in the hotbar", sc -> {
            ServerPlayer player = sc.player();
            BlockPos at = player.blockPosition();
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 16; z++) {
                    sc.level().setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                    for (int y = 0; y < 5; y++) {
                        sc.level().setBlock(at.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            player.connection.teleport(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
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

        s.step("take the blade", ctx -> ctx.mc().player.getInventory().selected = BLADE_SLOT);
        s.timeoutMs(5_000).waitUntilServer("⭐ the blade's prefab is put on", sc -> {
            ESMount worn = IESEntity.of(sc.player()).esMount(HeldWeapons.MOUNT);
            return worn != null && worn.prefab().equals(HeldWeapons.ZUIJIN);
        });
        s.timeoutMs(15_000).waitUntil("and here, the blade following the body's blueprint", ctx -> following(ctx));
        s.check("the body's blueprint plays the blade's stance", ctx -> {
            AnimationBlueprintComponent body = body(ctx.mc().player);
            return body != null && body.linkedLayerRefs().contains(ctx.<BladeAssets.Built>get(BUILT).stance());
        });
        s.waitMs(800).check("⭐ standing: the body is the blade's idle", ctx -> {
            float error = nearest(ctx, BladeAssets.IDLE);
            ctx.log(String.format(Locale.ROOT, "%.2f° from the idle at its nearest", Math.toDegrees(error)));
            return error < MATCH;
        });
        s.check("⭐ the blade's grip is the body's", ctx -> gripGap(ctx.mc().player) < 1e-3f);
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
        s.check("⭐ at the blade's walk", ctx -> {
            float speed = measuredSpeed(ctx);
            ctx.log(String.format(Locale.ROOT, "%.2f blocks a second, %.2f wanted", speed, BladeAssets.WALKING));
            return Math.abs(speed - BladeAssets.WALKING) < 0.25f;
        });
        s.screenshot("walking");

        s.step("sprint", ctx -> {
            ctx.mc().options.keySprint.setDown(true);
            ctx.mc().player.setSprinting(true);
        });
        s.waitMs(800);
        countFrames(s);
        s.check("⭐ sprinting: the whole body is the blade's run", ctx -> {
            float error = Math.max(ctx.<Float>get(LEG_ERROR), ctx.<Float>get(ARM_ERROR));
            ctx.log(String.format(Locale.ROOT, "%.2f° from the run at its nearest, at most", Math.toDegrees(error)));
            return ctx.mc().player.isSprinting() && error < MATCH;
        });
        s.check("⭐ at the blade's sprint", ctx -> {
            float speed = measuredSpeed(ctx);
            ctx.log(String.format(Locale.ROOT, "%.2f blocks a second, %.2f wanted (movement speed %.4f)", speed,
                    BladeAssets.SPRINTING, ctx.mc().player.getAttributeValue(Attributes.MOVEMENT_SPEED)));
            return Math.abs(speed - BladeAssets.SPRINTING) < 0.3f;
        });
        s.screenshot("sprinting");
        s.step("stop", ctx -> {
            ctx.mc().options.keySprint.setDown(false);
            ctx.mc().player.setSprinting(false);
            ctx.mc().options.keyUp.setDown(false);
        });

        s.waitMs(600).step("jump", ctx -> ctx.mc().options.keyJump.setDown(true));
        s.timeoutMs(2_000).waitUntil("in the air", ctx -> !ctx.mc().player.onGround());
        s.step("let go", ctx -> ctx.mc().options.keyJump.setDown(false));
        // past the blend into the jump, before the landing
        s.timeoutMs(2_000).waitUntil("falling", ctx -> ctx.mc().player.getDeltaMovement().y < 0);
        // the blade's own bone always rests under the grip (the body has no such bone, and nothing plays a montage
        // here), so where the grip is, at its rest, is where the blade is held at the stance's angle
        s.check("⭐ jumping as the player jumps, the blade still in the grip at its angle", ctx -> {
            Entity me = ctx.mc().player;
            float grip = angle(local(me, ESMount.BODY, "grip_r"), rest(me, "grip_r"));
            ctx.log(String.format(Locale.ROOT, "grip %.2f° from its rest", Math.toDegrees(grip)));
            return grip < MATCH && gripGap(me) < 1e-3f;
        });
        s.screenshot("jumping");
        s.timeoutMs(3_000).waitUntil("down again", ctx -> ctx.mc().player.onGround());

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

        s.step("put the blade away", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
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
        });
        s.teardown("first person", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.teardownServer("the blade and the body", sc -> {
            sc.player().getInventory().setItem(BLADE_SLOT, ItemStack.EMPTY);
            command(sc, "es unmount @s " + HeldWeapons.MOUNT);
            if (Boolean.FALSE.equals(sc.get(WORE_BODY))) {
                command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
            }
        });
    }

    static void command(ServerContext sc, String command) {
        sc.server().getCommands().performPrefixedCommand(
                sc.player().createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }

    // ---- what the trees are doing

    private static boolean following(TestContext ctx) {
        Entity me = ctx.mc().player;
        PrefabInstance blade = ESEntityRuntime.instance(me, HeldWeapons.MOUNT);
        FollowPoseComponent follow =
                blade == null ? null : blade.root().getComponentInChildren(FollowPoseComponent.class);
        AnimationBlueprintComponent body = body(me);
        return follow != null
                && body != null
                && body.instance() != null
                && follow.isFollowing()
                && follow.getLeaderPoseComponent() == body;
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

    /**
     * Frames one after another while the body moves, each compared with what moving plays: the arm with the blade's
     * run, the legs with the run when sprinting and with the built-in player's walk when not. Where the body is at the
     * start is kept, to measure its speed by.
     */
    private static void countFrames(ScenarioBuilder s) {
        s.step("count the frames", ctx -> {
            ctx.put(ARM_ERROR, 0f);
            ctx.put(LEG_ERROR, 0f);
            ctx.put(FRAMES, 0);
            ctx.put(SET_OFF, ctx.mc().player.position());
            ctx.put(SET_OFF_TICK, ctx.mc().player.tickCount);
        });
        s.timeoutMs(5_000).waitUntil("the frames, one after another", ctx -> {
            Clip run = bladeClip(ctx, BladeAssets.RUN);
            Clip legs = ctx.mc().player.isSprinting() ? run : builtInClip(PLAYER_WALK);
            ctx.put(ARM_ERROR, Math.max(ctx.<Float>get(ARM_ERROR), nearest(ctx, run, ARM)));
            ctx.put(LEG_ERROR, Math.max(ctx.<Float>get(LEG_ERROR), nearest(ctx, legs, LEGS)));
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

    private static float nearest(TestContext ctx, String clipName) {
        return nearest(ctx, bladeClip(ctx, clipName), COMPARED);
    }

    /**
     * How far the body's {@code bones} are, at most, from {@code clip} at the moment of it they are nearest to;
     * radians. The moment is searched for, so a take at any rate and phase matches itself.
     */
    private static float nearest(TestContext ctx, Clip clip, List<String> bones) {
        Entity me = ctx.mc().player;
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

    /** The body's {@code name}'s rest rotation under its parent: its skeleton's bind pose. */
    private static Quaternionf rest(Entity me, String name) {
        AnimationBlueprintComponent body = body(me);
        var skeleton = body == null ? null : body.poseSkeleton();
        if (skeleton == null) {
            throw new IllegalStateException("nothing poses the body");
        }
        var bind = new LocalPose(skeleton.jointCount());
        skeleton.copyBindPoseTo(bind);
        return bind.getRotation(skeleton.indexOf(name), new Quaternionf());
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
