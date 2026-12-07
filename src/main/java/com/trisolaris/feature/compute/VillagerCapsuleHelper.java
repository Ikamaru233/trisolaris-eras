package com.trisolaris.feature.compute;

import com.trisolaris.registry.ModDataComponents;
import com.trisolaris.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Unified reader for villager capsule items: natively supports both {@code trisolaris_eras:villager_capsule}
 * and soft-dependency {@code easy_villagers:villager} items without any compile-time mod dependency.
 */
public final class VillagerCapsuleHelper {
    private static final ResourceLocation EASY_VILLAGER_ID =
            ResourceLocation.fromNamespaceAndPath("easy_villagers", "villager");

    public record VillagerInfo(
            String professionId,
            String displayName,
            boolean isNitwit,
            boolean isLibrarian,
            boolean isCartographer,
            int baseFlops
    ) {
    }

    private VillagerCapsuleHelper() {
    }

    public static boolean isValidVillagerItem(ItemStack stack) {
        return readVillagerInfo(stack) != null;
    }

    @Nullable
    public static VillagerInfo readVillagerInfo(ItemStack stack) {
        if (stack.isEmpty()) return null;

        // 1. Native Trisolaris Villager Capsule
        if (stack.is(ModItems.VILLAGER_CAPSULE.get())) {
            ModDataComponents.VillagerCapsuleData data = stack.get(ModDataComponents.VILLAGER_DATA.get());
            if (data == null) return null;
            return new VillagerInfo(
                    data.professionId(),
                    data.displayName().isBlank() ? shortProfessionName(data.professionId()) : data.displayName(),
                    data.isNitwit(),
                    data.isLibrarian(),
                    data.isCartographer(),
                    data.baseFlops()
            );
        }

        // 2. Soft-dependency Easy Villagers compatibility (easy_villagers:villager)
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (EASY_VILLAGER_ID.equals(itemId)) {
            String prof = extractEasyVillagerProfession(stack);
            boolean nitwit = prof.endsWith(":nitwit") || "nitwit".equals(prof);
            boolean librarian = prof.endsWith(":librarian") || "librarian".equals(prof);
            boolean cartographer = prof.endsWith(":cartographer") || "cartographer".equals(prof);
            String name = stack.getHoverName().getString();
            return new VillagerInfo(prof, name, nitwit, librarian, cartographer, nitwit ? 40 : 15);
        }

        return null;
    }

    private static String extractEasyVillagerProfession(ItemStack stack) {
        CustomData entityData = stack.get(DataComponents.ENTITY_DATA);
        if (entityData != null) {
            CompoundTag tag = entityData.copyTag();
            String p = findProfessionInTag(tag);
            if (!p.isEmpty()) return p;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            String p = findProfessionInTag(tag);
            if (!p.isEmpty()) return p;
        }
        return "minecraft:none";
    }

    private static String findProfessionInTag(CompoundTag tag) {
        if (tag.contains("VillagerData")) {
            CompoundTag vd = tag.getCompound("VillagerData");
            if (vd.contains("profession")) return vd.getString("profession");
        }
        if (tag.contains("villager")) {
            CompoundTag nested = tag.getCompound("villager");
            if (nested.contains("VillagerData")) {
                CompoundTag vd = nested.getCompound("VillagerData");
                if (vd.contains("profession")) return vd.getString("profession");
            }
        }
        return "";
    }

    public static String shortProfessionName(String professionId) {
        if (professionId == null || professionId.isBlank()) return "none";
        int idx = professionId.indexOf(':');
        return idx >= 0 ? professionId.substring(idx + 1) : professionId;
    }

    /**
     * Localized display name for a villager profession using vanilla translation keys
     * ({@code entity.minecraft.villager.<prof>}) and a clean fallback for unemployed ("none").
     */
    public static Component professionDisplayName(String professionId) {
        String shortName = shortProfessionName(professionId);
        if ("none".equals(shortName)) {
            return Component.translatable("villager.trisolaris_eras.unemployed");
        }
        return Component.translatable("entity.minecraft.villager." + shortName);
    }
}
