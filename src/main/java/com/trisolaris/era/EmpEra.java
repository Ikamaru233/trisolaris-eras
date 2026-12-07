package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.Era;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.PlayerStateAttachment;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModItems;
import com.trisolaris.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

/**
 * EMP Surge Era: high-frequency dry lightning storms.
 * Wearing #metallic_armor without #insulated_armor accumulates static charge and attracts lightning.
 * Ender Pearl landings scatter unpredictably.
 */
public final class EmpEra implements Era {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "emp");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("era.trisolaris_eras.emp");
    }

    @Override
    public int getDefaultDurationTicks() {
        return ServerConfig.getEmpEraDurationTicks();
    }

    @Override
    public void onStart(ServerLevel level, EraSavedData data) {
    }

    @Override
    public void onWorldTick(ServerLevel level, EraSavedData data) {
        // High-frequency ambient dry lightning near players (every 6 seconds)
        if (level.getGameTime() % 120 != 0) {
            return;
        }
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (!EraManager.isInAffectedDimension(player)) continue;
            ServerLevel pLevel = player.serverLevel();
            if (pLevel.random.nextFloat() < 0.45f) {
                int dx = (pLevel.random.nextBoolean() ? 1 : -1) * (14 + pLevel.random.nextInt(26));
                int dz = (pLevel.random.nextBoolean() ? 1 : -1) * (14 + pLevel.random.nextInt(26));
                int x = player.blockPosition().getX() + dx;
                int z = player.blockPosition().getZ() + dz;
                BlockPos probe = new BlockPos(x, player.blockPosition().getY(), z);
                if (!pLevel.isLoaded(probe)) continue;
                int y = pLevel.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                BlockPos strikePos = new BlockPos(x, y, z);
                if (data.isInsideActiveShelter(pLevel.dimension().location(), strikePos)) continue;

                spawnDryLightning(pLevel, strikePos, true);
                if (pLevel.random.nextFloat() < 0.22f) {
                    pLevel.addFreshEntity(new ItemEntity(pLevel, strikePos.getX() + 0.5, strikePos.getY() + 0.5, strikePos.getZ() + 0.5,
                            new ItemStack(ModItems.THUNDER_AMBER.get())));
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
            if (state.staticCharge() > 0.0f) {
                PlayerStateAttachment.set(player, state.withStaticCharge(Math.max(0.0f, state.staticCharge() - 20.0f)));
                ModNetwork.syncPlayerState(player);
            }
            return;
        }

        boolean metallic = ShelterHelper.hasArmorTag(player, ModTags.Items.METALLIC_ARMOR);
        boolean insulated = ShelterHelper.hasArmorTag(player, ModTags.Items.INSULATED_ARMOR)
                || ShelterHelper.hasFullAegisSet(player);
        boolean charging = metallic && !insulated && level.canSeeSky(player.blockPosition());

        float oldStatic = state.staticCharge();
        float newStatic = charging
                ? Math.min(100.0f, oldStatic + 12.5f)
                : Math.max(0.0f, oldStatic - 15.0f);

        if (newStatic >= 100.0f) {
            spawnDryLightning(level, player.blockPosition(), false);
            newStatic = 0.0f;
            if (level.random.nextFloat() < 0.35f) {
                level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(),
                        new ItemStack(ModItems.THUNDER_AMBER.get())));
            }
        }

        if (Float.compare(oldStatic, newStatic) != 0) {
            PlayerStateAttachment.set(player, state.withStaticCharge(newStatic));
            ModNetwork.syncPlayerState(player);
        }
    }

    @Override
    public void onEnd(ServerLevel level, EraSavedData data) {
    }

    private static void spawnDryLightning(ServerLevel level, BlockPos pos, boolean visualOnly) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            bolt.setVisualOnly(visualOnly);
            level.addFreshEntity(bolt);
        }
    }

    /**
     * Scatters Ender Pearl landing targets randomly during EMP Surge Era.
     */
    public static void onEnderPearlTeleport(EntityTeleportEvent.EnderPearl event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !EraManager.isAffectedDimension(level)) {
            return;
        }
        EraSavedData data = EraSavedData.get(level.getServer().overworld());
        if (!ID.equals(data.getCurrentEraId())) {
            return;
        }
        double offsetX = (level.random.nextDouble() - 0.5) * 28.0;
        double offsetZ = (level.random.nextDouble() - 0.5) * 28.0;
        event.setTargetX(event.getTargetX() + offsetX);
        event.setTargetZ(event.getTargetZ() + offsetZ);
    }
}
