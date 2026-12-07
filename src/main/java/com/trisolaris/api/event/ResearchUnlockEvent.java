package com.trisolaris.api.event;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Fired on {@link net.neoforged.neoforge.common.NeoForge#EVENT_BUS} whenever the server completes a research node.
 * Designed for seamless modpack & KubeJS progression hooks (e.g. unlocking space rockets or FTB Quests).
 */
public class ResearchUnlockEvent extends Event {
    private final ServerLevel level;
    private final ResourceLocation researchId;
    private final Component displayName;
    private final int totalUnlockedCount;

    public ResearchUnlockEvent(ServerLevel level, ResourceLocation researchId, Component displayName, int totalUnlockedCount) {
        this.level = level;
        this.researchId = researchId;
        this.displayName = displayName;
        this.totalUnlockedCount = totalUnlockedCount;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public ResourceLocation getResearchId() {
        return researchId;
    }

    public String getResearchIdString() {
        return researchId.toString();
    }

    public Component getDisplayName() {
        return displayName;
    }

    public int getTotalUnlockedCount() {
        return totalUnlockedCount;
    }
}
