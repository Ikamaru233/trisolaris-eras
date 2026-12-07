package com.trisolaris.feature.compute;

import com.trisolaris.registry.ModDataComponents;
import com.trisolaris.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * Captures adult vanilla villagers into a portable data-component capsule for Villager Compute Racks,
 * and allows shift-right-clicking a block to release them back into the world.
 */
public class VillagerCapsuleItem extends Item {
    public VillagerCapsuleItem(Properties properties) {
        super(properties);
    }

    /**
     * Intercepts direct right-click on adult Villagers BEFORE vanilla Villager.mobInteract opens the trading UI,
     * so players can capture villagers with a single right-click (no Shift required).
     */
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Villager villager) || villager.isBaby() || !villager.isAlive() || villager.isRemoved()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.VILLAGER_CAPSULE.get()) || stack.has(ModDataComponents.VILLAGER_DATA.get())) {
            return;
        }
        Player player = event.getEntity();
        InteractionHand hand = event.getHand();
        if (!player.level().isClientSide) {
            captureVillager(stack, player, villager, hand);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        event.setCanceled(true);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Villager villager) || villager.isBaby() || !villager.isAlive() || villager.isRemoved()) {
            return InteractionResult.PASS;
        }
        if (stack.has(ModDataComponents.VILLAGER_DATA.get())) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide) {
            captureVillager(stack, player, villager, hand);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    private static void captureVillager(ItemStack stack, Player player, Villager villager, InteractionHand hand) {
        CompoundTag entityTag = new CompoundTag();
        villager.saveWithoutId(entityTag);
        entityTag.remove("UUID");

        ResourceLocation profKey = BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession());
        String profStr = profKey != null ? profKey.toString() : "minecraft:none";
        String customName = villager.hasCustomName() && villager.getCustomName() != null
                ? villager.getCustomName().getString()
                : "";

        ModDataComponents.VillagerCapsuleData data = ModDataComponents.VillagerCapsuleData.of(
                profStr, customName, villager.getVillagerData().getLevel(), entityTag
        );

        ItemStack filled = stack.copyWithCount(1);
        filled.set(ModDataComponents.VILLAGER_DATA.get(), data);

        if (stack.getCount() == 1) {
            player.setItemInHand(hand, filled);
        } else {
            stack.shrink(1);
            if (!player.getInventory().add(filled)) {
                player.drop(filled, false);
            }
        }

        villager.discard();
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 0.8f, 1.3f);
        Component displayName = !customName.isBlank()
                ? Component.literal(customName)
                : VillagerCapsuleHelper.professionDisplayName(profStr);
        player.sendSystemMessage(Component.translatable("message.trisolaris_eras.villager_captured", displayName, data.baseFlops()));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        ModDataComponents.VillagerCapsuleData data = stack.get(ModDataComponents.VILLAGER_DATA.get());
        if (player == null || data == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (context.getLevel() instanceof ServerLevel sl) {
            BlockPos spawnPos = context.getClickedPos().relative(context.getClickedFace());
            Villager villager = EntityType.VILLAGER.create(sl);
            if (villager != null) {
                if (!data.entityData().isEmpty()) {
                    CompoundTag loadTag = data.copyEntityNbt();
                    loadTag.remove("Pos");
                    loadTag.remove("UUID");
                    villager.load(loadTag);
                    if (villager.getHealth() <= 0.0f) {
                        villager.setHealth(villager.getMaxHealth());
                    }
                }
                villager.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, player.getYRot(), 0.0f);
                sl.addFreshEntity(villager);
                stack.remove(ModDataComponents.VILLAGER_DATA.get());
                sl.playSound(null, spawnPos, SoundEvents.VILLAGER_AMBIENT, SoundSource.PLAYERS, 0.9f, 1.0f);
                player.sendSystemMessage(Component.translatable("message.trisolaris_eras.villager_released"));
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        ModDataComponents.VillagerCapsuleData data = stack.get(ModDataComponents.VILLAGER_DATA.get());
        return data != null && data.isNitwit();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModDataComponents.VillagerCapsuleData data = stack.get(ModDataComponents.VILLAGER_DATA.get());
        if (data == null) {
            tooltip.add(Component.translatable("tooltip.trisolaris_eras.villager_capsule.empty").withStyle(ChatFormatting.GRAY));
        } else {
            Component profComp = VillagerCapsuleHelper.professionDisplayName(data.professionId());
            Component nameComp = !data.displayName().isBlank() ? Component.literal(data.displayName()) : profComp;
            tooltip.add(Component.translatable("tooltip.trisolaris_eras.villager_capsule.filled",
                    nameComp, profComp, data.baseFlops())
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.trisolaris_eras.villager_capsule.release_hint")
                    .withStyle(ChatFormatting.GRAY));
            if (data.isNitwit()) {
                tooltip.add(Component.translatable("tooltip.trisolaris_eras.villager_capsule.nitwit_bonus")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
        }
    }
}
