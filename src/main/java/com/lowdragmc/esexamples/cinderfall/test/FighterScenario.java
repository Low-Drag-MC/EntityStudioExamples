package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.FighterComponent;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import com.lowdragmc.esexamples.cinderfall.StaminaComponent;
import com.lowdragmc.esexamples.cinderfall.dev.BladeMoveAssets;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The fighter on the player's own client ({@link Fighters}): its bars in place of Minecraft's hearts and food, stamina
 * going as the sprint key and the forward key are held and coming back after, no sprint while exhausted though the key
 * stays down — held or a toggle — and the sprint going on by itself once recovered, a dodge refused seen and heard, and
 * Minecraft's own HUD back once the blade is given away. Pictures of the bars full, spent, exhausted and refused.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_fighter",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FighterScenario implements UIScenario {

    private static final String START = "fighter.start";
    private static final String WORE_BODY = "fighter.wore_body";
    private static final String DIFFICULTY = "fighter.difficulty";
    private static final String TARGET = "fighter.target";
    private static final String HEARD = "fighter.heard";
    private static final String RAN = "fighter.ran";
    private static final String WATCH = "fighter.watch";
    private static final String HEARTS = "fighter.hearts";
    private static final String HEARTS_WATCH = "fighter.hearts_watch";
    private static final String TOGGLE = "fighter.toggle";

    private static final KeySpec ATTACK = KeySpec.raw(BladeMoveAssets.ATTACK_KEY);
    private static final KeySpec DODGE = KeySpec.raw(BladeMoveAssets.DODGE_KEY);
    private static final int BLADE_SLOT = 0;

    /** The ground: a runway south of the start. */
    private static final int HALF_WIDTH = 5;

    private static final int SOUTH = 70;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "cinderfall")
                .scenarioTimeoutMs(300_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.setGameMode(GameType.SURVIVAL).server("a runway, the built-in player worn, the blade in the hotbar", sc -> {
            ServerPlayer player = sc.player();
            BlockPos at = player.blockPosition();
            sc.put(START, at);
            for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
                for (int z = -3; z <= SOUTH; z++) {
                    sc.level().setBlock(at.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                    for (int y = 0; y < 5; y++) {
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
            player.getFoodData().setFoodLevel(17);
            player.setHealth(player.getMaxHealth());
            back(sc);
        });
        s.step("hold the blade, seen from behind", ctx -> {
            ctx.mc().player.getInventory().selected = BLADE_SLOT;
            ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            ctx.put(TOGGLE, ctx.mc().options.toggleSprint().get());
            ctx.put(HEARD, new SoundsHeard());
            // the harness hides the HUD
            ctx.mc().options.hideGui = false;
        });
        s.timeoutMs(15_000).waitUntil("⭐ the fighter worn here, stamina full", ctx -> fighter(ctx) != null
                && ESEntityRuntime.instance(ctx.mc().player, HeldWeapons.MOUNT) != null
                && stamina(ctx) == Stamina.MAX);
        s.timeoutMs(5_000).waitUntil("⭐ its bars on the screen", ctx -> hud(ctx).isWidgetVisible());
        s.step("look for Minecraft's hearts", FighterScenario::watchTheHearts);
        s.ticks(20);
        s.check("⭐ not drawn", ctx -> ctx.<Integer>get(HEARTS) == 0);
        s.screenshot("full");

        s.step("look on while it runs", FighterScenario::watchTheSprint);
        s.step("run: forward and the sprint key held", ctx -> run(ctx, true));
        s.timeoutMs(3_000).waitUntil("⭐ running", ctx -> ctx.mc().player.isSprinting());
        s.timeoutMs(5_000).waitUntil("⭐ it costs stamina", ctx -> stamina(ctx) < 80f);
        s.screenshot("running");
        outOfBreath(s, "held");
        s.screenshot("exhausted");
        recovers(s, "held");
        s.step("stop", ctx -> run(ctx, false));
        s.server("back at the start", FighterScenario::back);
        s.timeoutMs(12_000).waitUntil("⭐ standing, all of it comes back", ctx -> stamina(ctx) == Stamina.MAX);

        // the key as a toggle: pressed once, down until pressed again
        s.step("the sprint key a toggle, turned on", ctx -> {
            ctx.mc().options.toggleSprint().set(true);
            ctx.mc().options.keyUp.setDown(true);
            ctx.mc().options.keySprint.setDown(true);
        });
        s.timeoutMs(3_000).waitUntil("running", ctx -> ctx.mc().player.isSprinting());
        outOfBreath(s, "a toggle");
        recovers(s, "a toggle");
        s.check("⭐ the toggle still on", ctx -> ctx.mc().options.keySprint.isDown());
        s.step("stop, the key as it was", ctx -> {
            ctx.mc().options.keySprint.setDown(true);
            ctx.mc().options.toggleSprint().set(ctx.get(TOGGLE));
            run(ctx, false);
        });
        s.server("back at the start", FighterScenario::back);

        // a dodge there is not the stamina for
        s.timeoutMs(12_000).waitUntil("rested", ctx -> stamina(ctx) == Stamina.MAX);
        s.server("little stamina left", sc -> AbilitySystems.of(sc.player()).attributes()
                .setBase(AttributeSets.STAMINA, 6f));
        s.timeoutMs(3_000).waitUntil("here too", ctx -> stamina(ctx) < Stamina.DODGE_COST - 5f);
        s.step("press the dodge", ctx -> {
            heard(ctx).clear();
            ClientKeys.hold(DODGE, 1f);
        });
        s.timeoutMs(1_000).waitUntil("⭐ refused, and the bar is told", ctx -> fighter(ctx).sinceRefused() < 0.5f);
        s.screenshot("refused");
        s.step("let go", ctx -> ClientKeys.hold(DODGE, 0f));
        s.check("⭐ no dodge", ctx -> !AbilitySystems.of(ctx.mc().player).isAbilityActive(BladeMoves.DODGE));
        s.check("⭐ heard once", ctx -> heard(ctx).count("player.deny") == 1);

        hurtAndArmoured(s);

        s.server("the blade given away", sc -> sc.player().getInventory().setItem(BLADE_SLOT, ItemStack.EMPTY));
        s.timeoutMs(FighterComponent.LINGER_TICKS * 50 + 5_000)
                .waitUntil("⭐ the fighter gone, with its bars", ctx -> fighter(ctx) == null);
        s.timeoutMs(2_000).waitUntil("⭐ Minecraft's hearts back", ctx -> ctx.<Integer>get(HEARTS) > 0);
        s.timeoutMs(5_000).waitUntilServer("⭐ and its stamina there", sc -> !AbilitySystems.of(sc.player()).attributes()
                .has(AttributeSets.STAMINA));
        s.ticks(5);
        s.screenshot("given_away");
        s.step("sprint without it", ctx -> run(ctx, true));
        s.timeoutMs(3_000).waitUntil("⭐ Minecraft's own sprint", ctx -> ctx.mc().player.isSprinting());

        s.teardown("keys, the watch, the view", ctx -> {
            Options options = Minecraft.getInstance().options;
            if (options.toggleSprint().get() && options.keySprint.isDown()) {
                options.keySprint.setDown(true);
            }
            Boolean toggle = ctx.get(TOGGLE);
            if (toggle != null) {
                options.toggleSprint().set(toggle);
            }
            options.keySprint.setDown(false);
            options.keyUp.setDown(false);
            ClientKeys.clearOverrides();
            for (String listener : List.of(WATCH, HEARTS_WATCH)) {
                Object watch = ctx.get(listener);
                if (watch != null) {
                    NeoForge.EVENT_BUS.unregister(watch);
                }
            }
            SoundsHeard heard = ctx.get(HEARD);
            if (heard != null) {
                heard.close();
            }
            options.setCameraType(CameraType.FIRST_PERSON);
            options.hideGui = true;
        });
        s.teardownServer("the target, the blade, the body, the armour, the difficulty", sc -> {
            Integer id = sc.get(TARGET);
            if (id != null && sc.level().getEntity(id) != null) {
                sc.level().getEntity(id).discard();
            }
            sc.player().getInventory().setItem(BLADE_SLOT, ItemStack.EMPTY);
            sc.player().setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            sc.player().setHealth(sc.player().getMaxHealth());
            BladeMovesScenario.command(sc, "es unmount @s " + HeldWeapons.MOUNT);
            if (Boolean.FALSE.equals(sc.get(WORE_BODY))) {
                BladeMovesScenario.command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
            }
            Difficulty was = sc.get(DIFFICULTY);
            if (was != null) {
                sc.server().setDifficulty(was, true);
            }
        });
    }

    /** Running on until it is out of stamina: exhausted, heard, and not a tick of a sprint while it is. */
    private static void outOfBreath(ScenarioBuilder s, String key) {
        s.server("little left", sc -> AbilitySystems.of(sc.player()).attributes().setBase(AttributeSets.STAMINA, 4f));
        s.step("listen", ctx -> heard(ctx).clear());
        s.timeoutMs(4_000).waitUntil("⭐ exhausted, the key " + key, ctx -> fighter(ctx).isExhausted());
        s.ticks(2);
        s.check("⭐ heard once", ctx -> heard(ctx).count("player.exhausted") == 1);
        s.step("count from here", ctx -> ctx.put(RAN, 0));
        s.ticks(20);
        s.check("⭐ still exhausted, no sprint though the key is down: " + key, ctx -> fighter(ctx).isExhausted()
                && ctx.<Integer>get(RAN) == 0 && ctx.mc().options.keySprint.isDown());
        s.check("walking on", ctx -> ctx.mc().player.input.hasForwardImpulse());
        s.timeoutMs(500).waitUntilServer("⭐ nor on the server", sc -> !sc.player().isSprinting());
    }

    private static void recovers(ScenarioBuilder s, String key) {
        s.timeoutMs(6_000).waitUntil("⭐ itself again", ctx -> !fighter(ctx).isExhausted());
        s.timeoutMs(1_000).waitUntil("⭐ and running again with nothing pressed anew: " + key,
                ctx -> ctx.mc().player.isSprinting());
    }

    /** Hurt, in armour, striking something: the bars, Minecraft's armour over them, the damage numbers. */
    private static void hurtAndArmoured(ScenarioBuilder s) {
        s.server("something in front, armour on", sc -> {
            Pig target = EntityType.PIG.create(sc.level());
            target.setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            target.setHealth(100);
            BlockPos at = sc.get(START);
            target.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 3, 180f, 0f);
            sc.level().addFreshEntity(target);
            sc.put(TARGET, target.getId());
            sc.player().setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        });
        s.ticks(10);
        s.step("swing", ctx -> ClientKeys.hold(ATTACK, 1f));
        s.ticks(2);
        s.step("let go", ctx -> ClientKeys.hold(ATTACK, 0f));
        s.timeoutMs(4_000).waitUntilServer("it lands", sc -> sc.level().getEntity(sc.<Integer>get(TARGET))
                instanceof LivingEntity struck && struck.getHealth() < struck.getMaxHealth());
        s.server("and a blow on the player", sc -> {
            sc.player().invulnerableTime = 0;
            sc.player().hurt(sc.player().damageSources().generic(), 7f);
        });
        s.ticks(4);
        s.screenshot("hurt");
    }

    /** The player at the start, facing south, still. */
    private static void back(ServerContext sc) {
        BlockPos at = sc.get(START);
        sc.player().connection.teleport(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 10f);
    }

    private static void run(TestContext ctx, boolean on) {
        Options options = ctx.mc().options;
        options.keyUp.setDown(on);
        options.keySprint.setDown(on);
    }

    /** Counts the ticks the player ends sprinting, as the server is about to be told. */
    private static void watchTheSprint(TestContext ctx) {
        ctx.put(RAN, 0);
        Consumer<PlayerTickEvent.Post> watch = event -> {
            if (event.getEntity() == ctx.mc().player && event.getEntity().isSprinting()) {
                ctx.put(RAN, ctx.<Integer>get(RAN) + 1);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerTickEvent.Post.class, watch);
        ctx.put(WATCH, watch);
    }

    /** Counts the frames Minecraft's own hearts are drawn in. */
    private static void watchTheHearts(TestContext ctx) {
        ctx.put(HEARTS, 0);
        Consumer<RenderGuiLayerEvent.Post> watch = event -> {
            if (event.getName().equals(VanillaGuiLayers.PLAYER_HEALTH)) {
                ctx.put(HEARTS, ctx.<Integer>get(HEARTS) + 1);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, RenderGuiLayerEvent.Post.class, watch);
        ctx.put(HEARTS_WATCH, watch);
    }

    private static SoundsHeard heard(TestContext ctx) {
        return ctx.get(HEARD);
    }

    @Nullable
    private static StaminaComponent fighter(TestContext ctx) {
        PrefabInstance worn = ESEntityRuntime.instance(ctx.mc().player, Fighters.MOUNT);
        return worn == null ? null : worn.root().getComponent(StaminaComponent.class);
    }

    private static HUDComponent hud(TestContext ctx) {
        return ESEntityRuntime.instance(ctx.mc().player, Fighters.MOUNT).root().getComponent(HUDComponent.class);
    }

    private static float stamina(TestContext ctx) {
        AbilitySystemComponent system = AbilitySystems.of(ctx.mc().player);
        return system == null ? Float.NaN : system.attributes().current(AttributeSets.STAMINA);
    }
}
