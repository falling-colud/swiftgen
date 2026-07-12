package dev.swiftgen.command;

import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import dev.swiftgen.core.GenMetrics;

/**
 * {@code /swiftgen stats} - per-stage worldgen timings, cache hit rates, generation rate and hook health;
 * {@code /swiftgen reset} - zero the counters (e.g. right before a pre-generation run you want to measure).
 * Requires permission level 2 (singleplayer owners have it by default).
 */
public final class SwiftgenCommand {

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("swiftgen")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("stats").executes(context -> {
                final double rate = GenMetrics.rollRate(System.currentTimeMillis());
                context.getSource().sendSuccess(() -> Component.literal("Swiftgen generation stats:"), false);
                for (final String line : GenMetrics.report())
                    context.getSource().sendSuccess(() -> Component.literal("  " + line), false);
                if (rate > 0)
                    context.getSource().sendSuccess(
                        () -> Component.literal(String.format("  generation rate: %.0f chunks/min (since last stats/rate tick)", rate)), false);
                return 1;
            }))
            .then(Commands.literal("reset").executes(context -> {
                GenMetrics.reset();
                context.getSource().sendSuccess(() -> Component.literal("Swiftgen stats reset."), false);
                return 1;
            })));
    }

    private SwiftgenCommand() {}
}
