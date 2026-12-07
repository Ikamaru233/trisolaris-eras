package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.Era;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.feature.dehydration.DehydrationManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class StableEra implements Era {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "stable");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("era.trisolaris_eras.stable");
    }

    @Override
    public int getDefaultDurationTicks() {
        return ServerConfig.getStableEraDurationTicks();
    }

    @Override
    public void onStart(ServerLevel level, EraSavedData data) {
        // When a Stable Era begins, all dehydrated players automatically wake up.
        DehydrationManager.rehydrateAllForStableEra(level.getServer());
    }

    @Override
    public void onWorldTick(ServerLevel level, EraSavedData data) {
        // Stable Era imposes no environmental hazards.
    }

    @Override
    public void onPlayerTick(ServerPlayer player, EraSavedData data) {
        // No hazard in Stable Era. Hypothermia recovery is handled centrally in EraManager.
    }

    @Override
    public void onEnd(ServerLevel level, EraSavedData data) {
        // Nothing to tear down.
    }
}
