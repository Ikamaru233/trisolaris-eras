package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.client.ClientResearchState;
import com.trisolaris.data.OutpostFault;
import com.trisolaris.feature.outpost.OutpostMinerBlockEntity;
import com.trisolaris.feature.outpost.OutpostMinerMenu;
import com.trisolaris.network.OutpostActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class OutpostMinerScreen extends AbstractContainerScreen<OutpostMinerMenu> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/outpost_miner.png");

    private EditBox nameBox;
    private Button overclockBtn;
    private Boolean cachedOverclockAllowed = null;
    private Boolean cachedOverclocked = null;

    public OutpostMinerScreen(OutpostMinerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 186;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelY = 93;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;

        this.nameBox = new EditBox(this.font, x + 9, y + 24, 110, 12, Component.literal("Name"));
        this.nameBox.setMaxLength(28);
        this.nameBox.setBordered(false);
        this.nameBox.setValue(menu.getInitialName());
        this.addRenderableWidget(this.nameBox);

        this.addRenderableWidget(Button.builder(Component.translatable("gui.trisolaris_eras.outpost_miner.save"), btn -> {
            PacketDistributor.sendToServer(new OutpostActionPayload(menu.getBlockPos(), OutpostActionPayload.ACTION_RENAME, nameBox.getValue()));
        }).bounds(x + 125, y + 22, 44, 16).build());

        this.overclockBtn = Button.builder(getOverclockLabel(), btn -> {
            PacketDistributor.sendToServer(new OutpostActionPayload(menu.getBlockPos(), OutpostActionPayload.ACTION_TOGGLE_OVERCLOCK, ""));
        }).bounds(x + 8, y + 71, 66, 15)
                .tooltip(Tooltip.create(Component.translatable("gui.trisolaris_eras.outpost_miner.overclock_tip")))
                .build();
        this.addRenderableWidget(this.overclockBtn);
        this.cachedOverclockAllowed = null;
        this.cachedOverclocked = null;
        updateOverclockButtonState();
    }

    private boolean isOverclockAllowed() {
        boolean isCreative = this.minecraft != null && this.minecraft.player != null && this.minecraft.player.isCreative();
        return isCreative || menu.isOverclocked() || ClientResearchState.isUnlocked(OutpostMinerBlockEntity.RES_OUTPOST_TELEMETRY);
    }

    private void updateOverclockButtonState() {
        if (overclockBtn == null) return;
        boolean allowed = isOverclockAllowed();
        boolean overclocked = menu.isOverclocked();
        if (cachedOverclockAllowed != null && cachedOverclockAllowed == allowed
                && cachedOverclocked != null && cachedOverclocked == overclocked) {
            return;
        }
        cachedOverclockAllowed = allowed;
        cachedOverclocked = overclocked;
        overclockBtn.active = allowed;
        overclockBtn.setMessage(getOverclockLabel());
        overclockBtn.setTooltip(Tooltip.create(Component.translatable(allowed
                ? "gui.trisolaris_eras.outpost_miner.overclock_tip"
                : "gui.trisolaris_eras.outpost_miner.overclock_locked_tip")));
    }

    private Component getOverclockLabel() {
        return Component.translatable(menu.isOverclocked()
                ? "gui.trisolaris_eras.outpost_miner.overclock_on"
                : "gui.trisolaris_eras.outpost_miner.overclock_off");
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.nameBox != null && !this.nameBox.isMouseOver(mouseX, mouseY)) {
            this.nameBox.setFocused(false);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.nameBox.isFocused()) {
            if (keyCode == 256) { // ESC
                this.nameBox.setFocused(false);
                return true;
            }
            if (keyCode == 257 || keyCode == 335) { // ENTER or KP_ENTER
                PacketDistributor.sendToServer(new OutpostActionPayload(menu.getBlockPos(), OutpostActionPayload.ACTION_RENAME, nameBox.getValue()));
                this.nameBox.setFocused(false);
                return true;
            }
            // Consume key events (including inventory key 'E') while typing in the station name EditBox
            return this.nameBox.keyPressed(keyCode, scanCode, modifiers) || this.nameBox.canConsumeInput();
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        int x = leftPos;
        int y = topPos;

        // Status indicator LED & text strictly inside (7, 42, 68, 46) so it never collides with +50% or 3x3 slots
        OutpostFault fault = menu.getFault();
        g.fill(x + 11, y + 46, x + 17, y + 52, fault.color());
        String statusText = fault.displayName().getString();
        if (font.width(statusText) > 53) {
            int dotsW = font.width("..");
            statusText = font.plainSubstrByWidth(statusText, Math.max(0, 53 - dotsW)) + "..";
        }
        g.drawString(font, statusText, x + 20, y + 46, fault.color(), false);

        // Progress bar
        int barX = x + 11;
        int barY = y + 59;
        int barW = 60;
        g.fill(barX, barY, barX + barW, barY + 6, 0xFF0A0D12);
        int fill = Math.round(barW * Math.min(1.0f, menu.getProgress() / (float) menu.getMaxProgress()));
        if (fill > 0) {
            g.fill(barX, barY, barX + fill, barY + 6, menu.isOverclocked() ? 0xFFF59E0B : 0xFF38BDF8);
        }
        if (menu.hasBaseBonus()) {
            g.drawString(font, "+50%", x + 80, y + 44, 0xFF4ADE80, false);
        }

        updateOverclockButtonState();
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int tier = (minecraft != null && minecraft.level != null)
                ? com.trisolaris.block.TieredMachineBlock.getTier(minecraft.level.getBlockState(menu.getBlockPos()))
                : 1;
        int col = tier >= 3 ? 0xFFC084FC : (tier == 2 ? 0xFFF59E0B : 0xFFE2E8F0);
        String badge = "[Mk." + tier + "]";
        int badgeW = font.width(badge);
        int badgeX = imageWidth - 8 - badgeW;
        int maxTitleW = Math.max(40, badgeX - titleLabelX - 4);
        String t = title.getString();
        if (font.width(t) > maxTitleW) {
            t = font.plainSubstrByWidth(t, Math.max(0, maxTitleW - font.width(".."))) + "..";
        }
        g.drawString(font, t, titleLabelX, titleLabelY, 0xFFE2E8F0, false);
        g.drawString(font, badge, badgeX, titleLabelY, col, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        // Hovering the compact status box shows the full untruncated fault description
        if (mouseX >= leftPos + 7 && mouseX <= leftPos + 75 && mouseY >= topPos + 42 && mouseY <= topPos + 57) {
            g.renderTooltip(font, menu.getFault().displayName(), mouseX, mouseY);
        } else {
            this.renderTooltip(g, mouseX, mouseY);
        }
    }
}
