package com.trisolaris.block;

import com.trisolaris.item.TierUpgradeItem;
import com.trisolaris.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Orientable machine block supporting 3 visual & functional upgrade tiers (Mk.I / Mk.II / Mk.III).
 * Breaking an upgraded block cleanly refunds any applied Tier Upgrade modules.
 */
public class TieredMachineBlock extends OrientableMachineBlock {
    public static final IntegerProperty TIER = IntegerProperty.create("tier", 1, 3);

    public TieredMachineBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVE, false)
                .setValue(TIER, 1));
    }

    public static int getTier(BlockState state) {
        return state.hasProperty(TIER) ? state.getValue(TIER) : 1;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TIER);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState base = super.getStateForPlacement(context);
        return base != null ? base.setValue(TIER, 1) : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.getItem() instanceof TierUpgradeItem upgradeItem) {
            upgradeItem.tryUpgradeBlock(level, pos, state, player, stack);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    protected static void dropTierModules(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide) return;
        int tier = getTier(state);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        if (tier >= 2) {
            Containers.dropItemStack(level, x, y, z, new ItemStack(ModItems.TIER_UPGRADE_MK2.get()));
        }
        if (tier >= 3) {
            Containers.dropItemStack(level, x, y, z, new ItemStack(ModItems.TIER_UPGRADE_MK3.get()));
        }
    }
}
