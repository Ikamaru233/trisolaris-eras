package com.trisolaris.client;

import com.trisolaris.feature.research.ResearchNode;
import com.trisolaris.network.ResearchSyncPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ClientResearchState {
    private static final Map<ResourceLocation, ResearchNode> NODES = new LinkedHashMap<>();
    private static final Set<ResourceLocation> UNLOCKED = new HashSet<>();
    @Nullable
    private static ResourceLocation activeId = null;
    private static int[] submitted = new int[5];
    private static int computeProgress = 0;

    private ClientResearchState() {
    }

    public static void update(ResearchSyncPayload payload) {
        NODES.clear();
        for (ResearchNode n : payload.nodes()) {
            NODES.put(n.id(), n);
        }
        UNLOCKED.clear();
        UNLOCKED.addAll(payload.unlockedIds());
        activeId = payload.activeResearchId().isBlank() ? null : ResourceLocation.tryParse(payload.activeResearchId());
        submitted = payload.activeMatrixSubmitted().clone();
        computeProgress = payload.activeComputeProgress();
    }

    public static void reset() {
        NODES.clear();
        UNLOCKED.clear();
        activeId = null;
        submitted = new int[5];
        computeProgress = 0;
    }

    public static List<ResearchNode> getNodes() {
        return new ArrayList<>(NODES.values());
    }

    public static ResearchNode getNode(ResourceLocation id) {
        return NODES.get(id);
    }

    public static Set<ResourceLocation> getUnlocked() {
        return Collections.unmodifiableSet(UNLOCKED);
    }

    public static boolean isUnlocked(ResourceLocation id) {
        return UNLOCKED.contains(id);
    }

    public static boolean isAvailable(ResearchNode node) {
        if (isUnlocked(node.id())) return false;
        for (ResourceLocation p : node.prerequisites()) {
            if (!UNLOCKED.contains(p)) return false;
        }
        return true;
    }

    @Nullable
    public static ResourceLocation getActiveId() { return activeId; }
    public static int[] getSubmitted() { return submitted; }
    public static int getComputeProgress() { return computeProgress; }
}
