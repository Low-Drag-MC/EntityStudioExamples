package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.gravity.Actor;
import com.lowdragmc.esexamples.ai_playground.gravity.BoltComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.LooseComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Shown;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/** What flies or lies about: an orb of glue or boiling tea is a light that leaves a trail, a crate or a barrel only is there. */
final class GlowLook implements Shown {

    private final Actor actor;
    private final List<MeshRendererBase> glows;
    private final boolean tea;
    private final boolean orb;
    private final float thick;
    @Nullable
    private ArenaLook room;
    @Nullable
    private FxHandle trail;
    private float age;

    GlowLook(Actor actor) {
        this.actor = actor;
        ESObject root = actor.owner().root();
        glows = Colours.glows(root);
        tea = actor instanceof BoltComponent;
        orb = actor instanceof LooseComponent loose && loose.kind == LooseComponent.Kind.ORB;
        thick = tea ? 0.2f : orb ? 0.24f : 0.52f;
        if (tea || orb) {
            Colours.paint(glows, tea ? Colours.TEA : Colours.ORB, 1f);
            trail = Effects.on(root, tea ? "tea_trail" : "glue_trail", 1f);
        }
    }

    @Override
    public void tick() {
        if (room == null) {
            room = ArenaLook.at(actor.hostEntity().position());
            if (room != null) {
                room.board.show(actor.owner().root());
            }
        }
    }

    @Override
    public void frame(float seconds) {
        age += seconds;
        if (room == null) {
            return;
        }
        Vec3 now = actor.hostEntity().getPosition(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        Vector3d at = new Vector3d(now.x, now.y, now.z);
        room.body(at, thick);
        if (tea || orb) {
            float beat = 1f + 0.15f * (float) Math.sin(age * 23f);
            room.lights.shine(room.arena.toRoom(at), tea ? Colours.TEA : Colours.ORB, 6f, 1.7f * beat);
        }
    }

    @Override
    public void close() {
        if (trail != null) {
            trail.stop(false);
        }
    }
}
