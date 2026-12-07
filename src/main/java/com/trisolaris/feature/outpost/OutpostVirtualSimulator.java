package com.trisolaris.feature.outpost;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.CryoEra;
import com.trisolaris.era.EclipseEra;
import com.trisolaris.era.EmpEra;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.EraRegistry;
import com.trisolaris.era.ScorchEra;
import com.trisolaris.era.ZeroGEra;
import com.trisolaris.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * O(1) virtual 1Hz simulator for Outpost Miners residing in unloaded remote chunks.
 * Ensures cross-biome remote outposts continue mining and triggering HUD/Almanac fault alerts
 * even while players are far away at their main base.
 */
public final class OutpostVirtualSimulator {
    private static final int MAX_PENDING_CRYSTALS = 576; // 9 full stacks
    private static final ResourceLocation RES_CRYO_HARD = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "cryo_hardening");
    private static final ResourceLocation RES_CORONA_SHIELD = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "corona_shielding");
    private static final ResourceLocation RES_GRAVITY_ANCHOR = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "gravity_anchoring");
    private static final ResourceLocation RES_EMP_HARD = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "emp_hardening");
    private static final ResourceLocation RES_ROCHE = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "roche_harvesting");

    private OutpostVirtualSimulator() {
    }

    public static void tickUnloadedOutposts(ServerLevel overworld, EraSavedData data) {
        if (data.getOutposts().isEmpty()) {
            return;
        }
        long now = overworld.getGameTime();
        ResourceLocation eraId = data.getCurrentEraId();
        boolean chaotic = EraRegistry.isChaotic(eraId);
        double baseCycleSec = Math.max(3.0, ServerConfig.getOutpostBaseCycleTicks() / 20.0);
        boolean alertChanged = false;

        for (EraSavedData.OutpostRecord rec : data.getOutposts().values()) {
            // Skip outposts whose chunk is currently loaded (handled physically by BlockEntity)
            if (now - rec.lastLoadedTick <= 45) {
                continue;
            }
            if (rec.fault.isFaulted()) {
                continue;
            }

            // Virtual fault roll during Chaotic Eras (only inside affected dimensions)
            if (chaotic) {
                ResourceLocation dim = ResourceLocation.tryParse(rec.dimension);
                if (dim != null && ServerConfig.isAffectedDimension(dim)) {
                    boolean sheltered = data.isMinerProtectedByShelter(dim, rec.pos);
                    boolean autoMaintained = data.isMinerProtectedByAutoMaintainer(dim, rec.pos);
                    boolean thermalProtected = (CryoEra.ID.equals(eraId) && data.isInsideActiveThermalZone(dim, rec.pos, true))
                            || (ScorchEra.ID.equals(eraId) && data.isInsideActiveThermalZone(dim, rec.pos, false));

                    if (!sheltered && !autoMaintained && !thermalProtected) {
                        double p = ServerConfig.getOutpostFaultChancePerMinute() / 60.0;
                        if (rec.tier == 2) p *= 0.65;
                        else if (rec.tier >= 3) p *= 0.25;
                        if (rec.overclocked) p *= 2.0;
                        if (CryoEra.ID.equals(eraId) && data.isResearchUnlocked(RES_CRYO_HARD)) p *= 0.55;
                        if (ScorchEra.ID.equals(eraId) && data.isResearchUnlocked(RES_CORONA_SHIELD)) p *= 0.55;
                        boolean immune = ((ZeroGEra.ID.equals(eraId) || EclipseEra.ID.equals(eraId)) && data.isResearchUnlocked(RES_GRAVITY_ANCHOR))
                                || (EmpEra.ID.equals(eraId) && data.isResearchUnlocked(RES_EMP_HARD));

                        if (!immune && overworld.random.nextDouble() < p) {
                            rec.fault = OutpostMinerBlockEntity.faultForEra(eraId);
                            data.setDirty();
                            alertChanged = true;
                            EraManager.broadcastMessage(overworld.getServer(),
                                    Component.translatable("message.trisolaris_eras.outpost_alert",
                                            rec.name, rec.pos.getX(), rec.pos.getY(), rec.pos.getZ(), rec.fault.displayName())
                                            .withStyle(ChatFormatting.RED));
                            continue;
                        }
                    }
                }
            }

            // Virtual crystal production (probabilistic O(1) yield matching physical tier, speed & research bonuses)
            if (rec.pendingCrystals < MAX_PENDING_CRYSTALS) {
                double tierMult = switch (rec.tier) {
                    case 2 -> 2.0;
                    case 3 -> 4.0;
                    default -> 1.0;
                };
                double mult = tierMult * (rec.hasBaseBonus ? 1.5 : 1.0) * (rec.overclocked ? 2.5 : 1.0);
                double yieldChancePerSec = mult / baseCycleSec;
                if (overworld.random.nextDouble() < yieldChancePerSec) {
                    int add = 1;
                    if (rec.crystalItemId.endsWith(":frost_core_crystal")
                            && data.isResearchUnlocked(RES_CRYO_HARD)
                            && overworld.random.nextFloat() < 0.25f) {
                        add++;
                    } else if (rec.crystalItemId.endsWith(":thunder_amber")
                            && data.isResearchUnlocked(RES_EMP_HARD)
                            && overworld.random.nextFloat() < 0.35f) {
                        add++;
                    }
                    rec.pendingCrystals = Math.min(MAX_PENDING_CRYSTALS, rec.pendingCrystals + add);
                    if (rec.pendingRoche < MAX_PENDING_CRYSTALS) {
                        int tierRocheBonus = rec.tier >= 3 ? 1 : 0;
                        if (data.isGreatRipActive()) {
                            int rAdd = (data.isResearchUnlocked(RES_ROCHE) ? 2 : 1) + tierRocheBonus;
                            rec.pendingRoche = Math.min(MAX_PENDING_CRYSTALS, rec.pendingRoche + rAdd);
                        } else if (rec.pos.getY() <= -48 && rec.overclocked && chaotic
                                && overworld.random.nextFloat() < (data.isResearchUnlocked(RES_ROCHE) ? 0.55f : 0.28f)) {
                            rec.pendingRoche = Math.min(MAX_PENDING_CRYSTALS, rec.pendingRoche + 1 + tierRocheBonus);
                        }
                    }
                    data.setDirty();
                }
            }
        }

        if (alertChanged) {
            ModNetwork.syncWorldToAll(overworld.getServer(), data);
        }
    }
}
