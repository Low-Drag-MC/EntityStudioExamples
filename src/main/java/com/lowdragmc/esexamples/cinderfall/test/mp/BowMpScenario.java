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
import com.lowdragmc.entitystudio.runtime.preload.ESPreload;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import com.lowdragmc.esexamples.cinderfall.StarArrowComponent;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import com.lowdragmc.esexamples.cinderfall.StarEchoComponent;
import com.lowdragmc.esexamples.cinderfall.StarHuntComponent;
import com.lowdragmc.esexamples.cinderfall.StarRainComponent;
import com.lowdragmc.esexamples.cinderfall.dev.BowMoveAssets;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The bow over the network: a dedicated server, A who wields it and B, whom A shoots at, looking on. A shoots the string
 * of three, an arrow drawn in full while walking, dodges, dodges a blow as it lands and strikes back, hunts, and has it
 * rain, by their keys.
 *
 * <p>What it holds the moves to: every arrow is there once on either client and ends on B, though the server tells
 * nobody of its own; every blow lands on B once, on the server; B sees A go through the same takes; and a dodge carries
 * A on every tick, never pulled back, to where the server and B have A too.
 *
 * <p>Nothing here names a client class: a scenario class is loaded by the dedicated server too ({@link BowMpClient}).
 */
@LDLRegister(
        name = "es_examples_mp_cinderfall_bow",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class BowMpScenario implements MPScenario {

    private static final String WIELDER = "A";
    private static final String STRUCK = "B";
    private static final String WIELDER_NAME = MPRoles.usernameFor(WIELDER);
    private static final String STRUCK_NAME = MPRoles.usernameFor(STRUCK);

    /** Where A stands, looking south: clear of spawn, on the flat world's grass, which tops out at -61. */
    private static final double X = 8.5;

    private static final double Y = -60.0;
    private static final double Z = 8.5;
    /** How far south of A B stands, blocks, on the line of the crosshair, which is over A's right shoulder. */
    private static final double AHEAD = 9;

    private static final KeySpec SHOOT = KeySpec.raw(BowMoves.SHOOT_KEY);
    private static final KeySpec DODGE = KeySpec.raw(BowMoveAssets.DODGE_KEY);
    private static final KeySpec HUNT = KeySpec.raw(BowMoves.HUNT_KEY);
    private static final KeySpec RAIN = KeySpec.raw(BowMoves.RAIN_KEY);
    private static final int BOW_SLOT = 0;
    private static final int EMPTY_SLOT = 1;

    private static final String WATCH = "bow.watch";
    private static final String PATH = "bow.path";
    private static final String A_ON_THE_SERVER = "bow.a_on_the_server";

    /** How far from B's box an arrow may end, blocks: B stands still, as it is seen a little late. */
    private static final double ON_B = 0.35;

    /** The fastest tick of a dodge, blocks, and of the one a blow dodged as it lands carries on into. */
    private static final double DODGE_TICK = 1.5;

    private static final double PHASE_TICK = 1.8;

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
                .clientOptions(client -> client.defaultSettleMs(0));
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("both wearing the built-in player, the bow in A's hotbar, B in front of A", this::prepare);
        s.allClients("watch from behind", b -> b.step("behind", ctx -> BladeMpClient.fromBehind(ctx, true)));
        s.allClients("what the bow plays loaded", b -> b.timeoutMs(30_000)
                .waitUntil("loaded", ctx -> ESPreload.client().isPreloaded(HeldWeapons.XINGQI)));
        s.client(WIELDER, "A holds the bow", b -> b.step("its slot", ctx -> BladeMpClient.select(ctx, BOW_SLOT))
                .timeoutMs(15_000)
                .waitUntil("the moves given here", ctx -> given(BladeMpClient.self(ctx))));
        s.serverWaitUntil("and on the server", sc -> given(sc.player(WIELDER)));
        s.client(STRUCK, "B has A, the bow in hand", b -> b.timeoutMs(10_000).waitUntil("worn", ctx -> {
            Entity a = BladeMpClient.playerNamed(ctx, WIELDER_NAME);
            return a != null
                    && ESEntityRuntime.instance(a, ESMount.BODY) != null
                    && ESEntityRuntime.instance(a, HeldWeapons.MOUNT) != null;
        }));
        s.serverSettle(40);

        string(s);
        drawnWalking(s);
        dodge(s);
        dodgedAsItLands(s);
        hunt(s);
        rain(s);

        s.client(WIELDER, "A puts the bow away", b -> b.step("an empty slot",
                        ctx -> BladeMpClient.select(ctx, EMPTY_SLOT))
                .timeoutMs(5_000)
                .waitUntil("⭐ the moves go here", ctx -> !given(BladeMpClient.self(ctx))));
        s.serverWaitUntil("⭐ and on the server", sc -> !given(sc.player(WIELDER)));

        s.teardownAllClients("keys, watches, the view", b -> b.step("give them back", ctx -> {
            BladeMpClient.letGoOfEverything(ctx);
            BowMpClient.walk(ctx, false, false);
            BladeMpClient.stopAll();
            BowMpClient.stopAll();
            BladeMpClient.fromBehind(ctx, false);
        }));
        s.teardownServer("the bow, the bodies, the ear, the rules", this::clear);
    }

    // ---- the moves

    /** Three presses, each a little before another arrow may be nocked: an arrow each. */
    private void string(MPScenarioBuilder s) {
        fromTheStart(s);
        s.client(WIELDER, "A shoots the three", b -> {
            for (int i = 0; i < 3; i++) {
                tap(b, SHOOT);
                b.ticks(6);
            }
        });
        s.timeoutMs(5_000).serverWaitUntil("⭐ B took three on the server", sc -> blows.size() >= 3);
        s.serverSettle(20);
        landed(s, List.of(2.5f, 2.5f, 3.5f));
        s.allClients("⭐ three arrows here, on B, each with its take", b -> b
                .check("arrows", ctx -> onB(ctx, 3))
                .check("the three takes", ctx -> played(ctx, List.of(BowMoves.QUICK_MONTAGES))));
    }

    /** Drawn while A walks to the side and back, and let go in full once A has B on the crosshair again. */
    private void drawnWalking(MPScenarioBuilder s) {
        fromTheStart(s);
        s.client(WIELDER, "A walks aside and back, drawing, aims and lets go", b -> {
            b.step("draw, to the left", ctx -> {
                BladeMpClient.press(SHOOT, true);
                BowMpClient.walk(ctx, true, false);
            });
            b.ticks(14);
            b.step("to the right", ctx -> BowMpClient.walk(ctx, false, true));
            b.ticks(14);
            b.step("stand", ctx -> BowMpClient.walk(ctx, false, false));
            b.timeoutMs(2_000).waitUntil("the crosshair on B", ctx -> BowMpClient.aimsAt(ctx, b(ctx)));
            b.ticks(3);
            b.step("let go", ctx -> BladeMpClient.press(SHOOT, false));
        });
        s.timeoutMs(5_000).serverWaitUntil("⭐ B took it on the server", sc -> !blows.isEmpty());
        s.serverSettle(20);
        landed(s, List.of(BowMoves.FULL_DAMAGE));
        s.allClients("⭐ one arrow here, on B", b -> b.check("arrow", ctx -> onB(ctx, 1))
                .check("the quick take, the draw and the release", ctx -> played(ctx, List.of(
                        BowMoves.QUICK_MONTAGES[0], BowMoves.DRAW_MONTAGE, BowMoves.FULL_MONTAGE))));
    }

    /** A holds D (the view's right, west), then dodges. */
    private void dodge(MPScenarioBuilder s) {
        fromTheStart(s);
        s.allClients("watch the way A goes", b -> b.step("watch",
                ctx -> BladeMpClient.watch(ctx, PATH, WIELDER_NAME, STRUCK_NAME)));
        s.client(WIELDER, "A holds D and dodges, together", b -> b.step("press", ctx -> {
                    BowMpClient.walk(ctx, false, true);
                    BladeMpClient.press(DODGE, true);
                })
                .ticks(2)
                .step("let go of both", ctx -> {
                    BladeMpClient.press(DODGE, false);
                    BowMpClient.walk(ctx, false, false);
                }));
        s.timeoutMs(2_000).serverWaitUntil("⭐ paid for, once", sc ->
                Math.abs(stamina(sc.player(WIELDER)) - (Stamina.MAX - Stamina.BOW_DODGE_COST)) < 1e-3);
        s.serverSettle(25);
        s.server("⭐ and no more", sc -> sc.check("its stamina is coming back: " + stamina(sc.player(WIELDER)),
                stamina(sc.player(WIELDER)) > Stamina.MAX - Stamina.BOW_DODGE_COST));
        whereAIs(s, -1, 0, 3.3, DODGE_TICK);
        s.allClients("⭐ the dodge and nothing else", b -> b.check("its take",
                ctx -> played(ctx, List.of(BowMoves.DODGE_MONTAGE))));
    }

    /** B strikes A as A begins to dodge; A shoots back, and A's echo with it. */
    private void dodgedAsItLands(MPScenarioBuilder s) {
        fromTheStart(s);
        s.allClients("watch the way A goes", b -> b.step("watch",
                ctx -> BladeMpClient.watch(ctx, PATH, WIELDER_NAME, STRUCK_NAME)));
        s.client(WIELDER, "A dodges back", b -> b.step("press", ctx -> BladeMpClient.press(DODGE, true)));
        float[] taken = {-1};
        s.timeoutMs(3_000).serverWaitUntil("B strikes as it begins", sc -> {
            ServerPlayer a = sc.player(WIELDER);
            if (!AbilitySystems.of(a).hasTag(BowMoves.DODGING_JUST)) {
                return false;
            }
            float before = a.getHealth();
            a.invulnerableTime = 0;
            a.hurt(a.damageSources().playerAttack(sc.player(STRUCK)), 4f);
            taken[0] = before - a.getHealth();
            return true;
        });
        s.server("⭐ none of it", sc -> sc.check("A took " + taken[0], taken[0] == 0f));
        s.client(WIELDER, "A strikes back as it sees it may", b -> {
            b.step("let go", ctx -> BladeMpClient.press(DODGE, false));
            b.timeoutMs(2_000).waitUntil("⭐ the counter is open",
                    ctx -> StarBowComponent.of(BladeMpClient.self(ctx)).mayCounter());
            b.ticks(8);
            tap(b, SHOOT);
        });
        s.timeoutMs(5_000).serverWaitUntil("⭐ B took both on the server", sc -> blows.size() >= 2);
        s.serverSettle(40);
        landed(s, List.of(BowMoves.COUNTER_DAMAGE, BowMoves.COUNTER_DAMAGE * BowMoves.ECHO_SHARE));
        whereAIs(s, 0, -1, 3, PHASE_TICK);
        s.allClients("⭐ A's arrow and the echo's here, on B, the echo gone", b -> b
                .check("arrows", ctx -> onB(ctx, 2))
                .check("one echo", ctx -> BowMpClient.sent(ctx, WATCH, StarEchoComponent.class).size() == 1
                        && BowMpClient.nothingLeft(ctx, StarEchoComponent.class))
                .check("the phase and the counter", ctx -> {
                    List<String> seen = BowMpClient.takes(ctx, WATCH);
                    ctx.log("A's takes " + seen);
                    return seen.containsAll(List.of(BowMoves.PHASE_MONTAGE, BowMoves.COUNTER_MONTAGE));
                }));
    }

    /** One arrow, thirteen that come down on B. */
    private void hunt(MPScenarioBuilder s) {
        fromTheStart(s);
        s.client(WIELDER, "A hunts B", b -> tap(b, HUNT));
        s.timeoutMs(8_000).serverWaitUntil("⭐ B took thirteen on the server",
                sc -> blows.size() >= StarHuntComponent.RAYS);
        s.serverSettle(40);
        s.server("⭐ and no more", sc -> sc.check("the blows " + blows, blows.size() == StarHuntComponent.RAYS
                && Math.abs(sum() - (12 * BowMoves.STAR_DAMAGE + BowMoves.CROWN_DAMAGE)) < 0.1));
        s.allClients("⭐ the hunt once here, and gone", b -> b
                .check("once", ctx -> BowMpClient.sent(ctx, WATCH, StarHuntComponent.class).size() == 1)
                .timeoutMs(5_000)
                .waitUntil("gone", ctx -> BowMpClient.nothingLeft(ctx, StarHuntComponent.class)));
    }

    /** The circle under B, and eighteen waves and the end in it. */
    private void rain(MPScenarioBuilder s) {
        fromTheStart(s);
        s.client(WIELDER, "A has it rain on B", b -> {
            tap(b, RAIN);
            b.ticks(6);
            tap(b, SHOOT);
        });
        s.timeoutMs(15_000).serverWaitUntil("⭐ B took each wave and the end on the server",
                sc -> blows.size() >= StarRainComponent.WAVES + 1);
        s.serverSettle(40);
        s.server("⭐ and no more", sc -> sc.check("the blows " + blows, blows.size() == StarRainComponent.WAVES + 1
                && Math.abs(sum() - (StarRainComponent.WAVES * BowMoves.RAIN_DAMAGE + BowMoves.VERDICT_DAMAGE)) < 0.1));
        s.allClients("⭐ the rain once here, on B, and gone", b -> b
                .check("once, under B", ctx -> {
                    List<Vec3> rains = BowMpClient.sent(ctx, WATCH, StarRainComponent.class);
                    ctx.log("the rain at " + rains);
                    return rains.size() == 1 && BowMpClient.off(b(ctx), rains.getFirst()) < 1;
                })
                .timeoutMs(8_000)
                .waitUntil("gone", ctx -> BowMpClient.nothingLeft(ctx, StarRainComponent.class)));
    }

    // ---- the pieces

    /** A looking at B, both at rest where they began, stamina full, no blow counted, each client watching. */
    private void fromTheStart(MPScenarioBuilder s) {
        s.client(WIELDER, "A at rest", b -> b.step("no keys", ctx -> {
                    BladeMpClient.letGoOfEverything(ctx);
                    BowMpClient.walk(ctx, false, false);
                })
                .timeoutMs(8_000)
                .waitUntil("at rest", ctx -> BowMpClient.atRest(BladeMpClient.self(ctx))));
        s.server("back at the start", sc -> {
            placeBoth(sc);
            AbilitySystems.of(sc.player(WIELDER)).attributes().setBase(AttributeSets.STAMINA, Stamina.MAX);
        });
        s.serverSettle(25);
        s.server("no blows yet", sc -> blows.clear());
        s.allClients("watch A from here", b -> b.step("watch", ctx -> {
            BladeMpClient.stopAll();
            BowMpClient.stopAll();
            BowMpClient.watch(ctx, WATCH, WIELDER_NAME);
        }));
    }

    private void landed(MPScenarioBuilder s, List<Float> wanted) {
        s.server("⭐ once each, nothing more", sc -> {
            boolean all = blows.size() == wanted.size();
            for (int i = 0; all && i < wanted.size(); i++) {
                all = Math.abs(blows.get(i) - wanted.get(i)) < 0.02f;
            }
            sc.check("the blows " + blows, all);
        });
    }

    private double sum() {
        return blows.stream().mapToDouble(each -> each).sum();
    }

    /**
     * That A went more than {@code least} blocks along {@code (x, z)}, never back and no tick by more than {@code
     * fastest}, to one place for everybody.
     */
    private static void whereAIs(MPScenarioBuilder s, double x, double z, double least, double fastest) {
        s.fetch(A_ON_THE_SERVER, "where the server has A", String.class, sc -> at(sc.player(WIELDER)));
        s.allClients("⭐ A went there and never back", b -> b.timeoutMs(5_000)
                .waitUntil("where the server has A", ctx -> distance(
                                ctx.get(A_ON_THE_SERVER), at(BladeMpClient.playerNamed(ctx, WIELDER_NAME)))
                        < 0.05)
                .step("stop watching", ctx -> BladeMpClient.stopWatching(ctx, PATH))
                .check("carried on each tick", ctx -> {
                    double[] went = BladeMpClient.went(ctx, PATH, x, z);
                    ctx.log(String.format(Locale.ROOT,
                            "over %d tick(s) A went %.2f, at most %.3f back in a tick, at most %.3f in one",
                            (int) went[3], went[0], went[1], went[2]));
                    return went[0] > least && went[1] < 0.01 && went[2] < fastest;
                }));
    }

    private static boolean onB(TestContext ctx, int arrows) {
        List<Double> off = BowMpClient.sent(ctx, WATCH, StarArrowComponent.class).stream()
                .map(each -> BowMpClient.off(b(ctx), each))
                .toList();
        ctx.log("arrows ended so far from B: " + off);
        return off.size() == arrows && off.stream().allMatch(each -> each < ON_B);
    }

    private static boolean played(TestContext ctx, List<String> takes) {
        List<String> seen = BowMpClient.takes(ctx, WATCH);
        ctx.log("A's takes " + seen);
        return seen.equals(takes);
    }

    @Nullable
    private static Entity b(TestContext ctx) {
        return BladeMpClient.playerNamed(ctx, STRUCK_NAME);
    }

    private static void tap(ScenarioBuilder b, KeySpec key) {
        b.step("press", ctx -> BladeMpClient.press(key, true));
        b.ticks(2);
        b.step("let go", ctx -> BladeMpClient.press(key, false));
    }

    private static boolean given(@Nullable Entity body) {
        AbilitySystemComponent system = body == null ? null : AbilitySystems.of(body);
        return system != null
                && system.abilityNamed(BowMoves.SHOOT) != null
                && ESEntityRuntime.instance(body, HeldWeapons.MOUNT) != null;
    }

    private static float stamina(Entity body) {
        return AbilitySystems.of(body).attributes().current(AttributeSets.STAMINA);
    }

    // ---- the fixtures

    private void prepare(ServerContext sc) {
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
        a.getInventory().setItem(BOW_SLOT, new ItemStack(CinderfallItems.XINGQI.get()));
        a.getInventory().setItem(EMPTY_SLOT, ItemStack.EMPTY);
        ServerPlayer b = sc.player(STRUCK);
        // stands where it is struck: what is measured is the blows, not how far they push
        knockbackResistance = b.getAttribute(Attributes.KNOCKBACK_RESISTANCE).getBaseValue();
        b.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        Consumer<LivingDamageEvent.Post> listener = event -> {
            if (event.getEntity() == b) {
                blows.add(event.getNewDamage());
                b.setHealth(b.getMaxHealth());
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, listener);
        ear = listener;
        placeBoth(sc);
    }

    private void clear(ServerContext sc) {
        Consumer<LivingDamageEvent.Post> listener = ear;
        if (listener != null) {
            NeoForge.EVENT_BUS.unregister(listener);
            ear = null;
        }
        sc.player(WIELDER).getInventory().setItem(BOW_SLOT, ItemStack.EMPTY);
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
    }

    /** A looking south, B on A's crosshair looking back at A; both at rest. */
    private static void placeBoth(ServerContext sc) {
        ServerLevel level = sc.server().overworld();
        place(sc.player(WIELDER), level, X, Z, 0f);
        place(sc.player(STRUCK), level, X - StarBowComponent.SHOULDER.x, Z + AHEAD, 180f);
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
        return new Vec3(Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]))
                .distanceTo(new Vec3(Double.parseDouble(q[0]), Double.parseDouble(q[1]), Double.parseDouble(q[2])));
    }
}
