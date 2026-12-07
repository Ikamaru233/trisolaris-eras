package com.trisolaris.feature.compute;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.ModEnergyStorage;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.block.TieredMachineBlock;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.EraRegistry;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class ElectronicSupercomputerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int ENERGY_CAPACITY = 400_000;
    public static final int FE_PER_TICK = 120;
    private static final ResourceLocation RES_SILICON =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "silicon_compute");

    private final ModEnergyStorage energy = new ModEnergyStorage(ENERGY_CAPACITY, 8000, 0, this::setChanged);
    private int currentFlops = 0;
    private boolean upgraded = false;
    private int currentPowerDraw = FE_PER_TICK;
    private int currentTier = 1;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() / 200;
                case 1 -> ENERGY_CAPACITY / 200;
                case 2 -> currentFlops;
                case 3 -> upgraded ? 1 : 0;
                case 4 -> currentPowerDraw;
                case 5 -> currentTier;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> energy.setEnergy(value * 200);
                case 2 -> currentFlops = value;
                case 3 -> upgraded = value != 0;
                case 4 -> currentPowerDraw = value;
                case 5 -> currentTier = Math.max(1, value);
            }
        }

        @Override public int getCount() { return 6; }
    };

    public ElectronicSupercomputerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ELECTRONIC_SUPERCOMPUTER.get(), pos, state);
    }

    public ModEnergyStorage getEnergyStorage() { return energy; }
    public int getCurrentFlops() { return currentFlops; }

    public void onBroken() {
        if (level instanceof ServerLevel sl) {
            EraSavedData data = EraSavedData.get(sl.getServer().overworld());
            data.removeComputeNode(worldPosition);
            ModNetwork.syncWorldToAll(sl.getServer(), data);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ElectronicSupercomputerBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;

        int tier = TieredMachineBlock.getTier(state);
        int draw = switch (tier) {
            case 2 -> 200;
            case 3 -> 320;
            default -> FE_PER_TICK;
        };
        be.currentTier = tier;
        be.currentPowerDraw = draw;
        boolean powered = be.energy.consumeInternal(draw);
        if (sl.getGameTime() % 20 == 0) {
            EraSavedData data = EraSavedData.get(sl.getServer().overworld());
            be.upgraded = data.isResearchUnlocked(RES_SILICON);
            int baseFlops = switch (tier) {
                case 2 -> 260;
                case 3 -> 520;
                default -> 120;
            };
            be.currentFlops = powered ? (be.upgraded ? baseFlops * 2 : baseFlops) : 0;
            data.putComputeNode(new EraSavedData.ComputeNodeRecord(
                    pos, sl.dimension().location().toString(), be.currentFlops, true, false, powered
            ));

            // T3 Silicon Supercomputing enables powered Electronic Supercomputers to automatically decode the era calendar!
            if (powered && be.upgraded && !data.isCycleDecoded() && !data.isSingleStarMode()) {
                int step = switch (tier) {
                    case 2 -> 4;
                    case 3 -> 7;
                    default -> 2;
                };
                if (data.isResearchUnlocked(EraSavedData.RESEARCH_UNIFIED_FIELD)) {
                    step *= 2;
                }
                int nextProg = Math.min(100, data.getAstralDecodeProgress() + step);
                data.setAstralDecodeProgress(nextProg);
                if (nextProg >= 100) {
                    data.setForecastDecoded(true);
                    Component nextEraName = EraRegistry.getOrDefault(data.getNextEraId()).getDisplayName();
                    EraManager.broadcastMessage(sl.getServer(),
                            Component.translatable("message.trisolaris_eras.decode_complete", nextEraName)
                                    .withStyle(ChatFormatting.AQUA));
                    if (data.hasAnyCartographer()) {
                        int rx = pos.getX() + (sl.random.nextBoolean() ? 1 : -1) * (120 + sl.random.nextInt(380));
                        int rz = pos.getZ() + (sl.random.nextBoolean() ? 1 : -1) * (120 + sl.random.nextInt(380));
                        int ry = sl.random.nextBoolean() ? -48 : 196;
                        EraManager.broadcastMessage(sl.getServer(),
                                Component.translatable("message.trisolaris_eras.cartographer_broadcast", rx, ry, rz)
                                        .withStyle(ChatFormatting.GREEN));
                    }
                    ModNetwork.syncWorldToAll(sl.getServer(), data);
                }
            }
        }

        if (state.getValue(OrientableMachineBlock.ACTIVE) != powered) {
            sl.setBlock(pos, state.setValue(OrientableMachineBlock.ACTIVE, powered), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setEnergy(tag.getInt("energy"));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.trisolaris_eras.supercomputer.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new ElectronicSupercomputerMenu(containerId, playerInv, this, containerData);
    }
}
