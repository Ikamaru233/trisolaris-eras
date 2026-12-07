package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.survival.ShelterCoreMenu;
import com.trisolaris.network.MachineTogglePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class ShelterCoreScreen extends AbstractContainerScreen<ShelterCoreMenu> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/shelter_core.png");

    private Button previewBtn;

    public ShelterCoreScreen(ShelterCoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        this.previewBtn = Button.builder(getPreviewText(), btn ->
                PacketDistributor.sendToServer(new MachineTogglePayload(menu.getBlockPos(), MachineTogglePayload.TOGGLE_SHELTER_PREVIEW)))
                .bounds(leftPos + 64, topPos + 56, 100, 16)
                .build();
        this.addRenderableWidget(previewBtn);
    }

    private Component getPreviewText() {
        return Component.translatable(menu.isShowingBoundary()
                ? "gui.trisolaris_eras.shelter_core.preview_on"
                : "gui.trisolaris_eras.shelter_core.preview_off");
    }

    private static String formatRuntime(int seconds) {
        if (seconds <= 0) return "00:00";
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int s = seconds % 60;
        return h > 0 ? String.format("%dh %02dm", h, m) : String.format("%02d:%02d", m, s);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = leftPos;
        int y = topPos;

        int maxH = 50;
        int filled = Math.round(maxH * Math.min(1.0f, menu.getEnergy() / (float) menu.getMaxEnergy()));
        if (filled > 0) {
            g.fill(x + 11, y + 25 + (maxH - filled), x + 23, y + 75, 0xFF38BDF8);
        }

        // Vertical fuel burn bar below fuel slot (37, 62, 12, 11)
        g.fill(x + 37, y + 62, x + 49, y + 73, 0xFF0A0D12);
        if (menu.isBurning()) {
            float burnRatio = Math.min(1.0f, Math.max(0.08f, menu.getBurnSeconds() / (float) menu.getMaxBurnSeconds()));
            int bFill = Math.max(1, Math.round(9 * burnRatio));
            g.fill(x + 38, y + 72 - bFill, x + 48, y + 72, 0xFFF59E0B);
        }

        String feMini = (menu.getEnergy() / 1000) + "k";
        g.drawString(font, feMini, x + 31, y + 29, 0xFF38BDF8, false);
        g.drawString(font, Component.translatable("gui.trisolaris_eras.thermal_compressor.radius", menu.getRadius()),
                x + 66, y + 29, 0xFF7DD3FC, false);
        g.drawString(font, Component.translatable("gui.trisolaris_eras.shelter_core.runtime", formatRuntime(menu.getEstimatedRuntimeSeconds())),
                x + 66, y + 41, 0xFF4ADE80, false);

        previewBtn.setMessage(getPreviewText());
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0xFFE2E8F0, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (mouseX >= leftPos + 9 && mouseX <= leftPos + 25 && mouseY >= topPos + 23 && mouseY <= topPos + 77) {
            g.renderComponentTooltip(font, java.util.List.of(
                    Component.literal(menu.getEnergy() + " / " + menu.getMaxEnergy() + " FE"),
                    Component.translatable("gui.trisolaris_eras.machine.dual_power_tip")
            ), mouseX, mouseY);
        } else if (mouseX >= leftPos + 36 && mouseX <= leftPos + 50 && mouseY >= topPos + 61 && mouseY <= topPos + 74) {
            g.renderTooltip(font, Component.translatable("gui.trisolaris_eras.machine.fuel_burn_tip", menu.getBurnSeconds()), mouseX, mouseY);
        } else {
            this.renderTooltip(g, mouseX, mouseY);
        }
    }
}
