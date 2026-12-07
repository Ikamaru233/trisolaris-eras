package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.compute.ElectronicSupercomputerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class ElectronicSupercomputerScreen extends AbstractContainerScreen<ElectronicSupercomputerMenu> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/shelter_core.png");

    public ElectronicSupercomputerScreen(ElectronicSupercomputerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = leftPos;
        int y = topPos;

        // Cover unused fuel slot box cleanly to present sleek compute readout
        g.fill(x + 32, y + 24, x + 56, y + 76, 0xFF1B2028);

        // FE vertical bar (11, 25, 12, 50)
        int maxH = 50;
        int filled = Math.round(maxH * Math.min(1.0f, menu.getEnergy() / (float) menu.getMaxEnergy()));
        if (filled > 0) {
            g.fill(x + 11, y + 25 + (maxH - filled), x + 23, y + 75, 0xFF38BDF8);
        }

        int tier = menu.getTier();
        int baseFlops = switch (tier) {
            case 2 -> 260;
            case 3 -> 520;
            default -> 120;
        };
        String outStr = Component.translatable("gui.trisolaris_eras.supercomputer.output", menu.getFlops()).getString();
        String drawStr = Component.translatable("gui.trisolaris_eras.supercomputer.draw", menu.getPowerDraw()).getString();
        String tierStr = Component.translatable(menu.isUpgraded()
                ? "gui.trisolaris_eras.supercomputer.upgraded"
                : "gui.trisolaris_eras.supercomputer.base", baseFlops).getString();
        int maxW = 136;
        if (font.width(outStr) > maxW) outStr = font.plainSubstrByWidth(outStr, maxW - 4) + "..";
        if (font.width(drawStr) > maxW) drawStr = font.plainSubstrByWidth(drawStr, maxW - 4) + "..";
        if (font.width(tierStr) > maxW) tierStr = font.plainSubstrByWidth(tierStr, maxW - 4) + "..";

        String feStr = "§7FE: §b" + (menu.getEnergy() / 1000) + "k/" + (menu.getMaxEnergy() / 1000) + "k";
        g.drawString(font, outStr, x + 34, y + 26, 0xFF38BDF8, false);
        g.drawString(font, drawStr, x + 34, y + 38, 0xFF94A3B8, false);
        g.drawString(font, tierStr, x + 34, y + 50, 0xFFFFFFFF, false);
        g.drawString(font, feStr, x + 34, y + 62, 0xFF7DD3FC, false);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int tier = menu.getTier();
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
