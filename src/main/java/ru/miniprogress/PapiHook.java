package ru.miniprogress;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.util.UUID;

public class PapiHook extends PlaceholderExpansion {
    private final MiniProgress plugin;

    public PapiHook(MiniProgress plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "miniprogress";
    }

    @Override
    public String getAuthor() {
        return "server";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (player == null) {
            return "";
        }
        UUID id = player.getUniqueId();
        switch (params.toLowerCase()) {
            case "level":
                return String.valueOf(plugin.battlePass().getLevel(id));
            case "xp":
                return String.valueOf(plugin.battlePass().getXp(id));
            case "premium":
                return (player.isOnline() && player.getPlayer() != null
                        && player.getPlayer().hasPermission("miniprogress.premium")) ? "Да" : "Нет";
            case "clan":
                String name = plugin.clans().clanName(id);
                return name == null ? "-" : name;
            default:
                return null;
        }
    }
}
