package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.Era;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.PlayerStateAttachment;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

public final class ScorchEra implements Era {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "scorch");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("era.trisolaris_eras.scorch");
    }

    @Override
    public int getDefaultDurationTicks() {
        return ServerConfig.getScorchEraDurationTicks();
    }

    @Override
    public void onStart(ServerLevel level, EraSavedData data) {
    }

    @Override
    public void onWorldTick(ServerLevel level, EraSavedData data) {
        // Perpetual scorching high noon: pull afternoon smoothly back to zenith, or rapidly sweep night -> midday (6000)
        long dayTime = level.getDayTime();
        long timeOfDay = Math.floorMod(dayTime, 24000L);
        if (timeOfDay < 4000L || timeOfDay > 8500L) {
            level.setDayTime(dayTime + 120L);
        } else if (timeOfDay < 5940L) {
            level.setDayTime(dayTime + 20L);
        } else if (timeOfDay > 6060L) {
            level.setDayTime(dayTime - 20L);
        } else if (level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)) {
            // Gently hold sun at noon while keeping total world time advancing
            level.setDayTime(dayTime - 1L);
        }
    }

    @Override
    public void onPlayerTick(ServerPlayer player, EraSavedData data) {
        if (player.tickCount % 20 != 0) {
            return;
        }

        ServerLevel level = player.serverLevel();
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);

        if (ShelterHelper.isPlayerExempt(player, data) || player.isInWaterRainOrBubble()) {
            if (state.heatstroke() > 0.0f) {
                PlayerStateAttachment.set(player, state.withHeatstroke(Math.max(0.0f, state.heatstroke() - 12.0f)));
                ModNetwork.syncPlayerState(player);
            }
            return;
        }

        boolean protectedByRoofOrGear = ShelterHelper.hasGreenhouseOrRoofAbove(level, player.blockPosition())
                || ShelterHelper.hasArmorTag(player, ModTags.Items.COOLING_ARMOR)
                || ShelterHelper.hasFullAegisSet(player)
                || data.isInsideActiveThermalZone(level.dimension().location(), player.blockPosition(), false);

        boolean scorching = !protectedByRoofOrGear && !ShelterHelper.tryUseCoolingPack(player);

        float oldHeat = state.heatstroke();
        float newHeat = scorching
                ? Math.min(100.0f, oldHeat + 7.5f)
                : Math.max(0.0f, oldHeat - 12.0f);

        if (Float.compare(oldHeat, newHeat) != 0) {
            PlayerStateAttachment.set(player, state.withHeatstroke(newHeat));
            ModNetwork.syncPlayerState(player);
        }

        if (newHeat >= 60.0f) {
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 45, 0, true, false, true));
        }

        if (newHeat >= 100.0f) {
            player.igniteForSeconds(3.5f);
            player.hurt(level.damageSources().onFire(), 2.0f);
        }
    }

    @Override
    public void onEnd(ServerLevel level, EraSavedData data) {
    }

    /**
     * Blocks daytime sky-exposed crop growth during Triple-Sun Scorch unless inside a glass greenhouse or active Shelter Core.
     */
    public static void onCropGrowPre(CropGrowEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !EraManager.isAffectedDimension(level)) {
            return;
        }
        ServerLevel overworld = level.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        if (!ID.equals(data.getCurrentEraId())) {
            return;
        }
        BlockPos pos = event.getPos();
        if (ShelterHelper.hasGreenhouseOrRoofAbove(level, pos)
                || data.isInsideActiveShelter(level.dimension().location(), pos)) {
            return;
        }

        // NeoForge 1.21.1 strict CropGrowEvent.Pre.Result API
        event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);

        // Slight chance (8%) for exposed crop to wither under scorching triple sun
        if (level.random.nextFloat() < 0.08f) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }
}
