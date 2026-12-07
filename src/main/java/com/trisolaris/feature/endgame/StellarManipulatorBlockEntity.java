package com.trisolaris.feature.endgame;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.ModEnergyStorage;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.EraRegistry;
import com.trisolaris.era.StableEra;
import com.trisolaris.feature.rip.GreatRipManager;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModBlockEntities;
import com.trisolaris.registry.ModBlocks;
import com.trisolaris.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class StellarManipulatorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int ENERGY_CAPACITY = 10_000_000;
    public static final int COST_TUNE_FE = 500_000;
    public static final int COST_TUNE_MATRIX = 2;
    public static final int COST_BREAK_LOCK_FE = 2_000_000;
    public static final int COST_BREAK_LOCK_MATRIX = 8;
    public static final int COST_SINGLE_STAR_FE = 5_000_000;
    public static final int COST_SINGLE_STAR_MATRIX = 16;

    /**
     * 16 structural Orbital Coil Frame offsets forming the 3x3x3 Stellar Manipulator resonance chassis:
     * 8 blocks surrounding y=0 + 4 corner pillars rising at y=+1 and y=+2.
     */
    public static final java.util.List<BlockPos> MULTIBLOCK_FRAME_OFFSETS = java.util.List.of(
            // Base 3x3 ring at y=0 (excluding center)
            new BlockPos(-1, 0, -1), new BlockPos(0, 0, -1), new BlockPos(1, 0, -1),
            new BlockPos(-1, 0, 0),                           new BlockPos(1, 0, 0),
            new BlockPos(-1, 0, 1),  new BlockPos(0, 0, 1),  new BlockPos(1, 0, 1),
            // 4 corner resonance pillars at y=+1 and y=+2
            new BlockPos(-1, 1, -1), new BlockPos(1, 1, -1), new BlockPos(-1, 1, 1), new BlockPos(1, 1, 1),
            new BlockPos(-1, 2, -1), new BlockPos(1, 2, -1), new BlockPos(-1, 2, 1), new BlockPos(1, 2, 1)
    );
    public static final int REQUIRED_FRAMES = MULTIBLOCK_FRAME_OFFSETS.size();

    private int formedFrames = 0;

    private static final ResourceLocation RES_TRAJECTORY =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "stellar_trajectory_control");
    private static final ResourceLocation RES_ROCHE =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "roche_harvesting");
    private static final ResourceLocation RES_SINGLE_STAR =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "single_star_ascension");

    private final ModEnergyStorage energy = new ModEnergyStorage(ENERGY_CAPACITY, 100_000, 0, this::setChanged);
    private final ItemStackHandler matrixSlot = new ItemStackHandler(1) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.is(ModItems.UNIFIED_MATRIX.get());
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return matrixSlot.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return matrixSlot.insertItem(slot, stack, simulate);
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            // Prevent hoppers/pipes from extracting unconsumed Unified Matrices
            return ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return matrixSlot.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return matrixSlot.isItemValid(slot, stack); }
    };

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() / 1000; // kFE fits cleanly in signed 16-bit short (0..10000)
                case 1 -> ENERGY_CAPACITY / 1000;
                case 2 -> formedFrames;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> energy.setEnergy(value * 1000);
                case 2 -> formedFrames = value;
            }
        }

        @Override public int getCount() { return 3; }
    };

    public StellarManipulatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STELLAR_MANIPULATOR.get(), pos, state);
    }

    public ModEnergyStorage getEnergyStorage() { return energy; }
    public ItemStackHandler getItemHandler() { return matrixSlot; }
    public IItemHandler getAutomationHandler() { return automationHandler; }

    public void dropContents() {
        if (level == null) return;
        SimpleContainer drop = new SimpleContainer(1);
        drop.setItem(0, matrixSlot.getStackInSlot(0));
        Containers.dropContents(level, worldPosition, drop);
    }

    public int countFormedFrames(Level lvl) {
        int count = 0;
        for (BlockPos offset : MULTIBLOCK_FRAME_OFFSETS) {
            if (lvl.getBlockState(worldPosition.offset(offset)).is(ModBlocks.ORBITAL_COIL_FRAME.get())) {
                count++;
            }
        }
        return count;
    }

    public boolean isMultiblockFormed() {
        return level != null && countFormedFrames(level) >= REQUIRED_FRAMES;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StellarManipulatorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (sl.getGameTime() % 20 != 0) return;
        EraSavedData.get(sl.getServer().overworld()).addStellarManipulator(sl.dimension(), pos);
        be.formedFrames = be.countFormedFrames(sl);
        boolean active = be.formedFrames >= REQUIRED_FRAMES && be.energy.getEnergyStored() >= COST_TUNE_FE;
        if (state.getValue(OrientableMachineBlock.ACTIVE) != active) {
            sl.setBlock(pos, state.setValue(OrientableMachineBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    public void handleTuneEra(ServerPlayer actor, ResourceLocation eraId) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!actor.isCreative() && !isMultiblockFormed()) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_multiblock",
                    countFormedFrames(sl), REQUIRED_FRAMES).withStyle(ChatFormatting.RED));
            return;
        }
        ServerLevel overworld = sl.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);

        if (!actor.isCreative() && !data.isResearchUnlocked(RES_TRAJECTORY)) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_trajectory"));
            return;
        }
        if (EraRegistry.get(eraId).isEmpty()) return;

        if (!actor.isCreative() && !consumeResources(COST_TUNE_FE, COST_TUNE_MATRIX)) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_tune_cost"));
            return;
        }

        if (data.isSingleStarMode()) {
            // Preserve permanent Single-Star ascension while temporarily tuning into a target era
            data.setSingleStarTempOverride(!StableEra.ID.equals(eraId));
        } else {
            data.setSingleStarTempOverride(false);
        }
        // Manual stellar tuning always applies steady baseline duration (no random shrinking)
        EraManager.transitionToEra(overworld, data, eraId, false, false, false);
        sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0f, 1.1f);
    }

    public void handleTransformSingleStar(ServerPlayer actor) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!actor.isCreative() && !isMultiblockFormed()) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_multiblock",
                    countFormedFrames(sl), REQUIRED_FRAMES).withStyle(ChatFormatting.RED));
            return;
        }
        ServerLevel overworld = sl.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);

        if (data.isSingleStarMode()) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.already_single_star"));
            return;
        }
        if (!actor.isCreative() && !data.isResearchUnlocked(RES_SINGLE_STAR)) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_single_star"));
            return;
        }
        if (!actor.isCreative() && !consumeResources(COST_SINGLE_STAR_FE, COST_SINGLE_STAR_MATRIX)) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_single_star_cost"));
            return;
        }

        data.setSingleStarMode(true);
        data.setSingleStarTempOverride(false);
        data.setChaosLockBroken(false);
        GreatRipManager.stopGreatRip(overworld, data, false);
        data.setChaosLevel(0.0f);
        EraManager.transitionToEra(overworld, data, StableEra.ID, false, true);
        EraManager.broadcastMessage(sl.getServer(),
                Component.translatable("message.trisolaris_eras.single_star_complete").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        sl.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1.2f, 0.9f);
        ModNetwork.syncWorldToAll(sl.getServer(), data);
    }

    public void handleBreakChaosLock(ServerPlayer actor) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!actor.isCreative() && !isMultiblockFormed()) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_multiblock",
                    countFormedFrames(sl), REQUIRED_FRAMES).withStyle(ChatFormatting.RED));
            return;
        }
        ServerLevel overworld = sl.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);

        if (data.isGreatRipActive()) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.rip_already_active"));
            return;
        }
        if (!actor.isCreative() && !data.isResearchUnlocked(RES_ROCHE)) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_roche"));
            return;
        }
        if (!actor.isCreative() && !consumeResources(COST_BREAK_LOCK_FE, COST_BREAK_LOCK_MATRIX)) {
            actor.sendSystemMessage(Component.translatable("message.trisolaris_eras.stellar.need_break_lock_cost"));
            return;
        }

        data.setSingleStarMode(false);
        data.setChaosLockBroken(true);
        data.setChaosLevel(96.0f);
        EraManager.broadcastMessage(sl.getServer(),
                Component.translatable("message.trisolaris_eras.chaos_lock_broken").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        GreatRipManager.startGreatRip(overworld, data, ServerConfig.getGreatRipDurationTicks());
        sl.playSound(null, worldPosition, SoundEvents.END_PORTAL_SPAWN, SoundSource.MASTER, 1.0f, 0.6f);
    }

    private boolean consumeResources(int fe, int greenMatrices) {
        ItemStack stack = matrixSlot.getStackInSlot(0);
        if (energy.getEnergyStored() < fe || stack.isEmpty() || !stack.is(ModItems.UNIFIED_MATRIX.get()) || stack.getCount() < greenMatrices) {
            return false;
        }
        energy.consumeInternal(fe);
        stack.shrink(greenMatrices);
        setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("matrix", matrixSlot.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("matrix")) matrixSlot.deserializeNBT(registries, tag.getCompound("matrix"));
        energy.setEnergy(tag.getInt("energy"));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.trisolaris_eras.stellar_manipulator.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new StellarManipulatorMenu(containerId, playerInv, this, containerData);
    }
}
