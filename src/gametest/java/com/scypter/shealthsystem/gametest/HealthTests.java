package com.scypter.shealthsystem.gametest;

import com.mojang.authlib.GameProfile;
import com.scypter.shealthsystem.Config;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.event.Afflictions;
import com.scypter.shealthsystem.event.Aid;
import com.scypter.shealthsystem.event.Environment;
import com.scypter.shealthsystem.event.Hardcore;
import com.scypter.shealthsystem.event.Threats;
import com.scypter.shealthsystem.registry.ModAttachments;
import com.scypter.shealthsystem.registry.ModBlocks;
import com.scypter.shealthsystem.registry.ModComponents;
import com.scypter.shealthsystem.registry.ModItems;
import com.scypter.shealthsystem.registry.ModVillagers;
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
        TESTS.put("aid_other_player", HealthTests::aidOther);
        TESTS.put("aid_limits", HealthTests::aidLimits);
        TESTS.put("aid_arrow_coma", HealthTests::aidArrowComa);
        TESTS.put("drag_coma", HealthTests::dragComa);
        TESTS.put("medicine_loot", HealthTests::medicineLoot);
        TESTS.put("medic_villager", HealthTests::medicVillager);
        TESTS.put("advancements", HealthTests::advancements);
        TESTS.put("scars", HealthTests::scars);
        TESTS.put("dirty_bandage", HealthTests::dirtyBandage);
        TESTS.put("blood_scent", HealthTests::bloodScent);
        TESTS.put("full_moon", HealthTests::fullMoon);
        TESTS.put("health_data_sync", HealthTests::dataSync);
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

    private static void scars(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        p.setNoGravity(true);
        HealthData d = ModAttachments.get(p);
        int leg = BodyPart.LEFT_LEG.ordinal();
        for (int i = 0; i < 2; i++) {
            d.hp[leg] = 0;
            ModItems.SURGICAL_KIT.get().applyTo(p, new ItemStack(ModItems.SURGICAL_KIT.get()), BodyPart.LEFT_LEG);
        }
        d.infected = d.fever = false;
        check(h, d.scar[leg] == 2 && d.fractureRisk(BodyPart.LEFT_LEG) == 2f, "surgery scars " + d.scar[leg]);
        var ointment = ModItems.SCAR_OINTMENT.get();
        for (int left = 1; left >= 0; left--) {
            float before = d.maxHp[leg];
            ointment.applyTo(p, new ItemStack(ointment), BodyPart.LEFT_LEG);
            check(h, d.scar[leg] == left + 1 && !ointment.canTreat(d, BodyPart.LEFT_LEG), "scar healed at once");
            d.scarHeal[leg] = 5;
            tick(p, 6);
            check(h, d.scar[leg] == left && d.maxHp[leg] > before, "scar did not heal");
        }
        check(h, d.maxHp[leg] == BodyPart.LEFT_LEG.baseMax && !ointment.canTreat(d, BodyPart.LEFT_LEG), "health not restored");
    }

    private static void dirtyBandage(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        p.setNoGravity(true);
        HealthData d = ModAttachments.get(p);
        var bandage = ModItems.BANDAGE.get();
        int arm = BodyPart.LEFT_ARM.ordinal();
        d.lightBleed[arm] = true;
        bandage.applyTo(p, new ItemStack(bandage), BodyPart.LEFT_ARM);
        check(h, !d.lightBleed[arm] && d.dressing[arm] > 0 && !bandage.canTreat(d, BodyPart.LEFT_ARM), "fresh bandage");
        int ticks = 0;
        while (!d.dirtyDressing(arm) && ticks < 8000) { feed(p, d); tick(p, 1); ticks++; }
        check(h, d.dirtyDressing(arm) && ticks > 3000, "bandage dirty after " + ticks);
        check(h, bandage.canTreat(d, BodyPart.LEFT_ARM), "dirty bandage cannot be changed");
        boolean infected = false;
        for (int i = 0; i < 40000 && !infected; i++) { feed(p, d); tick(p, 1); infected = d.pendingInfectionTicks > 0; }
        check(h, infected, "dirty bandage never infects");
        bandage.applyTo(p, new ItemStack(bandage), BodyPart.LEFT_ARM);
        check(h, !d.dirtyDressing(arm) && d.woundTicks[arm] < HealthData.WOUND_HEAL, "bandage not changed");
        for (int i = 0; i < 7000 && d.dressing[arm] > 0; i++) { feed(p, d); tick(p, 1); }
        check(h, d.dressing[arm] == 0, "wound did not heal after one change");
    }

    private static void feed(ServerPlayer p, HealthData d) {
        p.getFoodData().setFoodLevel(20);
        d.hydration = 100;
        d.awakeTicks = 0;
    }

    private static void bloodScent(GameTestHelper h) {
        ServerPlayer p = player(h, GameType.SURVIVAL);
        HealthData d = ModAttachments.get(p);
        check(h, Threats.scentRadius(p, d) == 0, "scent without blood");
        d.lightBleed[0] = true;
        double light = Threats.scentRadius(p, d);
        d.heavyBleed[1] = true;
        check(h, light > 0 && Threats.scentRadius(p, d) == light * 2, "heavy bleeding is not smelled further");
    }

    private static void fullMoon(GameTestHelper h) {
        var level = h.getLevel();
        long before = level.getDayTime();
        int[] elites = new int[2];
        for (int day = 0; day < 2; day++) {
            level.setDayTime(day * 4 * 24000L + 18000);
            level.environmentAttributes().invalidateTickCache();
            level.updateSkyBrightness();
            check(h, Threats.fullMoon(level, h.absolutePos(BlockPos.ZERO)) == (day == 0), "full moon on day " + day * 4);
            for (int i = 0; i < 300; i++) {
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                z.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(0, 120, 0))));
                level.addFreshEntity(z);
                if (z.getTags().contains(Hardcore.ELITE)) elites[day]++;
                z.discard();
            }
        }
        level.setDayTime(before);
        level.environmentAttributes().invalidateTickCache();
        level.updateSkyBrightness();
        check(h, elites[0] > 35 && elites[0] < 90 && elites[1] == 0, "elites: full moon " + elites[0] + ", new moon " + elites[1]);
    }

    private static void dataSync(GameTestHelper h) {
        HealthData d = new HealthData();
        d.scar[3] = 2;
        d.scarHeal[3] = 500;
        d.dressing[4] = HealthData.DRESSING_CLEAN;
        d.dressing[5] = 7;
        d.bodyTemp = 35.5f;
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        d.write(buf);
        HealthData r = HealthData.read(buf);
        check(h, buf.readableBytes() == 0 && r.bodyTemp == 35.5f && r.scar[3] == 2 && r.scarHeal[3] == 500 && r.dirtyDressing(4) && r.dressing[5] > 0 && !r.dirtyDressing(5), "sync mismatch");
    }

    private static ServerPlayer[] pair(GameTestHelper h) {
        ServerPlayer medic = player(h, GameType.SURVIVAL), target = player(h, GameType.SURVIVAL);
        medic.setNoGravity(true);
        target.setNoGravity(true);
        h.getLevel().addNewPlayer(medic);
        h.getLevel().addNewPlayer(target);
        target.setPos(medic.position().add(2, 0, 0));
        return new ServerPlayer[]{medic, target};
    }

    private static void leave(GameTestHelper h, ServerPlayer... players) {
        for (ServerPlayer p : players) h.getLevel().removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
    }

    private static void aidOther(GameTestHelper h) {
        ServerPlayer[] p = pair(h);
        HealthData d = ModAttachments.get(p[0]), td = ModAttachments.get(p[1]);
        int arm = BodyPart.LEFT_ARM.ordinal();
        td.lightBleed[arm] = d.lightBleed[arm] = true;
        p[0].getInventory().setItem(3, new ItemStack(ModItems.BANDAGE.get(), 2));
        Aid.handle(p[0], 3, arm);
        check(h, d.treatTicks == 0, "treated without examining first");
        Aid.examine(p[0], p[1], false);
        Aid.handle(p[0], 3, arm);
        tick(p[0], 60);
        check(h, !td.lightBleed[arm] && d.lightBleed[arm], "bandage did not go to the patient");
        check(h, p[0].getInventory().getItem(3).getCount() == 1, "bandage count " + p[0].getInventory().getItem(3).getCount());
        check(h, done(p[0], "helper") && !done(p[1], "helper"), "helper advancement");
        leave(h, p);
    }

    private static void aidLimits(GameTestHelper h) {
        ServerPlayer[] p = pair(h);
        HealthData d = ModAttachments.get(p[0]), td = ModAttachments.get(p[1]);
        int leg = BodyPart.LEFT_LEG.ordinal();
        td.fracture[leg] = true;
        p[0].getInventory().setItem(1, new ItemStack(ModItems.SPLINT.get()));
        p[0].getInventory().setItem(2, new ItemStack(ModItems.IBUPROFEN.get()));
        Aid.examine(p[0], p[1], false);
        Aid.handle(p[0], 1, leg);
        tick(p[0], 20);
        check(h, d.treatTicks > 0, "splint not started");
        p[1].setPos(p[1].position().add(6, 0, 0));
        tick(p[0], 100);
        check(h, td.fracture[leg] && d.treatTarget == null && p[0].getInventory().getItem(1).getCount() == 1, "treated from afar");
        p[1].setPos(p[0].position().add(2, 0, 0));
        Aid.examine(p[0], p[1], false);
        td.comaTicks = 1000;
        Aid.handle(p[0], 2, BodyPart.THORAX.ordinal());
        check(h, d.treatTarget == null, "pills given to an unconscious player");
        leave(h, p);
    }

    private static void aidArrowComa(GameTestHelper h) {
        ServerPlayer[] p = pair(h);
        HealthData td = ModAttachments.get(p[1]);
        int chest = BodyPart.THORAX.ordinal();
        td.arrows[chest] = 1;
        td.hp[chest] = 1;
        td.comaTicks = 5000;
        p[0].getInventory().setItem(0, new ItemStack(ModItems.ADRENALINE.get()));
        Aid.examine(p[0], p[1], false);
        Aid.handle(p[0], Aid.ARROW_SLOT, chest);
        tick(p[0], 70);
        check(h, td.arrows[chest] == 0 && td.hp[chest] >= 1, "arrow removal");
        Aid.handle(p[0], 0, chest);
        tick(p[0], 40);
        check(h, td.comaAdrenaline && p[0].getInventory().getItem(0).isEmpty(), "adrenaline does not prepare for the defibrillator");
        tick(p[1], 3);
        check(h, p[1].isAlive() && td.inComa(), "patient died");
        leave(h, p);
    }

    private static void dragComa(GameTestHelper h) {
        ServerPlayer[] p = pair(h);
        HealthData d = ModAttachments.get(p[0]), td = ModAttachments.get(p[1]);
        td.comaTicks = 5000;
        Aid.toggleDrag(p[0], p[1]);
        p[1].setPos(p[0].position().add(3, 0, 0));
        tick(p[0], 1);
        check(h, p[1].getDeltaMovement().x < -0.1, "patient is not pulled: " + p[1].getDeltaMovement());
        td.comaTicks = 0;
        tick(p[0], 1);
        check(h, d.dragTarget == null, "still dragging a conscious player");
        leave(h, p);
    }

    private static void medicineLoot(GameTestHelper h) {
        String[] chests = {"village/village_plains_house", "abandoned_mineshaft", "simple_dungeon", "shipwreck_supply", "stronghold_corridor", "ancient_city", "end_city_treasure"};
        for (String name : chests) {
            var table = h.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace("chests/" + name)));
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            int with = 0;
            for (int i = 0; i < 200; i++)
                if (table.getRandomItems(params).stream().anyMatch(s -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals(SHealthSystem.MODID))) with++;
            check(h, with > 70 && with < 170, name + " had medicine in " + with + " of 200");
        }
    }

    private static void medicVillager(GameTestHelper h) {
        var state = ModBlocks.MEDICAL_TABLE.get().defaultBlockState();
        var poi = net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(state);
        check(h, poi.isPresent() && poi.get().is(net.minecraft.tags.PoiTypeTags.ACQUIRABLE_JOB_SITE), "table is not a job site");
        var villager = h.spawn(net.minecraft.world.entity.EntityType.VILLAGER, new BlockPos(0, 2, 0));
        for (int level = 1; level <= 5; level++) {
            villager.setVillagerData(villager.getVillagerData().withProfession(ModVillagers.MEDIC).withLevel(level));
            villager.setOffers(null);
            check(h, villager.getOffers().size() == 2, "offers at level " + level + ": " + villager.getOffers().size());
        }
        villager.discard();
    }

    private static void advancements(GameTestHelper h) {
        for (String name : new String[]{"root", "bandage", "tourniquet", "splint", "surgery", "painkiller", "arrow", "water", "burn", "infection", "virus",
                "rig", "backpack", "blood_type", "transfusion", "helper", "rescue", "survivor", "scar"})
            check(h, h.getLevel().getServer().getAdvancements().get(SHealthSystem.id(name)) != null, "no advancement " + name);
        ServerPlayer p = player(h, GameType.SURVIVAL);
        ModItems.BOILED_WATER.get().applyTo(p, new ItemStack(ModItems.BOILED_WATER.get()), BodyPart.THORAX);
        check(h, done(p, "water") && !done(p, "bandage"), "water advancement");
    }

    private static boolean done(ServerPlayer p, String name) {
        return p.getAdvancements().getOrStartProgress(p.level().getServer().getAdvancements().get(SHealthSystem.id(name))).isDone();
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
