package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.Era;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.PlayerStateAttachment;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModBlocks;
import com.trisolaris.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public final class CryoEra implements Era {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "cryo");
    private static final int HEAT_SEARCH_RADIUS = 5;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("era.trisolaris_eras.cryo");
    }

    @Override
    public int getDefaultDurationTicks() {
        return ServerConfig.getCryoEraDurationTicks();
    }

    @Override
    public void onStart(ServerLevel level, EraSavedData data) {
    }

    @Override
    public void onWorldTick(ServerLevel level, EraSavedData data) {
        // Freeze exposed surface lava into BrittleObsidianBlock (fast 2Hz + 4-way chain freeze)
        // and freeze exposed surface water sources into Ice!
        if (level.getGameTime() % 10 != 0) {
            return;
        }
        BlockPos[] horizontal = { BlockPos.ZERO.north(), BlockPos.ZERO.south(), BlockPos.ZERO.east(), BlockPos.ZERO.west() };
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (!EraManager.isInAffectedDimension(player)) continue;
            ServerLevel pLevel = player.serverLevel();
            BlockPos center = player.blockPosition();
            int frozenLava = 0;
            int frozenWater = 0;
            for (int attempt = 0; attempt < 32 && (frozenLava < 14 || frozenWater < 6); attempt++) {
                int dx = pLevel.random.nextInt(41) - 20;
                int dz = pLevel.random.nextInt(41) - 20;
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                BlockPos probe = new BlockPos(x, center.getY(), z);
                if (!pLevel.isLoaded(probe)) continue;
                int surfaceY = pLevel.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                BlockPos surfPos = new BlockPos(x, surfaceY, z);
                BlockState st = pLevel.getBlockState(surfPos);
                if (frozenLava < 14 && st.is(Blocks.LAVA) && st.getFluidState().isSource() && pLevel.canSeeSky(surfPos.above())) {
                    pLevel.setBlock(surfPos, ModBlocks.BRITTLE_OBSIDIAN.get().defaultBlockState(), Block.UPDATE_ALL);
                    data.trackBrittleObsidian(pLevel.dimension(), surfPos);
                    frozenLava++;
                    // Chain-freeze immediate exposed lava neighbors so lava lakes visibly crust over within seconds
                    for (BlockPos dir : horizontal) {
                        if (frozenLava >= 14) break;
                        BlockPos nb = surfPos.offset(dir);
                        if (pLevel.isLoaded(nb)) {
                            BlockState nbState = pLevel.getBlockState(nb);
                            if (nbState.is(Blocks.LAVA) && nbState.getFluidState().isSource() && pLevel.canSeeSky(nb.above())) {
                                pLevel.setBlock(nb, ModBlocks.BRITTLE_OBSIDIAN.get().defaultBlockState(), Block.UPDATE_ALL);
                                data.trackBrittleObsidian(pLevel.dimension(), nb);
                                frozenLava++;
                            }
                        }
                    }
                } else if (frozenWater < 6 && st.is(Blocks.WATER) && st.getFluidState().isSource() && pLevel.canSeeSky(surfPos.above())) {
                    pLevel.setBlock(surfPos, Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
                    frozenWater++;
                }
            }
        }
    }

    @Override
    public void onPlayerTick(ServerPlayer player, EraSavedData data) {
        if (player.tickCount % 20 != 0) {
            return;
        }

        ServerLevel level = player.serverLevel();
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);

        if (ShelterHelper.isPlayerExempt(player, data)) {
            if (state.hypothermia() > 0.0f) {
                PlayerStateAttachment.set(player, state.withHypothermia(Math.max(0.0f, state.hypothermia() - 12.0f)));
                ModNetwork.syncPlayerState(player);
            }
            return;
        }

        boolean protectedByGearOrZone = ShelterHelper.hasArmorTag(player, ModTags.Items.THERMAL_ARMOR)
                || ShelterHelper.hasFullAegisSet(player)
                || data.isInsideActiveThermalZone(level.dimension().location(), player.blockPosition(), true)
                || ShelterHelper.hasHeatSourceNearby(level, player.blockPosition(), HEAT_SEARCH_RADIUS);

        boolean exposed = level.canSeeSky(player.blockPosition());
        boolean freezing = exposed && !protectedByGearOrZone && !ShelterHelper.tryUsePocketWarmer(player);

        float oldHypo = state.hypothermia();
        float newHypo = freezing
                ? Math.min(100.0f, oldHypo + 8.5f)
                : Math.max(0.0f, oldHypo - 10.0f);

        if (Float.compare(oldHypo, newHypo) != 0) {
            PlayerStateAttachment.set(player, state.withHypothermia(newHypo));
            ModNetwork.syncPlayerState(player);
        }

        if (newHypo >= 50.0f) {
            int slowAmp = newHypo >= 80.0f ? 1 : 0;
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, slowAmp, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 45, 0, true, false, true));
        }

        if (newHypo >= 100.0f) {
            player.hurt(level.damageSources().freeze(), 2.0f);
        }
    }

    @Override
    public void onEnd(ServerLevel level, EraSavedData data) {
    }
}
