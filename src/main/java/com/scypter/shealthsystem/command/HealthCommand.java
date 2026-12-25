package com.scypter.shealthsystem.command;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.scypter.shealthsystem.SHealthSystem;
import com.scypter.shealthsystem.body.BodyPart;
import com.scypter.shealthsystem.body.HealthData;
import com.scypter.shealthsystem.event.DamageHandler;
import com.scypter.shealthsystem.registry.ModAttachments;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Arrays;

@EventBusSubscriber(modid = SHealthSystem.MODID)
public final class HealthCommand {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var parts = Arrays.stream(BodyPart.VALUES).map(p -> p.id).toList();
        event.getDispatcher().register(Commands.literal("shealth")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("status").executes(HealthCommand::status))
                .then(Commands.literal("heal").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    ModAttachments.get(p).reset();
                    p.setHealth(p.getMaxHealth());
                    return 1;
                }))
                .then(Commands.literal("damage").then(Commands.argument("part", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(parts, b))
                        .then(Commands.argument("amount", FloatArgumentType.floatArg(0)).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            HealthData d = ModAttachments.get(p);
                            if (d.damage(part(ctx), FloatArgumentType.getFloat(ctx, "amount"))) d.pendingDeath = true;
                            else DamageHandler.syncVanillaHealth(p, d);
                            return 1;
                        }))))
                .then(Commands.literal("bleed").then(Commands.argument("part", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(parts, b))
                        .then(Commands.literal("light").executes(ctx -> { mod(ctx).lightBleed[part(ctx).ordinal()] = true; return 1; }))
                        .then(Commands.literal("heavy").executes(ctx -> { mod(ctx).heavyBleed[part(ctx).ordinal()] = true; return 1; }))))
                .then(Commands.literal("fracture").then(Commands.argument("part", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(parts, b))
                        .executes(ctx -> { mod(ctx).fracture[part(ctx).ordinal()] = true; return 1; })))
                .then(Commands.literal("set").then(Commands.argument("stat", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"hydration", "stress", "legStamina", "armStamina", "tinnitus", "concussion", "shock", "infected", "blood", "awake", "zombie", "poison", "arrow_left_leg", "arrow_thorax", "toxicity", "tolerance", "bloodKnown", "coma", "burn_left_arm", "addiction", "sinceDose", "wetness", "bodyTemp", "parasites", "scar_left_leg", "bandage_left_arm"}, b))
                        .then(Commands.argument("value", FloatArgumentType.floatArg(0)).executes(ctx -> {
                            HealthData d = mod(ctx);
                            float v = FloatArgumentType.getFloat(ctx, "value");
                            switch (StringArgumentType.getString(ctx, "stat")) {
                                case "hydration" -> d.hydration = v;
                                case "stress" -> d.stress = v;
                                case "legStamina" -> d.legStamina = v;
                                case "armStamina" -> d.armStamina = v;
                                case "tinnitus" -> d.tinnitusTicks = (int) v;
                                case "concussion" -> d.concussionTicks = (int) v;
                                case "shock" -> d.shockTicks = (int) v;
                                case "infected" -> d.infected = v > 0;
                                case "blood" -> d.blood = v;
                                case "toxicity" -> d.toxicity = v;
                                case "tolerance" -> d.tolerance = v;
                                case "bloodKnown" -> d.bloodKnown = v > 0;
                                case "coma" -> { d.comaTicks = (int) v; d.comaAdrenaline = false; }
                                case "burn_left_arm" -> d.burn[com.scypter.shealthsystem.body.BodyPart.LEFT_ARM.ordinal()] = v > 0;
                                case "addiction" -> d.addiction = v;
                                case "sinceDose" -> d.sinceDose = (int) v;
                                case "wetness" -> d.wetness = v;
                                case "bodyTemp" -> d.bodyTemp = v;
                                case "parasites" -> d.parasiteTicks = v > 0 ? 1 : 0;
                                case "scar_left_leg" -> d.scar[BodyPart.LEFT_LEG.ordinal()] = Math.min(HealthData.MAX_SCARS, (int) v);
                                case "bandage_left_arm" -> { d.dress(BodyPart.LEFT_ARM.ordinal(), true); d.dressing[BodyPart.LEFT_ARM.ordinal()] = Math.max(1, (int) v); }
                                case "awake" -> d.awakeTicks = (int) v;
                                case "zombie" -> { d.zombieStage = (int) v; d.zombieTicks = 20 * 60; }
                                case "poison" -> d.poisonTicks = (int) v;
                                case "arrow_left_leg" -> d.arrows[com.scypter.shealthsystem.body.BodyPart.LEFT_LEG.ordinal()] = (int) v;
                                case "arrow_thorax" -> d.arrows[com.scypter.shealthsystem.body.BodyPart.THORAX.ordinal()] = (int) v;
                                default -> { return 0; }
                            }
                            return 1;
                        })))));
    }

    private static HealthData mod(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        HealthData d = ModAttachments.get(ctx.getSource().getPlayerOrException());
        d.dirty = true;
        return d;
    }

    private static BodyPart part(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        BodyPart p = BodyPart.byId(StringArgumentType.getString(ctx, "part"));
        if (p == null) throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.literal("Unknown body part")).create();
        return p;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        HealthData d = ModAttachments.get(ctx.getSource().getPlayerOrException());
        StringBuilder sb = new StringBuilder();
        for (BodyPart p : BodyPart.VALUES) {
            int i = p.ordinal();
            sb.append(String.format("%s: %.1f/%.1f%s%s%s%n", p.id, d.hp[i], d.maxHp[i],
                    d.lightBleed[i] ? " [LB]" : "", d.heavyBleed[i] ? " [HB]" : "", d.fracture[i] ? " [FR]" : ""));
        }
        sb.append(String.format("hydration %.1f, stamina legs %.0f arms %.0f, stress %.0f, weight %.1fkg, painkiller %ds, infected %s, blood %.0f, awake %d, zombie %d (%ds)",
                d.hydration, d.legStamina, d.armStamina, d.stress, d.weight, d.painkillerTicks / 20, d.infected, d.blood, d.awakeTicks, d.zombieStage, d.zombieTicks / 20));
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private HealthCommand() {}
}
