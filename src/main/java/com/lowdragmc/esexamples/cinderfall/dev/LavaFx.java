package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.lowdraglib2.math.HDRColor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.RandomConstant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.ECBCurves;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Box;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.lowdragmc.photon.gui.editor.FXProject;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.Vector2i;
import org.joml.Vector3f;

/**
 * Makes the arena's lava falls: Photon effects of strands of lava that pour over a lip, stretch as they gather speed and
 * break up in the lake, throwing up drops, embers and smoke.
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

    /**
     * @param width blocks across where it lands
     * @param narrowing how much of that it is across at its spring
     * @param coarse how much bigger its strands are, and how many times fewer, than those of one seen up close
     * @param path what it runs down, z and y from where it lands
     */
    public record Kind(String name, float width, float narrowing, float coarse, List<Step> path) {

        public String id() {
            return NS + ":" + FOLDER + name;
        }

        float height() {
            return path.getFirst().y;
        }

        /** The names of its emitters. */
        public List<String> parts() {
            return this == MOUTH
                    ? List.of("Body", "Hot streaks", "Boil", "Smoke", "Drops", "Embers")
                    : List.of("Body", "Hot streaks", "Boil", "Smoke");
        }

        /** The middle of the box all of it stays in, embers and smoke too. */
        public Vector3f boundsCenter() {
            return new Vector3f(0f, height() / 2f + 2f, path.getFirst().z / 2f + 1f);
        }

        public Vector3f boundsSize() {
            return new Vector3f(width + 8f, height() + 8f, -path.getFirst().z + 8f);
        }
    }

    public record Step(float z, float y) {}

    /** Out of the dragon's mouth: down its throat, over its tongue and off its jaw. */
    public static final Kind MOUTH = new Kind("mouth_fall", 6.8f, 0.68f, 1f, List.of(
            new Step(-7.7f, 14.6f), new Step(-6.2f, 9.5f), new Step(-3.8f, 7.6f), new Step(-1.3f, 6.2f),
            new Step(-0.5f, 3.6f), new Step(0f, -0.3f)));
    /** Down the terraces behind the gate. */
    public static final Kind TERRACE = new Kind("terrace_fall", 4.4f, 0.85f, 1.8f, List.of(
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
        return new Kind(name, 3.4f, 0.9f, 1.6f,
                shape.stream().map(step -> new Step(step.z, step.y * taller)).toList());
    }

    private LavaFx() {}

    /**
     * Writes the textures and an effect for each of {@code kinds}. On the client thread. A running game goes on playing
     * the ones it was started with.
     */
    public static void build(List<Kind> kinds) {
        texture("strand", 64, 64, LavaFx::strands);
        texture("blob", 32, 8, LavaFx::blobs);
        texture("smoke", 64, 16, LavaFx::smoke);
        for (Kind kind : kinds) {
            write(kind);
        }
    }

    private static void write(Kind kind) {
        Flow flow = Flow.down(kind.path);
        float w = kind.width;
        float c = kind.coarse;
        FX fx = new FX();
        List<ParticleEmitter> parts = new ArrayList<>(List.of(
                // the body: broad strands that hide one another, and in front of them thinner, hotter ones
                strands("Body", kind, flow, 0.85f * w / c, size(0.6f * c, 1.15f * c),
                        size(0.9f * c, 1.7f * c), 0f, gradient(0xFFFFE9B0, 0xFFFFC890, 0xFFFFAA68, 0xFFF89058)),
                strands("Hot streaks", kind, flow, 0.36f * w / c, size(0.25f * c, 0.5f * c),
                        size(0.9f * c, 2.2f * c), 0.35f, gradient(0xFFFFFFFF, 0xFFFFF0C0, 0xFFFFD890)),
                boil(w, c),
                smoke(w)));
        if (kind == MOUTH) {
            // too small to be seen from the floor on the others
            parts.add(drops(w));
            parts.add(embers(w, kind.height()));
        }
        // out of view it is not drawn; the box does not turn with the fall, so it is as deep as it is wide
        float around = Math.max(w / 2f, -kind.path.getFirst().z) + 4f;
        AABB reach = new AABB(-around, -2, -around, around, kind.height() + 6, around);
        for (ParticleEmitter part : parts) {
            ParticleRendererSetting renderer = part.config.renderer;
            renderer.getCull().setEnable(true);
            renderer.getCull().setCullBox(reach);
            renderer.setUseGPUInstance(true);
        }
        fx.getFxData().objects().addAll(parts);

        CompoundTag tag = fx.serializeNBT(Minecraft.getInstance().level.registryAccess());
        tag.putInt("version", FXProject.VERSION);
        File file = AssetFolders.fileAt(NS + "/fx/" + FOLDER + kind.name + FX.SUFFIX);
        try {
            Files.createDirectories(file.toPath().getParent());
            NbtIo.writeCompressed(tag, file.toPath());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---- what a fall is made of

    /** Strands running down the fall's whole path, {@code front} blocks before it. */
    private static ParticleEmitter strands(
            String name, Kind kind, Flow flow, float perTick, NumberFunction across, NumberFunction along, float front,
            NumberFunction color) {
        float from = kind.width * kind.narrowing;
        ParticleEmitter emitter = emitter(name, perTick, flow.ticks, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSize(new NumberFunction3(across, along, across));
        Step spring = kind.path.getFirst();
        box(config, new Vector3f(0, spring.y, spring.z + front), new Vector3f(from - 0.6f, 0.4f, 0.5f));
        // out to the width it lands with
        float spread = (kind.width - from) / 2f / (flow.ticks / 20f);
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(
                new NumberFunction3(new RandomConstant(-spread, spread), flow.y(), flow.z()));
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(color);
        sheet(config, 4);
        ParticleRendererSetting renderer = config.renderer;
        renderer.setRenderMode(ParticleRendererSetting.Mode.StretchedBillboard);
        renderer.setLengthScale(1f);
        renderer.setVelocityScale(0.24f);
        renderer.setMaxParticleSize(0f);
        solid(renderer, "strand", 1.15f);
        return emitter;
    }

    /** The lake heaving where the fall goes in. */
    private static ParticleEmitter boil(float w, float c) {
        ParticleEmitter emitter = emitter("Boil", 0.9f * w / (c * c), 11, 1.4f);
        ParticleConfig config = emitter.config;
        config.setStartSize(cube(size(0.2f * c, 0.6f * c)));
        box(config, new Vector3f(0, 0f, 0.1f), new Vector3f(w * 0.92f, 0.1f, 1f));
        config.sizeOverLifetime.setEnable(true);
        config.sizeOverLifetime.setSize(cube(curve(0f, 1f, 0f, 0.55f, 0.25f, 1f, 0.6f, 0.8f, 1f, 0f)));
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(gradient(0xFFFFFFFF, 0xFFFFE0A0, 0xFFE07038));
        sheet(config, 4);
        solid(config.renderer, "blob", 1.2f);
        return emitter;
    }

    /** Drops thrown up out of it, falling back. */
    private static ParticleEmitter drops(float w) {
        ParticleEmitter emitter = emitter("Drops", 0.18f * w, 32, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSpeed(between(2.8f, 7.5f));
        config.setStartSize(cube(size(0.08f, 0.24f)));
        config.setGravityModifier(NumberFunction.constant(1f));
        box(config, new Vector3f(0, 0.1f, 0.3f), new Vector3f(w, 0.1f, 0.8f));
        drift(config, 1.6f, 0.8f);
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(gradient(0xFFFFF4D0, 0xFFFFC070, 0xFFD85028));
        sheet(config, 4);
        solid(config.renderer, "blob", 1.2f);
        return emitter;
    }

    /** Sparks carried up by the heat along the fall. */
    private static ParticleEmitter embers(float w, float height) {
        ParticleEmitter emitter = emitter("Embers", 0.09f * w, 80, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSpeed(between(0.9f, 2.4f));
        config.setStartLifetime(between(35, 80));
        config.setStartSize(cube(size(0.06f, 0.15f)));
        float reach = Math.min(height * 0.5f, 6f);
        box(config, new Vector3f(0, reach / 2, 0.6f), new Vector3f(w * 1.2f, reach, 0.8f));
        drift(config, 0.5f, 0.5f);
        config.noise.setEnable(true);
        config.noise.setStrength(cube(NumberFunction.constant(0.7f)));
        config.noise.setFrequency(0.4f);
        config.sizeOverLifetime.setEnable(true);
        config.sizeOverLifetime.setSize(cube(curve(0f, 1f, 0f, 1f, 0.6f, 0.9f, 1f, 0f)));
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(gradient(0xFFFFF0B0, 0xFFFFA040, 0xFFE04018));
        sheet(config, 4);
        solid(config.renderer, "blob", 1.4f);
        return emitter;
    }

    /** Thin dark smoke off the landing, lit from below as it leaves. */
    private static ParticleEmitter smoke(float w) {
        ParticleEmitter emitter = emitter("Smoke", 0.05f * w, 90, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSpeed(between(0.8f, 1.5f));
        config.setStartLifetime(between(50, 90));
        config.setStartSize(cube(size(1.4f, 2.6f)));
        // from behind the lava, which hides it, so it shows round the fall and not over it
        box(config, new Vector3f(0, 0.8f, -0.7f), new Vector3f(w * 1.2f, 0.4f, 0.5f));
        drift(config, 0.4f, 0f);
        config.sizeOverLifetime.setEnable(true);
        config.sizeOverLifetime.setSize(cube(curve(0f, 2f, 0f, 0.4f, 0.4f, 0.8f, 1f, 1f)));
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(gradient(0x00C05018, 0x28A04018, 0x38402018, 0x20281C1A, 0x00201818));
        sheet(config, 4);
        TextureMaterial material = new TextureMaterial(textureId("smoke"));
        material.setDiscardThreshold(0.01f);
        material.getSoftParticles().setEnable(true);
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(BlendMode.Preset.ALPHA.create());
        slot.setCull(false);
        config.renderer.getMaterials().clear();
        config.renderer.getMaterials().add(slot);
        config.renderer.setOrderInLayer(1);
        return emitter;
    }

    // ---- parts of an emitter

    /**
     * One that never ends and is already in full flow when it is first seen. That takes simulating whole loops of it
     * until the longest {@code lifetime} is over, so a loop is as long as one.
     */
    private static ParticleEmitter emitter(String name, float perTick, int lifetime, float speed) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        ParticleConfig config = emitter.config;
        config.setLooping(true);
        config.setAutoPrewarm(true);
        config.setDuration(lifetime);
        config.setStartLifetime(NumberFunction.constant(lifetime));
        config.setStartSpeed(NumberFunction.constant(speed));
        config.setMaxParticles(600);
        config.emission.setEmissionRate(NumberFunction.constant(perTick));
        config.physics.setEnable(false);
        return emitter;
    }

    private static void box(ParticleConfig config, Vector3f at, Vector3f size) {
        config.shape.setShape(new Box());
        config.shape.setPosition(new NumberFunction3(at.x, at.y, at.z));
        config.shape.setScale(new NumberFunction3(size.x, size.y, size.z));
    }

    /**
     * Carries each particle up to {@code aside} blocks a second to either side and {@code out} away from the fall. The
     * upward speed is the start speed: what is random along two axes here goes by one and the same number.
     */
    private static void drift(ParticleConfig config, float aside, float out) {
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(
                new NumberFunction3(between(-aside, aside), NumberFunction.constant(0f), NumberFunction.constant(out)));
    }

    /** One of a strip's {@code frames} pictures for as long as the particle lives. */
    private static void sheet(ParticleConfig config, int frames) {
        config.uvAnimation.setEnable(true);
        config.uvAnimation.setTiles(new Vector2i(frames, 1));
        config.uvAnimation.setStartFrame(new RandomConstant(0, frames));
    }

    /** Cut out rather than blended, and hiding what is behind it: thick lava, in any order. */
    private static void solid(ParticleRendererSetting renderer, String texture, float glow) {
        TextureMaterial material = new TextureMaterial(textureId(texture));
        material.setDiscardThreshold(0.5f);
        material.setHdrMode(TextureMaterial.HDRMode.MULTIPLICATIVE);
        material.setHdr(new HDRColor(1f, 1f, 1f, 1f, glow));
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(BlendMode.Preset.OPAQUE.create());
        slot.setDepthMask(true);
        slot.setCull(false);
        renderer.getMaterials().clear();
        renderer.getMaterials().add(slot);
    }

    private static NumberFunction between(float a, float b) {
        return new RandomConstant(a, b);
    }

    /** A size in blocks: a particle's is from its middle to its edge. */
    private static NumberFunction size(float a, float b) {
        return new RandomConstant(a / 2f, b / 2f);
    }

    private static NumberFunction3 cube(NumberFunction all) {
        return new NumberFunction3(all, all, all);
    }

    private static NumberFunction gradient(int... argb) {
        return new Gradient(new GradientColor(argb));
    }

    /** Straight lines between keys: time, then the value as a part of the way from {@code lower} to {@code upper}. */
    private static Curve curve(float lower, float upper, float... keys) {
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

    /** The speed of the lava down a path, tick by tick. */
    private record Flow(int ticks, List<Step> speeds) {

        static Flow down(List<Step> path) {
            List<Step> speeds = new ArrayList<>();
            float speed = SPRING_SPEED;
            int leg = 0;
            float along = 0f;
            while (leg < path.size() - 1) {
                Step a = path.get(leg);
                Step b = path.get(leg + 1);
                float length = (float) Math.hypot(b.z - a.z, b.y - a.y);
                float dz = (b.z - a.z) / length;
                float dy = (b.y - a.y) / length;
                speeds.add(new Step(dz * speed, dy * speed));
                along += speed / 20f;
                speed = Math.min(TOP_SPEED, speed + PULL * Math.max(0.1f, -dy) / 20f);
                if (along >= length) {
                    along -= length;
                    leg++;
                }
            }
            return new Flow(speeds.size(), speeds);
        }

        NumberFunction y() {
            return over(speeds.stream().map(Step::y).toList());
        }

        NumberFunction z() {
            return over(speeds.stream().map(Step::z).toList());
        }

        /** The speeds as a curve of fewer keys, moved up or down so that over a lifetime it goes just as far. */
        private static NumberFunction over(List<Float> speeds) {
            int ticks = speeds.size();
            float[] keys = new float[Math.min(ticks, 24)];
            int legs = keys.length - 1;
            for (int i = 0; i <= legs; i++) {
                keys[i] = speeds.get(Math.round((float) i / legs * (ticks - 1)));
            }
            float missing = 0f;
            for (int tick = 0; tick < ticks; tick++) {
                float at = (float) tick / ticks * legs;
                int leg = (int) at;
                missing += speeds.get(tick) - Mth.lerp(at - leg, keys[leg], keys[leg + 1]);
            }
            float lower = Float.MAX_VALUE;
            float upper = -Float.MAX_VALUE;
            for (int i = 0; i <= legs; i++) {
                keys[i] += missing / ticks;
                lower = Math.min(lower, keys[i]);
                upper = Math.max(upper, keys[i]);
            }
            float[] data = new float[keys.length * 2];
            for (int i = 0; i <= legs; i++) {
                data[2 * i] = (float) i / legs;
                data[2 * i + 1] = (keys[i] - lower) / (upper - lower);
            }
            return curve(lower, upper, data);
        }
    }

    // ---- the pictures

    /** Dark crust to white-hot. */
    private static final int[] HEAT = {
        0x7A1404, 0xA82206, 0xD63A08, 0xF2580C, 0xFF7C14, 0xFF9E22, 0xFFC03C, 0xFFDC6A, 0xFFF2B0
    };

    /** Four strands 16 texels across and 64 long: hot down the middle, crusting at the ragged edges. */
    private static void strands(NativeImage image, Random random) {
        for (int k = 0; k < 4; k++) {
            float[] left = wander(random, 64, 0.5f, 3.5f);
            float[] right = wander(random, 64, 0.5f, 3.5f);
            float[] core = wander(random, 64, 5f, 10f);
            float[] heat = wander(random, 64, -1.2f, 1.2f);
            for (int y = 0; y < 64; y++) {
                float end = Math.min(y, 63 - y);
                float taper = end < 14 ? (float) Math.pow(1 - end / 14f, 2) * 7.5f : 0f;
                for (int x = 0; x < 16; x++) {
                    float in = Math.min(x + 0.5f - left[y] - taper, 15.5f - x - right[y] - taper);
                    if (in < 0) {
                        continue;
                    }
                    float hot = 7f - Math.abs(x - core[y]) * 0.95f + heat[y];
                    if (in < 1f) {
                        hot = Math.min(hot, 1.5f);
                    }
                    put(image, k * 16 + x, y, hot);
                }
            }
        }
    }

    /** A line that wanders between two values, a step every few texels. */
    private static float[] wander(Random random, int length, float low, float high) {
        float[] out = new float[length];
        float from = low + random.nextFloat() * (high - low);
        for (int at = 0; at < length;) {
            int run = 5 + random.nextInt(9);
            float to = low + random.nextFloat() * (high - low);
            for (int i = 0; i < run && at < length; i++, at++) {
                out[at] = from + (to - from) * i / run;
            }
            from = to;
        }
        return out;
    }

    /** Four lumps, square as the scene's own sparks and flames are, hotter on top. */
    private static void blobs(NativeImage image, Random random) {
        for (int k = 0; k < 4; k++) {
            int across = 5 + random.nextInt(4);
            int up = 5 + random.nextInt(4);
            for (int y = 0; y < up; y++) {
                for (int x = 0; x < across; x++) {
                    put(image, k * 8 + (8 - across) / 2 + x, (8 - up) / 2 + y,
                            6.4f - 0.45f * y + (random.nextFloat() - 0.5f) * 2.4f);
                }
            }
        }
    }

    private static void smoke(NativeImage image, Random random) {
        for (int k = 0; k < 4; k++) {
            float[][] puffs = new float[5][];
            for (int i = 0; i < puffs.length; i++) {
                puffs[i] = new float[] {5 + random.nextFloat() * 6, 5 + random.nextFloat() * 6, 3 + random.nextFloat() * 2};
            }
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    float thick = 0;
                    for (float[] puff : puffs) {
                        thick += Math.max(0, 1 - (float) Math.hypot(x + 0.5f - puff[0], y + 0.5f - puff[1]) / puff[2]);
                    }
                    int alpha = Math.min(4, Math.round(thick * 3f)) * 255 / 4;
                    image.setPixelRGBA(k * 16 + x, y, alpha << 24 | 0xFFFFFF);
                }
            }
        }
    }

    private static void put(NativeImage image, int x, int y, float heat) {
        int rgb = HEAT[Math.clamp(Math.round(heat), 0, HEAT.length - 1)];
        // an image's pixel is ABGR
        image.setPixelRGBA(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF);
    }

    static ResourceLocation textureId(String name) {
        return ResourceLocation.fromNamespaceAndPath(NS, "textures/fx/" + FOLDER + name + ".png");
    }

    private static void texture(String name, int width, int height, BiConsumer<NativeImage, Random> painter) {
        File file = AssetFolders.fileAt(NS + "/" + textureId(name).getPath());
        try (NativeImage image = new NativeImage(width, height, true)) {
            painter.accept(image, new Random(name.hashCode()));
            Files.createDirectories(file.toPath().getParent());
            image.writeToFile(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
