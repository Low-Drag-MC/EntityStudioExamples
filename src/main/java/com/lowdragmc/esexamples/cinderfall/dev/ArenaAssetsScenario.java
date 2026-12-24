package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.camera.ESCameraDriver;
import com.lowdragmc.entitystudio.client.fx.PhotonFxInstance;
import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.client.material.ShaderPrograms;
import com.lowdragmc.entitystudio.client.material.shadergraph.GraphShader;
import com.lowdragmc.entitystudio.client.material.shadergraph.ShaderGraphs;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.Material;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.MaterialResource;
import com.lowdragmc.entitystudio.runtime.collision.BuildableSurfaces;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.player.DefaultPlayerBody;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssets;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.CourtComponent;
import com.lowdragmc.esexamples.cinderfall.CourtComponent.Stone;
import com.lowdragmc.esexamples.cinderfall.GroundTrailComponent;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.lowdraglib2.client.shader.LDShaderInstance;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.CustomShaderMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.MaterialContext;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Makes the arena's files ({@link ArenaAssets}) and tries them as a player would: the prefab put down with
 * {@code /es spawn} high in the sky, the player dropped onto its floor and standing there, a stone placed on the floor
 * with the use key, the blade's trail laid on the floor as one walks with it, and the lava's and the plants' graphs
 * compiling and linking. That the meshes walked through have no collider and every other one has some is read off what
 * the build made.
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
    private static final String WORE_BODY = "arena.wore_body";
    private static final String FROM_TICK = "arena.from_tick";
    private static final String OFF_FLOOR = "arena.off_floor";

    private static final int BLADE_SLOT = 0;
    private static final int EMPTY_SLOT = 1;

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
            return built.colliders().size() == 34 - ArenaAssets.NOT_SOLID.size()
                    && built.colliders().values().stream().allMatch(count -> count > 0)
                    && built.colliders().keySet().stream().anyMatch(name -> name.contains("Crown of the Sleeper"));
        });
        s.check("the lake and every plant that sways have a graph's material on the art's texture", ctx -> {
            ArenaAssets.Built built = ctx.get(BUILT);
            Set<String> kinds = new HashSet<>(ArenaAssets.WINDS.keySet());
            kinds.add(ArenaAssets.MAGMA);
            if (!built.materials().keySet().equals(kinds)) {
                ctx.log("materials made for " + built.materials().keySet());
                return false;
            }
            for (var made : built.materials().entrySet()) {
                Material material = AssetLookup.findByRef(MaterialResource.INSTANCE, made.getValue());
                if (!(material instanceof MaterialData data)
                        || !built.graphs().contains(data.shaderRef())
                        || !data.overrides(BuiltinShaders.BASE_COLOR)) {
                    ctx.log("the material of " + made.getKey() + ": " + made.getValue());
                    return false;
                }
            }
            return true;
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
        s.timeoutMs(5_000).waitUntilServer("the server has heard so", sc -> sc.player().onGround());
        s.timeoutMs(10_000).waitUntilServer("watch it stand there for two seconds", sc -> {
            Vec3 floor = sc.get(FLOOR);
            var player = sc.player();
            int seen = (Integer) sc.state().merge(SEEN, 1, (a, b) -> (Integer) a + (Integer) b);
            if (Math.abs(player.getY() - floor.y) >= 0.05 || !player.onGround()) {
                sc.state().merge(OFF, 1, (a, b) -> (Integer) a + (Integer) b);
                sc.log("tick " + seen + ": feet at " + player.getY() + ", the floor at " + floor.y + ", on the ground "
                        + player.onGround());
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

        s.group("looked at from below, the camera stays over the floor", g -> {
            g.server("look up", sc -> {
                Vec3 floor = sc.get(FLOOR);
                sc.player().connection.teleport(floor.x + EAST, floor.y, floor.z, -90f, -60f);
            });
            g.step("from behind", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
            g.ticks(10).check("⭐ over it, and close, the floor in the way", ctx -> overTheFloor(ctx));
        });

        s.group("a stone on the floor", g -> {
            g.step("through its own eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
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

        s.group("the blade's trail on the floor", g -> {
            g.step("an empty hand", ctx -> ctx.mc().player.getInventory().selected = EMPTY_SLOT);
            g.timeoutMs(5_000).waitUntilServer("the server has heard so",
                    sc -> sc.player().getInventory().selected == EMPTY_SLOT);
            g.server("the built-in player worn, the blade in the hotbar, back on the floor", sc -> {
                ServerPlayer player = sc.player();
                ESMount body = IESEntity.of(player).esMount(DefaultPlayerBody.MOUNT);
                boolean wore = body != null && body.prefab().equals(PlayerPrefab.ID);
                sc.put(WORE_BODY, wore);
                if (!wore) {
                    CinderfallAssetsScenario.command(
                            sc, "es mount @s " + DefaultPlayerBody.MOUNT + " " + PlayerPrefab.ID_STRING);
                }
                player.getInventory().setItem(BLADE_SLOT, new ItemStack(CinderfallItems.ZUIJIN.get()));
                player.getInventory().setItem(EMPTY_SLOT, ItemStack.EMPTY);
                Vec3 floor = sc.get(FLOOR);
                player.connection.teleport(floor.x + EAST, floor.y, floor.z, -90f, 0f);
                player.setDeltaMovement(Vec3.ZERO);
            });
            g.step("watched from behind", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
            g.ticks(5);
            g.step("draw the blade", ctx -> ctx.mc().player.getInventory().selected = BLADE_SLOT);
            g.timeoutMs(15_000).waitUntil("⭐ the view sets off for the blade's camera, not at it at once",
                    ctx -> ESCameraDriver.isBlending() && ESCameraDriver.placedArm() != null);
            g.timeoutMs(15_000).waitUntil("the blade is held, its trail with it, the view there", ctx ->
                    trail(ctx) != null && !ESCameraDriver.isBlending());
            g.step("look up", ctx -> ctx.mc().player.setXRot(-60f));
            g.ticks(10).check("⭐ over the shoulder too the camera stays over the floor", ctx -> overTheFloor(ctx));
            g.step("look ahead", ctx -> ctx.mc().player.setXRot(0f));
            g.ticks(10);
            g.check("standing: no trail", ctx -> !trail(ctx).isLaying());
            g.step("walk north along the floor", ctx -> ctx.mc().options.keyLeft.setDown(true));
            g.timeoutMs(3_000).waitUntil("⭐ walking, the blade's tip lays its trail on the model's floor",
                    ctx -> trail(ctx).isLaying());
            g.step("from here", ctx -> {
                ctx.put(FROM_TICK, ctx.mc().player.tickCount);
                ctx.put(OFF_FLOOR, 0.0);
            });
            g.timeoutMs(3_000).waitUntil("twenty ticks of the walk, frame by frame", ctx -> {
                if (!trail(ctx).isLaying()) {
                    throw new AssertionError("the trail broke off mid-walk");
                }
                Vec3 floor = ctx.get(FLOOR);
                double laid = trail(ctx).owner().levelPosition(FrameTime.partialTicks()).y;
                ctx.put(OFF_FLOOR, Math.max(ctx.<Double>get(OFF_FLOOR), Math.abs(laid - floor.y)));
                return ctx.mc().player.tickCount - ctx.<Integer>get(FROM_TICK) >= 20;
            });
            // 2 cm above it, so not half under it
            g.check("⭐ on the floor the whole walk", ctx -> {
                ctx.log(String.format(Locale.ROOT, "the trail at most %.3f blocks off the floor",
                        ctx.<Double>get(OFF_FLOOR)));
                return ctx.<Double>get(OFF_FLOOR) < 0.025;
            });
            g.step("stop, put the blade away, look as before", ctx -> {
                ctx.mc().options.keyLeft.setDown(false);
                ctx.mc().player.getInventory().selected = EMPTY_SLOT;
                ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
            });
            // the blade gives the body back its own facing as it goes, so it goes before the body
            g.timeoutMs(5_000).waitUntilServer("the blade is put away", sc ->
                    IESEntity.of(sc.player()).esMount(HeldWeapons.MOUNT) == null);
            g.server("take the built-in player off again if it was not worn", sc -> {
                if (!sc.<Boolean>get(WORE_BODY)) {
                    CinderfallAssetsScenario.command(sc, "es unmount @s " + DefaultPlayerBody.MOUNT);
                }
            });
        });

        s.server("look at the dragon's mouth's fall from the middle of the floor", sc -> {
            Vec3 floor = sc.get(FLOOR);
            sc.player().connection.teleport(floor.x, floor.y, floor.z, 180f, -8f);
        });
        s.ticks(20);
        s.check("every lava fall pours, each part of it, its sheet from its lip down into the lake", ctx -> {
            boolean right = true;
            for (ArenaAssets.Fall fall : ArenaAssets.FALLS) {
                right &= plays(ctx, fall.name(), fall.kind().parts());
                right &= spans(ctx, fall);
                right &= drawnByItsShaders(
                        ctx, fall.name(), List.of("Sheet", "Veil", "Pool"), MaterialContext.PARTICLE_MODEL_INSTANCE);
            }
            return right;
        });
        s.check("every flame burns, drawn by its shader", ctx -> {
            boolean right = true;
            for (int i = 0; i < ArenaAssets.FLAMES.size(); i++) {
                String flame = ArenaAssets.flameName(i);
                right &= plays(ctx, flame, FlameFx.PARTS);
                right &= drawnByItsShaders(ctx, flame, FlameFx.BURNING, MaterialContext.PARTICLE_INSTANCE);
            }
            return right;
        });
        s.check("embers and ash are in the air, sparks over the four great fires", ctx -> {
            boolean right = plays(ctx, "Air", AmbientFx.AIR.parts());
            for (int fire = 1; fire <= 4; fire++) {
                right &= plays(ctx, "Fire Sparks " + fire, AmbientFx.FIRE_SPARKS.parts());
            }
            return right;
        });
        fought(s);
        // a graph's program is otherwise built by its first draw, and until then has no error to report: each is
        // built here, the ways the scene's meshes are drawn, one by one or many at once
        s.timeoutMs(10_000).waitUntil("the lava's and the plants' graphs compile and link", ctx -> {
            ArenaAssets.Built built = ctx.get(BUILT);
            for (String graph : built.graphs()) {
                GraphShader shader = ShaderGraphs.find(graph);
                if (shader == null) {
                    ctx.log("no compiled graph for " + graph + "; the graph asset "
                            + (ESAssets.client().get(ESAssetKinds.SHADER_GRAPH, graph) == null ? "missing" : "found"));
                    return false;
                }
                for (ShaderPrograms.Variant variant :
                        List.of(ShaderPrograms.Variant.RIGID, ShaderPrograms.Variant.RIGID_INSTANCED)) {
                    if (ShaderPrograms.get(shader.description(), variant) == null) {
                        var error = ShaderGraphs.errorOf(graph);
                        ctx.log(graph + " (" + variant + "): " + (error == null ? "no program" : error.getString()));
                        return false;
                    }
                }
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

    /** What it does in the fight on it: told on the server, seen here. */
    private static void fought(ScenarioBuilder s) {
        s.group("the fight on it", g -> {
            g.check("⭐ as it was built: seven stones, all down, no fire at its rim", ctx -> quiet(ctx));
            g.server("its creature takes aim, and is on fire", sc -> {
                court(sc).stir();
                court(sc).setAblaze(true);
            });
            g.timeoutMs(3_000).waitUntil("⭐ every stone shows its top, and its light", ctx -> {
                CourtComponent court = court(ctx);
                for (int i = 0; i < court.stoneCount(); i++) {
                    ESObject pillar = stone(ctx, i).findByName(CourtComponent.PILLAR);
                    float up = CourtAssets.DEPTH + pillar.transform().localPosition().y;
                    if (court.stone(i) != Stone.STIRRED || !pillar.isEnabled() || up < 0.5f || up > 1.5f
                            || !shows(ctx, i, CourtComponent.CALLS)) {
                        return false;
                    }
                }
                return true;
            });
            g.server("one of them comes up", sc -> court(sc).raise(0));
            g.timeoutMs(3_000).waitUntil("⭐ it stands there, and no other does", ctx -> {
                CourtComponent court = court(ctx);
                for (int i = 0; i < court.stoneCount(); i++) {
                    ESObject pillar = stone(ctx, i).findByName(CourtComponent.PILLAR);
                    boolean right = i == 0
                            ? pillar.isEnabled() && Math.abs(pillar.transform().localPosition().y) < 0.01f
                            : !pillar.isEnabled();
                    if (!right || shows(ctx, i, CourtComponent.CALLS) != (i == 0)) {
                        return false;
                    }
                }
                return true;
            });
            g.check("⭐ and is in the way here", ctx -> {
                Vec3 foot = court(ctx).stoneAt(0);
                HitResult hit = Collision.trace(ctx.mc().level, foot.add(0, 9, 0), foot)
                        .byObjectTypes(CollisionChannels.WORLD_ID)
                        .single();
                return hit != null && Math.abs(hit.location().y - foot.y - CourtAssets.TALL) < 0.05;
            });
            g.timeoutMs(8_000).waitUntil("its rim catches", ctx -> rim(ctx) != null);
            g.ticks(4);
            g.check("⭐ all round at once", ctx -> plays(ctx, "the rim", rim(ctx), CourtFx.RIM_PARTS));
            g.timeoutMs(8_000).waitUntil("⭐ its rim burns, and lights the floor", ctx -> {
                ESObject blaze = arena(ctx).root().findByName(CourtAssets.BLAZE);
                List<LightComponent> lights = blaze.getComponentsInChildren(LightComponent.class, new ArrayList<>());
                List<PhotonFxPlayerComponent> burning =
                        blaze.getComponentsInChildren(PhotonFxPlayerComponent.class, new ArrayList<>());
                return burning.size() == 2 && burning.stream().allMatch(ArenaAssetsScenario::isAlive)
                        && lights.size() == CourtAssets.FIRELIGHTS
                        && lights.stream().allMatch(light -> light.intensity > 1f);
            });
            g.server("it is run into", sc -> court(sc).shatter(0));
            g.timeoutMs(3_000).waitUntil("⭐ it breaks", ctx -> shows(ctx, 0, CourtComponent.BREAKS)
                    && !stone(ctx, 0).findByName(CourtComponent.PILLAR).isEnabled());
            g.server("the fight is over", sc -> court(sc).restore());
            g.timeoutMs(12_000).waitUntil("⭐ and it is as it was built", ctx -> quiet(ctx));
        });
    }

    private static boolean quiet(TestContext ctx) {
        CourtComponent court = court(ctx);
        if (court.stoneCount() != CourtAssets.LOZENGES - 1 || court.isAblaze()) {
            return false;
        }
        for (int i = 0; i < court.stoneCount(); i++) {
            if (court.stone(i) != Stone.SUNK
                    || stone(ctx, i).findByName(CourtComponent.PILLAR).isEnabled()
                    || shows(ctx, i, CourtComponent.CALLS)) {
                return false;
            }
        }
        ESObject blaze = arena(ctx).root().findByName(CourtAssets.BLAZE);
        return blaze.getComponentsInChildren(PhotonFxPlayerComponent.class, new ArrayList<>()).stream()
                        .noneMatch(ArenaAssetsScenario::isAlive)
                && blaze.getComponentsInChildren(LightComponent.class, new ArrayList<>()).stream()
                        .allMatch(light -> light.intensity == 0f);
    }

    private static ESObject stone(TestContext ctx, int index) {
        return arena(ctx).root().findByName(CourtAssets.STONES).childObjects().get(index);
    }

    /** Whether anything of that effect of a stone's is to be seen. */
    private static boolean shows(TestContext ctx, int stone, String effect) {
        return isAlive(stone(ctx, stone).findByName(effect).getComponent(PhotonFxPlayerComponent.class));
    }

    private static boolean isAlive(PhotonFxPlayerComponent player) {
        PhotonFxInstance playing = player.fxInstance();
        return playing != null && playing.isAlive();
    }

    /** The fire round the floor, playing; else null. */
    @Nullable
    private static PhotonFxInstance rim(TestContext ctx) {
        return arena(ctx).root().findByName(CourtAssets.BLAZE)
                .getComponentsInChildren(PhotonFxPlayerComponent.class, new ArrayList<>()).stream()
                .filter(player -> CourtFx.id(CourtFx.RIM).equals(player.fx()) && isAlive(player))
                .map(PhotonFxPlayerComponent::fxInstance)
                .findFirst()
                .orElse(null);
    }

    private static CourtComponent court(TestContext ctx) {
        return arena(ctx).root().getComponent(CourtComponent.class);
    }

    private static CourtComponent court(ServerContext sc) {
        return ESEntityRuntime.find(arena(sc), CourtComponent.class);
    }

    /** Whether the camera, pulled back and down by a look up, was stopped by the model's floor. */
    private static boolean overTheFloor(TestContext ctx) {
        Vec3 floor = ctx.get(FLOOR);
        Vec3 camera = ctx.mc().gameRenderer.getMainCamera().getPosition();
        double back = camera.distanceTo(ctx.mc().player.getEyePosition(1f));
        ctx.log(String.format(Locale.ROOT, "the camera %.2f over the floor, %.2f from the eyes", camera.y - floor.y,
                back));
        return camera.y > floor.y + 0.05 && back > 1 && back < 2.5;
    }

    /** What lays the blade's trail, on the blade held; null while it is not. */
    @Nullable
    private static GroundTrailComponent trail(TestContext ctx) {
        PrefabInstance blade = ESEntityRuntime.instance(ctx.mc().player, HeldWeapons.MOUNT);
        ESObject fx = blade == null ? null : blade.root().findByName(BladeAssets.TRAIL_FX);
        return fx == null ? null : fx.getComponent(GroundTrailComponent.class);
    }

    /** Whether the arena's object {@code name} plays its effect, something of each of {@code parts} there. */
    private static boolean plays(TestContext ctx, String name, List<String> parts) {
        return plays(ctx, name, playing(ctx, name), parts);
    }

    private static boolean plays(
            TestContext ctx, String name, @Nullable PhotonFxInstance playing, List<String> parts) {
        boolean all = true;
        for (String part : parts) {
            if (playing == null
                    || !playing.isAlive()
                    || !(playing.object(part) instanceof ParticleEmitter emitter)
                    || emitter.getParticleAmount() == 0) {
                ctx.log(name + ": no " + part);
                all = false;
            }
        }
        return all;
    }

    @Nullable
    private static PhotonFxInstance playing(TestContext ctx, String name) {
        PrefabInstance arena = arena(ctx);
        ESObject object = arena == null ? null : arena.root().findByName(name);
        PhotonFxPlayerComponent player = object == null ? null : object.getComponent(PhotonFxPlayerComponent.class);
        return player == null ? null : player.fxInstance();
    }

    /** Whether a fall's sheet, whose mesh is given from where it lands, runs from its spring down into the lake. */
    private static boolean spans(TestContext ctx, ArenaAssets.Fall fall) {
        PhotonFxInstance playing = playing(ctx, fall.name());
        if (playing == null || !(playing.object("Sheet") instanceof ParticleEmitter sheet)) {
            return false;
        }
        float top = Float.NEGATIVE_INFINITY;
        float bottom = Float.POSITIVE_INFINITY;
        for (Vector3f at : sheet.config.renderer.getModel().getVertices()) {
            top = Math.max(top, at.y);
            bottom = Math.min(bottom, at.y);
        }
        float spring = top - fall.kind().path().getFirst().y();
        ctx.log(String.format(Locale.ROOT, "%s: %.2f off its spring, down to %.2f over the lake", fall.name(), spring,
                bottom));
        return Math.abs(spring) < 1 && bottom < 0.1 && bottom > -3;
    }

    /** Whether the shaders of an effect's {@code parts} compile as they are drawn: one that does not is quietly drawn as another. */
    private static boolean drawnByItsShaders(
            TestContext ctx, String name, List<String> parts, MaterialContext instanced) {
        PhotonFxInstance playing = playing(ctx, name);
        boolean all = true;
        for (String part : parts) {
            if (playing == null
                    || !(playing.object(part) instanceof ParticleEmitter emitter)
                    || !(emitter.config.renderer.getMaterials().getFirst().getMaterial()
                            instanceof CustomShaderMaterial material)
                    || !(material.getShader(instanced) instanceof LDShaderInstance shader)
                    || !shader.defines.containsAll(instanced.getShaderDefines())
                    || material.isCompiledError()) {
                ctx.log(name + ": the shader of " + part);
                all = false;
            }
        }
        return all;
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

    /** The same on this client; null while it has not come. */
    @Nullable
    private static PrefabInstance arena(TestContext ctx) {
        for (Entity entity : ctx.mc().level.entitiesForRendering()) {
            if (entity instanceof StudioEntity studio && CinderfallExample.ARENA.equals(studio.prefabRef())) {
                return ESEntityRuntime.bodyTree(studio);
            }
        }
        return null;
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
