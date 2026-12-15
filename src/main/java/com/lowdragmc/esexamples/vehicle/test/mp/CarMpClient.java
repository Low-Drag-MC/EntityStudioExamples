package com.lowdragmc.esexamples.vehicle.test.mp;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.esexamples.vehicle.riding.DriverComponent;
import com.lowdragmc.esexamples.vehicle.riding.SeatEntryComponent;
import com.lowdragmc.esexamples.vehicle.riding.Seats;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * A client's reach into its own game for the car's multi-process scenarios: its player, the entities it holds, its
 * keys. Apart from the scenarios because a scenario class is loaded by the dedicated server too, and one that hands a
 * {@code LocalPlayer} to anything taking a {@code Player} has the verifier load the client class there.
 */
public final class CarMpClient {

    private CarMpClient() {}

    /** This client's own player. */
    @Nullable
    public static Player self(TestContext ctx) {
        return ctx.mc().player;
    }

    /** A player this client holds, by username; null when it holds none by that name. */
    @Nullable
    public static Player playerNamed(TestContext ctx, String username) {
        var level = ctx.mc().level;
        if (level == null) {
            return null;
        }
        for (var player : level.players()) {
            if (username.equals(player.getGameProfile().getName())) {
                return player;
            }
        }
        return null;
    }

    /** This client's copy of an entity, by the id the server gave it; null until it has one. */
    @Nullable
    public static Entity entity(TestContext ctx, @Nullable Integer id) {
        var level = ctx.mc().level;
        return id == null || level == null ? null : level.getEntity(id);
    }

    /** Holds these keys, and lets go of every other. */
    public static void hold(KeySpec... keys) {
        ClientKeys.clearOverrides();
        for (KeySpec key : keys) {
            ClientKeys.hold(key, 1f);
        }
    }

    /** Lets go of every key. */
    public static void release() {
        ClientKeys.clearOverrides();
    }

    /** The reads still waiting for their tick: a scenario that timed out first lets go of them ({@link #stopReading}). */
    private static final List<Consumer<ClientTickEvent.Post>> READING = new ArrayList<>();

    /**
     * Puts {@code read} under {@code key} once, at the end of the first client tick {@code when} holds. A step's check
     * runs at the end of a frame, and a slow frame runs several ticks, the server's answers handled among them: what
     * held for one tick between two of them is never seen there.
     */
    public static <T> void readOnFirstTick(
            TestContext ctx, Predicate<TestContext> when, Function<TestContext, T> read, String key) {
        Consumer<ClientTickEvent.Post> listener = new Consumer<>() {
            @Override
            public void accept(ClientTickEvent.Post event) {
                if (when.test(ctx)) {
                    ctx.put(key, read.apply(ctx));
                    NeoForge.EVENT_BUS.unregister(this);
                    READING.remove(this);
                }
            }
        };
        READING.add(listener);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ClientTickEvent.Post.class, listener);
    }

    /** Lets go of every read still waiting. */
    public static void stopReading() {
        READING.forEach(NeoForge.EVENT_BUS::unregister);
        READING.clear();
    }

    /** Shows the GUI, which a HUD is drawn with, or hides it again. */
    public static void showGui(TestContext ctx, boolean show) {
        ctx.mc().options.hideGui = !show;
    }

    /**
     * What a car door's prompt says on this client: null while it is down, or up for somebody else than this client's
     * own player's driver; "" while it is up and not drawn yet.
     */
    @Nullable
    public static String prompt(TestContext ctx, @Nullable Entity car, String door) {
        SeatEntryComponent entry = null;
        for (SeatEntryComponent each : car == null ? java.util.List.<SeatEntryComponent>of() : Seats.entriesOf(car)) {
            if (each.owner() != null && each.owner().name().equals(door)) {
                entry = each;
            }
        }
        Player me = self(ctx);
        DriverComponent driver = me == null ? null : ESEntityRuntime.find(me, DriverComponent.class);
        ESObject shown = entry == null ? null : entry.promptObject();
        if (shown == null || !shown.isActiveInTree() || driver == null || driver.promptingEntry() != entry) {
            return null;
        }
        WorldUIComponent ui = shown.getComponent(WorldUIComponent.class);
        ModularUI widget = ui == null ? null : ui.userWidget();
        return widget != null && widget.getElementById(SeatEntryComponent.PROMPT_TEXT) instanceof Label label
                ? label.getValue().getString()
                : "";
    }

    /** A translation key's words in this client's language. */
    public static String words(String key) {
        return Component.translatable(key).getString();
    }

    /** A label's text on a player's HUD, by its id; null when the HUD has no such label (or none at all). */
    @Nullable
    public static String reading(@Nullable HUDComponent hud, String id) {
        ModularUI ui = hud == null ? null : hud.userWidget();
        return ui != null && ui.getElementById(id) instanceof Label label ? label.getValue().getString() : null;
    }
}
