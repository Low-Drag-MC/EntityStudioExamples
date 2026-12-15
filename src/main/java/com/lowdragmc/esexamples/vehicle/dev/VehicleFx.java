package com.lowdragmc.esexamples.vehicle.dev;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.esexamples.vehicle.VehicleExample;
import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.aratrail.AraTrailConfig;
import com.lowdragmc.photon.client.gameobject.emitter.aratrail.AraTrailEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.RandomConstant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.ECBCurves;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.gui.editor.FXProject;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector2i;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The car's tyre effects, written as Photon FX files: smoke that a tyre gives while it slides, and the mark it lays.
 * Photon's own files, as its editor saves them; made here so they can be made again.
 *
 * <p>Photon reads them through the game's resources, which a development run takes from the last build: what is
 * written here is seen from the next launch.
 */
final class VehicleFx {

    static final ResourceLocation TYRE_SMOKE = ResourceLocation.fromNamespaceAndPath(VehicleExample.NS,
            "tyre_smoke");
    static final ResourceLocation SKID_MARK = ResourceLocation.fromNamespaceAndPath(VehicleExample.NS,
            "skid_mark");

    /** The emitter a tyre's smoke rate is given to (TyreEffectsComponent's default). */
    static final String SMOKE_EMITTER = "smoke";

    private VehicleFx() {}

    /** Writes both; each is only rewritten when it comes out different. Client only, on the render thread. */
    static void build() {
        write(TYRE_SMOKE, tyreSmoke());
        write(SKID_MARK, skidMark());
    }

    /**
     * Grey puffs that grow, rise a little and fade, a second and a bit each. Authored with no emission: the tyre gives
     * the rate as it slides. In the level's space, so the car leaves them behind.
     */
    static ParticleEmitter tyreSmoke() {
        ParticleEmitter smoke = new ParticleEmitter();
        smoke.setName(SMOKE_EMITTER);
        fixId(smoke, TYRE_SMOKE);
        ParticleConfig c = smoke.config;
        c.setLooping(true);
        c.setDuration(20);
        c.setSimulationSpace(ParticleConfig.Space.World);
        c.setMaxParticles(200);
        // ticks, and blocks a tick
        c.setStartLifetime(new RandomConstant(20, 30));
        c.setStartSpeed(new RandomConstant(0.01f, 0.04f));
        RandomConstant size = new RandomConstant(0.4f, 0.7f);
        c.setStartSize(new NumberFunction3(size, size, size));
        c.setStartRotation(new NumberFunction3(
                NumberFunction.constant(0), NumberFunction.constant(0), new RandomConstant(0, 360)));
        c.setStartColor(NumberFunction.color(0xFFB4B4B4));
        c.setGravityModifier(NumberFunction.constant(-0.02f));
        // lit by the world, not drawn at full brightness
        c.lights.setEnable(false);
        c.emission.setEnable(false);
        c.emission.setEmissionRate(NumberFunction.constant(1.5f));
        Sphere sphere = new Sphere();
        sphere.setRadius(0.15f);
        c.shape.setShape(sphere);
        // up to three times as big as it dies
        Curve grow = new Curve(0, 4, 0, 4, "lifetime", "size",
                new ECBCurves(0f, 0.25f, 0.33f, 0.55f, 0.66f, 0.7f, 1f, 0.75f));
        c.sizeOverLifetime.setEnable(true);
        c.sizeOverLifetime.setSize(new NumberFunction3(grow, grow, grow));
        GradientColor fade = new GradientColor();
        fade.getAP().clear();
        fade.getAP().addAll(List.of(new Vector2f(0f, 0f), new Vector2f(0.1f, 0.55f), new Vector2f(1f, 0f)));
        c.colorOverLifetime.setEnable(true);
        c.colorOverLifetime.setColor(new Gradient(fade));
        // Photon's smoke sheet: four puffs, one picked for each
        c.uvAnimation.setEnable(true);
        c.uvAnimation.setTiles(new Vector2i(2, 2));
        c.uvAnimation.setStartFrame(new RandomConstant(0, 4));
        TextureMaterial puff = new TextureMaterial(ResourceLocation.parse("photon:textures/particle/smoke.png"));
        // soft edges fade out to nothing instead of being cut at a tenth
        puff.setDiscardThreshold(0.01f);
        puff.getSoftParticles().setEnable(true);
        c.renderer.getMaterials().clear();
        c.renderer.getMaterials().add(new MaterialSetting(puff));
        return smoke;
    }

    /**
     * A dark strip lying on the ground behind the tyre, a tyre wide, each part fading four seconds after it was laid.
     * In the level's space, so it stays where it was laid.
     */
    static AraTrailEmitter skidMark() {
        AraTrailEmitter skid = new AraTrailEmitter();
        skid.setName("skid");
        fixId(skid, SKID_MARK);
        AraTrailConfig t = skid.config;
        t.setLooping(true);
        t.space = AraTrailConfig.TrailSpace.World;
        // the strip's width along the emitter's Y and its face along its -Z, as the emitter is turned below
        t.alignment = AraTrailConfig.TrailAlignment.Local;
        // half its width, blocks; seconds each part lasts
        t.thickness = 0.12f;
        t.time = 4f;
        t.minDistance = 0.1f;
        t.timeInterval = 0.05f;
        GradientColor g = new GradientColor();
        g.getAP().clear();
        g.getAP().addAll(List.of(new Vector2f(0f, 0.75f), new Vector2f(0.6f, 0.75f), new Vector2f(1f, 0f)));
        g.getRgbP().clear();
        g.getRgbP().addAll(List.of(new Vector4f(0f, 0.08f, 0.08f, 0.08f), new Vector4f(1f, 0.08f, 0.08f, 0.08f)));
        t.colorOverSegmentTime = new Gradient(g);
        TextureMaterial white = new TextureMaterial(ResourceLocation.parse("photon:textures/kila/white.png"));
        white.setDiscardThreshold(0.01f);
        t.renderer.getMaterials().clear();
        t.renderer.getMaterials().add(new MaterialSetting(white).setCull(false));
        // a hair above the ground so it does not flicker with it; its -Z up and its Y across the car
        skid.transform().localPosition(new Vector3f(0f, 0.02f, 0f));
        skid.transform().localRotation(new Quaternionf().rotationY((float) Math.PI / 2).rotateX((float) Math.PI / 2));
        return skid;
    }

    /** The same id every time it is made, so a file made again with nothing changed is the same file. */
    private static void fixId(IFXObject object, ResourceLocation fx) {
        object.transform()._setInternalID(UUID.nameUUIDFromBytes(
                (fx + "/" + object.getName()).getBytes(StandardCharsets.UTF_8)));
    }

    /** The file as {@code id}'s FX, as Photon's editor saves it. */
    static CompoundTag serialize(IFXObject... objects) {
        FX fx = new FX();
        fx.getFxData().objects().addAll(List.of(objects));
        CompoundTag tag = fx.serializeNBT(Platform.getFrozenRegistry());
        tag.putInt("version", FXProject.VERSION);
        return tag;
    }

    static File fileOf(ResourceLocation id) {
        return AssetFolders.fileAt(id.getNamespace() + "/fx/" + id.getPath() + FX.SUFFIX);
    }

    private static void write(ResourceLocation id, IFXObject... objects) {
        CompoundTag tag = serialize(objects);
        File file = fileOf(id);
        try {
            if (file.isFile() && tag.equals(NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap()))) {
                return;
            }
            Files.createDirectories(file.getParentFile().toPath());
            NbtIo.writeCompressed(tag, file.toPath());
        } catch (IOException e) {
            throw new IllegalStateException("could not write " + file, e);
        }
        FXHelper.invalidate(List.of(id));
    }

    /** What is in the file {@link #build} wrote for {@code id}, or null. */
    static CompoundTag written(ResourceLocation id) throws IOException {
        File file = fileOf(id);
        return file.isFile() ? NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap()) : null;
    }
}
