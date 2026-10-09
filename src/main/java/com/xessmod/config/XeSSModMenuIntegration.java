package com.xessmod.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

public class XeSSModMenuIntegration implements ModMenuApi {
    
    public static net.minecraft.client.gui.screens.Screen getConfigScreen(net.minecraft.client.gui.screens.Screen parent) {
        XeSSConfig config = XeSSConfig.load();
        
        ConfigBuilder builder = ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Component.literal("Configuracion de Intel XeSS"));
            
        ConfigCategory general = builder.getOrCreateCategory(Component.literal("General"));
        ConfigEntryBuilder entryBuilder = builder.entryBuilder();
        
        general.addEntry(entryBuilder.startBooleanToggle(Component.literal("Activar XeSS"), config.enabled)
            .setDefaultValue(true)
            .setTooltip(Component.literal("Activa o desactiva el renderizado por IA de Intel."))
            .setSaveConsumer(newValue -> config.enabled = newValue)
            .build());
            
        general.addEntry(entryBuilder.startEnumSelector(Component.literal("Modo de Calidad"), XeSSQuality.class, config.quality)
            .setDefaultValue(XeSSQuality.NATIVE_AA)
            .setTooltip(Component.literal("NATIVE_AA: sin rescalar. PERFORMANCE: mas FPS."))
            .setSaveConsumer(newValue -> config.quality = newValue)
            .build());
            
        general.addEntry(entryBuilder.startFloatField(Component.literal("Nitidez (Sharpness)"), config.sharpness)
            .setDefaultValue(0.5f)
            .setMin(0.0f)
            .setMax(1.0f)
            .setSaveConsumer(newValue -> config.sharpness = newValue)
            .build());
            
        builder.setSavingRunnable(config::save);
        
        return builder.build();
    }

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return XeSSModMenuIntegration::getConfigScreen;
    }
}
