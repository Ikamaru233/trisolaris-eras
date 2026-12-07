package com.trisolaris.registry;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TrisolarisErasMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB =
            CREATIVE_MODE_TABS.register("trisolaris_eras", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.trisolaris_eras.main"))
                    .icon(() -> new ItemStack(ModItems.ERA_ALMANAC.get()))
                    .displayItems((params, output) -> {
                        // Survival Tools & Armor
                        output.accept(ModItems.ERA_ALMANAC.get());
                        output.accept(ModItems.DRY_FIBER_MAT.get());
                        output.accept(ModItems.VILLAGER_CAPSULE.get());
                        output.accept(ModItems.MAINTENANCE_KIT.get());
                        output.accept(ModItems.EMPTY_CAPSULE.get());
                        output.accept(ModItems.COOLING_CAPSULE.get());
                        output.accept(ModItems.POCKET_WARMER.get());
                        output.accept(ModItems.COOLING_PACK.get());
                        output.accept(ModItems.STELLAR_GOGGLES.get());
                        output.accept(ModItems.TIER_UPGRADE_MK2.get());
                        output.accept(ModItems.TIER_UPGRADE_MK3.get());
                        output.accept(ModItems.FILTRATION_MASK.get());
                        output.accept(ModItems.THERMAL_VEST.get());
                        output.accept(ModItems.INSULATED_LEGGINGS.get());
                        output.accept(ModItems.GRAVITY_BOOTS.get());
                        output.accept(ModItems.AEGIS_HELMET.get());
                        output.accept(ModItems.AEGIS_CHESTPLATE.get());
                        output.accept(ModItems.AEGIS_LEGGINGS.get());
                        output.accept(ModItems.AEGIS_BOOTS.get());

                        // Strategic Materials
                        output.accept(ModItems.ASTRAL_FRAGMENT.get());
                        output.accept(ModItems.FROST_CORE_CRYSTAL.get());
                        output.accept(ModItems.CORONA_SILICON.get());
                        output.accept(ModItems.STARDUST_CORE.get());
                        output.accept(ModItems.SHADOW_CLUSTER.get());
                        output.accept(ModItems.THUNDER_AMBER.get());
                        output.accept(ModItems.ROCHE_SHARD.get());

                        // 5 Research Matrices
                        output.accept(ModItems.BLUE_MATRIX.get());
                        output.accept(ModItems.CRYO_MATRIX.get());
                        output.accept(ModItems.CORONA_MATRIX.get());
                        output.accept(ModItems.GRAVITY_MATRIX.get());
                        output.accept(ModItems.UNIFIED_MATRIX.get());

                        // 10 Functional Blocks
                        output.accept(ModItems.OUTPOST_MINER_ITEM.get());
                        output.accept(ModItems.AUTO_MAINTAINER_ITEM.get());
                        output.accept(ModItems.VILLAGER_COMPUTE_RACK_ITEM.get());
                        output.accept(ModItems.ELECTRONIC_SUPERCOMPUTER_ITEM.get());
                        output.accept(ModItems.RESEARCH_LAB_ITEM.get());
                        output.accept(ModItems.THERMAL_COMPRESSOR_ITEM.get());
                        output.accept(ModItems.SHELTER_CORE_ITEM.get());
                        output.accept(ModItems.STELLAR_MANIPULATOR_ITEM.get());
                        output.accept(ModItems.HOLOGRAM_MONOLITH_ITEM.get());
                        output.accept(ModItems.CHAOS_ORRERY_ITEM.get());
                        output.accept(ModItems.ORBITAL_COIL_FRAME_ITEM.get());
                        output.accept(ModItems.BRITTLE_OBSIDIAN_ITEM.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
