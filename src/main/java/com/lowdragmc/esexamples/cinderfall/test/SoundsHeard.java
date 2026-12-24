package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

/** What this client's sound engine is asked to play, from the moment it is made until it is closed. */
public final class SoundsHeard implements AutoCloseable {

    /** One of them, and the client tick it was asked for in. */
    public record Heard(SoundInstance sound, int tick) {

        ResourceLocation id() {
            return sound.getLocation();
        }
    }

    private final List<Heard> heard = new ArrayList<>();
    /** How many of them were asked for before the last {@link #clear}. */
    private int before;
    private final Consumer<PlaySoundEvent> ear = event -> {
        if (event.getSound() != null) {
            heard.add(new Heard(event.getSound(), now()));
        }
    };

    public SoundsHeard() {
        NeoForge.EVENT_BUS.addListener(PlaySoundEvent.class, ear);
    }

    static int now() {
        return Minecraft.getInstance().gui.getGuiTicks();
    }

    private static Stream<Heard> named(List<Heard> among, String name) {
        ResourceLocation id = ResourceLocation.parse(CinderfallSounds.id(name));
        return among.stream().filter(each -> each.id().equals(id));
    }

    private List<Heard> since() {
        return heard.subList(before, heard.size());
    }

    /** How many times one of the example's sounds was asked for since the last {@link #clear}. */
    public int count(String name) {
        return (int) named(since(), name).count();
    }

    /** The tick it was last asked for in since then; -1 when it was not. */
    public int last(String name) {
        return named(since(), name).reduce((one, next) -> next).map(Heard::tick).orElse(-1);
    }

    /**
     * How loud the last of it is this moment, of 1, whenever that was asked for; 0 when the engine does not play it.
     * Not one before: the engine says for good that it is playing one it dropped for its slider.
     */
    public float volume(String name) {
        var engine = Minecraft.getInstance().getSoundManager();
        return named(heard, name)
                .reduce((one, next) -> next)
                .filter(each -> engine.isActive(each.sound()))
                .map(each -> each.sound().getVolume())
                .orElse(0f);
    }

    /** The example's own asked for since the last {@link #clear}, in order. */
    public List<Heard> own() {
        return since().stream().filter(each -> each.id().getNamespace().equals(CinderfallExample.NS)).toList();
    }

    /** Everything asked for since then, in order. */
    public List<ResourceLocation> all() {
        return since().stream().map(Heard::id).toList();
    }

    public void clear() {
        before = heard.size();
    }

    @Override
    public void close() {
        NeoForge.EVENT_BUS.unregister(ear);
    }
}
