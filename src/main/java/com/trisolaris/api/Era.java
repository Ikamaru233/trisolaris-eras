package com.trisolaris.api;

import com.trisolaris.data.EraSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Contract for each playable Era managed by {@link com.trisolaris.era.EraManager}.
 * Add new eras by implementing this interface and registering them in {@link com.trisolaris.era.EraRegistry}.
 */
public interface Era {
    ResourceLocation getId();

    Component getDisplayName();

    int getDefaultDurationTicks();

    void onStart(ServerLevel level, EraSavedData data);

    void onWorldTick(ServerLevel level, EraSavedData data);

    void onPlayerTick(ServerPlayer player, EraSavedData data);

    void onEnd(ServerLevel level, EraSavedData data);

    /**
     * Align persistent or transient player attribute modifiers on login, dimension change, respawn, or era shift.
     */
    default void syncPlayerEffects(ServerPlayer player, boolean active) {
    }

    /**
     * Reset any transient in-memory server-session state when the server stops.
     */
    default void onServerStopping() {
    }
}
