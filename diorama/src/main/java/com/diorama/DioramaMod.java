package com.diorama;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(DioramaMod.MOD_ID)
public final class DioramaMod {
    public static final String MOD_ID = "diorama";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DioramaMod(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Initialized Diorama 3D tutorial library");
    }
}
