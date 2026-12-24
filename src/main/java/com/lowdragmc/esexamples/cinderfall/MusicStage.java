package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.audio.SoundPickers;
import com.lowdragmc.entitystudio.runtime.audio.SoundPlayback;
import com.lowdragmc.entitystudio.runtime.audio.SoundPlaybacks;
import com.lowdragmc.lowdraglib2.configurator.ConfiguratorParser;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.configurator.ui.Configurator;
import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A stage of a fight and the music it has: one row of a {@link BattleMusicComponent}. Mutable, as the Inspector edits it
 * in place; saved by {@link #CODEC}.
 */
public final class MusicStage {

    public static final Codec<MusicStage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.STRING.optionalFieldOf("during", "").forGetter(stage -> stage.during.name()),
                    Codec.STRING.optionalFieldOf("sound", "").forGetter(stage -> stage.sound),
                    Codec.FLOAT.optionalFieldOf("seconds", 0f).forGetter(stage -> stage.seconds),
                    Codec.BOOL.optionalFieldOf("to_its_end", false).forGetter(stage -> stage.toItsEnd),
                    Codec.FLOAT.optionalFieldOf("volume", 1f).forGetter(stage -> stage.volume),
                    Codec.FLOAT.optionalFieldOf("fade_in", 0f).forGetter(stage -> stage.fadeIn),
                    Codec.FLOAT.optionalFieldOf("fade_out", 1f).forGetter(stage -> stage.fadeOut),
                    Codec.FLOAT.optionalFieldOf("waits", 0f).forGetter(stage -> stage.waits),
                    Codec.BOOL.optionalFieldOf("fighting", false).forGetter(stage -> stage.fighting))
            .apply(instance, MusicStage::read));

    public static final StreamCodec<ByteBuf, MusicStage> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    @Configurable(name = "es_examples_cinderfall.music.during", tips = "es_examples_cinderfall.music.during.tips")
    private GameplayTag during = GameplayTag.NONE;

    /** Drawn as a registry search, not as a text field ({@link #configurator}). */
    private String sound = "";

    @Configurable(name = "es_examples_cinderfall.music.seconds", tips = "es_examples_cinderfall.music.seconds.tips")
    @ConfigNumber(range = {0, 3600}, wheel = 0.1)
    private float seconds;

    @Configurable(name = "es_examples_cinderfall.music.to_its_end",
            tips = "es_examples_cinderfall.music.to_its_end.tips")
    private boolean toItsEnd;

    @Configurable(name = "es_examples_cinderfall.music.volume", tips = "es_examples_cinderfall.music.volume.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    private float volume = 1f;

    @Configurable(name = "es_examples_cinderfall.music.fade_in", tips = "es_examples_cinderfall.music.fade_in.tips")
    @ConfigNumber(range = {0, 60}, wheel = 0.1)
    private float fadeIn;

    @Configurable(name = "es_examples_cinderfall.music.fade_out", tips = "es_examples_cinderfall.music.fade_out.tips")
    @ConfigNumber(range = {0, 60}, wheel = 0.1)
    private float fadeOut = 1f;

    @Configurable(name = "es_examples_cinderfall.music.waits", tips = "es_examples_cinderfall.music.waits.tips")
    @ConfigNumber(range = {0, 60}, wheel = 0.1)
    private float waits;

    @Configurable(name = "es_examples_cinderfall.music.fighting", tips = "es_examples_cinderfall.music.fighting.tips")
    private boolean fighting;

    public MusicStage() {}

    /**
     * @param during what its body holds then; NONE for whenever it holds nothing an earlier stage asks for
     * @param sound  the sound event's id; empty for silence
     */
    public static MusicStage of(GameplayTag during, String sound) {
        MusicStage stage = new MusicStage();
        stage.during = during;
        stage.sound = sound;
        return stage;
    }

    /** Played once, and as long as this: what comes after it can come in there. */
    public MusicStage once(float seconds) {
        this.seconds = seconds;
        return this;
    }

    /** Played once and to its end, whatever its body does meanwhile, gone from the world or not. */
    public MusicStage toItsEnd(float seconds) {
        toItsEnd = true;
        return once(seconds);
    }

    public MusicStage fades(float in, float out) {
        fadeIn = in;
        fadeOut = out;
        return this;
    }

    /** It lets a piece played once go on for up to so many seconds more, and comes in as that ends. */
    public MusicStage waits(float seconds) {
        waits = seconds;
        return this;
    }

    /** The fight is on in it: heard over the last piece of another's, and rather than one that is not fighting. */
    public MusicStage fighting() {
        fighting = true;
        return this;
    }

    private static MusicStage read(String during, String sound, float seconds, boolean toItsEnd, float volume,
            float fadeIn, float fadeOut, float waits, boolean fighting) {
        MusicStage stage = of(GameplayTag.of(during), sound).once(seconds).fades(fadeIn, fadeOut).waits(waits);
        stage.toItsEnd = toItsEnd;
        stage.volume = volume;
        stage.fighting = fighting;
        return stage;
    }

    public MusicStage copy() {
        return read(during.name(), sound, seconds, toItsEnd, volume, fadeIn, fadeOut, waits, fighting);
    }

    public GameplayTag during() {
        return during;
    }

    public String sound() {
        return sound;
    }

    /** 0 when it plays over and over. */
    public float seconds() {
        return seconds;
    }

    public boolean isPlayedOnce() {
        return seconds > 0f;
    }

    public boolean isToItsEnd() {
        return toItsEnd && isPlayedOnce();
    }

    public float volume() {
        return volume;
    }

    public float fadeIn() {
        return fadeIn;
    }

    public float fadeOut() {
        return fadeOut;
    }

    public float waits() {
        return waits;
    }

    public boolean isFighting() {
        return fighting;
    }

    /** One row of a list of them: its own fields, edited in place. */
    Configurator configurator() {
        ConfiguratorGroup group = new ConfiguratorGroup("es_examples_cinderfall.music.stage", false);
        SoundPickers.addSoundPicker(group, "es_examples_cinderfall.music.sound", "es_examples_cinderfall.music.sound.tips",
                () -> sound, chosen -> sound = chosen, event -> {
                    SoundPlayback playback = SoundPlaybacks.current();
                    if (playback != null) {
                        playback.preview(event, volume, 1f);
                    }
                });
        ConfiguratorParser.createConfigurators(group, this);
        return group;
    }
}
