package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.survival.ThermalCompressorMenu;
import com.trisolaris.network.MachineTogglePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class ThermalCompressorScreen extends AbstractContainerScreen<ThermalCompressorMenu> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/thermal_compressor.png");

    private Button modeBtn;

    public ThermalCompressorScreen(ThermalCompressorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        this.modeBtn = Button.builder(getModeText(), btn ->
                PacketDistributor.sendToServer(new MachineTogglePayload(menu.getBlockPos(), MachineTogglePayload.TOGGLE_THERMAL_MODE)))
                .bounds(leftPos + 34, topPos + 24, 132, 16)
                .build();
        this.addRenderableWidget(modeBtn);
    }

    private Component getModeText() {
        return Component.translatable(menu.isHeatingMode()
                ? "gui.trisolaris_eras.thermal_compressor.mode_heat"
                : "gui.trisolaris_eras.thermal_compressor.mode_cool");
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = leftPos;
        int y = topPos;

        // Vertical FE bar (11, 25, 12, 50)
        int maxH = 50;
        int filled = Math.round(maxH * Math.min(1.0f, menu.getEnergy() / (float) menu.getMaxEnergy()));
        if (filled > 0) {
            g.fill(x + 11, y + 25 + (maxH - filled), x + 23, y + 75, menu.isHeatingMode() ? 0xFFF97316 : 0xFF38BDF8);
        }

        // Capsule fill progress bar at (95, 51, 24, 8)
        int pFill = Math.round(24 * Math.min(1.0f, menu.getProgress() / (float) menu.getMaxProgress()));
        if (pFill > 0) {
            g.fill(x + 95, y + 51, x + 95 + pFill, y + 59, 0xFF38BDF8);
        }

        // Vertical fuel burn progress bar above fuel slot (37, 41, 12, 11)
        g.fill(x + 37, y + 41, x + 49, y + 52, 0xFF0A0D12);
        if (menu.isBurning()) {
            float burnRatio = Math.min(1.0f, Math.max(0.08f, menu.getBurnSeconds() / (float) menu.getMaxBurnSeconds()));
            int bFill = Math.max(1, Math.round(9 * burnRatio));
            g.fill(x + 38, y + 51 - bFill, x + 48, y + 51, 0xFFF97316);
        }

        // Compact FE / power indicator & radius
        String feMini = (menu.getEnergy() / 1000) + "k";
        g.drawString(font, feMini, x + 33, y + 71, 0xFF38BDF8, false);
        String radiusStr = Component.translatable("gui.trisolaris_eras.thermal_compressor.radius", menu.getRadius()).getString();
        if (font.width(radiusStr) > 98) {
            radiusStr = font.plainSubstrByWidth(radiusStr, 94) + "..";
        }
        g.drawString(font, radiusStr, x + 68, y + 70, menu.isHeatingMode() ? 0xFFFDBA74 : 0xFF7DD3FC, false);

        modeBtn.setMessage(getModeText());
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
        if (mouseX >= leftPos + 9 && mouseX <= leftPos + 25 && mouseY >= topPos + 23 && mouseY <= topPos + 77) {
            g.renderComponentTooltip(font, java.util.List.of(
                    Component.literal(menu.getEnergy() + " / " + menu.getMaxEnergy() + " FE"),
                    Component.translatable("gui.trisolaris_eras.machine.dual_power_tip")
            ), mouseX, mouseY);
        } else if (mouseX >= leftPos + 36 && mouseX <= leftPos + 50 && mouseY >= topPos + 40 && mouseY <= topPos + 53) {
            g.renderTooltip(font, Component.translatable("gui.trisolaris_eras.machine.fuel_burn_tip", menu.getBurnSeconds()), mouseX, mouseY);
        } else {
            this.renderTooltip(g, mouseX, mouseY);
        }
    }
}
