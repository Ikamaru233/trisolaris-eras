package com.trisolaris.registry;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    private ModTags() {
    }

    public static final class Items {
        public static final TagKey<Item> METALLIC_ARMOR = tag("metallic_armor");
        public static final TagKey<Item> INSULATED_ARMOR = tag("insulated_armor");
        public static final TagKey<Item> THERMAL_ARMOR = tag("thermal_armor");
        public static final TagKey<Item> COOLING_ARMOR = tag("cooling_armor");

        private static TagKey<Item> tag(String name) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, name));
        }
    }

    public static final class Blocks {
        public static final TagKey<Block> HEAT_SOURCES = tag("heat_sources");
        public static final TagKey<Block> RIP_IMMUNE = tag("rip_immune");
        public static final TagKey<Block> MINER_VALID_BASES = tag("miner_valid_bases");

        private static TagKey<Block> tag(String name) {
            return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, name));
        }
    }
}
