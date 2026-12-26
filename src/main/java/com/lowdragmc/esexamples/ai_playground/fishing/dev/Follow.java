package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.fishing.client.SeaView;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** An eye for pictures from outside: it goes with a boat, or stands by the pier, and looks at who is there. */
final class Follow {

    private static final Follow ONE = new Follow();
    private static final float WIDE = 50f;

    private PrefabInstance rig;
    private int boat;
    private final Vector3f from = new Vector3f();
    private final Vector3f at = new Vector3f();
    private boolean on;

    private Follow() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderFrameEvent.Pre.class, event -> ONE.frame());
    }

    /** From there, looking there: as seen from that boat's middle with its bow along z, or in the rules' places for −1. */
    static void look(int boat, Vector3f from, Vector3f at) {
        ONE.boat = boat;
        ONE.from.set(from);
        ONE.at.set(at);
        ONE.on = true;
    }

    static void stop() {
        ONE.on = false;
        if (ONE.rig != null) {
            SequenceEye.release(ONE);
            LocalPrefabs.destroy(ONE.rig);
            ONE.rig = null;
        }
    }

    private void frame() {
        SeaView view = SeaView.any();
        if (!on || view == null) {
            return;
        }
        if (rig == null) {
            ESObject root = new ESObject("follow");
            root.addComponent(new CameraComponent()).fov = WIDE;
            rig = LocalPrefabs.spawn(Minecraft.getInstance().level, root, view.place().origin(), new Quaternionf(), null);
        }
        Vector3f eye = new Vector3f(from);
        Vector3f to = new Vector3f(at);
        if (boat >= 0) {
            float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            Vector3f middle = view.boat(boat, partial).mul(1f, 0f, 1f);
            float yaw = view.boatYaw(boat, partial);
            eye.rotateY(yaw).add(middle);
            to.rotateY(yaw).add(middle);
        }
        Vector3f way = to.sub(eye);
        rig.place(view.place().level(eye), view.place().facing((float) Math.atan2(way.x, way.z), (float) Math.atan2(way.y, Math.hypot(way.x, way.z)), 0f));
        SequenceEye.show(this, null, SequenceEye.Source.of(rig), 1f, true);
    }
}
