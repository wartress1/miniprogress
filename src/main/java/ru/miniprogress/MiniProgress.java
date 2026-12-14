package ru.miniprogress;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class MiniProgress extends JavaPlugin {
    private Data data;
    private BattlePass battlePass;
    private Quests quests;
    private Clans clans;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        data = new Data(this);
        battlePass = new BattlePass(this);
        quests = new Quests(this);
        clans = new Clans(this);

        getCommand("bp").setExecutor(battlePass);
        getCommand("bpadmin").setExecutor(battlePass);
        getCommand("quests").setExecutor(quests);
        getCommand("clan").setExecutor(clans);

        getServer().getPluginManager().registerEvents(battlePass, this);
        getServer().getPluginManager().registerEvents(quests, this);

        // Автосохранение каждые 2 минуты
        getServer().getScheduler().runTaskTimer(this, () -> data.save(), 20L * 120, 20L * 120);

        // Опыт пропуска за время на сервере
        int minutes = getConfig().getInt("battlepass.xp-online-interval-minutes", 5);
        int xp = getConfig().getInt("battlepass.xp-online", 5);
        if (minutes > 0 && xp > 0) {
            long period = 20L * 60 * minutes;
            getServer().getScheduler().runTaskTimer(this, () -> {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    battlePass.addXp(p, xp, false);
                }
            }, period, period);
        }

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new PapiHook(this).register();
            getLogger().info("PlaceholderAPI найден, плейсхолдеры %miniprogress_...% включены.");
        }
    }

    @Override
    public void onDisable() {
        if (data != null) {
            data.save();
        }
    }

    public Data data() {
        return data;
    }

    public BattlePass battlePass() {
        return battlePass;
    }

    public Clans clans() {
        return clans;
    }
}
