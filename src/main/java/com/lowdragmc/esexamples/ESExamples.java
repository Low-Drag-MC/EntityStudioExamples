package com.lowdragmc.esexamples;

import com.lowdragmc.esexamples.band.BandExample;
import com.lowdragmc.esexamples.chess.ChessExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.claw.ClawExample;
import com.lowdragmc.esexamples.colossus.ColossusExample;
import com.lowdragmc.esexamples.fishing.FishingExample;
import com.lowdragmc.esexamples.gravity.GravityExample;
import com.lowdragmc.esexamples.shop.ShopExample;
import com.lowdragmc.esexamples.tabletop.TabletopExample;
import com.lowdragmc.esexamples.vehicle.VehicleExample;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * The examples' mod. Each example is a package of its own here and a namespace of its own under {@code assets/}, and
 * shares nothing with another: this only starts each one.
 */
@Mod(ESExamples.MOD_ID)
public final class ESExamples {

    public static final String MOD_ID = "es_examples";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ESExamples(IEventBus modBus, ModContainer container) {
        VehicleExample.init(modBus);
        CinderfallExample.init(modBus);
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
