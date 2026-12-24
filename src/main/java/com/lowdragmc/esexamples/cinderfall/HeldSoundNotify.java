package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.notify.NotifyContext;
import com.lowdragmc.entitystudio.core.notify.NotifyKind;
import com.lowdragmc.entitystudio.core.notify.NotifyType;
import com.lowdragmc.entitystudio.core.notify.NotifyTypes;
import com.lowdragmc.entitystudio.core.skeleton.BoneName;
import com.lowdragmc.entitystudio.runtime.audio.SoundPickers;
import com.lowdragmc.entitystudio.runtime.audio.SoundPlayback;
import com.lowdragmc.entitystudio.runtime.audio.SoundPlayback.SoundHandle;
import com.lowdragmc.entitystudio.runtime.audio.SoundPlaybacks;
import com.lowdragmc.entitystudio.runtime.notify.ConfiguredStateNotify;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.lowdraglib2.configurator.ConfiguratorParser;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.configurator.ui.ConfiguratorGroup;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * A window on a clip or a montage over which a sound goes on: played over and over from where the window opens, and
 * faded out as it closes or as what it is on is cut short. For what has no length of its own, as breathing fire, where a
 * sound played once would run on past a blow that stopped it. Not a looping cue, which goes by a tag its body holds and
 * everybody is told of: this has no such state, and begins and ends with the picture of it on each client.
 */
public final class HeldSoundNotify extends ConfiguredStateNotify<SoundHandle> {

    public static final String ID = "es_examples_cinderfall:held_sound";
    public static final NotifyType<HeldSoundNotify> TYPE =
            NotifyTypes.register(NotifyType.builder(ID, NotifyKind.STATE, HeldSoundNotify::new)
                    .color(0xFF7FBFFF)
                    .build());

    /** The registry id, drawn as a registry search and not as a text field ({@link #buildConfigurator}). */
    @Persisted
    private String sound = "";

    @Configurable(name = "es.notify.volume")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    private float volume = 1f;

    @Configurable(name = "es.notify.pitch")
    @ConfigNumber(range = {0.5, 2}, wheel = 0.05)
    private float pitch = 1f;

    @Configurable(name = "es.notify.category", tips = "es.notify.category.tips")
    private SoundSource category = SoundSource.HOSTILE;

    @Configurable(name = "es.notify.bone", tips = "es.notify.bone.tips")
    private BoneName bone = BoneName.EMPTY;

    @Configurable(name = "es_examples_cinderfall.held_sound.fade_out",
            tips = "es_examples_cinderfall.held_sound.fade_out.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.05)
    private float fadeOut = 0.25f;

    public HeldSoundNotify() {}

    /** @param bone where on the body it comes from; empty for the middle of it */
    public HeldSoundNotify(
            String sound, SoundSource category, float volume, float pitch, String bone, float fadeOut) {
        this.sound = sound;
        this.category = category;
        this.volume = volume;
        this.pitch = pitch;
        this.bone = BoneName.of(bone);
        this.fadeOut = fadeOut;
    }

    @Override
    public NotifyType<?> type() {
        return TYPE;
    }

    @Override
    public String label() {
        ResourceLocation id = ResourceLocation.tryParse(sound);
        return id == null ? sound : id.getPath();
    }

    @Override
    public void buildConfigurator(ConfiguratorGroup father) {
        SoundPickers.addSoundPicker(
                father, "es.notify.sound", "es.notify.sound.tips", () -> sound, chosen -> sound = chosen, event -> {
                    SoundPlayback playback = SoundPlaybacks.current();
                    if (playback != null) {
                        playback.preview(event, volume, pitch);
                    }
                });
        ConfiguratorParser.createConfigurators(father, this);
    }

    @Nullable
    @Override
    public SoundHandle begin(NotifyContext ctx) {
        SoundPlayback playback = SoundPlaybacks.current();
        if (playback == null || !ctx.env().clientSide() || !(ctx.host() instanceof ESObject body)) {
            return null;
        }
        return playback.play(body, sound, category, volume, pitch, bone.name(), null, true, true);
    }

    @Override
    public void end(NotifyContext ctx, @Nullable SoundHandle playing) {
        if (playing != null) {
            playing.stop(fadeOut, 0f);
        }
    }
}
