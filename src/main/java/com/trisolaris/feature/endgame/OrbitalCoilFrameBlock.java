package com.trisolaris.feature.endgame;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Orbital Coil Frame (轨道聚能框架): structural multiblock component forming the 3x3x3
 * resonance chassis around the Stellar Orbital Manipulator.
 */
public class OrbitalCoilFrameBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 3, 15),
            Block.box(1, 13, 1, 15, 16, 15),
            Block.box(4, 3, 4, 12, 13, 12)
    );

    public OrbitalCoilFrameBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
