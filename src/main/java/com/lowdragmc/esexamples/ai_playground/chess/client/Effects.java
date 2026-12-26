package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.chess.ChessExample;
import com.lowdragmc.esexamples.ai_playground.chess.ChessSounds;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Light, dust, noise and shaking at places of the level, for whoever is near. */
final class Effects {

    private static final CameraShake BLOW = CameraShake.builder()
            .duration(0.45f).blend(0.01f, 0.38f).frequency(17f)
            .rotation(1.3f, 0.5f, 0.8f).position(0.05f, 0.10f, 0f).build();
    /** How far off a blow is still felt. */
    private static final double FELT = 22;

    private final PrefabInstance board;
    private final Level level;
    private final TableCamera camera;
    private final RandomSource random = RandomSource.create();

    Effects(PrefabInstance board, Level level, TableCamera camera) {
        this.board = board;
        this.level = level;
        this.camera = camera;
    }

    void play(String name, Vec3 at) {
        play(name, at, 1f);
    }

    /** In the light of {@code side}'s court. */
    void play(String name, Side side, Vec3 at) {
        play(name + "_" + PieceBody.court(side), at, 1f);
    }

    void play(String name, Vec3 at, float scale) {
        FxPlayback playback = FxPlaybacks.current();
        if (playback != null) {
            Vector3f none = new Vector3f();
            playback.spawnAtLocation(board, ChessExample.NS + ":" + name, at, none, none, none, new Vector3f(scale), name);
        }
    }

    void sound(String name, Vec3 at, float volume) {
        sound(name, at, volume, 0.94f + 0.12f * random.nextFloat());
    }

    void sound(String name, Vec3 at, float volume, float pitch) {
        // who looks down from above hears as if from there: near enough to hear it all
        level.playLocalSound(at.x, at.y, at.z, ChessSounds.of(name), SoundSource.BLOCKS, volume, pitch, false);
    }

    /** For all who play, wherever they look from. */
    void announce(String name, float volume) {
        Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        level.playLocalSound(ear.x, ear.y, ear.z, ChessSounds.of(name), SoundSource.BLOCKS, volume, 1f, false);
    }

    void shake(Vec3 at, float strength) {
        camera.shake(strength);
        double far = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        float felt = strength * (float) Math.clamp(1 - far / FELT, 0, 1);
        if (felt > 0.02f) {
            ViewOverlays.shake(BLOW, felt);
        }
    }

    RandomSource random() {
        return random;
    }
}
