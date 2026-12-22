package de.oliver.fancynpcs.actions;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

public record ActionLocation(String world, double x, double y, double z, Float yaw, Float pitch) {

    public static ActionLocation parse(String value) {
        String[] args = PlayerNpcAction.arguments(value, 4, 6);
        PlayerNpcAction.require(args.length != 5, "Specify both yaw and pitch");

        Float yaw = args.length >= 5 ? (float) PlayerNpcAction.number(args[4]) : null;
        Float pitch = args.length == 6 ? (float) PlayerNpcAction.number(args[5]) : null;
        PlayerNpcAction.require(yaw == null || Float.isFinite(yaw), "Invalid yaw");
        PlayerNpcAction.require(pitch == null || Float.isFinite(pitch), "Invalid pitch");

        return new ActionLocation(
                args[0],
                PlayerNpcAction.number(args[1]),
                PlayerNpcAction.number(args[2]),
                PlayerNpcAction.number(args[3]),
                yaw,
                pitch
        );
    }

    public Location resolve(Location current) {
        World targetWorld = Bukkit.getWorld(world);
        PlayerNpcAction.require(targetWorld != null, "Unknown world: " + world);

        return new Location(
                targetWorld, x, y, z,
                yaw == null ? current.getYaw() : yaw,
                pitch == null ? current.getPitch() : pitch
        );
    }
}
