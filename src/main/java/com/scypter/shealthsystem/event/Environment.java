package com.scypter.shealthsystem.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.LightLayer;

public final class Environment {

    public static boolean isUnsanitary(Player p) {
        BlockPos pos = p.blockPosition();
        var level = p.level();
        var biome = level.getBiome(pos);
        if (biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) return true;
        if (!level.canSeeSky(pos) && pos.getY() < level.getSeaLevel() - 8) return true;
        return level.getBrightness(LightLayer.BLOCK, pos) < 4 && level.getBrightness(LightLayer.SKY, pos) < 4;
    }

    public static boolean badAir(Player p) {
        var head = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        if (head.is(com.scypter.shealthsystem.registry.ModItems.RESPIRATOR.get()) || head.is(com.scypter.shealthsystem.registry.ModItems.CLOTH_MASK.get())) return false;
        BlockPos pos = p.blockPosition();
        var level = p.level();
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return false;
        if (pos.getY() < 0 && !level.canSeeSky(pos)) return true;
        if (level.getBiome(pos).is(Biomes.DEEP_DARK)) return true;
        return level instanceof net.minecraft.server.level.ServerLevel sl
                && sl.structureManager().getStructureWithPieceAt(pos, net.minecraft.tags.StructureTags.MINESHAFT).isValid();
    }

    public static int heavyArmor(Player p) {
        int n = 0;
        for (var slot : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
            var s = p.getItemBySlot(slot);
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
            if (id.startsWith("iron_") || id.startsWith("netherite_") || id.startsWith("diamond_")) n++;
        }
        return n;
    }

    public static boolean hot(Player p) {
        return p.level().dimension() == net.minecraft.world.level.Level.NETHER || p.level().getBiome(p.blockPosition()).value().getBaseTemperature() >= 1.5f;
    }

    public static boolean isDark(Player p) {
        return p.level().getMaxLocalRawBrightness(p.blockPosition()) < 5;
    }

    public static float weightOf(ItemStack s) {
        if (s.isEmpty()) return 0f;
        float per;
        var item = s.getItem();
        var equip = s.get(DataComponents.EQUIPPABLE);
        if (equip != null && equip.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
            if (s.is(ItemTags.HEAD_ARMOR) || equip.slot() == EquipmentSlot.HEAD) per = 2.0f;
            else if (equip.slot() == EquipmentSlot.CHEST) per = 7.0f;
            else if (equip.slot() == EquipmentSlot.LEGS) per = 5.0f;
            else per = 2.0f;
            String name = item.toString();
            if (name.contains("netherite")) per *= 1.6f;
            else if (name.contains("diamond") || name.contains("iron")) per *= 1.3f;
            else if (name.contains("leather")) per *= 0.4f;
            else if (name.contains("gold")) per *= 1.5f;
        } else if (s.has(DataComponents.WEAPON) || s.has(DataComponents.TOOL)) {
            per = s.is(ItemTags.AXES) ? 2.5f : 1.5f;
        } else if (item == Items.SHIELD) {
            per = 4.5f;
        } else if (item instanceof BlockItem) {
            String name = item.toString();
            per = (name.contains("ore") || name.contains("iron_block") || name.contains("gold_block") || name.contains("netherite") || name.contains("anvil")) ? 1.5f : 0.25f;
        } else if (s.is(Items.IRON_INGOT) || s.is(Items.GOLD_INGOT) || s.is(Items.NETHERITE_INGOT) || s.is(Items.COPPER_INGOT)) {
            per = 0.3f;
        } else if (s.has(DataComponents.FOOD)) {
            per = 0.15f;
        } else {
            per = 0.05f;
        }
        return per * s.getCount();
    }

    public static float inventoryWeight(Player p) {
        float total = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) total += weightOf(inv.getItem(i));
        return total;
    }

    private Environment() {}
}
