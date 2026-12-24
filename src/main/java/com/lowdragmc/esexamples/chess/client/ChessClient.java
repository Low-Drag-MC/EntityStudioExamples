package com.lowdragmc.esexamples.chess.client;

import com.lowdragmc.entitystudio.client.prefab.ComponentIcons;
import com.lowdragmc.esexamples.chess.ChessCourt;
import com.lowdragmc.esexamples.chess.ChessExample;
import com.lowdragmc.esexamples.chess.ChessTableComponent;
import com.lowdragmc.esexamples.chess.rules.Side;
import com.lowdragmc.esexamples.chess.rules.Square;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Chess for who stands at the board: what the crosshair is on is played with the using key, and the same key opens the
 * view from above for who does not play yet, or sneaks.
 */
public final class ChessClient {

    /** How far a player points from where they stand: over the whole board from its edge. */
    private static final double POINTS = 24;
    /** What one is told while looking at a board, again after so many ticks: the line over the hotbar fades. */
    private static final int AGAIN = 30;

    private ChessClient() {}

    public static void init(IEventBus modBus) {
        ChessTableComponent.views = Stage::new;
        // after common setup, which registered the type the icon is for
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> ComponentIcons.register(
                ChessExample.table(), SpriteTexture.of(ChessExample.NS + ":textures/gui/knight_ivory.png"))));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, ChessClient::onUse);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> onTick());
        // seen from above one is among those whose names are written over them
        NeoForge.EVENT_BUS.addListener(RenderNameTagEvent.class, event -> {
            if (TableScreen.isOpen() && event.getEntity() == Minecraft.getInstance().player) {
                event.setCanRender(TriState.FALSE);
            }
        });
    }

    /** A board under the crosshair, and what of it. */
    private record Aim(Stage stage, @Nullable Square square) {}

    @Nullable
    private static Aim aim() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null || player.isSpectator()) {
            return null;
        }
        Vec3 eye = player.getEyePosition(1f);
        Vec3 to = eye.add(player.getViewVector(1f).scale(POINTS));
        double free = mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK
                ? Double.MAX_VALUE
                : mc.hitResult.getLocation().distanceTo(eye);
        for (Stage stage : Stage.ALL) {
            Vector3f from = stage.place().local(eye);
            if (from.length() > POINTS + ChessCourt.RADIUS) {
                continue;
            }
            Square square = stage.hand().pointed(eye, to);
            if (square != null) {
                Vector3f middle = ChessCourt.middle(square);
                // a wall of blocks may stand between
                if (from.distance(middle) - ChessCourt.SQUARE < free) {
                    return new Aim(stage, square);
                }
            } else if (looksAtCourt(from, stage.place().local(to).sub(from))) {
                return new Aim(stage, null);
            }
        }
        return null;
    }

    /** Whether a look falls on the rim or the stair round the squares. */
    private static boolean looksAtCourt(Vector3f from, Vector3f way) {
        float t = (ChessCourt.STEP - from.y) / way.y;
        return t > 0 && t < 1 && Math.abs(from.x + way.x * t) < ChessCourt.STAIR && Math.abs(from.z + way.z * t) < ChessCourt.STAIR;
    }

    private static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) {
            return;
        }
        Aim aim = aim();
        if (aim == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(event.getHand() == InteractionHand.MAIN_HAND);
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        ChessTableComponent table = aim.stage.table();
        if (player.isShiftKeyDown() || table.sideOf(player) == null || !table.isPlaying()) {
            TableScreen.open(aim.stage);
        } else {
            aim.stage.hand().click(aim.square);
            if (aim.stage.hand().promotes()) {
                // what the pawn becomes is asked there
                TableScreen.open(aim.stage);
            }
        }
    }

    private static void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || TableScreen.isOpen() || Stage.ALL.isEmpty()) {
            return;
        }
        Aim aim = aim();
        for (Stage stage : Stage.ALL) {
            stage.hand().point(aim != null && aim.stage == stage ? aim.square : null);
        }
        if (aim != null && mc.player.tickCount % AGAIN == 0) {
            mc.player.displayClientMessage(says(aim.stage.table(), mc.player), true);
        }
    }

    private static Component says(ChessTableComponent table, LocalPlayer player) {
        Side side = table.sideOf(player);
        String key = side == null || !table.isPlaying() ? "sit_down" : table.mayMove(player) ? "play" : "wait";
        return Component.translatable(
                ChessExample.NS + ".walk." + key,
                Component.keybind("key.use"),
                Component.keybind("key.sneak"));
    }
}
