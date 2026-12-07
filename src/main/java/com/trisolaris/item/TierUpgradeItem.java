package com.trisolaris.item;

import com.trisolaris.block.TieredMachineBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * In-place machine tier upgrade module (Mk.I -> Mk.II or Mk.II -> Mk.III).
 * Right-click (or Shift+Right-click) a tierable machine block to upgrade it without breaking pipes,
 * losing inventory, or resetting station names.
 */
public class TierUpgradeItem extends Item {
    private final int targetTier;
    private final String tooltipKey;

    public TierUpgradeItem(Properties properties, int targetTier, String tooltipKey) {
        super(properties);
        this.targetTier = targetTier;
        this.tooltipKey = tooltipKey;
    }

    public int getTargetTier() {
        return targetTier;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return tryUpgradeBlock(context.getLevel(), context.getClickedPos(),
                context.getLevel().getBlockState(context.getClickedPos()), context.getPlayer(), context.getItemInHand());
    }

    public InteractionResult tryUpgradeBlock(Level level, BlockPos pos, BlockState state, @org.jetbrains.annotations.Nullable Player player, ItemStack stack) {
        if (!(state.getBlock() instanceof TieredMachineBlock) || !state.hasProperty(TieredMachineBlock.TIER)) {
            return InteractionResult.PASS;
        }
        int currentTier = state.getValue(TieredMachineBlock.TIER);
        if (currentTier >= targetTier) {
            if (!level.isClientSide && player != null) {
                player.sendSystemMessage(Component.translatable("message.trisolaris_eras.upgrade_already_tier", currentTier)
                        .withStyle(ChatFormatting.YELLOW));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (currentTier != targetTier - 1) {
            if (!level.isClientSide && player != null) {
                player.sendSystemMessage(Component.translatable("message.trisolaris_eras.upgrade_need_prev_tier", targetTier - 1)
                        .withStyle(ChatFormatting.RED));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level instanceof ServerLevel sl) {
            sl.setBlock(pos, state.setValue(TieredMachineBlock.TIER, targetTier), Block.UPDATE_ALL);
            if (sl.getBlockEntity(pos) instanceof com.trisolaris.feature.outpost.OutpostMinerBlockEntity miner) {
                miner.syncToSavedData();
            }
            if (player != null && !player.isCreative()) {
                stack.shrink(1);
            }
            sl.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8f, 1.3f);
            if (player != null) {
                player.sendSystemMessage(Component.translatable("message.trisolaris_eras.upgrade_success", targetTier)
                        .withStyle(ChatFormatting.GREEN));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
    }
}
