package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

/**
 * The arena with the other examples about it. Minecraft plays no more than eight pieces of music at a time, and the arena
 * needs four of its own: those of an example that nobody is near to must not be in their way.
 */
@LDLRegisterClient(
        name = "es_examples_colossus_neighbours",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ColossusNeighboursScenario implements UIScenario {

    private static final Map<String, Vec3> NEIGHBOURS = Map.of(
            "es_examples_chess:board", new Vec3(48, 0, 24),
            "es_examples_shop:shop", new Vec3(40, 0, 62),
            "es_examples_tabletop:board", new Vec3(-46, 0, 24),
            "es_examples_claw:arcade", new Vec3(-40, 0, 62),
            "es_examples_band:stage", new Vec3(0, 0, 80));
    private static final List<String> TRACKS = List.of("music_still", "music_awake", "music_climb", "music_last");
    private static final String MIDDLE = "neighbours.middle";

    /** How often each piece of music was begun. */
    private final Map<String, Integer> begun = new ConcurrentHashMap<>();
    private final Consumer<PlayStreamingSourceEvent> counts =
            event -> begun.merge(event.getSound().getLocation().getPath(), 1, Integer::sum);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "colossus").scenarioTimeoutMs(120_000).defaultTimeoutMs(20_000);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("listen", ctx -> {
            begun.clear();
            NeoForge.EVENT_BUS.addListener(counts);
            ctx.mc().options.renderDistance().set(12);
        });
        s.ticks(20).server("the others", sc -> {
            Vec3 middle = Vec3.atBottomCenterOf(sc.level().getSharedSpawnPos());
            sc.put(MIDDLE, middle);
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 40, 0, 0);
            NEIGHBOURS.forEach((prefab, at) -> sc.server().getCommands().performPrefixedCommand(
                    sc.player().createCommandSourceStack().withPosition(middle.add(at)).withRotation(Vec2.ZERO),
                    "es spawn " + prefab));
        });
        s.waitUntil("they are shown", ctx -> StreamSupport.stream(ctx.mc().level.entitiesForRendering().spliterator(), false)
                .filter(StudioEntity.class::isInstance).count() >= NEIGHBOURS.size());
        s.waitMs(4000).server("back to the middle", sc -> {
            Vec3 middle = sc.get(MIDDLE);
            sc.player().connection.teleport(middle.x, middle.y, middle.z, 0, 0);
        }).ticks(5);
        ColossusStagehand.open(s, new Vector3f(3f, 0f, 30f), 180f);
        all(s, "all of its music is played", 1);
        s.step("the sounds are loaded again", ctx -> ctx.mc().getSoundManager().reload());
        all(s, "it is played again", 2);
        s.step("the music at nothing", ctx -> music().set(0.0)).waitMs(2500);
        s.step("and up again", ctx -> music().set(1.0));
        all(s, "it is played once more", 3);
        ColossusStagehand.gone(s);
        s.teardown("listen no more", ctx -> {
            NeoForge.EVENT_BUS.unregister(counts);
            music().set(1.0);
        });
        s.teardownServer("take the others away", sc -> {
            Vec3 at = sc.get(MIDDLE);
            sc.level().getEntities(ESEntities.STUDIO_ENTITY.get(), new AABB(at, at).inflate(100), entity -> true)
                    .forEach(Entity::discard);
        });
    }

    private void all(ScenarioBuilder s, String what, int times) {
        s.waitMs(3000).check(what, ctx -> TRACKS.stream().allMatch(track -> begun.entrySet().stream()
                .anyMatch(each -> each.getKey().endsWith(track) && each.getValue() >= times)));
    }

    private static OptionInstance<Double> music() {
        return Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.RECORDS);
    }
}
