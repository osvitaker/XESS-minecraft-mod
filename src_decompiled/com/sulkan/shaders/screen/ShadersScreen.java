/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.Blaze3D
 *  net.minecraft.client.gui.GuiGraphicsExtractor
 *  net.minecraft.client.gui.components.AbstractSelectionList$Entry
 *  net.minecraft.client.gui.components.Button
 *  net.minecraft.client.gui.components.ObjectSelectionList
 *  net.minecraft.client.gui.components.ObjectSelectionList$Entry
 *  net.minecraft.client.gui.components.events.GuiEventListener
 *  net.minecraft.client.gui.screens.Screen
 *  net.minecraft.client.input.MouseButtonEvent
 *  net.minecraft.network.chat.CommonComponents
 *  net.minecraft.network.chat.Component
 *  net.minecraft.network.chat.FormattedText
 *  net.minecraft.network.chat.MutableComponent
 */
package com.sulkan.shaders.screen;

import com.mojang.blaze3d.Blaze3D;
import com.sulkan.shaders.config.ShaderConfig;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.pack.ShaderPackScanner;
import com.sulkan.shaders.runtime.BackendStatus;
import com.sulkan.shaders.runtime.ShaderRuntime;
import com.sulkan.shaders.screen.NativePackSettingsScreen;
import com.sulkan.shaders.screen.ShaderScreenBase;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;

public final class ShadersScreen
extends ShaderScreenBase {
    private static final String BUILTIN_PACK_NAME = "Sulkan Realistic";
    private static final Component BUILTIN_PACK_DESCRIPTION = Component.literal((String)"Default Vulkan shader. Clouds, reflections, atmospheric lighting and player shadows.");
    private static final Component TITLE = Component.literal((String)"Shaders");
    private static final Component SUBTITLE = Component.translatable((String)"sulkan.shaders.compatibility");
    private static final Component COMPACT_SUBTITLE = Component.translatable((String)"sulkan.shaders.compatibility_short");
    private static final int MAX_CONTENT_WIDTH = 980;
    private static final int PANEL_GAP = 14;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 8;
    private PackList packList;
    private Button toggleButton;
    private Button reloadButton;
    private Button settingsButton;
    private Button openFolderButton;
    private Button refreshButton;
    private Button doneButton;
    private boolean shadersEnabled;
    private String selectedPackId;
    private boolean busy;
    private boolean statusError;
    private Component status = Component.empty();
    private List<ShaderPackScanner.AvailableShaderPack> packs = List.of();
    private List<ShaderPackScanner.UnsupportedShaderPack> unsupportedPacks = List.of();

    public ShadersScreen(Screen lastScreen) {
        super(lastScreen, TITLE);
        this.refreshState();
        this.resetStatus();
    }

    protected void init() {
        this.clearWidgets();
        this.refreshState();
        this.packList = (PackList)this.addRenderableWidget((GuiEventListener)new PackList(this));
        this.toggleButton = (Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)this.toggleLabel(), button -> this.toggleShaders()).build());
        this.reloadButton = (Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)"Reload shaders"), button -> this.applySelection(true, (Component)Component.literal((String)("Reloading " + this.packLabelText(this.selectedPackId) + "...")))).build());
        this.settingsButton = (Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)"Settings"), button -> this.minecraft.setScreenAndShow((Screen)new NativePackSettingsScreen(this, this.selectedPackId))).build());
        this.openFolderButton = (Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)"Open folder"), button -> this.openShaderFolder()).build());
        this.refreshButton = (Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)Component.literal((String)"Refresh"), button -> this.refreshFolder()).build());
        this.doneButton = (Button)this.addRenderableWidget((GuiEventListener)Button.builder((Component)CommonComponents.GUI_DONE, button -> this.onClose()).build());
        this.refreshPackEntries();
        this.repositionElements();
        this.updateInteractivity();
        this.setInitialFocus((GuiEventListener)this.packList);
    }

    public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick) {
        Layout layout = this.layout();
        this.fillPanel(guiGraphicsExtractor, layout.listX, layout.listY, layout.listWidth, layout.listHeight);
        if (!layout.compact) {
            this.fillPanel(guiGraphicsExtractor, layout.sideX, layout.sideY, layout.sideWidth, layout.sideHeight);
        }
        guiGraphicsExtractor.text(this.font, TITLE, layout.listX + 16, layout.listY + 14, -591621, true);
        guiGraphicsExtractor.textWithWordWrap(this.font, (FormattedText)(layout.compact ? COMPACT_SUBTITLE : SUBTITLE), layout.listX + 16, layout.listY + 30, layout.listWidth - 32, -4734258);
        if (!layout.compact) {
            int sideInnerX = layout.sideX + 14;
            guiGraphicsExtractor.text(this.font, (Component)Component.literal((String)"Actions"), sideInnerX, layout.sideY + 14, -591621, true);
            boolean nativePack = NativePackRuntime.selected(ShaderRuntime.config());
            guiGraphicsExtractor.text(this.font, (Component)Component.literal((String)(this.shadersEnabled ? "Shaders are on" : "Shaders are off")), sideInnerX, layout.sideY + 36, -4734258);
            guiGraphicsExtractor.text(this.font, (Component)Component.literal((String)(nativePack ? "Pack controls available" : "Built-in effects")), sideInnerX, layout.sideY + 50, -4734258);
            guiGraphicsExtractor.text(this.font, (Component)Component.literal((String)"Settings: Basic / Advanced"), sideInnerX, layout.sideY + 66, -7694426);
        }
        int statusColor = this.statusError ? -809306 : -5839967;
        int statusY = layout.compact ? this.compactStatusY(layout) : layout.listY + layout.listHeight - 34;
        guiGraphicsExtractor.textWithWordWrap(this.font, (FormattedText)this.status, layout.listX + 16, statusY, layout.listWidth - 32, statusColor);
        if (!layout.compact && !this.unsupportedPacks.isEmpty()) {
            guiGraphicsExtractor.text(this.font, (Component)Component.literal((String)("Unsupported entries ignored: " + this.unsupportedPacks.size())), layout.listX + 16, layout.listY + layout.listHeight - 48, -809306);
        }
        super.extractRenderState(guiGraphicsExtractor, mouseX, mouseY, partialTick);
    }

    void refreshFromSettings(Component message, boolean error) {
        this.refreshState();
        this.status = message;
        this.statusError = error;
        if (this.packList != null) {
            this.refreshPackEntries();
            this.repositionElements();
            this.updateInteractivity();
        }
    }

    protected void repositionElements() {
        if (this.packList == null) {
            return;
        }
        Layout layout = this.layout();
        this.updateButtonLabels(layout.compact);
        if (layout.compact) {
            this.repositionCompact(layout);
            return;
        }
        int listTop = layout.listY + 58;
        int listBottom = layout.listY + layout.listHeight - 56;
        this.packList.updateSizeAndPosition(layout.listWidth - 24, Math.max(24, listBottom - listTop), layout.listX + 12, listTop);
        int buttonX = layout.sideX + 14;
        int buttonWidth = layout.sideWidth - 28;
        int y = layout.sideY + 92;
        this.toggleButton.setRectangle(buttonWidth, 20, buttonX, y);
        this.reloadButton.setRectangle(buttonWidth, 20, buttonX, y += 28);
        this.settingsButton.setRectangle(buttonWidth, 20, buttonX, y += 28);
        int halfWidth = (buttonWidth - 8) / 2;
        this.openFolderButton.setRectangle(halfWidth, 20, buttonX, y += 28);
        this.refreshButton.setRectangle(halfWidth, 20, buttonX + halfWidth + 8, y);
        this.doneButton.setRectangle(buttonWidth, 20, buttonX, layout.sideY + layout.sideHeight - 30);
    }

    private void repositionCompact(Layout layout) {
        int innerX = layout.listX + 12;
        int innerWidth = Math.max(1, layout.listWidth - 24);
        int columns = innerWidth >= 300 ? 3 : 2;
        int rows = (6 + columns - 1) / columns;
        int gap = 5;
        int actionsHeight = rows * 20 + (rows - 1) * gap;
        int actionsY = layout.listY + layout.listHeight - 10 - actionsHeight;
        int statusY = actionsY - 18;
        int listTop = layout.listY + 48;
        int listBottom = statusY - 4;
        this.packList.updateSizeAndPosition(innerWidth, Math.max(24, listBottom - listTop), innerX, listTop);
        Button[] buttons = new Button[]{this.toggleButton, this.reloadButton, this.settingsButton, this.openFolderButton, this.refreshButton, this.doneButton};
        int buttonWidth = Math.max(1, (innerWidth - (columns - 1) * gap) / columns);
        for (int i = 0; i < buttons.length; ++i) {
            int column = i % columns;
            int row = i / columns;
            buttons[i].setRectangle(buttonWidth, 20, innerX + column * (buttonWidth + gap), actionsY + row * (20 + gap));
        }
    }

    private int compactStatusY(Layout layout) {
        int innerWidth = Math.max(1, layout.listWidth - 24);
        int columns = innerWidth >= 300 ? 3 : 2;
        int rows = (6 + columns - 1) / columns;
        int actionsHeight = rows * 20 + (rows - 1) * 5;
        return layout.listY + layout.listHeight - 10 - actionsHeight - 18;
    }

    private Layout layout() {
        boolean compact;
        int margin = this.width < 520 || this.height < 320 ? 6 : 18;
        int contentWidth = Math.max(1, Math.min(this.width - margin * 2, 980));
        int contentHeight = Math.max(1, this.height - margin * 2);
        int contentX = (this.width - contentWidth) / 2;
        int contentY = margin;
        boolean bl = compact = contentWidth < 760 || contentHeight < 260;
        if (compact) {
            return new Layout(contentX, contentY, contentWidth, contentHeight, contentX, contentY, contentWidth, contentHeight, true);
        }
        int sideWidth = Math.min(260, Math.max(220, contentWidth / 3));
        int listWidth = contentWidth - sideWidth - 14;
        return new Layout(contentX, contentY, listWidth, contentHeight, contentX + listWidth + 14, contentY, sideWidth, contentHeight, false);
    }

    private void refreshState() {
        ShaderRuntime.reloadPacks();
        ShaderPackScanner.ScanResult scan = ShaderPackScanner.scan();
        this.packs = scan.supportedPacks();
        this.unsupportedPacks = scan.unsupportedPacks();
        ShaderConfig config = ShaderRuntime.config();
        this.shadersEnabled = config.enabled();
        this.selectedPackId = config.selectedPackId();
        if (!ShaderPackScanner.isKnownPackId(this.selectedPackId, this.packs)) {
            this.selectedPackId = "__builtin__";
        }
    }

    private void refreshPackEntries() {
        ArrayList<PackEntry> entries = new ArrayList<PackEntry>();
        PackEntry selectedEntry = null;
        PackEntry builtinEntry = new PackEntry(this, "__builtin__", (Component)Component.literal((String)BUILTIN_PACK_NAME), BUILTIN_PACK_DESCRIPTION);
        entries.add(builtinEntry);
        if (Objects.equals(this.selectedPackId, "__builtin__")) {
            selectedEntry = builtinEntry;
        }
        for (ShaderPackScanner.AvailableShaderPack pack : this.packs) {
            PackEntry entry = new PackEntry(this, pack.id(), (Component)Component.literal((String)pack.displayName()), (Component)Component.literal((String)"External shader pack"));
            entries.add(entry);
            if (!Objects.equals(this.selectedPackId, pack.id())) continue;
            selectedEntry = entry;
        }
        this.packList.replaceEntries(entries);
        if (selectedEntry != null) {
            this.packList.setSelected((AbstractSelectionList.Entry)selectedEntry);
        }
    }

    private void selectPack(String packId) {
        if (this.busy || Objects.equals(this.selectedPackId, packId)) {
            return;
        }
        this.selectedPackId = packId;
        this.applySelection(false, (Component)Component.literal((String)("Applying " + this.packLabelText(packId) + "...")));
    }

    private void toggleShaders() {
        this.shadersEnabled = !this.shadersEnabled;
        this.updateButtonLabels(this.layout().compact);
        this.applySelection(false, (Component)Component.literal((String)(this.shadersEnabled ? "Enabling shaders..." : "Disabling shaders...")));
    }

    private void applySelection(boolean forceReload, Component pendingStatus) {
        if (this.minecraft == null || this.busy) {
            return;
        }
        this.busy = true;
        this.statusError = false;
        this.status = pendingStatus;
        this.updateInteractivity();
        ShaderConfig nextConfig = ShaderRuntime.config().withSelection(this.shadersEnabled, this.selectedPackId);
        ShaderRuntime.applyConfig(this.minecraft, nextConfig, forceReload).whenComplete((ignored, throwable) -> this.minecraft.execute(() -> {
            this.busy = false;
            this.refreshState();
            this.refreshPackEntries();
            this.updateInteractivity();
            if (throwable != null) {
                this.statusError = true;
                this.status = Component.literal((String)("Reload failed while applying " + this.packLabelText(this.selectedPackId) + ". Check the log for shader errors."));
                return;
            }
            this.statusError = false;
            this.status = forceReload ? Component.literal((String)("Reloaded " + this.packLabelText(this.selectedPackId) + ".")) : Component.literal((String)("Applied " + (this.shadersEnabled ? this.packLabelText(this.selectedPackId) : "Off") + "."));
        }));
    }

    private void openShaderFolder() {
        Blaze3D.openPath((Path)ShaderPackScanner.shaderPackDirectory());
        this.statusError = false;
        this.status = Component.literal((String)"Opened the shader folder.");
    }

    private void refreshFolder() {
        this.refreshState();
        this.refreshPackEntries();
        this.statusError = false;
        this.status = this.unsupportedPacks.isEmpty() ? Component.literal((String)"Shader folder refreshed.") : Component.literal((String)("Shader folder refreshed. " + this.unsupportedPacks.size() + " unsupported entries were ignored."));
    }

    private void updateInteractivity() {
        boolean active;
        this.packList.active = active = !this.busy && BackendStatus.vulkanActive();
        this.toggleButton.active = active;
        this.reloadButton.active = active;
        this.settingsButton.active = active;
        this.refreshButton.active = active;
        this.openFolderButton.active = true;
        this.doneButton.active = true;
        this.updateButtonLabels(this.layout().compact);
    }

    private void resetStatus() {
        if (NativePackRuntime.failure() != null) {
            this.statusError = true;
            this.status = Component.literal((String)NativePackRuntime.failure());
            return;
        }
        if (!BackendStatus.vulkanActive()) {
            this.statusError = true;
            this.status = Component.translatable((String)"sulkan.backend.inactive_short");
            return;
        }
        this.statusError = false;
        this.status = this.shadersEnabled ? Component.literal((String)("Ready. Live pack: " + this.packLabelText(this.selectedPackId))) : Component.literal((String)"Shaders are off. Select a pack now and enable when ready.");
    }

    private Component toggleLabel() {
        return Component.literal((String)(this.shadersEnabled ? "Disable shaders" : "Enable shaders"));
    }

    private void updateButtonLabels(boolean compact) {
        this.toggleButton.setMessage((Component)(compact ? Component.literal((String)(this.shadersEnabled ? "Disable" : "Enable")) : this.toggleLabel()));
        this.reloadButton.setMessage((Component)Component.literal((String)(compact ? "Reload" : "Reload shaders")));
        this.openFolderButton.setMessage((Component)Component.literal((String)(compact ? "Folder" : "Open folder")));
    }

    private String packLabelText(String packId) {
        if ("__builtin__".equals(packId)) {
            return BUILTIN_PACK_NAME;
        }
        return packId.endsWith(".zip") ? packId.substring(0, packId.length() - 4) : packId;
    }

    private final class PackList
    extends ObjectSelectionList<PackEntry> {
        private PackList(ShadersScreen shadersScreen) {
            Objects.requireNonNull(shadersScreen);
            super(shadersScreen.minecraft, 0, 0, 0, 42);
        }

        public int getRowWidth() {
            return this.width - 12;
        }

        protected int scrollBarX() {
            return this.getX() + this.width - 6;
        }

        protected boolean entriesCanBeSelected() {
            return true;
        }

        protected void extractListBackground(GuiGraphicsExtractor guiGraphicsExtractor) {
        }

        protected void extractListSeparators(GuiGraphicsExtractor guiGraphicsExtractor) {
        }
    }

    private record Layout(int listX, int listY, int listWidth, int listHeight, int sideX, int sideY, int sideWidth, int sideHeight, boolean compact) {
    }

    private final class PackEntry
    extends ObjectSelectionList.Entry<PackEntry> {
        private final String packId;
        private final Component name;
        private final Component type;
        final /* synthetic */ ShadersScreen this$0;

        private PackEntry(ShadersScreen shadersScreen, String packId, Component name, Component type) {
            ShadersScreen shadersScreen2 = shadersScreen;
            Objects.requireNonNull(shadersScreen2);
            this.this$0 = shadersScreen2;
            this.packId = packId;
            this.name = name;
            this.type = type;
        }

        public Component getNarration() {
            return Component.literal((String)(this.name.getString() + ", " + this.type.getString()));
        }

        public void extractContent(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, boolean hovered, float partialTick) {
            int backgroundColor;
            boolean live;
            boolean selected = Objects.equals(this.packId, this.this$0.selectedPackId);
            boolean bl = live = ShaderRuntime.shadersEnabled() && NativePackRuntime.failure() == null && Objects.equals(this.packId, ShaderRuntime.config().selectedPackId());
            int n = selected ? -266063036 : (backgroundColor = hovered ? -870701775 : -1609294811);
            int borderColor = selected ? -5010871 : (hovered ? -10189404 : -12957092);
            guiGraphicsExtractor.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), backgroundColor);
            guiGraphicsExtractor.outline(this.getX(), this.getY(), this.getWidth(), this.getHeight(), borderColor);
            guiGraphicsExtractor.text(this.this$0.font, this.name, this.getContentX() + 10, this.getContentY() + 7, -591621, true);
            guiGraphicsExtractor.text(this.this$0.font, this.type, this.getContentX() + 10, this.getContentY() + 22, -4734258);
            if (live || selected) {
                MutableComponent badge = Component.literal((String)(live ? "LIVE" : "SELECTED"));
                int badgeWidth = this.this$0.font.width((FormattedText)badge) + 12;
                int badgeX = this.getContentRight() - badgeWidth - 8;
                guiGraphicsExtractor.fill(badgeX, this.getContentY() + 8, badgeX + badgeWidth, this.getContentY() + 22, live ? -870894301 : -870305727);
                guiGraphicsExtractor.text(this.this$0.font, (Component)badge, badgeX + 6, this.getContentY() + 11, live ? -5839967 : -591621);
            }
        }

        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() != 0 || this.this$0.busy) {
                return false;
            }
            this.this$0.packList.setSelected((AbstractSelectionList.Entry)this);
            this.this$0.selectPack(this.packId);
            return true;
        }
    }
}

