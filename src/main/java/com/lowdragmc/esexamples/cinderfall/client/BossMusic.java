package com.lowdragmc.esexamples.cinderfall.client;

import com.lowdragmc.entitystudio.runtime.audio.SoundPickers;
import com.lowdragmc.esexamples.cinderfall.BattleMusicComponent;
import com.lowdragmc.esexamples.cinderfall.BattleMusicComponent.Ground;
import com.lowdragmc.esexamples.cinderfall.MusicStage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Plays the music of the fight this client's player stands on the ground of ({@link BattleMusicComponent}), one piece at
 * a time, each fading into the next as their stages say. Minecraft's own keeps quiet meanwhile, and for a while after.
 */
final class BossMusic {

    private static final BossMusic INSTANCE = new BossMusic();

    /** A piece that is over once cannot be come in on halfway: started only so soon after its stage began. */
    private static final int IN_TIME_TICKS = 10;
    /** Coming onto the ground or going off it, what is playing there fades over at least this. */
    private static final float ARRIVING_SECONDS = 1.5f;
    /** Minecraft plays its next piece at once when nothing keeps it from it any more. */
    private static final int QUIET_AFTER_TICKS = 1200;
    /** Seconds a piece takes to start sounding, about: one that comes in as another ends is asked for as much early. */
    private static final float STARTS_IN = 0.05f;
    /** How long a loop has to be gone from the engine to be started again: the resources reloaded, for one. */
    private static final int GONE_TICKS = 20;
    /** And how often, when it never is there. */
    private static final int TRIES = 3;

    @Nullable
    private ClientLevel level;

    @Nullable
    private BattleMusicComponent owner;
    /** Where {@link #owner} was last heard: a piece played to its end is heard there when its body is gone. */
    @Nullable
    private Ground ground;

    private int ownerTicks;

    @Nullable
    private MusicStage stage;

    @Nullable
    private Voice playing;

    /**
     * When it began, by the clock and not by ticks: a long frame loses some of those, a slowed game has fewer, and it
     * sounds on through both. Moved on for as long as the game is paused, when it does not.
     */
    private long startedAt;

    private long tickedAt;
    /** With the slider all the way down the engine drops it, and says ever after that it is playing it. */
    private boolean dropped;
    /** Another mod plays one of its own in its place, or none: started again, there would be one more of that. */
    private boolean replaced;

    private int goneTicks;
    private int tries;

    private int quietTicks;

    private BossMusic() {}

    static void register(IEventBus bus) {
        bus.addListener(ClientTickEvent.Post.class, event -> INSTANCE.tick(Minecraft.getInstance()));
        bus.addListener(SelectMusicEvent.class, event -> {
            if (INSTANCE.owner != null || INSTANCE.playing != null || INSTANCE.quietTicks > 0) {
                event.overrideMusic(null);
            }
        });
        bus.addListener(EventPriority.LOWEST, PlaySoundEvent.class, event -> {
            if (event.getOriginalSound() == INSTANCE.playing) {
                INSTANCE.replaced = event.getSound() != event.getOriginalSound();
            }
        });
    }

    private void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        long now = Util.getMillis();
        long passed = now - tickedAt;
        tickedAt = now;
        if (minecraft.level == null || player == null || minecraft.level != level) {
            // the engine drops all it plays with the level
            level = minecraft.level;
            owner = null;
            ground = null;
            stage = null;
            playing = null;
            quietTicks = 0;
            return;
        }
        if (minecraft.isPaused()) {
            startedAt += passed;
            return;
        }
        BattleMusicComponent heard = player.isAlive() ? BattleMusicComponent.heardBy(player, owner) : null;
        if (heard != owner) {
            owner = heard;
            ownerTicks = 0;
        }
        if (owner != null) {
            ownerTicks++;
            ground = owner.ground();
            turnTo(owner.stage());
        } else if (playing == null || !(playing.stage.isToItsEnd() && player.isAlive() && ground.holds(player))) {
            turnTo(null);
        }
        if (playing != null && left() <= 0) {
            playing = null;
        }
        if (owner != null || playing != null) {
            quietTicks = QUIET_AFTER_TICKS;
        } else if (quietTicks > 0) {
            quietTicks--;
        }
        if (playing != null) {
            keepUp(minecraft);
        }
    }

    private void turnTo(@Nullable MusicStage next) {
        if (next == stage) {
            return;
        }
        if (playing != null && next != null) {
            if (next.sound().equals(playing.stage.sound())) {
                stage = next;
                return;
            }
            if (playing.stage.isToItsEnd() && !next.isFighting() || left() > STARTS_IN && left() <= next.waits()) {
                return;
            }
        }
        stage = next;
        if (playing != null) {
            playing.leave(owner == null ? Math.max(ARRIVING_SECONDS, playing.stage.fadeOut()) : playing.stage.fadeOut());
            playing = null;
        }
        if (next == null || next.isPlayedOnce() && owner.stageTicks() > IN_TIME_TICKS) {
            return;
        }
        SoundEvent sound = SoundPickers.registered(next.sound());
        if (sound != null) {
            boolean arriving = ownerTicks <= IN_TIME_TICKS && !next.isPlayedOnce();
            tries = 0;
            play(new Voice(sound, next, arriving ? Math.max(ARRIVING_SECONDS, next.fadeIn()) : next.fadeIn()));
        }
    }

    private void play(Voice voice) {
        playing = voice;
        startedAt = Util.getMillis();
        dropped = false;
        replaced = false;
        goneTicks = 0;
        Minecraft.getInstance().getSoundManager().play(voice);
    }

    /** Seconds until what is playing is over; never for one that goes round. */
    private float left() {
        return playing.stage.isPlayedOnce()
                ? playing.stage.seconds() - (Util.getMillis() - startedAt) / 1000f
                : Float.MAX_VALUE;
    }

    /** One that goes round is started again when the engine has it no more; one played once is not. */
    private void keepUp(Minecraft minecraft) {
        if (playing.stage.isPlayedOnce()) {
            return;
        }
        SoundManager engine = minecraft.getSoundManager();
        if (minecraft.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0f) {
            dropped = true;
        } else if (minecraft.options.getSoundSourceVolume(SoundSource.MASTER) <= 0f) {
            // it starts nothing then
            goneTicks = 0;
        } else if (!dropped && engine.isActive(playing)) {
            goneTicks = 0;
            tries = 0;
        } else if (dropped || !replaced && ++goneTicks >= GONE_TICKS && tries < TRIES) {
            tries++;
            engine.stop(playing);
            play(new Voice(playing.event, playing.stage, ARRIVING_SECONDS));
        }
    }

    /** One piece playing, the same wherever its listener is, and its fades. */
    private static final class Voice extends AbstractTickableSoundInstance {

        private final SoundEvent event;
        private final MusicStage stage;
        private float gain;
        private float goal = 1f;
        private float perTick;

        Voice(SoundEvent event, MusicStage stage, float fadeIn) {
            super(event, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.event = event;
            this.stage = stage;
            looping = !stage.isPlayedOnce();
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            perTick = 1f / Math.max(1f, fadeIn * 20f);
            gain = fadeIn > 0f ? 0f : 1f;
            volume = stage.volume() * gain;
        }

        void leave(float fadeOut) {
            goal = 0f;
            perTick = 1f / Math.max(1f, fadeOut * 20f);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            gain = Mth.approach(gain, goal, perTick);
            volume = stage.volume() * gain;
            if (goal == 0f && gain == 0f) {
                stop();
            }
        }
    }
}
