package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.UnitLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Light, dust and noise at places of the level. A crowd does the same thing many times at once: a few of them are enough. */
final class Effects {

    /** So often a cue is heard, and seen, in one tick at most. */
    private static final int HEARD = 2;
    private static final int SEEN = 8;
    /** From how far off it is worth it. */
    private static final double FELT = 40;
    /** Ticks in which one answer is enough. */
    private static final int ANSWERS = 14;

    private final PrefabInstance board;
    private final Level level;
    private final Place place;
    private final Crane crane;
    private final Night night;
    private final Cat cat;
    private final RandomSource random = RandomSource.create();
    private final Map<Cue, int[]> now = new EnumMap<>(Cue.class);
    private long tick;
    private long answered = -100;
    /** What the blows of the last moments add up to, for the music. */
    private float heat;

    Effects(PrefabInstance board, Level level, Place place, Crane crane, Night night, Cat cat) {
        this.board = board;
        this.level = level;
        this.place = place;
        this.crane = crane;
        this.night = night;
        this.cat = cat;
    }

    void tick() {
        tick++;
    }

    private boolean mayStill(Cue cue, int of, int most) {
        int[] used = now.computeIfAbsent(cue, c -> new int[3]);
        if (used[2] != (int) tick) {
            used[0] = 0;
            used[1] = 0;
            used[2] = (int) tick;
        }
        return used[of]++ < most;
    }

    private static Vec3 ear() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    void play(Cue cue, Vec3 at) {
        heat += cue.heats;
        if (ear().distanceTo(at) > FELT) {
            return;
        }
        if (mayStill(cue, 0, HEARD)) {
            sound(cue.id(), at, cue.loud, 1f + cue.varies * (2 * random.nextFloat() - 1));
        }
        if (mayStill(cue, 1, SEEN)) {
            show(cue.id(), at);
            light(cue, at);
        }
    }

    /** For who commands, wherever they look. */
    void announce(Cue cue) {
        atEar(cue.id(), cue.loud);
    }

    private void atEar(String name, float loud) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(TabletopExample.id(name), SoundSource.MASTER, loud, 1f,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    /** One of them says it has heard: that it is chosen, or that it {@code goes}. */
    void answer(UnitType type, boolean goes) {
        if (tick - answered > ANSWERS || goes && tick - answered > ANSWERS / 2) {
            answered = tick;
            atEar((goes ? "go_" : "reply_") + UnitLook.of(type).name(), 0.75f);
        }
    }

    void hero(Side side) {
        atEar(side == Side.TOYS ? "hero_toys" : "hero_mice", 0.9f);
    }

    /**
     * How loud something there is for this player. These are small things, and who commands sees them through a camera high
     * over them: what counts is how far off the picture's middle they are, and a little how near one looks.
     */
    float loud(Vec3 at) {
        if (!crane.isOpen()) {
            return 0.8f;
        }
        Vector3f p = place.rules(at);
        float off = (float) Math.hypot(p.x - crane.x(), p.z - crane.z()) / (0.8f * crane.far());
        return (1f - 0.4f * crane.howFar()) / (1f + off * off);
    }

    /** From where it is heard: the same way, but as if one's ear were by it. */
    Vec3 heardAt(Vec3 ear, Vec3 at) {
        return crane.isOpen() ? ear.lerp(at, Math.min(1, 2 / Math.max(ear.distanceTo(at), 0.01))) : at;
    }

    void sound(String name, Vec3 at, float loud, float pitch) {
        Vec3 from = heardAt(ear(), at);
        level.playLocalSound(from.x, from.y, from.z, SoundEvent.createVariableRangeEvent(TabletopExample.id(name)), SoundSource.NEUTRAL,
                loud * loud(at), pitch, false);
    }

    /** What has gathered since it was last asked for. */
    float takeHeat() {
        float was = heat;
        heat = 0f;
        return was;
    }

    /** What it lights up round it, and what it leaves there. */
    private void light(Cue cue, Vec3 at) {
        Vector3f p = place.rules(at);
        switch (cue) {
            case MUSKET -> night.flash(p.x, p.z, p.y, 1.7f, 0xFFC878, 1.0f, 0.11f);
            case CANNON -> night.flash(p.x, p.z, p.y, 3.2f, 0xFFB050, 2.6f, 0.20f);
            case BURST -> {
                night.flash(p.x, p.z, p.y + 0.15f, 3.6f, 0xFF9038, 3.4f, 0.42f);
                night.scorch(p.x, p.z, 1.0f, 0.75f);
            }
            case BUILT -> night.flash(p.x, p.z, p.y + 0.6f, 3.0f, 0xFFD890, 1.3f, 1.0f);
            case TRAINED -> night.flash(p.x, p.z, p.y + 0.2f, 1.6f, 0xFFE0B0, 0.6f, 0.5f);
            case CAMP -> night.flash(p.x, p.z, p.y + 0.3f, 3.0f, 0xFFE8C0, 1.6f, 0.9f);
            default -> {
            }
        }
        if ((cue == Cue.BURST || cue == Cue.CRUMBLE) && cat.stir()) {
            sound("cat_stirs", cat.at(), 0.8f, 1f);
        }
    }

    /** The dust in the lamp's light: it is there as long as the board is. */
    @Nullable
    FxHandle airs() {
        FxPlayback playback = FxPlaybacks.current();
        return playback == null ? null : playback.spawnAt(
                board.root(), TabletopExample.NS + ":air", true, new Vector3f(), new Vector3f(), new Vector3f(1f), "air");
    }

    /** An effect by its file's name. */
    void show(String name, Vec3 at) {
        FxPlayback playback = FxPlaybacks.current();
        if (playback != null) {
            Vector3f none = new Vector3f();
            playback.spawnAtLocation(board, TabletopExample.NS + ":" + name, at, none, none, none, new Vector3f(1f), name);
        }
    }

    void shake(Vec3 at, float strength) {
        double far = ear().distanceTo(at);
        crane.shake(strength * (float) Math.clamp(1.4 - far / 12, 0, 1));
    }

    RandomSource random() {
        return random;
    }
}
