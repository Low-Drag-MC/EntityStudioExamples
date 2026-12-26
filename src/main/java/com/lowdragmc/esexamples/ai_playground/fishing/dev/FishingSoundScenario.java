package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Change;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment.Type;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What is heard: every moment of the game by itself, the sea and the music by the weather, and nothing any more once one is out. */
@LDLRegisterClient(
        name = "es_examples_fishing_sound",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingSoundScenario implements UIScenario {

    private record Heard(String name, long tick, SoundInstance sound) {}

    /** What was begun, by what the sound engine says. */
    private static final class Ear implements SoundEventListener {
        final List<Heard> all = new ArrayList<>();

        @Override
        public void onPlaySound(SoundInstance sound, WeighedSoundEvents event, float range) {
            var at = sound.getLocation();
            all.add(new Heard(at.getNamespace().equals(FishingExample.NS) ? at.getPath() : at.toString(), Minecraft.getInstance().level.getGameTime(), sound));
        }

        long first(String name) {
            return since(name, 0);
        }

        long since(String name, long tick) {
            return all.stream().filter(one -> one.name.equals(name) && one.tick >= tick).mapToLong(Heard::tick).findFirst().orElse(-1);
        }

        boolean has(String name) {
            return first(name) >= 0;
        }

        /** Those of the example's that sound at this moment. */
        List<String> now() {
            return all.stream().filter(one -> !one.name.contains(":") && Minecraft.getInstance().getSoundManager().isActive(one.sound)).map(Heard::name).toList();
        }
    }

    private final Ear ear = new Ear();

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing")
                .scenarioTimeoutMs(240_000)
                .defaultTimeoutMs(20_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("listen", ctx -> ctx.mc().getSoundManager().addListener(ear));
        s.teardown("listen no more", ctx -> ctx.mc().getSoundManager().removeListener(ear));
        FishingStagehand.open(s, 5000);
        s.waitMs(1500).check("nothing of it a way off", ctx -> ear.now().isEmpty());
        FishingStagehand.enter(s);
        s.waitUntil("the sea", ctx -> ear.has("lap_loop"));
        s.check("the calm and the wild one from the same tick", ctx -> ear.first("lap_loop") == ear.first("waves_loop"));
        s.waitUntil("the music", ctx -> ear.has("music"));

        // one of each, at the jetty's end; one's own throw is heard at once, so that is another's
        for (Type type : Type.values()) {
            if (type != Type.LOST && type != Type.BREACH && type != Type.PLUCKED && type != Type.STROKE) {
                happens(s, type, type == Type.CAST || type == Type.PLOP ? 2 : 0, type == Type.CATCH ? Kind.PIKE.ordinal() | 256 : 0);
                hears(s, type.name().toLowerCase());
            }
        }
        s.check("a new kind", ctx -> ear.has("new_kind"));
        happens(s, Type.CATCH, 0, Kind.PIKE.ordinal() | 512);
        hears(s, "record");
        happens(s, Type.LOST, 0, 0);
        hears(s, "snaps");
        happens(s, Type.STROKE, 1, 1);
        hears(s, "stroke");
        FishingStagehand.press(s, "key.keyboard.b", "the album");
        hears(s, "page");
        s.closeScreen();
        s.step("another lure", ctx -> ctx.mc().player.getInventory().selected = 1);
        hears(s, "lure");

        // the reel, and a step in the wet
        s.server("rain", sc -> FishingStagehand.voyage(sc).weather = Change.still(0.4f));
        s.waitMs(800).step("look along the pier", ctx -> FishingStagehand.look(FishingStagehand.place().yaw(0f), 0f));
        s.step("walk", ctx -> FishingStagehand.walks(true, false, false, false)).waitMs(900).step("and stop", ctx -> FishingStagehand.walks(false, false, false, false));
        s.check("wet planks", ctx -> ear.has("wade"));

        // the storm
        s.server("the storm", sc -> FishingStagehand.voyage(sc).storm());
        hears(s, "storm_comes");
        hears(s, "music_storm");
        s.check("after the storm's own sound", ctx -> ear.first("music_storm") - ear.first("storm_comes") > 50);
        s.waitMs(3000).check("the calm tune is out", ctx -> !ear.now().contains("music"));

        // its leap: heard from under the water on, until it falls back
        FishingStagehand.board(s, 0);
        s.server("it comes up", sc -> {
            Voyage voyage = FishingStagehand.voyage(sc);
            voyage.boats[0].z = 30f;
            voyage.fishers[0].tackle.become(Tackle.State.FAST);
            voyage.old.at.set(7f, -7f, 30f);
            voyage.old.who = 0;
            voyage.old.boat = 0;
            voyage.old.phase = OldOne.Phase.DIVES;
        });
        hears(s, "breach");
        s.waitUntil("and down again", ctx -> ear.since("crash", ear.first("breach")) >= 0);
        s.check("as long after as its sound is", ctx -> Math.abs(ear.since("crash", ear.first("breach")) - ear.first("breach") - 46) <= 4);
        s.step("say how long", ctx -> System.out.println("EAR breach to crash " + (ear.since("crash", ear.first("breach")) - ear.first("breach"))));

        // the end
        s.server("the message", sc -> {
            Voyage voyage = FishingStagehand.voyage(sc);
            voyage.phase = Voyage.Phase.DAWN;
            voyage.since = 0;
            voyage.weather = Change.still(0f);
            voyage.news.add(new Moment(Type.PLUCKED, -1, 0, 1f, new Vector3f(1f, 0f, 20f)));
        });
        hears(s, "plucked");
        hears(s, "gives");
        hears(s, "dawn");
        hears(s, "won");
        s.closeScreen();
        hears(s, "music_dawn");
        s.check("the music out of the dawn", ctx -> Math.abs(ear.first("music_dawn") - ear.first("dawn") - 135) <= 4);
        // it may have begun before one went in, and is silenced then
        s.check("nothing of Minecraft's own music", ctx -> ear.all.stream().filter(one -> one.name.contains("minecraft:music")).noneMatch(
                one -> one.tick > ear.first("lap_loop") || Minecraft.getInstance().getSoundManager().isActive(one.sound)));
        s.step("say what was heard", ctx -> System.out.println("EAR " + ear.all.stream().map(Heard::name).distinct().toList() + "\nEAR now " + ear.now()));

        // out, near it, and off
        s.server("out of it", sc -> FishingStagehand.bottle(sc).act(sc.player(), Action.LEAVE, 0, 0f));
        s.server("close to the glass", sc -> {
            Vec3 by = FishingStagehand.bottle(sc).place().level(Bottle.RADIUS + 3f, 2f, 30f);
            sc.player().connection.teleport(by.x, by.y, by.z, 90f, 0f);
        });
        s.waitMs(2500).check("no music and no dawn out here", ctx -> ear.now().stream().noneMatch(name -> name.startsWith("music") || name.equals("dawn")));
        s.check("the sea is, a little", ctx -> ear.now().contains("lap_loop"));
        s.server("off", sc -> {
            Vec3 by = FishingStagehand.bottle(sc).place().level(Bottle.RADIUS + 22f, 2f, 30f);
            sc.player().connection.teleport(by.x, by.y, by.z, 90f, 0f);
        });
        s.waitMs(2500).check("nothing any more", ctx -> ear.now().isEmpty());
        FishingStagehand.enter(s);
        s.waitUntil("the sea again", ctx -> ear.now().contains("lap_loop"));
        s.server("the bottle is taken away", sc -> FishingStagehand.bottle(sc).hostEntity().discard());
        s.waitMs(2000).check("and all of it with it", ctx -> ear.now().isEmpty());
    }

    private void happens(ScenarioBuilder s, Type type, int who, int what) {
        s.server(type + " happens", sc -> FishingStagehand.voyage(sc).news.add(new Moment(type, who, what, 1f, new Vector3f(1f, 0f, 17f))));
    }

    private void hears(ScenarioBuilder s, String name) {
        s.waitUntil(name, ctx -> ear.has(name));
    }
}
