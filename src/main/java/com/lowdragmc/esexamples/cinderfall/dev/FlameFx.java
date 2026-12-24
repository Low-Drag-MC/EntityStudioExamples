package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.photon.client.gameobject.emitter.data.RendererSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.ValueSpace;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.RandomColor;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * What every fire here is made of: pictures of burning gas ({@code tools/cinderfall/build_fire.py}), each a book whose
 * pages the shader turns, in the colours of the dragon's breath. One {@link #stands}, a {@link #row} of it goes on to
 * either side, {@link #licks} tear off and go up, {@link #bursts} break open; and the {@link #fumes} they leave. And the
 * arena's own flames made of them, as Photon effects, whose origin is the middle of the flame's foot.
 */
public final class FlameFx {

    private static final String FOLDER = "flame/";

    /** @param across blocks across its foot, {@code tall} up to where its tallest tongues come apart */
    public record Kind(String name, float across, float tall) {

        public String id() {
            return NS + ":" + FOLDER + name;
        }

        /** The box all of it stays in, whichever way its quads are turned. */
        public AABB reach() {
            float around = 0.4f * across + 0.7f * tall;
            return new AABB(-around, -0.2f * tall, -around, around, 2.1f * tall, around);
        }
    }

    /** The names of its emitters. */
    static final List<String> PARTS = List.of("Heart", "Tongues", "Sparks");
    /** Those of them that are fire. */
    static final List<String> BURNING = PARTS.subList(0, 2);

    public static final Kind SMALL = new Kind("small_flame", 2f, 3.2f);
    public static final Kind MIDDLE = new Kind("middle_flame", 2.6f, 4.3f);
    public static final Kind GREAT = new Kind("great_flame", 3.7f, 5.6f);
    static final List<Kind> KINDS = List.of(SMALL, MIDDLE, GREAT);

    /** One of the pictures: pages across it and down, pages to each fire in it, how many fires, a page's size. */
    private record Book(String name, int across, int down, int pages, int fires, int wide, int tall) {}

    private static final Book STAND = new Book("stand", 12, 8, 48, 2, 64, 80);
    private static final Book ROW = new Book("wall", 8, 6, 48, 1, 160, 76);
    private static final Book LICK = new Book("lick", 12, 8, 24, 4, 56, 96);
    private static final Book BURST = new Book("burst", 9, 8, 24, 3, 80, 80);

    /** So much of a page, from its foot, a fire that stands reaches up to. */
    private static final float REACHES = 0.72f;

    private FlameFx() {}

    /** Writes the effects. On the client thread, with the shader and the pictures where the running game reads them. */
    public static void build() {
        for (Kind kind : KINDS) {
            write(FOLDER + kind.name, standing(kind.across, kind.tall), kind.reach());
        }
    }

    /** A fire that stands where it is for good. */
    static List<ParticleEmitter> standing(float across, float tall) {
        ParticleEmitter heart = lasting(PARTS.get(0), 3);
        DragonFx.round(heart.config, 0.27f * across, 1f);
        stands(heart.config, tall, 1.05f);
        burnsOn(heart.config);

        ParticleEmitter tongues = emitter(PARTS.get(1), 0.16f, 20, 0f);
        tongues.config.setStartLifetime(between(13, 20));
        licks(tongues.config, 0.42f * tall, 1f);
        DragonFx.round(tongues.config, 0.22f * across, 1f);
        tongues.config.shape.setPosition(new NumberFunction3(0, 0.62f * tall, 0));
        DragonFx.rises(tongues.config, 0.35f * tall, 0.7f * tall);

        ParticleEmitter sparks = emitter(PARTS.get(2), 0.14f, 34, 0f);
        ParticleConfig config = sparks.config;
        config.setStartLifetime(between(16, 34));
        embers(config, 0.05f, 0.12f, 2.4f);
        DragonFx.round(config, 0.3f * across, 1f);
        config.shape.setPosition(new NumberFunction3(0, 0.4f * tall, 0));
        DragonFx.rises(config, 0.4f * tall, 0.9f * tall);
        wander(config, 0.7f, 0.6f);
        return List.of(heart, tongues, sparks);
    }

    /** Has the particles be embers, cooling and going out. */
    static void embers(ParticleConfig config, float least, float most, float bright) {
        config.setStartSize(cube(size(least, most)));
        sizes(config, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(config, 0xFFFFE8B0, 0xFFFFA040, 0xFFD84018);
        picture(config, "lava/glow", BlendMode.Preset.ADDITIVE, bright, 0f);
    }

    // ---- fire

    /**
     * Has the particles be fires standing about {@code tall} high on the ground they start from, upright whichever way
     * one looks; they catch as they start and go out as they end.
     */
    static void stands(ParticleConfig config, float tall, float bright) {
        float page = page(tall);
        upright(config, page * STAND.wide / STAND.tall, page);
        burns(config, STAND, 20f, bright, 1f, 0f);
    }

    /**
     * Like {@link #stands}, but a stretch of a fire that goes on to either side, {@code wide} of it, sinking to nothing
     * at both ends.
     */
    static void row(ParticleConfig config, float wide, float tall, float bright) {
        float pages = wide / pageOf(tall);
        upright(config, wide, page(tall));
        burns(config, ROW, 20f, bright, pages, 0.42f * pages);
    }

    /** How high the picture of a fire is that stands {@code tall}. */
    static float page(float tall) {
        return tall / REACHES;
    }

    /**
     * Has the particles, meshes whose picture goes from 0 to 1 along them, be fire {@code pages} of the row long. From
     * behind it is hardly there within {@code gone} blocks of the eye and whole from {@code whole} on; at 0 and 0 it is
     * as much there from either side.
     */
    static void along(ParticleConfig config, float pages, float sinks, float bright, float gone, float whole) {
        apart(config);
        burns(config, ROW, 20f, bright, pages, sinks,
                whole > gone ? Map.of("Near", new float[] {gone, whole}) : Map.of());
    }

    /** How long a page of the row is where it stands {@code tall} high, blocks. */
    static float pageOf(float tall) {
        return page(tall) * ROW.wide / ROW.tall;
    }

    /** Has the particles be pieces of fire torn off, about {@code tall} high, each burning out as its life goes by. */
    static void licks(ParticleConfig config, float tall, float bright) {
        // more than half of the page is what it rises through
        float page = tall * 1.8f;
        faces(config, page * LICK.wide / LICK.tall, page, 16f);
        burns(config, LICK, 0f, bright, 1f, 0f);
    }

    /** Has the particles be balls of fire {@code wide} across once open, then smoke, which thins out as they end. */
    static void bursts(ParticleConfig config, float wide, float bright) {
        float page = wide * 1.5f;
        faces(config, page, page, 180f);
        colors(config, 0xFF00FFFF, 0xFF55FFFF, 0xFFAAFFFF, 0x00FFFFFF);
        burns(config, BURST, 0f, bright, 1f, 0f);
    }

    /** Has {@link #bursts} go out before they turn to smoke: where there is so much fire, it would hide all of it. */
    static void smokeless(ParticleConfig config) {
        colors(config, 0xFF00FFFF, 0xFF38FFFF, 0xFF70FFFF, 0x00A8FFFF);
    }

    /** What stands for good neither catches nor goes out. */
    static void burnsOn(ParticleConfig config) {
        colors(config, 0xFF80FFFF, 0xFF80FFFF);
    }

    private static void burns(
            ParticleConfig config, Book book, float pagesASecond, float bright, float wide, float sinks) {
        burns(config, book, pagesASecond, bright, wide, sinks, Map.of());
    }

    private static void burns(ParticleConfig config, Book book, float pagesASecond, float bright, float wide,
            float sinks, Map<String, float[]> more) {
        Map<String, float[]> uniforms = new LinkedHashMap<>(more);
        uniforms.put("Pages", new float[] {book.across, book.down, book.pages, book.fires});
        uniforms.put("Burn", new float[] {pagesASecond, bright, wide, sinks});
        shader(config, "blaze", BlendMode.Preset.ALPHA, uniforms, Map.of("Book", "fire/" + book.name));
    }

    /** Has the particles be puffs of a fire's smoke about {@code across} wide once they have rolled out. */
    static void fumes(ParticleConfig config, float across, float thick, float lit) {
        faces(config, across, across, 22f);
        config.rotationOverLifetime.setEnable(true);
        config.rotationOverLifetime.setRoll(between(-30f, 30f));
        // as fine as the world's own pixels, but no finer than the breath's on what is large
        float squares = Math.clamp(Math.round(16 * across), 14, 56);
        shader(config, "fumes", BlendMode.Preset.ALPHA, Map.of("Flame", new float[] {squares, squares, thick, lit}));
    }

    // ---- which way they face

    private static void upright(ParticleConfig config, float across, float tall) {
        sized(config, across, tall, 0.16f);
        config.renderer.setRenderMode(ParticleRendererSetting.Mode.VerticalBillboard);
        // its foot, which the pictures fade out at, a little under where it starts, however tall it is
        config.renderer.setPivot(new Vector3f(0f, 0.49f, 0f));
    }

    private static void faces(ParticleConfig config, float across, float tall, float leans) {
        sized(config, across, tall, 0.16f);
        config.setStartRotation(new NumberFunction3(NumberFunction.constant(0f), NumberFunction.constant(0f),
                between(-leans, leans)));
        config.renderer.setRenderMode(ParticleRendererSetting.Mode.Billboard);
    }

    private static void sized(ParticleConfig config, float across, float tall, float uneven) {
        config.setStartSize(new NumberFunction3(size(across * (1 - uneven), across * (1 + uneven)),
                size(tall * (1 - uneven), tall * (1 + uneven)), NumberFunction.constant(1f)));
        apart(config);
        config.velocityOverLifetime.setSpace(ValueSpace.World);
        ParticleRendererSetting renderer = config.renderer;
        renderer.setSortByDistance(true);
        renderer.setVertexSortingMode(RendererSetting.SortMode.DISTANCE);
        // no share of the view it may not go over: it would shrink as one comes near
        renderer.setMaxParticleSize(0f);
    }

    /**
     * What the shaders read as a particle's colour: red is how much of its life has gone by, green what each is told
     * apart by, alpha how much of it is there.
     */
    private static void apart(ParticleConfig config) {
        config.setStartColor(new RandomColor(0xFFFF0000, 0xFFFFFFFF));
        colors(config, 0xFF00FFFF, 0xFFFFFFFF);
    }
}
