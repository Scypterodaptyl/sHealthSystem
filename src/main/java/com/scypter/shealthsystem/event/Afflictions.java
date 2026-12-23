package com.scypter.shealthsystem.event;

import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.block.RemainsBlockEntity;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModBlocks;
import com.scypter.shealthsystem.registry.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Iterator;
import java.util.Set;

@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class Afflictions {

    private static final Set<Item> PERISHABLE = Set.of(Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON,
            Items.COOKED_RABBIT, Items.COOKED_COD, Items.COOKED_SALMON, Items.MUSHROOM_STEW, Items.BEETROOT_SOUP, Items.RABBIT_STEW,
            Items.SUSPICIOUS_STEW);

    private static final long BUCKET = 6000;

    private static final long SHELF_LIFE = 72000;

    public static boolean isPerishable(ItemStack s) { return PERISHABLE.contains(s.getItem()); }

    public static float heat(Level level, Player p) {
        float t = level.getBiome(p.blockPosition()).value().getBaseTemperature();
        if (t >= 1.5f) return 2.2f;
        if (t >= 0.9f) return 1.4f;
        if (t <= 0.15f) return 0.5f;
        return 1f;
    }

    public static float freshness(Level level, ItemStack s, Player p) {
        Long made = s.get(ModComponents.MADE_AT.get());
        if (made == null || !isPerishable(s)) return -1;
        return (level.getGameTime() - made) * heat(level, p) / (float) SHELF_LIFE;
    }

    public static boolean isSpoiled(Level level, ItemStack s, Player p) {
        return freshness(level, s, p) >= 1f;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0) return;
        long stamp = p.level().getGameTime() / BUCKET * BUCKET;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && isPerishable(s) && !s.has(ModComponents.MADE_AT.get())) s.set(ModComponents.MADE_AT.get(), stamp);
        }
    }

    private static float jamChance(ItemStack s) {
        if (!s.isDamageableItem() || s.getMaxDamage() <= 0) return 0;
        float cond = 1f - s.getDamageValue() / (float) s.getMaxDamage();
        return cond >= 0.45f ? 0 : (0.45f - cond) / 0.45f * 0.35f;
    }

    private static void malfunction(ServerPlayer p, ItemStack s, String key, int cooldown) {
        HealthData d = ModAttachments.get(p);
        d.armStamina = Math.max(0f, d.armStamina - 10f);
        d.dirty = true;
        p.getCooldowns().addCooldown(s, cooldown);
        p.level().playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 0.8f, 0.5f);
        p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GOLD), true);
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        ItemStack s = event.getItem();
        if (!(s.getItem() instanceof BowItem) && !(s.getItem() instanceof CrossbowItem)) return;
        if (p.getRandom().nextFloat() < jamChance(s)) {
            event.setCanceled(true);
            malfunction(p, s, s.getItem() instanceof BowItem ? "msg.shealthsystem.string_slipped" : "msg.shealthsystem.crossbow_jam", 30);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        ItemStack s = p.getMainHandItem();
        if (!s.has(DataComponents.WEAPON) && !s.is(ItemTags.AXES)) return;
        if (p.getRandom().nextFloat() < jamChance(s) * 0.6f) {
            event.setCanceled(true);
            p.resetAttackStrengthTicker();
            malfunction(p, s, "msg.shealthsystem.weapon_caught", 15);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || p.isCreative()) return;
        ItemStack s = p.getMainHandItem();
        if (s.isEmpty() || !s.isDamageableItem()) return;
        if (p.getRandom().nextFloat() < jamChance(s) * 0.4f) {
            event.setCanceled(true);
            malfunction(p, s, "msg.shealthsystem.tool_caught", 15);
        }
    }

    @SubscribeEvent
    public static void onSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() != null || event.getEntity().isCreative()) return;
        HealthData d = ModAttachments.get(event.getEntity());
        boolean pain = !d.painSuppressed() && (d.anyFracture() || d.anyArrow() || d.totalHp() / d.totalMax() < 0.35f);
        if (d.anyBleeding()) event.setProblem(new Player.BedSleepingProblem(Component.translatable("msg.shealthsystem.cant_sleep_bleeding")));
        else if (pain) event.setProblem(new Player.BedSleepingProblem(Component.translatable("msg.shealthsystem.cant_sleep_pain")));
    }

    @SubscribeEvent
    public static void onInteract(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof ServerPlayer target)) return;
        if (!p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        com.scypter.shealthsystem.network.InspectPayload.send(p, target, false);
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p)) return;
        HealthData d = ModAttachments.get(p);
        if (d.zombieStage < 3) return;
        ServerLevel level = p.level();
        Zombie z = EntityType.ZOMBIE.create(level, EntitySpawnReason.CONVERSION);
        if (z == null) return;
        z.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
        if (!Hardcore.keepInv(p)) for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR && slot.getType() != EquipmentSlot.Type.HAND) continue;
            ItemStack s = p.getItemBySlot(slot);
            if (s.isEmpty()) continue;
            z.setItemSlot(slot, s.copy());
            z.setDropChance(slot, 1f);
            p.setItemSlot(slot, ItemStack.EMPTY);
        }
        z.setCustomName(p.getName().copy().withStyle(ChatFormatting.DARK_GREEN));
        z.setPersistenceRequired();
        level.addFreshEntity(z);
        level.playSound(null, p.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.HOSTILE, 1f, 0.8f);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || event.getDrops().isEmpty()) return;
        ServerLevel level = p.level();
        BlockPos pos = findSpot(level, p.blockPosition());
        if (pos == null) return;
        level.setBlockAndUpdate(pos, ModBlocks.REMAINS.get().defaultBlockState());
        if (!(level.getBlockEntity(pos) instanceof RemainsBlockEntity be)) return;
        be.owner = p.getGameProfile().name();
        Iterator<ItemEntity> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemEntity e = it.next();
            if (be.add(e.getItem().copy())) it.remove();
        }
        be.setChanged();
    }

    private static BlockPos findSpot(ServerLevel level, BlockPos origin) {
        for (int dy = 0; dy <= 3; dy++) {
            for (BlockPos pos : new BlockPos[]{origin.above(dy), origin.above(dy).north(), origin.above(dy).south(), origin.above(dy).east(), origin.above(dy).west()}) {
                if (level.isOutsideBuildHeight(pos)) continue;
                BlockState st = level.getBlockState(pos);
                if ((st.isAir() || st.canBeReplaced()) && st.getFluidState().isEmpty() && !level.getBlockState(pos.below()).isAir()) return pos;
            }
        }
        BlockState st = level.getBlockState(origin);
        return st.isAir() || st.canBeReplaced() ? origin : null;
    }

    private Afflictions() {}
}
