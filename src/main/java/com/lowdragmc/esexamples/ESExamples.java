package com.lowdragmc.esexamples;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(ESExamples.MOD_ID)
public final class ESExamples {

    public static final String MOD_ID = "es_examples";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ESExamples(IEventBus modBus, ModContainer container) {}
}
