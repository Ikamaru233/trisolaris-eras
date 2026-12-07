package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.event.ShelterCheckEvent;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.PlayerStateAttachment;
import com.trisolaris.feature.survival.ThermalCompressorBlockEntity;
import com.trisolaris.registry.ModDataComponents;
import com.trisolaris.registry.ModItems;
import com.trisolaris.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.TintedGlassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.NeoForge;

public final class ShelterHelper {
    private static final int CHARGE_PER_COAL = 30;
    private static final int CHARGE_PER_COOLING_CAPSULE = 45;

    private static final ResourceLocation SET_SPEED_MOD =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "armor_set_speed");
    private static final ResourceLocation SET_TOUGHNESS_MOD =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "armor_set_toughness");
    private static final ResourceLocation SET_KNOCKBACK_MOD =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "armor_set_knockback");
    private static final ResourceLocation AEGIS_FALL_MOD =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "aegis_safe_fall");

    private ShelterHelper() {
    }

    public static boolean isPlayerExempt(ServerPlayer player, EraSavedData data) {
        if (player.isCreative() || player.isSpectator()) {
            return true;
        }
        PlayerStateAttachment.PlayerStateData state = PlayerStateAttachment.get(player);
        if (state.dehydrated() || state.hasRespawnGrace()) {
            return true;
        }
        return isSheltered(player.serverLevel(), player.blockPosition(), player, data);
    }

    public static boolean isSheltered(ServerLevel level, BlockPos pos, ServerPlayer player, EraSavedData data) {
        boolean baseSheltered = data.isInsideActiveShelter(level.dimension().location(), pos);
        ShelterCheckEvent event = new ShelterCheckEvent(level, pos, player, baseSheltered);
        NeoForge.EVENT_BUS.post(event);
        return event.isSheltered();
    }

    public static boolean hasArmorTag(ServerPlayer player, TagKey<Item> tag) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.is(tag)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasFullHazardSet(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.FILTRATION_MASK.get())
                && player.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.THERMAL_VEST.get())
                && player.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.INSULATED_LEGGINGS.get())
                && player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.GRAVITY_BOOTS.get());
    }

    public static boolean hasFullAegisSet(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.AEGIS_HELMET.get())
                && player.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.AEGIS_CHESTPLATE.get())
                && player.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.AEGIS_LEGGINGS.get())
                && player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.AEGIS_BOOTS.get());
    }

    public static void syncArmorSetBonuses(ServerPlayer player, ResourceLocation activeEraId) {
        boolean aegis = hasFullAegisSet(player);
        boolean hazard = !aegis && hasFullHazardSet(player);

        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SET_SPEED_MOD);
            if (aegis) {
                speed.addTransientModifier(new AttributeModifier(SET_SPEED_MOD, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            } else if (hazard) {
                speed.addTransientModifier(new AttributeModifier(SET_SPEED_MOD, 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }

        AttributeInstance toughness = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (toughness != null) {
            toughness.removeModifier(SET_TOUGHNESS_MOD);
            if (aegis) {
                toughness.addTransientModifier(new AttributeModifier(SET_TOUGHNESS_MOD, 4.0, AttributeModifier.Operation.ADD_VALUE));
            } else if (hazard) {
                toughness.addTransientModifier(new AttributeModifier(SET_TOUGHNESS_MOD, 2.0, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        AttributeInstance kb = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kb != null) {
            kb.removeModifier(SET_KNOCKBACK_MOD);
            if (aegis) {
                kb.addTransientModifier(new AttributeModifier(SET_KNOCKBACK_MOD, 0.40, AttributeModifier.Operation.ADD_VALUE));
            } else if (hazard) {
                kb.addTransientModifier(new AttributeModifier(SET_KNOCKBACK_MOD, 0.25, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        AttributeInstance fall = player.getAttribute(Attributes.SAFE_FALL_DISTANCE);
        if (fall != null) {
            fall.removeModifier(AEGIS_FALL_MOD);
            if (aegis) {
                fall.addTransientModifier(new AttributeModifier(AEGIS_FALL_MOD, 25.0, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        // Full Aegis Suit grants crisp Night Vision during Eclipse Miasma
        if (aegis && EclipseEra.ID.equals(activeEraId)) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
        }
    }

    public static boolean wearsGravityBoots(ServerPlayer player) {
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
        return feet.is(ModItems.GRAVITY_BOOTS.get()) || feet.is(ModItems.AEGIS_BOOTS.get()) || hasFullAegisSet(player);
    }

    public static boolean wearsFiltrationMask(ServerPlayer player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        return head.is(ModItems.FILTRATION_MASK.get()) || head.is(ModItems.AEGIS_HELMET.get()) || hasFullAegisSet(player);
    }

    /**
     * Checks if a solid or glass greenhouse roof exists within 16 blocks above {@code pos}.
     */
    public static boolean hasGreenhouseOrRoofAbove(ServerLevel level, BlockPos pos) {
        if (!level.canSeeSky(pos)) {
            return true;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(pos.getX(), pos.getY() + 1, pos.getZ());
        int maxY = Math.min(level.getMaxBuildHeight() - 1, pos.getY() + 18);
        for (int y = pos.getY() + 1; y <= maxY; y++) {
            cursor.setY(y);
            BlockState st = level.getBlockState(cursor);
            if (st.isAir()) continue;
            if (isGlassLike(st) || st.is(BlockTags.LEAVES) || st.canOcclude()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isGlassLike(BlockState state) {
        return state.getBlock() instanceof TransparentBlock
                || state.getBlock() instanceof StainedGlassBlock
                || state.getBlock() instanceof TintedGlassBlock
                || state.getBlock() instanceof StainedGlassPaneBlock
                || state.is(Blocks.GLASS)
                || state.is(Blocks.TINTED_GLASS);
    }

    /**
     * Consumes buffered heat or 1 Coal/Charcoal in inventory if the player carries a Pocket Warmer.
     */
    public static boolean tryUsePocketWarmer(ServerPlayer player) {
        ItemStack warmer = findItemInInventory(player, ModItems.POCKET_WARMER.get());
        if (warmer.isEmpty()) {
            return false;
        }
        int charge = warmer.getOrDefault(ModDataComponents.THERMAL_CHARGE.get(), 0);
        if (charge > 0) {
            warmer.set(ModDataComponents.THERMAL_CHARGE.get(), charge - 1);
            player.getInventory().setChanged();
            return true;
        }
        if (consumeFuel(player, stack -> stack.is(ItemTags.COALS) || stack.is(Items.COAL) || stack.is(Items.CHARCOAL))) {
            warmer.set(ModDataComponents.THERMAL_CHARGE.get(), CHARGE_PER_COAL - 1);
            player.getInventory().setChanged();
            return true;
        }
        return false;
    }

    /**
     * Consumes buffered cooling or 1 Cooling Capsule in inventory if the player carries a Cooling Pack.
     */
    public static boolean tryUseCoolingPack(ServerPlayer player) {
        ItemStack pack = findItemInInventory(player, ModItems.COOLING_PACK.get());
        if (pack.isEmpty()) {
            return false;
        }
        int charge = pack.getOrDefault(ModDataComponents.THERMAL_CHARGE.get(), 0);
        if (charge > 0) {
            pack.set(ModDataComponents.THERMAL_CHARGE.get(), charge - 1);
            player.getInventory().setChanged();
            return true;
        }
        if (consumeFuel(player, stack -> stack.is(ModItems.COOLING_CAPSULE.get()))) {
            pack.set(ModDataComponents.THERMAL_CHARGE.get(), CHARGE_PER_COOLING_CAPSULE - 1);
            player.getInventory().setChanged();
            return true;
        }
        return false;
    }

    private static ItemStack findItemInInventory(ServerPlayer player, Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.isEmpty() && st.is(item)) {
                return st;
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean consumeFuel(ServerPlayer player, java.util.function.Predicate<ItemStack> predicate) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.isEmpty() && predicate.test(st)) {
                st.shrink(1);
                return true;
            }
        }
        return false;
    }

    public static boolean hasHeatSourceNearby(ServerLevel level, BlockPos center, int radius) {
        int radiusSq = radius * radius;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radiusSq) {
                        continue;
                    }
                    cursor.set(cx + dx, cy + dy, cz + dz);
                    if (!level.isLoaded(cursor)) {
                        continue;
                    }
                    BlockState st = level.getBlockState(cursor);
                    if (!st.is(ModTags.Blocks.HEAT_SOURCES)) {
                        continue;
                    }
                    // Unlit furnaces/smokers/blast furnaces/campfires do not radiate heat
                    if (st.hasProperty(BlockStateProperties.LIT) && !st.getValue(BlockStateProperties.LIT)) {
                        continue;
                    }
                    // Unpowered machines or cooling-mode Thermal Compressors do not radiate heat
                    if (st.hasProperty(OrientableMachineBlock.ACTIVE) && !st.getValue(OrientableMachineBlock.ACTIVE)) {
                        continue;
                    }
                    if (level.getBlockEntity(cursor) instanceof ThermalCompressorBlockEntity tc && !tc.isHeatingMode()) {
                        continue;
                    }
                    return true;
                }
            }
        }
        return false;
    }
}
