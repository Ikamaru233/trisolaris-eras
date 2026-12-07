package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.client.ClientEraState;
import com.trisolaris.era.CryoEra;
import com.trisolaris.era.EclipseEra;
import com.trisolaris.era.EmpEra;
import com.trisolaris.era.ScorchEra;
import com.trisolaris.era.StableEra;
import com.trisolaris.era.ZeroGEra;
import com.trisolaris.feature.endgame.StellarManipulatorMenu;
import com.trisolaris.network.StellarControlPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Endgame Stellar Orbital Manipulator Screen (220x190):
 * Top: Star System status + 10M FE charge bar + Unified Matrix slot.
 * Middle: 6 manual Era tuning buttons.
 * Bottom: 2 Endgame action buttons protected by an in-GUI confirmation modal.
 */
public class StellarManipulatorScreen extends AbstractContainerScreen<StellarManipulatorMenu> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/stellar_manipulator.png");

    private final List<Button> mainButtons = new ArrayList<>();
    private Button confirmBtn;
    private Button cancelBtn;
    private int pendingConfirmAction = -1; // 1 = single star, 2 = break chaos lock

    public StellarManipulatorScreen(StellarManipulatorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 220;
        this.imageHeight = 190;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        mainButtons.clear();
        int x = leftPos;
        int y = topPos;

        ResourceLocation[] eraIds = {StableEra.ID, CryoEra.ID, ScorchEra.ID, ZeroGEra.ID, EclipseEra.ID, EmpEra.ID};
        String[] eraKeys = {
                "era.trisolaris_eras.stable", "era.trisolaris_eras.cryo", "era.trisolaris_eras.scorch",
                "era.trisolaris_eras.zero_g", "era.trisolaris_eras.eclipse", "era.trisolaris_eras.emp"
        };

        // 2 rows x 3 cols of Era tuning buttons inside (8, 56, 204, 54)
        for (int i = 0; i < 6; i++) {
            int col = i % 3;
            int row = i / 3;
            final ResourceLocation targetId = eraIds[i];
            Button b = Button.builder(Component.translatable(eraKeys[i]), btn ->
                    PacketDistributor.sendToServer(new StellarControlPayload(
                            menu.getBlockPos(), StellarControlPayload.ACTION_TUNE_ERA, targetId)))
                    .bounds(x + 12 + col * 66, y + 61 + row * 23, 62, 18)
                    .tooltip(Tooltip.create(Component.translatable("gui.trisolaris_eras.stellar_manipulator.tune_tip")))
                    .build();
            mainButtons.add(b);
            this.addRenderableWidget(b);
        }

        // Bottom 2 endgame buttons inside (8, 114, 204, 46)
        Button singleStarBtn = Button.builder(Component.translatable("gui.trisolaris_eras.stellar_manipulator.single_star"), btn ->
                setConfirmationMode(StellarControlPayload.ACTION_SINGLE_STAR))
                .bounds(x + 12, y + 118, 196, 17)
                .tooltip(Tooltip.create(Component.translatable("gui.trisolaris_eras.stellar_manipulator.single_star_tip")))
                .build();
        mainButtons.add(singleStarBtn);
        this.addRenderableWidget(singleStarBtn);

        Button breakLockBtn = Button.builder(Component.translatable("gui.trisolaris_eras.stellar_manipulator.break_lock"), btn ->
                setConfirmationMode(StellarControlPayload.ACTION_BREAK_LOCK))
                .bounds(x + 12, y + 139, 196, 17)
                .tooltip(Tooltip.create(Component.translatable("gui.trisolaris_eras.stellar_manipulator.break_lock_tip")))
                .build();
        mainButtons.add(breakLockBtn);
        this.addRenderableWidget(breakLockBtn);

        // Confirmation dialog buttons positioned cleanly at the bottom of the modal (y + 130..148)
        this.confirmBtn = Button.builder(Component.translatable("gui.trisolaris_eras.stellar_manipulator.confirm"), btn -> {
            if (pendingConfirmAction > 0) {
                PacketDistributor.sendToServer(new StellarControlPayload(
                        menu.getBlockPos(), pendingConfirmAction, StableEra.ID));
            }
            setConfirmationMode(-1);
        }).bounds(x + 22, y + 130, 110, 18).build();

        this.cancelBtn = Button.builder(Component.translatable("gui.trisolaris_eras.stellar_manipulator.cancel"), btn ->
                setConfirmationMode(-1))
                .bounds(x + 138, y + 130, 60, 18).build();

        this.addRenderableWidget(confirmBtn);
        this.addRenderableWidget(cancelBtn);
        setConfirmationMode(-1);
    }

    private void setConfirmationMode(int action) {
        this.pendingConfirmAction = action;
        boolean confirming = action != -1;
        for (Button b : mainButtons) {
            b.visible = !confirming;
            b.active = !confirming;
        }
        confirmBtn.visible = confirming;
        confirmBtn.active = confirming;
        cancelBtn.visible = confirming;
        cancelBtn.active = confirming;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = leftPos;
        int y = topPos;

        Component sysStatus = Component.translatable(ClientEraState.isSingleStarMode()
                ? "gui.trisolaris_eras.almanac.overview.single_star"
                : "gui.trisolaris_eras.almanac.overview.tri_star");
        String feText = "§b" + menu.getEnergyKilo() + "k/" + menu.getMaxEnergyKilo() + "k FE";
        int feW = font.width(feText);
        int statusMaxW = Math.max(30, 168 - feW - 4);
        String sysText = sysStatus.getString();
        if (font.width(sysText) > statusMaxW) {
            int dotsW = font.width("..");
            sysText = font.plainSubstrByWidth(sysText, Math.max(0, statusMaxW - dotsW)) + "..";
        }
        g.drawString(font, sysText, x + 12, y + 23, 0xFFE2E8F0, false);
        g.drawString(font, feText, x + 180 - feW, y + 23, 0xFF38BDF8, false);

        // Huge FE charge bar inside (12, 34, 168, 6)
        g.fill(x + 12, y + 34, x + 180, y + 40, 0xFF0A0D12);
        int fill = Math.round(168 * Math.min(1.0f, menu.getEnergyKilo() / (float) menu.getMaxEnergyKilo()));
        if (fill > 0) {
            g.fill(x + 12, y + 34, x + 12 + fill, y + 40, 0xFFF59E0B);
        }

        // 3x3x3 Multiblock chassis indicator at y + 43
        boolean formed = menu.isMultiblockFormed();
        String mbText = Component.translatable(formed
                ? "gui.trisolaris_eras.stellar_manipulator.multiblock_ok"
                : "gui.trisolaris_eras.stellar_manipulator.multiblock_missing",
                menu.getFormedFrames(), com.trisolaris.feature.endgame.StellarManipulatorBlockEntity.REQUIRED_FRAMES).getString();
        if (font.width(mbText) > 168) {
            mbText = font.plainSubstrByWidth(mbText, 164) + "..";
        }
        g.drawString(font, mbText, x + 12, y + 43, formed ? 0xFF4ADE80 : 0xFFF87171, false);

        if (pendingConfirmAction != -1) {
            // Render modal backdrop inside main panel (x+12..x+208, width=196)
            g.fill(x + 12, y + 58, x + 208, y + 156, 0xEE10141C);
            g.fill(x + 12, y + 58, x + 208, y + 60, 0xFFEF4444);
            g.fill(x + 12, y + 154, x + 208, y + 156, 0xFFEF4444);
            Component warnTitle = Component.translatable(pendingConfirmAction == StellarControlPayload.ACTION_SINGLE_STAR
                    ? "gui.trisolaris_eras.stellar_manipulator.confirm_single_title"
                    : "gui.trisolaris_eras.stellar_manipulator.confirm_rip_title");
            Component warnDesc = Component.translatable(pendingConfirmAction == StellarControlPayload.ACTION_SINGLE_STAR
                    ? "gui.trisolaris_eras.stellar_manipulator.confirm_single_desc"
                    : "gui.trisolaris_eras.stellar_manipulator.confirm_rip_desc");

            // Word-wrap within inner modal width (180px) so text never overflows the dialog box
            int textY = y + 66;
            int maxWrapW = 180;
            for (FormattedCharSequence line : font.split(warnTitle, maxWrapW)) {
                if (textY > y + 90) break;
                int lw = font.width(line);
                g.drawString(font, line, x + 12 + (196 - lw) / 2, textY, 0xFFFFFFFF, false);
                textY += 10;
            }
            textY += 4;
            for (FormattedCharSequence line : font.split(warnDesc, maxWrapW)) {
                if (textY > y + 118) break;
                int lw = font.width(line);
                g.drawString(font, line, x + 12 + (196 - lw) / 2, textY, 0xFFCBD5E1, false);
                textY += 10;
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0xFFFACC15, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
