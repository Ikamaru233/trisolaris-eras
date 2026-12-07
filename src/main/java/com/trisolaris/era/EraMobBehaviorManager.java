package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Applies era-themed environmental mutations, hostility buffs, and rare named Era Elites
 * to hostile mobs inside affected dimensions, using transient AttributeModifiers (zero custom entity models).
 */
public final class EraMobBehaviorManager {
    public static final String TAG_ELITE_ECLIPSE = "trisolaris_elite_eclipse";
    public static final String TAG_ELITE_EMP = "trisolaris_elite_emp";

    private static final ResourceLocation MOD_CRYO_ARMOR =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "mob_cryo_armor");
    private static final ResourceLocation MOD_ECLIPSE_FOLLOW =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "mob_eclipse_follow");
    private static final ResourceLocation MOD_ECLIPSE_SPEED =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "mob_eclipse_speed");
    private static final ResourceLocation MOD_ZEROG_GRAVITY =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "mob_zerog_gravity");
    private static final ResourceLocation MOD_ELITE_HEALTH =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "mob_elite_health");
    private static final ResourceLocation MOD_ELITE_DAMAGE =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "mob_elite_damage");

    private EraMobBehaviorManager() {
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !EraManager.isAffectedDimension(level)) {
            return;
        }
        if (!(event.getEntity() instanceof Monster mob)) {
            return;
        }
        if (mob.getTags().contains(TAG_ELITE_ECLIPSE) || mob.getTags().contains(TAG_ELITE_EMP)) {
            return;
        }

        EraSavedData data = EraSavedData.get(level.getServer().overworld());
        ResourceLocation eraId = data.getCurrentEraId();

        if (EclipseEra.ID.equals(eraId)
                && (mob instanceof Zombie || mob instanceof Skeleton || mob instanceof Spider)
                && mob.blockPosition().getY() > 30
                && level.random.nextFloat() < 0.12f) {
            promoteElite(mob, TAG_ELITE_ECLIPSE, "entity.trisolaris_eras.eclipse_stalker", ChatFormatting.DARK_PURPLE, 0.45, 0.25);
        } else if (EmpEra.ID.equals(eraId)
                && mob instanceof Skeleton
                && level.random.nextFloat() < 0.12f) {
            promoteElite(mob, TAG_ELITE_EMP, "entity.trisolaris_eras.surge_overloader", ChatFormatting.AQUA, 0.35, 0.25);
        }
    }

    private static void promoteElite(Monster mob, String tag, String nameKey, ChatFormatting color, double hpMul, double dmgMul) {
        mob.addTag(tag);
        mob.setCustomName(Component.translatable(nameKey).withStyle(color, ChatFormatting.BOLD));
        mob.setCustomNameVisible(true);
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && !hp.hasModifier(MOD_ELITE_HEALTH)) {
            hp.addPermanentModifier(new AttributeModifier(MOD_ELITE_HEALTH, hpMul, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            mob.setHealth(mob.getMaxHealth());
        }
        AttributeInstance atk = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null && !atk.hasModifier(MOD_ELITE_DAMAGE)) {
            atk.addPermanentModifier(new AttributeModifier(MOD_ELITE_DAMAGE, dmgMul, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || !EraManager.isAffectedDimension(level)) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof Monster)) {
            return;
        }
        ResourceLocation eraId = EraSavedData.get(level.getServer().overworld()).getCurrentEraId();
        if (ScorchEra.ID.equals(eraId)) {
            victim.igniteForSeconds(3.0f);
        } else if (CryoEra.ID.equals(eraId)) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1, false, true, true));
        } else if (EclipseEra.ID.equals(eraId) && victim.blockPosition().getY() > 40) {
            boolean masked = victim instanceof ServerPlayer sp && ShelterHelper.wearsFiltrationMask(sp);
            if (!masked) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0, false, true, true));
            }
        }
    }

    public static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        if (entity.getTags().contains(TAG_ELITE_ECLIPSE)) {
            int count = 1 + level.random.nextInt(2);
            event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                    new ItemStack(ModItems.SHADOW_CLUSTER.get(), count)));
            event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                    new ItemStack(ModItems.ASTRAL_FRAGMENT.get(), 1)));
        } else if (entity.getTags().contains(TAG_ELITE_EMP)) {
            int count = 1 + level.random.nextInt(2);
            event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                    new ItemStack(ModItems.THUNDER_AMBER.get(), count)));
            event.getDrops().add(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                    new ItemStack(ModItems.ASTRAL_FRAGMENT.get(), 1)));
        }
    }

    /**
     * Called at 1Hz from EraManager to apply/refresh/clean era mutations on hostile mobs within 48 blocks of players.
     */
    public static void tickNearbyMobs(ServerLevel overworld, EraSavedData data) {
        ResourceLocation eraId = data.getCurrentEraId();
        Set<UUID> visited = new HashSet<>();

        for (ServerPlayer player : overworld.getServer().getPlayerList().getPlayers()) {
            if (!EraManager.isInAffectedDimension(player)) continue;
            ServerLevel level = player.serverLevel();
            AABB box = player.getBoundingBox().inflate(48.0);
            for (Monster mob : level.getEntitiesOfClass(Monster.class, box)) {
                if (!visited.add(mob.getUUID())) continue;
                syncMobForEra(level, mob, eraId);
            }
        }
    }

    private static void syncMobForEra(ServerLevel level, Monster mob, ResourceLocation eraId) {
        // Cryo armor
        AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            if (CryoEra.ID.equals(eraId)) {
                if (!armor.hasModifier(MOD_CRYO_ARMOR)) {
                    armor.addTransientModifier(new AttributeModifier(MOD_CRYO_ARMOR, 6.0, AttributeModifier.Operation.ADD_VALUE));
                }
            } else {
                armor.removeModifier(MOD_CRYO_ARMOR);
            }
        }

        // Eclipse heightened hostility (follow range + speed)
        AttributeInstance follow = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            if (EclipseEra.ID.equals(eraId) && mob.blockPosition().getY() > 25) {
                if (!follow.hasModifier(MOD_ECLIPSE_FOLLOW)) {
                    follow.addTransientModifier(new AttributeModifier(MOD_ECLIPSE_FOLLOW, 16.0, AttributeModifier.Operation.ADD_VALUE));
                }
            } else {
                follow.removeModifier(MOD_ECLIPSE_FOLLOW);
            }
        }
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            if (EclipseEra.ID.equals(eraId) && mob.blockPosition().getY() > 25) {
                if (!speed.hasModifier(MOD_ECLIPSE_SPEED)) {
                    speed.addTransientModifier(new AttributeModifier(MOD_ECLIPSE_SPEED, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            } else {
                speed.removeModifier(MOD_ECLIPSE_SPEED);
            }
        }

        // Zero-G low gravity mobs
        AttributeInstance grav = mob.getAttribute(Attributes.GRAVITY);
        if (grav != null) {
            if (ZeroGEra.ID.equals(eraId)) {
                if (!grav.hasModifier(MOD_ZEROG_GRAVITY)) {
                    grav.addTransientModifier(new AttributeModifier(MOD_ZEROG_GRAVITY, -0.70, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            } else {
                grav.removeModifier(MOD_ZEROG_GRAVITY);
            }
        }

        // Scorch: undead immune to sunburn + frenzied speed
        if (ScorchEra.ID.equals(eraId)) {
            if (mob instanceof Zombie || mob instanceof Skeleton) {
                mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, false));
            }
        }

        // EMP: cleanly charge exposed Creepers into Charged Creepers without lightning fire/damage
        if (EmpEra.ID.equals(eraId) && mob instanceof Creeper creeper && !creeper.isPowered()
                && level.canSeeSky(creeper.blockPosition()) && level.random.nextFloat() < 0.08f) {
            CompoundTag tag = new CompoundTag();
            creeper.addAdditionalSaveData(tag);
            tag.putBoolean("powered", true);
            creeper.readAdditionalSaveData(tag);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, creeper.getX(), creeper.getY() + 1.0, creeper.getZ(), 10, 0.4, 0.6, 0.4, 0.06);
        }

        // Elite aura particles
        if (mob.getTags().contains(TAG_ELITE_ECLIPSE)) {
            level.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY() + 1.0, mob.getZ(), 3, 0.35, 0.5, 0.35, 0.01);
        } else if (mob.getTags().contains(TAG_ELITE_EMP)) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mob.getX(), mob.getY() + 1.0, mob.getZ(), 3, 0.35, 0.5, 0.35, 0.02);
        }
    }
}
