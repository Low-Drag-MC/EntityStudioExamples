package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ShaderGraphs;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.Material;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.MaterialResource;
import com.lowdragmc.entitystudio.runtime.collision.BuildableSurfaces;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssets;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Makes the arena's files ({@link ArenaAssets}) and tries them as a player would: the prefab put down with
 * {@code /es spawn} high in the sky, the player dropped onto its floor and standing there, a stone placed on the floor
 * with the use key, and the lava falls' graph compiling and linking once they are drawn. That the meshes walked
 * through have no collider and every other one has some is read off what the build made.
 *
 * <p>Run it after changing the builder; it rewrites the committed files. The prefab comes out different from one run to
 * the next all the same, as its objects are given new ids each time.
 */
@LDLRegisterClient(
        name = "es_examples_cinderfall_arena",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ArenaAssetsScenario implements UIScenario {

    private static final String BUILT = "arena.built";
    private static final String SITE = "arena.site";
    private static final String FLOOR = "arena.floor";
    private static final String STONE = "arena.stone";
    private static final String SEEN = "arena.seen";
    private static final String OFF = "arena.off";
    private static final String SEEN_HERE = "arena.seen_here";
    private static final String OFF_HERE = "arena.off_here";

    /** How far over the ground the arena is put: clear of the land, its towers under the build limit. */
    private static final int HEIGHT = 100;
    /** Where on the floor the player is dropped, blocks east of the floor's centre. */
    private static final int EAST = 8;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "cinderfall").scenarioTimeoutMs(300_000).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("make the arena's files", ctx -> {
            ArenaAssets.Built built = ArenaAssets.build();
            ctx.put(BUILT, built);
            ctx.log("colliders " + built.colliders());
            ctx.log("of them the mesh itself on " + built.meshColliders());
            ctx.log("left without " + built.leftOut());
        });
        s.check("the prefab is a file", ctx -> PrefabLoader.fileFor(CinderfallExample.ARENA).isFile());
        s.check("the meshes walked through have no collider, and they are all of them", ctx -> {
            ArenaAssets.Built built = ctx.get(BUILT);
            Set<String> kinds = new HashSet<>();
            for (String name : built.leftOut()) {
                kinds.add(name.substring(name.lastIndexOf(" - ") + 3));
            }
            return kinds.equals(ArenaAssets.NOT_SOLID) && built.leftOut().size() == ArenaAssets.NOT_SOLID.size();
        });
        s.check("every other mesh has one, the great head and its perch among them", ctx -> {
            ArenaAssets.Built built = ctx.get(BUILT);
            return built.colliders().size() == 35 - ArenaAssets.NOT_SOLID.size()
                    && built.colliders().values().stream().allMatch(count -> count > 0)
                    && built.colliders().keySet().stream().anyMatch(name -> name.contains("Crown of the Sleeper"));
        });
        s.check("the lava falls' material is the lava graph on the art's base colour and glow textures", ctx -> {
            ArenaAssets.Built built = ctx.get(BUILT);
            Material material = AssetLookup.findByRef(MaterialResource.INSTANCE, built.material());
            return material instanceof MaterialData data
                    && data.shaderRef().equals(built.graph())
                    && data.overrides(BuiltinShaders.BASE_COLOR)
                    && data.overrides(BuiltinShaders.EMISSION);
        });

        s.setGameMode(GameType.SURVIVAL)
                .server("the player on glass high in the sky, the arena put down in front of them by the command", sc -> {
                    BlockPos site = sc.player().blockPosition().above(HEIGHT);
                    sc.put(SITE, site);
                    sc.level().setBlockAndUpdate(site, Blocks.GLASS.defaultBlockState());
                    sc.player().connection.teleport(site.getX() + 0.5, site.getY() + 1, site.getZ() + 0.5, 180f, 0f);
                    sc.player().setDeltaMovement(Vec3.ZERO);
                });
        s.server("put the arena down by the command", sc -> CinderfallAssetsScenario.command(
                sc, "es spawn " + CinderfallExample.ARENA));
        s.timeoutMs(30_000).waitUntil("the arena is a surface on this client", ctx -> {
            var level = ctx.mc().level;
            return level != null && BuildableSurfaces.count(level) > 0;
        });
        s.server("drop the player onto the floor, a block and a half over it", sc -> {
            StudioEntity arena = arena(sc);
            if (arena == null) {
                throw new IllegalStateException("no arena near " + sc.<BlockPos>get(SITE));
            }
            sc.put(FLOOR, arena.position());
            sc.level().removeBlock(sc.get(SITE), false);
            Vec3 floor = arena.position();
            sc.player().connection.teleport(floor.x + EAST, floor.y + 1.5, floor.z, -90f, 0f);
            sc.player().setDeltaMovement(Vec3.ZERO);
        });
        s.timeoutMs(10_000).waitUntil("it lands on the floor", ctx -> {
            Vec3 floor = ctx.get(FLOOR);
            var player = ctx.mc().player;
            return player.onGround() && Math.abs(player.getY() - floor.y) < 0.05;
        });
        // where it is, not whether the server thinks it on the ground: the server's own tick of a player falls through
        // the bodies its client stands on (MineBox3D takes the client's word on them), so there it reads as in the air
        s.timeoutMs(10_000).waitUntilServer("watch it stand there for two seconds", sc -> {
            Vec3 floor = sc.get(FLOOR);
            var player = sc.player();
            int seen = (Integer) sc.state().merge(SEEN, 1, (a, b) -> (Integer) a + (Integer) b);
            if (Math.abs(player.getY() - floor.y) >= 0.05) {
                sc.state().merge(OFF, 1, (a, b) -> (Integer) a + (Integer) b);
                sc.log("tick " + seen + ": feet at " + player.getY() + ", the floor at " + floor.y);
            }
            return seen >= 40;
        });
        s.checkServer("and it stays on it all the while", sc -> sc.state().getOrDefault(OFF, 0).equals(0));
        s.timeoutMs(10_000).waitUntil("on its own client too, for forty frames", ctx -> {
            var player = ctx.mc().player;
            int seen = (Integer) ctx.state().merge(SEEN_HERE, 1, (a, b) -> (Integer) a + (Integer) b);
            if (!player.onGround()) {
                ctx.state().merge(OFF_HERE, 1, (a, b) -> (Integer) a + (Integer) b);
                ctx.log("frame " + seen + ": feet at " + player.getY() + ", on the ground " + player.onGround()
                        + ", falling " + player.getDeltaMovement().y + ", fallen " + player.fallDistance);
            }
            return seen >= 40;
        });
        s.check("standing all the while", ctx -> ctx.state().getOrDefault(OFF_HERE, 0).equals(0));
        s.step("press jump", ctx -> KeyMapping.set(ctx.mc().options.keyJump.getKey(), true));
        s.timeoutMs(5_000).waitUntil("it leaves the floor", ctx -> {
            Vec3 floor = ctx.get(FLOOR);
            return ctx.mc().player.getY() > floor.y + 0.5;
        });
        s.step("let go", ctx -> KeyMapping.set(ctx.mc().options.keyJump.getKey(), false));
        s.timeoutMs(5_000).waitUntil("and lands on it again", ctx -> {
            Vec3 floor = ctx.get(FLOOR);
            var player = ctx.mc().player;
            return player.onGround() && Math.abs(player.getY() - floor.y) < 0.05;
        });

        s.group("a stone on the floor", g -> {
            g.server("look down at the floor two blocks east", sc -> {
                Vec3 floor = sc.get(FLOOR);
                var player = sc.player();
                BlockPos cell = BlockPos.containing(player.getX() + 2, floor.y + 0.5, player.getZ());
                sc.put(STONE, cell);
                look(sc, new Vec3(cell.getX() + 0.5, floor.y, cell.getZ() + 0.5));
            });
            g.setHeldItem(new ItemStack(Items.STONE));
            g.timeoutMs(10_000).waitUntil(
                    "this client holds it",
                    ctx -> ctx.mc().player != null && ctx.mc().player.getMainHandItem().is(Items.STONE));
            g.step("click the use key", ctx -> KeyMapping.click(ctx.mc().options.keyUse.getKey()));
            g.ticks(2);
            g.timeoutMs(10_000).waitUntilServer("a stone stands on it", sc -> sc.level()
                    .getBlockState(sc.<BlockPos>get(STONE))
                    .is(Blocks.STONE));
        });

        // a graph's program is built and linked by its first draw, so the falls are put on screen before it is asked
        s.server("look at the dragon's mouth's fall from the middle of the floor", sc -> {
            Vec3 floor = sc.get(FLOOR);
            sc.player().connection.teleport(floor.x, floor.y, floor.z, 180f, -8f);
        });
        s.ticks(20);
        s.timeoutMs(10_000).waitUntil("the lava falls' graph compiles and links, drawn", ctx -> {
            ArenaAssets.Built built = ctx.get(BUILT);
            var error = ShaderGraphs.errorOf(built.graph());
            if (error != null) {
                ctx.log("the lava's graph: " + error.getString());
                return false;
            }
            if (ShaderGraphs.find(built.graph()) == null) {
                ctx.log("no compiled graph for " + built.graph() + "; the graph asset "
                        + (ESAssets.client().get(ESAssetKinds.SHADER_GRAPH, built.graph()) == null ? "missing" : "found"));
                return false;
            }
            return true;
        });

        s.server("take the arena and the stone away", sc -> {
            BlockPos stone = sc.get(STONE);
            if (stone != null) {
                sc.level().removeBlock(stone, false);
            }
            StudioEntity arena = arena(sc);
            if (arena != null) {
                arena.discard();
            }
            BlockPos site = sc.get(SITE);
            sc.player().connection.teleport(site.getX() + 0.5, site.getY() - HEIGHT, site.getZ() + 0.5, 180f, 0f);
        });
    }

    /** The arena the command put down. */
    @Nullable
    private static StudioEntity arena(ServerContext sc) {
        BlockPos site = sc.get(SITE);
        List<StudioEntity> found = sc.level()
                .getEntities(ESEntities.STUDIO_ENTITY.get(), new AABB(site).inflate(16), entity -> CinderfallExample.ARENA
                        .equals(entity.prefabRef()));
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Turns the player where they stand to look at {@code target}. */
    private static void look(ServerContext sc, Vec3 target) {
        var player = sc.player();
        Vec3 to = target.subtract(player.getEyePosition());
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
        player.setDeltaMovement(Vec3.ZERO);
    }
}
