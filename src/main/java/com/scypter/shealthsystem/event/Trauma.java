package com.scypter.shealthsystem.event;

import com.scypter.shealthsystem.registry.ModTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public enum Trauma {
    SLASHING, BLUNT, PIERCING, OTHER;

    public static Trauma of(DamageSource src) {
        Entity direct = src.getDirectEntity(), attacker = src.getEntity();
        if (direct instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow) return PIERCING;
        if (src.is(DamageTypes.THORNS) || src.is(DamageTypes.CACTUS) || src.is(DamageTypes.SWEET_BERRY_BUSH)
                || src.is(DamageTypes.STING) || src.is(DamageTypes.STALAGMITE) || src.is(DamageTypes.FALLING_STALACTITE)) return PIERCING;
        if (src.is(DamageTypeTags.IS_FALL) || src.is(DamageTypeTags.IS_EXPLOSION) || src.is(DamageTypes.FALLING_ANVIL)
                || src.is(DamageTypes.FALLING_BLOCK) || src.is(DamageTypes.FLY_INTO_WALL) || src.is(DamageTypes.MACE_SMASH)) return BLUNT;
        if (attacker instanceof LivingEntity le && direct == attacker) {
            ItemStack held = le.getMainHandItem();
            if (held.is(ModTags.BLUNT)) return BLUNT;
            if (held.is(ModTags.SLASHING)) return SLASHING;
            if (held.is(ModTags.PIERCING)) return PIERCING;
            if (le instanceof net.minecraft.world.entity.animal.golem.IronGolem || le instanceof net.minecraft.world.entity.monster.Ravager
                    || le instanceof net.minecraft.world.entity.monster.warden.Warden || le instanceof net.minecraft.world.entity.monster.hoglin.Hoglin
                    || le instanceof net.minecraft.world.entity.monster.Zoglin) return BLUNT;
            if (le instanceof Player) return held.isEmpty() ? BLUNT : SLASHING;
            return SLASHING;
        }
        return OTHER;
    }

    public static boolean weakArmor(Player p, EquipmentSlot slot) {
        ItemStack s = p.getItemBySlot(slot);
        if (s.isEmpty()) return true;
        if (s.is(ModTags.WEAK_ARMOR)) return true;
        return s.isDamageableItem() && s.getMaxDamage() > 0 && s.getDamageValue() > s.getMaxDamage() / 2;
    }
}
