package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.lowdraglib2.math.HDRColor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.beam.BeamEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.RendererSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.RandomConstant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.ECBCurves;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Box;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Cone;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.FacingMode;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.lowdragmc.photon.gui.editor.FXProject;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Vector2i;

/** Client only, dev time: what effects are made with. */
final class FxKit {
    /** Writes {@code parts} as {@code name}; nothing of it is drawn while {@code reach} round its origin is out of view. */
    static void write(String name, AABB reach, IFXObject... parts) {
        FX fx = new FX();
        for (IFXObject part : parts) {
            RendererSetting renderer = part instanceof ParticleEmitter p ? p.config.renderer
                    : part instanceof BeamEmitter b ? b.getConfig().renderer : null;
            if (renderer != null) {
                renderer.getCull().setEnable(true); renderer.getCull().setCullBox(reach);
            }
            if (part instanceof ParticleEmitter p) { p.config.renderer.setUseGPUInstance(true); }
            fx.getFxData().objects().add(part);
        }
        CompoundTag tag = fx.serializeNBT(Minecraft.getInstance().level.registryAccess());
        tag.putInt("version", FXProject.VERSION);
        File file = AssetFolders.fileAt(TabletopExample.NS + "/fx/" + name + FX.SUFFIX);
        try {
            Files.createDirectories(file.toPath().getParent()); NbtIo.writeCompressed(tag, file.toPath());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        FXHelper.invalidate(List.of(ResourceLocation.fromNamespaceAndPath(TabletopExample.NS, name)));
    }
    static AABB box(float around, float tall) { return new AABB(-around, -1, -around, around, tall, around); }
    /** {@code count} at once, {@code after} ticks from the start, each living up to {@code life} ticks. */
    static ParticleEmitter burst(String name, int count, int after, int life) {
        ParticleEmitter emitter = new ParticleEmitter(); emitter.setName(name);
        ParticleConfig c = emitter.config; c.setLooping(false); c.setDuration(life); c.setStartDelay(constant(after));
        c.setStartLifetime(constant(life)); c.setStartSpeed(constant(0)); c.setMaxParticles(Math.max(count, 1));
        c.emission.setEmissionRate(constant(0));
        EmissionSetting.Burst burst = new EmissionSetting.Burst();
        burst.setCount(constant(count)); c.emission.getBursts().add(burst); c.physics.setEnable(false);
        return emitter;
    }
    /** {@code perTick} for as long as it plays, already in full flow when first seen. */
    static ParticleEmitter steady(String name, float perTick, int life) {
        ParticleEmitter emitter = new ParticleEmitter(); emitter.setName(name);
        ParticleConfig c = emitter.config; c.setLooping(true); c.setAutoPrewarm(true); c.setDuration(life);
        c.setStartLifetime(constant(life)); c.setStartSpeed(constant(0));
        c.setMaxParticles(Math.max(16, Math.round(perTick * life * 2))); c.emission.setEmissionRate(constant(perTick));
        c.physics.setEnable(false);
        return emitter;
    }
    /** One more at each of {@code ticks} of a burst. */
    static void again(ParticleConfig c, int... ticks) {
        for (int tick : ticks) {
            EmissionSetting.Burst burst = new EmissionSetting.Burst();
            burst.time = tick; burst.setCount(constant(1)); c.emission.getBursts().add(burst);
        }
    }
    /** Each is one of {@code count} pictures side by side. */
    static void tiles(ParticleConfig c, int count) {
        c.uvAnimation.setEnable(true); c.uvAnimation.setTiles(new Vector2i(count, 1));
        c.uvAnimation.setStartFrame(between(0, count));
    }
    static void ball(ParticleConfig c, float radius) {
        Sphere sphere = new Sphere(); sphere.setRadius(radius); c.shape.setShape(sphere);
    }
    static void cone(ParticleConfig c, float angle, float radius) {
        Cone cone = new Cone(); cone.setAngle(angle); cone.setRadius(radius); c.shape.setShape(cone);
    }
    /** {@code thickness} 1 fills the disc, 0 is its rim only. */
    static void disc(ParticleConfig c, float radius, float thickness) {
        Circle circle = new Circle(); circle.setRadius(radius); circle.setRadiusThickness(thickness);
        c.shape.setShape(circle);
    }
    static void room(ParticleConfig c, float x, float y, float z) {
        c.shape.setShape(new Box()); c.shape.setScale(new NumberFunction3(x, y, z));
    }
    static void rise(ParticleConfig c, float least, float most) {
        c.velocityOverLifetime.setEnable(true);
        c.velocityOverLifetime.setLinear(new NumberFunction3(constant(0), between(least, most), constant(0)));
    }
    /** Quick at first, nearly still at the end. */
    static void slowDown(ParticleConfig c) {
        c.velocityOverLifetime.setEnable(true);
        c.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.35f, 0.35f, 1f, 0.08f));
    }
    static void wander(ParticleConfig c, float strength, float frequency) {
        c.noise.setEnable(true); c.noise.setStrength(cube(constant(strength))); c.noise.setFrequency(frequency);
    }
    static void tumble(ParticleConfig c, float degreesPerSecond) {
        c.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        c.rotationOverLifetime.setEnable(true);
        c.rotationOverLifetime.setRoll(between(-degreesPerSecond, degreesPerSecond));
    }
    static void sizes(ParticleConfig c, Curve overLife) {
        c.sizeOverLifetime.setEnable(true); c.sizeOverLifetime.setSize(cube(overLife));
    }
    static void colors(ParticleConfig c, int... argb) {
        c.colorOverLifetime.setEnable(true); c.colorOverLifetime.setColor(new Gradient(new GradientColor(argb)));
    }
    /** Drawn out along the way it goes, by {@code bySpeed} of its speed. */
    static void streak(ParticleConfig c, float bySpeed) {
        c.renderer.setRenderMode(ParticleRendererSetting.Mode.StretchedBillboard); c.renderer.setLengthScale(1f);
        c.renderer.setVelocityScale(bySpeed);
    }
    /** Lying across the way the effect is turned, before all that is not. */
    static void flat(ParticleConfig c) {
        c.renderer.setRenderMode(ParticleRendererSetting.Mode.Billboard);
        c.renderer.setFacingMode(FacingMode.EMITTER_TRANSFORM_XZ);
        c.renderer.setMaxParticleSize(0f);
        c.renderer.setOrderInLayer(-2);
    }
    /** Falls against the way the effect is turned, whichever that is in the level, by blocks a second, each second. */
    static void fall(ParticleConfig c, float least, float most) {
        c.forceOverLifetime.setEnable(true);
        c.forceOverLifetime.setForce(new NumberFunction3(constant(0), between(-most, -least), constant(0)));
    }
    /** What has left it stays where it is, wherever the effect goes. */
    static void stays(ParticleConfig c) {
        c.setSimulationSpace(ParticleConfig.Space.World);
    }
    /** A picture, {@code glow} times as bright (over 1 blooms), fading within {@code soft} blocks of a surface. */
    static MaterialSetting picture(String texture, boolean additive, float glow, float soft) {
        TextureMaterial material = new TextureMaterial(ResourceLocation.parse(texture));
        material.setDiscardThreshold(0.004f); material.setHdrMode(TextureMaterial.HDRMode.MULTIPLICATIVE);
        material.setHdr(new HDRColor(1f, 1f, 1f, 1f, glow));
        if (soft > 0) {
            material.getSoftParticles().setEnable(true);
            material.getSoftParticles().distance = soft;
        }
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend((additive ? BlendMode.Preset.ADDITIVE : BlendMode.Preset.ALPHA).create()); slot.setCull(false);
        return slot;
    }
    static void drawnWith(RendererSetting renderer, MaterialSetting slot) {
        renderer.getMaterials().clear(); renderer.getMaterials().add(slot);
    }
    static NumberFunction constant(float value) { return NumberFunction.constant(value); }
    static NumberFunction between(float a, float b) { return new RandomConstant(a, b); }
    /** A width in blocks: particles are sized from their middle. */
    static NumberFunction3 size(float least, float most) { return cube(between(least / 2, most / 2)); }
    static NumberFunction3 cube(NumberFunction all) { return new NumberFunction3(all, all, all); }
    /** Straight lines between keys: a time 0..1, then how far from {@code lower} to {@code upper}, 0..1. */
    static Curve curve(float lower, float upper, float... keys) {
        float[] data = new float[(keys.length / 2 - 1) * 8];
        for (int i = 0, k = 0; k + 3 < keys.length; k += 2) {
            for (int step = 0; step <= 3; step++) {
                data[i++] = keys[k] + (keys[k + 2] - keys[k]) * step / 3f;
                data[i++] = keys[k + 1] + (keys[k + 3] - keys[k + 1]) * step / 3f;
            }
        }
        return new Curve(lower, upper, lower, upper, "lifetime", "", new ECBCurves(data));
    }
}
