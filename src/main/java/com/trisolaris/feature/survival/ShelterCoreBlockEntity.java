package com.trisolaris.feature.survival;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.ModEnergyStorage;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ShelterCoreBlockEntity extends BlockEntity implements MenuProvider {
    public static final int ENERGY_CAPACITY = 500_000;
    private static final int BASE_FE_PER_TICK = 40;
    private static final ResourceLocation RES_BIOSPHERE =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "biosphere_domes");

    private final ModEnergyStorage energy = new ModEnergyStorage(ENERGY_CAPACITY, 5000, 0, this::setChanged);
    private final ItemStackHandler fuelInv = new ItemStackHandler(1) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getBurnTime(RecipeType.SMELTING) > 0;
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return fuelInv.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return fuelInv.insertItem(slot, stack, simulate);
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            // Allow hoppers/pipes to extract spent fuel containers (e.g. empty Bucket) without pulling unburned fuel
            ItemStack cur = fuelInv.getStackInSlot(slot);
            if (!cur.isEmpty() && cur.getBurnTime(RecipeType.SMELTING) <= 0) {
                return fuelInv.extractItem(slot, amount, simulate);
            }
            return ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return fuelInv.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return fuelInv.isItemValid(slot, stack); }
    };

    private int burnTicks = 0;
    private int maxBurnTicks = 0;
    private boolean burningNow = false;
    private boolean showBoundary = false;
    private int currentRadius = 48;
    private int estimatedRuntimeSeconds = 0;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() / 200;
                case 1 -> ENERGY_CAPACITY / 200;
                case 2 -> showBoundary ? 1 : 0;
                case 3 -> currentRadius;
                case 4 -> Math.min(32000, estimatedRuntimeSeconds);
                case 5 -> (burnTicks > 0 || burningNow) ? 1 : 0;
                case 6 -> Math.min(32000, (burnTicks + 19) / 20);
                case 7 -> Math.min(32000, Math.max(1, (maxBurnTicks + 19) / 20));
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> energy.setEnergy(value * 200);
                case 2 -> showBoundary = value != 0;
                case 3 -> currentRadius = value;
                case 4 -> estimatedRuntimeSeconds = value;
                case 5 -> burningNow = value != 0;
                case 6 -> burnTicks = value * 20;
                case 7 -> maxBurnTicks = value * 20;
            }
        }

        @Override public int getCount() { return 8; }
    };

    public ShelterCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHELTER_CORE.get(), pos, state);
    }

    public ModEnergyStorage getEnergyStorage() { return energy; }
    public ItemStackHandler getItemHandler() { return fuelInv; }
    public IItemHandler getAutomationHandler() { return automationHandler; }
    public int getCurrentRadius() { return currentRadius; }
    public int getEstimatedRuntimeSeconds() { return estimatedRuntimeSeconds; }

    public void toggleBoundaryPreview() {
        this.showBoundary = !this.showBoundary;
        setChanged();
    }

    public void dropContents() {
        if (level == null) return;
        SimpleContainer drop = new SimpleContainer(1);
        drop.setItem(0, fuelInv.getStackInSlot(0));
        Containers.dropContents(level, worldPosition, drop);
        if (level instanceof ServerLevel sl) {
            EraSavedData.get(sl.getServer().overworld()).removeShelterZone(worldPosition);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ShelterCoreBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        EraSavedData data = EraSavedData.get(sl.getServer().overworld());
        boolean biosphere = data.isResearchUnlocked(RES_BIOSPHERE);
        be.currentRadius = biosphere ? Math.max(64, ServerConfig.getShelterBaseRadius() + 16) : ServerConfig.getShelterBaseRadius();
        int feCost = biosphere ? (int) (BASE_FE_PER_TICK * 0.75) : BASE_FE_PER_TICK;

        // Tick existing fuel burn or FE seamlessly without a 1-tick unpowered flicker on fuel rollover
        boolean active = false;
        boolean burnedThisTick = false;
        if (be.burnTicks > 0) {
            be.burnTicks--;
            burnedThisTick = true;
            active = true;
        } else if (be.energy.consumeInternal(feCost)) {
            active = true;
        } else {
            ItemStack fuel = be.fuelInv.getStackInSlot(0);
            int bt = fuel.getBurnTime(RecipeType.SMELTING);
            if (bt > 0) {
                ItemStack remainder = fuel.getCraftingRemainingItem();
                fuel.shrink(1);
                if (!remainder.isEmpty()) {
                    if (fuel.isEmpty()) {
                        be.fuelInv.setStackInSlot(0, remainder);
                    } else {
                        Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, remainder);
                    }
                }
                int effectiveBurn = biosphere ? (int) (bt * 1.25) : bt;
                be.maxBurnTicks = effectiveBurn;
                be.burnTicks = Math.max(0, effectiveBurn - 1);
                burnedThisTick = true;
                active = true;
                be.setChanged();
            }
        }
        be.burningNow = burnedThisTick;

        // Calculate estimated runtime in seconds (FE + active burn + stacked fuel with Biosphere 1.25x bonus)
        ItemStack fuel = be.fuelInv.getStackInSlot(0);
        int singleFuelTicks = fuel.isEmpty() ? 0 : Math.max(0, fuel.getBurnTime(RecipeType.SMELTING));
        if (biosphere && singleFuelTicks > 0) {
            singleFuelTicks = (int) (singleFuelTicks * 1.25);
        }
        long fuelStackTicks = (long) fuel.getCount() * singleFuelTicks;
        long feTicks = feCost > 0 ? be.energy.getEnergyStored() / feCost : 0L;
        long totalTicks = (long) be.burnTicks + (burnedThisTick ? 1L : 0L) + fuelStackTicks + feTicks;
        be.estimatedRuntimeSeconds = (int) Math.min(Integer.MAX_VALUE, totalTicks / 20L);

        if (sl.getGameTime() % 20 == 0) {
            data.putShelterZone(new EraSavedData.ShelterZoneRecord(
                    pos, sl.dimension().location().toString(), be.currentRadius, active, biosphere
            ));
        }

        // Upgraded dome boundary visualization: 2 horizontal rings + 4 meridian dome arcs (longDistance=true so 48-64m dome is visible!)
        if (be.showBoundary && active && sl.getGameTime() % 10 == 0) {
            int points = 32;
            double r = be.currentRadius;
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 1.0;
            double cz = pos.getZ() + 0.5;
            double spin = sl.getGameTime() * 0.015;
            double maxViewSq = (r + 128.0) * (r + 128.0);
            for (var sp : sl.players()) {
                if (sp.distanceToSqr(cx, cy, cz) > maxViewSq) continue;
                for (int i = 0; i < points; i++) {
                    double a = (i / (double) points) * Math.PI * 2.0 + spin;
                    // Ground ring
                    sl.sendParticles(sp, ParticleTypes.END_ROD, true, cx + Math.cos(a) * r, cy + 0.5, cz + Math.sin(a) * r, 1, 0, 0.15, 0, 0.01);
                    // Mid-elevation dome ring (35 deg)
                    if (i % 2 == 0) {
                        double rMid = r * 0.82;
                        double yMid = cy + r * 0.57;
                        sl.sendParticles(sp, ParticleTypes.END_ROD, true, cx + Math.cos(a) * rMid, yMid, cz + Math.sin(a) * rMid, 1, 0, 0, 0, 0.0);
                    }
                }
                // 4 arched meridian arcs over the dome
                for (int arch = 0; arch < 4; arch++) {
                    double az = arch * (Math.PI * 0.5) + spin * 0.5;
                    for (int step = 1; step <= 6; step++) {
                        double elev = (step / 7.0) * (Math.PI * 0.5);
                        double hr = r * Math.cos(elev);
                        double vy = r * Math.sin(elev);
                        sl.sendParticles(sp, ParticleTypes.END_ROD, true, cx + Math.cos(az) * hr, cy + vy, cz + Math.sin(az) * hr, 1, 0, 0, 0, 0.0);
                    }
                }
            }
        }

        if (state.getValue(OrientableMachineBlock.ACTIVE) != active) {
            sl.setBlock(pos, state.setValue(OrientableMachineBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("fuel", fuelInv.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("burnTicks", burnTicks);
        tag.putInt("maxBurnTicks", maxBurnTicks);
        tag.putBoolean("showBoundary", showBoundary);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("fuel")) fuelInv.deserializeNBT(registries, tag.getCompound("fuel"));
        energy.setEnergy(tag.getInt("energy"));
        burnTicks = tag.getInt("burnTicks");
        maxBurnTicks = Math.max(burnTicks, tag.getInt("maxBurnTicks"));
        showBoundary = tag.getBoolean("showBoundary");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.trisolaris_eras.shelter_core.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new ShelterCoreMenu(containerId, playerInv, this, containerData);
    }
}
