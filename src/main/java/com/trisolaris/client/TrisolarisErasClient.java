package com.trisolaris.client;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.client.screen.AutoMaintainerScreen;
import com.trisolaris.client.screen.ComputeRackScreen;
import com.trisolaris.client.screen.ElectronicSupercomputerScreen;
import com.trisolaris.client.screen.OutpostMinerScreen;
import com.trisolaris.client.screen.ResearchTreeScreen;
import com.trisolaris.client.screen.ShelterCoreScreen;
import com.trisolaris.client.screen.StellarManipulatorScreen;
import com.trisolaris.client.screen.ThermalCompressorScreen;
import com.trisolaris.registry.ModMenus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = TrisolarisErasMod.MODID, dist = Dist.CLIENT)
public final class TrisolarisErasClient {
    public TrisolarisErasClient(IEventBus modEventBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modEventBus.addListener(this::onRegisterDimensionSpecialEffects);
        modEventBus.addListener(this::onRegisterGuiLayers);
        modEventBus.addListener(this::onRegisterMenuScreens);

        NeoForge.EVENT_BUS.addListener(ClientVisualEvents::onComputeFogColor);
        NeoForge.EVENT_BUS.addListener(ClientVisualEvents::onComputeCameraAngles);
        NeoForge.EVENT_BUS.addListener(ClientVisualEvents::onClientTick);
        NeoForge.EVENT_BUS.addListener(ClientVisualEvents::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(RangeOverlayRenderer::onRenderLevelStage);
    }

    private void onRegisterDimensionSpecialEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(BuiltinDimensionTypes.OVERWORLD_EFFECTS, new ThreeSunSkyRenderer());
    }

    private void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "era_hud"),
                EraHudOverlay::render
        );
    }

    private void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.OUTPOST_MINER.get(), OutpostMinerScreen::new);
        event.register(ModMenus.AUTO_MAINTAINER.get(), AutoMaintainerScreen::new);
        event.register(ModMenus.COMPUTE_RACK.get(), ComputeRackScreen::new);
        event.register(ModMenus.ELECTRONIC_SUPERCOMPUTER.get(), ElectronicSupercomputerScreen::new);
        event.register(ModMenus.RESEARCH_LAB.get(), ResearchTreeScreen::new);
        event.register(ModMenus.THERMAL_COMPRESSOR.get(), ThermalCompressorScreen::new);
        event.register(ModMenus.SHELTER_CORE.get(), ShelterCoreScreen::new);
        event.register(ModMenus.STELLAR_MANIPULATOR.get(), StellarManipulatorScreen::new);
    }
}
