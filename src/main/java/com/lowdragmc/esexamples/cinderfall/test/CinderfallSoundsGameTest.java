package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.canBeFought;
import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.standsStill;
import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BattleMusicComponent;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.MusicStage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The example's sounds as files — every event with an entry, a file and a subtitle, every one named in an asset there —
 * and the music of the dragon's fight on the server: the stage each part of it is in ({@link BattleMusicComponent}).
 * What a client plays of it is {@link BattleSoundsScenario}'s to see.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class CinderfallSoundsGameTest {

    private static final String SILENCE = "";
    /** Where the number of channels is in an Ogg Vorbis file: in its first packet, after a page header of one segment. */
    private static final int CHANNELS_AT = 39;

    private CinderfallSoundsGameTest() {}

    /** An event with no entry is silent, an entry with no file as well, and one in stereo is not heard from a place. */
    @GameTest(template = "empty", batch = "cinderfall_sounds")
    @PrefixGameTestTemplate(false)
    public static void everySoundHasItsFiles(GameTestHelper helper) {
        JsonObject entries = json("sounds.json");
        JsonObject english = json("lang/en_us.json");
        JsonObject chinese = json("lang/zh_cn.json");
        assertEq(helper, "⭐ an entry for every event, and no other", events(), new TreeSet<>(entries.keySet()));
        Set<String> named = new TreeSet<>();
        for (String name : entries.keySet()) {
            JsonObject entry = entries.getAsJsonObject(name);
            boolean music = name.startsWith("music.");
            if (!music) {
                String subtitle = entry.get("subtitle").getAsString();
                assertTrue(helper, "⭐ its subtitle, in both languages: " + name,
                        english.has(subtitle) && chinese.has(subtitle));
            }
            assertTrue(helper, "⭐ something to play: " + name, !entry.getAsJsonArray("sounds").isEmpty());
            for (JsonElement each : entry.getAsJsonArray("sounds")) {
                JsonObject sound = each.getAsJsonObject();
                ResourceLocation file = ResourceLocation.parse(sound.get("name").getAsString());
                named.add(file.getPath());
                Path at = asset("sounds/" + file.getPath() + ".ogg");
                assertTrue(helper, "⭐ its file: " + name + ", " + file, Files.isRegularFile(at));
                assertEq(helper, "⭐ music in stereo, all else in mono: " + file, music ? 2 : 1, channels(at));
                assertEq(helper, "⭐ music read as it plays: " + file, music,
                        sound.has("stream") && sound.get("stream").getAsBoolean());
            }
        }
        Set<String> files = new TreeSet<>();
        Path root = asset("sounds");
        eachFile(root, (path, name) -> files.add(name.replaceFirst("\\.ogg$", "")));
        assertEq(helper, "⭐ no file that nothing plays", named, files);
        helper.succeed();
    }

    /** By name alone does a montage, a cue or a component say what it plays, and a wrong one is only silent. */
    @GameTest(template = "empty", batch = "cinderfall_sounds")
    @PrefixGameTestTemplate(false)
    public static void assetsNameSoundsThereAre(GameTestHelper helper) {
        Set<String> events = events();
        Set<String> played = new TreeSet<>();
        List<String> wrong = new ArrayList<>();
        eachFile(asset(""), (path, name) -> {
            if (!name.endsWith(".nbt") && !name.endsWith(".esprefab")) {
                return;
            }
            boolean mine = name.contains("dreadmaw") || name.contains("cinderfall_arena");
            sounds(nbt(path), sound -> {
                ResourceLocation id = ResourceLocation.tryParse(sound);
                if (id == null || mine && !id.getNamespace().equals(CinderfallExample.NS)) {
                    wrong.add(name + " plays " + sound);
                } else if (id.getNamespace().equals(CinderfallExample.NS)) {
                    played.add(id.getPath());
                    if (!events.contains(id.getPath())) {
                        wrong.add(name + " plays " + sound + ", which there is not");
                    }
                }
            });
        });
        assertEq(helper, "⭐ all of them there, the dragon's and the arena's all the example's own", List.of(), wrong);
        Set<String> unheard = events.stream()
                .filter(name -> name.startsWith("dragon.") || name.startsWith("arena.") || name.startsWith("music."))
                .filter(name -> !played.contains(name))
                .collect(Collectors.toCollection(TreeSet::new));
        assertEq(helper, "⭐ and every one of those played by something", Set.of(), unheard);
        helper.succeed();
    }

    /**
     * From asleep to burnt away: its lair's music, its entrance's for exactly as long as that is, the fight's; silence as
     * it kindles, the second phase's from the burst on; silence from the blow that kills it until it burns away.
     */
    @GameTest(template = "empty", batch = "cinderfall_music", timeoutTicks = 2000)
    @PrefixGameTestTemplate(false)
    public static void theMusicFollowsTheFight(GameTestHelper helper) {
        int[] part = {0, 0};
        int[] caught = {-1};
        DreadmawStageGameTest.onStage(helper, Rotation.NONE, (stage, t) -> {
            BattleMusicComponent music = ESEntityRuntime.find(stage.dragon(), BattleMusicComponent.class);
            AbilitySystemComponent system = AbilitySystems.of(stage.dragon());
            int now = t - part[1];
            String at = " (part " + part[0] + ", tick " + now + ")" + stage.told();
            boolean entering = !Sequences.playing(stage.level()).isEmpty();
            switch (part[0]) {
                case 0 -> {
                    if (now == 0) {
                        stage.put(20, 0);
                    }
                    if (now < 30) {
                        return false;
                    }
                    assertEq(helper, "⭐ asleep" + at, CinderfallSounds.MUSIC_LAIR, heard(music));
                    BattleMusicComponent.Ground ground = music.ground();
                    assertTrue(helper, "⭐ heard on its ground" + at, ground.holds(stage.player()));
                    stage.put(ground.radius() + 3, 0);
                    assertTrue(helper, "⭐ and no further than that" + at, !ground.holds(stage.player()));
                    stage.put(23, 0);
                    canBeFought(stage.player());
                }
                case 1 -> {
                    if (!entering) {
                        assertTrue(helper, "its entrance" + at, now < 10);
                        return false;
                    }
                }
                case 2 -> {
                    stage.player().setHealth(stage.player().getMaxHealth());
                    if (entering) {
                        if (now >= 2) {
                            assertEq(helper, "⭐ its entrance" + at, CinderfallSounds.MUSIC_ENTRANCE, heard(music));
                        }
                        return false;
                    }
                    // how long the fight's music lets the entrance's go on
                    float left = CinderfallSounds.MUSIC_ENTRANCE_SECONDS - now / 20f;
                    MusicStage fight = music.stages().getLast();
                    assertTrue(helper, "⭐ over a little before its music: " + left + at,
                            left > 0 && left < fight.waits());
                }
                case 3 -> {
                    if (now < 3) {
                        return false;
                    }
                    assertEq(helper, "⭐ the fight" + at, CinderfallSounds.MUSIC_FIGHT, heard(music));
                    standsStill(stage.dragon());
                    system.cancelAllAbilities(null);
                    stage.dragon().moveTo(stage.middle().x, stage.middle().y, stage.middle().z, stage.yaw(), 0f);
                    assertTrue(helper, "it kindles", system.tryActivateAbility(
                            system.abilityNamed(DragonMoves.KINDLE_ID).handle()));
                }
                case 4 -> {
                    boolean ablaze = system.hasTag(DragonMoves.ABLAZE);
                    if (ablaze && caught[0] < 0) {
                        caught[0] = now;
                    }
                    assertEq(helper, "⭐ silent until it burns" + at,
                            ablaze ? CinderfallSounds.MUSIC_FIGHT_ABLAZE : SILENCE, heard(music));
                    if (system.isAbilityActive(DragonMoves.KINDLE_ID)) {
                        return false;
                    }
                    assertTrue(helper, "⭐ which is in the middle of it: " + caught[0] + at,
                            caught[0] > 30 && caught[0] < now - 10);
                    stage.dragon().hurt(stage.dragon().damageSources().genericKill(), Float.MAX_VALUE);
                }
                case 5 -> {
                    boolean burning = system.hasTag(DragonMoves.BURNING_AWAY);
                    assertEq(helper, "⭐ silent until it burns away" + at,
                            burning ? CinderfallSounds.MUSIC_VICTORY : SILENCE, heard(music));
                    assertTrue(helper, "it dies" + at, now < 200 && system.hasTag(EsGameplayTags.STATE_DEAD));
                    return burning;
                }
                default -> {}
            }
            part[0]++;
            part[1] = t;
            return false;
        });
    }

    private static String heard(BattleMusicComponent music) {
        MusicStage now = music.stageNow();
        return now == null ? "none" : now.sound();
    }

    /** The example's own, by name. */
    private static Set<String> events() {
        return BuiltInRegistries.SOUND_EVENT.keySet().stream()
                .filter(id -> id.getNamespace().equals(CinderfallExample.NS))
                .map(ResourceLocation::getPath)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /** What every row, notify and component in there that has a sound says it is, but for one that has none. */
    private static void sounds(Tag tag, Consumer<String> each) {
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.getAllKeys()) {
                Tag value = compound.get(key);
                if (key.equals("sound") && value instanceof StringTag text) {
                    if (!text.getAsString().isEmpty()) {
                        each.accept(text.getAsString());
                    }
                } else {
                    sounds(value, each);
                }
            }
        } else if (tag instanceof ListTag list) {
            list.forEach(row -> sounds(row, each));
        }
    }

    private static Path asset(String path) {
        return ModList.get().getModFileById(ESExamples.MOD_ID).getFile()
                .findResource("assets", CinderfallExample.NS, path);
    }

    private static void eachFile(Path root, BiConsumer<Path, String> each) {
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(Files::isRegularFile)
                    .forEach(path -> each.accept(path, root.relativize(path).toString().replace('\\', '/')));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static JsonObject json(String path) {
        try {
            return JsonParser.parseString(Files.readString(asset(path), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static CompoundTag nbt(Path path) {
        try {
            return NbtIo.read(path);
        } catch (IOException e) {
            throw new UncheckedIOException(path.toString(), e);
        }
    }

    private static int channels(Path ogg) {
        try (var in = Files.newInputStream(ogg)) {
            return in.readNBytes(CHANNELS_AT + 1)[CHANNELS_AT];
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
