package com.trisolaris.feature.research;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Data-driven research tree node loaded from {@code data/trisolaris_eras/research/*.json}.
 * Matrix indices: 0=blue, 1=cryo, 2=corona, 3=gravity, 4=unified.
 */
public record ResearchNode(
        ResourceLocation id,
        String nameKey,
        String descKey,
        int tier,
        int x,
        int y,
        List<ResourceLocation> prerequisites,
        int[] matrixCosts,
        int minFlops,
        int computeWork
) {
    public Component displayName() {
        return Component.translatable(nameKey);
    }

    public Component description() {
        return Component.translatable(descKey);
    }

    public int totalMatrixCount() {
        int s = 0;
        for (int c : matrixCosts) s += c;
        return Math.max(1, s);
    }
}
