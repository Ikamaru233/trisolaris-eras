package com.trisolaris.feature.rip;

import com.mojang.math.Transformation;
import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.event.GreatRipFissureEvent;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.ShelterHelper;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModItems;
import com.trisolaris.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Time-sliced Great Rip cataclysm engine.
 * Strictly capped at {@link ServerConfig#getGreatRipBlocksPerTick()} blocks per tick,
 * unconditionally skips ALL BlockEntities, End Portal Frames, #rip_immune, indestructible blocks,
 * and active Shelter Core zones, and spawns sampled BlockDisplay debris capped at <= 150 live entities.
 */
public final class GreatRipManager {
    private static final int MAX_LIVE_DISPLAYS = 150;
    private static final int DISPLAY_LIFETIME_TICKS = 45;
    private static final int MAX_VISUAL_SPAWNS_PER_TICK = 3;
    private static final ResourceLocation RESEARCH_ROCHE =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "roche_harvesting");

    private static final ArrayDeque<RipTask> RIP_QUEUE = new ArrayDeque<>();
    private static final List<FlyingDisplay> LIVE_DISPLAYS = new ArrayList<>();

    private record RipTask(ServerLevel level, BlockPos pos, boolean isBottomLayer) {
    }

    private static final class FlyingDisplay {
        final ServerLevel level;
        final UUID entityUuid;
        final Vec3 velocity;
        int age;

        FlyingDisplay(ServerLevel level, UUID entityUuid, Vec3 velocity) {
            this.level = level;
            this.entityUuid = entityUuid;
            this.velocity = velocity;
            this.age = 0;
        }
    }

    private GreatRipManager() {
    }

    public static void startGreatRip(ServerLevel overworld, EraSavedData data, int durationTicks) {
        data.setGreatRipTicks(Math.max(200, durationTicks));
        EraManager.broadcastMessage(overworld.getServer(),
                Component.translatable("message.trisolaris_eras.great_rip_start").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        ModNetwork.syncWorldToAll(overworld.getServer(), data);
    }

    public static void stopGreatRip(ServerLevel overworld, EraSavedData data, boolean reboundChaos) {
        boolean wasActive = data.isGreatRipActive();
        data.setGreatRipTicks(0);
        RIP_QUEUE.clear();
        clearAllDisplays();
        if (wasActive && reboundChaos) {
            data.addChaosLevel(-20.0f);
            EraManager.broadcastMessage(overworld.getServer(),
                    Component.translatable("message.trisolaris_eras.great_rip_end").withStyle(ChatFormatting.GOLD));
        }
        ModNetwork.syncWorldToAll(overworld.getServer(), data);
    }

    public static void onServerStopping() {
        RIP_QUEUE.clear();
        clearAllDisplays();
    }

    public static void tick(ServerLevel overworld, EraSavedData data) {
        tickFlyingDisplays();

        if (!data.isGreatRipActive()) {
            return;
        }

        int remaining = data.getGreatRipTicks() - 1;
        if (remaining <= 0) {
            // Keep greatRipTicks > 0 until stopGreatRip checks wasActive so chaos rebound & broadcast fire reliably!
            stopGreatRip(overworld, data, true);
            return;
        }
        data.setGreatRipTicks(remaining);

        long gameTime = overworld.getGameTime();

        // Periodically enqueue dramatic 5x5 jagged fissure canyons near exposed players outside shelters
        if (gameTime % 12 == 0 && RIP_QUEUE.size() < 600) {
            enqueueFissureNearPlayers(overworld, data);
        }

        // Time-sliced block ripping: strictly <= greatRipBlocksPerTick (default 60)
        int budget = ServerConfig.getGreatRipBlocksPerTick();
        int visualSpawns = 0;
        boolean doubledRoche = data.isResearchUnlocked(RESEARCH_ROCHE);

        for (int i = 0; i < budget && !RIP_QUEUE.isEmpty(); i++) {
            RipTask task = RIP_QUEUE.poll();
            if (task == null) break;
            ServerLevel level = task.level;
            BlockPos pos = task.pos;

            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!canSafelyRip(level, pos, state, data)) continue;

            if (task.isBottomLayer && level.random.nextFloat() < 0.08f && level.getBlockState(pos.below()).isSolid()) {
                level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
            } else {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }

            // Sample up to 3 blocks/tick into animated BlockDisplay flying toward giant sun
            if (visualSpawns < MAX_VISUAL_SPAWNS_PER_TICK && LIVE_DISPLAYS.size() < MAX_LIVE_DISPLAYS) {
                spawnFlyingBlockDisplay(level, pos, state);
                visualSpawns++;
            }

            // Condense Roche Shards at the exposed bottom of fissures
            if (task.isBottomLayer && level.random.nextFloat() < (doubledRoche ? 0.26f : 0.14f)) {
                int count = doubledRoche ? 2 : 1;
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        new ItemStack(ModItems.ROCHE_SHARD.get(), count)));
            }
        }

        // Intense seismic rumble & tidal upward pull with lateral wind shear on exposed players without Gravity Boots
        if (gameTime % 25 == 0) {
            for (ServerPlayer player : overworld.getServer().getPlayerList().getPlayers()) {
                if (!EraManager.isInAffectedDimension(player)) continue;
                ServerLevel pLevel = player.serverLevel();
                if (gameTime % 50 == 0) {
                    pLevel.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.AMBIENT, 0.45f, 0.40f);
                }

                if (!ShelterHelper.isPlayerExempt(player, data)
                        && !ShelterHelper.wearsGravityBoots(player)
                        && pLevel.canSeeSky(player.blockPosition())) {
                    double shearX = (pLevel.random.nextDouble() - 0.5) * 0.42;
                    double shearZ = (pLevel.random.nextDouble() - 0.5) * 0.42;
                    player.push(shearX, 0.72, shearZ);
                    player.hurtMarked = true;
                }
            }
        }
    }

    private static void enqueueFissureNearPlayers(ServerLevel overworld, EraSavedData data) {
        for (ServerPlayer player : overworld.getServer().getPlayerList().getPlayers()) {
            if (!EraManager.isInAffectedDimension(player)) continue;
            ServerLevel pLevel = player.serverLevel();
            // Pick a point 24..64 blocks away from the player to keep immediate footing safer
            double angle = pLevel.random.nextDouble() * Math.PI * 2.0;
            double dist = 24.0 + pLevel.random.nextDouble() * 40.0;
            int cx = player.blockPosition().getX() + (int) Math.round(Math.cos(angle) * dist);
            int cz = player.blockPosition().getZ() + (int) Math.round(Math.sin(angle) * dist);
            BlockPos probe = new BlockPos(cx, player.blockPosition().getY(), cz);
            if (!pLevel.isLoaded(probe)) continue;

            int topY = pLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1;
            int depth = 8 + pLevel.random.nextInt(7);
            int bottomY = Math.max(pLevel.getMinBuildHeight() + 5, topY - depth);

            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    // Jagged organic canyon silhouette: skip far corners randomly
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    if ((Math.abs(dx) == 2 || Math.abs(dz) == 2) && pLevel.random.nextFloat() < 0.35f) continue;
                    int colBottom = bottomY + ((Math.abs(dx) == 2 || Math.abs(dz) == 2) ? 2 : 0);
                    for (int y = topY; y >= colBottom; y--) {
                        BlockPos target = new BlockPos(cx + dx, y, cz + dz);
                        RIP_QUEUE.add(new RipTask(pLevel, target, y == colBottom));
                    }
                }
            }
        }
    }

    public static boolean canSafelyRip(ServerLevel level, BlockPos pos, BlockState state, EraSavedData data) {
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        // Unconditionally protect ALL BlockEntities (chests, machines, spawners, AE2 drives)
        if (level.getBlockEntity(pos) != null) {
            return false;
        }
        // Unconditionally protect End Portal Frames, #rip_immune, and unbreakable blocks
        if (state.is(Blocks.END_PORTAL_FRAME)
                || state.is(ModTags.Blocks.RIP_IMMUNE)
                || state.getDestroySpeed(level, pos) < 0.0f) {
            return false;
        }
        // Protect active Shelter Core zones
        if (data.isInsideActiveShelter(level.dimension().location(), pos)) {
            return false;
        }
        // Allow third-party mods / claims to cancel via public event
        GreatRipFissureEvent.Pre pre = new GreatRipFissureEvent.Pre(level, pos, state);
        return !NeoForge.EVENT_BUS.post(pre).isCanceled();
    }

    private static void spawnFlyingBlockDisplay(ServerLevel level, BlockPos pos, BlockState state) {
        Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level);
        if (display == null) return;
        display.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0.0f, 0.0f);
        display.setNoGravity(true);
        display.setBlockState(state);
        display.setViewRange(2.0f);
        display.setTransformationInterpolationDuration(4);
        display.setPosRotInterpolationDuration(3);
        display.setTransformation(new Transformation(
                new Vector3f(-0.5f, -0.5f, -0.5f),
                new Quaternionf(),
                new Vector3f(1.0f, 1.0f, 1.0f),
                new Quaternionf()
        ));
        level.addFreshEntity(display);

        Vec3 vel = new Vec3(
                (level.random.nextDouble() - 0.5) * 0.25,
                0.45 + level.random.nextDouble() * 0.45,
                (level.random.nextDouble() - 0.5) * 0.25
        );
        LIVE_DISPLAYS.add(new FlyingDisplay(level, display.getUUID(), vel));
    }

    private static void tickFlyingDisplays() {
        Iterator<FlyingDisplay> it = LIVE_DISPLAYS.iterator();
        while (it.hasNext()) {
            FlyingDisplay fd = it.next();
            fd.age++;
            Entity e = fd.level.getEntity(fd.entityUuid);
            if (!(e instanceof Display.BlockDisplay display) || !display.isAlive()) {
                it.remove();
                continue;
            }
            if (fd.age >= DISPLAY_LIFETIME_TICKS) {
                fd.level.sendParticles(ParticleTypes.FLAME, display.getX(), display.getY(), display.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
                display.discard();
                it.remove();
                continue;
            }
            // Spiral upward acceleration toward the giant sun
            double nextX = display.getX() + fd.velocity.x;
            double nextY = display.getY() + fd.velocity.y * (1.0 + fd.age * 0.04);
            double nextZ = display.getZ() + fd.velocity.z;
            display.setPos(nextX, nextY, nextZ);

            if (fd.age % 4 == 0) {
                float angle = fd.age * 0.28f;
                float scale = Math.max(0.25f, 1.0f - (fd.age / (float) DISPLAY_LIFETIME_TICKS) * 0.65f);
                Quaternionf rot = new Quaternionf().rotationXYZ(angle, angle * 0.7f, angle * 0.4f);
                display.setTransformation(new Transformation(
                        new Vector3f(-0.5f * scale, -0.5f * scale, -0.5f * scale),
                        rot,
                        new Vector3f(scale, scale, scale),
                        new Quaternionf()
                ));
                display.setTransformationInterpolationDelay(0);
            }
        }
    }

    public static void clearAllDisplays() {
        for (FlyingDisplay fd : LIVE_DISPLAYS) {
            Entity e = fd.level.getEntity(fd.entityUuid);
            if (e != null) e.discard();
        }
        LIVE_DISPLAYS.clear();
    }
}
