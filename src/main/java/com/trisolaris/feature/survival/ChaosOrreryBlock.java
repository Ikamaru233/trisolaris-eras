package com.trisolaris.feature.survival;

import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraManager;
import com.trisolaris.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Chaos Orrery (混沌天象仪): celestial instrument block that unlocks server-wide HUD
 * chaos telemetry (% readout + trend arrow) while placed in the world.
 */
public class ChaosOrreryBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 4, 14),
            Block.box(5, 4, 5, 11, 8, 11),
            Block.box(2, 8, 2, 14, 16, 14)
    );

    public ChaosOrreryBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel sl && !oldState.is(this)) {
            EraSavedData data = EraSavedData.get(sl.getServer().overworld());
            boolean wasLocked = !data.hasActiveOrrery();
            data.addChaosOrrery(sl.dimension(), pos);
            if (wasLocked) {
                EraManager.broadcastMessage(sl.getServer(),
                        Component.translatable("message.trisolaris_eras.orrery_online").withStyle(ChatFormatting.AQUA));
            }
            ModNetwork.syncWorldToAll(sl.getServer(), data);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            EraSavedData data = EraSavedData.get(sl.getServer().overworld());
            data.removeChaosOrrery(sl.dimension(), pos);
            ModNetwork.syncWorldToAll(sl.getServer(), data);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl) {
            EraSavedData data = EraSavedData.get(sl.getServer().overworld());
            boolean wasLocked = !data.hasActiveOrrery();
            data.addChaosOrrery(sl.dimension(), pos);
            if (wasLocked) {
                ModNetwork.syncWorldToAll(sl.getServer(), data);
            }
            int pct = Math.round(data.getChaosLevel());
            int cap = Math.round(data.getChaosCap());
            String trend = data.getLastChaosDelta() > 0.1f ? "↑" : (data.getLastChaosDelta() < -0.1f ? "↓" : "→");
            player.sendSystemMessage(Component.translatable("message.trisolaris_eras.orrery_status", pct, cap, trend)
                    .withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
