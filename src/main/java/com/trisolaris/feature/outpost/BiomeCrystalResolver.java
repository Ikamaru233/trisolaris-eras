package com.trisolaris.feature.outpost;

import com.trisolaris.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;

/**
 * Maps an Outpost Miner's biome and altitude to its strategic crystal yield,
 * using verified NeoForge #c:* biome tags plus temperature/altitude fallbacks for full third-party biome compatibility.
 */
public final class BiomeCrystalResolver {
    private static final TagKey<Biome> C_IS_ICY = biomeTag("c", "is_icy");
    private static final TagKey<Biome> C_IS_COLD_OVERWORLD = biomeTag("c", "is_cold/overworld");
    private static final TagKey<Biome> C_IS_DESERT = biomeTag("c", "is_desert");
    private static final TagKey<Biome> C_IS_BADLANDS = biomeTag("c", "is_badlands");
    private static final TagKey<Biome> C_IS_HOT_OVERWORLD = biomeTag("c", "is_hot/overworld");
    private static final TagKey<Biome> C_IS_MOUNTAIN = biomeTag("c", "is_mountain");

    private static TagKey<Biome> biomeTag(String ns, String path) {
        return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    private BiomeCrystalResolver() {
    }

    public static Item resolveCrystalItem(ServerLevel level, BlockPos pos) {
        int y = pos.getY();
        if (y >= 120) {
            return ModItems.STARDUST_CORE.get();
        }
        if (y < 0) {
            return ModItems.SHADOW_CLUSTER.get();
        }

        Holder<Biome> biome = level.getBiome(pos);
        float temp = biome.value().getBaseTemperature();

        if (biome.is(C_IS_ICY) || biome.is(C_IS_COLD_OVERWORLD) || temp <= 0.15f) {
            return ModItems.FROST_CORE_CRYSTAL.get();
        }
        if (biome.is(C_IS_DESERT) || biome.is(C_IS_BADLANDS) || biome.is(C_IS_HOT_OVERWORLD) || temp >= 1.2f) {
            return ModItems.CORONA_SILICON.get();
        }
        if (biome.is(C_IS_MOUNTAIN) || y >= 95) {
            return ModItems.THUNDER_AMBER.get();
        }
        return ModItems.ASTRAL_FRAGMENT.get();
    }

    public static String resolveCrystalId(ServerLevel level, BlockPos pos) {
        return BuiltInRegistries.ITEM.getKey(resolveCrystalItem(level, pos)).toString();
    }

    public static Item itemFromId(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl != null && BuiltInRegistries.ITEM.containsKey(rl)) {
            return BuiltInRegistries.ITEM.get(rl);
        }
        return ModItems.ASTRAL_FRAGMENT.get();
    }
}
