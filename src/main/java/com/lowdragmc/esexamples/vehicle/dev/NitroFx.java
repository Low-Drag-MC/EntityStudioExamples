package com.lowdragmc.esexamples.vehicle.dev;

import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.addNode;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.require;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.setOption;
import static com.lowdragmc.entitystudio.runtime.script.GraphAuthoring.wire;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.esexamples.vehicle.VehicleExample;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraphTypes;
import com.lowdragmc.kilagraph.rendertype.nodes.logic.ExpressionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.texture.SamplerTexture2DNode;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.lowdraglib2.math.HDRColor;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandle;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.variable.VariableKind;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.variable.VariableDeclarationModelBase;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.variable.VariableScope;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.aratrail.AraTrailConfig;
import com.lowdragmc.photon.client.gameobject.emitter.aratrail.AraTrailEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.CustomShaderMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.IMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.model.ObjModelSource;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.RandomConstant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.ECBCurves;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Cone;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.MeshData;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.lowdragmc.photon.client.postfx.shadergraph.FullscreenShaderGraph;
import com.lowdragmc.photon.gui.editor.resource.FullscreenShaderGraphResource;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector2f;
import org.joml.Vector2i;
import org.joml.Vector4f;

/**
 * What the car's nitro and its body against a wall look like: Photon FX files with their pictures and meshes, and the
 * screen effect of the speed. The flame's shader, {@code shaders/core/nitro_jet}, is written by hand.
 *
 * <p>Each effect goes along its object's own axis: the nitro's along +Z, the way the back of the car faces in the
 * model's frame, and the sparks along +Y, the wall's face across their Z.
 */
final class NitroFx {

    static final ResourceLocation FLAME = id("nitro_flame");
    static final ResourceLocation BURST = id("nitro_burst");
    static final ResourceLocation TRAIL = id("nitro_trail");
    static final ResourceLocation SCRAPE = id("scrape_sparks");
    static final ResourceLocation IMPACT = id("impact_sparks");

    private static final String GLOW = "glow";
    private static final String RING = "ring";
    private static final String RIBBON = "ribbon";

    /** One block out from its middle to every side of the nozzle, and one long. */
    private static final String JET_BOX = "jet_box";
    /** One block from its middle to its edges, facing +Z. */
    private static final String SHEET = "sheet";

    /** Ticks what lasts is there before it is put down anew: a loop of its emitter. */
    private static final int FOR_GOOD = 1_000_000;

    private NitroFx() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(VehicleExample.NS, path);
    }

    /** Writes them all. Client only, on the render thread. */
    static void build() {
        texture(GLOW, 128, 128, (u, v) -> {
            float r = (float) Math.hypot(u, v);
            return r >= 1 ? 0 : (float) (Math.exp(-r * r * 22) + 0.22 * Math.pow(1 - r, 2.5));
        });
        texture(RING, 256, 256, (u, v) -> {
            float r = (float) Math.hypot(u, v);
            float rim = r < 0.86f ? (float) Math.pow(r / 0.86f, 7) : (1 - r) / 0.14f;
            return Math.max(0, rim) * 0.9f;
        });
        texture(RIBBON, 8, 64, (u, v) -> (float) (Math.exp(-v * v * 9) * (1 - Math.pow(Math.abs(v), 4))));
        mesh(JET_BOX, """
                v -1 -1 0
                v 1 -1 0
                v 1 1 0
                v -1 1 0
                v -1 -1 1
                v 1 -1 1
                v 1 1 1
                v -1 1 1
                vt 0 0
                vn 0 0 -1
                vn 0 0 1
                vn -1 0 0
                vn 1 0 0
                vn 0 -1 0
                vn 0 1 0
                f 1/1/1 4/1/1 3/1/1 2/1/1
                f 5/1/2 6/1/2 7/1/2 8/1/2
                f 1/1/3 5/1/3 8/1/3 4/1/3
                f 2/1/4 3/1/4 7/1/4 6/1/4
                f 1/1/5 2/1/5 6/1/5 5/1/5
                f 4/1/6 8/1/6 7/1/6 3/1/6
                """);
        mesh(SHEET, """
                v -1 -1 0
                v 1 -1 0
                v 1 1 0
                v -1 1 0
                vt 0 0
                vt 1 0
                vt 1 1
                vt 0 1
                vn 0 0 1
                f 1/1/1 2/2/1 3/3/1 4/4/1
                """);
        write(FLAME, jet(), flare(), embers());
        write(BURST, flash(0xFFBFD8FF, 1.1f, 5), ring("ring", 0, 8, 1.15f, 9f, 0xFF9CC4FF),
                ring("second_ring", 2, 8, 0.7f, 15f, 0xFFFF9A50), spat(), vapour());
        write(TRAIL, trail());
        write(SCRAPE, thrown("sparks", 12f), touch());
        write(IMPACT, flash(0xFFFFD9A0, 2.4f, 4), burstOfSparks(), dust());
        writeSpeedBlur();
    }

    private static void write(ResourceLocation id, IFXObject... parts) {
        for (IFXObject part : parts) {
            VehicleFx.fixId(part, id);
            if (part instanceof ParticleEmitter emitter) {
                emitter.config.renderer.setUseGPUInstance(true);
            }
        }
        VehicleFx.write(id, parts);
    }

    // ---- the nitro

    /** The flame itself, drawn whole by its shader in a box that {@code NitroJetComponent} sizes. */
    private static ParticleEmitter jet() {
        ParticleEmitter jet = lasting("jet");
        ParticleConfig c = jet.config;
        model(c, JET_BOX);
        CustomShaderMaterial flame = new CustomShaderMaterial(id("nitro_jet"));
        if (flame.isCompiledError()) {
            throw new IllegalStateException("nitro_jet: " + flame.getCompiledErrorMessage());
        }
        material(c, flame, BlendMode.Preset.ADDITIVE);
        return jet;
    }

    /** The light round the nozzle. */
    private static ParticleEmitter flare() {
        ParticleEmitter flare = lasting("flare");
        ParticleConfig c = flare.config;
        c.setStartSize(size(0.95f, 0.95f));
        c.shape.setPosition(new NumberFunction3(0f, 0f, 0.1f));
        c.setStartColor(NumberFunction.color(0xFF6E9CFF));
        picture(c, GLOW, BlendMode.Preset.ADDITIVE, 1.6f);
        return flare;
    }

    /** Glowing specks torn off the flame. Off as made: the jet has them come while it burns. */
    private static ParticleEmitter embers() {
        ParticleEmitter embers = emitter("embers", 1.6f, 14);
        ParticleConfig c = embers.config;
        c.setSimulationSpace(ParticleConfig.Space.World);
        c.emission.setEnable(false);
        c.setStartLifetime(new RandomConstant(5, 14));
        c.setStartSpeed(new RandomConstant(3, 11));
        c.setStartSize(size(0.05f, 0.11f));
        cone(c, 9f, 0.1f, 90f);
        c.shape.setPosition(new NumberFunction3(0f, 0f, 0.9f));
        c.noise.setEnable(true);
        c.noise.setStrength(cube(NumberFunction.constant(0.9f)));
        fades(c, 0xFFFFE0B0, 0xFFFF8A3C, 0xFFE0401C);
        shrinks(c);
        streak(c, 0.035f);
        picture(c, GLOW, BlendMode.Preset.ADDITIVE, 2.6f);
        return embers;
    }

    private static ParticleEmitter flash(int argb, float size, int ticks) {
        ParticleEmitter flash = once("flash", 1, 0, ticks);
        ParticleConfig c = flash.config;
        c.setStartSize(size(2f * size, 2f * size));
        c.sizeOverLifetime.setEnable(true);
        c.sizeOverLifetime.setSize(cube(curve(0f, 1f, 0f, 0.45f, 0.25f, 1f, 1f, 0.7f)));
        fades(c, argb, argb, argb & 0xFFFFFF);
        picture(c, GLOW, BlendMode.Preset.ADDITIVE, 2.4f);
        return flash;
    }

    /** A ring blown out of the nozzle, widening as it goes back. */
    private static ParticleEmitter ring(String name, int after, int ticks, float to, float speed, int argb) {
        ParticleEmitter ring = once(name, 1, after, ticks);
        ParticleConfig c = ring.config;
        model(c, SHEET);
        c.sizeOverLifetime.setEnable(true);
        c.sizeOverLifetime.setSize(cube(curve(0f, to, 0f, 0.12f, 0.4f, 0.7f, 1f, 1f)));
        c.velocityOverLifetime.setEnable(true);
        c.velocityOverLifetime.setLinear(new NumberFunction3(0f, 0f, speed));
        fades(c, argb, argb, argb & 0xFFFFFF);
        picture(c, RING, BlendMode.Preset.ADDITIVE, 1.5f);
        return ring;
    }

    private static ParticleEmitter spat() {
        ParticleEmitter spat = once("spat", 26, 0, 12);
        ParticleConfig c = spat.config;
        c.setSimulationSpace(ParticleConfig.Space.World);
        c.setStartLifetime(new RandomConstant(5, 12));
        c.setStartSpeed(new RandomConstant(7, 24));
        c.setStartSize(size(0.06f, 0.13f));
        cone(c, 15f, 0.12f, 90f);
        fades(c, 0xFFE8F0FF, 0xFFFFA850, 0xFFE04818);
        shrinks(c);
        streak(c, 0.045f);
        picture(c, GLOW, BlendMode.Preset.ADDITIVE, 3f);
        return spat;
    }

    private static ParticleEmitter vapour() {
        ParticleEmitter vapour = once("vapour", 9, 0, 22);
        ParticleConfig c = vapour.config;
        c.setSimulationSpace(ParticleConfig.Space.World);
        c.setStartLifetime(new RandomConstant(13, 22));
        c.setStartSpeed(new RandomConstant(2, 8));
        c.inheritVelocity.setEnable(true);
        c.inheritVelocity.setMultiply(NumberFunction.constant(0.35f));
        cone(c, 14f, 0.15f, 90f);
        smoke(c, 0.7f, 1.3f, 0xFFDDE4EE, 0.3f);
        return vapour;
    }

    /** A line of red light off a tail lamp, across the way it goes as it is seen. */
    private static AraTrailEmitter trail() {
        AraTrailEmitter trail = new AraTrailEmitter();
        trail.setName("trail");
        AraTrailConfig c = trail.config;
        c.setLooping(true);
        c.space = AraTrailConfig.TrailSpace.World;
        c.alignment = AraTrailConfig.TrailAlignment.View;
        c.thickness = 0.09f;
        c.time = 0.3f;
        c.minDistance = 0.15f;
        c.timeInterval = 0.02f;
        c.colorOverSegmentTime = gradient(new float[] {0f, 0.15f, 1f}, 0x60FF2A18, 0xD0FF2A18, 0x00FF1808);
        TextureMaterial material = new TextureMaterial(textureId(RIBBON));
        material.setDiscardThreshold(0.004f);
        material.setHdrMode(TextureMaterial.HDRMode.MULTIPLICATIVE);
        material.setHdr(new HDRColor(1f, 1f, 1f, 1f, 2.2f));
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(BlendMode.Preset.ADDITIVE.create());
        slot.setCull(false);
        slot.setDepthMask(false);
        c.renderer.getMaterials().clear();
        c.renderer.getMaterials().add(slot);
        return trail;
    }

    // ---- the body against a wall

    /** Sparks torn off while two hard things grind, {@code perTick} of them until told another number. */
    private static ParticleEmitter thrown(String name, float perTick) {
        ParticleEmitter thrown = emitter(name, perTick, 18);
        sparks(thrown.config, 7f, 18f);
        cone(thrown.config, 20f, 0.07f, 0f);
        return thrown;
    }

    /** The light where they touch, flickering. */
    private static ParticleEmitter touch() {
        ParticleEmitter touch = emitter("touch", 1.4f, 2);
        ParticleConfig c = touch.config;
        c.setStartSize(size(0.5f, 1.3f));
        c.setStartColor(NumberFunction.color(0xFFFFB060));
        picture(c, GLOW, BlendMode.Preset.ADDITIVE, 1.5f);
        return touch;
    }

    private static ParticleEmitter burstOfSparks() {
        ParticleEmitter burst = once("sparks", 130, 0, 26);
        sparks(burst.config, 5f, 21f);
        burst.config.setStartSize(size(0.04f, 0.09f));
        burst.config.setStartLifetime(new RandomConstant(9, 26));
        acrossTheWall(burst.config, 58f, 1f);
        return burst;
    }

    private static ParticleEmitter dust() {
        ParticleEmitter dust = once("dust", 16, 0, 34);
        ParticleConfig c = dust.config;
        c.setSimulationSpace(ParticleConfig.Space.World);
        c.setStartLifetime(new RandomConstant(18, 34));
        c.setStartSpeed(new RandomConstant(1, 5));
        // not into the wall, where there is no light and it would turn black
        c.physics.setEnable(true);
        c.physics.setHasCollision(true);
        c.physics.setBounceRate(NumberFunction.constant(0f));
        acrossTheWall(c, 65f, 1.1f);
        smoke(c, 1.1f, 2.2f, 0xFFC4BCB2, 0.6f);
        return dust;
    }

    /** Up along the wall, from as wide a place as the front of a car; little of it into the wall or the car. */
    private static void acrossTheWall(ParticleConfig c, float angle, float radius) {
        cone(c, angle, radius, 0f);
        c.shape.setScale(new NumberFunction3(1f, 1f, 0.35f));
    }

    /** White-hot as they leave, red as they go out, falling and hopping off what they land on. */
    private static void sparks(ParticleConfig c, float slowest, float fastest) {
        c.setSimulationSpace(ParticleConfig.Space.World);
        c.setMaxParticles(400);
        c.setStartLifetime(new RandomConstant(7, 24));
        c.setStartSpeed(new RandomConstant(slowest, fastest));
        c.setStartSize(size(0.03f, 0.075f));
        c.setGravityModifier(NumberFunction.constant(1.9f));
        c.physics.setEnable(true);
        c.physics.setHasCollision(true);
        c.physics.setBounceRate(NumberFunction.constant(0.45f));
        c.physics.setFriction(NumberFunction.constant(0.97f));
        fades(c, 0xFFFFF4D8, 0xFFFFB040, 0xFFE8501C);
        shrinks(c);
        streak(c, 0.06f);
        picture(c, GLOW, BlendMode.Preset.ADDITIVE, 4.2f);
    }

    // ---- the speed over the screen

    /** Its exposed variables: Strength, 0 to 1, and Focus, the place on the screen all of it runs from. */
    static final String SPEED_BLUR = "post/nitro_speed.fullscreen_graph.nbt";

    /**
     * The picture drawn out from where the car goes, more towards the edges, and a little darker there. All of it is
     * one sum along the way out that starts at the pixel itself, so nothing is seen twice.
     */
    private static void writeSpeedBlur() {
        String body = String.join(
                "\n",
                "vec2 texel = 1.0 / vec2(textureSize(scene, 0));",
                "vec2 uv = gl_FragCoord.xy * texel;",
                "vec2 out_ = uv - focus;",
                "float far = length(out_ * vec2(texel.y / texel.x, 1.0));",
                "float edge = strength * smoothstep(0.24, 0.95, far);",
                "vec4 here = texture(scene, uv);",
                "color = here;",
                "if (edge > 0.002) {",
                "    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));",
                "    vec3 sum = vec3(0.0);",
                "    vec3 all = vec3(0.0);",
                "    for (int i = 0; i < 14; i++) {",
                "        float q = (float(i) + jitter) / 14.0;",
                // red from the near end, blue from the far one: the colours part a little on the way out
                "        vec3 w = vec3(1.3 - q, 1.0 - abs(q - 0.4), 0.3 + q);",
                "        sum += w * texture(scene, clamp(uv - out_ * edge * 0.17 * q, texel, 1.0 - texel)).rgb;",
                "        all += w;",
                "    }",
                "    color = vec4(sum / all * (1.0 - 0.22 * edge), here.a);",
                "}");
        FullscreenShaderGraph graph = new FullscreenShaderGraph() {
            @Override
            protected void wireDefaultOutput(NodeModel textureSample, NodeModel output) {
                CustomGraphModelImpl model = graphModel;
                NodeModel blur = addNode(model, ExpressionNode.class, new Vector2f(288, -128));
                setOption(
                        blur,
                        ExpressionNode.OPTION,
                        ExpressionNode.toJson(new ExpressionNode.ExpressionSpec(
                                List.of(
                                        new ExpressionNode.PortSpec("scene", "SAMPLER2D"),
                                        new ExpressionNode.PortSpec("strength", "FLOAT"),
                                        new ExpressionNode.PortSpec("focus", "VEC2")),
                                List.of(new ExpressionNode.PortSpec("color", "VEC4")),
                                body)));
                model.createWire(
                        blur.getInputsById().get("scene"),
                        textureSample.getInputsById().get("sampler").getConnectedPorts().getFirst());
                model.deleteElements(List.of(textureSample));
                read(model, blur, "strength", "Strength", TypeHandles.FLOAT, 1f, 0);
                read(model, blur, "focus", "Focus", RenderTypeGraphTypes.VEC2, new Vector2f(0.5f, 0.5f), 96);
                model.createWire(output.getInputsById().get("color"), blur.getOutputsById().get("color"));
            }
        };
        VehicleAssets.write(SPEED_BLUR, FullscreenShaderGraphResource.INSTANCE.getName(),
                FullscreenShaderGraphResource.INSTANCE.serializeGraph(graph));
    }

    private static void read(CustomGraphModelImpl model, NodeModel to, String input, String name, TypeHandle type,
            Object value, float y) {
        var variable = (VariableDeclarationModelBase) model.createVariable(name, type, value, VariableKind.INPUT);
        variable.setScope(VariableScope.EXPOSED);
        model.createWire(
                to.getInputsById().get(input),
                model.createVariableNode(variable, new Vector2f(48, y), null, null).getOutputPort());
    }

    // ---- emitters

    private static ParticleEmitter emitter(String name, float perTick, int lifetime) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        ParticleConfig c = emitter.config;
        c.setLooping(true);
        c.setDuration(20);
        c.setStartLifetime(NumberFunction.constant(lifetime));
        c.setStartSpeed(NumberFunction.constant(0f));
        c.setMaxParticles(200);
        c.shape.setShape(new Dot());
        c.emission.setEmissionRate(NumberFunction.constant(perTick));
        c.physics.setEnable(false);
        return emitter;
    }

    /** One particle that stays as it is put down. */
    private static ParticleEmitter lasting(String name) {
        ParticleEmitter emitter = emitter(name, 0f, FOR_GOOD);
        emitter.config.setDuration(FOR_GOOD);
        burst(emitter.config, 1);
        return emitter;
    }

    /** {@code count} particles at once, {@code after} ticks from the start; and no more. */
    private static ParticleEmitter once(String name, int count, int after, int lifetime) {
        ParticleEmitter emitter = emitter(name, 0f, lifetime);
        ParticleConfig c = emitter.config;
        c.setLooping(false);
        c.setDuration(lifetime);
        c.setStartDelay(NumberFunction.constant(after));
        burst(c, count);
        return emitter;
    }

    private static void burst(ParticleConfig c, int count) {
        EmissionSetting.Burst burst = new EmissionSetting.Burst();
        burst.setCount(NumberFunction.constant(count));
        c.emission.getBursts().add(burst);
    }

    /** Thrown along +Y, or along +Z when it is {@code tilted} by a quarter. */
    private static void cone(ParticleConfig c, float angle, float radius, float tilted) {
        Cone cone = new Cone();
        cone.setAngle(angle);
        cone.setRadius(radius);
        c.shape.setShape(cone);
        c.shape.setRotation(new NumberFunction3(tilted, 0f, 0f));
    }

    /** Photon's smoke, four puffs, lit as the world is where it is. */
    private static void smoke(ParticleConfig c, float smallest, float largest, int argb, float thickness) {
        c.setStartSize(size(smallest, largest));
        c.setStartRotation(new NumberFunction3(
                NumberFunction.constant(0f), NumberFunction.constant(0f), new RandomConstant(0, 360)));
        c.setStartColor(NumberFunction.color(argb));
        c.lights.setEnable(false);
        c.sizeOverLifetime.setEnable(true);
        c.sizeOverLifetime.setSize(cube(curve(0f, 2.6f, 0f, 0.3f, 0.4f, 0.75f, 1f, 1f)));
        int alpha = Math.round(thickness * 255) << 24;
        c.colorOverLifetime.setEnable(true);
        c.colorOverLifetime.setColor(gradient(new float[] {0f, 0.12f, 1f}, 0xFFFFFF, alpha | 0xFFFFFF, 0xFFFFFF));
        c.uvAnimation.setEnable(true);
        c.uvAnimation.setTiles(new Vector2i(2, 2));
        c.uvAnimation.setStartFrame(new RandomConstant(0, 4));
        TextureMaterial puff = new TextureMaterial(ResourceLocation.parse("photon:textures/particle/smoke.png"));
        puff.setDiscardThreshold(0.01f);
        puff.getSoftParticles().setEnable(true);
        c.renderer.getMaterials().clear();
        c.renderer.getMaterials().add(new MaterialSetting(puff));
    }

    private static void model(ParticleConfig c, String mesh) {
        c.setStartSize(cube(NumberFunction.constant(1f)));
        ParticleRendererSetting renderer = c.renderer;
        renderer.setRenderMode(ParticleRendererSetting.Mode.Model);
        ObjModelSource source = new ObjModelSource(modelId(mesh));
        source.setFlipV(false);
        renderer.setModel(new MeshData(source));
        renderer.setShade(false);
    }

    /** A picture of light, {@code glow} times as bright: over 1 it blooms. */
    private static void picture(ParticleConfig c, String texture, BlendMode.Preset blend, float glow) {
        TextureMaterial material = new TextureMaterial(textureId(texture));
        material.setDiscardThreshold(0.004f);
        material.setHdrMode(TextureMaterial.HDRMode.MULTIPLICATIVE);
        material.setHdr(new HDRColor(1f, 1f, 1f, 1f, glow));
        material(c, material, blend);
    }

    private static void material(ParticleConfig c, IMaterial material, BlendMode.Preset blend) {
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(blend.create());
        slot.setDepthMask(false);
        slot.setCull(false);
        c.renderer.getMaterials().clear();
        c.renderer.getMaterials().add(slot);
    }

    private static void streak(ParticleConfig c, float velocityScale) {
        c.renderer.setRenderMode(ParticleRendererSetting.Mode.StretchedBillboard);
        c.renderer.setLengthScale(1f);
        c.renderer.setVelocityScale(velocityScale);
    }

    private static void fades(ParticleConfig c, int... argb) {
        c.colorOverLifetime.setEnable(true);
        c.colorOverLifetime.setColor(new Gradient(new GradientColor(argb)));
    }

    private static void shrinks(ParticleConfig c) {
        c.sizeOverLifetime.setEnable(true);
        c.sizeOverLifetime.setSize(cube(curve(0f, 1f, 0f, 1f, 0.6f, 0.8f, 1f, 0f)));
    }

    // ---- numbers

    /** Sizes from edge to edge, blocks: a particle's is from its middle to its edge. */
    private static NumberFunction3 size(float a, float b) {
        return cube(new RandomConstant(a / 2f, b / 2f));
    }

    private static NumberFunction3 cube(NumberFunction all) {
        return new NumberFunction3(all, all, all);
    }

    /** Straight lines between keys: time, then the value as a part of the way from {@code lower} to {@code upper}. */
    private static Curve curve(float lower, float upper, float... keys) {
        float[] data = new float[(keys.length / 2 - 1) * 8];
        for (int i = 0, k = 0; k + 3 < keys.length; k += 2) {
            for (int c = 0; c <= 3; c++) {
                data[i++] = keys[k] + (keys[k + 2] - keys[k]) * c / 3f;
                data[i++] = keys[k + 1] + (keys[k + 3] - keys[k + 1]) * c / 3f;
            }
        }
        return new Curve(lower, upper, lower, upper, "lifetime", "", new ECBCurves(data));
    }

    private static NumberFunction gradient(float[] times, int... argb) {
        GradientColor colors = new GradientColor();
        colors.getAP().clear();
        colors.getRgbP().clear();
        for (int i = 0; i < times.length; i++) {
            colors.getAP().add(new Vector2f(times[i], (argb[i] >>> 24) / 255f));
            colors.getRgbP().add(new Vector4f(
                    times[i], (argb[i] >> 16 & 0xFF) / 255f, (argb[i] >> 8 & 0xFF) / 255f, (argb[i] & 0xFF) / 255f));
        }
        return new Gradient(colors);
    }

    // ---- files

    private static ResourceLocation textureId(String name) {
        return id("textures/fx/" + name + ".png");
    }

    private static ResourceLocation modelId(String name) {
        return id("models/fx/" + name + ".obj");
    }

    /** White, as thick as {@code thickness} says at a point given from -1 to 1 across and down. */
    private static void texture(String name, int width, int height, BiFunction<Float, Float, Float> thickness) {
        try (NativeImage image = new NativeImage(width, height, true)) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    float alpha = thickness.apply((x + 0.5f) / width * 2 - 1, (y + 0.5f) / height * 2 - 1);
                    image.setPixelRGBA(x, y, Math.round(Math.clamp(alpha, 0f, 1f) * 255) << 24 | 0xFFFFFF);
                }
            }
            image.writeToFile(file(textureId(name)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void mesh(String name, String obj) {
        try {
            Files.writeString(file(modelId(name)).toPath(), obj);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static File file(ResourceLocation id) throws IOException {
        File file = AssetFolders.fileAt(id.getNamespace() + "/" + id.getPath());
        Files.createDirectories(file.toPath().getParent());
        return file;
    }
}
