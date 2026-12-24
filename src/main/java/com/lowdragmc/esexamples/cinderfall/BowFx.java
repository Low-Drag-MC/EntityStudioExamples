package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.esexamples.cinderfall.client.BowView;
import com.lowdragmc.esexamples.cinderfall.client.PromptFx;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Effects and sounds of the bow played at a place, on this client alone. */
public final class BowFx {

    private BowFx() {}

    /** An FX at a place in {@code by}'s level, its front along {@code way}. */
    @Nullable
    public static FxHandle play(@Nullable ESObject by, String fx, Vec3 at, Vec3 way) {
        return play(by, fx, at, StarArrowComponent.along(way));
    }

    /** An FX at a place in {@code by}'s level, turned {@code turn} there. */
    @Nullable
    public static FxHandle play(@Nullable ESObject by, String fx, Vec3 at, Quaternionf turn) {
        FxPlayback playback = FxPlaybacks.current();
        if (by == null || by.tree() == null || playback == null) {
            return null;
        }
        FxHandle played = playback.spawnAtLocation(
                by.tree(),
                fx,
                at,
                new Vector3f(),
                new Vector3f(),
                ESTransform.degrees(turn),
                new Vector3f(1f),
                "");
        PromptFx.now(played);
        return played;
    }

    /** Has {@code player} play, seen from this frame on: a thing that is over in half a second is late by a tenth. */
    static void start(FxPlayer player) {
        player.play();
        PromptFx.now(player.instance());
    }

    /** Something came down {@code at}, felt in the view by whoever is near: {@link BowView#felt}. */
    static void felt(Vec3 at, CameraShake shake, float full, float none) {
        BowView.felt(at, shake, full, none);
    }

    /** A sound at a place, a little higher or lower each time; how far it carries is its own to say. */
    public static void sound(@Nullable Level level, Vec3 at, String sound) {
        if (level != null) {
            level.playLocalSound(
                    at.x,
                    at.y,
                    at.z,
                    SoundEvent.createVariableRangeEvent(ResourceLocation.parse(sound)),
                    SoundSource.PLAYERS,
                    1f,
                    0.95f + level.random.nextFloat() * 0.1f,
                    false);
        }
    }
}
