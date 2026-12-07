package com.trisolaris.compat;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.TieredMachineBlock;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.OutpostFault;
import com.trisolaris.feature.compute.ElectronicSupercomputerBlock;
import com.trisolaris.feature.compute.ElectronicSupercomputerBlockEntity;
import com.trisolaris.feature.compute.VillagerComputeRackBlock;
import com.trisolaris.feature.compute.VillagerComputeRackBlockEntity;
import com.trisolaris.feature.dehydration.DehydrationManager;
import com.trisolaris.feature.endgame.StellarManipulatorBlock;
import com.trisolaris.feature.endgame.StellarManipulatorBlockEntity;
import com.trisolaris.feature.outpost.AutoMaintainerBlock;
import com.trisolaris.feature.outpost.AutoMaintainerBlockEntity;
import com.trisolaris.feature.outpost.OutpostMinerBlock;
import com.trisolaris.feature.outpost.OutpostMinerBlockEntity;
import com.trisolaris.feature.research.ResearchLabBlock;
import com.trisolaris.feature.research.ResearchLabBlockEntity;
import com.trisolaris.feature.research.ResearchManager;
import com.trisolaris.feature.research.ResearchNode;
import com.trisolaris.feature.survival.ShelterCoreBlock;
import com.trisolaris.feature.survival.ShelterCoreBlockEntity;
import com.trisolaris.feature.survival.ThermalCompressorBlock;
import com.trisolaris.feature.survival.ThermalCompressorBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.UUID;

/**
 * Native Jade 15 (@WailaPlugin) integration showing live server telemetry for all Trisolaris machines
 * and dehydrated player ArmorStand markers. Never loaded by the JVM unless Jade is installed.
 */
@WailaPlugin
public class JadeCompatPlugin implements IWailaPlugin {
    private static final ResourceLocation UID_MACHINE =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "machine_info");
    private static final ResourceLocation UID_DEHYDRATED =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "dehydrated_info");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, OutpostMinerBlockEntity.class);
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, AutoMaintainerBlockEntity.class);
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, VillagerComputeRackBlockEntity.class);
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, ElectronicSupercomputerBlockEntity.class);
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, ResearchLabBlockEntity.class);
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, ShelterCoreBlockEntity.class);
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, ThermalCompressorBlockEntity.class);
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, StellarManipulatorBlockEntity.class);
        registration.registerEntityDataProvider(DehydratedDataProvider.INSTANCE, ArmorStand.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, OutpostMinerBlock.class);
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, AutoMaintainerBlock.class);
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, VillagerComputeRackBlock.class);
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, ElectronicSupercomputerBlock.class);
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, ResearchLabBlock.class);
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, ShelterCoreBlock.class);
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, ThermalCompressorBlock.class);
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, StellarManipulatorBlock.class);
        registration.registerEntityComponent(DehydratedComponentProvider.INSTANCE, ArmorStand.class);
    }

    private enum MachineDataProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            BlockEntity be = accessor.getBlockEntity();
            if (accessor.getBlockState().hasProperty(TieredMachineBlock.TIER)) {
                data.putInt("tier", TieredMachineBlock.getTier(accessor.getBlockState()));
            }
            if (be instanceof OutpostMinerBlockEntity miner) {
                data.putString("kind", "outpost");
                data.putString("name", miner.getStationName());
                data.putInt("fault", miner.getFault().id());
                data.putBoolean("oc", miner.isOverclocked());
            } else if (be instanceof AutoMaintainerBlockEntity am) {
                data.putString("kind", "maintainer");
                data.putInt("managed", am.getManagedCount());
                data.putBoolean("enabled", am.isEnabled());
            } else if (be instanceof VillagerComputeRackBlockEntity rack) {
                data.putString("kind", "rack");
                data.putInt("flops", rack.getCurrentFlops());
                data.putInt("decode", rack.getDecodeProgress());
                data.putBoolean("hungry", rack.isHungry());
                data.putBoolean("hot", rack.isOverheated());
            } else if (be instanceof ElectronicSupercomputerBlockEntity sc) {
                data.putString("kind", "supercomputer");
                data.putInt("flops", sc.getCurrentFlops());
            } else if (be instanceof ResearchLabBlockEntity && accessor.getLevel() instanceof ServerLevel sl) {
                EraSavedData saved = EraSavedData.get(sl.getServer().overworld());
                data.putString("kind", "research");
                String activeKey = "";
                if (saved.getActiveResearchId() != null) {
                    activeKey = ResearchManager.getNode(saved.getActiveResearchId())
                            .map(ResearchNode::nameKey)
                            .orElse("research." + saved.getActiveResearchId().getNamespace() + "." + saved.getActiveResearchId().getPath() + ".name");
                }
                data.putString("resKey", activeKey);
                data.putInt("resPct", ResearchManager.computeOverallPercent(saved));
            } else if (be instanceof ShelterCoreBlockEntity shelter) {
                data.putString("kind", "shelter");
                data.putInt("radius", shelter.getCurrentRadius());
                data.putInt("runtime", shelter.getEstimatedRuntimeSeconds());
            } else if (be instanceof ThermalCompressorBlockEntity tc) {
                data.putString("kind", "thermal");
                data.putBoolean("heat", tc.isHeatingMode());
                data.putInt("radius", tc.getActiveRadius());
            } else if (be instanceof StellarManipulatorBlockEntity sm) {
                data.putString("kind", "stellar");
                data.putInt("frames", sm.countFormedFrames(accessor.getLevel()));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID_MACHINE;
        }
    }

    private enum MachineComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data.contains("tier")) {
                int tier = data.getInt("tier");
                ChatFormatting tc = tier >= 3 ? ChatFormatting.LIGHT_PURPLE : (tier == 2 ? ChatFormatting.GOLD : ChatFormatting.GRAY);
                tooltip.add(Component.translatable("jade.trisolaris_eras.machine_tier", tier).withStyle(tc));
            }
            String kind = data.getString("kind");
            switch (kind) {
                case "outpost" -> {
                    OutpostFault fault = OutpostFault.byId(data.getInt("fault"));
                    tooltip.add(Component.translatable("jade.trisolaris_eras.outpost",
                            data.getString("name"), fault.displayName()));
                    if (data.getBoolean("oc")) {
                        tooltip.add(Component.translatable("jade.trisolaris_eras.outpost_overclock").withStyle(ChatFormatting.GOLD));
                    }
                }
                case "maintainer" -> tooltip.add(Component.translatable("gui.trisolaris_eras.auto_maintainer.managed",
                        data.getInt("managed")).withStyle(data.getBoolean("enabled") ? ChatFormatting.GREEN : ChatFormatting.GRAY));
                case "rack" -> {
                    tooltip.add(Component.translatable("jade.trisolaris_eras.rack_flops",
                            data.getInt("flops"), data.getInt("decode")).withStyle(ChatFormatting.GREEN));
                    if (data.getBoolean("hungry")) {
                        tooltip.add(Component.translatable("gui.trisolaris_eras.compute_rack.hungry").withStyle(ChatFormatting.RED));
                    }
                    if (data.getBoolean("hot")) {
                        tooltip.add(Component.translatable("gui.trisolaris_eras.compute_rack.overheat").withStyle(ChatFormatting.GOLD));
                    }
                }
                case "supercomputer" -> tooltip.add(Component.translatable("jade.trisolaris_eras.supercomputer_flops",
                        data.getInt("flops")).withStyle(ChatFormatting.AQUA));
                case "research" -> {
                    String resKey = data.getString("resKey");
                    Component resName = resKey.isEmpty() ? Component.literal("-") : Component.translatable(resKey);
                    tooltip.add(Component.translatable("jade.trisolaris_eras.research_progress",
                            resName, data.getInt("resPct")).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
                case "shelter" -> {
                    int sec = Math.max(0, data.getInt("runtime"));
                    int h = sec / 3600;
                    int m = (sec % 3600) / 60;
                    int s = sec % 60;
                    String rt = h > 0 ? String.format("%dh %02dm", h, m) : String.format("%02d:%02d", m, s);
                    tooltip.add(Component.translatable("jade.trisolaris_eras.shelter_runtime",
                            data.getInt("radius"), rt).withStyle(ChatFormatting.AQUA));
                }
                case "thermal" -> tooltip.add(Component.translatable(data.getBoolean("heat")
                                ? "gui.trisolaris_eras.thermal_compressor.mode_heat"
                                : "gui.trisolaris_eras.thermal_compressor.mode_cool")
                        .append(Component.literal(" (" + data.getInt("radius") + "m)"))
                        .withStyle(data.getBoolean("heat") ? ChatFormatting.GOLD : ChatFormatting.AQUA));
                case "stellar" -> {
                    int frames = data.getInt("frames");
                    boolean ok = frames >= StellarManipulatorBlockEntity.REQUIRED_FRAMES;
                    tooltip.add(Component.translatable(ok
                            ? "gui.trisolaris_eras.stellar_manipulator.multiblock_ok"
                            : "gui.trisolaris_eras.stellar_manipulator.multiblock_missing",
                            frames, StellarManipulatorBlockEntity.REQUIRED_FRAMES)
                            .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
                }
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID_MACHINE;
        }
    }

    private enum DehydratedDataProvider implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            if (accessor.getEntity() instanceof ArmorStand stand && stand.getTags().contains(DehydrationManager.MARKER_TAG)) {
                if (stand.getPersistentData().hasUUID(DehydrationManager.OWNER_UUID_KEY)
                        && accessor.getLevel() instanceof ServerLevel sl) {
                    UUID ownerUuid = stand.getPersistentData().getUUID(DehydrationManager.OWNER_UUID_KEY);
                    ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(ownerUuid);
                    data.putString("ownerName", owner != null ? owner.getGameProfile().getName() : ownerUuid.toString().substring(0, 8));
                }
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID_DEHYDRATED;
        }
    }

    private enum DehydratedComponentProvider implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data.contains("ownerName")) {
                tooltip.add(Component.translatable("jade.trisolaris_eras.dehydrated_player",
                        data.getString("ownerName")).withStyle(ChatFormatting.AQUA));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID_DEHYDRATED;
        }
    }
}
