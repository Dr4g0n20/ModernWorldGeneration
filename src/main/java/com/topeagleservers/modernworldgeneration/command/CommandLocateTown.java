package com.topeagleservers.modernworldgeneration.command;

import com.topeagleservers.modernworldgeneration.world.structure.PlainsTownGenerator;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

public class CommandLocateTown extends CommandBase {
    private final PlainsTownGenerator townGenerator = new PlainsTownGenerator();

    @Override
    public String getName() {
        return "mwtown";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/mwtown";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
        throws CommandException {
        if (args.length != 0) {
            throw new CommandException("Usage: " + getUsage(sender));
        }

        World world = sender.getEntityWorld();
        if (world.isRemote) {
            return;
        }

        BlockPos town = townGenerator.findNearestTown(world, sender.getPosition());
        if (town == null) {
            sender.sendMessage(new TextComponentString(
                "No suitable town site found within the search area. Make sure you are in the Modern World Generation world."));
            return;
        }

        double distance = Math.sqrt(sender.getPosition().distanceSq(town));
        sender.sendMessage(new TextComponentString(
            "Nearest town: X " + town.getX() + ", Y " + town.getY()
                + ", Z " + town.getZ() + " (" + (int) Math.round(distance) + " blocks away)."));
    }
}
