package com.trisolaris.feature.compute;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.EraRegistry;
import com.trisolaris.era.ScorchEra;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModBlockEntities;
import com.trisolaris.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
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

public class VillagerComputeRackBlockEntity extends BlockEntity implements MenuProvider {
    public static final int VILLAGER_SLOTS = 9;
    public static final int SLOT_FOOD = 9;
    public static final int SLOT_ASTRAL = 10;
    public static final int TOTAL_SLOTS = 11;

    private static final ResourceLocation RES_CORONA_SHIELD =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "corona_shielding");
    private static final ResourceLocation RES_UNIFIED_FIELD =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "unified_field_theory");

    private final ItemStackHandler inv = new ItemStackHandler(TOTAL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) { setChanged(); }

        @Override
        public int getSlotLimit(int slot) {
            return slot < VILLAGER_SLOTS ? 1 : 64;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot < VILLAGER_SLOTS) return VillagerCapsuleHelper.isValidVillagerItem(stack);
            if (slot == SLOT_FOOD) return stack.has(DataComponents.FOOD);
            if (slot == SLOT_ASTRAL) return stack.is(ModItems.ASTRAL_FRAGMENT.get());
            return false;
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override public int getSlots() { return TOTAL_SLOTS; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return inv.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            // Pipes can automatically feed Food & Astral Fragments into slots 9 and 10
            if (slot == SLOT_FOOD || slot == SLOT_ASTRAL) {
                return inv.insertItem(slot, stack, simulate);
            }
            return stack;
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return inv.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return inv.isItemValid(slot, stack); }
    };

    private int foodBuffer = 200; // nutrition units
    private int currentFlops = 0;
    private boolean hungry = false;
    private boolean overheated = false;
    private boolean hasCartographer = false;
    private int decodeProgressMirror = 0;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> currentFlops;
                case 1 -> hungry ? 1 : 0;
                case 2 -> overheated ? 1 : 0;
                case 3 -> decodeProgressMirror;
                case 4 -> Math.min(32000, foodBuffer);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> currentFlops = value;
                case 1 -> hungry = value != 0;
                case 2 -> overheated = value != 0;
                case 3 -> decodeProgressMirror = value;
                case 4 -> foodBuffer = value;
            }
        }

        @Override public int getCount() { return 5; }
    };

    public VillagerComputeRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VILLAGER_COMPUTE_RACK.get(), pos, state);
    }

    public ItemStackHandler getInventory() { return inv; }
    public IItemHandler getAutomationHandler() { return automationHandler; }
    public int getCurrentFlops() { return currentFlops; }
    public boolean isHungry() { return hungry; }
    public boolean isOverheated() { return overheated; }
    public int getDecodeProgress() { return decodeProgressMirror; }

    public int getComparatorSignal() {
        if (hungry || overheated) return 15;
        return Math.min(14, currentFlops / 25);
    }

    public void dropContents() {
        if (level == null) return;
        SimpleContainer drop = new SimpleContainer(TOTAL_SLOTS);
        for (int i = 0; i < TOTAL_SLOTS; i++) drop.setItem(i, inv.getStackInSlot(i));
        Containers.dropContents(level, worldPosition, drop);
        if (level instanceof ServerLevel sl) {
            EraSavedData data = EraSavedData.get(sl.getServer().overworld());
            data.removeComputeNode(worldPosition);
            ModNetwork.syncWorldToAll(sl.getServer(), data);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, VillagerComputeRackBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (sl.getGameTime() % 20 != 0) return;

        EraSavedData data = EraSavedData.get(sl.getServer().overworld());

        // Inspect 3x3 villager slots
        int rawFlops = 0;
        int villagerCount = 0;
        int librarians = 0;
        boolean cartographer = false;

        for (int i = 0; i < VILLAGER_SLOTS; i++) {
            VillagerCapsuleHelper.VillagerInfo info = VillagerCapsuleHelper.readVillagerInfo(be.inv.getStackInSlot(i));
            if (info != null) {
                villagerCount++;
                rawFlops += info.baseFlops();
                if (info.isLibrarian()) librarians++;
                if (info.isCartographer()) cartographer = true;
            }
        }

        be.hasCartographer = cartographer;

        // Librarian bonus: +15% FLOPS per librarian, -15% food draw per librarian (max -60%)
        double librarianMult = 1.0 + librarians * 0.15;
        double foodSaveMult = Math.max(0.40, 1.0 - librarians * 0.15);

        // Consume food when research is active or per-era astral decoding is still running
        boolean highLoad = data.getActiveResearchId() != null
                || (!data.isCycleDecoded() && !data.isSingleStarMode() && villagerCount > 0);
        if (villagerCount > 0 && highLoad) {
            int drain = Math.max(1, (int) Math.round(villagerCount * foodSaveMult));
            if (be.foodBuffer < drain) {
                ItemStack foodStack = be.inv.getStackInSlot(SLOT_FOOD);
                FoodProperties fp = foodStack.get(DataComponents.FOOD);
                if (!foodStack.isEmpty() && fp != null) {
                    be.foodBuffer += Math.max(4, fp.nutrition()) * 20;
                    foodStack.shrink(1);
                    be.setChanged();
                }
            }
            if (be.foodBuffer >= drain) {
                be.foodBuffer -= drain;
                be.hungry = false;
            } else {
                be.foodBuffer = 0;
                be.hungry = true;
            }
        } else {
            be.hungry = false;
        }

        // Overheat check during daytime Triple-Sun Scorch (only in affected dimensions) without cooling/shelter/research
        ResourceLocation dim = sl.dimension().location();
        boolean scorchDay = ServerConfig.isAffectedDimension(dim) && ScorchEra.ID.equals(data.getCurrentEraId()) && sl.isDay();
        boolean cooled = data.isInsideActiveShelter(dim, pos)
                || data.isInsideActiveThermalZone(dim, pos, false)
                || data.isResearchUnlocked(RES_CORONA_SHIELD);
        be.overheated = villagerCount > 0 && scorchDay && !cooled;

        // Final FLOPS calculation
        double effective = rawFlops * librarianMult;
        if (be.hungry) effective *= 0.5;
        if (be.overheated) effective *= 0.5;
        be.currentFlops = (int) Math.round(effective);

        // Advance server-wide Astral Decoding (0..100%) per era cycle even after T1 stellar_forecast is unlocked
        if (villagerCount > 0 && !data.isCycleDecoded() && !data.isSingleStarMode()) {
            int step = Math.max(1, be.currentFlops / 45);
            ItemStack astral = be.inv.getStackInSlot(SLOT_ASTRAL);
            if (!astral.isEmpty() && astral.is(ModItems.ASTRAL_FRAGMENT.get())) {
                step *= 3;
                if (sl.random.nextFloat() < 0.25f) {
                    astral.shrink(1);
                    be.setChanged();
                }
            }
            if (data.isResearchUnlocked(RES_UNIFIED_FIELD)) {
                step *= 2;
            }
            int nextProg = Math.min(100, data.getAstralDecodeProgress() + step);
            data.setAstralDecodeProgress(nextProg);
            if (nextProg >= 100) {
                data.setForecastDecoded(true);
                Component nextEraName = EraRegistry.getOrDefault(data.getNextEraId()).getDisplayName();
                EraManager.broadcastMessage(sl.getServer(),
                        Component.translatable("message.trisolaris_eras.decode_complete", nextEraName).withStyle(ChatFormatting.AQUA));
                // Bonus astral fragment byproduct if slot has space
                if (astral.isEmpty()) {
                    be.inv.setStackInSlot(SLOT_ASTRAL, new ItemStack(ModItems.ASTRAL_FRAGMENT.get(), 1));
                    be.setChanged();
                } else if (astral.is(ModItems.ASTRAL_FRAGMENT.get()) && astral.getCount() < astral.getMaxStackSize()) {
                    astral.grow(1);
                    be.setChanged();
                }
                // Cartographer unlocks 100% coordinate broadcast of nearby rich vein / sky debris target
                if (be.hasCartographer || data.hasAnyCartographer()) {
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
        be.decodeProgressMirror = data.getAstralDecodeProgress();

        // Register real-time compute node into EraSavedData
        data.putComputeNode(new EraSavedData.ComputeNodeRecord(
                pos, dim.toString(), be.currentFlops, false, be.hasCartographer, villagerCount > 0
        ));

        boolean active = villagerCount > 0 && be.currentFlops > 0;
        if (state.getValue(OrientableMachineBlock.ACTIVE) != active) {
            sl.setBlock(pos, state.setValue(OrientableMachineBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inv", inv.serializeNBT(registries));
        tag.putInt("foodBuffer", foodBuffer);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("inv")) inv.deserializeNBT(registries, tag.getCompound("inv"));
        if (tag.contains("foodBuffer")) foodBuffer = tag.getInt("foodBuffer");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.trisolaris_eras.compute_rack.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new ComputeRackMenu(containerId, playerInv, this, containerData);
    }
}
