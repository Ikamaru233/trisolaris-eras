package com.trisolaris.feature.endgame;

import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class StellarManipulatorBlock extends OrientableMachineBlock implements EntityBlock {
    public StellarManipulatorBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StellarManipulatorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return type == ModBlockEntities.STELLAR_MANIPULATOR.get()
                ? (lvl, p, st, be) -> StellarManipulatorBlockEntity.serverTick(lvl, p, st, (StellarManipulatorBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof StellarManipulatorBlockEntity be) {
            EraSavedData data = EraSavedData.get(sp.server.overworld());
            ModNetwork.syncWorldToPlayer(sp, data);
            ModNetwork.syncResearchToPlayer(sp, data);
            sp.openMenu(be, buf -> buf.writeBlockPos(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel sl && !oldState.is(this)) {
            EraSavedData.get(sl.getServer().overworld()).addStellarManipulator(sl.dimension(), pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level instanceof ServerLevel sl) {
                EraSavedData.get(sl.getServer().overworld()).removeStellarManipulator(sl.dimension(), pos);
            }
            if (level.getBlockEntity(pos) instanceof StellarManipulatorBlockEntity be) {
                be.dropContents();
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
