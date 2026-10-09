/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.gui.components.Button
 *  net.minecraft.client.gui.layouts.GridLayout
 *  net.minecraft.client.gui.layouts.LayoutElement
 *  net.minecraft.client.gui.screens.Screen
 *  net.minecraft.client.gui.screens.options.OptionsScreen
 *  net.minecraft.network.chat.Component
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.ModifyArg
 */
package com.sulkan.shaders.mixin;

import com.sulkan.shaders.screen.ShadersScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value={OptionsScreen.class})
public abstract class OptionsScreenMixin
extends Screen {
    protected OptionsScreenMixin(Component title) {
        super(title);
    }

    @ModifyArg(method={"init"}, at={@At(value="INVOKE", target="Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;addToContents(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;")}, index=0)
    private LayoutElement sulkan$addShadersButton(LayoutElement contents) {
        if (contents instanceof GridLayout) {
            GridLayout grid = (GridLayout)contents;
            grid.addChild((LayoutElement)Button.builder((Component)Component.literal((String)"Shaders"), button -> this.minecraft.setScreenAndShow((Screen)new ShadersScreen((Screen)((OptionsScreen)this)))).width(310).build(), 5, 0, 1, 2);
        }
        return contents;
    }
}

