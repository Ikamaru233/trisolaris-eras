package com.trisolaris.api;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.EraRegistry;
import com.trisolaris.era.ShelterHelper;
import com.trisolaris.era.StableEra;
import com.trisolaris.feature.research.ResearchManager;
import com.trisolaris.feature.rip.GreatRipManager;
import com.trisolaris.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Stable public API facade for modpacks, third-party mods, and KubeJS scripts.
 * All methods accept either short IDs (e.g. {@code "cryo"}, {@code "single_star_ascension"})
 * or full ResourceLocations (e.g. {@code "trisolaris_eras:cryo"}).
 */
public final class TrisolarisAPI {
    private TrisolarisAPI() {
    }

    private static EraSavedData data(ServerLevel anyLevel) {
        return EraSavedData.get(anyLevel.getServer().overworld());
    }

    public static ResourceLocation getCurrentEraId(ServerLevel level) {
        return data(level).getCurrentEraId();
    }

    public static String getCurrentEraName(ServerLevel level) {
        return data(level).getCurrentEraId().getPath();
    }

    public static ResourceLocation getNextEraId(ServerLevel level) {
        return data(level).getNextEraId();
    }

    public static int getRemainingTicks(ServerLevel level) {
        return data(level).getRemainingTicks();
    }

    public static float getChaosLevel(ServerLevel level) {
        return data(level).getChaosLevel();
    }

    public static void setChaosLevel(ServerLevel level, float chaos) {
        EraSavedData d = data(level);
        d.setChaosLevel(chaos);
        ModNetwork.syncWorldToAll(level.getServer(), d);
    }

    public static boolean isSingleStarMode(ServerLevel level) {
        return data(level).isSingleStarMode();
    }

    public static void setSingleStarMode(ServerLevel level, boolean enabled) {
        ServerLevel overworld = level.getServer().overworld();
        EraSavedData d = EraSavedData.get(overworld);
        d.setSingleStarMode(enabled);
        d.setSingleStarTempOverride(false);
        if (enabled) {
            GreatRipManager.stopGreatRip(overworld, d, false);
            EraManager.transitionToEra(overworld, d, StableEra.ID, false, true);
        } else if (StableEra.ID.equals(d.getCurrentEraId()) && StableEra.ID.equals(d.getNextEraId())) {
            boolean solo = EraManager.isSoloProtected(overworld.getServer().getPlayerList().getPlayers().size());
            ResourceLocation nextId = EraRegistry.pickNextEra(StableEra.ID, d.getChaosLevel(), solo, overworld.random);
            d.setNextEraId(nextId);
            d.setNextEraDurationTicks(EraManager.rollEraDurationTicks(EraRegistry.getOrDefault(nextId), d, solo, overworld.random));
        }
        ModNetwork.syncWorldToAll(overworld.getServer(), d);
    }

    public static boolean isGreatRipActive(ServerLevel level) {
        return data(level).isGreatRipActive();
    }

    public static void triggerGreatRip(ServerLevel level, int durationTicks) {
        ServerLevel overworld = level.getServer().overworld();
        GreatRipManager.startGreatRip(overworld, EraSavedData.get(overworld), durationTicks);
    }

    public static void stopGreatRip(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        GreatRipManager.stopGreatRip(overworld, EraSavedData.get(overworld), true);
    }

    public static int getTotalFlops(ServerLevel level) {
        return data(level).getTotalFlops();
    }

    public static int getOutpostAlertCount(ServerLevel level) {
        return data(level).getOutpostAlertCount();
    }

    public static boolean isSheltered(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player) {
        return ShelterHelper.isSheltered(level, pos, player, data(level));
    }

    public static boolean setEra(ServerLevel level, String eraIdOrShortName) {
        Optional<Era> opt = EraRegistry.getByShortOrFullId(eraIdOrShortName);
        if (opt.isEmpty()) return false;
        ServerLevel overworld = level.getServer().overworld();
        EraSavedData saved = EraSavedData.get(overworld);
        if (saved.isSingleStarMode() && !StableEra.ID.equals(opt.get().getId())) {
            saved.setSingleStarMode(false);
        }
        EraManager.transitionToEra(overworld, saved, opt.get().getId(), false, false);
        return true;
    }

    public static boolean isResearchUnlocked(ServerLevel level, String researchIdOrShortName) {
        ResourceLocation id = resolveModId(researchIdOrShortName);
        return id != null && data(level).isResearchUnlocked(id);
    }

    public static boolean unlockResearch(ServerLevel level, String researchIdOrShortName) {
        ResourceLocation id = resolveModId(researchIdOrShortName);
        if (id == null || ResearchManager.getNode(id).isEmpty()) return false;
        ServerLevel overworld = level.getServer().overworld();
        return ResearchManager.completeResearch(overworld, EraSavedData.get(overworld), id);
    }

    public static List<String> getUnlockedResearchIds(ServerLevel level) {
        return data(level).getUnlockedResearch().stream().map(ResourceLocation::toString).toList();
    }

    @Nullable
    private static ResourceLocation resolveModId(String name) {
        if (name == null || name.isBlank()) return null;
        String trimmed = name.trim();
        return trimmed.contains(":")
                ? ResourceLocation.tryParse(trimmed)
                : ResourceLocation.tryBuild(TrisolarisErasMod.MODID, trimmed);
    }
}
