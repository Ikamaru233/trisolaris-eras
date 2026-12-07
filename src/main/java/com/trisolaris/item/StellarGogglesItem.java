package com.trisolaris.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Stellar Engineering Goggles (星象工程目镜): can be worn in the head slot OR held in mainhand/offhand
 * to reveal 3D wireframe boundaries of Shelter Cores, Thermal Compressors, Auto Maintainers,
 * and Stellar Manipulator 3x3x3 multiblock blueprints.
 */
public class StellarGogglesItem extends Item implements Equipable {
    public StellarGogglesItem(Properties properties) {
        super(properties);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.trisolaris_eras.stellar_goggles").withStyle(ChatFormatting.AQUA));
    }
}
