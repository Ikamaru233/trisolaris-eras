package com.trisolaris.feature.survival;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.trisolaris.registry.ModItems;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

public class AstralFragmentLootModifier extends LootModifier {
    public static final MapCodec<AstralFragmentLootModifier> CODEC = RecordCodecBuilder.mapCodec(inst ->
            codecStart(inst)
                    .and(Codec.FLOAT.fieldOf("chance").forGetter(m -> m.chance))
                    .and(Codec.INT.fieldOf("max_count").forGetter(m -> m.maxCount))
                    .apply(inst, AstralFragmentLootModifier::new)
    );

    private final float chance;
    private final int maxCount;

    public AstralFragmentLootModifier(LootItemCondition[] conditionsIn, float chance, int maxCount) {
        super(conditionsIn);
        this.chance = chance;
        this.maxCount = Math.max(1, maxCount);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        if (context.getRandom().nextFloat() < chance) {
            int count = 1 + context.getRandom().nextInt(maxCount);
            generatedLoot.add(new ItemStack(ModItems.ASTRAL_FRAGMENT.get(), count));
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
