package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.effects.EffectQuery;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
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

/**
 * How its body goes once it is dead ({@link DragonMoves#BURNING_AWAY}): on a client its meshes are drawn with
 * {@link #material} instead of their own, whose {@value #PROGRESS} goes from 0 to 1 while they burn, and every effect
 * playing on it dies down. The death ability keeps the body for as long as that takes.
 */
public class BurnsAwayComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":burns_away";

    /** The material's parameter: 0 all of the body is there, 1 none of it. */
    public static final String PROGRESS = "Progress";

    @Configurable(name = "es_examples_cinderfall.burns_away.material",
            tips = "es_examples_cinderfall.burns_away.material.tips")
    @ESAssetRef(ESAssetKinds.MATERIAL_ID)
    private AssetRef material = AssetRef.EMPTY;

    @Configurable(name = "es_examples_cinderfall.burns_away.seconds",
            tips = "es_examples_cinderfall.burns_away.seconds.tips")
    @ConfigNumber(range = {0.05f, 20f}, wheel = 0.1f)
    private float seconds = 4f;

    private final transient List<MeshRendererBase> burning = new ArrayList<>();
    private transient boolean burns;
    private transient float gone;

    @Override
    public String type() {
        return TYPE;
    }

    public void setMaterial(String material) {
        this.material = AssetRef.of(material);
    }

    public float seconds() {
        return seconds;
    }

    public void setSeconds(float seconds) {
        this.seconds = seconds;
    }

    /** How much of it is gone, of 1, as this client sees it. */
    public float gone() {
        return gone;
    }

    @Override
    public void onBeginPlay() {
        burning.clear();
        burns = false;
        gone = 0f;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        // null in an editor's preview, which is in no level
        if (level() == null || !level().isClientSide()) {
            return;
        }
        if (!burns) {
            AbilitySystemComponent system = AbilitySystems.of(hostEntity());
            if (system == null || !system.hasTag(DragonMoves.BURNING_AWAY)) {
                return;
            }
            burns = true;
            catchesFire();
            gone = burnt(system) / seconds;
        }
        gone = Math.min(1f, gone + deltaSeconds / seconds);
        burning.forEach(mesh -> mesh.setScalarParameterValueOnMaterials(PROGRESS, gone));
    }

    /** How long it has been burning, seconds: whoever comes upon it then does not see it from the start. */
    private float burnt(AbilitySystemComponent system) {
        List<Integer> fires = system.getActiveEffects(
                EffectQuery.matchAllOwningTags(GameplayTagContainer.of(DragonMoves.BURNING_AWAY)));
        return fires.isEmpty() ? 0f : Math.max(0f,
                level().getGameTime() / 20f - system.getActiveGameplayEffectStartTime(fires.getFirst()));
    }

    private void catchesFire() {
        owner().getComponentsInChildren(MeshRendererBase.class, burning);
        for (MeshRendererBase mesh : burning) {
            String[] slots = mesh.materials();
            Arrays.fill(slots, material.ref());
            mesh.setMaterials(slots);
        }
        ESEntityRuntime.findAll(hostEntity(), FxPlayer.class, new ArrayList<>()).forEach(fx -> fx.stop(false));
    }
}
