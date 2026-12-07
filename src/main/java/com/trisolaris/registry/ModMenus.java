package com.trisolaris.registry;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.compute.ComputeRackMenu;
import com.trisolaris.feature.compute.ElectronicSupercomputerMenu;
import com.trisolaris.feature.endgame.StellarManipulatorMenu;
import com.trisolaris.feature.outpost.AutoMaintainerMenu;
import com.trisolaris.feature.outpost.OutpostMinerMenu;
import com.trisolaris.feature.research.ResearchLabMenu;
import com.trisolaris.feature.survival.ShelterCoreMenu;
import com.trisolaris.feature.survival.ThermalCompressorMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, TrisolarisErasMod.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<OutpostMinerMenu>> OUTPOST_MINER =
            MENUS.register("outpost_miner", () -> IMenuTypeExtension.create(OutpostMinerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<AutoMaintainerMenu>> AUTO_MAINTAINER =
            MENUS.register("auto_maintainer", () -> IMenuTypeExtension.create(AutoMaintainerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ComputeRackMenu>> COMPUTE_RACK =
            MENUS.register("compute_rack", () -> IMenuTypeExtension.create(ComputeRackMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ElectronicSupercomputerMenu>> ELECTRONIC_SUPERCOMPUTER =
            MENUS.register("electronic_supercomputer", () -> IMenuTypeExtension.create(ElectronicSupercomputerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ResearchLabMenu>> RESEARCH_LAB =
            MENUS.register("research_lab", () -> IMenuTypeExtension.create(ResearchLabMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ThermalCompressorMenu>> THERMAL_COMPRESSOR =
            MENUS.register("thermal_compressor", () -> IMenuTypeExtension.create(ThermalCompressorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ShelterCoreMenu>> SHELTER_CORE =
            MENUS.register("shelter_core", () -> IMenuTypeExtension.create(ShelterCoreMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<StellarManipulatorMenu>> STELLAR_MANIPULATOR =
            MENUS.register("stellar_manipulator", () -> IMenuTypeExtension.create(StellarManipulatorMenu::new));

    private ModMenus() {
    }
}
