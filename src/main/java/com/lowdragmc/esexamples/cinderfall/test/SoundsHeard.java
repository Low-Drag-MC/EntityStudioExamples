package com.lowdragmc.esexamples.cinderfall.test;

import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

/** What this client's sound engine is asked to play, from the moment it is made until it is closed. */
public final class SoundsHeard implements AutoCloseable {

    private final List<ResourceLocation> heard = new ArrayList<>();
    private final Consumer<PlaySoundEvent> ear = event -> {
        if (event.getSound() != null) {
            heard.add(event.getSound().getLocation());
        }
    };

    public SoundsHeard() {
        NeoForge.EVENT_BUS.addListener(PlaySoundEvent.class, ear);
    }

    /** How many times one of the example's sounds was asked for since the last {@link #clear}. */
    public int count(String name) {
        ResourceLocation id = ResourceLocation.parse(CinderfallSounds.id(name));
        return (int) heard.stream().filter(id::equals).count();
    }

    /** Everything asked for, in order. */
    public List<ResourceLocation> all() {
        return List.copyOf(heard);
    }

    public void clear() {
        heard.clear();
    }

    @Override
    public void close() {
        NeoForge.EVENT_BUS.unregister(ear);
    }
}
