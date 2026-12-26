package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What this client's player has before their eyes and in their hands at this moment: for who measures, and for who plays by itself. */
public final class Sight {

    private Sight() {}

    /** Whether there is a rod in one's hands. */
    public static boolean fishes() {
        return Angling.mine() != null && SeaView.mine() != null && SeaView.mine().me() != null;
    }

    public static Tackle.State line() {
        return Angling.mine().tackle().state;
    }

    public static Vector3f cork() {
        return new Vector3f(Angling.mine().tackle().cork);
    }

    /** How deep the lure is to hang. */
    public static float depth() {
        return Angling.mine().depth();
    }

    /** How hard one would throw now, below 0 while one does not swing. */
    public static float power() {
        return Angling.mine().power();
    }

    public static Vector3f tip() {
        return new Vector3f(view().tip(me().who()));
    }

    /** Ticks since the cork went under, while it is under; else −1. */
    public static double bitten() {
        double since = view().sinceBite(me().who(), show());
        return since >= 0 && since < view().holds(me().who()) ? since : -1;
    }

    /** What the interface says about one's line, or null. */
    @Nullable
    public static Report.Line said() {
        return view().line(me().who(), show());
    }

    /** Where the one is that one has on, or null. */
    @Nullable
    public static Vector3f fish() {
        Report.Line line = said();
        if (line == null || line.fish() < 0) {
            return null;
        }
        if (line.fish() == Report.OLD) {
            return new Vector3f(view().old.at);
        }
        FishLook fish = view().fish(line.fish());
        return fish == null ? null : new Vector3f(fish.at);
    }

    /** Where that boat is drawn. */
    public static Vector3f boat(int number) {
        return SeaView.any().boats[number].at(1f);
    }

    @Nullable
    public static OldOne.Phase old() {
        Report.Old old = view().old.now();
        return old == null ? null : old.phase();
    }

    public static int oldSince() {
        Report.Old old = view().old.now();
        return old == null ? 0 : old.since();
    }

    public static Vector3f oldAt() {
        return new Vector3f(view().old.at);
    }

    /** What the using key would do now, by its name. */
    public static String offer() {
        return Angling.mine().offer(view(), me()).name();
    }

    /** Whether a fish just landed is still before one's eyes. */
    public static boolean admires() {
        return view().notices.card() != null;
    }

    private static SeaView view() {
        return SeaView.mine();
    }

    private static Chart.Sailor me() {
        return view().me();
    }

    private static double show() {
        return view().show(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }
}
