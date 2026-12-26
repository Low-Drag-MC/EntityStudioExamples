package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.Hands;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Hull;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** What the hands of this client's player do this tick, for the boat here and for the server. */
final class Oars {

    private static int stroke;
    private static int keys;

    private Oars() {}

    /** Rows the boat one step on, as it is shown here. */
    static void row(SeaView view, BoatLook boat, Hull other) {
        Options options = Minecraft.getInstance().options;
        boolean free = Minecraft.getInstance().screen == null;
        boolean ahead = free && options.keyUp.isDown();
        boolean back = free && options.keyDown.isDown();
        boolean left = free && options.keyLeft.isDown();
        boolean right = free && options.keyRight.isDown();
        keys = (ahead ? Hands.AHEAD : 0) | (back ? Hands.BACK : 0)
                | (left ? Hands.LEFT : 0) | (right ? Hands.RIGHT : 0);
        stroke = boat.rower.step((ahead ? 1 : 0) - (back ? 1 : 0), (left ? 1 : 0) - (right ? 1 : 0), other);
        if (boat.rower.hull.dips()) {
            // heard at once by who rows; the others hear it with the news
            view.strokes(boat);
            Lessons.did(Lessons.Lesson.ROW);
        }
    }

    static void tell(SeaView view, Chart.Sailor me) {
        LocalPlayer player = Minecraft.getInstance().player;
        Angling mine = Angling.mine();
        int all = keys | (mine != null && mine.reels() ? Hands.REELS : 0)
                | (mine != null && mine.gives() ? Hands.GIVES : 0);
        PacketDistributor.sendToServer(new Hands(view.bottle().hostEntity().getId(), stroke, all,
                view.place().rulesYaw(player.getYRot()), (float) -Math.toRadians(player.getXRot())));
        stroke = 0;
        keys = 0;
    }
}
