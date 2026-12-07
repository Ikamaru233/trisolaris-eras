package com.trisolaris;

import com.mojang.logging.LogUtils;
import com.trisolaris.command.EraCommands;
import com.trisolaris.compat.CompatManager;
import com.trisolaris.config.ClientConfig;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.PlayerStateAttachment;
import com.trisolaris.era.EmpEra;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.EraMobBehaviorManager;
import com.trisolaris.era.ScorchEra;
import com.trisolaris.era.ZeroGEra;
import com.trisolaris.feature.compute.VillagerCapsuleItem;
import com.trisolaris.feature.dehydration.DehydrationManager;
import com.trisolaris.feature.outpost.OutpostVirtualSimulator;
import com.trisolaris.feature.research.ResearchManager;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModArmorMaterials;
import com.trisolaris.registry.ModBlockEntities;
import com.trisolaris.registry.ModBlocks;
import com.trisolaris.registry.ModCapabilities;
import com.trisolaris.registry.ModCreativeTabs;
import com.trisolaris.registry.ModDataComponents;
import com.trisolaris.registry.ModItems;
import com.trisolaris.registry.ModLootModifiers;
import com.trisolaris.registry.ModMenus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(TrisolarisErasMod.MODID)
public final class TrisolarisErasMod {
    public static final String MODID = "trisolaris_eras";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TrisolarisErasMod(IEventBus modEventBus, ModContainer modContainer) {
        // Core Deferred Registers
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModArmorMaterials.ARMOR_MATERIALS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModLootModifiers.LOOT_MODIFIERS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        PlayerStateAttachment.ATTACHMENT_TYPES.register(modEventBus);

        // Mod bus listeners
        modEventBus.addListener(ModNetwork::registerPayloads);
        modEventBus.addListener(ModCapabilities::registerCapabilities);

        // Configs
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        // Offline remote outpost simulator hook
        EraManager.setUnloadedOutpostTicker(OutpostVirtualSimulator::tickUnloadedOutposts);

        // Gameplay bus listeners: EraManager & Era rules
        NeoForge.EVENT_BUS.addListener(EraManager::onLevelTick);
        NeoForge.EVENT_BUS.addListener(EraManager::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(EraManager::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(EraManager::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(EraManager::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(EraManager::onServerStopping);
        NeoForge.EVENT_BUS.addListener(ScorchEra::onCropGrowPre);
        NeoForge.EVENT_BUS.addListener(EmpEra::onEnderPearlTeleport);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, VillagerCapsuleItem::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(EraMobBehaviorManager::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(EraMobBehaviorManager::onLivingDamagePost);
        NeoForge.EVENT_BUS.addListener(EraMobBehaviorManager::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ZeroGEra::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ZeroGEra::onExplosionDetonate);
        NeoForge.EVENT_BUS.addListener(ResearchManager::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(ResearchManager::onDatapackSync);

        // Gameplay bus listeners: DehydrationManager
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onAttackEntity);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onEntityInteractSpecific);
        NeoForge.EVENT_BUS.addListener(DehydrationManager::onProjectileImpact);

        // OP debug commands
        NeoForge.EVENT_BUS.addListener(EraCommands::onRegisterCommands);

        // Soft-dependency integrations (KubeJS, Easy Villagers, Jade, Curios)
        CompatManager.init();

        LOGGER.info("Trisolaris Eras v1.2.0 initialized.");
    }
}
