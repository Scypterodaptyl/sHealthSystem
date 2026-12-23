package com.scypter.shealthsystem.gametest;

import com.mojang.authlib.GameProfile;
import com.scypter.shealthsystem.Config;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.event.Afflictions;
import com.scypter.shealthsystem.event.Environment;
import com.scypter.shealthsystem.event.Hardcore;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModBlocks;
import com.scypter.shealthsystem.registry.ModComponents;
import com.scypter.shealthsystem.registry.ModItems;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class HealthTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    static {
        TESTS.put("hopper_keeps_items", HealthTests::hopperKeepsItems);
        TESTS.put("death_causes", HealthTests::deathCauses);
        TESTS.put("creative_kill", HealthTests::creativeKill);
        TESTS.put("soft_landing", HealthTests::softLanding);
        TESTS.put("treatment_swap", HealthTests::treatmentSwap);
        TESTS.put("arrow_walking", HealthTests::arrowWalking);
        TESTS.put("morphine_survivable", HealthTests::morphineSurvivable);
        TESTS.put("food_heat_is_gradual", HealthTests::foodHeat);
        TESTS.put("tags", HealthTests::tags);
        TESTS.put("coma_give_up", HealthTests::comaGiveUp);
        TESTS.put("coma_wake", HealthTests::comaWake);
        TESTS.put("config_loaded", h -> check(h, Config.SPEC.isLoaded() && Config.damage() == 1f, "server config with defaults"));
    }

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        TESTS.forEach((name, test) -> event.register(Registries.TEST_FUNCTION, SHealthSystem.id(name), () -> h -> { test.accept(h); h.succeed(); }));
    }

    @SubscribeEvent
    public static void tests(RegisterGameTestsEvent event) {
        var env = event.registerEnvironment(SHealthSystem.id("default"));
        for (String name : TESTS.keySet())
            event.registerTest(SHealthSystem.id(name), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, SHealthSystem.id(name)),
                    new TestData<>(env, Identifier.withDefaultNamespace("empty"), 100, 0, true)));
    }

    private static void hopperKeepsItems(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 1, 0);
        h.setBlock(pos, ModBlocks.REMAINS.get());
        Container remains = (Container) h.getLevel().getBlockEntity(h.absolutePos(pos));
        ItemStack left = HopperBlockEntity.addItem(null, remains, new ItemStack(Items.DIAMOND, 5), null);
        check(h, left.getCount() == 5, "remains swallowed hopper items");
    }

    private static void deathCauses(GameTestHelper h) {
        String[] expected = {"zombie_virus", "blood_loss"};
        for (int cause = 1; cause <= 2; cause++) {
            ServerPlayer p = player(h, GameType.SURVIVAL);
            HealthData d = ModAttachments.get(p);
            d.deathCause = cause;
            d.comaUsed = true;
            d.pendingDeath = true;
            tick(p, 2);
            var src = p.getLastDamageSource();
            check(h, p.isDeadOrDying() && src != null && src.getMsgId().endsWith(expected[cause - 1]), "wrong death cause, expected " + expected[cause - 1]);
        }
    }

    private static void creativeKill(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.CREATIVE);
        p.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 10);
        check(h, p.getHealth() == p.getMaxHealth(), "creative player took normal damage");
        p.hurtServer(h.getLevel(), h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        check(h, p.isDeadOrDying(), "/kill does not work in creative");
    }

    private static void softLanding(GameTestHelper h) {
        check(h, falls(h, 0f) == 0, "fracture on slime");
        check(h, falls(h, 1f) > 0, "no fractures on hard ground");
    }

    private static int falls(GameTestHelper h, float multiplier) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        HealthData d = ModAttachments.get(p);
        int n = 0;
        for (int i = 0; i < 100; i++) {
            d.reset();
            CommonHooks.onLivingFall(p, 9, multiplier);
            if (d.anyFracture()) n++;
        }
        return n;
    }

    private static void treatmentSwap(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        HealthData d = ModAttachments.get(p);
        int arm = BodyPart.LEFT_ARM.ordinal();
        d.hp[arm] = 0;
        d.lightBleed[arm] = true;
        d.treatSlot = 1;
        d.treatPart = arm;
        d.treatTicks = d.treatTotal = 40;
        d.treatItem = ModItems.BANDAGE.get();
        p.getInventory().setItem(1, new ItemStack(ModItems.SURGICAL_KIT.get()));
        tick(p, 60);
        check(h, d.hp[arm] <= 0 && d.treatSlot == -1, "swapped item was applied");
    }

    private static void arrowWalking(GameTestHelper h) {
        for (boolean walking : new boolean[]{true, false}) {
            ServerPlayer p = player(h, GameType.SURVIVAL);
            HealthData d = ModAttachments.get(p);
            int leg = BodyPart.LEFT_LEG.ordinal();
            d.arrows[leg] = 1;
            for (int i = 0; i < 200; i++) {
                p.setKnownMovement(walking ? new Vec3(0.2, 0, 0) : Vec3.ZERO);
                tick(p, 1);
            }
            check(h, walking == d.hp[leg] < d.maxHp[leg], "arrow damage, walking=" + walking);
        }
    }

    private static void morphineSurvivable(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        HealthData d = ModAttachments.get(p);
        ModItems.MORPHINE.get().applyTo(p, new ItemStack(ModItems.MORPHINE.get()), BodyPart.THORAX);
        for (int i = 0; i < 6000; i++) {
            p.getFoodData().setFoodLevel(17);
            tick(p, 1);
        }
        check(h, p.isAlive() && d.hydration > 0 && d.hp(BodyPart.HEAD) > 15, "morphine is close to lethal");
    }

    private static void foodHeat(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        long now = h.getLevel().getGameTime() / 6000 * 6000;
        ItemStack meat = new ItemStack(Items.COOKED_BEEF);
        meat.set(ModComponents.MADE_AT.get(), now - 36000);
        p.getInventory().setItem(0, meat);
        Afflictions.ageFood(p, 2.2f);
        check(h, !Afflictions.isSpoiled(h.getLevel(), meat), "food spoiled at once in a hot biome");
        for (int i = 0; i < 24000 / Afflictions.FOOD_PERIOD; i++) Afflictions.ageFood(p, 2.2f);
        long aged = now - 36000 - meat.get(ModComponents.MADE_AT.get());
        check(h, aged == 24000, "extra ageing over a hot day: " + aged);
    }

    private static void tags(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        check(h, Environment.heavyArmor(p) == 1, "iron armor is not hot");
        float[] want = {7f * 1.6f, 7f * 1.3f, 7f * 1.5f, 7f * 0.4f, 1.5f, 1.5f, 0.25f, 0.3f};
        var items = new net.minecraft.world.item.Item[]{Items.NETHERITE_CHESTPLATE, Items.IRON_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.LEATHER_CHESTPLATE,
                Items.IRON_ORE, Items.ANVIL, Items.DIRT, Items.IRON_INGOT};
        for (int i = 0; i < items.length; i++) {
            float w = Environment.weightOf(new ItemStack(items[i]));
            check(h, Math.abs(w - want[i]) < 0.001f, "weight of " + items[i] + " is " + w);
        }
        check(h, Afflictions.isPerishable(new ItemStack(Items.COOKED_BEEF)) && !Afflictions.isPerishable(new ItemStack(Items.BREAD)), "perishable tag");
    }

    private static void comaGiveUp(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        Hardcore.giveUp(p);
        tick(p, 2);
        check(h, p.isAlive(), "gave up while conscious");
        HealthData d = ModAttachments.get(p);
        d.comaTicks = 1000;
        Hardcore.giveUp(p);
        tick(p, 2);
        check(h, p.isDeadOrDying(), "still alive after giving up");
    }

    private static void comaWake(GameTestHelper h) {
        int woke = 0, bled = 0, runs = 300;
        for (int i = 0; i < runs * 2; i++) {
            ServerPlayer p = player(h, GameType.SURVIVAL);
            HealthData d = ModAttachments.get(p);
            d.comaTicks = 1;
            boolean bleeding = i >= runs;
            d.lightBleed[BodyPart.LEFT_ARM.ordinal()] = bleeding;
            tick(p, 3);
            if (p.isAlive()) { if (bleeding) bled++; else woke++; }
        }
        check(h, bled == 0, "woke up while bleeding");
        check(h, woke > 15 && woke < 90, "woke up " + woke + " of " + runs);
    }

    private static void check(GameTestHelper h, boolean ok, String message) {
        h.assertTrue(ok, Component.literal(message));
    }

    private static void tick(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) {
            p.tickCount++;
            p.doTick();
        }
    }

    private static ServerPlayer player(GameTestHelper h, GameType mode) {
        var server = h.getLevel().getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test"), false);
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        p.connection = new ServerGamePacketListenerImpl(server, connection, p, cookie) {
            @Override public boolean hasClientLoaded() { return true; }
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, ChannelFutureListener listener) {}
        };
        p.setGameMode(mode);
        p.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(0, 60, 0))));
        return p;
    }

    private HealthTests() {}
}
