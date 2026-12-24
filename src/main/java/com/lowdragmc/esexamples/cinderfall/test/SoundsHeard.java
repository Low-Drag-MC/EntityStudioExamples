package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

/** What this client's sound engine is asked to play, from the moment it is made until it is closed. */
public final class SoundsHeard implements AutoCloseable {

    /**
     * One of them, and when it was asked for, in milliseconds: by the clock, as they sound by that, and a long frame runs
     * several ticks at once.
     *
     * @param over for a piece of music, how loud the loudest other one still was then
     */
    public record Heard(SoundInstance sound, long at, float over) {

        ResourceLocation id() {
            return sound.getLocation();
        }
    }

    private final List<Heard> heard = new ArrayList<>();
    /** How many of them were asked for before the last {@link #clear}. */
    private int before;
    private final Consumer<PlaySoundEvent> ear = event -> {
        if (event.getSound() != null) {
            heard.add(new Heard(event.getSound(), Util.getMillis(), music(event.getSound()) ? loudest() : 0f));
        }
    };

    public SoundsHeard() {
        NeoForge.EVENT_BUS.addListener(PlaySoundEvent.class, ear);
    }

    private static boolean music(SoundInstance sound) {
        return sound.getLocation().getNamespace().equals(CinderfallExample.NS)
                && sound.getLocation().getPath().startsWith("music.");
    }

    private float loudest() {
        return (float) heard.stream()
                .filter(each -> music(each.sound()))
                .map(each -> each.id().getPath())
                .distinct()
                .mapToDouble(this::volume)
                .max()
                .orElse(0);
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

    /** When it was last asked for since then, in milliseconds; -1 when it was not. */
    public long last(String name) {
        return named(since(), name).reduce((one, next) -> next).map(Heard::at).orElse(-1L);
    }

    /** How loud the music before it still was as {@code name} was last asked for since then; -1 when it was not. */
    public float over(String name) {
        return named(since(), name).reduce((one, next) -> next).map(Heard::over).orElse(-1f);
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

    /** The names of the example's own asked for since it was made. */
    public Set<String> ever() {
        return heard.stream()
                .filter(each -> each.id().getNamespace().equals(CinderfallExample.NS))
                .map(each -> each.id().getPath())
                .collect(Collectors.toCollection(TreeSet::new));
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
