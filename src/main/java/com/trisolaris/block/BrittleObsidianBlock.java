package com.trisolaris.block;

import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.CryoEra;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Temporary frozen lava crust created during Cryo Freeze Era.
 * Automatically melts back into vanilla Lava outside Cryo Era via randomTick or EraManager thaw queue.
 */
public class BrittleObsidianBlock extends Block {
    public BrittleObsidianBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ServerLevel overworld = level.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        if (!CryoEra.ID.equals(data.getCurrentEraId())) {
            meltToLava(level, pos, data);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            EraSavedData.get(sl.getServer().overworld()).untrackBrittleObsidian(sl.dimension(), pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    public static void meltToLava(ServerLevel level, BlockPos pos, EraSavedData data) {
        if (!level.isInWorldBounds(pos)) {
            data.untrackBrittleObsidian(level.dimension(), pos);
            return;
        }
        if (level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof BrittleObsidianBlock) {
            level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
            data.untrackBrittleObsidian(level.dimension(), pos);
        }
    }
}
