package com.lowdragmc.esexamples.test.mp;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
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

    /** Shows the GUI, which a HUD is drawn with, or hides it again. */
    public static void showGui(TestContext ctx, boolean show) {
        ctx.mc().options.hideGui = !show;
    }

    /** A label's text on a player's HUD, by its id; null when the HUD has no such label (or none at all). */
    @Nullable
    public static String reading(@Nullable HUDComponent hud, String id) {
        ModularUI ui = hud == null ? null : hud.userWidget();
        return ui != null && ui.getElementById(id) instanceof Label label ? label.getValue().getString() : null;
    }
}
