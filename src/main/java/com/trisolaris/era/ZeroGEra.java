package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.Era;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ZeroGEra implements Era {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "zero_g");

    private static final ResourceLocation GRAVITY_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "zero_g_gravity");
    private static final ResourceLocation BOOTS_STABILIZE_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "gravity_boots_stabilize");
    private static final ResourceLocation SAFE_FALL_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "zero_g_safe_fall");
    private static final ResourceLocation RES_GRAVITY_ANCHOR =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "gravity_anchoring");

    private final Set<UUID> spawnedDebrisForPlayers = new HashSet<>();

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("era.trisolaris_eras.zero_g");
    }

    @Override
    public int getDefaultDurationTicks() {
        return ServerConfig.getZeroGEraDurationTicks();
    }

    @Override
    public void onStart(ServerLevel level, EraSavedData data) {
        spawnedDebrisForPlayers.clear();
    }

    @Override
    public void onWorldTick(ServerLevel level, EraSavedData data) {
        long gameTime = level.getGameTime();

        // 1. Visual descending beacon column under sky-debris loot barrels (longDistance=true so ground players 100+ blocks below see them!)
        if (gameTime % 20 == 0 && !data.getSkyDebrisPositions().isEmpty()) {
            int beacons = 0;
            for (GlobalPos gp : data.getSkyDebrisPositions()) {
                if (beacons >= 6) break;
                ServerLevel targetLevel = level.getServer().getLevel(gp.dimension());
                if (targetLevel != null && targetLevel.isLoaded(gp.pos()) && targetLevel.getBlockState(gp.pos()).is(Blocks.BARREL)) {
                    double bx = gp.pos().getX() + 0.5;
                    double bz = gp.pos().getZ() + 0.5;
                    for (ServerPlayer sp : targetLevel.players()) {
                        if (sp.distanceToSqr(bx, sp.getY(), bz) <= 180.0 * 180.0) {
                            for (int dy = 2; dy <= 54; dy += 6) {
                                targetLevel.sendParticles(sp, ParticleTypes.END_ROD, true,
                                        bx, gp.pos().getY() - dy, bz,
                                        1, 0.25, 0.4, 0.25, 0.01);
                            }
                        }
                    }
                    beacons++;
                }
            }
        }

        // 2. Float loose dropped items slightly upward in Zero-G near online players
        if (gameTime % 10 == 0) {
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                if (!EraManager.isInAffectedDimension(player)) continue;
                ServerLevel pLevel = player.serverLevel();
                AABB box = player.getBoundingBox().inflate(18.0);
                for (ItemEntity item : pLevel.getEntitiesOfClass(ItemEntity.class, box)) {
                    if (!item.isNoGravity() && item.getDeltaMovement().y < 0.06) {
                        item.setDeltaMovement(item.getDeltaMovement().x * 0.96, item.getDeltaMovement().y + 0.055, item.getDeltaMovement().z * 0.96);
                    }
                }
            }
        }

        // 3. Spawn 3D floating sky ruin structures at Y=175..215 above players (once per player per era)
        if (gameTime % 100 != 0) {
            return;
        }
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (!EraManager.isInAffectedDimension(player)) continue;
            if (spawnedDebrisForPlayers.contains(player.getUUID())) continue;

            ServerLevel pLevel = player.serverLevel();
            int ox = player.blockPosition().getX() + pLevel.random.nextInt(49) - 24;
            int oz = player.blockPosition().getZ() + pLevel.random.nextInt(49) - 24;
            int oy = 175 + pLevel.random.nextInt(41);
            BlockPos center = new BlockPos(ox, oy, oz);
            if (!pLevel.isLoaded(center) || !pLevel.isInWorldBounds(center.above(3)) || !pLevel.isInWorldBounds(center.below(5))) {
                continue;
            }

            if (spawnDebrisStructure(pLevel, center, data)) {
                spawnedDebrisForPlayers.add(player.getUUID());
            }
        }
    }

    private static boolean placeIfEmpty(ServerLevel level, BlockPos pos, BlockState state, List<BlockPos> placed) {
        if (level.isLoaded(pos) && level.isInWorldBounds(pos) && level.isEmptyBlock(pos)) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            placed.add(pos.immutable());
            return true;
        }
        return false;
    }

    private static void fillLootBarrel(ServerLevel level, BlockPos barrelPos, List<BlockPos> placed, int bonusRoll) {
        if (placeIfEmpty(level, barrelPos, Blocks.BARREL.defaultBlockState(), placed)) {
            if (level.getBlockEntity(barrelPos) instanceof BarrelBlockEntity barrel) {
                barrel.setItem(0, new ItemStack(ModItems.STARDUST_CORE.get(), 2 + bonusRoll + level.random.nextInt(3)));
                barrel.setItem(1, new ItemStack(ModItems.ASTRAL_FRAGMENT.get(), 1 + level.random.nextInt(3)));
                barrel.setChanged();
            }
        }
    }

    private static boolean spawnDebrisStructure(ServerLevel level, BlockPos center, EraSavedData data) {
        List<BlockPos> placed = new ArrayList<>();
        int variant = level.random.nextInt(3);

        if (variant == 0) {
            // Variant 0: Wreckage Spire — stepped hull + hanging chains + iron bar antenna + loot barrel
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int manhattan = Math.abs(dx) + Math.abs(dz);
                    if (manhattan > 3) continue;
                    Block b = (dx == 0 && dz == 0) ? Blocks.AMETHYST_BLOCK
                            : (manhattan == 3 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
                    placeIfEmpty(level, center.offset(dx, 0, dz), b.defaultBlockState(), placed);
                    if (manhattan <= 1) {
                        placeIfEmpty(level, center.offset(dx, -1, dz), Blocks.COBBLED_DEEPSLATE.defaultBlockState(), placed);
                    }
                }
            }
            placeIfEmpty(level, center.below(2), Blocks.AMETHYST_BLOCK.defaultBlockState(), placed);
            // Hanging chains + lanterns
            int[][] corners = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}};
            for (int[] c : corners) {
                int chainLen = 2 + level.random.nextInt(3);
                for (int k = 1; k <= chainLen; k++) {
                    placeIfEmpty(level, center.offset(c[0], -k, c[1]), Blocks.CHAIN.defaultBlockState(), placed);
                }
                placeIfEmpty(level, center.offset(c[0], -(chainLen + 1), c[1]),
                        Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), placed);
            }
            // Iron bar telemetry mast
            placeIfEmpty(level, center.offset(1, 1, 1), Blocks.IRON_BARS.defaultBlockState(), placed);
            placeIfEmpty(level, center.offset(1, 2, 1), Blocks.IRON_BARS.defaultBlockState(), placed);
            placeIfEmpty(level, center.offset(1, 3, 1), Blocks.LIGHTNING_ROD.defaultBlockState(), placed);
            fillLootBarrel(level, center.above(), placed, 1);
        } else if (variant == 1) {
            // Variant 1: Amethyst Meteoroid Core — 3D craggy asteroid shell with exposed amethyst crystal veins
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        int d2 = dx * dx + dy * dy * 2 + dz * dz;
                        if (d2 > 5 || (dx == 0 && dy == 1 && dz == 0)) continue;
                        Block b = (d2 <= 1 || level.random.nextFloat() < 0.25f)
                                ? Blocks.AMETHYST_BLOCK
                                : (level.random.nextBoolean() ? Blocks.COBBLED_DEEPSLATE : Blocks.COBBLESTONE);
                        placeIfEmpty(level, center.offset(dx, dy, dz), b.defaultBlockState(), placed);
                    }
                }
            }
            placeIfEmpty(level, center.offset(1, 2, 0), Blocks.AMETHYST_CLUSTER.defaultBlockState(), placed);
            placeIfEmpty(level, center.offset(-1, 2, 0), Blocks.AMETHYST_CLUSTER.defaultBlockState(), placed);
            placeIfEmpty(level, center.below(2), Blocks.CHAIN.defaultBlockState(), placed);
            placeIfEmpty(level, center.below(3),
                    Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), placed);
            fillLootBarrel(level, center.above(), placed, 1);
        } else {
            // Variant 2: Chained Supply Pod — industrial frame + iron bar cage + twin dangling chains + rich barrel
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Block b = (dx == 0 && dz == 0) ? Blocks.AMETHYST_BLOCK : Blocks.DEEPSLATE_TILES;
                    placeIfEmpty(level, center.offset(dx, 0, dz), b.defaultBlockState(), placed);
                    placeIfEmpty(level, center.offset(dx, 2, dz), Blocks.DEEPSLATE_TILES.defaultBlockState(), placed);
                }
            }
            int[][] posts = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
            for (int[] p : posts) {
                placeIfEmpty(level, center.offset(p[0], 1, p[1]), Blocks.IRON_BARS.defaultBlockState(), placed);
                placeIfEmpty(level, center.offset(p[0], -1, p[1]), Blocks.CHAIN.defaultBlockState(), placed);
                placeIfEmpty(level, center.offset(p[0], -2, p[1]), Blocks.CHAIN.defaultBlockState(), placed);
            }
            placeIfEmpty(level, center.above(3), Blocks.LANTERN.defaultBlockState(), placed);
            fillLootBarrel(level, center.above(), placed, 2);
        }

        if (!placed.isEmpty()) {
            data.trackSkyDebris(level.dimension(), placed);
            return true;
        }
        return false;
    }

    public static boolean isDebrisBlock(BlockState state) {
        return state.is(Blocks.AMETHYST_BLOCK)
                || state.is(Blocks.AMETHYST_CLUSTER)
                || state.is(Blocks.DEEPSLATE_TILES)
                || state.is(Blocks.COBBLED_DEEPSLATE)
                || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.CHAIN)
                || state.is(Blocks.IRON_BARS)
                || state.is(Blocks.LIGHTNING_ROD)
                || state.is(Blocks.LANTERN)
                || state.is(Blocks.BARREL);
    }

    /**
     * Safely removes a single tracked sky-debris block if its chunk is loaded and it still matches a debris block.
     * Player-replaced blocks are left intact and simply untracked. Out-of-bounds entries are pruned immediately.
     */
    public static boolean tryCleanDebrisAt(ServerLevel level, BlockPos pos, EraSavedData data) {
        if (!level.isInWorldBounds(pos)) {
            data.untrackSkyDebris(level.dimension(), pos);
            return true;
        }
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (isDebrisBlock(state)) {
            if (state.is(Blocks.BARREL) && level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel) {
                barrel.clearContent();
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        data.untrackSkyDebris(level.dimension(), pos);
        return true;
    }

    /**
     * Untrack a sky-debris coordinate as soon as a player mines it, so any block the player later
     * places there (even a Barrel or Cobblestone) will never be wiped when Zero-G ends.
     */
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        EraSavedData data = EraSavedData.get(level.getServer().overworld());
        if (!data.getSkyDebrisPositions().isEmpty()) {
            data.untrackSkyDebris(level.dimension(), event.getPos());
        }
    }

    /**
     * Untrack sky-debris coordinates destroyed by explosions so subsequent player builds there remain safe.
     */
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        EraSavedData data = EraSavedData.get(level.getServer().overworld());
        if (data.getSkyDebrisPositions().isEmpty()) {
            return;
        }
        for (BlockPos pos : event.getAffectedBlocks()) {
            data.untrackSkyDebris(level.dimension(), pos);
        }
    }

    @Override
    public void onPlayerTick(ServerPlayer player, EraSavedData data) {
        if (player.tickCount % 20 == 0) {
            syncPlayerEffects(player, true);
        }
        // Periodic low-gravity tidal drift pulse every 8 seconds on exposed players without Gravity Boots / Aegis Suit
        if (player.tickCount % 160 == 0
                && !ShelterHelper.isPlayerExempt(player, data)
                && !ShelterHelper.wearsGravityBoots(player)
                && player.serverLevel().canSeeSky(player.blockPosition())) {
            var rng = player.serverLevel().random;
            player.push((rng.nextDouble() - 0.5) * 0.28, 0.34, (rng.nextDouble() - 0.5) * 0.28);
            player.hurtMarked = true;
        }
    }

    @Override
    public void onEnd(ServerLevel level, EraSavedData data) {
        // Safely clean currently loaded sky debris across affected dimensions; unloaded entries remain tracked
        // and are lazily cleaned by EraManager.onLevelTick once their chunks load outside Zero-G.
        EraManager.cleanSkyDebrisSlice(level, data, 64);
        spawnedDebrisForPlayers.clear();
    }

    @Override
    public void onServerStopping() {
        spawnedDebrisForPlayers.clear();
    }

    @Override
    public void syncPlayerEffects(ServerPlayer player, boolean active) {
        boolean hasBoots = active && ShelterHelper.wearsGravityBoots(player);
        boolean anchored = hasBoots && EraSavedData.get(player.server.overworld()).isResearchUnlocked(RES_GRAVITY_ANCHOR);

        AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
        if (gravity != null) {
            gravity.removeModifier(GRAVITY_MODIFIER_ID);
            gravity.removeModifier(BOOTS_STABILIZE_MODIFIER_ID);
            if (active && !anchored) {
                // Base Zero-G is -0.75 gravity; Gravity Boots stabilize to -0.25; Gravity Anchoring research locks boots to full 1.0G stability!
                double amount = hasBoots ? -0.25 : -0.75;
                gravity.addTransientModifier(new AttributeModifier(
                        GRAVITY_MODIFIER_ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }

        AttributeInstance knockbackRes = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockbackRes != null) {
            knockbackRes.removeModifier(BOOTS_STABILIZE_MODIFIER_ID);
            if (anchored) {
                knockbackRes.addTransientModifier(new AttributeModifier(
                        BOOTS_STABILIZE_MODIFIER_ID, 0.5, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        AttributeInstance safeFall = player.getAttribute(Attributes.SAFE_FALL_DISTANCE);
        if (safeFall != null) {
            safeFall.removeModifier(SAFE_FALL_MODIFIER_ID);
            if (active) {
                safeFall.addTransientModifier(new AttributeModifier(
                        SAFE_FALL_MODIFIER_ID, 20.0, AttributeModifier.Operation.ADD_VALUE));
            }
        }
    }
}
