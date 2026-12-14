package ru.miniprogress;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Quests implements CommandExecutor, Listener {
    private final MiniProgress plugin;

    public Quests(MiniProgress plugin) {
        this.plugin = plugin;
    }

    private YamlConfiguration y() {
        return plugin.data().yml();
    }

    private ConfigurationSection section() {
        return plugin.getConfig().getConfigurationSection("quests");
    }

    private void ensureDay(UUID id) {
        String today = LocalDate.now().toString();
        String path = "players." + id;
        if (!today.equals(y().getString(path + ".quest-date"))) {
            y().set(path + ".quest-date", today);
            y().set(path + ".quests", null);
            y().set(path + ".quests-done", null);
        }
    }

    private int progress(UUID id, String quest) {
        return y().getInt("players." + id + ".quests." + quest, 0);
    }

    private boolean isDone(UUID id, String quest) {
        return y().getStringList("players." + id + ".quests-done").contains(quest);
    }

    private void add(Player p, String type, String target) {
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        ConfigurationSection s = section();
        if (s == null) {
            return;
        }
        UUID id = p.getUniqueId();
        ensureDay(id);
        for (String key : s.getKeys(false)) {
            ConfigurationSection q = s.getConfigurationSection(key);
            if (q == null) {
                continue;
            }
            if (!type.equalsIgnoreCase(q.getString("type", ""))) {
                continue;
            }
            String t = q.getString("target", "ANY");
            if (!t.equalsIgnoreCase("ANY") && !t.equalsIgnoreCase(target)) {
                continue;
            }
            if (isDone(id, key)) {
                continue;
            }
            int amount = Math.max(1, q.getInt("amount", 1));
            int now = progress(id, key) + 1;
            y().set("players." + id + ".quests." + key, now);
            if (now >= amount) {
                complete(p, key, q);
            }
        }
    }

    private void complete(Player p, String key, ConfigurationSection q) {
        UUID id = p.getUniqueId();
        List<String> done = new ArrayList<>(y().getStringList("players." + id + ".quests-done"));
        done.add(key);
        y().set("players." + id + ".quests-done", done);
        p.sendMessage(Util.c("&a[Квест] Выполнено: " + q.getString("name", key)));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        for (String cmd : q.getStringList("commands")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player%", p.getName()));
        }
        plugin.battlePass().addXp(p, q.getInt("xp", 0), true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        add(e.getPlayer(), "BREAK_BLOCK", e.getBlock().getType().name());
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        if (e.getEntity() instanceof Player) {
            return;
        }
        Player killer = e.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        add(killer, "KILL_MOB", e.getEntityType().name());
    }

    public void open(Player p) {
        ConfigurationSection s = section();
        int count = s == null ? 0 : s.getKeys(false).size();
        int size = Math.min(54, Math.max(9, ((count + 8) / 9) * 9));
        MenuHolder holder = new MenuHolder("quests");
        Inventory inv = Bukkit.createInventory(holder, size, Util.c("&8Ежедневные квесты"));
        holder.setInventory(inv);
        UUID id = p.getUniqueId();
        ensureDay(id);

        int slot = 0;
        if (s != null) {
            for (String key : s.getKeys(false)) {
                if (slot >= size) {
                    break;
                }
                ConfigurationSection q = s.getConfigurationSection(key);
                if (q == null) {
                    continue;
                }
                Material m = Material.matchMaterial(q.getString("icon", "PAPER"));
                if (m == null) {
                    m = Material.PAPER;
                }
                int amount = Math.max(1, q.getInt("amount", 1));
                int prog = Math.min(amount, progress(id, key));
                boolean done = isDone(id, key);

                ItemStack item = new ItemStack(m);
                ItemMeta meta = item.getItemMeta();
                meta.setDisplayName(Util.c(q.getString("name", key)));
                List<String> lore = new ArrayList<>();
                int filled = (int) Math.round(10.0 * prog / amount);
                StringBuilder bar = new StringBuilder("&a");
                for (int i = 0; i < 10; i++) {
                    if (i == filled) {
                        bar.append("&7");
                    }
                    bar.append("|");
                }
                lore.add(Util.c("&7Прогресс: &f" + prog + "&7/&f" + amount));
                lore.add(Util.c(bar.toString()));
                lore.add("");
                lore.add(Util.c("&7Награда: &b" + q.getInt("xp", 0) + " опыта пропуска"));
                lore.add("");
                lore.add(Util.c(done ? "&a✔ Выполнено" : "&eВ процессе"));
                meta.setLore(lore);
                item.setItemMeta(meta);
                inv.setItem(slot, item);
                slot++;
            }
        }
        p.openInventory(inv);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }
        open(p);
        return true;
    }
}
