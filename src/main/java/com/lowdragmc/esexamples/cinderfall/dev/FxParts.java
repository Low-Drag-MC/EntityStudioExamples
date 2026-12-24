package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.lowdraglib2.math.HDRColor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.CustomShaderMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.ObjModelSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.RandomConstant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.ECBCurves;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Box;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.MeshData;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.lowdragmc.photon.gui.editor.FXProject;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Vector2i;
import org.joml.Vector3f;

/** What the arena's Photon effects are made with: emitters, materials, curves and pictures. */
final class FxParts {

    static final String NS = ArenaAssets.NS;

    private FxParts() {}

    // ---- files

    /** Writes an effect of {@code parts}, none of them drawn while {@code reach} round its origin is out of view. */
    static void write(String name, List<ParticleEmitter> parts, AABB reach) {
        FX fx = new FX();
        for (ParticleEmitter part : parts) {
            ParticleRendererSetting renderer = part.config.renderer;
            renderer.getCull().setEnable(true);
            renderer.getCull().setCullBox(reach);
            renderer.setUseGPUInstance(true);
        }
        fx.getFxData().objects().addAll(parts);
        CompoundTag tag = fx.serializeNBT(Minecraft.getInstance().level.registryAccess());
        tag.putInt("version", FXProject.VERSION);
        File file = AssetFolders.fileAt(NS + "/fx/" + name + FX.SUFFIX);
        try {
            Files.createDirectories(file.toPath().getParent());
            NbtIo.writeCompressed(tag, file.toPath());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    static ResourceLocation textureId(String name) {
        return id("textures/fx/" + name + ".png");
    }

    static void texture(String name, int width, int height, BiConsumer<NativeImage, Random> painter) {
        File file = AssetFolders.fileAt(NS + "/" + textureId(name).getPath());
        try (NativeImage image = new NativeImage(width, height, true)) {
            painter.accept(image, new Random(name.hashCode()));
            Files.createDirectories(file.toPath().getParent());
            image.writeToFile(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---- emitters

    /**
     * One that never ends and is already in full flow when it is first seen. That takes simulating whole loops of it
     * until the longest {@code lifetime} is over, so a loop is as long as one.
     */
    static ParticleEmitter emitter(String name, float perTick, int lifetime, float speed) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        ParticleConfig config = emitter.config;
        config.setLooping(true);
        config.setAutoPrewarm(true);
        config.setDuration(lifetime);
        config.setStartLifetime(NumberFunction.constant(lifetime));
        config.setStartSpeed(NumberFunction.constant(speed));
        config.setMaxParticles(800);
        config.emission.setEmissionRate(NumberFunction.constant(perTick));
        config.physics.setEnable(false);
        return emitter;
    }

    /** Ticks what lasts is there before it is put down anew: a loop of its emitter. */
    private static final int FOR_GOOD = 1_000_000;

    /** One of {@code count} particles that stay as they are put down. */
    static ParticleEmitter lasting(String name, int count) {
        ParticleEmitter emitter = emitter(name, 0f, FOR_GOOD, 0f);
        ParticleConfig config = emitter.config;
        config.setAutoPrewarm(false);
        // the ones going still count as the new ones come
        config.setMaxParticles(2 * count);
        burst(config, count);
        return emitter;
    }

    /** {@code count} particles at once, {@code after} ticks from the start, each there for {@code lifetime}; and no more. */
    static ParticleEmitter once(String name, int count, int after, int lifetime) {
        ParticleEmitter emitter = emitter(name, 0f, lifetime, 0f);
        ParticleConfig config = emitter.config;
        config.setLooping(false);
        config.setAutoPrewarm(false);
        config.setStartDelay(NumberFunction.constant(after));
        burst(config, count);
        return emitter;
    }

    /** Has {@code count} more start at once as each loop of it begins. */
    static void burst(ParticleConfig config, int count) {
        EmissionSetting.Burst burst = new EmissionSetting.Burst();
        burst.setCount(NumberFunction.constant(count));
        config.emission.getBursts().add(burst);
    }

    /** {@code perTick} of them from {@code after} ticks on for {@code during}, each there for {@code lifetime}; and no more. */
    static ParticleEmitter flow(String name, float perTick, int after, int during, int lifetime) {
        ParticleEmitter emitter = emitter(name, perTick, lifetime, 0f);
        ParticleConfig config = emitter.config;
        config.setLooping(false);
        config.setAutoPrewarm(false);
        config.setStartDelay(NumberFunction.constant(after));
        config.setDuration(during);
        return emitter;
    }

    static void box(ParticleConfig config, Vector3f at, Vector3f size) {
        config.shape.setShape(new Box());
        config.shape.setPosition(new NumberFunction3(at.x, at.y, at.z));
        config.shape.setScale(new NumberFunction3(size.x, size.y, size.z));
    }

    /**
     * Carries each particle up to {@code aside} blocks a second to either side and {@code out} forward (+z). The upward
     * speed is the start speed: what is random along two axes here goes by one and the same number.
     */
    static void drift(ParticleConfig config, float aside, float out) {
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(
                new NumberFunction3(between(-aside, aside), NumberFunction.constant(0f), NumberFunction.constant(out)));
    }

    static void wander(ParticleConfig config, float strength, float frequency) {
        config.noise.setEnable(true);
        config.noise.setStrength(cube(NumberFunction.constant(strength)));
        config.noise.setFrequency(frequency);
    }

    /** One of a strip's {@code frames} pictures for as long as the particle lives. */
    static void sheet(ParticleConfig config, int frames) {
        config.uvAnimation.setEnable(true);
        config.uvAnimation.setTiles(new Vector2i(frames, 1));
        config.uvAnimation.setStartFrame(new RandomConstant(0, frames));
    }

    static void sizes(ParticleConfig config, Curve overLifetime) {
        config.sizeOverLifetime.setEnable(true);
        config.sizeOverLifetime.setSize(cube(overLifetime));
    }

    static void colors(ParticleConfig config, int... argb) {
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(gradient(argb));
    }

    /** Drawn out along the way it goes, by {@code velocityScale} of its speed. */
    static void streak(ParticleConfig config, float velocityScale) {
        ParticleRendererSetting renderer = config.renderer;
        renderer.setRenderMode(ParticleRendererSetting.Mode.StretchedBillboard);
        renderer.setLengthScale(1f);
        renderer.setVelocityScale(velocityScale);
    }

    /** Before the smoke (-1), which is before all else: what lies on the ground covers none of it. */
    static final int ON_THE_GROUND = -2;

    /** Lying on the ground, as large as it is made however near one is. */
    static void flat(ParticleConfig config) {
        config.renderer.setRenderMode(ParticleRendererSetting.Mode.Horizontal);
        config.renderer.setMaxParticleSize(0f);
        config.renderer.setOrderInLayer(ON_THE_GROUND);
    }

    /** Turned any way in its own picture's plane as it starts, and by {@code spin} degrees a second after. */
    static void tumbles(ParticleConfig config, float spin) {
        config.setStartRotation(new NumberFunction3(
                NumberFunction.constant(0f), NumberFunction.constant(0f), between(0f, 360f)));
        if (spin != 0) {
            config.rotationOverLifetime.setEnable(true);
            config.rotationOverLifetime.setRoll(between(-spin, spin));
        }
    }

    /**
     * A picture blended over what is behind it, {@code glow} times as bright: over 1 it blooms. Fades out within
     * {@code soft} blocks of what it runs into, or not at 0.
     */
    static void picture(ParticleConfig config, String texture, BlendMode.Preset blend, float glow, float soft) {
        TextureMaterial material = new TextureMaterial(textureId(texture));
        material.setDiscardThreshold(0.004f);
        material.setHdrMode(TextureMaterial.HDRMode.MULTIPLICATIVE);
        material.setHdr(new HDRColor(1f, 1f, 1f, 1f, glow));
        if (soft > 0) {
            material.getSoftParticles().setEnable(true);
            material.getSoftParticles().distance = soft;
        }
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(blend.create());
        slot.setCull(false);
        only(config, slot);
    }

    /** Drawn by the namespace's shader {@code name}. What is OPAQUE writes depth. On the client thread. */
    static void shader(
            ParticleConfig config, String name, BlendMode.Preset blend, Map<String, float[]> uniforms) {
        shader(config, name, blend, uniforms, Map.of());
    }

    /** With these {@code pictures} as well: a sampler of its to a texture's name. */
    static void shader(ParticleConfig config, String name, BlendMode.Preset blend, Map<String, float[]> uniforms,
            Map<String, String> pictures) {
        CompoundTag values = new CompoundTag();
        uniforms.forEach((uniform, value) -> {
            ListTag list = new ListTag();
            for (float part : value) {
                list.add(FloatTag.valueOf(part));
            }
            values.put(uniform, list);
        });
        CompoundTag data = new CompoundTag();
        data.put("uniforms", values);
        data.put("hdrUniforms", new CompoundTag());
        CompoundTag samplers = new CompoundTag();
        pictures.forEach((sampler, picture) -> {
            CompoundTag texture = new CompoundTag();
            texture.putString("type", "texture");
            texture.putString("resource", textureId(picture).toString());
            samplers.put(sampler, texture);
        });
        data.put("samplers", samplers);
        CompoundTag tag = new CompoundTag();
        tag.put("shaderData", data);
        CustomShaderMaterial material = new CustomShaderMaterial(id(name));
        material.deserializeAdditionalNBT(tag, Minecraft.getInstance().level.registryAccess());
        if (material.isCompiledError()) {
            throw new IllegalStateException(name + ": " + material.getCompiledErrorMessage());
        }
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(blend.create());
        slot.setDepthMask(blend == BlendMode.Preset.OPAQUE);
        slot.setCull(false);
        only(config, slot);
    }

    /** Drawn over whatever stands before it: what faces the camera from the skin of a body is half inside that body. */
    static ParticleEmitter over(ParticleEmitter emitter) {
        emitter.config.renderer.getMaterials().forEach(slot -> slot.setDepthTest(false));
        return emitter;
    }

    static void only(ParticleConfig config, MaterialSetting slot) {
        config.renderer.getMaterials().clear();
        config.renderer.getMaterials().add(slot);
    }

    // ---- meshes

    /** Points in rows of {@code across} + 1, with how far across and down each is. */
    record Grid(int across, List<Vector3f> points, List<float[]> uvs) {}

    /** Writes {@code grid} as the model {@code name}, its faces looking where it rises. */
    static void mesh(String name, Grid grid) {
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
        return id("models/" + name + ".obj");
    }

    /** An emitter of one mesh that lies where the effect is, as it was made, for good. */
    static ParticleEmitter lying(String name, String mesh) {
        ParticleEmitter emitter = lasting(name, 1);
        lies(emitter.config, mesh);
        return emitter;
    }

    /** Has the particles be {@code mesh}, as it was made, where the effect is. */
    static void lies(ParticleConfig config, String mesh) {
        config.shape.setShape(new Dot());
        config.setStartSize(cube(NumberFunction.constant(1f)));
        model(config, mesh);
        config.renderer.setShade(false);
    }

    static void model(ParticleConfig config, String mesh) {
        ParticleRendererSetting renderer = config.renderer;
        renderer.setRenderMode(ParticleRendererSetting.Mode.Model);
        ObjModelSource source = new ObjModelSource(modelId(mesh));
        source.setFlipV(false);
        renderer.setModel(new MeshData(source));
    }

    // ---- numbers

    static NumberFunction between(float a, float b) {
        return new RandomConstant(a, b);
    }

    /** A size in blocks: a particle's is from its middle to its edge. */
    static NumberFunction size(float a, float b) {
        return new RandomConstant(a / 2f, b / 2f);
    }

    static NumberFunction3 cube(NumberFunction all) {
        return new NumberFunction3(all, all, all);
    }

    static NumberFunction gradient(int... argb) {
        return new Gradient(new GradientColor(argb));
    }

    /** Straight lines between keys: time, then the value as a part of the way from {@code lower} to {@code upper}. */
    static Curve curve(float lower, float upper, float... keys) {
        float[] data = new float[(keys.length / 2 - 1) * 8];
        for (int i = 0, k = 0; k + 3 < keys.length; k += 2) {
            float t0 = keys[k];
            float v0 = keys[k + 1];
            float t1 = keys[k + 2];
            float v1 = keys[k + 3];
            for (int c = 0; c <= 3; c++) {
                data[i++] = t0 + (t1 - t0) * c / 3f;
                data[i++] = v0 + (v1 - v0) * c / 3f;
            }
        }
        return new Curve(lower, upper, lower, upper, "lifetime", "", new ECBCurves(data));
    }

    // ---- pictures

    /** A soft point of light, white: its middle small and full, a wide faint halo round it. */
    static void glow(NativeImage image, Random random) {
        int n = image.getWidth();
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float r = (float) Math.hypot(x + 0.5f - n / 2f, y + 0.5f - n / 2f) / (n / 2f);
                float light = r >= 1 ? 0 : (float) (Math.exp(-r * r * 22) + 0.22 * Math.pow(1 - r, 2.5));
                white(image, x, y, light);
            }
        }
    }

    /** Four puffs side by side, each a cloud thinning out to nothing at its rim. */
    static void puffs(NativeImage image, Random random) {
        int n = image.getHeight();
        for (int k = 0; k < image.getWidth() / n; k++) {
            float[][] grids = new float[5][];
            for (int o = 0; o < grids.length; o++) {
                int cells = 3 << o;
                grids[o] = new float[(cells + 1) * (cells + 1)];
                for (int i = 0; i < grids[o].length; i++) {
                    grids[o][i] = random.nextFloat();
                }
            }
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    float u = (x + 0.5f) / n;
                    float v = (y + 0.5f) / n;
                    float cloud = 0;
                    float share = 0.5f;
                    for (int o = 0; o < grids.length; o++, share /= 2) {
                        cloud += share * smooth(grids[o], 3 << o, u, v);
                    }
                    float r = (float) Math.hypot(u - 0.5f, v - 0.5f) * 2;
                    float thick = Math.clamp((1 - r) * 1.5f, 0f, 1f) * Math.clamp((cloud - 0.22f - 0.3f * r) * 3f, 0f, 1f);
                    white(image, k * n + x, y, thick);
                }
            }
        }
    }

    /** Four flakes of ash side by side: torn little shapes, whole or not there. */
    static void flakes(NativeImage image, Random random) {
        int n = image.getHeight();
        for (int k = 0; k < image.getWidth() / n; k++) {
            float turn = random.nextFloat() * 6.28f;
            float phase = random.nextFloat() * 6.28f;
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    float dx = x + 0.5f - n / 2f;
                    float dy = y + 0.5f - n / 2f;
                    float along = (float) (dx * Math.cos(turn) + dy * Math.sin(turn)) / (n * 0.44f);
                    float across = (float) (dy * Math.cos(turn) - dx * Math.sin(turn)) / (n * 0.27f);
                    float angle = (float) Math.atan2(across, along);
                    float rim = 0.78f + 0.13f * (float) Math.sin(angle * 3 + phase) + 0.09f * (float) Math.sin(angle * 7 - phase);
                    white(image, k * n + x, y, Math.clamp((rim - (float) Math.hypot(along, across)) * 6f, 0f, 1f));
                }
            }
        }
    }

    private static float smooth(float[] grid, int cells, float u, float v) {
        int x = (int) (u * cells);
        int y = (int) (v * cells);
        float fx = u * cells - x;
        float fy = v * cells - y;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        int row = cells + 1;
        float top = grid[y * row + x] * (1 - fx) + grid[y * row + x + 1] * fx;
        float bottom = grid[(y + 1) * row + x] * (1 - fx) + grid[(y + 1) * row + x + 1] * fx;
        return top * (1 - fy) + bottom * fy;
    }

    static void white(NativeImage image, int x, int y, float alpha) {
        image.setPixelRGBA(x, y, Math.round(Math.clamp(alpha, 0f, 1f) * 255) << 24 | 0xFFFFFF);
    }
}
