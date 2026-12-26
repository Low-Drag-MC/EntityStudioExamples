package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.entitystudio.core.movement.instant.TeleportEffect;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Mind;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What a server is asked for to try one thing: the giant doing as told, and somebody put onto it. */
public final class Drill {

    private Drill() {}

    /** Has the giant do one clip after another, for ever, each turned by {@code turn} radians to its left. */
    public static Consumer<ArenaComponent> doing(float turn, String... clips) {
        int[] next = {0};
        return arena -> {
            Act last = arena.timeline().last();
            int ends = last.start() + arena.model().body().clip(last.clip()).ticks() - last.from();
            boolean begins = next[0] == 0;
            if (begins || arena.clock() + Mind.LEAD >= ends) {
                Act act = Act.of(clips[next[0]++ % clips.length], begins ? arena.clock() + Mind.LEAD : ends);
                arena.perform(act.turning(turn, 0));
            }
        };
    }

    /**
     * Puts somebody over the balcony at its shoulder blade, within a blow of the seal there. Any nearer to its back they
     * would sometimes catch hold of the moss on their way down instead of landing.
     */
    public static void ontoBlade(ArenaComponent arena, ServerPlayer player) {
        drop(arena, player, "chest", new Vector3f(2.1f, 17.2f, 3.7f));
    }

    /** Puts somebody into the air at a place of a bone as it is now, off whatever they held. */
    public static void drop(ArenaComponent arena, ServerPlayer player, String bone, Vector3f place) {
        int index = arena.model().rig().indexOf(bone);
        Vector3f at = arena.frame(arena.clock()).toArena(index, arena.model().rig().into(index, place), new Vector3f());
        Vec3 origin = arena.origin();
        MovementComponent mover = ESEntityRuntime.drivingMover(player);
        if (mover instanceof ClimberMovement climber && climber.climb().on()) {
            climber.restart();
        }
        mover.queueInstantEffect(TeleportEffect.to(origin.x + at.x, origin.y + at.y, origin.z + at.z));
    }
}
