package com.lowdragmc.esexamples.cinderfall.test.mp;

import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.preload.ESPreload;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.cinderfall.BladeEclipse;
import com.lowdragmc.esexamples.cinderfall.BladeFinish;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * The blade over the network: a dedicated server, A who wields it and B who stands in front of A and is struck. A taps
 * the string through, dashes to the right, goes through the blows a press starts by what A is doing, sends the skill's
 * crescents at B, and cuts a dragon down, by their keys.
 *
 * <p>What it holds the moves to: A's own client plays them at once and is never pulled back — each tick carries A on
 * along the way of the move, and A ends where the server has A; B sees A go through the same montages, with the same FX
 * on A, and A where the server has A; every blow lands once, on the server, and shows where it met B on both clients.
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
    private static final KeySpec GUARD = KeySpec.raw(BladeMoveAssets.GUARD_KEY);
    private static final KeySpec SKILL = KeySpec.raw(BladeEclipse.KEY);
    private static final int BLADE_SLOT = 0;
    private static final int EMPTY_SLOT = 1;
    /** Where in the dash its turn is over, seconds into its montage. */
    private static final float TURNED = BladeMoveAssets.DASH_TURN_UNTIL;

    private static final String WATCH = "blade.watch";
    private static final String A_ON_THE_SERVER = "blade.a_on_the_server";
    private static final String BURNT_FROM = "blade.burnt_from";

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
        // while it loads a frame may last as long as a tap may
        s.allClients("what the blade plays loaded", b -> b.timeoutMs(30_000)
                .waitUntil("loaded", ctx -> ESPreload.client().isPreloaded(HeldWeapons.ZUIJIN)));
        s.client(WIELDER, "A holds the blade", b -> b.step("its slot", ctx -> BladeMpClient.select(ctx, BLADE_SLOT))
                .timeoutMs(15_000)
                .waitUntil("the moves given here", ctx -> given(BladeMpClient.self(ctx))));
        s.serverWaitUntil("and on the server", sc -> given(sc.player(WIELDER)));
        // the server lands a blow A's client reports only as far as its own copy of the blade has reached: the built-in
        // player is posed there while a montage plays, its own default
        s.client(STRUCK, "B has A, the blade in hand", b -> b.timeoutMs(10_000).waitUntil("worn", ctx -> {
            Entity a = BladeMpClient.playerNamed(ctx, WIELDER_NAME);
            return a != null
                    && ESEntityRuntime.instance(a, ESMount.BODY) != null
                    && ESEntityRuntime.instance(a, HeldWeapons.MOUNT) != null;
        }));
        s.serverSettle(20);
        s.serverWaitUntil("the blade drawn", sc -> !AbilitySystems.of(sc.player(WIELDER))
                .isAbilityActive(BladeMoves.DRAW));
        s.serverSettle(10);

        string(s);
        dash(s);
        choices(s);
        skill(s);
        finish(s);

        s.client(WIELDER, "A puts the blade away", b -> b.step("an empty slot",
                        ctx -> BladeMpClient.select(ctx, EMPTY_SLOT))
                .timeoutMs(5_000)
                .waitUntil("⭐ the moves go here", ctx -> !given(BladeMpClient.self(ctx))));
        s.serverWaitUntil("⭐ and on the server, the stamina staying with the blade still carried", sc ->
                !given(sc.player(WIELDER))
                        && AbilitySystems.of(sc.player(WIELDER)).attributes().has(AttributeSets.STAMINA));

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
            StudioLivingEntity left = dragon;
            if (left != null) {
                left.discard();
                dragon = null;
            }
            ServerPlayer a = sc.player(WIELDER);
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
        // a body put down is left up to 50° behind its view, and a blow turns it from there
        s.client(WIELDER, "A's body the way A looks", b -> b.step("straight", ctx -> {
            Player a = BladeMpClient.self(ctx);
            a.setYBodyRot(a.getYRot());
        }));
        s.allClients("watch A from here", b -> b.step("watch",
                ctx -> BladeMpClient.watch(ctx, WATCH, WIELDER_NAME, STRUCK_NAME)));
        List<String> string = Stream.of(BladeMoves.REND, BladeMoves.REVERSE, BladeMoves.WHIRL, BladeMoves.CRASH)
                .map(BladeMoves::montage)
                .toList();
        s.client(WIELDER, "A taps the string through, each press ahead of its blow", b -> {
            tap(b, ATTACK);
            for (int i = 0; i < string.size(); i++) {
                String blow = string.get(i);
                b.timeoutMs(3_000).waitUntil("blow " + (i + 1), ctx -> blow.equals(mine(ctx)));
                if (i < string.size() - 1) {
                    b.timeoutMs(3_000).waitUntil("into its window", ctx -> mineAt(ctx) >= 0.22f);
                    tap(b, ATTACK);
                }
            }
            b.timeoutMs(6_000).waitUntil("the string over", ctx -> mine(ctx).isEmpty()
                    && !AbilitySystems.of(BladeMpClient.self(ctx)).isAbilityActive(BladeMoves.MOVES));
        });
        s.timeoutMs(5_000).serverWaitUntil("⭐ B took five blows on the server", sc -> blows.size() >= 5);
        s.serverSettle(20);
        s.server("⭐ once each, the whirl's twice, nothing more", sc -> sc.check(
                "the blows " + blows,
                blows.equals(List.of(BladeMoves.REND_DAMAGE, BladeMoves.REVERSE_DAMAGE, BladeMoves.WHIRL_DAMAGE,
                        BladeMoves.WHIRL_DAMAGE, BladeMoves.CRASH_DAMAGE))));
        s.fetch(A_ON_THE_SERVER, "where the server has A", String.class, sc -> at(sc.player(WIELDER)));
        s.client(WIELDER, "⭐ A's own string, never pulled back", b -> b.step("stop watching",
                        ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("the four of them, nothing else",
                        ctx -> BladeMpClient.montages(ctx, WATCH).equals(string))
                .check("carried on south each tick, never back", ctx -> carriedOn(ctx, 0, 1, 0.5, 1.0))
                .check("the body facing south all along", ctx -> facing(ctx, 0f))
                .check("where the server has A", ctx -> atTheServers(ctx, BladeMpClient.self(ctx)))
                .check("the blade's FX here: a cleave each swing, no crack", ctx -> sawTheString(ctx)));
        s.client(STRUCK, "⭐ B saw the same string", b -> b.timeoutMs(5_000)
                .waitUntil("A where the server has A", ctx -> distance(
                                ctx.get(A_ON_THE_SERVER), at(BladeMpClient.playerNamed(ctx, WIELDER_NAME)))
                        < 0.05)
                .step("stop watching", ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("the same four", ctx -> {
                    List<String> seen = BladeMpClient.montages(ctx, WATCH);
                    ctx.log("seen " + seen.size() + " montage(s) on A: " + seen);
                    return seen.equals(string);
                })
                .check("A carried on south, never back", ctx -> carriedOn(ctx, 0, 1, 0.5, 1.0))
                .check("A's body facing south all along", ctx -> facing(ctx, 0f))
                .check("the blade's FX on A, and each blow where it met B", ctx -> sawTheString(ctx)));
    }

    // ---- the dash

    /** A holds D (the view's right, west), then dodges: the body turns west and dashes. */
    private void dash(MPScenarioBuilder s) {
        s.server("back at the start, stamina full", sc -> {
            placeBoth(sc);
            AbilitySystems.of(sc.player(WIELDER)).attributes().setBase(AttributeSets.STAMINA, Stamina.MAX);
        });
        s.serverSettle(20);
        s.client(WIELDER, "full here", b -> b.timeoutMs(3_000)
                .waitUntil("full", ctx -> stamina(BladeMpClient.self(ctx)) == Stamina.MAX));
        s.allClients("watch A from here", b -> b.step("watch",
                ctx -> BladeMpClient.watch(ctx, WATCH, WIELDER_NAME, STRUCK_NAME)));
        // the dodge reads the keys as they are this frame: D pressed with it, not ahead of it
        s.client(WIELDER, "A holds D and dodges, together", b -> b.step("hold D and press the dodge", ctx -> {
                    BladeMpClient.holdRight(ctx, true);
                    BladeMpClient.press(DODGE, true);
                })
                .ticks(2)
                .step("let go of it", ctx -> BladeMpClient.press(DODGE, false))
                .timeoutMs(2_000)
                .waitUntil("the dash", ctx -> BladeMoves.DASH_MONTAGE.equals(mine(ctx)))
                .check("⭐ paid for here as it starts",
                        ctx -> stamina(BladeMpClient.self(ctx)) == Stamina.MAX - Stamina.DODGE_COST));
        // a second before it comes back
        s.timeoutMs(1_000).serverWaitUntil("⭐ and on the server", sc ->
                Math.abs(stamina(sc.player(WIELDER)) - (Stamina.MAX - Stamina.DODGE_COST)) < 0.01f);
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
                .check("carried on west each tick, never back", ctx -> carriedOn(ctx, -1, 0, 4.0, DASH_TICK))
                .check("the body facing west from the turn's end on", ctx -> facing(ctx, 90f, TURNED))
                .check("where the server has A", ctx -> atTheServers(ctx, BladeMpClient.self(ctx)))
                .check("the dash's FX here", BladeMpScenario::sawTheDash));
        s.client(STRUCK, "⭐ B saw the same dash", b -> b.timeoutMs(5_000)
                .waitUntil("A where the server has A", ctx -> distance(
                                ctx.get(A_ON_THE_SERVER), at(BladeMpClient.playerNamed(ctx, WIELDER_NAME)))
                        < 0.05)
                .step("stop watching", ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("the dash", ctx -> BladeMpClient.montages(ctx, WATCH).equals(List.of(BladeMoves.DASH_MONTAGE)))
                .check("A carried on west, never back", ctx -> carriedOn(ctx, -1, 0, 4.5, DASH_TICK))
                .check("A's body facing west from the turn's end on", ctx -> facing(ctx, 90f, TURNED))
                .check("the dash's FX on A", BladeMpScenario::sawTheDash));
    }

    // ---- which blow a press starts, as both sides choose it

    /**
     * A strikes back out of a parry, lunges out of a dash, cuts in the air and lets a full charge go: each side chooses
     * the blow itself, from what it has A doing as the press arrives, and both choose the same.
     *
     * <p>A's body still stands facing west, as the dash left it, with B in front of A's view: the guard faces the view as
     * it is raised, in time for the parry.
     */
    private void choices(MPScenarioBuilder s) {
        s.server("face to face, no blows yet, stamina full", sc -> {
            placeBoth(sc);
            blows.clear();
            AbilitySystems.of(sc.player(WIELDER)).attributes().setBase(AttributeSets.STAMINA, Stamina.MAX);
        });
        s.serverSettle(20);
        s.client(WIELDER, "A raises the guard", b -> b.step("hold it", ctx -> BladeMpClient.press(GUARD, true)));
        float[] taken = {-1};
        s.timeoutMs(3_000).serverWaitUntil("B strikes as it is raised", sc -> {
            ServerPlayer a = sc.player(WIELDER);
            if (!AbilitySystems.of(a).hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW)) {
                return false;
            }
            float before = a.getHealth();
            a.hurt(a.damageSources().playerAttack(sc.player(STRUCK)), 4f);
            taken[0] = before - a.getHealth();
            return true;
        });
        s.server("⭐ parried", sc -> sc.check("A took " + taken[0], taken[0] == 0f));
        s.client(WIELDER, "A strikes back the moment it sees the parry", b -> {
            b.timeoutMs(3_000).waitUntil("the parry here",
                    ctx -> BladeMoves.ripostes(AbilitySystems.of(BladeMpClient.self(ctx))));
            tap(b, ATTACK);
        });
        bothPlay(s, BladeMoves.RIPOSTE);
        s.client(WIELDER, "the guard let go", b -> b.step("let go", ctx -> BladeMpClient.press(GUARD, false)));
        over(s);
        s.server("⭐ which strikes B once", sc -> sc.check(
                "the blows " + blows, blows.equals(List.of(BladeMoves.RIPOSTE_DAMAGE))));

        s.server("B out of the way", sc -> {
            placeBoth(sc);
            place(sc.player(STRUCK), sc.server().overworld(), X + 8, Z, 180f);
        });
        s.serverSettle(20);
        s.client(WIELDER, "A dashes ahead, and strikes in it", b -> {
            tap(b, DODGE);
            b.timeoutMs(2_000).waitUntil("in the dash", ctx -> BladeMoves.DASH_MONTAGE.equals(mine(ctx))
                    && mineAt(ctx) >= 0.1f);
            tap(b, ATTACK);
        });
        bothPlay(s, BladeMoves.LUNGE);
        over(s);

        s.client(WIELDER, "A jumps, and strikes in the air", b -> {
            b.step("jump", ctx -> BladeMpClient.holdJump(ctx, true));
            b.timeoutMs(2_000).waitUntil("a block up", ctx -> BladeMpClient.self(ctx).getY() > Y + 1);
            b.step("let go of it", ctx -> BladeMpClient.holdJump(ctx, false));
            tap(b, ATTACK);
        });
        bothPlay(s, BladeMoves.AIR);
        over(s);

        s.client(WIELDER, "A charges in full and lets go", b -> {
            b.step("hold the attack", ctx -> BladeMpClient.press(ATTACK, true));
            b.timeoutMs(6_000).waitUntil("full",
                    ctx -> BladeMoves.montage(BladeMoves.CHARGED).equals(mine(ctx)));
            b.ticks(5);
            b.step("let go", ctx -> BladeMpClient.press(ATTACK, false));
        });
        bothPlay(s, BladeMoves.FULL_DROP);
        over(s);
    }

    /** That {@code blow} is what A's own client plays, and the server. */
    private static void bothPlay(MPScenarioBuilder s, String blow) {
        String montage = BladeMoves.montage(blow);
        s.client(WIELDER, "⭐ the " + blow, b -> b.timeoutMs(2_000)
                .waitUntil("here", ctx -> montage.equals(mine(ctx))));
        s.timeoutMs(2_000).serverWaitUntil("⭐ the " + blow + " on the server too",
                sc -> montage.equals(AbilitySystems.of(sc.player(WIELDER)).getCurrentMontage()));
    }

    private static void over(MPScenarioBuilder s) {
        s.client(WIELDER, "played out", b -> b.timeoutMs(5_000).waitUntil("over", ctx -> mine(ctx).isEmpty()
                && !AbilitySystems.of(BladeMpClient.self(ctx)).isAbilityActive(BladeMoves.MOVES)));
        s.timeoutMs(3_000).serverWaitUntil("and there", sc -> !AbilitySystems.of(sc.player(WIELDER))
                .isAbilityActive(BladeMoves.MOVES));
    }

    // ---- the skill

    /**
     * Two crescents at B, some way off: each flies once on either client, A's as A lets it go, and strikes once on the
     * server, which has both after B, as A's client aimed them.
     */
    private void skill(MPScenarioBuilder s) {
        s.server("B some way off, stamina full, no blows yet", sc -> {
            placeBoth(sc);
            place(sc.player(STRUCK), sc.server().overworld(), X, Z + 8, 180f);
            AbilitySystems.of(sc.player(WIELDER)).attributes().setBase(AttributeSets.STAMINA, Stamina.MAX);
            blows.clear();
        });
        s.serverSettle(20);
        s.client(WIELDER, "full here", b -> b.timeoutMs(3_000)
                .waitUntil("full", ctx -> stamina(BladeMpClient.self(ctx)) == Stamina.MAX));
        s.allClients("watch A from here", b -> b.step("watch",
                ctx -> BladeMpClient.watch(ctx, WATCH, WIELDER_NAME, STRUCK_NAME)));
        s.client(WIELDER, "A's skill", b -> {
            tap(b, SKILL);
            b.timeoutMs(2_000).waitUntil("⭐ it plays here", ctx -> BladeEclipse.MONTAGE.equals(mine(ctx)));
        });
        s.timeoutMs(5_000).serverWaitUntil("⭐ the burst on B, on the server",
                sc -> blows.contains(BladeEclipse.BURST_DAMAGE));
        s.serverSettle(30);
        s.server("⭐ gone into twice, bitten in between, one burst", sc -> {
            int bites = Collections.frequency(blows, BladeEclipse.BITE_DAMAGE);
            sc.check("the blows " + blows, bites >= 1
                    && Collections.frequency(blows, BladeEclipse.PASS_DAMAGE) == 2
                    && Collections.frequency(blows, BladeEclipse.BURST_DAMAGE) == 1
                    && blows.size() == bites + 3);
        });
        s.fetch(A_ON_THE_SERVER, "where the server has A", String.class, sc -> at(sc.player(WIELDER)));
        s.allClients("⭐ two crescents here, no more, and gone", b -> b.timeoutMs(5_000)
                .waitUntil("gone", BladeMpClient::noCrescentsLeft)
                .step("stop watching", ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("two", ctx -> {
                    ctx.log("seen " + BladeMpClient.crescents(ctx, WATCH));
                    return BladeMpClient.crescents(ctx, WATCH) == BladeEclipse.CRESCENTS;
                })
                .check("the one montage", ctx -> BladeMpClient.montages(ctx, WATCH)
                        .equals(List.of(BladeEclipse.MONTAGE)))
                .check("carried on south, never back", ctx -> carriedOn(ctx, 0, 1, 0.5, 1.0)));
        s.client(WIELDER, "⭐ A stands where the server has A", b -> b
                .check("there", ctx -> atTheServers(ctx, BladeMpClient.self(ctx))));
        s.server("both back", BladeMpScenario::placeBoth);
        s.serverSettle(10);
    }

    // ---- the finish

    /**
     * A cuts a dragon down. A sees it through the sequence's cameras, is carried onto it by A's own client and stands
     * where the server has A; B, looking on, keeps B's own view and sees the two of them at it, and the body burn away.
     */
    private void finish(MPScenarioBuilder s) {
        s.server("a dragon before A, one blow from its end; B aside", sc -> {
            placeBoth(sc);
            ServerLevel level = sc.server().overworld();
            place(sc.player(STRUCK), level, X + 14, Z + 4, 90f);
            StudioLivingEntity it = StudioEntities.spawnLiving(level, DragonMoves.DREADMAW,
                    new Vec3(X, Y, Z + BEFORE_IT), new Quaternionf(), StudioEntities.Options.DEFAULT, null);
            dragon = it;
            sc.check("a dragon", it != null);
        });
        s.serverSettle(5);
        s.server("still on its feet", sc -> {
            ESEntityRuntime.find(dragon, StateTreeComponent.class).stopLogic("a test has it");
            AbilitySystemComponent system = AbilitySystems.of(dragon);
            system.cancelAbilitiesWithTags(GameplayTagContainer.of(DragonMoves.RESTS));
            system.attributes().setBase(AttributeSets.HEALTH, 1f);
        });
        s.allClients("the dragon here", b -> b.timeoutMs(20_000)
                .waitUntil("its body", BladeMpClient::dragonIsHere)
                .settleMs(1000));
        s.allClients("watch A from here", b -> b.step("watch",
                ctx -> BladeMpClient.watch(ctx, WATCH, WIELDER_NAME, STRUCK_NAME)));
        s.client(WIELDER, "A cuts it down", b -> tap(b, ATTACK));
        s.client(WIELDER, "⭐ A sees it through the sequence's cameras", b -> b.timeoutMs(5_000)
                .waitUntil("the view taken", ctx -> BladeMpClient.viewIsTheSequences())
                .timeoutMs(5_000)
                .waitUntil("the finish, both of them at it", BladeMpScenario::finishing));
        s.client(STRUCK, "⭐ B sees them at it, through B's own eyes", b -> b.timeoutMs(5_000)
                .waitUntil("the finish, both of them at it", BladeMpScenario::finishing)
                .check("B's own view", ctx -> !BladeMpClient.viewIsTheSequences()));
        s.timeoutMs(15_000).serverWaitUntil("⭐ it lies there, and burns", sc -> AbilitySystems.of(dragon)
                .hasTag(DragonMoves.BURNING_AWAY));
        s.fetch(BURNT_FROM, "since when", Long.class, sc -> sc.server().overworld().getGameTime());
        s.fetch(A_ON_THE_SERVER, "where the server has A", String.class, sc -> at(sc.player(WIELDER)));
        s.server("⭐ A has leapt onto it: before its neck, not where A struck from", sc -> {
            ServerPlayer a = sc.player(WIELDER);
            double off = a.position().subtract(dragon.position()).horizontalDistance();
            sc.log("A is " + off + " from the dragon's middle, " + (a.getZ() - Z) + " on from where A struck");
            sc.check("before its neck", off > 6 && off < 8.5 && a.getZ() - Z > 4);
        });
        s.client(WIELDER, "⭐ A stands where the server has A", b -> b.step("stop watching",
                        ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("there", ctx -> atTheServers(ctx, BladeMpClient.self(ctx)))
                .check("in one leap, never pulled back", ctx -> carriedOn(ctx, 0, 1, 4, LEAP_TICK)));
        s.client(STRUCK, "⭐ B has A there too, and the dragon burning", b -> b.step("stop watching",
                        ctx -> BladeMpClient.stopWatching(ctx, WATCH))
                .check("there", ctx -> atTheServers(ctx, BladeMpClient.playerNamed(ctx, WIELDER_NAME)))
                .timeoutMs(5_000)
                .waitUntil("as long as on the server", BladeMpScenario::burntAsOnTheServer));
        s.server("B far from it for a moment", sc -> place(sc.player(STRUCK), sc.server().overworld(), X + 400, Z, 90f));
        s.client(STRUCK, "it is not there for B", b -> b.timeoutMs(5_000)
                .waitUntil("gone", ctx -> BladeMpClient.dragon(ctx) == null));
        s.serverSettle(30);
        s.server("and back", sc -> place(sc.player(STRUCK), sc.server().overworld(), X + 14, Z + 4, 90f));
        s.client(STRUCK, "⭐ B comes upon it as far gone as it is", b -> b.timeoutMs(5_000)
                .waitUntil("as long as on the server", BladeMpScenario::burntAsOnTheServer));
        s.timeoutMs(10_000).serverWaitUntil("⭐ the dragon gone, A free", sc -> dragon.isRemoved()
                && !AbilitySystems.of(sc.player(WIELDER)).isAbilityActive(BladeFinish.ID));
        s.client(WIELDER, "⭐ A's view given back", b -> b.timeoutMs(5_000)
                .waitUntil("A's own", ctx -> !BladeMpClient.viewIsTheSequences()));
        s.server("both back", BladeMpScenario::placeBoth);
    }

    private static boolean burntAsOnTheServer(TestContext ctx) {
        return BladeMpClient.dragonHasBurnt(ctx, ctx.<Long>get(BURNT_FROM));
    }

    private static boolean finishing(TestContext ctx) {
        return BladeFinish.STRIKER_MONTAGE.equals(BladeMpClient.playing(
                        BladeMpClient.playerNamed(ctx, WIELDER_NAME)))
                && BladeFinish.DRAGON_MONTAGE.equals(BladeMpClient.playing(BladeMpClient.dragon(ctx)));
    }

    // ---- the pieces

    /** So far ahead of A the dragon's middle is, its jaws in the blade's reach. */
    private static final double BEFORE_IT = 5;
    /** The leap's fastest tick. */
    private static final double LEAP_TICK = 1.8;

    @Nullable
    private volatile StudioLivingEntity dragon;

    /** The dash's fastest tick is under a block. */
    private static final double DASH_TICK = 1.0;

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
     * more than a hundredth of a block, and no tick by more than {@code fastest} at all — what a correction from the
     * server would show as.
     */
    private static boolean carriedOn(TestContext ctx, double x, double z, double least, double fastest) {
        double[] went = BladeMpClient.went(ctx, WATCH, x, z);
        ctx.log(String.format(Locale.ROOT,
                "over %d tick(s) A went %.2f, at most %.3f back in a tick, at most %.3f in one", (int) went[3], went[0],
                went[1], went[2]));
        return went[0] > least && went[1] < 0.01 && went[2] < fastest;
    }

    /**
     * Whether A's body faced {@code yaw} (within a few degrees) every tick a montage played on it, on a watcher's
     * client too: the turn the move starts with reaches a watcher in the same packet as the montage.
     */
    private static boolean facing(TestContext ctx, float yaw) {
        return facing(ctx, yaw, 0f);
    }

    /** {@link #facing(TestContext, float)}, from {@code from} seconds into the montage on. */
    private static boolean facing(TestContext ctx, float yaw, float from) {
        float[] away = BladeMpClient.facedAway(ctx, WATCH, yaw, 3f, from);
        ctx.log(String.format(Locale.ROOT,
                "from %.2f s, A's body faced at most %.1f° away from %.0f°, more than 3° on %d of %d tick(s),"
                        + " from the tick %d of those",
                from, away[0], yaw, (int) away[1], (int) away[2], (int) away[3]));
        return away[1] == 0;
    }

    private static boolean atTheServers(TestContext ctx, @Nullable Entity a) {
        double off = distance(ctx.get(A_ON_THE_SERVER), at(a));
        ctx.log(String.format(Locale.ROOT, "A is %.4f from where the server has A", off));
        return off < 0.05;
    }

    private static boolean sawTheString(TestContext ctx) {
        ctx.log("seen " + BladeMpClient.fxSeen(ctx, WATCH));
        return BladeMpClient.fx(ctx, WATCH, "cleave") == 4
                && BladeMpClient.fx(ctx, WATCH, "sunder") == 0
                && BladeMpClient.onStruck(ctx, WATCH, BladeMoves.HIT_CUE) == 4
                && BladeMpClient.onStruck(ctx, WATCH, BladeMoves.HEAVY_HIT_CUE) == 1;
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
