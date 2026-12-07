package com.trisolaris.feature.survival;

import com.trisolaris.data.EraSavedData;
import com.trisolaris.item.TooltipItem;
import com.trisolaris.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class EraAlmanacItem extends TooltipItem {
    public EraAlmanacItem(Properties properties) {
        super(properties, "tooltip.trisolaris_eras.era_almanac");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            EraSavedData data = EraSavedData.get(sp.server.overworld());
            ModNetwork.syncWorldToPlayer(sp, data);
            ModNetwork.sendAlmanacSnapshot(sp, data);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
