package com.trisolaris.network;

import com.trisolaris.client.ClientEraState;
import com.trisolaris.client.ClientPacketHandlers;
import com.trisolaris.client.ClientResearchState;
import com.trisolaris.client.ClientZoneState;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.PlayerStateAttachment;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.ShelterHelper;
import com.trisolaris.feature.endgame.StellarManipulatorBlockEntity;
import com.trisolaris.feature.outpost.AutoMaintainerBlockEntity;
import com.trisolaris.feature.outpost.OutpostMinerBlockEntity;
import com.trisolaris.feature.research.ResearchLabMenu;
import com.trisolaris.feature.research.ResearchManager;
import com.trisolaris.feature.research.ResearchNode;
import com.trisolaris.feature.survival.ShelterCoreBlockEntity;
import com.trisolaris.feature.survival.ThermalCompressorBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "6";

    private ModNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);

        // S2C
        registrar.playToClient(EraSyncPayload.TYPE, EraSyncPayload.STREAM_CODEC, ModNetwork::handleEraSync);
        registrar.playToClient(PlayerStateSyncPayload.TYPE, PlayerStateSyncPayload.STREAM_CODEC, ModNetwork::handlePlayerStateSync);
        registrar.playToClient(AlmanacSnapshotPayload.TYPE, AlmanacSnapshotPayload.STREAM_CODEC, ModNetwork::handleAlmanacSnapshot);
        registrar.playToClient(ResearchSyncPayload.TYPE, ResearchSyncPayload.STREAM_CODEC, ModNetwork::handleResearchSync);
        registrar.playToClient(ZoneSyncPayload.TYPE, ZoneSyncPayload.STREAM_CODEC, ModNetwork::handleZoneSync);

        // C2S
        registrar.playToServer(OutpostActionPayload.TYPE, OutpostActionPayload.STREAM_CODEC, ModNetwork::handleOutpostAction);
        registrar.playToServer(MachineTogglePayload.TYPE, MachineTogglePayload.STREAM_CODEC, ModNetwork::handleMachineToggle);
        registrar.playToServer(AlmanacBroadcastPayload.TYPE, AlmanacBroadcastPayload.STREAM_CODEC, ModNetwork::handleAlmanacBroadcast);
        registrar.playToServer(ResearchSelectPayload.TYPE, ResearchSelectPayload.STREAM_CODEC, ModNetwork::handleResearchSelect);
        registrar.playToServer(StellarControlPayload.TYPE, StellarControlPayload.STREAM_CODEC, ModNetwork::handleStellarControl);
        registrar.playToServer(ToggleAegisNightVisionPayload.TYPE, ToggleAegisNightVisionPayload.STREAM_CODEC, ModNetwork::handleToggleAegisNightVision);
    }

    private static void handleEraSync(EraSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientEraState.updateWorld(
                payload.currentEraId(), payload.nextEraId(), payload.remainingTicks(), payload.totalEraTicks(),
                payload.chaosLevel(), payload.fastForwardActive(), payload.singleStarMode(),
                payload.singleStarTempOverride(), payload.chaosLockBroken(), payload.greatRipActive(),
                payload.forecastDecoded(), payload.soloProtected(), payload.chaosTelemetryUnlocked(),
                payload.lastChaosDelta(), payload.outpostAlertCount(), payload.totalFlops(),
                payload.astralDecodeProgress(), payload.calendarPrecision(), payload.nextDurationClass()
        ));
    }

    private static void handlePlayerStateSync(PlayerStateSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientEraState.updatePlayer(
                payload.hypothermia(), payload.heatstroke(), payload.staticCharge(),
                payload.respawnGraceTicks(), payload.dehydrated(), payload.dehydrateCooldownEras()
        ));
    }

    private static void handleAlmanacSnapshot(AlmanacSnapshotPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketHandlers.openAlmanac(payload));
    }

    private static void handleResearchSync(ResearchSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientResearchState.update(payload));
    }

    private static void handleZoneSync(ZoneSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientZoneState.update(payload.dimension(), payload.zones()));
    }

    private static void handleOutpostAction(OutpostActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 81.0) return;
            if (sp.serverLevel().getBlockEntity(payload.pos()) instanceof OutpostMinerBlockEntity miner) {
                if (payload.action() == OutpostActionPayload.ACTION_RENAME) {
                    miner.setStationName(payload.text());
                } else if (payload.action() == OutpostActionPayload.ACTION_TOGGLE_OVERCLOCK) {
                    boolean nextState = !miner.isOverclocked();
                    if (nextState && !sp.isCreative()) {
                        EraSavedData data = EraSavedData.get(sp.server.overworld());
                        if (!data.isResearchUnlocked(OutpostMinerBlockEntity.RES_OUTPOST_TELEMETRY)) {
                            sp.sendSystemMessage(Component.translatable("message.trisolaris_eras.overclock_locked")
                                    .withStyle(ChatFormatting.RED));
                            return;
                        }
                    }
                    miner.setOverclocked(nextState);
                }
            }
        });
    }

    private static void handleMachineToggle(MachineTogglePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 81.0) return;
            var be = sp.serverLevel().getBlockEntity(payload.pos());
            if (payload.toggleType() == MachineTogglePayload.TOGGLE_MAINTAINER_ENABLED && be instanceof AutoMaintainerBlockEntity am) {
                am.toggleEnabled();
            } else if (payload.toggleType() == MachineTogglePayload.TOGGLE_THERMAL_MODE && be instanceof ThermalCompressorBlockEntity tc) {
                tc.toggleMode();
            } else if (payload.toggleType() == MachineTogglePayload.TOGGLE_SHELTER_PREVIEW && be instanceof ShelterCoreBlockEntity sc) {
                sc.toggleBoundaryPreview();
            }
        });
    }

    private static void handleAlmanacBroadcast(AlmanacBroadcastPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            ServerLevel overworld = sp.server.overworld();
            EraSavedData data = EraSavedData.get(overworld);
            EraSavedData.OutpostRecord rec = data.getOutposts().get(payload.outpostPos());
            if (rec != null) {
                EraManager.broadcastMessage(sp.server, Component.translatable(
                        "message.trisolaris_eras.outpost_coord_broadcast",
                        rec.name, rec.pos.getX(), rec.pos.getY(), rec.pos.getZ(), rec.fault.displayName()
                ).withStyle(ChatFormatting.AQUA));
            }
        });
    }

    private static void handleResearchSelect(ResearchSelectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (!(sp.containerMenu instanceof ResearchLabMenu menu) || !menu.stillValid(sp)) return;
            ServerLevel overworld = sp.server.overworld();
            EraSavedData data = EraSavedData.get(overworld);
            ResearchManager.startResearch(overworld, data, payload.nodeId());
        });
    }

    private static void handleStellarControl(StellarControlPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 81.0) return;
            if (sp.serverLevel().getBlockEntity(payload.pos()) instanceof StellarManipulatorBlockEntity sm) {
                switch (payload.action()) {
                    case StellarControlPayload.ACTION_TUNE_ERA -> sm.handleTuneEra(sp, payload.targetEraId());
                    case StellarControlPayload.ACTION_SINGLE_STAR -> sm.handleTransformSingleStar(sp);
                    case StellarControlPayload.ACTION_BREAK_LOCK -> sm.handleBreakChaosLock(sp);
                }
            }
        });
    }

    private static void handleToggleAegisNightVision(ToggleAegisNightVisionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (!ShelterHelper.hasFullAegisSet(sp)) return;
            PlayerStateAttachment.PlayerStateData current = PlayerStateAttachment.get(sp);
            boolean next = !current.aegisNightVision();
            PlayerStateAttachment.set(sp, current.withAegisNightVision(next));
            EraSavedData data = EraSavedData.get(sp.server.overworld());
            ShelterHelper.syncArmorSetBonuses(sp, data.getCurrentEraId());
            sp.displayClientMessage(
                    Component.translatable(next
                                    ? "message.trisolaris_eras.aegis_night_vision.on"
                                    : "message.trisolaris_eras.aegis_night_vision.off")
                            .withStyle(next ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                    true
            );
        });
    }

    private static void sendToPlayerSafe(ServerPlayer player, CustomPacketPayload payload) {
        if (player == null || player.connection == null || !player.connection.hasChannel(payload.type())) {
            return;
        }
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void sendAlmanacSnapshot(ServerPlayer player, EraSavedData data) {
        List<AlmanacSnapshotPayload.OutpostSummary> list = new ArrayList<>();
        for (EraSavedData.OutpostRecord rec : data.getOutposts().values()) {
            list.add(new AlmanacSnapshotPayload.OutpostSummary(
                    rec.pos, rec.name, rec.crystalItemId, rec.fault.id(), rec.overclocked
            ));
        }
        String activeNameKey = "";
        if (data.getActiveResearchId() != null) {
            activeNameKey = ResearchManager.getNode(data.getActiveResearchId())
                    .map(ResearchNode::nameKey)
                    .orElse("research." + data.getActiveResearchId().getNamespace() + "." + data.getActiveResearchId().getPath() + ".name");
        }
        sendToPlayerSafe(player, new AlmanacSnapshotPayload(
                list,
                data.getActiveRackCount(),
                data.getActiveSupercomputerCount(),
                data.getTotalFlops(),
                activeNameKey,
                ResearchManager.computeOverallPercent(data),
                data.getUnlockedResearch().size(),
                Math.max(1, ResearchManager.getAllNodes().size())
        ));
    }

    private static ResearchSyncPayload buildResearchPayload(EraSavedData data) {
        return new ResearchSyncPayload(
                new ArrayList<>(ResearchManager.getAllNodes()),
                new HashSet<>(data.getUnlockedResearch()),
                data.getActiveResearchId() != null ? data.getActiveResearchId().toString() : "",
                data.getActiveMatrixSubmitted().clone(),
                data.getActiveComputeProgress()
        );
    }

    public static void syncResearchToPlayer(ServerPlayer player, EraSavedData data) {
        sendToPlayerSafe(player, buildResearchPayload(data));
    }

    public static void syncResearchToAll(MinecraftServer server, EraSavedData data) {
        ResearchSyncPayload payload = buildResearchPayload(data);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendToPlayerSafe(player, payload);
        }
    }

    private static EraSyncPayload buildEraPayload(MinecraftServer server, EraSavedData data) {
        int online = server.getPlayerList().getPlayers().size();
        boolean telemetryUnlocked = !ServerConfig.requireOrreryForChaosHud() || data.hasActiveOrrery();
        return new EraSyncPayload(
                data.getCurrentEraId(), data.getNextEraId(), data.getRemainingTicks(), data.getTotalEraTicks(),
                data.getChaosLevel(), data.isFastForwardActive(), data.isSingleStarMode(),
                data.isSingleStarTempOverride(), data.isChaosLockBroken(), data.isGreatRipActive(),
                data.isForecastVisible(), EraManager.isSoloProtected(online), telemetryUnlocked,
                data.getLastChaosDelta(), data.getOutpostAlertCount(), data.getTotalFlops(),
                data.getAstralDecodeProgress(), EraSavedData.computeCalendarPrecision(data),
                EraSavedData.computeNextDurationClass(data)
        );
    }

    public static void syncZonesToPlayer(ServerPlayer player, EraSavedData data) {
        var dim = player.level().dimension().location();
        String dimStr = dim.toString();
        List<ZoneSyncPayload.ZoneEntry> entries = new ArrayList<>();
        for (EraSavedData.ShelterZoneRecord z : data.getShelterZones().values()) {
            if (z.active && z.dimension.equals(dimStr)) {
                entries.add(new ZoneSyncPayload.ZoneEntry(z.pos, z.radius, ZoneSyncPayload.KIND_SHELTER));
            }
        }
        for (EraSavedData.ThermalZoneRecord z : data.getThermalZones().values()) {
            if (z.active && z.dimension.equals(dimStr)) {
                entries.add(new ZoneSyncPayload.ZoneEntry(z.pos, z.radius,
                        z.heatingMode ? ZoneSyncPayload.KIND_THERMAL_HEAT : ZoneSyncPayload.KIND_THERMAL_COOL));
            }
        }
        for (EraSavedData.MaintainerZoneRecord z : data.getMaintainerZones().values()) {
            if (z.active && z.dimension.equals(dimStr)) {
                entries.add(new ZoneSyncPayload.ZoneEntry(z.pos, z.radius, ZoneSyncPayload.KIND_MAINTAINER));
            }
        }
        ServerLevel pLevel = player.serverLevel();
        for (net.minecraft.core.GlobalPos gp : data.getStellarManipulators()) {
            if (gp.dimension().location().equals(dim)) {
                if (pLevel.isLoaded(gp.pos()) && pLevel.getBlockEntity(gp.pos()) instanceof StellarManipulatorBlockEntity sm
                        && sm.isMultiblockFormed()) {
                    continue; // Already complete — no missing blueprint boxes to show
                }
                entries.add(new ZoneSyncPayload.ZoneEntry(gp.pos(), 3, ZoneSyncPayload.KIND_STELLAR_BLUEPRINT));
            }
        }
        sendToPlayerSafe(player, new ZoneSyncPayload(dim, entries));
    }

    public static void syncWorldToPlayer(ServerPlayer player, EraSavedData data) {
        sendToPlayerSafe(player, buildEraPayload(player.server, data));
    }

    public static void syncWorldToAll(MinecraftServer server, EraSavedData data) {
        EraSyncPayload payload = buildEraPayload(server, data);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendToPlayerSafe(player, payload);
        }
    }

    public static void syncPlayerState(ServerPlayer player) {
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
        sendToPlayerSafe(player, new PlayerStateSyncPayload(
                state.hypothermia(), state.heatstroke(), state.staticCharge(),
                state.respawnGraceTicks(), state.dehydrated(), state.dehydrateCooldownEras()
        ));
    }
}
