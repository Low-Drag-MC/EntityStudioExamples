package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.combat.BossBarComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Vector4f;

/**
 * How its body and everything round it look while it is ablaze ({@link DragonMoves#ABLAZE}). On a client the cracks in
 * its hide open, what glows on it glows brighter, breathing, and the lights on it come up; on the server its bars darken
 * the sky of whoever sees them, and the arena it is on is told ({@link CourtComponent#setAblaze}).
 */
public class AblazeComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":ablaze";

    /** What glows on it as it is, and once it is ablaze: textures, {@code namespace:path.png}. */
    @Configurable(name = "es_examples_cinderfall.ablaze.calm", tips = "es_examples_cinderfall.ablaze.calm.tips")
    private String calm = "";

    @Configurable(name = "es_examples_cinderfall.ablaze.burning", tips = "es_examples_cinderfall.ablaze.burning.tips")
    private String burning = "";

    @Configurable(name = "es_examples_cinderfall.ablaze.calm_glow", tips = "es_examples_cinderfall.ablaze.calm_glow.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.1)
    private float calmGlow = 1f;

    @Configurable(name = "es_examples_cinderfall.ablaze.burning_glow",
            tips = "es_examples_cinderfall.ablaze.burning_glow.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.1)
    private float burningGlow = 3.2f;

    /** So much brighter still as it catches fire, for a moment. */
    private static final float FLARES = 6f;

    private static final float FLARE_FADES = 1.4f;
    /** Seconds the glow takes to come and to go. */
    private static final float COMES_IN = 0.7f;
    /** How much of its glow comes and goes with its breath, and how fast that is, radians a second. */
    private static final float BREATHES = 0.18f;

    private static final float BREATH = 2.4f;

    private final transient List<MeshRendererBase> meshes = new ArrayList<>();
    private final transient List<BossBarComponent> bars = new ArrayList<>();
    private final transient DimmedLights lights = new DimmedLights();

    private transient boolean ablaze;
    /** How far it has come, of 1. */
    private transient float heat;

    private transient float flare;
    private transient float breath;
    /** Whether it has been looked at at all: one already ablaze as it comes into view does not flare up. */
    private transient boolean seen;

    @Override
    public String type() {
        return TYPE;
    }

    public void setTextures(String calm, String burning) {
        this.calm = calm;
        this.burning = burning;
    }

    public void setGlow(float calm, float burning) {
        calmGlow = calm;
        burningGlow = burning;
    }

    public boolean isAblaze() {
        return ablaze;
    }

    @Override
    public void onBeginPlay() {
        meshes.clear();
        bars.clear();
        owner().getComponentsInChildren(MeshRendererBase.class, meshes);
        owner().getComponentsInChildren(BossBarComponent.class, bars);
        lights.take(owner());
        ablaze = false;
        seen = false;
        heat = 0f;
        flare = 0f;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        // an editor's preview is in no level
        if (level() == null) {
            return;
        }
        AbilitySystemComponent system = AbilitySystems.of(hostEntity());
        boolean now = system != null && system.hasTag(DragonMoves.ABLAZE);
        if (level().isClientSide()) {
            look(now, deltaSeconds);
        } else if (now || ablaze) {
            LairComponent lair = ESEntityRuntime.find(hostEntity(), LairComponent.class);
            CourtComponent court = lair == null ? null : lair.court();
            if (court != null) {
                court.setAblaze(now);
            }
            if (now != ablaze) {
                bars.forEach(bar -> bar.setDarkenScreen(now));
            }
        }
        ablaze = now;
        seen = true;
    }

    private void look(boolean now, float deltaSeconds) {
        if (now != ablaze) {
            String glows = now ? burning : calm;
            if (!glows.isEmpty()) {
                meshes.forEach(mesh -> mesh.setTextureParameterValueOnMaterials(BuiltinShaders.EMISSION, glows));
            }
            flare = now && seen ? FLARES : 0f;
        }
        float to = now ? 1f : 0f;
        if (!now && heat == 0f) {
            return;
        }
        heat = seen ? Mth.approach(heat, to, deltaSeconds / COMES_IN) : to;
        flare = Math.max(0f, flare - FLARES / FLARE_FADES * deltaSeconds);
        breath += BREATH * deltaSeconds;
        float breathes = 1f + BREATHES * Mth.sin(breath);
        float glow = Mth.lerp(heat, calmGlow, burningGlow * breathes) + flare;
        lights.set(heat * breathes * (1f + flare / FLARES));
        for (MeshRendererBase mesh : meshes) {
            if (heat > 0f) {
                mesh.setColorParameterValueOnMaterials(
                        BuiltinShaders.EMISSION_COLOR, new Vector4f(glow, glow, glow, 1f));
            } else {
                mesh.clearMaterialParameterValue(
                        MeshRendererBase.ALL_SLOTS, BuiltinShaders.EMISSION_COLOR, false);
            }
        }
    }
}
