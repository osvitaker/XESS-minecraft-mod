/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.gui.GuiGraphicsExtractor
 *  net.minecraft.client.gui.components.Button
 *  net.minecraft.client.gui.components.Button$OnPress
 *  net.minecraft.client.gui.components.Tooltip
 *  net.minecraft.client.gui.components.events.GuiEventListener
 *  net.minecraft.network.chat.Component
 */
package com.sulkan.shaders.screen;

import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.screen.PackSettingsModel;
import com.sulkan.shaders.screen.ShaderScreenBase;
import com.sulkan.shaders.screen.ShadersScreen;
import java.lang.invoke.LambdaMetafactory;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

final class NativePackSettingsScreen
extends ShaderScreenBase {
    private final String packId;
    private PackSettingsModel model;
    private String status = "";
    private boolean advanced;
    private boolean error;
    private int page;
    private int pages;
    private int x;
    private int panelWidth;
    private int rows;
    private int columns;
    private final List<String> visible = new ArrayList<String>();

    NativePackSettingsScreen(ShadersScreen parent, String packId) {
        super(parent, (Component)Component.literal((String)"Shader settings"));
        this.packId = packId;
        try {
            this.model = new PackSettingsModel(NativePackRuntime.settings(packId));
        }
        catch (Exception failure) {
            this.status = "Could not load settings: " + failure.getMessage();
            this.error = true;
        }
    }

    protected void init() {
        this.clearWidgets();
        this.visible.clear();
        this.panelWidth = Math.min(720, this.width - 24);
        this.x = (this.width - this.panelWidth) / 2;
        this.columns = this.panelWidth >= 560 ? 2 : 1;
        this.rows = Math.max(1, (this.height - 156) / 36);
        List keys = this.model == null ? List.of() : this.model.keys(this.advanced);
        int count = this.rows * this.columns;
        this.pages = Math.max(1, (keys.size() + count - 1) / count);
        this.page = Math.min(this.page, this.pages - 1);
        this.tab("Basic", false, this.x);
        this.tab("Advanced", true, this.x + this.panelWidth / 2 + 3);
        int cell = (this.panelWidth - 12 * (this.columns - 1)) / this.columns;
        for (int i = this.page * count; i < Math.min(keys.size(), (this.page + 1) * count); ++i) {
            String key = (String)keys.get(i);
            this.visible.add(key);
            int local = i - this.page * count;
            int left = this.x + local % this.columns * (cell + 12);
            int top = 76 + local / this.columns * 36;
            String label = this.model.name(key) + ": " + this.model.value(key, this.advanced);
            Button button = Button.builder((Component)Component.literal((String)label), b -> {
                this.model.change(key, this.advanced);
                this.status = "";
                this.error = false;
                this.init();
            }).bounds(left, top, cell, 20).tooltip(Tooltip.create((Component)Component.literal((String)this.model.help(key)))).build();
            button.active = this.model.available(key);
            this.addRenderableWidget((GuiEventListener)button);
        }
        if (this.pages > 1) {
            ((Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)"Previous"), (Button.OnPress)(Button.OnPress)LambdaMetafactory.metafactory(null, null, null, (Lnet/minecraft/client/gui/components/Button;)V, lambda$init$1(net.minecraft.client.gui.components.Button ), (Lnet/minecraft/client/gui/components/Button;)V)((NativePackSettingsScreen)this)).bounds((int)this.x, (int)(this.height - 76), (int)80, (int)20).build())).active = this.page > 0;
            ((Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)"Next"), (Button.OnPress)(Button.OnPress)LambdaMetafactory.metafactory(null, null, null, (Lnet/minecraft/client/gui/components/Button;)V, lambda$init$2(net.minecraft.client.gui.components.Button ), (Lnet/minecraft/client/gui/components/Button;)V)((NativePackSettingsScreen)this)).bounds((int)(this.x + this.panelWidth - 80), (int)(this.height - 76), (int)80, (int)20).build())).active = this.page < this.pages - 1;
        }
        int third = (this.panelWidth - 12) / 3;
        ((Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)"Reset defaults"), (Button.OnPress)(Button.OnPress)LambdaMetafactory.metafactory(null, null, null, (Lnet/minecraft/client/gui/components/Button;)V, lambda$init$3(net.minecraft.client.gui.components.Button ), (Lnet/minecraft/client/gui/components/Button;)V)((NativePackSettingsScreen)this)).bounds((int)this.x, (int)(this.height - 30), (int)third, (int)20).tooltip((Tooltip)Tooltip.create((Component)Component.literal((String)"Reset all Basic and Advanced settings. Nothing is saved until Apply."))).build())).active = this.model != null;
        ((Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)"Apply"), (Button.OnPress)(Button.OnPress)LambdaMetafactory.metafactory(null, null, null, (Lnet/minecraft/client/gui/components/Button;)V, lambda$init$4(net.minecraft.client.gui.components.Button ), (Lnet/minecraft/client/gui/components/Button;)V)((NativePackSettingsScreen)this)).bounds((int)(this.x + third + 6), (int)(this.height - 30), (int)third, (int)20).build())).active = this.model != null && this.model.dirty();
        this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)(this.model != null && this.model.dirty() ? "Cancel" : "Done")), b -> this.onClose()).bounds(this.x + 2 * (third + 6), this.height - 30, third, 20).tooltip(Tooltip.create((Component)Component.literal((String)"Close without saving unapplied changes."))).build());
    }

    private void tab(String label, boolean target, int left) {
        ((Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)label), (Button.OnPress)(Button.OnPress)LambdaMetafactory.metafactory(null, null, null, (Lnet/minecraft/client/gui/components/Button;)V, lambda$tab$0(boolean net.minecraft.client.gui.components.Button ), (Lnet/minecraft/client/gui/components/Button;)V)((NativePackSettingsScreen)this, (boolean)target)).bounds((int)left, (int)46, (int)(this.panelWidth / 2 - 3), (int)20).build())).active = this.advanced != target;
    }

    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.fillPanel(graphics, this.x - 8, 8, this.panelWidth + 16, this.height - 12);
        graphics.text(this.font, this.title, this.x, 18, -591621);
        String subtitle = this.advanced ? "Fine-tune quality and appearance" : "Choose effect levels, from Off to Ultra. Defaults are Medium.";
        graphics.text(this.font, this.font.plainSubstrByWidth(subtitle, this.panelWidth), this.x, 32, -4734258);
        int cell = (this.panelWidth - 12 * (this.columns - 1)) / this.columns;
        for (int i = 0; i < this.visible.size(); ++i) {
            String key = this.visible.get(i);
            int left = this.x + i % this.columns * (cell + 12);
            int top = 76 + i / this.columns * 36;
            String detail = !this.model.available(key) ? "Enable enhanced water first" : (this.advanced ? this.model.group(key) : this.model.help(key).split("\\.")[0]);
            graphics.text(this.font, this.font.plainSubstrByWidth(detail, cell - 4), left + 2, top + 23, -7694426);
        }
        if (this.pages > 1) {
            graphics.text(this.font, (Component)Component.literal((String)(this.page + 1 + " / " + this.pages)), this.x + this.panelWidth / 2 - 12, this.height - 70, -4734258);
        }
        String message = this.status.isEmpty() ? (this.model != null && this.model.dirty() ? "Unsaved changes" : "Changes apply only when you press Apply.") : this.status;
        graphics.text(this.font, this.font.plainSubstrByWidth(message, this.panelWidth), this.x, this.height - 45, this.error ? -809306 : -4734258);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private /* synthetic */ void lambda$tab$0(boolean target, Button b) {
        this.advanced = target;
        this.page = 0;
        this.init();
    }

    private /* synthetic */ void lambda$init$4(Button b) {
        try {
            NativePackRuntime.applyOptions(this.packId, this.model.values);
            this.model.applied();
            this.status = "Settings saved.";
            this.error = false;
        }
        catch (Exception failure) {
            this.status = "Could not apply: " + failure.getMessage();
            this.error = true;
        }
        this.init();
    }

    private /* synthetic */ void lambda$init$3(Button b) {
        this.model.reset();
        this.status = "Defaults restored. Press Apply to save.";
        this.error = false;
        this.init();
    }

    private /* synthetic */ void lambda$init$2(Button b) {
        ++this.page;
        this.init();
    }

    private /* synthetic */ void lambda$init$1(Button b) {
        --this.page;
        this.init();
    }
}

