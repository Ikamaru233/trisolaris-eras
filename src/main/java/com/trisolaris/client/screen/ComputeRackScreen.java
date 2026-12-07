package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.compute.ComputeRackMenu;
import com.trisolaris.feature.compute.VillagerCapsuleHelper;
import com.trisolaris.feature.compute.VillagerComputeRackBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class ComputeRackScreen extends AbstractContainerScreen<ComputeRackMenu> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/compute_rack.png");

    public ComputeRackScreen(ComputeRackMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 200;
        this.imageHeight = 190;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = leftPos;
        int y = topPos;

        // Highlight every NITWIT villager slot with a gleaming golden border (#FACC15)!
        for (int i = 0; i < VillagerComputeRackBlockEntity.VILLAGER_SLOTS; i++) {
            Slot slot = menu.slots.get(i);
            ItemStack st = slot.getItem();
            VillagerCapsuleHelper.VillagerInfo info = VillagerCapsuleHelper.readVillagerInfo(st);
            if (info != null && info.isNitwit()) {
                int sx = x + slot.x - 1;
                int sy = y + slot.y - 1;
                int gold = 0xFFFACC15;
                g.fill(sx, sy, sx + 18, sy + 1, gold);
                g.fill(sx, sy + 17, sx + 18, sy + 18, gold);
                g.fill(sx, sy, sx + 1, sy + 18, gold);
                g.fill(sx + 17, sy, sx + 18, sy + 18, gold);
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x33FACC15);
            }
        }

        // Status LEDs (Hunger & Overheat) inside (102, 24, 90, 56)
        int hungerCol = menu.isHungry() ? 0xFFEF4444 : 0xFF22C55E;
        int heatCol = menu.isOverheated() ? 0xFFF97316 : 0xFF22C55E;
        g.fill(x + 106, y + 29, x + 112, y + 35, hungerCol);
        String hungerText = Component.translatable(menu.isHungry()
                ? "gui.trisolaris_eras.compute_rack.hungry"
                : "gui.trisolaris_eras.compute_rack.healthy").getString();
        if (font.width(hungerText) > 75) hungerText = font.plainSubstrByWidth(hungerText, 71) + "..";
        g.drawString(font, hungerText, x + 115, y + 28, hungerCol, false);

        g.fill(x + 106, y + 42, x + 112, y + 48, heatCol);
        String heatText = Component.translatable(menu.isOverheated()
                ? "gui.trisolaris_eras.compute_rack.overheat"
                : "gui.trisolaris_eras.compute_rack.cooling_ok").getString();
        if (font.width(heatText) > 75) heatText = font.plainSubstrByWidth(heatText, 71) + "..";
        g.drawString(font, heatText, x + 115, y + 41, heatCol, false);

        // Astral decoding 0..100% progress bar
        int decode = menu.getDecodeProgress();
        g.drawString(font, Component.translatable("gui.trisolaris_eras.compute_rack.decode", decode),
                x + 106, y + 56, 0xFF7DD3FC, false);
        g.fill(x + 106, y + 67, x + 186, y + 73, 0xFF0A0D12);
        int fill = Math.round(80 * Math.min(1.0f, decode / 100.0f));
        if (fill > 0) g.fill(x + 106, y + 67, x + 106 + fill, y + 73, 0xFF38BDF8);

        // Bottom total rack FLOPS banner (10, 84, 182, 16)
        g.drawString(font, Component.translatable("gui.trisolaris_eras.compute_rack.flops", menu.getFlops()),
                x + 16, y + 88, 0xFF4ADE80, false);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0xFFE2E8F0, false);
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (this.hoveredSlot != null && this.hoveredSlot.index < VillagerComputeRackBlockEntity.VILLAGER_SLOTS && this.hoveredSlot.hasItem()) {
            VillagerCapsuleHelper.VillagerInfo info = VillagerCapsuleHelper.readVillagerInfo(this.hoveredSlot.getItem());
            if (info != null) {
                List<Component> lines = new ArrayList<>();
                lines.add(this.hoveredSlot.getItem().getHoverName());
                lines.add(Component.translatable("gui.trisolaris_eras.compute_rack.tooltip.role",
                        VillagerCapsuleHelper.professionDisplayName(info.professionId()), info.baseFlops())
                        .withStyle(ChatFormatting.AQUA));
                if (info.isNitwit()) {
                    lines.add(Component.translatable("tooltip.trisolaris_eras.villager_capsule.nitwit_bonus")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                } else if (info.isLibrarian()) {
                    lines.add(Component.translatable("gui.trisolaris_eras.compute_rack.tooltip.librarian")
                            .withStyle(ChatFormatting.GREEN));
                } else if (info.isCartographer()) {
                    lines.add(Component.translatable("gui.trisolaris_eras.compute_rack.tooltip.cartographer")
                            .withStyle(ChatFormatting.YELLOW));
                }
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
                return;
            }
        }
        super.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
