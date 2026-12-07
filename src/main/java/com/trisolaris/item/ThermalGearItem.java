package com.trisolaris.item;

import com.trisolaris.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Portable thermal survival gear (Pocket Warmer / Cooling Pack) with a live item charge bar
 * and dynamic remaining-seconds tooltip reflecting {@link ModDataComponents#THERMAL_CHARGE}.
 */
public class ThermalGearItem extends Item {
    private final int maxChargeSeconds;
    private final int barColor;
    private final String tooltipKey;
    private final String chargeTooltipKey;

    public ThermalGearItem(Properties properties, int maxChargeSeconds, int barColor, String tooltipKey, String chargeTooltipKey) {
        super(properties);
        this.maxChargeSeconds = Math.max(1, maxChargeSeconds);
        this.barColor = barColor;
        this.tooltipKey = tooltipKey;
        this.chargeTooltipKey = chargeTooltipKey;
    }

    public int getMaxChargeSeconds() {
        return maxChargeSeconds;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.THERMAL_CHARGE.get(), 0) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int charge = Mth.clamp(stack.getOrDefault(ModDataComponents.THERMAL_CHARGE.get(), 0), 0, maxChargeSeconds);
        return Math.round(13.0f * charge / (float) maxChargeSeconds);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return barColor;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
        int charge = Mth.clamp(stack.getOrDefault(ModDataComponents.THERMAL_CHARGE.get(), 0), 0, maxChargeSeconds);
        ChatFormatting col = charge > 0 ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY;
        tooltip.add(Component.translatable(chargeTooltipKey, charge, maxChargeSeconds).withStyle(col));
    }
}
