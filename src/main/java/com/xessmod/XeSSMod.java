package com.xessmod;

import com.xessmod.config.XeSSConfig;
import net.fabricmc.api.ClientModInitializer;

public class XeSSMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        XeSSConfig config = XeSSConfig.load();
        System.out.println("XeSSMod starting up! Config Quality: " + config.quality.getDisplayName());
        
        XeSSNativesExtractor.extractAndLoad();
    }
}
