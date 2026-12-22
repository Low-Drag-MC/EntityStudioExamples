package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.CustomShaderMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.ObjModelSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.MeshData;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * Makes the arena's lava falls: Photon effects of a sheet of lava that runs down over the rock, a torn veil of it in
 * front, the lake glowing and rippling where they go in, and drops, sparks and smoke thrown up there. The sheet, the veil
 * and the ripples are meshes whose flow is drawn by the shaders {@code lava_fall} and {@code lava_pool}.
 *
 * <p>An effect's origin is where the fall meets the lake; it pours from behind (-z) and above, down {@link Kind#path}.
 */
public final class LavaFx {

    static final String NS = ArenaAssets.NS;
    private static final String FOLDER = "lava/";

    /** Blocks a second squared the lava speeds up by, straight down: slower than a stone, it is thick and it is big. */
    private static final float PULL = 7f;
    /** Blocks a second it leaves its spring with, and the most it gets to. */
    private static final float SPRING_SPEED = 2.6f;
    private static final float TOP_SPEED = 13f;

    /** Ticks a mesh lies there before it is put down anew: a loop of its emitter, so there is never none. */
    private static final int FOR_GOOD = 1_000_000;
    /** Cells across a sheet's mesh. */
    private static final int ACROSS = 20;

    /**
     * @param width blocks across where it lands
     * @param narrowing how much of that it is across at its spring
     * @param path what it runs down, z and y from where it lands
     */
    public record Kind(String name, float width, float narrowing, List<Step> path) {

        public String id() {
            return NS + ":" + FOLDER + name;
        }

        float height() {
            return path.getFirst().y;
        }

        /** The names of its emitters. */
        public List<String> parts() {
            return this == MOUTH
                    ? List.of("Sheet", "Veil", "Pool", "Strays", "Splash", "Mist", "Smoke", "Embers")
                    : List.of("Sheet", "Veil", "Pool", "Strays", "Mist", "Smoke");
        }

        /** The middle of the box all of it stays in, embers and smoke too. */
        public Vector3f boundsCenter() {
            return new Vector3f(0f, height() / 2f + 2f, path.getFirst().z / 2f + 1f);
        }

        public Vector3f boundsSize() {
            return new Vector3f(width + 10f, height() + 8f, -path.getFirst().z + 10f);
        }
    }

    public record Step(float z, float y) {}

    /** Out of the dragon's mouth: down its throat, over its tongue and off its jaw. */
    public static final Kind MOUTH = new Kind("mouth_fall", 6.8f, 0.68f, List.of(
            new Step(-7.7f, 14.6f), new Step(-6.2f, 9.5f), new Step(-3.8f, 7.6f), new Step(-1.3f, 6.2f),
            new Step(-0.5f, 3.6f), new Step(0f, -0.3f)));
    /** Down the terraces behind the gate. */
    public static final Kind TERRACE = new Kind("terrace_fall", 4.4f, 0.85f, List.of(
            new Step(-13f, 30f), new Step(-9.4f, 22.2f), new Step(-3.4f, 18f), new Step(-1f, 11f), new Step(0f, -0.5f)));
    /** The shapes of the falls off the cliffs, the second step their lip. */
    static final List<Step> HIGH_CLIFF = List.of(
            new Step(-3.6f, 28.4f), new Step(-1.4f, 28f), new Step(-1.0f, 21f), new Step(-0.2f, 19.4f),
            new Step(0f, -0.5f));

    static final List<Step> LOW_CLIFF = List.of(
            new Step(-3.6f, 17.9f), new Step(-1.4f, 17.5f), new Step(-1.0f, 14.6f), new Step(-0.2f, 13.7f),
            new Step(0f, -0.5f));

    /**
     * Off a cliff whose lip is {@code lip} blocks above the lake. The height is in the effect: a player's effect does
     * not take its object's scale.
     */
    static Kind cliff(String name, List<Step> shape, float lip) {
        float taller = lip / shape.get(1).y;
        return new Kind(name, 3.4f, 0.9f,
                shape.stream().map(step -> new Step(step.z, step.y * taller)).toList());
    }

    private LavaFx() {}

    /**
     * Writes the textures, and for each of {@code kinds} its meshes and its effect. On the client thread, with the
     * shaders where the running game reads them. A running game goes on playing the ones it was started with.
     */
    public static void build(List<Kind> kinds) {
        texture(FOLDER + "glow", 64, 64, FxParts::glow);
        texture(FOLDER + "puffs", 256, 64, FxParts::puffs);
        for (Kind kind : kinds) {
            write(kind);
        }
    }

    private static void write(Kind kind) {
        List<Row> rows = course(kind.path);
        float seconds = (rows.size() - 1) / 20f;
        float w = kind.width;
        // which stretch of the noise, so no two kinds tear alike
        float seed = Math.floorMod(kind.name.hashCode(), 97) * 7f;
        // the mouth's is a basin, and round it is the floor
        float pool = w * 0.5f + (kind == MOUTH ? 1f : 3f);
        mesh(kind.name + "_sheet", sheet(kind, rows, 1f, 0.15f, 0.55f));
        mesh(kind.name + "_veil", sheet(kind, rows, 1.08f, 0.45f, 0.7f));
        mesh(kind.name + "_pool", disc(pool));

        ParticleEmitter sheet = lying("Sheet", kind.name + "_sheet");
        shader(sheet.config, "lava_fall", BlendMode.Preset.OPAQUE,
                new float[] {seconds, w, seed, 0}, new float[] {0.35f, 0.7f, 0.85f, 0});
        ParticleEmitter veil = lying("Veil", kind.name + "_veil");
        shader(veil.config, "lava_fall", BlendMode.Preset.ALPHA,
                new float[] {seconds * 0.85f, w * 1.08f, seed + 211, 0}, new float[] {0.5f, 1.6f, 0.15f, 1});
        ParticleEmitter ripples = lying("Pool", kind.name + "_pool");
        shader(ripples.config, "lava_pool", BlendMode.Preset.ALPHA,
                new float[] {0, w, seed, pool}, new float[] {0, 0, 0, 0});
        ripples.config.renderer.setOrderInLayer(-1);

        List<ParticleEmitter> parts =
                new ArrayList<>(List.of(sheet, veil, ripples, strays(kind), mist(w), smoke(w, kind.height())));
        if (kind == MOUTH) {
            // too small to be seen from the floor on the others
            parts.add(splash(w));
            parts.add(embers(w, kind.height()));
        }
        // the box does not turn with the fall, so it is as deep as it is wide
        float around = Math.max(w / 2f, -kind.path.getFirst().z) + 5f;
        FxParts.write(FOLDER + kind.name, parts, new AABB(-around, -2, -around, around, kind.height() + 6, around));
    }

    // ---- the particles

    /** Gobs that come off the sheet and fall beside and before it. */
    private static ParticleEmitter strays(Kind kind) {
        float w = kind.width;
        // no higher than where it falls free: over that the mouth's runs back into the throat
        float drop = Math.min(kind.height() * 0.6f, kind == MOUTH ? 5.5f : 9f);
        ParticleEmitter emitter = emitter("Strays", 0.09f * w, 30, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSize(cube(size(0.08f, 0.24f)));
        config.setGravityModifier(NumberFunction.constant(0.8f));
        box(config, new Vector3f(0, drop * 0.7f, 0.5f), new Vector3f(w * 1.05f, drop * 0.6f, 0.3f));
        drift(config, 0.7f, 0.9f);
        sizes(config, curve(0f, 1f, 0f, 0.2f, 0.2f, 1f, 1f, 0.5f));
        colors(config, 0xFFFFE8B0, 0xFFFFA040, 0xFFE04A18);
        streak(config, 0.09f);
        picture(config, FOLDER + "glow", BlendMode.Preset.ADDITIVE, 2.2f, 0f);
        return emitter;
    }

    /** Drops thrown up out of the lake, falling back. */
    private static ParticleEmitter splash(float w) {
        ParticleEmitter emitter = emitter("Splash", 0.5f * w, 28, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSpeed(between(2.5f, 7f));
        config.setStartLifetime(between(14, 28));
        config.setStartSize(cube(size(0.1f, 0.3f)));
        config.setGravityModifier(NumberFunction.constant(1f));
        box(config, new Vector3f(0, 0.1f, 0.5f), new Vector3f(w * 0.95f, 0.1f, 0.9f));
        drift(config, 2f, 1.1f);
        colors(config, 0xFFFFF0C8, 0xFFFFB050, 0xFFD84818);
        streak(config, 0.05f);
        picture(config, FOLDER + "glow", BlendMode.Preset.ADDITIVE, 2.4f, 0f);
        return emitter;
    }

    /** Glowing spray that hangs over the landing. */
    private static ParticleEmitter mist(float w) {
        ParticleEmitter emitter = emitter("Mist", 0.055f * w, 46, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSpeed(between(0.5f, 1.4f));
        config.setStartLifetime(between(26, 46));
        config.setStartSize(cube(size(1.6f, 3f)));
        config.setStartRotation(new NumberFunction3(
                NumberFunction.constant(0f), NumberFunction.constant(0f), between(0f, 360f)));
        box(config, new Vector3f(0, 0.4f, 0.5f), new Vector3f(w, 0.3f, 0.8f));
        drift(config, 0.7f, 0.5f);
        sizes(config, curve(0f, 1.3f, 0f, 0.4f, 1f, 1f));
        colors(config, 0x00FF9040, 0x98FF7A28, 0x58F05018, 0x00B02808);
        FxParts.sheet(config, 4);
        picture(config, FOLDER + "puffs", BlendMode.Preset.ADDITIVE, 1f, 1f);
        config.renderer.setOrderInLayer(2);
        return emitter;
    }

    /** Dark smoke off the landing, lit from below as it leaves. */
    private static ParticleEmitter smoke(float w, float height) {
        ParticleEmitter emitter = emitter("Smoke", 0.035f * w, 100, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSpeed(between(0.8f, Math.min(2.2f, height * 0.12f)));
        config.setStartLifetime(between(60, 100));
        config.setStartSize(cube(size(2f, 3.6f)));
        config.setStartRotation(new NumberFunction3(
                NumberFunction.constant(0f), NumberFunction.constant(0f), between(0f, 360f)));
        // from behind the lava, which hides it, so it shows round the fall and not over it
        box(config, new Vector3f(0, 0.8f, -0.8f), new Vector3f(w * 1.4f, 0.4f, 0.5f));
        drift(config, 0.4f, 0f);
        sizes(config, curve(0f, 2f, 0f, 0.35f, 0.4f, 0.75f, 1f, 1f));
        colors(config, 0x00A04018, 0x48803418, 0x50382018, 0x2A241C1A, 0x00201818);
        FxParts.sheet(config, 4);
        picture(config, FOLDER + "puffs", BlendMode.Preset.ALPHA, 1f, 1.2f);
        config.renderer.setOrderInLayer(1);
        return emitter;
    }

    /** Sparks carried up by the heat along the fall. */
    private static ParticleEmitter embers(float w, float height) {
        ParticleEmitter emitter = emitter("Embers", 0.1f * w, 80, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSpeed(between(0.9f, 2.6f));
        config.setStartLifetime(between(35, 80));
        config.setStartSize(cube(size(0.05f, 0.13f)));
        float reach = Math.min(height * 0.5f, 6f);
        box(config, new Vector3f(0, reach / 2, 0.8f), new Vector3f(w * 1.3f, reach, 1f));
        drift(config, 0.5f, 0.5f);
        wander(config, 0.7f, 0.4f);
        sizes(config, curve(0f, 1f, 0f, 0.4f, 0.1f, 1f, 0.6f, 0.9f, 1f, 0f));
        colors(config, 0xFFFFF0B0, 0xFFFFA040, 0xFFE04018);
        picture(config, FOLDER + "glow", BlendMode.Preset.ADDITIVE, 2.6f, 0f);
        return emitter;
    }

    // ---- the meshes

    /** An emitter of one mesh that lies where the effect is, as it was made. */
    private static ParticleEmitter lying(String name, String mesh) {
        ParticleEmitter emitter = emitter(name, 0f, FOR_GOOD, 0f);
        ParticleConfig config = emitter.config;
        config.setAutoPrewarm(false);
        config.setMaxParticles(1);
        config.shape.setShape(new Dot());
        config.setStartSize(cube(NumberFunction.constant(1f)));
        EmissionSetting.Burst once = new EmissionSetting.Burst();
        once.setCount(NumberFunction.constant(1));
        config.emission.getBursts().add(once);
        ParticleRendererSetting renderer = config.renderer;
        renderer.setRenderMode(ParticleRendererSetting.Mode.Model);
        ObjModelSource source = new ObjModelSource(modelId(mesh));
        source.setFlipV(false);
        renderer.setModel(new MeshData(source));
        renderer.setShade(false);
        return emitter;
    }

    private static void shader(
            ParticleConfig config, String shader, BlendMode.Preset blend, float[] fall, float[] sheet) {
        CompoundTag uniforms = new CompoundTag();
        uniforms.put("Fall", floats(fall));
        uniforms.put("Sheet", floats(sheet));
        CompoundTag data = new CompoundTag();
        data.put("uniforms", uniforms);
        data.put("hdrUniforms", new CompoundTag());
        CompoundTag tag = new CompoundTag();
        tag.put("shaderData", data);
        CustomShaderMaterial material = new CustomShaderMaterial(id(shader));
        material.deserializeAdditionalNBT(tag, Minecraft.getInstance().level.registryAccess());
        if (material.isCompiledError()) {
            throw new IllegalStateException(shader + ": " + material.getCompiledErrorMessage());
        }
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(blend.create());
        slot.setDepthMask(blend == BlendMode.Preset.OPAQUE);
        slot.setCull(false);
        only(config, slot);
    }

    private static ListTag floats(float[] values) {
        ListTag list = new ListTag();
        for (float value : values) {
            list.add(FloatTag.valueOf(value));
        }
        return list;
    }

    /** Where the lava is a tick later than the row before, from its spring to the lake. */
    private record Row(float z, float y) {}

    /** Down a path, its corners rounded off. */
    private static List<Row> course(List<Step> path) {
        List<Row> rows = new ArrayList<>();
        float speed = SPRING_SPEED;
        int leg = 0;
        float along = 0f;
        while (leg < path.size() - 1) {
            Step a = path.get(leg);
            Step b = path.get(leg + 1);
            float length = (float) Math.hypot(b.z - a.z, b.y - a.y);
            if (along >= length) {
                along -= length;
                leg++;
                continue;
            }
            float done = along / length;
            rows.add(new Row(a.z + (b.z - a.z) * done, a.y + (b.y - a.y) * done));
            along += speed / 20f;
            speed = Math.min(TOP_SPEED, speed + PULL * Math.max(0.1f, (a.y - b.y) / length) / 20f);
        }
        Step end = path.getLast();
        rows.add(new Row(end.z, end.y));
        for (int round = 0; round < 6; round++) {
            List<Row> before = List.copyOf(rows);
            for (int i = 1; i < rows.size() - 1; i++) {
                Row a = before.get(i - 1);
                Row b = before.get(i);
                Row c = before.get(i + 1);
                rows.set(i, new Row((a.z + 2 * b.z + c.z) / 4, (a.y + 2 * b.y + c.y) / 4));
            }
        }
        return rows;
    }

    /** Points in rows of {@code across} + 1, with how far across and down each is. */
    private record Grid(int across, List<Vector3f> points, List<float[]> uvs) {}

    /**
     * A sheet down {@code rows}, {@code lift} blocks off them and {@code bulge} more in its middle, its sides going back
     * into the rock.
     */
    private static Grid sheet(Kind kind, List<Row> rows, float wider, float lift, float bulge) {
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        int last = rows.size() - 1;
        for (int i = 0; i <= last; i++) {
            Row row = rows.get(i);
            Row before = rows.get(Math.max(0, i - 1));
            Row after = rows.get(Math.min(last, i + 1));
            float dz = after.z - before.z;
            float dy = after.y - before.y;
            float length = (float) Math.hypot(dz, dy);
            float down = (float) i / last;
            float half = kind.width * wider * (kind.narrowing + (1 - kind.narrowing) * down) / 2;
            for (int k = 0; k <= ACROSS; k++) {
                float u = (float) k / ACROSS;
                float side = u * 2 - 1;
                // folds that run down it, so it is not one smooth roll
                float fold = 0.16f * (float) Math.sin(side * 7.1 + down * 2.3) + 0.1f * (float) Math.sin(side * 13.7 - down * 3.1);
                float off = lift + (bulge + fold) * (1 - side * side) - 0.5f * side * side * side * side;
                // away from the rock is across the way down: forward and up
                points.add(new Vector3f(side * half, row.y + dz / length * off, row.z - dy / length * off));
                uvs.add(new float[] {u, down});
            }
        }
        return new Grid(ACROSS, points, uvs);
    }

    /** The lake round the landing, just over it. */
    private static Grid disc(float radius) {
        int cells = 8;
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        for (int i = 0; i <= cells; i++) {
            for (int k = 0; k <= cells; k++) {
                float u = (float) k / cells;
                float v = (float) i / cells;
                points.add(new Vector3f((u * 2 - 1) * radius, 0.12f, (v * 2 - 1) * radius));
                uvs.add(new float[] {u, v});
            }
        }
        return new Grid(cells, points, uvs);
    }

    private static void mesh(String name, Grid grid) {
        int across = grid.across + 1;
        int rows = grid.points.size() / across;
        StringBuilder obj = new StringBuilder();
        for (int i = 0; i < grid.points.size(); i++) {
            Vector3f at = grid.points.get(i);
            int row = i / across;
            int k = i % across;
            Vector3f aside = new Vector3f(grid.points.get(row * across + Math.min(k + 1, across - 1)))
                    .sub(grid.points.get(row * across + Math.max(k - 1, 0)));
            Vector3f down = new Vector3f(grid.points.get(Math.min(row + 1, rows - 1) * across + k))
                    .sub(grid.points.get(Math.max(row - 1, 0) * across + k));
            Vector3f out = down.cross(aside).normalize();
            obj.append(String.format(Locale.ROOT, "v %.4f %.4f %.4f%n", at.x, at.y, at.z));
            obj.append(String.format(Locale.ROOT, "vt %.4f %.4f%n", grid.uvs.get(i)[0], grid.uvs.get(i)[1]));
            obj.append(String.format(Locale.ROOT, "vn %.4f %.4f %.4f%n", out.x, out.y, out.z));
        }
        for (int row = 0; row < rows - 1; row++) {
            for (int k = 1; k < across; k++) {
                int a = row * across + k;
                int b = a + across;
                obj.append(String.format(Locale.ROOT, "f %1$d/%1$d/%1$d %2$d/%2$d/%2$d %3$d/%3$d/%3$d %4$d/%4$d/%4$d%n",
                        a, b, b + 1, a + 1));
            }
        }
        File file = AssetFolders.fileAt(NS + "/" + modelId(name).getPath());
        try {
            Files.createDirectories(file.toPath().getParent());
            Files.writeString(file.toPath(), obj.toString().replace("\r\n", "\n"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ResourceLocation modelId(String name) {
        return id("models/" + FOLDER + name + ".obj");
    }
}
