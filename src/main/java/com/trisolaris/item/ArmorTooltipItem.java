package com.trisolaris.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class ArmorTooltipItem extends ArmorItem {
    private final String tooltipKey;

    public ArmorTooltipItem(Holder<ArmorMaterial> material, Type type, Properties properties, String tooltipKey) {
        super(material, type, properties);
        this.tooltipKey = tooltipKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        if (tooltipKey != null && !tooltipKey.isBlank()) {
            tooltipComponents.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.AQUA));
        }
    }
}
