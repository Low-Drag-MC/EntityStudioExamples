package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.movement.turn.TurnMode;
import com.lowdragmc.entitystudio.core.movement.turn.TurnOverride;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ai.AIControllerComponent;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.entitystudio.runtime.scene.SceneLoader;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Makes the dragon's files ({@link DragonAssets}) and tries it as a player would: put down with {@code /es spawn alive},
 * it sleeps; somebody to fight comes near, and it wakes and strikes; they leave, and it walks home and lies down again.
 * Then, held still with its neck turned, its head on the server is where this client draws it, and the blade's blow on it
 * counts. How each of its blows lands is the game test's ({@code DreadmawGameTest}).
 *
 * <p>Run it after changing the builders; it rewrites the committed files. The prefab comes out different from one run to
 * the next all the same, as its objects are given new ids each time.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_dragon",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class DragonAssetsScenario implements UIScenario {

    private static final String START = "dragon.start";
    private static final String MIDDLE = "dragon.middle";
    private static final String DIFFICULTY = "dragon.difficulty";
    private static final String WALKED = "dragon.walked";
    private static final String HEAD_THERE = "dragon.head_there";
    private static final String STRUCK = "dragon.struck";
    private static final String HEALTH = "dragon.health";
    private static final String POISE = "dragon.poise";
    private static final String WORE_BODY = "dragon.wore_body";

    private static final KeySpec ATTACK = KeySpec.raw(BladeMoveAssets.ATTACK_KEY);
    private static final int BLADE_SLOT = 0;

    /** How far over the ground its floor is laid, and the floor's half width. */
    private static final int HEIGHT = 80;

    private static final int HALF_WIDTH = 40;

    /** Of its attacks, the ones that strike nobody. */
    private static final Set<DragonMoves.Attack> HURT_NOBODY =
            Set.of(DragonMoves.SNARL, DragonMoves.LEAP_BACK, DragonMoves.TAKE_OFF);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "cinderfall")
                .scenarioTimeoutMs(300_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the dragon's files", ctx -> ctx.log("takes " + DragonAssets.build().clips().keySet()));
        s.check("the prefab is a file", ctx -> PrefabLoader.fileFor(DragonMoves.DREADMAW).isFile());
        s.server("make the scene's file, of the prefab as it is now", sc -> DragonStage.buildScene(sc.level()));
        s.check("the scene is a file", ctx -> SceneLoader.fileFor(CinderfallExample.SCENE).isFile());

        s.setGameMode(GameType.CREATIVE).server("a wide floor high up, and the dragon by the command", sc -> {
            BlockPos start = sc.player().blockPosition();
            sc.put(START, sc.player().position());
            BlockPos floor = start.above(HEIGHT);
            for (BlockPos at : BlockPos.betweenClosed(
                    floor.offset(-HALF_WIDTH, 0, -HALF_WIDTH), floor.offset(HALF_WIDTH, 0, HALF_WIDTH))) {
                sc.level().setBlock(at, Blocks.DEEPSLATE_TILES.defaultBlockState(), 2);
            }
            sc.put(DIFFICULTY, sc.server().getWorldData().getDifficulty());
            sc.server().setDifficulty(Difficulty.NORMAL, true);
            // facing south, so that it faces north
            Vec3 at = Vec3.atBottomCenterOf(floor.above());
            sc.player().connection.teleport(at.x, at.y, at.z - 3, 0f, 0f);
            sc.put(MIDDLE, at);
        });
        s.server("put it down", sc -> CinderfallAssetsScenario.command(sc, "es spawn alive " + DragonMoves.DREADMAW));
        s.server("step back from it, still in creative", sc -> goTo(sc, 3, 12));

        s.timeoutMs(15_000).waitUntil("⭐ asleep, as this client has it", ctx -> plays(ctx, DragonMoves.REST_MONTAGE));
        s.ticks(40);
        s.checkServer("⭐ nobody it can fight, it sleeps on",
                sc -> AbilitySystems.of(dragon(sc)).hasTag(DragonMoves.ASLEEP));

        s.server("somebody it can hurt, and who can take it", sc -> {
            sc.player().getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            sc.player().setHealth(1000);
            sc.player().setGameMode(GameType.SURVIVAL);
        });
        s.timeoutMs(5_000).waitUntil("⭐ it wakes", ctx -> plays(ctx, DragonMoves.WAKE_MONTAGE));
        s.timeoutMs(30_000).waitUntil("⭐ and strikes", ctx -> DragonMoves.ATTACK_LIST.stream()
                .anyMatch(attack -> !HURT_NOBODY.contains(attack) && plays(ctx, attack.montage())));

        s.server("away from it, as far as the floor goes", sc -> goTo(sc, 38, 38));
        s.timeoutMs(45_000).waitUntil("⭐ home, lying down", ctx -> {
            StudioLivingEntity dragon = dragon(ctx);
            if (dragon == null) {
                return false;
            }
            AnimationBlueprintComponent body = blueprint(dragon);
            if (body.instance() != null && "Walk".equals(body.instance().activeStateName())) {
                ctx.put(WALKED, true);
            }
            return plays(ctx, DragonMoves.REST_MONTAGE);
        });
        s.checkServer("⭐ where it lay", sc -> {
            double off = dragon(sc).position().distanceTo(sc.get(MIDDLE));
            sc.log("home, " + off + " blocks off");
            return off < 3.2;
        });
        // it may not have left home at all in so short a fight
        s.step("whether it had to walk", ctx -> ctx.log("it walked: " + ctx.state().getOrDefault(WALKED, false)));

        headTurned(s);

        s.teardown("keys", ctx -> {
            ClientKeys.clearOverrides();
            ctx.mc().options.keyUp.setDown(false);
        });
        s.teardown("first person", ctx -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        s.teardownServer("the dragon, the blade, the player as they were", sc -> {
            StudioLivingEntity dragon = dragon(sc);
            if (dragon != null) {
                dragon.discard();
            }
            ServerPlayer player = sc.player();
            player.getInventory().setItem(BLADE_SLOT, ItemStack.EMPTY);
            CinderfallAssetsScenario.command(sc, "es unmount @s " + HeldWeapons.MOUNT);
            if (Boolean.FALSE.equals(sc.get(WORE_BODY))) {
                CinderfallAssetsScenario.command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
            }
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
            player.setHealth(20);
            Difficulty was = sc.get(DIFFICULTY);
            if (was != null) {
                sc.server().setDifficulty(was, true);
            }
            Vec3 start = sc.get(START);
            if (start != null) {
                player.setGameMode(GameType.CREATIVE);
                player.connection.teleport(start.x, start.y, start.z, 0f, 0f);
            }
        });
    }

    /** Its neck turned as far as it goes: the head on the server is where it is drawn, and struck there. */
    private static void headTurned(ScenarioBuilder s) {
        s.server("it stands where it is and looks far to its right", sc -> {
            StudioLivingEntity dragon = dragon(sc);
            ESEntityRuntime.find(dragon, StateTreeComponent.class).stopLogic("the scenario has it");
            AbilitySystems.of(dragon).cancelAbilitiesWithTags(GameplayTagContainer.of(DragonMoves.RESTS));
            ESEntityRuntime.find(dragon, MovementComponent.class).pushTurnOverride(TurnOverride.of(TurnMode.LOCKED, 0f));
            Vec3 middle = dragon.position();
            float yaw = dragon.yBodyRot + 70f;
            Vec3 out = Vec3.directionFromRotation(0f, yaw);
            // a point and not the player, who walks up to its head next: it would turn back to them
            ESEntityRuntime.find(dragon, AIControllerComponent.class).setFocalPoint(
                    dragon.getEyePosition().add(out.scale(30)), AIControllerComponent.FOCUS_GAMEPLAY);
            Vec3 to = middle.add(out.scale(13));
            sc.player().connection.teleport(to.x, middle.y, to.z, yaw + 180f, 0f);
        });
        s.ticks(60);
        s.server("where its head is there", sc -> sc.put(HEAD_THERE, head(dragon(sc))));
        s.check("⭐ its head is there where it is drawn here, well off ahead", ctx -> {
            StudioLivingEntity dragon = dragon(ctx);
            Vec3 there = ctx.get(HEAD_THERE);
            Vec3 here = head(dragon);
            double aside = Math.abs(there.subtract(dragon.position()).yRot(dragon.yBodyRot * Mth.DEG_TO_RAD).x);
            ctx.log(String.format(Locale.ROOT, "the head %.2f blocks apart on the two sides, %.2f aside",
                    here.distanceTo(there), aside));
            return here.distanceTo(there) < 0.5 && aside > 1.5;
        });

        s.server("the blade in hand, the built-in player worn, and up to its head", sc -> {
            ServerPlayer player = sc.player();
            ESMount body = IESEntity.of(player).esMount(DefaultPlayerBody.MOUNT);
            boolean wore = body != null && body.prefab().equals(PlayerPrefab.ID);
            sc.put(WORE_BODY, wore);
            if (!wore) {
                CinderfallAssetsScenario.command(
                        sc, "es mount @s " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
            }
            player.getInventory().setItem(BLADE_SLOT, new ItemStack(CinderfallItems.ZUIJIN.get()));
            StudioLivingEntity dragon = dragon(sc);
            // straight ahead of its head: aside, the foreleg is as near, and a swing strikes a body once. On two blocks,
            // as its head is held over a swing from the ground
            Vec3 out = Vec3.directionFromRotation(0f, dragon.yBodyRot);
            Vec3 at = head(dragon).add(out.scale(3.2));
            float toward = (float) Math.toDegrees(Mth.atan2(out.x, -out.z));
            BlockPos under = BlockPos.containing(at.x, dragon.getY() + 0.5, at.z);
            for (BlockPos each : BlockPos.betweenClosed(under.offset(-2, 0, -2), under.offset(2, 1, 2))) {
                sc.level().setBlock(each, Blocks.DEEPSLATE_TILES.defaultBlockState(), 2);
            }
            player.connection.teleport(at.x, under.getY() + 2, at.z, toward, 0f);
            List<String> struck = new CopyOnWriteArrayList<>();
            sc.put(STRUCK, struck);
            sc.put(HEALTH, dragon.getHealth());
            sc.put(POISE, AbilitySystems.of(dragon).attribute(AttributeSets.POISE));
            Body.of(dragon).onDamageIncoming(incoming -> {
                HitResult hit = incoming.info().hit();
                struck.add(hit == null || hit.volume() == null ? "?" : hit.volume().bone());
            });
        });
        s.step("hold the blade", ctx -> ctx.mc().player.getInventory().selected = BLADE_SLOT);
        s.timeoutMs(15_000).waitUntil("the blade is held",
                ctx -> ESEntityRuntime.instance(ctx.mc().player, HeldWeapons.MOUNT) != null);
        s.step("watch from behind", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.ticks(25);
        // the blade in hand, the body faces the way it last walked, and not where it looks
        s.step("walk up to it", ctx -> ctx.mc().options.keyUp.setDown(true));
        s.timeoutMs(5_000).waitUntil("an arm's length away, facing it", ctx -> {
            LocalPlayer me = ctx.mc().player;
            Vec3 to = head(dragon(ctx)).subtract(me.position()).multiply(1, 0, 1);
            return to.length() < 2.3 && Math.abs(Mth.wrapDegrees(me.yBodyRot - me.getYRot())) < 5;
        });
        s.step("stop", ctx -> ctx.mc().options.keyUp.setDown(false));
        s.ticks(8);
        s.step("press attack", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.ticks(2);
        s.step("let go", ctx -> ClientKeys.hold(ATTACK, 0f));
        s.timeoutMs(5_000).waitUntilServer("⭐ the blade's blow counts, on its head", sc -> {
            List<String> struck = sc.get(STRUCK);
            return !struck.isEmpty();
        });
        s.checkServer("⭐ on the head it was seen to strike", sc -> {
            List<String> struck = sc.get(STRUCK);
            StudioLivingEntity dragon = dragon(sc);
            sc.log("struck " + struck + ", its health from " + sc.get(HEALTH) + " to " + dragon.getHealth());
            return struck.contains("Head") && dragon.getHealth() < sc.<Float>get(HEALTH);
        });
        s.checkServer("⭐ and wears its poise, whole until then, and does not stagger it", sc -> {
            AbilitySystemComponent system = AbilitySystems.of(dragon(sc));
            float poise = system.attribute(AttributeSets.POISE);
            sc.log("its poise from " + sc.get(POISE) + " to " + poise);
            return sc.<Float>get(POISE) == DragonMoves.POISE
                    && poise == DragonMoves.POISE - BladeMoves.CLEAVE_POISE
                    && !system.hasTag(EsGameplayTags.STATE_CC_STAGGERED);
        });
    }

    // ---- the dragon

    /** Puts the player so far to the dragon's right and ahead of where it was put down, looking at it. */
    private static void goTo(ServerContext sc, double right, double ahead) {
        Vec3 at = sc.<Vec3>get(MIDDLE).add(right, 0, -ahead);
        sc.player().connection.teleport(
                at.x, at.y, at.z, (float) Math.toDegrees(Mth.atan2(right, ahead)), 0f);
        sc.player().setDeltaMovement(Vec3.ZERO);
    }

    @Nullable
    private static StudioLivingEntity dragon(ServerContext sc) {
        Vec3 middle = sc.get(MIDDLE);
        return middle == null ? null : dragon(sc.level(), middle);
    }

    @Nullable
    private static StudioLivingEntity dragon(TestContext ctx) {
        return dragon(ctx.mc().level, ctx.mc().player.position());
    }

    @Nullable
    private static StudioLivingEntity dragon(Level level, Vec3 about) {
        List<StudioLivingEntity> found = level.getEntities(
                ESEntities.STUDIO_LIVING.get(),
                AABB.ofSize(about, 160, 60, 160),
                each -> DragonMoves.DREADMAW.equals(each.prefabRef()));
        return found.isEmpty() ? null : found.getFirst();
    }

    private static AnimationBlueprintComponent blueprint(StudioLivingEntity dragon) {
        return ESEntityRuntime.find(dragon, AnimationBlueprintComponent.class);
    }

    private static boolean plays(TestContext ctx, String montage) {
        StudioLivingEntity dragon = dragon(ctx);
        if (dragon == null || blueprint(dragon) == null) {
            return false;
        }
        for (MontageInstance each : blueprint(dragon).montages().instances()) {
            if (each.isActive() && each.assetRef().equals(montage)) {
                return true;
            }
        }
        return false;
    }

    /** The middle of its head's hurt box, on whichever side the dragon is. */
    private static Vec3 head(StudioLivingEntity dragon) {
        return ESEntityRuntime.instance(dragon, ESMount.BODY).root()
                .findByName("Head").findByName(DragonAssets.HURT).levelPosition();
    }
}
