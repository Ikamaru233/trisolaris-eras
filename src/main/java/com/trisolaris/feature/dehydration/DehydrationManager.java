package com.trisolaris.feature.dehydration;

import com.trisolaris.data.PlayerStateAttachment;
import com.trisolaris.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Manages player dehydration hibernation, ArmorStand dry-fiber roll markers,
 * water-bucket/splash-water revival, sneak force-wake anti-deadlock, and logout cleanup.
 */
public final class DehydrationManager {
    public static final String MARKER_TAG = "trisolaris_dehydrated_marker";
    public static final String OWNER_UUID_KEY = "TrisolarisOwner";

    private static final int SNEAK_WAKE_REQUIRED_TICKS = 60; // 3 seconds
    private static final int FORCED_WAKE_WEAKNESS_TICKS = 600; // 30 seconds
    private static final double SPLASH_WATER_RADIUS = 3.0;

    public enum WakeReason {
        WATER,
        FORCED_SNEAK,
        STABLE_ERA,
        ERA_SKIP,
        COMMAND,
        LOGOUT_CLEANUP
    }

    private DehydrationManager() {
    }

    public static boolean tryDehydrate(ServerPlayer player) {
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);

        com.trisolaris.data.EraSavedData worldData = com.trisolaris.data.EraSavedData.get(player.server.overworld());
        boolean inStable = com.trisolaris.era.StableEra.ID.equals(worldData.getCurrentEraId());
        if (inStable && (!com.trisolaris.config.ServerConfig.allowDehydrateInStableEra() || worldData.isSingleStarMode())) {
            player.sendSystemMessage(Component.translatable("message.trisolaris_eras.dehydrate_stable_block")
                    .withStyle(ChatFormatting.YELLOW));
            return false;
        }

        if (state.dehydrated()) {
            return false;
        }

        if (player.isSpectator() || !player.isAlive() || player.isSleeping()) {
            return false;
        }

        if (player.isPassenger() || player.isVehicle()) {
            player.sendSystemMessage(Component.translatable("message.trisolaris_eras.dehydrate_mounted_block")
                    .withStyle(ChatFormatting.YELLOW));
            return false;
        }

        if (player.isInWater() || player.isUnderWater()) {
            player.sendSystemMessage(Component.translatable("message.trisolaris_eras.dehydrate_water_block")
                    .withStyle(ChatFormatting.YELLOW));
            return false;
        }

        if (state.dehydrateCooldownEras() > 0) {
            player.sendSystemMessage(Component.translatable("message.trisolaris_eras.dehydrate_cooldown", state.dehydrateCooldownEras())
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        ServerLevel level = player.serverLevel();
        ArmorStand marker = EntityType.ARMOR_STAND.create(level);
        if (marker == null) {
            return false;
        }

        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();

        marker.moveTo(x, y, z, player.getYRot(), 0.0f);
        marker.setNoGravity(true);
        marker.setInvulnerable(true);
        marker.setNoBasePlate(true);
        marker.setShowArms(false);
        marker.setCustomName(Component.translatable("message.trisolaris_eras.dehydrated_marker", player.getName()));
        marker.setCustomNameVisible(true);
        marker.addTag(MARKER_TAG);
        marker.getPersistentData().putUUID(OWNER_UUID_KEY, player.getUUID());
        // Visual representation using vanilla Hay Block (zero custom 3D models)
        marker.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.HAY_BLOCK));

        String dimId = level.dimension().location().toString();
        PlayerStateAttachment.set(player, state.withDehydrated(marker.getUUID(), dimId, x, y, z));

        if (!level.addFreshEntity(marker)) {
            PlayerStateAttachment.set(player, state);
            return false;
        }

        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 10, true, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, true, false, false));

        level.playSound(null, player.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.9f, 0.85f);
        player.sendSystemMessage(Component.translatable("message.trisolaris_eras.dehydrate_success")
                .withStyle(ChatFormatting.AQUA));

        ModNetwork.syncPlayerState(player);
        return true;
    }

    public static void tickPlayer(ServerPlayer player) {
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
        if (!state.dehydrated()) {
            return;
        }

        // Cleanly exit dehydration if player switched to spectator or changed dimension away from anchor
        String currentDim = player.level().dimension().location().toString();
        if (player.isSpectator()
                || (state.hasAnchor() && !state.anchorDimension().isEmpty() && !state.anchorDimension().equals(currentDim))) {
            rehydrate(player, WakeReason.LOGOUT_CLEANUP);
            return;
        }
        if (player.isPassenger()) {
            player.stopRiding();
        }

        // Freeze hunger depletion
        player.getFoodData().setExhaustion(0.0f);

        // Lock movement & hide player body inside the fiber roll marker
        if (player.tickCount % 10 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 10, true, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, true, false, false));
        }

        // Anchor position to prevent walking/knockback displacement while allowing <=0.35 vertical slab/stair settle
        if (state.hasAnchor()) {
            double dx = player.getX() - state.anchorX();
            double dy = player.getY() - state.anchorY();
            double dz = player.getZ() - state.anchorZ();
            boolean verticalExceeded = Math.abs(dy) > 0.35;
            double effectiveDistSq = dx * dx + dz * dz + (verticalExceeded ? dy * dy : 0.0);
            if (verticalExceeded || effectiveDistSq > 0.25) {
                player.teleportTo(state.anchorX(), state.anchorY(), state.anchorZ());
            }
            if (player.getDeltaMovement().lengthSqr() > 1.0E-4) {
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
            }
        }

        // Server-side anti-deadlock: hold Sneak for 60 ticks (3 seconds) to force wake with Weakness I
        if (player.isShiftKeyDown()) {
            int nextSneakTicks = state.sneakWakeTicks() + 1;
            if (nextSneakTicks >= SNEAK_WAKE_REQUIRED_TICKS) {
                rehydrate(player, WakeReason.FORCED_SNEAK);
                return;
            }
            PlayerStateAttachment.set(player, state.withSneakWakeTicks(nextSneakTicks));
            if (nextSneakTicks % 5 == 0) {
                int pct = Math.min(100, (nextSneakTicks * 100) / SNEAK_WAKE_REQUIRED_TICKS);
                player.displayClientMessage(
                        Component.translatable("message.trisolaris_eras.sneak_wake_progress", pct)
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
        } else if (state.sneakWakeTicks() > 0) {
            PlayerStateAttachment.set(player, state.withSneakWakeTicks(0));
        }
    }

    public static boolean rehydrate(ServerPlayer player, WakeReason reason) {
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
        if (!state.dehydrated()) {
            return false;
        }

        removeMarkerEntity(player.server, state.markerEntityUuid().orElse(null));

        int newCooldown = switch (reason) {
            case WATER, FORCED_SNEAK -> 1;
            case STABLE_ERA, ERA_SKIP, COMMAND -> 0;
            case LOGOUT_CLEANUP -> state.dehydrateCooldownEras();
        };

        PlayerStateAttachment.set(player, state.withRehydrated(newCooldown));

        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.removeEffect(MobEffects.INVISIBILITY);

        switch (reason) {
            case WATER -> {
                player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.0f, 1.0f);
                player.sendSystemMessage(Component.translatable("message.trisolaris_eras.rehydrated")
                        .withStyle(ChatFormatting.GREEN));
            }
            case FORCED_SNEAK -> {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, FORCED_WAKE_WEAKNESS_TICKS, 0, false, true, true));
                player.level().playSound(null, player.blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.9f, 0.9f);
                player.sendSystemMessage(Component.translatable("message.trisolaris_eras.rehydrated_forced")
                        .withStyle(ChatFormatting.YELLOW));
            }
            case STABLE_ERA -> {
                player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.7f, 1.1f);
                player.sendSystemMessage(Component.translatable("message.trisolaris_eras.rehydrated_stable")
                        .withStyle(ChatFormatting.GREEN));
            }
            case ERA_SKIP -> {
                player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.7f, 1.15f);
                player.sendSystemMessage(Component.translatable("message.trisolaris_eras.rehydrated_era_skip")
                        .withStyle(ChatFormatting.AQUA));
            }
            case COMMAND, LOGOUT_CLEANUP -> {
                // Command caller sends its own message; logout needs no chat message.
            }
        }

        ModNetwork.syncPlayerState(player);
        return true;
    }

    public static void rehydrateAllForStableEra(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (PlayerStateAttachment.get(player).dehydrated()) {
                rehydrate(player, WakeReason.STABLE_ERA);
            }
        }
    }

    public static void rehydrateAllForEraSkip(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (PlayerStateAttachment.get(player).dehydrated()) {
                rehydrate(player, WakeReason.ERA_SKIP);
            }
        }
    }

    public static void cleanupOnLogout(ServerPlayer player) {
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
        if (state.dehydrated()) {
            rehydrate(player, WakeReason.LOGOUT_CLEANUP);
        }
    }

    public static void cleanupOnLogin(ServerPlayer player) {
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
        if (state.dehydrated()) {
            removeMarkerEntity(player.server, state.markerEntityUuid().orElse(null));
            PlayerStateAttachment.set(player, state.withRehydrated(state.dehydrateCooldownEras()));
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            player.removeEffect(MobEffects.INVISIBILITY);
        }
    }

    public static void removeMarkerEntity(MinecraftServer server, @Nullable UUID markerUuid) {
        if (markerUuid == null) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(markerUuid);
            if (entity != null) {
                entity.discard();
                return;
            }
        }
    }

    /**
     * Purges orphaned invulnerable dehydration ArmorStand markers left behind after an unclean server crash
     * or chunk unload whenever their owner is offline, no longer dehydrated, or bound to a different marker UUID.
     */
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(event.getEntity() instanceof ArmorStand stand) || !stand.getTags().contains(MARKER_TAG)) {
            return;
        }
        serverLevel.getServer().execute(() -> {
            if (stand.isRemoved() || !stand.isAlive()) {
                return;
            }
            if (!stand.getPersistentData().hasUUID(OWNER_UUID_KEY)) {
                stand.discard();
                return;
            }
            UUID ownerUuid = stand.getPersistentData().getUUID(OWNER_UUID_KEY);
            ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerUuid);
            if (owner == null) {
                stand.discard();
                return;
            }
            PlayerStateAttachment.PlayerStateData ownerState = PlayerStateAttachment.get(owner);
            boolean matchesOwner = ownerState.dehydrated()
                    && stand.getUUID().equals(ownerState.markerEntityUuid().orElse(null));
            if (!matchesOwner) {
                stand.discard();
            }
        });
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        // Block dehydrated players from dealing damage via melee/projectiles while invulnerable
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && PlayerStateAttachment.get(attacker).dehydrated()) {
            event.setCanceled(true);
            return;
        }

        if (event.getEntity() instanceof ServerPlayer player) {
            if (PlayerStateAttachment.get(player).dehydrated()
                    && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                event.setCanceled(true);
            }
            return;
        }

        if (event.getEntity() instanceof ArmorStand stand && stand.getTags().contains(MARKER_TAG)) {
            event.setCanceled(true);
        }
    }

    public static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && PlayerStateAttachment.get(sp).dehydrated()) {
            event.setCanceled(true);
        }
    }

    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer sp && PlayerStateAttachment.get(sp).dehydrated()) {
            event.setCanceled(true);
        }
    }

    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer sp && PlayerStateAttachment.get(sp).dehydrated()) {
            event.setCanceled(true);
        }
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer sp && PlayerStateAttachment.get(sp).dehydrated()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer sp && PlayerStateAttachment.get(sp).dehydrated()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer sp && PlayerStateAttachment.get(sp).dehydrated()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        Entity target = event.getTarget();
        ItemStack stack = event.getItemStack();
        boolean isMarker = target instanceof ArmorStand stand && stand.getTags().contains(MARKER_TAG);

        if (isMarker) {
            if (stack.is(Items.WATER_BUCKET)) {
                handleWaterBucketRevive(event.getEntity(), target, stack, event);
            } else {
                // Prevent stripping equipment from the marker ArmorStand.
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
            }
            return;
        }

        if (target instanceof ServerPlayer targetPlayer
                && PlayerStateAttachment.get(targetPlayer).dehydrated()
                && stack.is(Items.WATER_BUCKET)) {
            handleWaterBucketRevive(event.getEntity(), targetPlayer, stack, event);
        }
    }

    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getEntity() instanceof ServerPlayer sp && PlayerStateAttachment.get(sp).dehydrated()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        Entity target = event.getTarget();
        if (!(target instanceof ArmorStand stand) || !stand.getTags().contains(MARKER_TAG)) {
            return;
        }

        ItemStack stack = event.getItemStack();
        if (stack.is(Items.WATER_BUCKET)) {
            if (!event.getLevel().isClientSide) {
                ServerPlayer owner = resolveMarkerOwner(stand);
                if (owner != null && rehydrate(owner, WakeReason.WATER)) {
                    consumeWaterBucket(event.getEntity(), event.getHand(), stack);
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        } else {
            // Block ArmorStand armor/head swapping.
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    private static void handleWaterBucketRevive(
            Player actor,
            Entity target,
            ItemStack stack,
            PlayerInteractEvent.EntityInteract event
    ) {
        if (!event.getLevel().isClientSide) {
            ServerPlayer dehydratedPlayer = null;
            if (target instanceof ServerPlayer sp) {
                dehydratedPlayer = sp;
            } else if (target instanceof ArmorStand stand) {
                dehydratedPlayer = resolveMarkerOwner(stand);
            }

            if (dehydratedPlayer != null && rehydrate(dehydratedPlayer, WakeReason.WATER)) {
                consumeWaterBucket(actor, event.getHand(), stack);
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    private static void consumeWaterBucket(Player actor, InteractionHand hand, ItemStack stack) {
        if (!actor.getAbilities().instabuild && stack.is(Items.WATER_BUCKET)) {
            actor.setItemInHand(hand, new ItemStack(Items.BUCKET));
        }
    }

    @Nullable
    private static ServerPlayer resolveMarkerOwner(ArmorStand stand) {
        if (!(stand.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        if (!stand.getPersistentData().hasUUID(OWNER_UUID_KEY)) {
            return null;
        }
        UUID ownerUuid = stand.getPersistentData().getUUID(OWNER_UUID_KEY);
        return serverLevel.getServer().getPlayerList().getPlayer(ownerUuid);
    }

    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion potion) || potion.level().isClientSide) {
            return;
        }

        PotionContents contents = potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (!contents.is(Potions.WATER)) {
            return;
        }

        if (!(potion.level() instanceof ServerLevel level)) {
            return;
        }

        Vec3 hitPos = event.getRayTraceResult().getLocation();
        AABB area = new AABB(
                hitPos.x - SPLASH_WATER_RADIUS,
                hitPos.y - SPLASH_WATER_RADIUS,
                hitPos.z - SPLASH_WATER_RADIUS,
                hitPos.x + SPLASH_WATER_RADIUS,
                hitPos.y + SPLASH_WATER_RADIUS,
                hitPos.z + SPLASH_WATER_RADIUS
        );

        Set<UUID> revived = new HashSet<>();

        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, area)) {
            if (PlayerStateAttachment.get(sp).dehydrated() && revived.add(sp.getUUID())) {
                rehydrate(sp, WakeReason.WATER);
            }
        }

        for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class, area, s -> s.getTags().contains(MARKER_TAG))) {
            ServerPlayer owner = resolveMarkerOwner(stand);
            if (owner != null && PlayerStateAttachment.get(owner).dehydrated() && revived.add(owner.getUUID())) {
                rehydrate(owner, WakeReason.WATER);
            }
        }
    }
}
