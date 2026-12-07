package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.outpost.AutoMaintainerMenu;
import com.trisolaris.network.MachineTogglePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class AutoMaintainerScreen extends AbstractContainerScreen<AutoMaintainerMenu> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/auto_maintainer.png");

    private Button toggleBtn;

    public AutoMaintainerScreen(AutoMaintainerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        this.toggleBtn = Button.builder(getToggleText(), btn ->
                PacketDistributor.sendToServer(new MachineTogglePayload(menu.getBlockPos(), MachineTogglePayload.TOGGLE_MAINTAINER_ENABLED)))
                .bounds(leftPos + 101, topPos + 56, 64, 16)
                .build();
        this.addRenderableWidget(toggleBtn);
    }

    private Component getToggleText() {
        return Component.translatable(menu.isEnabled()
                ? "gui.trisolaris_eras.auto_maintainer.enabled"
                : "gui.trisolaris_eras.auto_maintainer.disabled");
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = leftPos;
        int y = topPos;

        // Vertical FE bar inside (11, 25, 12, 50)
        int maxH = 50;
        int filled = Math.round(maxH * Math.min(1.0f, menu.getEnergy() / (float) menu.getMaxEnergy()));
        if (filled > 0) {
            g.fill(x + 11, y + 25 + (maxH - filled), x + 23, y + 75, 0xFF38BDF8);
        }

        String managedStr = Component.translatable("gui.trisolaris_eras.auto_maintainer.managed", menu.getManagedCount()).getString();
        if (font.width(managedStr) > 68) {
            managedStr = font.plainSubstrByWidth(managedStr, 64) + "..";
        }
        String powerStr = Component.translatable("gui.trisolaris_eras.auto_maintainer.power", menu.getPowerDraw()).getString();
        if (font.width(powerStr) > 68) {
            powerStr = font.plainSubstrByWidth(powerStr, 64) + "..";
        }
        String feStr = (menu.getEnergy() / 1000) + "k/" + (menu.getMaxEnergy() / 1000) + "k";
        g.drawString(font, feStr, x + 32, y + 66, 0xFF38BDF8, false);
        g.drawString(font, managedStr, x + 102, y + 29, 0xFFE2E8F0, false);
        g.drawString(font, powerStr, x + 102, y + 41, 0xFF94A3B8, false);
        toggleBtn.setMessage(getToggleText());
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
        if (mouseX >= leftPos + 10 && mouseX <= leftPos + 24 && mouseY >= topPos + 24 && mouseY <= topPos + 76) {
            g.renderTooltip(font, Component.literal(menu.getEnergy() + " / " + menu.getMaxEnergy() + " FE"), mouseX, mouseY);
        } else {
            this.renderTooltip(g, mouseX, mouseY);
        }
    }
}
