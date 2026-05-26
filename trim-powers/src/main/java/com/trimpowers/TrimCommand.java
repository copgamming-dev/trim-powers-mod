package com.trimpowers;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/**
 * Handles all /trimpowers subcommands sent from keybinds.
 */
public class TrimCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("trimpowers")
            .then(Commands.argument("action", StringArgumentType.word())
                .executes(ctx -> {
                    String action = StringArgumentType.getString(ctx, "action");
                    CommandSourceStack source = ctx.getSource();
                    if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
                    if (!TrimUniqueSystem.hasFullMatchingSet(player)) {
                        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "\u00a77\u26A0 You need a full matching trim set!"), true);
                        return 0;
                    }
                    handleAction(player, action);
                    return 1;
                }))
            // disguise subcommand: /trimpowers disguise <name>
            .then(Commands.literal("disguise")
                .then(Commands.argument("target", StringArgumentType.word())
                    .executes(ctx -> {
                        String target = StringArgumentType.getString(ctx, "target");
                        CommandSourceStack source = ctx.getSource();
                        if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
                        if (target.equals("__revert__")) {
                            HostTrimAbilityNew.undisguise(player);
                        } else {
                            HostTrimAbilityNew.disguiseAs(player, target, player.getServer());
                        }
                        return 1;
                    })))
            // cannon fire
            .then(Commands.literal("cannon")
                .executes(ctx -> {
                    CommandSourceStack source = ctx.getSource();
                    if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
                    if (TrimUniqueSystem.hasFullMatchingSet(player))
                        CoastTrimAbility.fireCannons(player);
                    return 1;
                }))
        );
    }

    private static void handleAction(ServerPlayer player, String action) {
        switch (action) {
            case "tide"        -> TideWaveAbility.activate(player);
            case "eye_charge"  -> EyeTrimAbility.onCharging(player);
            case "eye_release" -> EyeTrimAbility.onRelease(player);
            case "revolver"    -> CoastTrimAbility.fireRevolverFromCommand(player);
            case "cannon"      -> CoastTrimAbility.fireCannons(player);
        }
    }
}
