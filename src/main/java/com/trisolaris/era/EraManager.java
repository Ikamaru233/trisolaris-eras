package com.trisolaris.era;

import com.trisolaris.api.Era;
import com.trisolaris.api.event.EraChangeEvent;
import com.trisolaris.block.BrittleObsidianBlock;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.PlayerStateAttachment;
import com.trisolaris.feature.dehydration.DehydrationManager;
import com.trisolaris.feature.research.ResearchLabBlockEntity;
import com.trisolaris.feature.research.ResearchManager;
import com.trisolaris.feature.research.ResearchNode;
import com.trisolaris.feature.rip.GreatRipManager;
import com.trisolaris.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Core Era world engine driving all affected dimensions, online/solo protection,
 * wave-like chaos progression, dehydration quorum fast-forward, time-sliced Great Rip,
 * brittle obsidian thaw, and offline remote outpost virtual ticks.
 */
public final class EraManager {
    private static final int FAST_FORWARD_DURATION_TICKS = 100; // 5 seconds
    private static final long FAST_FORWARD_DAYTIME_STEP = 120L;
    private static final float FAST_FORWARD_CHAOS_PENALTY = 5.0f;

    /** Hook registered by Stage 3 OutpostVirtualSimulator to tick unloaded outposts at 1Hz. */
    private static java.util.function.BiConsumer<ServerLevel, EraSavedData> unloadedOutpostTicker = null;

    private EraManager() {
    }

    public static void setUnloadedOutpostTicker(java.util.function.BiConsumer<ServerLevel, EraSavedData> ticker) {
        unloadedOutpostTicker = ticker;
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        GreatRipManager.onServerStopping();
        for (Era era : EraRegistry.all()) {
            era.onServerStopping();
        }
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }

        MinecraftServer server = level.getServer();
        List<ServerPlayer> onlinePlayers = server.getPlayerList().getPlayers();

        // 0 players online: freeze clock & chaos completely.
        if (onlinePlayers.isEmpty()) {
            return;
        }

        EraSavedData data = EraSavedData.get(level);

        // Enforce Single-Star permanent Stable Era equilibrium unless temporarily overridden by manual Stellar tuning
        if (data.isSingleStarMode() && !data.isSingleStarTempOverride() && !StableEra.ID.equals(data.getCurrentEraId())) {
            transitionToEra(level, data, StableEra.ID, false, true);
        }

        Era currentEra = EraRegistry.getOrDefault(data.getCurrentEraId());

        // Time-sliced Great Rip engine
        GreatRipManager.tick(level, data);

        // Time-sliced Brittle Obsidian thaw outside Cryo Era (max 32 blocks/tick)
        if (!CryoEra.ID.equals(currentEra.getId()) && !data.getBrittleObsidianPositions().isEmpty()) {
            thawBrittleObsidianSlice(level, data, 32);
        }

        // Time-sliced Sky Debris cleanup outside Zero-G Era (max 16 blocks/tick)
        if (!ZeroGEra.ID.equals(currentEra.getId()) && !data.getSkyDebrisPositions().isEmpty()) {
            cleanSkyDebrisSlice(level, data, 16);
        }

        // Virtual 1Hz simulation for unloaded remote outposts, global research compute, mob mutations, & set bonuses
        if (level.getGameTime() % 20 == 0) {
            if (unloadedOutpostTicker != null) {
                unloadedOutpostTicker.accept(level, data);
            }
            tickGlobalResearchCompute(level, data);
            EraMobBehaviorManager.tickNearbyMobs(level, data);
            boolean syncZones = level.getGameTime() % 40 == 0;
            for (ServerPlayer player : onlinePlayers) {
                ShelterHelper.syncArmorSetBonuses(player, currentEra.getId());
                if (syncZones) {
                    ModNetwork.syncZonesToPlayer(player, data);
                }
            }
        }

        // Tick dehydration maintenance & respawn grace countdown for all online players
        for (ServerPlayer player : onlinePlayers) {
            DehydrationManager.tickPlayer(player);
            tickPlayerGraceAndPassiveDecay(player, currentEra);
        }

        // Check/advance dehydration quorum fast-forward
        if (handleFastForward(level, data, onlinePlayers)) {
            if (level.getGameTime() % 20 == 0) {
                syncAllPlayers(server, data);
            }
            return;
        }

        // Tick current era world & players inside affectedDimensions
        currentEra.onWorldTick(level, data);

        for (ServerPlayer player : onlinePlayers) {
            if (isInAffectedDimension(player)) {
                currentEra.onPlayerTick(player, data);
            }
        }

        // Advance era countdown (single-star mode loops Stable Era gently unless temporarily overridden)
        if (data.isSingleStarMode() && !data.isSingleStarTempOverride()) {
            data.setNextEraId(StableEra.ID);
            if (data.getRemainingTicks() <= 20) {
                int dur = ServerConfig.getStableEraDurationTicks();
                data.setTotalEraTicks(dur);
                data.setRemainingTicks(dur);
            } else {
                data.setRemainingTicks(data.getRemainingTicks() - 1);
            }
            if (level.getGameTime() % 20 == 0) {
                syncAllPlayers(server, data);
            }
            return;
        }

        int remaining = data.getRemainingTicks() - 1;
        data.setRemainingTicks(remaining);

        if (remaining <= 0) {
            if (data.isSingleStarMode() && data.isSingleStarTempOverride()) {
                data.setSingleStarTempOverride(false);
                transitionToEra(level, data, StableEra.ID, false, false);
            } else {
                transitionToEra(level, data, data.getNextEraId(), true, false);
            }
        } else if (level.getGameTime() % 20 == 0) {
            syncAllPlayers(server, data);
        }
    }

    private static void tickGlobalResearchCompute(ServerLevel overworld, EraSavedData data) {
        ResourceLocation activeId = data.getActiveResearchId();
        if (activeId == null) {
            return;
        }
        var opt = ResearchManager.getNode(activeId);
        if (opt.isEmpty()) {
            return;
        }
        ResearchNode node = opt.get();

        boolean changed = false;
        int serverFlops = data.getTotalFlops();
        if (serverFlops >= node.minFlops() && data.getActiveComputeProgress() < node.computeWork()) {
            int gain = Math.max(10, serverFlops / 2);
            int remaining = node.computeWork() - data.getActiveComputeProgress();
            data.addActiveComputeProgress(Math.min(gain, remaining));
            changed = true;
        }

        int[] submitted = data.getActiveMatrixSubmitted();
        boolean allMatricesDone = true;
        for (int i = 0; i < ResearchLabBlockEntity.MATRIX_SLOTS; i++) {
            if (submitted[i] < node.matrixCosts()[i]) {
                allMatricesDone = false;
                break;
            }
        }

        if (allMatricesDone && data.getActiveComputeProgress() >= node.computeWork()) {
            ResearchManager.completeResearch(overworld, data, activeId);
        } else if (changed) {
            ModNetwork.syncResearchToAll(overworld.getServer(), data);
        }
    }

    public static void thawBrittleObsidianSlice(ServerLevel overworld, EraSavedData data, int maxPerTick) {
        var tracked = data.getBrittleObsidianPositions();
        if (maxPerTick <= 0 || tracked.isEmpty()) {
            return;
        }
        MinecraftServer server = overworld.getServer();
        List<GlobalPos> batch = new ArrayList<>(Math.min(maxPerTick, tracked.size()));
        List<GlobalPos> staleEntries = null;
        for (GlobalPos entry : tracked) {
            ServerLevel targetLevel = server.getLevel(entry.dimension());
            if (targetLevel == null || !targetLevel.isInWorldBounds(entry.pos())) {
                if (staleEntries == null) staleEntries = new ArrayList<>();
                staleEntries.add(entry);
                continue;
            }
            if (targetLevel.isLoaded(entry.pos())) {
                batch.add(entry);
                if (batch.size() >= maxPerTick) break;
            }
        }
        if (staleEntries != null) {
            for (GlobalPos stale : staleEntries) {
                data.untrackBrittleObsidian(stale);
            }
        }
        for (GlobalPos entry : batch) {
            ServerLevel targetLevel = server.getLevel(entry.dimension());
            if (targetLevel == null || !targetLevel.isInWorldBounds(entry.pos())) {
                data.untrackBrittleObsidian(entry);
                continue;
            }
            if (targetLevel.getBlockState(entry.pos()).getBlock() instanceof BrittleObsidianBlock) {
                BrittleObsidianBlock.meltToLava(targetLevel, entry.pos(), data);
            } else {
                data.untrackBrittleObsidian(entry);
            }
        }
    }

    public static void cleanSkyDebrisSlice(ServerLevel overworld, EraSavedData data, int maxPerTick) {
        var tracked = data.getSkyDebrisPositions();
        if (maxPerTick <= 0 || tracked.isEmpty()) {
            return;
        }
        MinecraftServer server = overworld.getServer();
        List<GlobalPos> batch = new ArrayList<>(Math.min(maxPerTick, tracked.size()));
        List<GlobalPos> staleEntries = null;
        for (GlobalPos entry : tracked) {
            ServerLevel targetLevel = server.getLevel(entry.dimension());
            if (targetLevel == null || !targetLevel.isInWorldBounds(entry.pos())) {
                if (staleEntries == null) staleEntries = new ArrayList<>();
                staleEntries.add(entry);
                continue;
            }
            if (targetLevel.isLoaded(entry.pos())) {
                batch.add(entry);
                if (batch.size() >= maxPerTick) break;
            }
        }
        if (staleEntries != null) {
            for (GlobalPos stale : staleEntries) {
                data.untrackSkyDebris(stale);
            }
        }
        for (GlobalPos entry : batch) {
            ServerLevel targetLevel = server.getLevel(entry.dimension());
            if (targetLevel == null || !targetLevel.isInWorldBounds(entry.pos())) {
                data.untrackSkyDebris(entry);
                continue;
            }
            ZeroGEra.tryCleanDebrisAt(targetLevel, entry.pos(), data);
        }
    }

    private static void tickPlayerGraceAndPassiveDecay(ServerPlayer player, Era currentEra) {
        if (player.tickCount % 20 != 0) {
            return;
        }
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
        PlayerStateAttachment.PlayerStateData updated = state;

        if (updated.respawnGraceTicks() > 0) {
            updated = updated.withRespawnGraceTicks(Math.max(0, updated.respawnGraceTicks() - 20));
        }

        boolean affected = isInAffectedDimension(player);
        String eraPath = currentEra.getId().getPath();

        if (!affected || !"cryo".equals(eraPath)) {
            if (updated.hypothermia() > 0.0f) {
                updated = updated.withHypothermia(Math.max(0.0f, updated.hypothermia() - 10.0f));
            }
        }
        if (!affected || !"scorch".equals(eraPath)) {
            if (updated.heatstroke() > 0.0f) {
                updated = updated.withHeatstroke(Math.max(0.0f, updated.heatstroke() - 12.0f));
            }
        }
        if (!affected || !"emp".equals(eraPath)) {
            if (updated.staticCharge() > 0.0f) {
                updated = updated.withStaticCharge(Math.max(0.0f, updated.staticCharge() - 15.0f));
            }
        }

        if (!updated.equals(state)) {
            PlayerStateAttachment.set(player, updated);
            ModNetwork.syncPlayerState(player);
        }
    }

    private static boolean handleFastForward(ServerLevel overworld, EraSavedData data, List<ServerPlayer> onlinePlayers) {
        List<ServerPlayer> activePlayers = onlinePlayers.stream()
                .filter(p -> !p.isSpectator())
                .toList();

        long dehydratedCount = activePlayers.stream()
                .filter(p -> PlayerStateAttachment.get(p).dehydrated())
                .count();
        int requiredCount = activePlayers.isEmpty() ? Integer.MAX_VALUE
                : Math.max(1, (int) Math.ceil(activePlayers.size() * ServerConfig.getDehydrateFastForwardRatio()));
        boolean quorumReached = !activePlayers.isEmpty() && dehydratedCount >= requiredCount;

        boolean inStable = StableEra.ID.equals(data.getCurrentEraId());
        boolean canFastForwardNow = (!data.isSingleStarMode() || data.isSingleStarTempOverride())
                && (!inStable || ServerConfig.allowDehydrateInStableEra());

        if (data.isFastForwardActive()) {
            if (!quorumReached || !canFastForwardNow) {
                data.setFastForwardTicks(0);
                broadcastMessage(overworld.getServer(),
                        Component.translatable("message.trisolaris_eras.fast_forward_cancelled").withStyle(ChatFormatting.YELLOW));
                ModNetwork.syncWorldToAll(overworld.getServer(), data);
                return false;
            }

            overworld.setDayTime(overworld.getDayTime() + FAST_FORWARD_DAYTIME_STEP);
            int remainingFF = data.getFastForwardTicks() - 1;
            data.setFastForwardTicks(remainingFF);

            if (remainingFF % 10 == 0) {
                for (ServerPlayer player : onlinePlayers) {
                    player.level().playSound(null, player.blockPosition(),
                            SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, 0.35f, 1.15f);
                }
            }

            if (remainingFF <= 0) {
                boolean soloProtected = isSoloProtected(onlinePlayers.size());
                if (data.isSingleStarMode() && data.isSingleStarTempOverride()) {
                    data.setSingleStarTempOverride(false);
                    transitionToEra(overworld, data, StableEra.ID, false, false);
                } else {
                    ResourceLocation targetId = inStable ? data.getNextEraId() : StableEra.ID;
                    transitionToEra(overworld, data, targetId, inStable, false);
                    if (inStable) {
                        // Wake players automatically upon landing in the skipped Chaotic Era so they can immediately react
                        DehydrationManager.rehydrateAllForEraSkip(overworld.getServer());
                    } else if (!soloProtected) {
                        data.addChaosLevel(FAST_FORWARD_CHAOS_PENALTY);
                    }
                }
                broadcastMessage(overworld.getServer(),
                        Component.translatable("message.trisolaris_eras.fast_forward_done").withStyle(ChatFormatting.GOLD));
                syncAllPlayers(overworld.getServer(), data);
            }
            return true;
        }

        if (quorumReached && canFastForwardNow) {
            data.setFastForwardTicks(FAST_FORWARD_DURATION_TICKS);
            broadcastMessage(overworld.getServer(),
                    Component.translatable("message.trisolaris_eras.fast_forward_start").withStyle(ChatFormatting.AQUA));
            ModNetwork.syncWorldToAll(overworld.getServer(), data);
            return true;
        }

        return false;
    }

    public static void transitionToEra(
            ServerLevel overworld,
            EraSavedData data,
            ResourceLocation targetEraId,
            boolean fluctuateChaos,
            boolean silentBroadcast
    ) {
        MinecraftServer server = overworld.getServer();
        ResourceLocation previousId = data.getCurrentEraId();

        EraChangeEvent.Pre pre = new EraChangeEvent.Pre(overworld, previousId, targetEraId);
        if (NeoForge.EVENT_BUS.post(pre).isCanceled()) {
            data.setRemainingTicks(Math.max(200, data.getRemainingTicks()));
            return;
        }

        Era oldEra = EraRegistry.getOrDefault(previousId);
        Era newEra = EraRegistry.getOrDefault(pre.getNewEraId());

        oldEra.onEnd(overworld, data);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
            if (state.dehydrateCooldownEras() > 0) {
                PlayerStateAttachment.set(player, state.withCooldownEras(state.dehydrateCooldownEras() - 1));
            }
        }

        data.setFirstStableEra(false);
        data.setFastForwardTicks(0);
        data.setForecastDecoded(false);
        data.setAstralDecodeProgress(0);
        data.setCurrentEraId(newEra.getId());
        if (StableEra.ID.equals(newEra.getId())) {
            data.setSingleStarTempOverride(false);
        }

        int onlineCount = server.getPlayerList().getPlayers().size();
        boolean soloProtected = isSoloProtected(onlineCount);

        if (fluctuateChaos && !soloProtected && !data.isSingleStarMode()) {
            if (EraRegistry.isChaotic(newEra.getId())) {
                // Wave-climb: +10%..+16% per chaotic shift so multiplayer realistically climbs to the 85% crest
                float delta = 10.0f + overworld.random.nextFloat() * 6.0f;
                data.addChaosLevel(delta);
                if (data.isChaosLockBroken() && data.getChaosLevel() >= 95.0f && !data.isGreatRipActive()) {
                    GreatRipManager.startGreatRip(overworld, data, ServerConfig.getGreatRipDurationTicks());
                }
            } else {
                // Rebound sharply (-15%..-20%) once chaos crests near the natural cap (~80%..85%); gentle trough (-3%..-6%) while climbing
                float peakThreshold = Math.max(20.0f, ServerConfig.getNaturalChaosCap() - 5.0f);
                float drop = (data.getChaosLevel() >= peakThreshold)
                        ? -(15.0f + overworld.random.nextFloat() * 5.0f)
                        : -(3.0f + overworld.random.nextFloat() * 3.0f);
                data.addChaosLevel(drop);
            }
        }

        if (data.isSingleStarMode()) {
            data.setNextEraId(StableEra.ID);
        } else {
            data.setNextEraId(EraRegistry.pickNextEra(newEra.getId(), data.getChaosLevel(), soloProtected, overworld.random));
        }

        int duration = newEra.getDefaultDurationTicks();
        data.setTotalEraTicks(duration);
        data.setRemainingTicks(duration);

        newEra.onStart(overworld, data);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncPlayerEraEffects(player, newEra.getId());
        }

        NeoForge.EVENT_BUS.post(new EraChangeEvent.Post(overworld, previousId, newEra.getId()));

        if (!silentBroadcast) {
            broadcastMessage(server,
                    Component.translatable("message.trisolaris_eras.era_changed", newEra.getDisplayName())
                            .withStyle(ChatFormatting.GOLD));
        }

        syncAllPlayers(server, data);
    }

    public static boolean isAffectedDimension(ServerLevel level) {
        return ServerConfig.isAffectedDimension(level.dimension().location());
    }

    public static boolean isInAffectedDimension(ServerPlayer player) {
        return ServerConfig.isAffectedDimension(player.level().dimension().location());
    }

    public static boolean isSoloProtected(int onlinePlayerCount) {
        return onlinePlayerCount <= ServerConfig.getSoloProtectionThreshold();
    }

    public static void syncPlayerEraEffects(ServerPlayer player, ResourceLocation activeEraId) {
        boolean inAffected = isInAffectedDimension(player);
        for (Era era : EraRegistry.all()) {
            boolean active = inAffected && era.getId().equals(activeEraId);
            era.syncPlayerEffects(player, active);
        }
    }

    public static void syncAllPlayers(MinecraftServer server, EraSavedData data) {
        ModNetwork.syncWorldToAll(server, data);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ModNetwork.syncPlayerState(player);
        }
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel overworld = player.server.overworld();
        EraSavedData data = EraSavedData.get(overworld);

        DehydrationManager.cleanupOnLogin(player);
        syncPlayerEraEffects(player, data.getCurrentEraId());
        ShelterHelper.syncArmorSetBonuses(player, data.getCurrentEraId());
        ModNetwork.syncWorldToPlayer(player, data);
        ModNetwork.syncResearchToPlayer(player, data);
        ModNetwork.syncPlayerState(player);
        ModNetwork.syncZonesToPlayer(player, data);
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel overworld = player.server.overworld();
        EraSavedData data = EraSavedData.get(overworld);

        if (!event.isEndConquered()) {
            PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
            if (state.dehydrated()) {
                DehydrationManager.removeMarkerEntity(player.server, state.markerEntityUuid().orElse(null));
            }
            PlayerStateAttachment.set(player, state.resetOnRespawn());
        }

        syncPlayerEraEffects(player, data.getCurrentEraId());
        ShelterHelper.syncArmorSetBonuses(player, data.getCurrentEraId());
        ModNetwork.syncWorldToPlayer(player, data);
        ModNetwork.syncPlayerState(player);
        ModNetwork.syncZonesToPlayer(player, data);
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel overworld = player.server.overworld();
        EraSavedData data = EraSavedData.get(overworld);

        // Prevent cross-dimension anchor teleport glitches if a dehydrated player changes dimensions
        if (PlayerStateAttachment.get(player).dehydrated()) {
            DehydrationManager.rehydrate(player, DehydrationManager.WakeReason.LOGOUT_CLEANUP);
        }

        syncPlayerEraEffects(player, data.getCurrentEraId());
        ShelterHelper.syncArmorSetBonuses(player, data.getCurrentEraId());
        ModNetwork.syncWorldToPlayer(player, data);
        ModNetwork.syncPlayerState(player);
        ModNetwork.syncZonesToPlayer(player, data);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DehydrationManager.cleanupOnLogout(player);
    }

    public static void broadcastMessage(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }
}
