package com.queenbee.hotfrost;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/** /survival: how you're doing. /survival guide. Staff: /survival admin set temp|thirst <player> <value>, /survival admin reload. */
public final class SurvivalCommands {

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("survival")
                .executes(c -> status(c.getSource().getPlayerOrException()))
                .then(Commands.literal("debug").executes(c -> {
                        ServerPlayer p = c.getSource().getPlayerOrException();
                        p.sendSystemMessage(Component.literal("Heat sources: " + Climate.debugSources(p.serverLevel(), p.blockPosition(), SurvivalConfig.get())).withStyle(ChatFormatting.YELLOW));
                        return 1;
                    }))
                .then(Commands.literal("guide").executes(c -> SurvivalGuide.give(c.getSource().getPlayerOrException())))
                .then(Commands.literal("admin").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("reload").executes(c -> {
                            SurvivalConfig.load(); SurvivalConfig.resolveBlocks();
                            c.getSource().sendSuccess(() -> Component.literal("Survival config reloaded."), true);
                            return 1;
                        }))
                        .then(Commands.literal("set")
                                .then(Commands.literal("temp").then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("value", IntegerArgumentType.integer(-100, 100)).executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            Survival.of(p).temp = IntegerArgumentType.getInteger(c, "value");
                                            c.getSource().sendSuccess(() -> Component.literal("Set " + p.getGameProfile().getName() + "'s temperature."), true);
                                            return 1;
                                        }))))
                                .then(Commands.literal("thirst").then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("value", IntegerArgumentType.integer(0, 20)).executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            Survival.of(p).thirst = IntegerArgumentType.getInteger(c, "value");
                                            c.getSource().sendSuccess(() -> Component.literal("Set " + p.getGameProfile().getName() + "'s thirst."), true);
                                            return 1;
                                        })))))));
    }

    static int status(ServerPlayer p) {
        Stats s = Survival.of(p);
        SurvivalConfig.Settings c = SurvivalConfig.get();
        String feel = s.temp <= -75 ? "freezing" : s.temp <= -50 ? "very cold" : s.temp <= -20 ? "chilly"
                : s.temp >= 75 ? "overheating" : s.temp >= 50 ? "very hot" : s.temp >= 20 ? "warm" : "comfortable";
        boolean paused = SurvivalTick.exempt(p);
        float level = paused ? Climate.air(p, c, null) : s.lastLevel;   // creative/spectator: body temp is frozen, so read the air live
        String air = level < c.comfortLow ? "cold" : level > c.comfortHigh ? "hot" : "mild";
        p.sendSystemMessage(Component.literal("You feel " + feel + " (" + Math.round(s.temp) + "). The air here is " + air
                + String.format(Locale.ROOT, " (%.2f).", level)).withStyle(ChatFormatting.GOLD));
        if (paused) p.sendSystemMessage(Component.literal("Temperature is paused in creative/spectator. Switch to survival to feel it.").withStyle(ChatFormatting.GRAY));
        if (SurvivalTick.thirstFor(p)) p.sendSystemMessage(Component.literal("Thirst: " + s.thirst + " / 20.").withStyle(ChatFormatting.AQUA));
        else p.sendSystemMessage(Component.literal("You don't get thirsty.").withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private SurvivalCommands() {}
}
