package com.lowdragmc.esexamples.ai_playground;

import com.lowdragmc.esexamples.ai_playground.band.BandExample;
import com.lowdragmc.esexamples.ai_playground.chess.ChessExample;
import com.lowdragmc.esexamples.ai_playground.claw.ClawExample;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import net.neoforged.bus.api.IEventBus;

/** The games an AI made by itself. They share nothing with one another either: this only starts each one. */
public final class AiPlayground {

    private AiPlayground() {}

    public static void init(IEventBus modBus) {
        ChessExample.init(modBus);
        ShopExample.init(modBus);
        BandExample.init(modBus);
        GravityExample.init(modBus);
        ColossusExample.init(modBus);
        TabletopExample.init(modBus);
        ClawExample.init(modBus);
        FishingExample.init(modBus);
    }
}
