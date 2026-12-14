package ru.miniprogress;

import org.bukkit.ChatColor;

public final class Util {
    private Util() {
    }

    public static String c(String s) {
        return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
    }
}
