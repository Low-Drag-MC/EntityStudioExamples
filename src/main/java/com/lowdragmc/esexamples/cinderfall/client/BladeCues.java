package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.core.effects.GameplayCueEvent;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueManager;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueNotify;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.esexamples.cinderfall.BladeEclipse;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.EclipseComponent;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** What a client draws of the blade's skill; the cues of its blows are files, and need no code. */
final class BladeCues {

    private BladeCues() {}

    static void register() {
        GameplayCueManager.register(BladeEclipse.CUE, new Crescent());
    }

    /** A crescent let go: it goes on from the blade, on its way from this very frame. */
    private static final class Crescent implements GameplayCueNotify {
        @Override
        public void preload(PreloadContext context) {
            context.prefab(BladeEclipse.CRESCENT);
            context.fx(BladeMoves.fx("eclipse"));
        }

        @Override
        public void handle(ESObject target, GameplayCueEvent event, GameplayCueParameters parameters) {
            Entity wielder = target.hostEntity();
            if (event != GameplayCueEvent.EXECUTED || wielder == null) {
                return;
            }
            List<Integer> after = parameters.effectContext().actorIds();
            EclipseComponent.show(
                    wielder,
                    parameters.gameplayEffectLevel(),
                    place(parameters.location()),
                    place(parameters.normal()),
                    after.isEmpty() ? null : wielder.level().getEntity(after.getFirst()));
        }

        private static Vec3 place(Vector3d at) {
            return new Vec3(at.x, at.y, at.z);
        }
    }
}
