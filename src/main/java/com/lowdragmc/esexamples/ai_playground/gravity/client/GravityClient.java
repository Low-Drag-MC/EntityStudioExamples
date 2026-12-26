package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.client.prefab.UIProviders;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.esexamples.ai_playground.gravity.Actor;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Cue;
import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.Puppet;
import com.lowdragmc.esexamples.ai_playground.gravity.Shown;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/** The game on a client: which look goes with which body. */
public final class GravityClient {

    private GravityClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(
                FMLClientSetupEvent.class, event -> event.enqueueWork(() -> UIProviders.register(Parts.HUD, Hud::build)));
        Turn.register(NeoForge.EVENT_BUS);
        // after ES has turned the view's frame with the body, which it does at the end of the same tick
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientTickEvent.Post.class, event -> {
            KitLook mine = mine();
            if (mine != null) {
                mine.eyes().afterTick();
            }
        });
    }

    public static Shown show(Actor actor) {
        return switch (actor) {
            case ArenaComponent arena -> new ArenaLook(arena);
            case KitComponent kit -> new KitLook(kit);
            case GeneralComponent general -> new GeneralLook(general);
            case FoeComponent foe -> new FoeLook(foe, foe.kind() == FoeKind.DRONE ? Puppet.TEAPOT : Puppet.VASE);
            default -> new GlowLook(actor);
        };
    }

    /** The player on this machine was hurt from {@code from}. */
    public static void hurt(KitComponent kit, Vector3d from, float damage) {
        if (kit.shown() instanceof KitLook look) {
            look.hurt(from, damage);
        }
    }

    /** Something happened in {@code arena}. */
    public static void cue(ArenaComponent arena, Cue cue, Vector3d from, Vector3d to, int who, float amount) {
        if (arena.shown() instanceof ArenaLook look) {
            look.show().play(cue, from, to, who, amount);
        }
        KitLook mine = mine();
        if (mine != null) {
            mine.notices().take(cue, who, amount);
        }
    }

    /** The kit of the player on this machine, null while they do not play. */
    @Nullable
    static KitLook mine() {
        Player player = Minecraft.getInstance().player;
        KitComponent kit = player == null ? null : ESEntityRuntime.find(player, KitComponent.class);
        return kit != null && kit.shown() instanceof KitLook look ? look : null;
    }
}
