package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.Puppet;
import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector4f;

/** One of the china figures as this client has it: what it is made to do, how its eye burns and whether it is lit up. */
final class Figure {

    final Puppet who;
    final ESObject look;
    private final AnimationBlueprintComponent graph;
    private final List<MeshRendererBase> meshes = new ArrayList<>();
    @Nullable
    private String loop;
    private float flash;
    private int flashColour;
    private float eye = 1f;
    private float cracked;

    Figure(Puppet who, ESObject root) {
        this.who = who;
        look = root.findByName(Parts.LOOK);
        graph = look.getComponentInChildren(AnimationBlueprintComponent.class);
        look.getComponentsInChildren(MeshRendererBase.class, meshes);
    }

    void play(String clip, float rate) {
        String ref = who.montage(clip);
        Montage montage = graph.owner().tree().assets().get(ESAssetKinds.MONTAGE, ref);
        if (montage != null) {
            graph.montages().play(montage, ref, rate, 0f, true);
            loop = Puppet.isLoop(clip) ? clip : null;
        }
    }

    void play(String clip) {
        play(clip, 1f);
    }

    /** Has it do {@code clip} for as long as this is asked for, and nothing more of it when {@code clip} is null. */
    void keep(@Nullable String clip) {
        if (clip == null) {
            if (loop != null) {
                loop = null;
                graph.montages().stop(0.18f, null);
            }
        } else if (!clip.equals(loop)) {
            play(clip);
        }
    }

    /** How fast it goes over the ground, blocks/s. */
    void speed(float speed) {
        graph.animContext().setFloat(Puppet.SPEED, speed);
    }

    /** Lights it up in {@code rgb}, which fades of itself. */
    void flash(int rgb, float strength) {
        if (strength >= flash) {
            flash = strength;
            flashColour = rgb;
        }
    }

    /** How its eye burns: 1 is as made, 4 the most. */
    void eye(float strength) {
        eye += (strength - eye) * 0.4f;
        Vector4f white = new Vector4f(1f, 1f, 1f, eye);
        meshes.forEach(mesh -> mesh.setColorParameterValueOnMaterials(RoomLook.DYE, white));
    }

    /** From 0, whole, to 1. */
    void cracked(float part) {
        if (part != cracked) {
            cracked += Math.clamp(part - cracked, -1f, 0.04f);
            meshes.forEach(mesh -> mesh.setScalarParameterValueOnMaterials(RoomLook.CRACKED, cracked));
        }
    }

    void tick() {
        Vector4f light = new Vector4f(Colours.part(flashColour >> 16), Colours.part(flashColour >> 8), Colours.part(flashColour), flash);
        meshes.forEach(mesh -> mesh.setColorParameterValueOnMaterials(RoomLook.FLASH, light));
        flash = Math.max(0f, flash - 0.22f);
    }
}
