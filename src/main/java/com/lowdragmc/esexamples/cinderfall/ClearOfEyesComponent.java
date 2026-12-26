package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.combat.BodyTags;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.entity.Entity;

/**
 * A body large enough to have somebody's eyes in it: while one of the players near it looks out of their own, that
 * player's machine draws its meshes with {@link #material}, which leaves out what is right before the eyes. In third
 * person, further off, and as it burns away, they are drawn as they are.
 */
public class ClearOfEyesComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":clear_of_eyes";

    /** How much further off than {@link #reach} it has to be to be drawn as it is again. */
    private static final double LEAVES = 1.25;

    @Configurable(name = "es_examples_cinderfall.clear_of_eyes.material",
            tips = "es_examples_cinderfall.clear_of_eyes.material.tips")
    @ESAssetRef(ESAssetKinds.MATERIAL_ID)
    private AssetRef material = AssetRef.EMPTY;

    @Configurable(name = "es_examples_cinderfall.clear_of_eyes.reach",
            tips = "es_examples_cinderfall.clear_of_eyes.reach.tips")
    @ConfigNumber(range = {1f, 64f}, wheel = 1f)
    private float reach = 24f;

    /** A mesh, what it was drawn with, and what it is now. */
    private record Drawn(MeshRendererBase mesh, String[] own, String[] cleared) {}

    private final transient List<Drawn> drawn = new ArrayList<>();
    private transient boolean clear;

    @Override
    public String type() {
        return TYPE;
    }

    public void setMaterial(String material) {
        this.material = AssetRef.of(material);
    }

    public void setReach(float reach) {
        this.reach = reach;
    }

    /** Whether it is drawn with its material now, on this machine. */
    public boolean isClear() {
        return clear;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Entity body = hostEntity();
        if (body == null || !body.level().isClientSide() || material.isEmpty()) {
            return;
        }
        boolean wanted = !BodyTags.has(body, DragonMoves.BURNING_AWAY)
                && FirstPersonView.isNear(body, clear ? reach * LEAVES : reach);
        if (wanted && !clear) {
            clear();
        } else if (!wanted && clear) {
            putBack();
        }
    }

    @Override
    public void onDisable() {
        putBack();
    }

    private void clear() {
        clear = true;
        for (MeshRendererBase mesh : owner().getComponentsInChildren(MeshRendererBase.class, new ArrayList<>())) {
            String[] own = mesh.materials();
            String[] cleared = own.clone();
            Arrays.fill(cleared, material.ref());
            mesh.setMaterials(cleared);
            drawn.add(new Drawn(mesh, own, cleared));
        }
    }

    /** But for what something else has given a material since, a body burning away. */
    private void putBack() {
        clear = false;
        for (Drawn each : drawn) {
            if (Arrays.equals(each.mesh().materials(), each.cleared())) {
                each.mesh().setMaterials(each.own());
            }
        }
        drawn.clear();
    }
}
