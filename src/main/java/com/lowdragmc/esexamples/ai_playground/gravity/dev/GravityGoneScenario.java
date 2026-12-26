package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.arena;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.clientArena;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.kit;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.place;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.stands;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.up;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.esexamples.ai_playground.gravity.test.Footing;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * What the game leaves behind: something in hand before it is in hand after it, the music is back whatever was done to the
 * sound meanwhile, and who is called out of a turned room stands upright where they were called, near and far.
 */
@LDLRegisterClient(
        name = "es_examples_gravity_gone",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class GravityGoneScenario implements UIScenario {

    private static final String ROOM = "gravity.room";
    private static final String BEFORE = "gravity.before";
    private static final String THERE = "gravity.there";
    private static final String ROOF = "gravity.roof";

    /** Beside those of the guns. */
    private static final int SLOT = 6;

    private static final int NEAR = 40;
    /** Further than any server ticks. */
    private static final int FAR = 640;

    /** Hears the room's five loops begin. */
    private static final class Ear implements SoundEventListener {

        private static final List<String> LOOPS = List.of("music_calm", "music_fight", "music_danger", "room_loop", "gust_loop");

        private record Loop(String name, long tick, SoundInstance sound) {

            /** Whether it goes on, however softly. */
            boolean goesOn() {
                return Minecraft.getInstance().getSoundManager().isActive(sound)
                        && !(sound instanceof TickableSoundInstance ticks && ticks.isStopped());
            }
        }

        /** Since {@link #listenAnew}. */
        final List<Loop> begun = new ArrayList<>();
        /** The last that began before. */
        final List<Loop> earlier = new ArrayList<>();

        void listenAnew() {
            if (!begun.isEmpty()) {
                earlier.clear();
                earlier.addAll(begun);
                begun.clear();
            }
        }

        @Override
        public void onPlaySound(SoundInstance sound, WeighedSoundEvents event, float range) {
            var at = sound.getLocation();
            if (at.getNamespace().equals(GravityExample.NS) && LOOPS.contains(at.getPath())) {
                begun.add(new Loop(at.getPath(), Minecraft.getInstance().level.getGameTime(), sound));
            }
        }

        boolean hasAll() {
            return begun.size() >= LOOPS.size();
        }

        /** Each once, all in one tick, and those heard that are heard while nothing comes. */
        static boolean areTogether(List<Loop> loops) {
            return loops.size() == LOOPS.size()
                    && loops.stream().map(Loop::name).distinct().count() == LOOPS.size()
                    && loops.stream().map(Loop::tick).distinct().count() == 1
                    && loops.stream().allMatch(Loop::goesOn)
                    && isHeard(loops, "music_calm")
                    && isHeard(loops, "room_loop");
        }

        static boolean isHeard(List<Loop> among, String name) {
            return among.stream().anyMatch(loop -> loop.name.equals(name) && loop.goesOn() && loop.sound.getVolume() > 0.1f);
        }

        @Override
        public String toString() {
            return "begun " + say(begun) + ", before that " + say(earlier);
        }

        private static List<String> say(List<Loop> loops) {
            return loops.stream()
                    .map(loop -> loop.name + " from " + loop.tick + (loop.goesOn() ? " at " + loop.sound.getVolume() : " is over"))
                    .toList();
        }
    }

    private final Ear ear = new Ear();
    private final Map<SoundSource, Double> volumes = new EnumMap<>(SoundSource.class);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "gravity")
                .scenarioTimeoutMs(300_000)
                .defaultTimeoutMs(20_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("listen", ctx -> {
            ear.begun.clear();
            ear.earlier.clear();
            ctx.mc().getSoundManager().addListener(ear);
            for (SoundSource source : new SoundSource[] {SoundSource.MASTER, SoundSource.RECORDS, SoundSource.AMBIENT, SoundSource.BLOCKS}) {
                var option = ctx.mc().options.getSoundSourceOptionInstance(source);
                volumes.put(source, option.get());
                // on, but not for who sits beside it
                option.set(source == SoundSource.MASTER ? 0.1 : 1.0);
            }
        });
        s.teardown("listen no more", ctx -> {
            ctx.mc().getSoundManager().removeListener(ear);
            volumes.forEach((source, volume) -> ctx.mc().options.getSoundSourceOptionInstance(source).set(volume));
        });
        s.teardown("keys", ctx -> ClientKeys.clearOverrides());
        s.teardownServer("the room", sc -> sc.<Entity>get(GravityStagehand.ARENA).discard());

        GravityStagehand.room(s);
        s.server("something in the seventh slot", sc -> {
            sc.put(ROOM, sc.<Entity>get(GravityStagehand.ARENA).getUUID());
            sc.put(BEFORE, sc.player().position());
            sc.player().getInventory().setItem(SLOT, new ItemStack(Items.CLOCK));
        });
        s.step("take it in hand", ctx -> ctx.requirePlayer().getInventory().selected = SLOT);
        s.waitUntil("a clock in hand", ctx -> ctx.requirePlayer().getMainHandItem().is(Items.CLOCK));
        s.waitUntilServer("on the server too", sc -> hasTheClock(sc.player()));
        s.waitMs(500).screenshot("slot_before");
        GravityStagehand.enter(s);
        s.check("the first gun in hand", ctx -> ctx.requirePlayer().getInventory().selected == 0 && kit(ctx).weapon() == Weapon.PULSE);
        s.checkServer("on the server too", sc -> sc.player().getInventory().selected == 0);
        s.waitMs(700).screenshot("slot_in_the_room");

        music(s);

        leave(s);
        s.ticks(10).check("the clock in hand", ctx -> hasTheClock(ctx.requirePlayer()));
        s.checkServer("on the server too", sc -> hasTheClock(sc.player()));
        s.waitMs(500).screenshot("slot_after");
        s.waitMs(1500).check("no music out here", ctx -> {
            ctx.log(ear.toString());
            return ear.begun.stream().noneMatch(Ear.Loop::goesOn);
        });

        // first: a world closed soon after someone came back from far away never finishes unloading those chunks
        calledAway(s, "far", Side.WEST, FAR);
        comeBack(s);
        calledAway(s, "near", Side.CEILING, NEAR);
        comeBack(s);
        s.server("a roof there", sc -> {
            sc.put(ROOF, ground(sc, NEAR).above(8));
            roof(sc, Blocks.STONE);
        });
        calledAway(s, "roof", Side.CEILING, NEAR);
        s.server("and none", sc -> roof(sc, Blocks.AIR));
        comeBack(s);
        GravityStagehand.enter(s);
        s.check("a new game, on the floor", ctx -> clientArena(ctx).down() == Side.FLOOR && clientArena(ctx).phase() == Match.Phase.READY);
        leave(s);
    }

    /** Goes on through everything that makes Minecraft drop it. */
    private void music(ScenarioBuilder s) {
        s.server("nothing comes", sc -> GravityStagehand.round(sc).match().stop());
        again(s, "as they came in");

        s.step("the sound begins afresh, as on another device", ctx -> {
            ear.listenAnew();
            ctx.mc().getSoundManager().reload();
        });
        again(s, "after that");

        // which stops what is at nothing just then
        volume(s, SoundSource.BLOCKS, 0.5);
        s.waitMs(1500).check("another volume is nothing to the music: all of it goes on, and nothing begins again", ctx -> {
            ctx.log(ear.toString());
            return ear.begun.isEmpty() && Ear.areTogether(ear.earlier);
        });

        volume(s, SoundSource.RECORDS, 0);
        s.waitMs(1500).check("the room is heard on without the music, and nothing begins again", ctx -> {
            ctx.log(ear.toString());
            return ear.begun.isEmpty() && Ear.isHeard(ear.earlier, "room_loop");
        });
        volume(s, SoundSource.RECORDS, 1);
        again(s, "after its volume was at nothing");

        volume(s, SoundSource.MASTER, 0);
        s.waitMs(800).check("nothing begins in the silence", ctx -> ear.begun.isEmpty());
        volume(s, SoundSource.MASTER, 0.1);
        again(s, "after all of it was silent");
    }

    private void again(ScenarioBuilder s, String when) {
        s.waitUntil("the music, " + when, ctx -> ear.hasAll());
        s.waitMs(1500).check("all of it together and once, " + when, ctx -> {
            ctx.log(ear.toString());
            return Ear.areTogether(ear.begun);
        });
    }

    private void volume(ScenarioBuilder s, SoundSource source, double to) {
        s.step("the volume of " + source.getName() + " at " + to, ctx -> {
            ear.listenAnew();
            ctx.mc().options.getSoundSourceOptionInstance(source).set(to);
        });
    }

    /** Taken {@code far} blocks off, as by a command, while on their feet on {@code side}. */
    private static void calledAway(ScenarioBuilder s, String name, Side side, int far) {
        GravityStagehand.enter(s);
        s.server("nothing comes", sc -> GravityStagehand.round(sc).match().stop());
        GravityStagehand.turnTo(s, side);
        s.waitUntil("on their feet on " + side, ctx -> up(ctx.requirePlayer()).dot(side.up()) > 0.999f
                && stands(ctx.requirePlayer())
                && Footing.isAt(place(ctx), side));
        s.waitMs(1000).screenshot("called_" + name + "_before");
        s.server("called " + far + " blocks away", sc -> {
            Vec3 there = Vec3.atBottomCenterOf(ground(sc, far));
            sc.put(THERE, there);
            sc.player().teleportTo(sc.level(), there.x, there.y, there.z, 0f, 0f);
        });
        s.waitUntil("without the kit", ctx -> kit(ctx) == null);
        s.waitUntil("on the ground", ctx -> ctx.level().isLoaded(ctx.requirePlayer().blockPosition()) && ctx.requirePlayer().onGround());
        s.waitMs(2000).check("where they were called, and still there", ctx -> isThere(ctx, ctx.requirePlayer()));
        s.check("upright, and so is the picture", ctx -> {
            var shown = ctx.mc().gameRenderer.getMainCamera().getUpVector();
            ctx.log("their up is " + up(ctx.requirePlayer()) + ", the picture's " + shown);
            return up(ctx.requirePlayer()).y > 0.999f && shown.y > 0.99f;
        });
        s.check("with the clock in hand", ctx -> hasTheClock(ctx.requirePlayer()));
        s.checkServer("the server has them there, as they were", sc -> {
            ServerPlayer player = sc.player();
            sc.log("at " + player.position() + ", called to " + sc.<Vec3>get(THERE));
            return player.position().distanceTo(sc.get(THERE)) < 1
                    && player.onGround()
                    && up(player).y > 0.999f
                    && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                    && ESEntityRuntime.find(player, KitComponent.class) == null
                    && hasTheClock(player);
        });
        s.screenshot("called_" + name);
    }

    /** The lowest free block {@code far} blocks off. */
    private static BlockPos ground(ServerContext sc, int far) {
        Vec3 from = arena(sc).origin();
        BlockPos column = BlockPos.containing(from.x - far, from.y, from.z);
        // or there is no ground to ask for
        sc.level().getChunk(column);
        return column.atY(sc.level().getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()));
    }

    /** Its edge over the place near the room: who is put there hanging has the way out beside it the nearest. */
    private static void roof(ServerContext sc, Block of) {
        BlockPos edge = sc.get(ROOF);
        for (BlockPos at : BlockPos.betweenClosed(edge.offset(-4, 0, -2), edge.offset(0, 0, 2))) {
            sc.level().setBlockAndUpdate(at, of.defaultBlockState());
        }
    }

    private static boolean isThere(TestContext ctx, Player player) {
        Vec3 off = player.position().subtract(ctx.<Vec3>get(THERE));
        ctx.log("off by " + off);
        return off.horizontalDistance() < 1 && Math.abs(off.y) < 0.2;
    }

    /** Before the wall again, and nobody is in the room. */
    private static void comeBack(ScenarioBuilder s) {
        s.server("back before the wall", sc -> {
            Vec3 at = sc.get(BEFORE);
            sc.player().teleportTo(sc.level(), at.x, at.y, at.z, 180f, 0f);
        });
        s.waitUntil("the room is there", ctx -> clientArena(ctx) != null && ctx.requirePlayer().onGround());
        // another one, if its chunk was away
        s.waitUntilServer("on the server too", sc -> sc.level().getEntity(sc.<UUID>get(ROOM)) != null);
        s.server("take that", sc -> sc.put(GravityStagehand.ARENA, sc.level().getEntity(sc.<UUID>get(ROOM))));
        s.waitUntilServer("nobody plays in it", sc -> arena(sc) != null && arena(sc).roundOrNull() == null);
        s.ticks(20);
    }

    private static void leave(ScenarioBuilder s) {
        s.step("the key to leave", ctx -> ClientKeys.hold(KeySpec.raw("key.keyboard.x"), 1f));
        s.ticks(2).step("let go", ctx -> ClientKeys.clearOverrides());
        s.waitUntil("outside", ctx -> kit(ctx) == null);
    }

    private static boolean hasTheClock(Player player) {
        return player.getInventory().selected == SLOT && player.getMainHandItem().is(Items.CLOCK);
    }
}
