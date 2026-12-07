package com.trisolaris.compat;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.compute.VillagerCapsuleHelper;
import net.minecraft.world.item.ItemStack;

/**
 * Soft-dependency integration for Easy Villagers.
 * Allows {@code easy_villagers:villager} items to be inserted directly into Villager Compute Racks
 * with profession & Nitwit detection intact.
 */
public final class EasyVillagersCompat {
    private EasyVillagersCompat() {
    }

    public static void init() {
        TrisolarisErasMod.LOGGER.info("Easy Villagers detected: direct villager-item rack compatibility enabled.");
    }

    public static boolean isEasyVillagerStack(ItemStack stack) {
        return VillagerCapsuleHelper.isValidVillagerItem(stack);
    }
}
