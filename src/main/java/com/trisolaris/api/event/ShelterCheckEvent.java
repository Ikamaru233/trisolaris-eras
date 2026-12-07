package com.trisolaris.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.Nullable;

/**
 * Fired when Trisolaris Eras checks if a player or world position is protected from Era environmental hazards.
 * Third-party mods or KubeJS scripts can call {@link #setSheltered(boolean)} to integrate custom shields or space suits.
 */
public class ShelterCheckEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;
    @Nullable
    private final ServerPlayer player;
    private boolean sheltered;

    public ShelterCheckEvent(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player, boolean sheltered) {
        this.level = level;
        this.pos = pos;
        this.player = player;
        this.sheltered = sheltered;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }

    @Nullable
    public ServerPlayer getPlayer() {
        return player;
    }

    public boolean isSheltered() {
        return sheltered;
    }

    public void setSheltered(boolean sheltered) {
        this.sheltered = sheltered;
    }
}
