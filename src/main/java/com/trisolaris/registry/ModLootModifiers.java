package com.trisolaris.registry;

import com.mojang.serialization.MapCodec;
import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.survival.AstralFragmentLootModifier;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, TrisolarisErasMod.MODID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<AstralFragmentLootModifier>> ASTRAL_FRAGMENT =
            LOOT_MODIFIERS.register("astral_fragment", () -> AstralFragmentLootModifier.CODEC);

    private ModLootModifiers() {
    }
}
