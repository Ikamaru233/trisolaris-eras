package com.trisolaris.registry;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.compute.VillagerCapsuleItem;
import com.trisolaris.feature.dehydration.DryFiberMatItem;
import com.trisolaris.feature.survival.EraAlmanacItem;
import com.trisolaris.item.ArmorTooltipItem;
import com.trisolaris.item.StellarGogglesItem;
import com.trisolaris.item.ThermalGearItem;
import com.trisolaris.item.TierUpgradeItem;
import com.trisolaris.item.TooltipItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers all 24 standalone items + 10 block items (34 total).
 */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TrisolarisErasMod.MODID);

    // ===== 7 Strategic Materials =====
    public static final DeferredItem<Item> ASTRAL_FRAGMENT = ITEMS.register("astral_fragment",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> FROST_CORE_CRYSTAL = ITEMS.register("frost_core_crystal",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CORONA_SILICON = ITEMS.register("corona_silicon",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> STARDUST_CORE = ITEMS.register("stardust_core",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> SHADOW_CLUSTER = ITEMS.register("shadow_cluster",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> THUNDER_AMBER = ITEMS.register("thunder_amber",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> ROCHE_SHARD = ITEMS.register("roche_shard",
            () -> new TooltipItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant(),
                    "tooltip.trisolaris_eras.roche_shard"));

    // ===== 5 Research Matrix Cubes =====
    public static final DeferredItem<Item> BLUE_MATRIX = ITEMS.register("blue_matrix",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CRYO_MATRIX = ITEMS.register("cryo_matrix",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CORONA_MATRIX = ITEMS.register("corona_matrix",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> GRAVITY_MATRIX = ITEMS.register("gravity_matrix",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> UNIFIED_MATRIX = ITEMS.register("unified_matrix",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)));

    // ===== 12 Survival Tools & Protective Armor =====
    public static final DeferredItem<Item> ERA_ALMANAC = ITEMS.register("era_almanac",
            () -> new EraAlmanacItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<DryFiberMatItem> DRY_FIBER_MAT = ITEMS.register("dry_fiber_mat",
            () -> new DryFiberMatItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> VILLAGER_CAPSULE = ITEMS.register("villager_capsule",
            () -> new VillagerCapsuleItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> MAINTENANCE_KIT = ITEMS.register("maintenance_kit",
            () -> new TooltipItem(new Item.Properties().durability(32),
                    "tooltip.trisolaris_eras.maintenance_kit"));
    public static final DeferredItem<Item> EMPTY_CAPSULE = ITEMS.register("empty_capsule",
            () -> new Item(new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> COOLING_CAPSULE = ITEMS.register("cooling_capsule",
            () -> new Item(new Item.Properties().stacksTo(64)));
    public static final DeferredItem<Item> POCKET_WARMER = ITEMS.register("pocket_warmer",
            () -> new ThermalGearItem(new Item.Properties().stacksTo(1), 30, 0xF97316,
                    "tooltip.trisolaris_eras.pocket_warmer", "tooltip.trisolaris_eras.pocket_warmer.charge"));
    public static final DeferredItem<Item> COOLING_PACK = ITEMS.register("cooling_pack",
            () -> new ThermalGearItem(new Item.Properties().stacksTo(1), 45, 0x38BDF8,
                    "tooltip.trisolaris_eras.cooling_pack", "tooltip.trisolaris_eras.cooling_pack.charge"));
    public static final DeferredItem<Item> STELLAR_GOGGLES = ITEMS.register("stellar_goggles",
            () -> new StellarGogglesItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> TIER_UPGRADE_MK2 = ITEMS.register("tier_upgrade_mk2",
            () -> new TierUpgradeItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE), 2,
                    "tooltip.trisolaris_eras.tier_upgrade_mk2"));
    public static final DeferredItem<Item> TIER_UPGRADE_MK3 = ITEMS.register("tier_upgrade_mk3",
            () -> new TierUpgradeItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC), 3,
                    "tooltip.trisolaris_eras.tier_upgrade_mk3"));
    public static final DeferredItem<ArmorItem> THERMAL_VEST = ITEMS.register("thermal_vest",
            () -> new ArmorTooltipItem(ModArmorMaterials.TRISOLARIS_SUIT, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(28)),
                    "tooltip.trisolaris_eras.thermal_vest"));
    public static final DeferredItem<ArmorItem> GRAVITY_BOOTS = ITEMS.register("gravity_boots",
            () -> new ArmorTooltipItem(ModArmorMaterials.TRISOLARIS_SUIT, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(28)),
                    "tooltip.trisolaris_eras.gravity_boots"));
    public static final DeferredItem<ArmorItem> FILTRATION_MASK = ITEMS.register("filtration_mask",
            () -> new ArmorTooltipItem(ModArmorMaterials.TRISOLARIS_SUIT, ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(28)),
                    "tooltip.trisolaris_eras.filtration_mask"));
    public static final DeferredItem<ArmorItem> INSULATED_LEGGINGS = ITEMS.register("insulated_leggings",
            () -> new ArmorTooltipItem(ModArmorMaterials.TRISOLARIS_SUIT, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(28)),
                    "tooltip.trisolaris_eras.insulated_leggings"));

    // ===== T4 Endgame Full-Set Aegis Suit =====
    public static final DeferredItem<ArmorItem> AEGIS_HELMET = ITEMS.register("aegis_helmet",
            () -> new ArmorTooltipItem(ModArmorMaterials.AEGIS_SUIT, ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(40)).rarity(Rarity.EPIC).fireResistant(),
                    "tooltip.trisolaris_eras.aegis_suit"));
    public static final DeferredItem<ArmorItem> AEGIS_CHESTPLATE = ITEMS.register("aegis_chestplate",
            () -> new ArmorTooltipItem(ModArmorMaterials.AEGIS_SUIT, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(40)).rarity(Rarity.EPIC).fireResistant(),
                    "tooltip.trisolaris_eras.aegis_suit"));
    public static final DeferredItem<ArmorItem> AEGIS_LEGGINGS = ITEMS.register("aegis_leggings",
            () -> new ArmorTooltipItem(ModArmorMaterials.AEGIS_SUIT, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(40)).rarity(Rarity.EPIC).fireResistant(),
                    "tooltip.trisolaris_eras.aegis_suit"));
    public static final DeferredItem<ArmorItem> AEGIS_BOOTS = ITEMS.register("aegis_boots",
            () -> new ArmorTooltipItem(ModArmorMaterials.AEGIS_SUIT, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(40)).rarity(Rarity.EPIC).fireResistant(),
                    "tooltip.trisolaris_eras.aegis_suit"));

    // ===== 12 Block Items =====
    public static final DeferredItem<BlockItem> OUTPOST_MINER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.OUTPOST_MINER);
    public static final DeferredItem<BlockItem> AUTO_MAINTAINER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.AUTO_MAINTAINER);
    public static final DeferredItem<BlockItem> VILLAGER_COMPUTE_RACK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.VILLAGER_COMPUTE_RACK);
    public static final DeferredItem<BlockItem> ELECTRONIC_SUPERCOMPUTER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRONIC_SUPERCOMPUTER);
    public static final DeferredItem<BlockItem> RESEARCH_LAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RESEARCH_LAB);
    public static final DeferredItem<BlockItem> THERMAL_COMPRESSOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.THERMAL_COMPRESSOR);
    public static final DeferredItem<BlockItem> SHELTER_CORE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SHELTER_CORE);
    public static final DeferredItem<BlockItem> STELLAR_MANIPULATOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STELLAR_MANIPULATOR);
    public static final DeferredItem<BlockItem> HOLOGRAM_MONOLITH_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HOLOGRAM_MONOLITH);
    public static final DeferredItem<BlockItem> BRITTLE_OBSIDIAN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRITTLE_OBSIDIAN);
    public static final DeferredItem<BlockItem> CHAOS_ORRERY_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CHAOS_ORRERY);
    public static final DeferredItem<BlockItem> ORBITAL_COIL_FRAME_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ORBITAL_COIL_FRAME);

    private ModItems() {
    }
}
