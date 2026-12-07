package com.trisolaris.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Fired right before Great Rip removes a block into the sky.
 * Cancel to protect specific chunks, claims, or custom blocks.
 */
public abstract class GreatRipFissureEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockState state;

    protected GreatRipFissureEvent(ServerLevel level, BlockPos pos, BlockState state) {
        this.level = level;
        this.pos = pos;
        this.state = state;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }

    public BlockState getState() {
        return state;
    }

    public static final class Pre extends GreatRipFissureEvent implements ICancellableEvent {
        public Pre(ServerLevel level, BlockPos pos, BlockState state) {
            super(level, pos, state);
        }
    }
}
