package com.trisolaris.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.trisolaris.TrisolarisErasMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Strictly immutable DataComponentTypes compliant with Minecraft 1.21.1 component contracts.
 */
public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TrisolarisErasMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VillagerCapsuleData>> VILLAGER_DATA =
            DATA_COMPONENTS.registerComponentType(
                    "villager_data",
                    builder -> builder
                            .persistent(VillagerCapsuleData.CODEC)
                            .networkSynchronized(VillagerCapsuleData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> THERMAL_CHARGE =
            DATA_COMPONENTS.registerComponentType(
                    "thermal_charge",
                    builder -> builder
                            .persistent(Codec.INT)
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    private ModDataComponents() {
    }

    public record VillagerCapsuleData(
            String professionId,
            String displayName,
            int level,
            CustomData entityData
    ) {
        public static final Codec<VillagerCapsuleData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("profession_id").forGetter(VillagerCapsuleData::professionId),
                Codec.STRING.optionalFieldOf("display_name", "").forGetter(VillagerCapsuleData::displayName),
                Codec.INT.optionalFieldOf("level", 1).forGetter(VillagerCapsuleData::level),
                CustomData.CODEC.optionalFieldOf("entity_nbt", CustomData.EMPTY).forGetter(VillagerCapsuleData::entityData)
        ).apply(instance, VillagerCapsuleData::new));

        public static final StreamCodec<ByteBuf, VillagerCapsuleData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, VillagerCapsuleData::professionId,
                ByteBufCodecs.STRING_UTF8, VillagerCapsuleData::displayName,
                ByteBufCodecs.VAR_INT, VillagerCapsuleData::level,
                CustomData.STREAM_CODEC, VillagerCapsuleData::entityData,
                VillagerCapsuleData::new
        );

        public static VillagerCapsuleData of(String professionId, String displayName, int level, CompoundTag entityNbt) {
            return new VillagerCapsuleData(professionId, displayName, level, CustomData.of(entityNbt));
        }

        public CompoundTag copyEntityNbt() {
            return entityData.copyTag();
        }

        public boolean isNitwit() {
            return "minecraft:nitwit".equals(professionId) || professionId.endsWith(":nitwit");
        }

        public boolean isLibrarian() {
            return "minecraft:librarian".equals(professionId) || professionId.endsWith(":librarian");
        }

        public boolean isCartographer() {
            return "minecraft:cartographer".equals(professionId) || professionId.endsWith(":cartographer");
        }

        public int baseFlops() {
            return isNitwit() ? 40 : 15;
        }
    }
}
