package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.Rideable;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.fx.FirstPersonEffect;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.BodyFacing;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.player.PlayerSkinComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.FirstPersonRender;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.preload.ESPreload;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.BurnsAwayComponent;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.ClearOfEyesComponent;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.FirstPersonHoldComponent;
import com.lowdragmc.esexamples.cinderfall.FirstPersonUpdate;
import com.lowdragmc.esexamples.cinderfall.GroundTrailComponent;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import com.lowdragmc.esexamples.cinderfall.dev.BladeAssets;
import com.lowdragmc.esexamples.cinderfall.dev.BladeMoveAssets;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.photon.client.fx.FXPreloader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Both weapons looked at out of their wielder's own eyes: what is seen of the body and what is not, the arms held in the
 * view whichever way it goes, a blow going where the player looks whatever keys are held, the takes of their own, in
 * step with the body's and unknown to the server, the weapon kept out of a wall, the view going down with its body, an
 * arrow going where the crosshair is; in third person none of it is seen, nor on the inventory's doll, nor by a
 * spectator. On something with a wheel of its own the hands are that one's; close to the dragon its hide opens before
 * the eyes, until it burns.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_first_person",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FirstPersonScenario implements UIScenario {

    private static final String START = "eyes.start";
    private static final String WORE_BODY = "eyes.wore_body";
    private static final String DIFFICULTY = "eyes.difficulty";
    private static final String TARGET = "eyes.target";
    private static final String BLOWS = "eyes.blows";
    private static final String EAR = "eyes.ear";
    private static final String LEFTMOST = "eyes.leftmost";
    private static final String RIGHTMOST = "eyes.rightmost";
    private static final String DRAGON = "eyes.dragon";
    private static final String HIDES = "eyes.hides";
    private static final String RIDE = "eyes.ride";
    private static final String HAND = "eyes.hand";
    private static final String FROM_FEET = "eyes.from_feet";

    private static final KeySpec ATTACK = KeySpec.raw(BladeMoveAssets.ATTACK_KEY);
    private static final KeySpec GUARD = KeySpec.raw(BladeMoveAssets.GUARD_KEY);

    private static final int BLADE_SLOT = 0;
    private static final int BOW_SLOT = 1;
    private static final int EMPTY_SLOT = 2;

    /** Where the chest is from the eyes, right, up and back in the view: as {@code first_person.py} makes its takes for. */
    private static final Vector3f CHEST = new Vector3f(0f, -0.70f, -0.02f);

    private static final String INK = CinderfallExample.NS + ":zuijin/soul_ink";
    private static final String REND = BladeMoves.montage(BladeMoves.REND);
    private static final String REVERSE = BladeMoves.montage(BladeMoves.REVERSE);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "cinderfall")
                .scenarioTimeoutMs(300_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("an empty hand", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
        s.setGameMode(GameType.SURVIVAL).server("level ground, a body in front, the built-in player worn, both weapons"
                + " in the hotbar", FirstPersonScenario::prepare);
        s.step("out of the eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
        s.timeoutMs(60_000).waitUntil("what the weapons play loaded",
                ctx -> ESPreload.client().isPreloaded(HeldWeapons.ZUIJIN)
                        && ESPreload.client().isPreloaded(HeldWeapons.XINGQI)
                        && ESPreload.client().pendingJobs() + FXPreloader.pendingJobs() == 0);

        s.step("the blade in hand", ctx -> ctx.mc().player.getInventory().selected = BLADE_SLOT);
        s.timeoutMs(15_000).waitUntil("its moves given", ctx -> given(ctx, BladeMoves.MOVES));
        s.timeoutMs(5_000).waitUntil("taken", ctx -> playing(ctx).isEmpty());
        s.ticks(10);
        seen(s);
        inTheView(s);
        whereItLooks(s);
        ofTheirOwn(s);
        nothingDrags(s);
        shortOfAWall(s);
        down(s);
        fromWithout(s);

        s.step("the bow in hand", ctx -> ctx.mc().player.getInventory().selected = BOW_SLOT);
        s.timeoutMs(15_000).waitUntil("its moves given", ctx -> given(ctx, BowMoves.SHOOT));
        s.timeoutMs(5_000).waitUntil("taken", ctx -> playing(ctx).isEmpty());
        s.ticks(10);
        seen(s);
        inTheView(s);
        shot(s);

        s.step("the blade in hand", ctx -> ctx.mc().player.getInventory().selected = BLADE_SLOT);
        s.timeoutMs(15_000).waitUntil("its moves given", ctx -> given(ctx, BladeMoves.MOVES));
        theDragon(s);

        s.step("nothing in hand", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
        s.timeoutMs(5_000).waitUntil("⭐ the arms not seen by it any more", ctx -> arms(ctx).stream()
                .allMatch(each -> each.firstPersonRender() == FirstPersonRender.HIDE));

        s.teardown("keys, the view", ctx -> {
            ClientKeys.clearOverrides();
            release(ctx);
            ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
        });
        s.teardownServer("the bodies, the weapons, the difficulty", FirstPersonScenario::clear);
    }

    // ---- what is seen

    private static void seen(ScenarioBuilder s) {
        s.check("⭐ the arms and the weapon seen, nothing else of the body", ctx -> {
            List<MeshRendererBase> arms = arms(ctx);
            List<MeshRendererBase> rest = meshes(ESEntityRuntime.instance(me(ctx), ESMount.BODY).root());
            rest.removeAll(arms);
            List<MeshRendererBase> weapon = meshes(weapon(ctx));
            ctx.log(arms.size() + " of the arms, " + weapon.size() + " of the weapon, " + rest.size() + " of the rest");
            return arms.size() >= 4 && !weapon.isEmpty() && !rest.isEmpty()
                    && Stream.concat(arms.stream(), weapon.stream())
                            .allMatch(each -> each.firstPersonRender() == FirstPersonRender.WORLD)
                    && rest.stream().allMatch(each -> each.firstPersonRender() == FirstPersonRender.HIDE);
        });
    }

    /** The chest the arms hang from and the hand, wherever the view points; in third person they are the body's own. */
    private static void inTheView(ScenarioBuilder s) {
        for (float[] look : new float[][] {{0f, 0f}, {0f, -60f}, {80f, 45f}}) {
            s.step("look", ctx -> {
                me(ctx).setYRot(look[0]);
                me(ctx).setXRot(look[1]);
            });
            s.ticks(12);
            if (look[1] == 0f) {
                s.step("where the hand is", ctx -> ctx.put(HAND, inView(ctx, bone(ctx, BladeMoveAssets.GRIP))));
            }
            before(s, "looking " + (int) look[0] + " round and " + (int) look[1] + " down");
        }
        s.step("crouch", ctx -> {
            me(ctx).setXRot(0f);
            ctx.mc().options.keyShift.setDown(true);
        });
        s.ticks(12);
        before(s, "crouching");
        s.step("stand", ctx -> ctx.mc().options.keyShift.setDown(false));
        s.ticks(12);
        s.step("in third person, looking up", ctx -> {
            me(ctx).setYRot(0f);
            me(ctx).setXRot(-60f);
            ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        s.ticks(12);
        s.check("⭐ the chest where the body has it", ctx -> {
            Vector3f at = inView(ctx, chest(ctx));
            ctx.log(String.format(Locale.ROOT, "the chest %.3f right, %.3f up, %.3f back", at.x, at.y, at.z));
            return at.distance(CHEST) > 0.25f;
        });
        s.step("out of the eyes again", ctx -> {
            me(ctx).setXRot(0f);
            ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
        });
        s.ticks(12);
    }

    /** Nearer and as much smaller where there is no room for all of it, the same to look at: a bow over the ground. */
    private static void before(ScenarioBuilder s, String how) {
        s.check("⭐ the arms before the eyes, " + how, ctx -> {
            Vector3f chest = inView(ctx, chest(ctx));
            float size = chest.length() / CHEST.length();
            Vector3f hand = inView(ctx, bone(ctx, BladeMoveAssets.GRIP)).div(size);
            float moved = hand.distance(ctx.<Vector3f>get(HAND));
            ctx.log(String.format(Locale.ROOT, "%.2f of its size, the chest %.3f off, the hand moved %.3f", size,
                    chest.div(size).distance(CHEST), moved));
            return size > 0.75f && size < 1.05f && chest.distance(CHEST) < 0.05f && moved < 0.06f;
        });
    }

    // ---- the blade

    /** Pressed with a key to the side held: the blow goes ahead, its take crosses the view, and it hurts who is there. */
    private static void whereItLooks(ScenarioBuilder s) {
        s.server("back at the start", FirstPersonScenario::placeAll);
        s.ticks(6);
        s.step("to the right, and the attack", ctx -> {
            ctx.put(LEFTMOST, 9f);
            ctx.put(RIGHTMOST, -9f);
            ctx.mc().options.keyRight.setDown(true);
            ClientKeys.hold(ATTACK, 1f);
        });
        s.timeoutMs(3_000).waitUntil("the blow, its blade going through", ctx -> sweeps(ctx) && at(ctx, REND) >= 0.18f);
        s.step("let go of both", ctx -> {
            release(ctx);
            ClientKeys.hold(ATTACK, 0f);
        });
        s.check("⭐ it goes where the view looks, not to the key's side", ctx -> {
            float off = Mth.wrapDegrees(BodyFacing.actorYaw(me(ctx)) - me(ctx).getYRot());
            ctx.log(String.format(Locale.ROOT, "%.1f degrees off the view", off));
            return Math.abs(off) < 10f;
        });
        s.timeoutMs(3_000).waitUntil("played out", ctx -> sweeps(ctx) && playing(ctx).isEmpty());
        s.check("⭐ the blade seen going across the view", ctx -> {
            ctx.log(String.format(Locale.ROOT, "its tip from %.2f to %.2f right of the middle", ctx.<Float>get(LEFTMOST),
                    ctx.<Float>get(RIGHTMOST)));
            return ctx.<Float>get(LEFTMOST) < -0.35f && ctx.<Float>get(RIGHTMOST) > 0.35f;
        });
        s.timeoutMs(2_000).waitUntilServer("⭐ and it hurt who was there",
                sc -> sc.<List<Float>>get(BLOWS).equals(List.of(BladeMoves.REND_DAMAGE)));
    }

    /** The hands' montages: played here alone, in step with the body's through a guard and from one blow to the next. */
    private static void ofTheirOwn(ScenarioBuilder s) {
        s.server("back at the start", FirstPersonScenario::placeAll);
        s.step("guard, in third person", ctx -> {
            ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            ClientKeys.hold(GUARD, 1f);
        });
        s.timeoutMs(3_000).waitUntil("the blade up", ctx -> at(ctx, BladeMoves.GUARD_MONTAGE) > 0.4f);
        s.step("where the hand is", ctx -> ctx.put(FROM_FEET, fromFeet(me(ctx))));
        s.waitUntilServer("⭐ and the server has it there", sc -> {
            Vector3f there = fromFeet(sc.player());
            float off = there.distance(sc.<Vector3f>get(FROM_FEET));
            sc.log(String.format(Locale.ROOT, "%s on the server, %.2f off", there, off));
            return off < 0.3f;
        });
        s.waitUntilServer("⭐ which plays nothing of the hands'", sc -> playing(sc.player()).stream()
                .map(MontageInstance::assetRef).toList().equals(List.of(BladeMoves.GUARD_MONTAGE)));
        s.step("out of the eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
        s.ticks(1);
        s.check("⭐ the hands where the body is in it", ctx -> inStep(ctx, BladeMoves.GUARD_MONTAGE));
        s.step("let go", ctx -> ClientKeys.hold(GUARD, 0f));
        s.timeoutMs(2_000).waitUntil("the guard let down", ctx -> playing(ctx).stream()
                .anyMatch(each -> BladeMoves.GUARD_OUT.equals(each.currentSection())));
        s.check("⭐ by the hands too", ctx -> inStep(ctx, BladeMoves.GUARD_MONTAGE));
        s.timeoutMs(3_000).waitUntil("⭐ both over", ctx -> playing(ctx).isEmpty());

        s.step("a blow", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.timeoutMs(2_000).waitUntil("under way", ctx -> at(ctx, REND) >= 0.1f);
        s.step("let go", ctx -> ClientKeys.hold(ATTACK, 0f));
        s.ticks(2);
        s.step("and the next", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.timeoutMs(3_000).waitUntil("under way", ctx -> at(ctx, REVERSE) >= 0f);
        s.step("let go", ctx -> ClientKeys.hold(ATTACK, 0f));
        s.ticks(1);
        s.check("⭐ the hands in the next too, and in it alone", ctx -> inStep(ctx, REVERSE)
                && playing(ctx).size() == 2);
        s.timeoutMs(3_000).waitUntil("⭐ all over", ctx -> playing(ctx).isEmpty());
    }

    private static boolean inStep(TestContext ctx, String montage) {
        float body = at(ctx, montage);
        float hands = at(ctx, handsOf(montage));
        ctx.log(String.format(Locale.ROOT, "the body %.3f s into it, the hands %.3f", body, hands));
        return body >= 0f && Math.abs(body - hands) < 0.002f;
    }

    private static String handsOf(String montage) {
        return montage.replace(".es_montage", FirstPersonHoldComponent.HANDS + ".es_montage");
    }

    /** Where the blade's hand is from the feet, the body looking south. */
    private static Vector3f fromFeet(Entity body) {
        return ESEntityRuntime.instance(body, ESMount.BODY).root().findByName(BladeMoveAssets.GRIP).levelPosition(1f)
                .subtract(body.position()).toVector3f();
    }

    private static boolean sweeps(TestContext ctx) {
        float right = inView(ctx, weapon(ctx).findByName(BladeAssets.TIP)).x;
        ctx.put(LEFTMOST, Math.min(ctx.<Float>get(LEFTMOST), right));
        ctx.put(RIGHTMOST, Math.max(ctx.<Float>get(RIGHTMOST), right));
        return true;
    }

    private static void nothingDrags(ScenarioBuilder s) {
        s.server("back at the start, nothing in front", sc -> {
            placeAll(sc);
            target(sc).setPos(target(sc).position().add(5, 0, 0));
        });
        s.step("walk", ctx -> ctx.mc().options.keyUp.setDown(true));
        s.ticks(20);
        s.check("⭐ no trail scraped on the ground by a blade carried before the eyes", ctx -> !laying(ctx));
        s.step("in third person", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.timeoutMs(3_000).waitUntil("⭐ there it is", FirstPersonScenario::laying);
        s.step("out of the eyes again, standing", ctx -> {
            release(ctx);
            ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
        });
        s.timeoutMs(3_000).waitUntil("⭐ and not any more", ctx -> !laying(ctx));
    }

    /** Right before a wall: none of the blade in it, and its smoke, which would be as large as ever, left out. */
    private static void shortOfAWall(ScenarioBuilder s) {
        s.server("back at the start", sc -> {
            placeAll(sc);
            target(sc).setPos(target(sc).position().add(5, 0, 0));
        });
        s.ticks(12);
        s.check("in the open its tip is further than the wall will be, and it smokes", ctx -> {
            ctx.log(String.format(Locale.ROOT, "%.2f ahead of the eyes", tipAhead(ctx)));
            return tipAhead(ctx) > 0.55 && smokes(ctx);
        });
        s.server("a wall half a block before the eyes", sc -> wall(sc, Blocks.STONE));
        s.ticks(4);
        s.check("⭐ all of it on this side of the wall, without its smoke", ctx -> {
            ctx.log(String.format(Locale.ROOT, "%.2f ahead of the eyes", tipAhead(ctx)));
            return tipAhead(ctx) > 0.05 && tipAhead(ctx) < 0.5 && !smokes(ctx);
        });
        s.server("away with it", sc -> wall(sc, Blocks.AIR));
        s.ticks(12);
        s.check("⭐ as it was", ctx -> tipAhead(ctx) > 0.55 && smokes(ctx));
    }

    /** Blocks south of the eyes, the way the player looks. */
    private static double tipAhead(TestContext ctx) {
        return -inView(ctx, weapon(ctx).findByName(BladeAssets.TIP)).z;
    }

    private static boolean smokes(TestContext ctx) {
        return weapon(ctx).getComponentsInChildren(PhotonFxPlayerComponent.class, new ArrayList<>()).stream()
                .filter(each -> INK.equals(each.fx()))
                .allMatch(each -> each.perspectiveSettings().firstPerson == FirstPersonEffect.WORLD);
    }

    /** Knocked down, the view goes down with the body, and is where it was once it is up. */
    private static void down(ScenarioBuilder s) {
        s.server("back at the start", FirstPersonScenario::placeAll);
        s.ticks(6);
        s.check("the view at the eyes", ctx -> Math.abs(sunk(ctx)) < 0.01);
        s.server("knocked down", sc -> WeaponYard.knocksDown(sc.player(), target(sc)));
        s.timeoutMs(3_000).waitUntil("⭐ the view down on the ground", ctx -> FirstPersonUpdate.isDown(me(ctx))
                && sunk(ctx) > 1.0);
        s.check("⭐ the arms with it", ctx -> {
            Vec3 lens = ctx.mc().gameRenderer.getMainCamera().getPosition();
            double off = chest(ctx).levelPosition(FrameTime.partialTicks()).distanceTo(lens);
            ctx.log(String.format(Locale.ROOT, "the chest %.2f from the view", off));
            return off < 1.0;
        });
        s.timeoutMs(6_000).waitUntil("⭐ and back at the eyes", ctx -> !FirstPersonUpdate.isDown(me(ctx))
                && Math.abs(sunk(ctx)) < 0.01);
    }

    /** With the inventory open its doll is the body as others see it; a spectator has no hands. */
    private static void fromWithout(ScenarioBuilder s) {
        s.step("the inventory", ctx -> ctx.mc().setScreen(new InventoryScreen(me(ctx))));
        s.timeoutMs(2_000).waitUntil("⭐ the body as others see it, its stance with it, and no arms before the eyes",
                ctx -> ctx.mc().screen instanceof InventoryScreen && !drawn(ctx) && stands(ctx)
                        && inView(ctx, chest(ctx)).distance(CHEST) > 0.1f);
        s.step("shut", ctx -> ctx.mc().setScreen(null));
        s.timeoutMs(2_000).waitUntil("⭐ and before the eyes again",
                ctx -> drawn(ctx) && inView(ctx, chest(ctx)).distance(CHEST) < 0.05f);

        s.setGameMode(GameType.SPECTATOR);
        s.timeoutMs(3_000).waitUntil("⭐ a spectator sees none of it", ctx -> me(ctx).isSpectator() && !drawn(ctx));
        s.setGameMode(GameType.SURVIVAL);
        s.timeoutMs(3_000).waitUntil("⭐ and in the game again all of it", ctx -> !me(ctx).isSpectator() && drawn(ctx));
    }

    private static double sunk(TestContext ctx) {
        return me(ctx).getEyePosition(FrameTime.partialTicks()).y
                - ctx.mc().gameRenderer.getMainCamera().getPosition().y;
    }

    // ---- the bow

    private static void shot(ScenarioBuilder s) {
        s.server("back at the start, the body further off", sc -> {
            placeAll(sc);
            target(sc).setPos(target(sc).position().add(0, 0, 6));
        });
        s.ticks(8);
        s.step("draw", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.timeoutMs(3_000).waitUntil("drawn in full",
                ctx -> StarBowComponent.of(me(ctx)).drawnFor() >= BowMoves.FULL_AT + 0.05f);
        s.check("⭐ the bow in the middle of the view, drawn", ctx -> {
            Vector3f grip = inView(ctx, weapon(ctx).findByName(StarBowComponent.GRIP));
            ctx.log(String.format(Locale.ROOT, "its grip %.2f right, %.2f up, %.2f ahead", grip.x, grip.y, -grip.z));
            return Math.abs(grip.x) < 0.3f && Math.abs(grip.y) < 0.35f && -grip.z > 0.4f;
        });
        s.step("let go", ctx -> ClientKeys.hold(ATTACK, 0f));
        s.timeoutMs(3_000).waitUntilServer("⭐ its arrow in the body under the crosshair",
                sc -> sc.<List<Float>>get(BLOWS).size() == 1);
        s.timeoutMs(3_000).waitUntil("the string let down", ctx -> playing(ctx).isEmpty());
    }

    // ---- the dragon

    /** Something with a wheel of its own, as far as whoever is on it can tell. */
    private static final class Wheel extends ESComponent implements Rideable {
        @Override
        public String type() {
            return CinderfallExample.NS + ":test_wheel";
        }
    }

    private static void theDragon(ScenarioBuilder s) {
        s.server("the dragon before them", sc -> {
            placeAll(sc);
            target(sc).setPos(target(sc).position().add(-9, 0, 0));
            StudioLivingEntity dragon = StudioEntities.spawnLiving(sc.level(), DragonMoves.DREADMAW,
                    startOf(sc).add(0, 0, 12), new Quaternionf(), StudioEntities.Options.DEFAULT, null);
            sc.put(DRAGON, dragon.getId());
        });
        s.ticks(2);
        s.server("which does nothing", sc -> DreadmawGameTest.standsStill((StudioLivingEntity) dragon(sc)));
        s.step("in third person", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.timeoutMs(60_000).waitUntil("it is here, what it plays loaded", ctx -> dragon(ctx) != null
                && ESEntityRuntime.instance(dragon(ctx), ESMount.BODY) != null
                && ESPreload.client().pendingJobs() + FXPreloader.pendingJobs() == 0);
        s.ticks(5);
        s.step("its hide", ctx -> ctx.put(HIDES, hides(ctx)));
        s.step("out of the eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
        s.timeoutMs(2_000).waitUntil("⭐ close to it, its hide is one that opens before the eyes", ctx -> clear(ctx)
                && hides(ctx).stream().distinct().count() == 1 && !hides(ctx).equals(ctx.get(HIDES)));
        s.step("in third person", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.timeoutMs(2_000).waitUntil("⭐ and its own again", ctx -> !clear(ctx) && hides(ctx).equals(ctx.get(HIDES)));
        s.step("out of the eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));

        s.check("on foot, the weapon's stance has the body", ctx -> stands(ctx) && drawn(ctx));
        s.step("it has a wheel", ctx -> {
            Wheel wheel = new Wheel();
            ctx.put(RIDE, wheel);
            ESEntityRuntime.instance(dragon(ctx), ESMount.BODY).root().addComponent(wheel);
        });
        s.server("get on it", sc -> sc.player().startRiding(dragon(sc), true));
        s.timeoutMs(3_000).waitUntil("on it", ctx -> me(ctx).getVehicle() != null);
        s.timeoutMs(2_000).waitUntil("⭐ the hands are the wheel's: no weapon seen, nor its stance over the body",
                ctx -> !stands(ctx) && !drawn(ctx));
        s.server("get off", sc -> sc.player().stopRiding());
        s.timeoutMs(3_000).waitUntil("⭐ both back on foot", ctx -> me(ctx).getVehicle() == null && stands(ctx)
                && drawn(ctx));

        s.server("it burns away", sc -> {
            AbilitySystemComponent system = AbilitySystems.of(dragon(sc));
            system.applyEffectToSelf(
                    GameplayAssets.get(ESAssetKinds.EFFECT, system, DragonMoves.BURNING_AWAY_EFFECT));
        });
        s.timeoutMs(3_000).waitUntil("⭐ seen burning, close as it is", ctx -> !clear(ctx) && burns(ctx));
        s.step("in third person", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.ticks(5);
        s.step("out of the eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
        s.ticks(5);
        s.check("⭐ and still burning", ctx -> !clear(ctx) && burns(ctx));
        s.server("the dragon gone", sc -> dragon(sc).discard());
        s.timeoutMs(3_000).waitUntil("here too", ctx -> dragon(ctx) == null);
    }

    private static boolean clear(TestContext ctx) {
        return ESEntityRuntime.find(dragon(ctx), ClearOfEyesComponent.class).isClear();
    }

    /** What each of the dragon's meshes is drawn with. */
    private static List<String> hides(TestContext ctx) {
        return meshes(ESEntityRuntime.instance(dragon(ctx), ESMount.BODY).root()).stream()
                .flatMap(each -> Arrays.stream(each.materials()))
                .toList();
    }

    private static boolean burns(TestContext ctx) {
        return ESEntityRuntime.find(dragon(ctx), BurnsAwayComponent.class).gone() > 0f
                && hides(ctx).stream().distinct().count() == 1 && !hides(ctx).equals(ctx.get(HIDES));
    }

    private static boolean stands(TestContext ctx) {
        AnimationBlueprintComponent body =
                ESEntityRuntime.instance(me(ctx), ESMount.BODY).root().getComponentInChildren(AnimationBlueprintComponent.class);
        return body.linkedInstances()
                .containsKey(weapon(ctx).getComponent(AnimLayerOverlayComponent.class).blueprintRef());
    }

    /** Whether the arms and the weapon are seen from within. */
    private static boolean drawn(TestContext ctx) {
        return Stream.concat(arms(ctx).stream(), meshes(weapon(ctx)).stream())
                .anyMatch(each -> each.firstPersonRender() != FirstPersonRender.HIDE);
    }

    // ---- the pieces

    private static LocalPlayer me(TestContext ctx) {
        return ctx.mc().player;
    }

    private static ESObject weapon(TestContext ctx) {
        return ESEntityRuntime.instance(me(ctx), HeldWeapons.MOUNT).root();
    }

    private static ESObject chest(TestContext ctx) {
        return bone(ctx, FirstPersonUpdate.CHEST_BONE);
    }

    private static ESObject bone(TestContext ctx, String name) {
        return ESEntityRuntime.instance(me(ctx), ESMount.BODY).root().findByName(name);
    }

    private static List<MeshRendererBase> meshes(ESObject root) {
        return root.getComponentsInChildren(MeshRendererBase.class, new ArrayList<>());
    }

    private static List<MeshRendererBase> arms(TestContext ctx) {
        PlayerSkinComponent skin = ESEntityRuntime.find(me(ctx), PlayerSkinComponent.class);
        List<MeshRendererBase> arms = new ArrayList<>();
        for (List<ESObjectRef> each : List.of(skin.wideArms(), skin.slimArms())) {
            each.forEach(ref -> arms.add(ref.resolve(skin.owner().root()).getComponent(MeshRendererBase.class)));
        }
        return arms;
    }

    /** Where it is drawn from the eyes: right, up and back in the view. */
    private static Vector3f inView(TestContext ctx, ESObject what) {
        float partialTicks = FrameTime.partialTicks();
        Vector3f off = what.levelPosition(partialTicks)
                .subtract(me(ctx).getEyePosition(partialTicks))
                .toVector3f();
        return new Quaternionf()
                .rotationYXZ((180f - me(ctx).getYRot()) * Mth.DEG_TO_RAD, -me(ctx).getXRot() * Mth.DEG_TO_RAD, 0f)
                .conjugate()
                .transform(off);
    }

    private static boolean laying(TestContext ctx) {
        return weapon(ctx).getComponentInChildren(GroundTrailComponent.class).isLaying();
    }

    private static boolean given(TestContext ctx, String move) {
        AbilitySystemComponent system = AbilitySystems.of(me(ctx));
        return system != null && system.abilityNamed(move) != null
                && ESEntityRuntime.instance(me(ctx), HeldWeapons.MOUNT) != null;
    }

    private static List<MontageInstance> playing(TestContext ctx) {
        return playing(me(ctx));
    }

    private static List<MontageInstance> playing(Entity body) {
        AbilitySystemComponent system = AbilitySystems.of(body);
        AnimationBlueprintComponent animation = system == null ? null : MontagePlays.blueprintOf(system.owner());
        return animation == null
                ? List.of()
                : animation.montages().instances().stream().filter(MontageInstance::isActive).toList();
    }

    /** Seconds into {@code montage}; less than none while it does not play. */
    private static float at(TestContext ctx, String montage) {
        return playing(ctx).stream()
                .filter(each -> montage.equals(each.assetRef()))
                .map(MontageInstance::position)
                .findFirst()
                .orElse(-1f);
    }

    private static void release(TestContext ctx) {
        ctx.mc().options.keyUp.setDown(false);
        ctx.mc().options.keyRight.setDown(false);
        ctx.mc().options.keyShift.setDown(false);
    }

    private static Entity dragon(TestContext ctx) {
        return ctx.mc().level.getEntity(ctx.<Integer>get(DRAGON));
    }

    private static Entity dragon(ServerContext sc) {
        return sc.level().getEntity(sc.<Integer>get(DRAGON));
    }

    private static IronGolem target(ServerContext sc) {
        return (IronGolem) sc.level().getEntity(sc.<Integer>get(TARGET));
    }

    private static Vec3 startOf(ServerContext sc) {
        return Vec3.atBottomCenterOf(sc.<BlockPos>get(START));
    }

    private static void prepare(ServerContext sc) {
        ServerPlayer player = sc.player();
        BlockPos at = player.blockPosition();
        sc.put(START, at);
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 22; z++) {
                sc.level().setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                for (int y = 0; y <= 10; y++) {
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
            BladeMovesScenario.command(sc, "es mount @s " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
        }
        BladeMovesScenario.command(sc, "es unmount @s " + HeldWeapons.MOUNT);
        player.getInventory().setItem(BLADE_SLOT, new ItemStack(CinderfallItems.ZUIJIN.get()));
        player.getInventory().setItem(BOW_SLOT, new ItemStack(CinderfallItems.XINGQI.get()));
        player.getInventory().setItem(EMPTY_SLOT, ItemStack.EMPTY);
        player.getFoodData().setFoodLevel(20);

        IronGolem target = EntityType.IRON_GOLEM.create(sc.level());
        if (target == null) {
            throw new IllegalStateException("no golem");
        }
        target.setNoAi(true);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        sc.level().addFreshEntity(target);
        sc.put(TARGET, target.getId());
        List<Float> blows = new CopyOnWriteArrayList<>();
        sc.put(BLOWS, blows);
        Consumer<LivingDamageEvent.Post> ear = event -> {
            if (event.getEntity() == target) {
                blows.add(event.getNewDamage());
                target.setHealth(target.getMaxHealth());
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, ear);
        sc.put(EAR, ear);
        placeAll(sc);
    }

    /** The player at the start, looking south, the body before them, no blow counted. */
    private static void placeAll(ServerContext sc) {
        Vec3 at = startOf(sc);
        ServerPlayer player = sc.player();
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.teleport(at.x, at.y, at.z, 0f, 0f);
        player.setHealth(player.getMaxHealth());
        IronGolem target = target(sc);
        target.moveTo(at.x, at.y, at.z + 2.5, 180f, 0f);
        target.setYHeadRot(180f);
        target.setYBodyRot(180f);
        sc.<List<Float>>get(BLOWS).clear();
    }

    /** Across the way, half a block before where the player stands. */
    private static void wall(ServerContext sc, Block of) {
        BlockPos at = sc.get(START);
        for (int x = -3; x <= 3; x++) {
            for (int y = 0; y <= 4; y++) {
                sc.level().setBlock(at.offset(x, y, 1), of.defaultBlockState(), 2);
            }
        }
    }

    private static void clear(ServerContext sc) {
        Object ear = sc.get(EAR);
        if (ear != null) {
            NeoForge.EVENT_BUS.unregister(ear);
        }
        for (String each : List.of(TARGET, DRAGON)) {
            Integer id = sc.get(each);
            Entity body = id == null ? null : sc.level().getEntity(id);
            if (body != null) {
                body.discard();
            }
        }
        for (int slot : new int[] {BLADE_SLOT, BOW_SLOT}) {
            sc.player().getInventory().setItem(slot, ItemStack.EMPTY);
        }
        BladeMovesScenario.command(sc, "es unmount @s " + HeldWeapons.MOUNT);
        if (Boolean.FALSE.equals(sc.get(WORE_BODY))) {
            BladeMovesScenario.command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
        }
        Difficulty was = sc.get(DIFFICULTY);
        if (was != null) {
            sc.server().setDifficulty(was, true);
        }
    }
}
