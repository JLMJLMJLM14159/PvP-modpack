package com.forcedtemplateworld;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.nio.file.Path;

@Mod(ForcedTemplateWorld.MOD_ID)
public class ForcedTemplateWorld {
    public static final String MOD_ID = "forcedtemplateworld";
    public static final Logger LOGGER = LogUtils.getLogger();
    /** The one world template every new world is copied from. */
    public static final String TEMPLATE_FILE_NAME = "forcedtemplateworld.zip";

    public ForcedTemplateWorld() {}

    public static Path templatePath() {
        return FMLPaths.CONFIGDIR.get().resolve(TEMPLATE_FILE_NAME);
    }
}
