package com.lowdragmc.esexamples.cinderfall.test.mp;

import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.prefab.ServerPoseEvaluation;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.dev.BladeMoveAssets;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.mp.MPRoles;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The blade over the network: a dedicated server, A who wields it and B who stands in front of A and is struck. A taps
 * the string through and dashes to the right, by its keys.
 *
 * <p>What it holds the moves to: A's own client plays them at once and is never pulled back — each tick carries A on
 * along the way of the move, and A ends where the server has A; B sees A go through the same montages, with the same FX
 * on A, and A where the server has A; every blow lands once, on the server, and shows on B on both clients.
 *
 * <p>Nothing here names a client class: a scenario class is loaded by the dedicated server too ({@link BladeMpClient}).
 */
@LDLRegister(
        name = "es_examples_mp_cinderfall_blade",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class BladeMpScenario implements MPScenario {

    static final String WIELDER = "A";
    static final String STRUCK = "B";
    static final String WIELDER_NAME = MPRoles.usernameFor(WIELDER);
    static final String STRUCK_NAME = MPRoles.usernameFor(STRUCK);

    /** Where A stands, looking south: clear of spawn, on the flat world's grass, which tops out at -61. */
    static final double X = 8.5;

    static final double Y = -60.0;
    static final double Z = 8.5;
    /** How far south of A, and facing A, B stands, blocks: in the blade's reach. */
    static final double AHEAD = 2.5;

    private static final KeySpec ATTACK = KeySpec.raw(BladeMoveAssets.ATTACK_KEY);
    private static final KeySpec DODGE = KeySpec.raw(BladeMoveAssets.DODGE_KEY);
    private static final int BLADE_SLOT = 0;
    private static final int EMPTY_SLOT = 1;

    private static final String WATCH = "blade.watch";
    private static final String A_ON_THE_SERVER = "blade.a_on_the_server";

    /** Every blow on B, as much as it took. */
    private final List<Float> blows = new CopyOnWriteArrayList<>();

    private final Map<String, GameType> modes = new HashMap<>();
    private final Map<String, Boolean> woreTheBody = new HashMap<>();

    @Nullable
    private volatile Consumer<LivingDamageEvent.Post> ear;

    @Nullable
    private volatile Difficulty difficulty;

    private volatile boolean pvp;
    private volatile double knockbackResistance;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(WIELDER, STRUCK)
                .tags("es_examples", "cinderfall", "prediction")
                .scenarioTimeoutMs(300_000)
                // a press is timed against the montage: no pause after a step
                .clientOptions(client -> client.defaultSettleMs(0));
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("both wearing the built-in player, the blade in A's hotbar, B in front of A", sc -> {
            difficulty = sc.server().getWorldData().getDifficulty();
            sc.server().setDifficulty(Difficulty.NORMAL, true);
            pvp = sc.server().isPvpAllowed();
            sc.server().setPvpAllowed(true);
            for (ServerPlayer player : sc.players()) {
                String name = player.getGameProfile().getName();
                modes.put(name, player.gameMode.getGameModeForPlayer());
                player.setGameMode(GameType.SURVIVAL);
                player.getFoodData().setFoodLevel(20);
                ESMount body = IESEntity.of(player).esMount(DefaultPlayerBody.MOUNT);
                boolean wore = body != null && body.prefab().equals(PlayerPrefab.ID);
                woreTheBody.put(name, wore);
                if (!wore) {
                    command(sc, "es mount " + name + " " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
                }
            }
            ServerPlayer a = sc.player(WIELDER);
            a.getInventory().setItem(BLADE_SLOT, new ItemStack(CinderfallItems.ZUIJIN.get()));
            a.getInventory().setItem(EMPTY_SLOT, ItemStack.EMPTY);
            ServerPlayer b = sc.player(STRUCK);
            // stands where it is struck: what is measured is the blows, not how far they push
            knockbackResistance = b.getAttribute(Attributes.KNOCKBACK_RESISTANCE).getBaseValue();
            b.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            // every blow on B, and B healed after: one count per blow, nothing lost to its health running out
            Consumer<LivingDamageEvent.Post> listener = event -> {
                if (event.getEntity() == b) {
                    blows.add(event.getNewDamage());
                    b.setHealth(b.getMaxHealth());
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, listener);
            ear = listener;
            placeBoth(sc);
        });
        s.allClients("watch from behind", b -> b.step("behind", ctx -> BladeMpClient.fromBehind(ctx, true)));
        s.client(WIELDER, "A holds the blade", b -> b.step("its slot", ctx -> BladeMpClient.select(ctx, BLADE_SLOT))
                .timeoutMs(15_000)
                .waitUntil("the moves given here", ctx -> given(BladeMpClient.self(ctx))));
        s.serverWaitUntil("and on the server", sc -> given(sc.player(WIELDER)));
        // ⚠️ the server lands a blow A's client reports only as far as its own copy of the blade has reached, and it
        // poses no built-in player, so the blade reaches nowhere there: an ES gap (doc 88 §12.9)
        s.server("the server poses A's body while a move plays", sc -> posed(sc.player(WIELDER), true));
        s.client(STRUCK, "B has A, the blade in hand", b -> b.timeoutMs(10_000).waitUntil("worn", ctx -> {
            Entity a = BladeMpClient.playerNamed(ctx, WIELDER_NAME);
            return a != null
                    && ESEntityRuntime.instance(a, ESMount.BODY) != null
                    && ESEntityRuntime.instance(a, HeldWeapons.MOUNT) != null;
        }));
        s.serverSettle(20);

        string(s);
        dash(s);

        s.client(WIELDER, "A puts the blade away", b -> b.step("an empty slot",
                        ctx -> BladeMpClient.select(ctx, EMPTY_SLOT))
                .timeoutMs(5_000)
                .waitUntil("⭐ the moves go here", ctx -> !given(BladeMpClient.self(ctx))));
        s.serverWaitUntil("⭐ and on the server, stamina with them", sc -> !given(sc.player(WIELDER))
                && !AbilitySystems.of(sc.player(WIELDER)).attributes().has(AttributeSets.STAMINA));

        s.teardownAllClients("keys, watches, the view", b -> b.step("give them back", ctx -> {
            BladeMpClient.letGoOfEverything(ctx);
            BladeMpClient.stopAll();
            BladeMpClient.fromBehind(ctx, false);
        }));
        s.teardownServer("the blade, the bodies, the ear, the rules", sc -> {
            Consumer<LivingDamageEvent.Post> listener = ear;
            if (listener != null) {
                NeoForge.EVENT_BUS.unregister(listener);
                ear = null;
            }
            ServerPlayer a = sc.player(WIELDER);
            posed(a, false);
            a.getInventory().setItem(BLADE_SLOT, ItemStack.EMPTY);
            command(sc, "es unmount " + WIELDER_NAME + " " + HeldWeapons.MOUNT);
            sc.player(STRUCK).getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(knockbackResistance);
            for (ServerPlayer player : sc.players()) {
                String name = player.getGameProfile().getName();
                if (Boolean.FALSE.equals(woreTheBody.get(name))) {
                    command(sc, "es unmount " + name + " " + DefaultPlayerBody.MOUNT);
                }
                GameType mode = modes.get(name);
                if (mode != null) {
                    player.setGameMode(mode);
                }
            }
            Difficulty was = difficulty;
            if (was != null) {
                sc.server().setDifficulty(was, true);
            }
            sc.server().setPvpAllowed(pvp);
        });
    }

    // ---- the string

    /** A taps the string through, each press in its window, at B. */
    private void string(MPScenarioBuilder s) {
        s.server("no blows yet", sc -> blows.clear());
        s.allClients("watch A from here", b -> b.step("watch",
                ctx -> BladeMpClient.watch(ctx, WATCH, WIELDER_NAME, STRUCK_NAME)));
        s.client(WIELDER, "A taps the string through", b -> {
            tap(b, ATTACK);
            b.timeoutMs(3_000).waitUntil("the cleave", ctx -> BladeMoves.CLEAVE_MONTAGE.equals(mine(ctx)));
            b.timeoutMs(3_000).waitUntil("into its window", ctx -> mineAt(ctx) >= 0.9f);
            tap(b, ATTACK);
            b.timeoutMs(3_000).waitUntil("the reverse cut", ctx -> BladeMoves.REVERSE_MONTAGE.equals(mine(ctx)));
            b.timeoutMs(3_000).waitUntil("into its window", ctx -> mineAt(ctx) >= 0.75f);
            tap(b, ATTACK);
            b.timeoutMs(3_000).waitUntil("the crash", ctx -> BladeMoves.CRASH_MONTAGE.equals(mine(ctx)));
            b.timeoutMs(6_000).waitUntil("the string over", ctx -> mine(ctx).isEmpty()
                    && !AbilitySystems.of(BladeMpClient.self(ctx)).isAbilityActive(BladeMoves.MOVES));
        });
        s.timeoutMs(5_000).serverWaitUntil("⭐ B took three blows on the server: 6, 6, 10", sc -> blows.size() >= 3);
        s.serverSettle(20);
        s.server("⭐ once each, nothing more", sc -> sc.check(
                "the blows " + blows,
                blows.equals(List.of(BladeMoves.CLEAVE_DAMAGE, BladeMoves.REVERSE_DAMAGE, BladeMoves.CRASH_DAMAGE))));
        s.fetch(A_ON_THE_SERVER, "where the server has A", String.class, sc -> at(sc.player(WIELDER)));
        List<String> string = List.of(BladeMoves.CLEAVE_MONTAGE, BladeMoves.REVERSE_MONTAGE, BladeMoves.CRASH_MONTAGE);
        s.client(WIELDER, "⭐ A's own string, never pulled back", b -> b.step("stop watching",
                        ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("the cleave, the reverse cut, the crash, nothing else",
                        ctx -> BladeMpClient.montages(ctx, WATCH).equals(string))
                .check("carried on south each tick, never back", ctx -> carriedOn(ctx, 0, 1, 1.0))
                .check("the body facing south all along", ctx -> facing(ctx, 0f, true))
                .check("where the server has A", ctx -> atTheServers(ctx, BladeMpClient.self(ctx)))
                .check("the blade's FX here: a cleave each swing, the crash's sunder", ctx -> sawTheString(ctx)));
        s.client(STRUCK, "⭐ B saw the same string", b -> b.timeoutMs(5_000)
                .waitUntil("A where the server has A", ctx -> distance(
                                ctx.get(A_ON_THE_SERVER), at(BladeMpClient.playerNamed(ctx, WIELDER_NAME)))
                        < 0.05)
                .step("stop watching", ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("the cleave, the reverse cut, the crash", ctx -> {
                    List<String> seen = BladeMpClient.montages(ctx, WATCH);
                    ctx.log("seen " + seen.size() + " montage(s) on A: " + seen);
                    return seen.equals(string);
                })
                .check("A carried on south, never back", ctx -> carriedOn(ctx, 0, 1, 1.0))
                .check("A's body facing south all along", ctx -> facing(ctx, 0f, false))
                .check("the blade's FX on A, and each blow on B", ctx -> sawTheString(ctx)));
    }

    // ---- the dash

    /** A holds D (the view's right, west), then dodges: the body turns west and dashes. */
    private void dash(MPScenarioBuilder s) {
        s.server("back at the start, stamina full", sc -> {
            placeBoth(sc);
            AbilitySystems.of(sc.player(WIELDER)).attributes().setBase(AttributeSets.STAMINA, BladeMoves.STAMINA);
        });
        s.serverSettle(20);
        s.client(WIELDER, "full here", b -> b.timeoutMs(3_000)
                .waitUntil("full", ctx -> stamina(BladeMpClient.self(ctx)) == BladeMoves.STAMINA));
        s.allClients("watch A from here", b -> b.step("watch",
                ctx -> BladeMpClient.watch(ctx, WATCH, WIELDER_NAME, STRUCK_NAME)));
        s.client(WIELDER, "A holds D and dodges", b -> b.step("hold D", ctx -> BladeMpClient.holdRight(ctx, true))
                // the dodge reads the push the game took from the keys on its last tick
                .ticks(2)
                .step("press the dodge", ctx -> BladeMpClient.press(DODGE, true))
                .ticks(2)
                .step("let go of it", ctx -> BladeMpClient.press(DODGE, false))
                .timeoutMs(2_000)
                .waitUntil("the dash", ctx -> BladeMoves.DASH_MONTAGE.equals(mine(ctx)))
                .check("⭐ paid for here as it starts",
                        ctx -> stamina(BladeMpClient.self(ctx)) == BladeMoves.STAMINA - BladeMoves.DODGE_COST));
        // a second before it comes back
        s.timeoutMs(1_000).serverWaitUntil("⭐ and on the server", sc ->
                Math.abs(stamina(sc.player(WIELDER)) - (BladeMoves.STAMINA - BladeMoves.DODGE_COST)) < 0.01f);
        s.client(WIELDER, "A's dash plays out", b -> b.timeoutMs(3_000)
                .waitUntil("over", ctx -> mine(ctx).isEmpty()
                        && !AbilitySystems.of(BladeMpClient.self(ctx)).isAbilityActive(BladeMoves.DODGE))
                .step("let go of D", ctx -> BladeMpClient.holdRight(ctx, false)));
        s.serverSettle(10);
        s.fetch(A_ON_THE_SERVER, "where the server has A", String.class, sc -> at(sc.player(WIELDER)));
        s.client(WIELDER, "⭐ A's own dash, never pulled back", b -> b.step("stop watching",
                        ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("the dash, nothing else", ctx -> BladeMpClient.montages(ctx, WATCH)
                        .equals(List.of(BladeMoves.DASH_MONTAGE)))
                .check("carried on west each tick, never back", ctx -> carriedOn(ctx, -1, 0, 1.5))
                .check("the body facing west all the dash", ctx -> facing(ctx, 90f, true))
                .check("where the server has A", ctx -> atTheServers(ctx, BladeMpClient.self(ctx)))
                .check("the dash's FX here", BladeMpScenario::sawTheDash));
        s.client(STRUCK, "⭐ B saw the same dash", b -> b.timeoutMs(5_000)
                .waitUntil("A where the server has A", ctx -> distance(
                                ctx.get(A_ON_THE_SERVER), at(BladeMpClient.playerNamed(ctx, WIELDER_NAME)))
                        < 0.05)
                .step("stop watching", ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("the dash", ctx -> BladeMpClient.montages(ctx, WATCH).equals(List.of(BladeMoves.DASH_MONTAGE)))
                .check("A carried on west, never back", ctx -> carriedOn(ctx, -1, 0, 1.5))
                .check("A's body facing west all the dash, but for its first tick", ctx -> facing(ctx, 90f, false))
                .check("the dash's FX on A", BladeMpScenario::sawTheDash));
    }

    // ---- the pieces

    private static void tap(ScenarioBuilder b, KeySpec key) {
        b.step("press", ctx -> BladeMpClient.press(key, true));
        b.ticks(2);
        b.step("let go", ctx -> BladeMpClient.press(key, false));
    }

    private static String mine(TestContext ctx) {
        return BladeMpClient.playing(BladeMpClient.self(ctx));
    }

    private static float mineAt(TestContext ctx) {
        return BladeMpClient.playingAt(BladeMpClient.self(ctx));
    }

    /**
     * Whether, over the watch, A went more than {@code least} blocks along {@code (x, z)}, no tick taking it back by
     * more than a hundredth of a block, and no tick by more than a block at all — what a correction from the server
     * would show as.
     */
    private static boolean carriedOn(TestContext ctx, double x, double z, double least) {
        double[] went = BladeMpClient.went(ctx, WATCH, x, z);
        ctx.log(String.format(Locale.ROOT,
                "over %d tick(s) A went %.2f, at most %.3f back in a tick, at most %.3f in one", (int) went[3], went[0],
                went[1], went[2]));
        return went[0] > least && went[1] < 0.01 && went[2] < 1.0;
    }

    /**
     * Whether A's body faced {@code yaw} (within a few degrees) every tick a montage played on it; on a watcher's
     * client, but for the montage's first tick: the turn the move starts with may reach a watcher a tick after the
     * montage does, two things the server sends apart (doc 88 §12.9).
     */
    private static boolean facing(TestContext ctx, float yaw, boolean own) {
        float[] away = BladeMpClient.facedAway(ctx, WATCH, yaw, 3f);
        ctx.log(String.format(Locale.ROOT,
                "while it played, A's body faced at most %.1f° away from %.0f°, more than 3° on %d of %d tick(s),"
                        + " from the montage's tick %d",
                away[0], yaw, (int) away[1], (int) away[2], (int) away[3]));
        return away[1] == 0 || !own && away[1] == 1 && away[3] == 0;
    }

    private static boolean atTheServers(TestContext ctx, @Nullable Entity a) {
        double off = distance(ctx.get(A_ON_THE_SERVER), at(a));
        ctx.log(String.format(Locale.ROOT, "A is %.4f from where the server has A", off));
        return off < 0.05;
    }

    private static boolean sawTheString(TestContext ctx) {
        ctx.log("seen " + BladeMpClient.fxSeen(ctx, WATCH));
        return BladeMpClient.fx(ctx, WATCH, "cleave") == 3
                && BladeMpClient.fx(ctx, WATCH, "sunder") == 1
                && BladeMpClient.cuesOnStruck(ctx, WATCH) == 3;
    }

    private static boolean sawTheDash(TestContext ctx) {
        ctx.log("seen " + BladeMpClient.fxSeen(ctx, WATCH));
        return BladeMpClient.fx(ctx, WATCH, "dash_launch") == 1
                && BladeMpClient.fx(ctx, WATCH, "dash_ghost") == 1
                && BladeMpClient.fx(ctx, WATCH, "dash_wisp") == 1
                && BladeMpClient.fx(ctx, WATCH, "dash_echo") == 1
                && BladeMpClient.fx(ctx, WATCH, "dash_brake") == 1;
    }

    private static boolean given(@Nullable Entity body) {
        AbilitySystemComponent system = body == null ? null : AbilitySystems.of(body);
        return system != null
                && system.abilityNamed(BladeMoves.MOVES) != null
                && ESEntityRuntime.instance(body, HeldWeapons.MOUNT) != null;
    }

    private static float stamina(@Nullable Entity body) {
        AbilitySystemComponent system = body == null ? null : AbilitySystems.of(body);
        return system == null ? Float.NaN : system.attributes().current(AttributeSets.STAMINA);
    }

    private static void posed(ServerPlayer player, boolean posed) {
        PrefabInstance body = ESEntityRuntime.instance(player, DefaultPlayerBody.MOUNT);
        AnimationBlueprintComponent animation =
                body == null ? null : body.root().getComponent(AnimationBlueprintComponent.class);
        if (animation != null) {
            animation.setServerPoseEvaluation(
                    posed ? ServerPoseEvaluation.WHILE_MONTAGE_PLAYING : ServerPoseEvaluation.NEVER);
        }
    }

    /** A looking south, B in front of A looking back at A; both at rest. */
    private static void placeBoth(ServerContext sc) {
        ServerLevel level = sc.server().overworld();
        place(sc.player(WIELDER), level, X, Z, 0f);
        place(sc.player(STRUCK), level, X, Z + AHEAD, 180f);
    }

    private static void place(ServerPlayer player, ServerLevel level, double x, double z, float yaw) {
        player.teleportTo(level, x, Y, z, yaw, 0f);
        player.connection.teleport(x, Y, z, yaw, 0f);
        player.setDeltaMovement(0, 0, 0);
    }

    /** As the server, not a player: a player's source carries their permission level and position. */
    private static void command(ServerContext sc, String command) {
        sc.server()
                .getCommands()
                .performPrefixedCommand(
                        sc.server().createCommandSourceStack().withPermission(4).withSuppressedOutput(), command);
    }

    private static String at(@Nullable Entity entity) {
        return entity == null ? "NaN,NaN,NaN" : entity.getX() + "," + entity.getY() + "," + entity.getZ();
    }

    private static double distance(@Nullable String a, @Nullable String b) {
        if (a == null || b == null) {
            return Double.NaN;
        }
        String[] p = a.split(",");
        String[] q = b.split(",");
        double dx = Double.parseDouble(p[0]) - Double.parseDouble(q[0]);
        double dy = Double.parseDouble(p[1]) - Double.parseDouble(q[1]);
        double dz = Double.parseDouble(p[2]) - Double.parseDouble(q[2]);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
