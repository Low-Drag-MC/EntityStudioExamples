package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.scene.ScenePlacement;
import com.lowdragmc.entitystudio.runtime.scene.ScenePlacing;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.DragonMoves.Attack;
import com.lowdragmc.esexamples.cinderfall.dev.DragonStage;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.OptionInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The dragon's fight as a client hears it, from its engine's end: the music through the whole of it — its lair's, its
 * entrance's with the landing on its beat, the fight's from the bar that one ends on, silence, the second phase's,
 * silence, the last — and every move of it with its wind-up, its strike and what it strikes, and no longer than it is
 * seen. Gone from in the middle and come back to, from afar, from another dimension and from the dead, with the resources
 * reloaded and the slider down and up again, the music is there as before.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_sounds",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BattleSoundsScenario implements UIScenario {

    private static final String PLACED = "sounds.placed";
    private static final String START = "sounds.start";
    private static final String DIFFICULTY = "sounds.difficulty";
    private static final String HEALTH = "sounds.health";
    private static final String HEARD = "sounds.heard";
    private static final String SLIDER = "sounds.slider";
    private static final String MUTING = "sounds.muting";

    private static final String LAIR = "music.lair";
    private static final String ENTRANCE = "music.entrance";
    private static final String FIGHT = "music.fight";
    private static final String ABLAZE = "music.fight_ablaze";
    private static final String VICTORY = "music.victory";
    private static final List<String> MUSIC = List.of(LAIR, ENTRANCE, FIGHT, ABLAZE, VICTORY);

    private static final String BREATH = "dragon.breath_loop";
    /** What goes on for as long as something is seen, and must not beyond it. */
    private static final List<String> HELD = List.of(BREATH, "dragon.pyre_loop");

    /** Where in the entrance's music the whole orchestra comes in, seconds. */
    private static final float ON_ITS_BEAT = 14.15f;

    /**
     * A move, what is heard of it, in that order, and where somebody stands for it.
     *
     * @param ahead of its middle, where it looks
     * @param up    over the floor, for one it starts in the air
     */
    private record Move(Attack attack, double ahead, double up, List<String> heard) {

        static Move of(Attack attack, double ahead, String... heard) {
            return new Move(attack, ahead, 0, List.of(heard));
        }

        static Move inTheAir(Attack attack, double ahead, String... heard) {
            return new Move(attack, ahead, 9, List.of(heard));
        }
    }

    private static final List<Move> FIRST = List.of(
            Move.of(DragonMoves.BITE, 10, "growl", "bite", "hit_rend"),
            Move.of(DragonMoves.CLAW_LEFT, 7, "growl", "claw", "hit_rend"),
            Move.of(DragonMoves.CLAWS_RIGHT, 7, "growl", "claw", "claw"),
            Move.of(DragonMoves.TAIL_LEFT, -11, "growl", "tail", "hit_crush"),
            Move.of(DragonMoves.BREATH_LEFT, 14, "growl", "inhale", "breath_start", "breath_loop", "hit_fire",
                    "breath_end"),
            Move.of(DragonMoves.WINGS, 5, "growl", "wing_gust"),
            Move.of(DragonMoves.SNARL, 18, "snarl"),
            Move.of(DragonMoves.POUNCE, 14, "growl", "wing_flap", "stomp"),
            Move.of(DragonMoves.LEAP_BACK, 7, "growl", "wing_flap", "stomp"),
            Move.of(DragonMoves.TAKE_OFF, 14, "growl", "take_off", "wing_flap"),
            Move.inTheAir(DragonMoves.FIRE_RUN, 14, "inhale", "breath_start", "breath_loop", "breath_end"),
            Move.inTheAir(DragonMoves.DIVE, 14, "wing_flap", "roar", "dive", "landing_great"),
            // into the stone behind them, which breaks its poise
            Move.inTheAir(DragonMoves.LANCE, 14, "wing_flap", "roar", "lance", "crash"));

    private static final List<Move> SECOND = List.of(
            Move.of(DragonMoves.EMBER_RAIN, 14, "growl", "ember_cough", "ember_fall", "ember_cough"),
            Move.of(DragonMoves.PYRE, 14, "growl", "wing_flap", "stomp", "pyre_gather", "wing_gust", "pyre_breath",
                    "pyre_burst", "pyre_loop", "grumble"));

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "cinderfall")
                .scenarioTimeoutMs(600_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("listen", ctx -> ctx.put(HEARD, new SoundsHeard()));
        s.setGameMode(GameType.CREATIVE).server("put the scene down", sc -> {
            sc.put(START, sc.player().position());
            sc.put(DIFFICULTY, sc.server().getWorldData().getDifficulty());
            sc.put(HEALTH, sc.player().getAttribute(Attributes.MAX_HEALTH).getBaseValue());
            sc.server().setDifficulty(Difficulty.NORMAL, true);
            sc.player().getAbilities().flying = true;
            sc.player().onUpdateAbilities();
            BlockPos corner = sc.player().blockPosition().offset(-82, 40, -36);
            sc.put(PLACED, ScenePlacing.place(sc.level(), CinderfallExample.SCENE, corner, Rotation.NONE, Mirror.NONE));
        });
        s.timeoutMs(60_000).waitUntilServer("it is down", sc -> placing(sc).isDone());
        // away from it, it is to go on as it is: its world let go of, it would begin again asleep
        s.server("held loaded", sc -> hold(sc, true));
        s.server("to the gate, looked through", sc -> stand(sc, -26));
        s.timeoutMs(10_000).waitUntil("⭐ asleep: its lair's music, as loud as it gets", ctx -> volume(ctx, LAIR) == 1f);
        onlyOnce(s, LAIR);
        keptQuiet(s);

        s.step("listen anew", ctx -> heard(ctx).clear());
        s.server("in, to be fought", sc -> {
            DreadmawGameTest.canBeFought(sc.player());
            stand(sc, -23.5);
        });
        s.timeoutMs(10_000).waitUntil("⭐ its entrance's music", ctx -> volume(ctx, ENTRANCE) == 1f);
        s.checkServer("with its entrance", sc -> !Sequences.playing(sc.level()).isEmpty());
        // longer than the ticks a client makes up for: counted by those, the piece would end late and leave a silence
        s.step("a frame of a second and a half", ctx -> {
            try {
                Thread.sleep(1_500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        s.timeoutMs(40_000).waitUntil("⭐ then the fight's", ctx -> heard(ctx).count(FIGHT) == 1);
        s.step("⭐ on the beats it was cut to", ctx -> {
            told(ctx, "its entrance", heard(ctx).last(ENTRANCE));
            float landed = since(ctx, ENTRANCE, "dragon.landing_great");
            float bar = since(ctx, ENTRANCE, FIGHT);
            ctx.check("⭐ it lands as the whole orchestra comes in", Math.abs(landed - ON_ITS_BEAT) < 0.2f, ON_ITS_BEAT,
                    landed);
            ctx.check("⭐ the fight's comes in on its bar",
                    Math.abs(bar - CinderfallSounds.MUSIC_ENTRANCE_SECONDS) < 0.12f,
                    CinderfallSounds.MUSIC_ENTRANCE_SECONDS, bar);
            inOrder(ctx, "its entrance", List.of("grumble", "step", "roar", "take_off", "wing_flap", "dive",
                    "landing_great", "roar_great", "breath_start", "breath_loop", "breath_end"));
        });
        s.ticks(20);
        alone(s, FIGHT);
        // it may well begin the fight with a blow, and walk only after that
        s.timeoutMs(60_000).waitUntil("it has walked", ctx -> stepsAndPairs(ctx)[0] > 4);
        s.step("⭐ a foot comes down once, however aslant it walks", ctx -> {
            int[] steps = stepsAndPairs(ctx);
            // one pair can be: halfway between two walks each is as much of the pose as the other
            ctx.check("⭐ of its steps, those with another right on their heels", steps[1] <= 1, "at most one",
                    steps[1] + " of " + steps[0]);
        });

        s.server("nothing of its own from here", sc -> {
            DreadmawGameTest.standsStill(dragon(sc));
            abilities(sc).cancelAllAbilities(null);
        });
        FIRST.forEach(move -> move(s, move));
        cutShort(s);
        alone(s, FIGHT);
        onlyOnce(s, FIGHT);

        s.step("the resources reloaded: the engine lets go of all it plays", ctx -> ctx.mc().getSoundManager().reload());
        s.timeoutMs(5_000).waitUntil("⭐ it comes back in", ctx -> volume(ctx, FIGHT) == 1f);
        s.step("another mod that lets none of it through, and all let go again", ctx -> {
            Consumer<PlaySoundEvent> muting = event -> {
                if (event.getName().equals(ResourceLocation.parse(CinderfallSounds.id(FIGHT)).getPath())) {
                    event.setSound(null);
                }
            };
            NeoForge.EVENT_BUS.addListener(PlaySoundEvent.class, muting);
            ctx.put(MUTING, muting);
            heard(ctx).clear();
            ctx.mc().getSoundManager().reload();
        });
        s.ticks(90);
        s.check("⭐ tried once, and left at that", ctx -> heard(ctx).count(FIGHT) == 1);
        s.step("without that mod", BattleSoundsScenario::unmuted);
        s.step("the slider all the way down", ctx -> {
            OptionInstance<Double> slider = ctx.mc().options.getSoundSourceOptionInstance(SoundSource.MUSIC);
            ctx.put(SLIDER, slider.get());
            slider.set(0.0);
        });
        s.ticks(30);
        s.step("and up again", ctx -> {
            heard(ctx).clear();
            slider(ctx);
        });
        // not by its volume: the engine says that it is playing the one it dropped
        s.timeoutMs(5_000).waitUntil("⭐ it starts again", ctx -> heard(ctx).count(FIGHT) == 1);
        s.ticks(60);
        onlyOnce(s, FIGHT);

        kindles(s);
        SECOND.forEach(move -> move(s, move));
        alone(s, ABLAZE);

        s.server("away from there, out of its sight", sc -> {
            Vec3 at = middle(sc);
            sc.player().setGameMode(GameType.CREATIVE);
            sc.player().connection.teleport(at.x + 400, at.y, at.z, 0f, 0f);
        });
        s.timeoutMs(6_000).waitUntil("⭐ the music left behind", ctx -> volume(ctx, ABLAZE) == 0f);
        keptQuiet(s);
        s.timeoutMs(10_000).waitUntil("its body not known here any more", ctx -> bodies(ctx) == 0);
        s.step("listen anew", ctx -> heard(ctx).clear());
        s.server("back", sc -> stand(sc, -14));
        s.timeoutMs(20_000).waitUntil("⭐ and in the middle of it again, as whoever comes late is",
                ctx -> volume(ctx, ABLAZE) == 1f);
        alone(s, ABLAZE);

        s.server("into another dimension", sc -> {
            ServerPlayer player = sc.player();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(sc.server().getLevel(Level.NETHER), 0, 140, 0, 0f, 0f);
        });
        s.timeoutMs(20_000).waitUntil("there", ctx -> ctx.level() != null
                && ctx.level().dimension() == Level.NETHER && ctx.mc().screen == null);
        s.check("⭐ none of it there", ctx -> MUSIC.stream().allMatch(name -> volume(ctx, name) == 0f));
        s.step("listen anew", ctx -> heard(ctx).clear());
        s.ticks(30);
        s.check("⭐ nor started", ctx -> MUSIC.stream().allMatch(name -> heard(ctx).count(name) == 0));
        s.server("back", sc -> {
            Vec3 at = middle(sc);
            sc.player().teleportTo(sc.server().overworld(), at.x, at.y + 0.05, at.z - 14, 0f, 0f);
            DreadmawGameTest.canBeFought(sc.player());
            stand(sc, -14);
        });
        s.timeoutMs(20_000).waitUntil("⭐ in the middle of it again", ctx -> volume(ctx, ABLAZE) == 1f);
        alone(s, ABLAZE);

        s.server("the player dies", sc -> sc.player().hurt(sc.level().damageSources().genericKill(), Float.MAX_VALUE));
        s.timeoutMs(5_000).waitUntil("dead", ctx -> !ctx.mc().player.isAlive());
        s.timeoutMs(5_000).waitUntil("⭐ the music stops", ctx -> volume(ctx, ABLAZE) == 0f);
        s.step("up again", ctx -> {
            ctx.mc().player.respawn();
            ctx.mc().setScreen(null);
        });
        s.timeoutMs(20_000).waitUntil("alive", ctx -> ctx.mc().player != null && ctx.mc().player.isAlive());
        s.server("back to it", sc -> {
            DreadmawGameTest.canBeFought(sc.player());
            stand(sc, -14);
        });
        s.timeoutMs(20_000).waitUntil("⭐ and it is there again", ctx -> volume(ctx, ABLAZE) == 1f);

        dies(s);

        s.teardown("the ear, the slider", ctx -> {
            slider(ctx);
            unmuted(ctx);
            SoundsHeard heard = ctx.get(HEARD);
            if (heard != null) {
                heard.close();
            }
        });
        s.teardownServer("the scene, the player as they were", sc -> {
            hold(sc, false);
            placing(sc).join().loaded(sc.level(), each -> true).forEach(Entity::discard);
            placing(sc).join().release();
            sc.server().setDifficulty(sc.get(DIFFICULTY), true);
            ServerPlayer player = sc.player();
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(sc.get(HEALTH));
            player.setHealth(player.getMaxHealth());
            player.clearFire();
            player.setGameMode(GameType.CREATIVE);
            Vec3 start = sc.get(START);
            player.connection.teleport(start.x, start.y, start.z, 0f, 0f);
        });
    }

    private static void move(ScenarioBuilder s, Move move) {
        String name = move.attack().name();
        s.server(name + ": both in their places", sc -> {
            abilities(sc).cancelAllAbilities(null);
            StudioLivingEntity dragon = dragon(sc);
            Vec3 at = middle(sc);
            ESEntityRuntime.find(dragon, CharacterMovementComponent.class)
                    .queueNextMode(move.up() > 0 ? MovementModes.FLYING : MovementModes.WALKING);
            dragon.moveTo(at.x, at.y + move.up() + 0.02, at.z, 180f, 0f);
            dragon.setYBodyRot(180f);
            dragon.setDeltaMovement(Vec3.ZERO);
            sc.player().setHealth(sc.player().getMaxHealth());
            sc.player().clearFire();
            stand(sc, -move.ahead());
        });
        s.ticks(15);
        s.step("listen", ctx -> heard(ctx).clear());
        s.server(name, sc -> {
            AbilitySystemComponent system = abilities(sc);
            system.removeActiveEffectsWithGrantedTags(GameplayTagContainer.of(move.attack().cooldownTag()));
            sc.player().invulnerableTime = 0;
            sc.check(name + " starts", system.tryActivateAbility(system.abilityNamed(move.attack().id()).handle()));
        });
        s.timeoutMs(30_000).waitUntilServer("done", sc -> !abilities(sc).isAbilityActive(move.attack().id()));
        s.ticks(5);
        s.step("⭐ heard of " + name, ctx -> {
            told(ctx, name, heard(ctx).own().isEmpty() ? 0 : heard(ctx).own().getFirst().at());
            inOrder(ctx, name, move.heard());
            ctx.check("⭐ from a place, all of it but the music", heard(ctx).own().stream()
                    .noneMatch(each -> each.sound().isRelative() && !each.id().getPath().startsWith("music.")));
            HELD.forEach(held -> ctx.check("⭐ over with it: " + held, volume(ctx, held) == 0f, 0f, volume(ctx, held)));
        });
    }

    /** Breathing fire, and stopped in the middle of it: what is heard of the fire stops as well. */
    private static void cutShort(ScenarioBuilder s) {
        s.server("on the floor, its poise mended", BattleSoundsScenario::onTheFloor);
        s.ticks(15);
        s.step("listen", ctx -> heard(ctx).clear());
        s.server("it breathes", sc -> {
            AbilitySystemComponent system = abilities(sc);
            system.removeActiveEffectsWithGrantedTags(
                    GameplayTagContainer.of(DragonMoves.BREATH_LEFT.cooldownTag()));
            sc.check("it starts", system.tryActivateAbility(system.abilityNamed(DragonMoves.BREATH_LEFT.id()).handle()));
        });
        s.timeoutMs(8_000).waitUntil("the fire heard", ctx -> heard(ctx).count(BREATH) == 1 && volume(ctx, BREATH) > 0f);
        s.server("stopped there", sc -> abilities(sc).cancelAllAbilities(null));
        s.timeoutMs(1_000).waitUntil("⭐ no longer heard", ctx -> volume(ctx, BREATH) == 0f);
        s.check("before its end", ctx -> heard(ctx).count("dragon.breath_end") == 0);
        s.ticks(10);
        s.check("⭐ nor again", ctx -> heard(ctx).count(BREATH) == 1 && volume(ctx, BREATH) == 0f);
    }

    private static void onTheFloor(ServerContext sc) {
        Vec3 at = middle(sc);
        abilities(sc).removeActiveEffectsWithGrantedTags(GameplayTagContainer.of(EsGameplayTags.STATE_POISE_BROKEN));
        abilities(sc).cancelAllAbilities(null);
        StudioLivingEntity dragon = dragon(sc);
        ESEntityRuntime.find(dragon, CharacterMovementComponent.class).queueNextMode(MovementModes.WALKING);
        dragon.moveTo(at.x, at.y + 0.02, at.z, 180f, 0f);
        stand(sc, -14);
    }

    private static void kindles(ScenarioBuilder s) {
        s.server("on the floor, its poise mended", BattleSoundsScenario::onTheFloor);
        s.ticks(15);
        s.step("listen", ctx -> heard(ctx).clear());
        s.server("it kindles", sc -> sc.check("it starts",
                abilities(sc).tryActivateAbility(abilities(sc).abilityNamed(DragonMoves.KINDLE_ID).handle())));
        s.timeoutMs(8_000).waitUntil("⭐ the fight's music dies down", ctx -> MUSIC.stream()
                .allMatch(name -> volume(ctx, name) == 0f));
        s.timeoutMs(8_000).waitUntil("⭐ the second phase's", ctx -> volume(ctx, ABLAZE) == 1f);
        s.timeoutMs(20_000).waitUntilServer("done", sc -> !abilities(sc).isAbilityActive(DragonMoves.KINDLE_ID));
        s.step("⭐ with the fire", ctx -> {
            told(ctx, "kindling", heard(ctx).own().getFirst().at());
            float burst = since(ctx, "dragon.kindle_burst", ABLAZE);
            ctx.check("⭐ as it bursts out of it", Math.abs(burst) <= 0.25f, 0, burst);
            ctx.check("⭐ out of silence", heard(ctx).over(ABLAZE) == 0f, 0f, heard(ctx).over(ABLAZE));
            inOrder(ctx, "kindling", List.of("grumble", "kindle_gather", "kindle_burst", "roar_fury"));
        });
    }

    private static void dies(ScenarioBuilder s) {
        s.step("listen", ctx -> heard(ctx).clear());
        s.server("the last blow", sc -> dragon(sc).hurt(sc.level().damageSources().genericKill(), Float.MAX_VALUE));
        s.timeoutMs(5_000).waitUntil("⭐ it dies", ctx -> heard(ctx).count("dragon.death") == 1);
        s.timeoutMs(5_000).waitUntil("⭐ silence", ctx -> MUSIC.stream().allMatch(name -> volume(ctx, name) == 0f));
        s.timeoutMs(20_000).waitUntil("⭐ and as it burns away, the last of its music", ctx -> volume(ctx, VICTORY) == 1f);
        s.step("⭐ together", ctx -> {
            told(ctx, "its death", heard(ctx).last("dragon.death"));
            float burns = since(ctx, "dragon.burn_away", VICTORY);
            ctx.check("⭐ begun with the fire", Math.abs(burns) <= 0.25f, 0, burns);
            inOrder(ctx, "its death", List.of("death", "fall_down", "burn_away"));
        });
        s.timeoutMs(20_000).waitUntil("its body gone", ctx -> bodies(ctx) == 0);
        s.ticks(40);
        s.check("⭐ the music goes on without it", ctx -> volume(ctx, VICTORY) == 1f);
        onlyOnce(s, VICTORY);
        s.server("away from there", sc -> {
            Vec3 at = middle(sc);
            sc.player().setGameMode(GameType.CREATIVE);
            sc.player().connection.teleport(at.x + 80, at.y, at.z, 0f, 0f);
        });
        s.timeoutMs(6_000).waitUntil("⭐ left behind", ctx -> volume(ctx, VICTORY) == 0f);
        keptQuiet(s);
    }

    /** That piece, and none of the others. */
    private static void alone(ScenarioBuilder s, String piece) {
        s.step("⭐ " + piece + " alone", ctx -> MUSIC.forEach(name -> ctx.check(name,
                volume(ctx, name) == (name.equals(piece) ? 1f : 0f), name.equals(piece) ? 1f : 0f, volume(ctx, name))));
    }

    private static void onlyOnce(ScenarioBuilder s, String piece) {
        s.check("⭐ started once: " + piece, ctx -> heard(ctx).count(piece) <= 1);
    }

    private static void keptQuiet(ScenarioBuilder s) {
        s.check("⭐ Minecraft's own keeps quiet", ctx -> ClientHooks.selectMusic(Musics.GAME, null) == null);
    }

    private static void inOrder(TestContext ctx, String what, List<String> expected) {
        int next = 0;
        for (SoundsHeard.Heard each : heard(ctx).own()) {
            if (next < expected.size() && each.id().getPath().equals("dragon." + expected.get(next))) {
                next++;
            }
        }
        ctx.check("⭐ " + what + ": " + expected, next == expected.size(), expected,
                next == expected.size() ? expected : "all up to " + expected.get(next));
    }

    /** What was heard, with the seconds since {@code from}, for whoever reads the log. */
    private static void told(TestContext ctx, String what, long from) {
        StringBuilder line = new StringBuilder();
        for (SoundsHeard.Heard each : heard(ctx).own()) {
            line.append(String.format(Locale.ROOT, " %s %.2f", each.id().getPath(), (each.at() - from) / 1000f));
        }
        ESExamples.LOGGER.info("[sounds] {}:{}", what, line);
    }

    /** How many of its steps were heard, and how many of those within a sixth of a second of the one before. */
    private static int[] stepsAndPairs(TestContext ctx) {
        int steps = 0;
        int pairs = 0;
        long before = 0;
        for (SoundsHeard.Heard each : heard(ctx).own()) {
            if (each.id().getPath().equals("dragon.step")) {
                pairs += each.at() - before < 160 ? 1 : 0;
                before = each.at();
                steps++;
            }
        }
        return new int[] {steps, pairs};
    }

    private static float since(TestContext ctx, String from, String to) {
        return (heard(ctx).last(to) - heard(ctx).last(from)) / 1000f;
    }

    private static SoundsHeard heard(TestContext ctx) {
        return ctx.get(HEARD);
    }

    private static float volume(TestContext ctx, String name) {
        return heard(ctx).volume(name);
    }

    private static void slider(TestContext ctx) {
        Double was = ctx.get(SLIDER);
        if (was != null) {
            ctx.mc().options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(was);
        }
    }

    private static void unmuted(TestContext ctx) {
        Consumer<PlaySoundEvent> muting = ctx.get(MUTING);
        if (muting != null) {
            NeoForge.EVENT_BUS.unregister(muting);
        }
    }

    private static int bodies(TestContext ctx) {
        int bodies = 0;
        for (Entity each : ctx.level().entitiesForRendering()) {
            bodies += each instanceof StudioLivingEntity body && DragonMoves.DREADMAW.equals(body.prefabRef()) ? 1 : 0;
        }
        return bodies;
    }

    private static CompletableFuture<ScenePlacement> placing(ServerContext sc) {
        return sc.get(PLACED);
    }

    private static Vec3 middle(ServerContext sc) {
        return placing(sc).join().anchor(DragonStage.MIDDLE).orElseThrow().pos();
    }

    private static void hold(ServerContext sc, boolean loaded) {
        ChunkPos.rangeClosed(new ChunkPos(BlockPos.containing(middle(sc))), 1)
                .forEach(each -> sc.level().setChunkForced(each.x, each.z, loaded));
    }

    /** South of the middle by so much, or north of it when less than nothing: it faces north. */
    private static void stand(ServerContext sc, double south) {
        Vec3 at = middle(sc);
        sc.player().getAbilities().flying = false;
        sc.player().onUpdateAbilities();
        sc.player().connection.teleport(at.x, at.y + 0.05, at.z + south, south < 0 ? 0f : 180f, -12f);
    }

    private static StudioLivingEntity dragon(ServerContext sc) {
        return (StudioLivingEntity) placing(sc).join().loaded(sc.level(), each -> each instanceof StudioLivingEntity body
                && DragonMoves.DREADMAW.equals(body.prefabRef())).getFirst();
    }

    private static AbilitySystemComponent abilities(ServerContext sc) {
        return AbilitySystems.of(dragon(sc));
    }
}
