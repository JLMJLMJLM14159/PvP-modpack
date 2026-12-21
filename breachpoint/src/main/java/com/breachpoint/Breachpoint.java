package com.breachpoint;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(Breachpoint.MOD_ID)
public class Breachpoint {
    public static final String MOD_ID = "breachpoint";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Breachpoint(IEventBus modBus, ModContainer container) {
    }
}
