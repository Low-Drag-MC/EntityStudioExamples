package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.rpc.ESRpcSchema;
import com.lowdragmc.entitystudio.core.rpc.RpcArgTypes;
import com.lowdragmc.entitystudio.core.rpc.RpcArgs;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigColor;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector4f;

/**
 * A car's lamps: headlights switched on and off by the driver, brake lights lit while the brake or the handbrake is
 * held.
 *
 * <p>The headlights are the lights under one object, switched with the glow of the lamps' glass; whether they are on
 * is the server's, sent to everyone and saved. The brake lights follow the driver's brake and handbrake as held, which
 * the car's movement sends to every machine with the rest of its state.
 *
 * @implNote Unreal's vehicle template lights them from the brake and handbrake keys' Started and Completed
 *     ({@code ATP_VehicleAdvPawn::DoBrakeStart} / {@code DoHandbrakeStart}, TP_VehicleAdvPawn.cpp:210-240), on the
 *     driver's machine only: here every machine lights them, and letting go of one key leaves them lit while the
 *     other is held, where the template turns them off.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class VehicleLightsComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:vehicle_lights";

    private static final String TOGGLE = "toggle_headlights";
    private static final String SET = "set_headlights";

    @Configurable(name = "es_examples_vehicle.vehicle_lights.action", tips = "es_examples_vehicle.vehicle_lights.action.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef headlightsAction = AssetRef.EMPTY;

    @Configurable(name = "es_examples_vehicle.vehicle_lights.headlights", tips = "es_examples_vehicle.vehicle_lights.headlights.tips")
    private ESObjectRef headlights = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.vehicle_lights.headlight_glass", tips = "es_examples_vehicle.vehicle_lights.glass.tips")
    private ESObjectRef headlightGlass = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.vehicle_lights.headlight_glow", tips = "es_examples_vehicle.vehicle_lights.glow.tips")
    @ConfigColor
    public int headlightGlow = 0xFFFFF4E0;

    @Configurable(name = "es_examples_vehicle.vehicle_lights.brake_glass", tips = "es_examples_vehicle.vehicle_lights.brake_glass.tips")
    private ESObjectRef brakeGlass = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.vehicle_lights.brake_glow", tips = "es_examples_vehicle.vehicle_lights.glow.tips")
    @ConfigColor
    public int brakeGlow = 0xFFFF1A10;

    @Configurable(name = "es_examples_vehicle.vehicle_lights.strength", tips = "es_examples_vehicle.vehicle_lights.strength.tips")
    @ConfigNumber(range = {0f, 16f})
    public float glowStrength = 2f;

    private boolean headlightsOn;

    private transient boolean keyHeld;
    /** What the lamps were last set to on this machine; null until first set. */
    @Nullable
    private transient Boolean shownHeadlights;

    @Nullable
    private transient Boolean shownBrake;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(VehicleLightsComponent.class)
                .bool(
                        "headlights",
                        ESStateField.NET | ESStateField.SAVE,
                        lights -> lights.headlightsOn,
                        (lights, on) -> lights.headlightsOn = on);
    }

    @Override
    protected void defineRpcs(ESRpcSchema.Builder<ESComponent> builder) {
        super.defineRpcs(builder);
        // the driver's switch, nobody else's
        ESRpcSchema.RpcValidator<VehicleLightsComponent> driver = (self, args, call) ->
                call.sender() instanceof Entity sender
                        && self.hostEntity() != null
                        && self.hostEntity().getControllingPassenger() == sender;
        // the key flips what the server has, not what this client last heard; a script asks for a state
        builder.as(VehicleLightsComponent.class)
                .server(TOGGLE, RpcArgs.NONE, (self, args, call) -> self.setHeadlights(!self.headlightsOn), driver)
                .server(
                        SET,
                        RpcArgs.of(RpcArgTypes.BOOL),
                        (self, args, call) -> self.setHeadlights((Boolean) args[0]),
                        driver);
    }

    // ---- the switch

    /** Whether the headlights are on. */
    @ScriptCallable(pure = true)
    public boolean areHeadlightsOn() {
        return headlightsOn;
    }

    /**
     * Whether the brake lights are lit on this client: the brake or the handbrake is held. Always false on a server,
     * which draws none.
     */
    @ScriptCallable(pure = true)
    public boolean areBrakeLightsLit() {
        return shownBrake != null && shownBrake;
    }

    /**
     * Switches the headlights. The server's to say; a client's call asks it, and only the driver's is heard: asked
     * every time, as what this client last heard may be behind a switch on its way.
     */
    @ScriptCallable(keywords = {"lamps", "lights", "beam"})
    public void setHeadlights(boolean on) {
        Entity host = hostEntity();
        if (host != null && host.level().isClientSide) {
            rpc(SET, on);
            return;
        }
        if (on != headlightsOn) {
            headlightsOn = on;
            markStateDirty();
        }
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null || !host.level().isClientSide) {
            return;
        }
        if (headlightsAction.isEmpty() || !ESEntityRuntime.isLocallyControlled(host)) {
            keyHeld = false;
            return;
        }
        VehicleInputComponent input = ESEntityRuntime.find(host, VehicleInputComponent.class);
        var action = input == null ? null : input.action(headlightsAction.ref());
        boolean held = action != null && action.value().x() != 0f;
        if (held && !keyHeld) {
            rpc(TOGGLE);
        }
        keyHeld = held;
    }

    // ---- the lamps, on each client

    @Override
    public void updateFrame(float deltaSeconds) {
        ESObject self = owner();
        Entity host = hostEntity();
        if (self == null || host == null) {
            return;
        }
        if (shownHeadlights == null || shownHeadlights != headlightsOn) {
            shownHeadlights = headlightsOn;
            ESObject lamps = headlights.resolve(self.root());
            if (lamps != null) {
                for (LightComponent light : lamps.getComponentsInChildren(LightComponent.class, new ArrayList<>())) {
                    light.setEnabled(headlightsOn);
                }
            }
            glow(headlightGlass.resolve(self.root()), headlightsOn ? headlightGlow : 0);
        }
        boolean braking = ESEntityRuntime.mover(host) instanceof VehicleMovementComponent mover
                && (mover.isBrakeHeld() || mover.isHandbrakeHeld());
        if (shownBrake == null || shownBrake != braking) {
            shownBrake = braking;
            glow(brakeGlass.resolve(self.root()), braking ? brakeGlow : 0);
        }
    }

    private void glow(@Nullable ESObject glass, int argb) {
        if (glass == null) {
            return;
        }
        float strength = argb == 0 ? 0f : glowStrength;
        Vector4f colour = new Vector4f(
                ((argb >> 16) & 0xFF) / 255f * strength,
                ((argb >> 8) & 0xFF) / 255f * strength,
                (argb & 0xFF) / 255f * strength,
                1f);
        List<MeshRendererBase> renderers = glass.getComponentsInChildren(MeshRendererBase.class, new ArrayList<>());
        for (MeshRendererBase renderer : renderers) {
            renderer.setColorParameterValueOnMaterials(BuiltinShaders.EMISSION_COLOR, colour);
        }
    }

    public ESObjectRef headlights() {
        return headlights;
    }

    public void setHeadlightsObject(ESObject object) {
        headlights = new ESObjectRef(object);
    }

    public void setHeadlightGlass(ESObject object) {
        headlightGlass = new ESObjectRef(object);
    }

    public void setBrakeGlass(ESObject object) {
        brakeGlass = new ESObjectRef(object);
    }

    public void setHeadlightsAction(AssetRef action) {
        headlightsAction = action == null ? AssetRef.EMPTY : action;
    }
}
