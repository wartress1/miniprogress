package ru.miniprogress;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BattlePass implements CommandExecutor, Listener {
    private final MiniProgress plugin;

    public BattlePass(MiniProgress plugin) {
        this.plugin = plugin;
    }

    private int xpPerLevel() {
        return Math.max(1, plugin.getConfig().getInt("battlepass.xp-per-level", 100));
    }

    private int maxLevel() {
        return Math.min(45, Math.max(1, plugin.getConfig().getInt("battlepass.max-level", 10)));
    }

    public int getXp(UUID id) {
        return plugin.data().yml().getInt("players." + id + ".xp", 0);
    }

    public int getLevel(UUID id) {
        return Math.min(maxLevel(), getXp(id) / xpPerLevel());
    }

    public void addXp(Player p, int amount, boolean notify) {
        if (amount <= 0) {
            return;
        }
        UUID id = p.getUniqueId();
        int before = getLevel(id);
        plugin.data().yml().set("players." + id + ".xp", getXp(id) + amount);
        int after = getLevel(id);
        if (notify) {
            p.sendMessage(Util.c("&b[Пропуск] &f+" + amount + " опыта"));
        }
        if (after > before) {
            p.sendMessage(Util.c("&b[Пропуск] &aНовый уровень: &e" + after + "&a! Откройте /bp, чтобы забрать награду."));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        }
    }

    private List<String> rewardList(int level, boolean premium) {
        return plugin.getConfig().getStringList("levels." + level + (premium ? ".premium" : ".free"));
    }

    private String rewardDesc(int level, boolean premium) {
        return plugin.getConfig().getString("levels." + level + (premium ? ".premium-desc" : ".free-desc"), "-");
    }

    private boolean claim(Player p, int level, boolean premium) {
        UUID id = p.getUniqueId();
        if (level < 1 || level > maxLevel()) {
            return false;
        }
        if (getLevel(id) < level) {
            p.sendMessage(Util.c("&cЭтот уровень ещё не достигнут."));
            return false;
        }
        if (premium && !p.hasPermission("miniprogress.premium")) {
            p.sendMessage(Util.c("&cПремиум-награды доступны только с премиум-пропуском."));
            return false;
        }
        List<String> cmds = rewardList(level, premium);
        if (cmds.isEmpty()) {
            p.sendMessage(Util.c("&7Для этого уровня нет такой награды."));
            return false;
        }
        String path = "players." + id + (premium ? ".claimed-premium" : ".claimed-free");
        List<Integer> claimed = new ArrayList<>(plugin.data().yml().getIntegerList(path));
        if (claimed.contains(level)) {
            p.sendMessage(Util.c("&cВы уже получили эту награду."));
            return false;
        }
        claimed.add(level);
        plugin.data().yml().set(path, claimed);
        for (String cmd : cmds) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player%", p.getName()));
        }
        p.sendMessage(Util.c("&aНаграда за уровень " + level + " получена: &f" + rewardDesc(level, premium)));
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        return true;
    }

    public void open(Player p) {
        MenuHolder holder = new MenuHolder("bp");
        Inventory inv = Bukkit.createInventory(holder, 54,
                Util.c(plugin.getConfig().getString("battlepass.title", "&8Боевой пропуск")));
        holder.setInventory(inv);
        fill(inv, p);
        p.openInventory(inv);
    }

    private String status(boolean claimed, boolean reached, boolean hasReward) {
        if (!hasReward) {
            return "";
        }
        if (claimed) {
            return " &8(получено)";
        }
        return reached ? " &e(можно забрать)" : "";
    }

    private void fill(Inventory inv, Player p) {
        inv.clear();
        UUID id = p.getUniqueId();
        int level = getLevel(id);
        int xp = getXp(id);
        int per = xpPerLevel();
        boolean prem = p.hasPermission("miniprogress.premium");
        List<Integer> claimedFree = plugin.data().yml().getIntegerList("players." + id + ".claimed-free");
        List<Integer> claimedPrem = plugin.data().yml().getIntegerList("players." + id + ".claimed-premium");

        for (int l = 1; l <= maxLevel(); l++) {
            boolean reached = level >= l;
            boolean hasFree = !rewardList(l, false).isEmpty();
            boolean hasPrem = !rewardList(l, true).isEmpty();
            boolean canFree = reached && hasFree && !claimedFree.contains(l);
            boolean canPrem = reached && hasPrem && prem && !claimedPrem.contains(l);

            Material m;
            if (!reached) {
                m = Material.GRAY_STAINED_GLASS_PANE;
            } else if (canFree || canPrem) {
                m = Material.CHEST;
            } else {
                m = Material.LIME_STAINED_GLASS_PANE;
            }
            ItemStack item = new ItemStack(m, Math.min(64, l));
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(Util.c("&e&lУровень " + l));
            List<String> lore = new ArrayList<>();
            lore.add(Util.c("&7Нужно опыта: &f" + (l * per)));
            lore.add("");
            lore.add(Util.c("&aБесплатно: &f" + (hasFree ? rewardDesc(l, false) : "-")
                    + status(claimedFree.contains(l), reached, hasFree)));
            lore.add(Util.c("&6Премиум: &f" + (hasPrem ? rewardDesc(l, true) : "-")
                    + status(claimedPrem.contains(l), reached && prem, hasPrem)));
            lore.add("");
            lore.add(Util.c("&eЛКМ &7- забрать бесплатную"));
            lore.add(Util.c("&eПКМ &7- забрать премиум"));
            meta.setLore(lore);
            item.setItemMeta(meta);
            inv.setItem(l - 1, item);
        }

        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta im = info.getItemMeta();
        im.setDisplayName(Util.c("&b&lВаш прогресс"));
        List<String> il = new ArrayList<>();
        il.add(Util.c("&7Уровень: &f" + level + "&7/&f" + maxLevel()));
        il.add(Util.c("&7Опыт: &f" + xp));
        if (level < maxLevel()) {
            il.add(Util.c("&7До следующего уровня: &f" + (((level + 1) * per) - xp)));
        }
        il.add(Util.c("&7Премиум: " + (prem ? "&aда" : "&cнет")));
        il.add("");
        il.add(Util.c("&7Опыт даёт выполнение квестов (&f/quests&7)"));
        il.add(Util.c("&7и время на сервере."));
        im.setLore(il);
        info.setItemMeta(im);
        inv.setItem(49, info);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof MenuHolder holder)) {
            return;
        }
        e.setCancelled(true);
        if (!holder.type().equals("bp")) {
            return;
        }
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= maxLevel()) {
            return;
        }
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }
        int level = slot + 1;
        if (e.getClick().isLeftClick()) {
            claim(p, level, false);
        } else if (e.getClick().isRightClick()) {
            claim(p, level, true);
        }
        fill(e.getInventory(), p);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof MenuHolder) {
            e.setCancelled(true);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("bpadmin")) {
            return admin(sender, args);
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }
        open(p);
        return true;
    }

    private boolean admin(CommandSender s, String[] a) {
        if (!s.hasPermission("miniprogress.admin")) {
            s.sendMessage(Util.c("&cУ вас нет прав."));
            return true;
        }
        if (a.length == 1 && a[0].equalsIgnoreCase("reload")) {
            plugin.reloadConfig();
            s.sendMessage(Util.c("&aКонфиг перезагружен."));
            return true;
        }
        if (a.length >= 2 && a[0].equalsIgnoreCase("reset")) {
            OfflinePlayer t = Bukkit.getOfflinePlayer(a[1]);
            plugin.data().yml().set("players." + t.getUniqueId(), null);
            s.sendMessage(Util.c("&aПрогресс игрока " + a[1] + " сброшен."));
            return true;
        }
        if (a.length >= 3 && (a[0].equalsIgnoreCase("addxp") || a[0].equalsIgnoreCase("setxp"))) {
            int n;
            try {
                n = Integer.parseInt(a[2]);
            } catch (NumberFormatException ex) {
                s.sendMessage(Util.c("&cУкажите число."));
                return true;
            }
            OfflinePlayer t = Bukkit.getOfflinePlayer(a[1]);
            String path = "players." + t.getUniqueId() + ".xp";
            if (a[0].equalsIgnoreCase("setxp")) {
                plugin.data().yml().set(path, Math.max(0, n));
            } else {
                Player online = t.getPlayer();
                if (online != null) {
                    addXp(online, n, true);
                } else {
                    plugin.data().yml().set(path, getXp(t.getUniqueId()) + n);
                }
            }
            s.sendMessage(Util.c("&aГотово."));
            return true;
        }
        s.sendMessage(Util.c("&7/bpadmin addxp <игрок> <число>"));
        s.sendMessage(Util.c("&7/bpadmin setxp <игрок> <число>"));
        s.sendMessage(Util.c("&7/bpadmin reset <игрок>"));
        s.sendMessage(Util.c("&7/bpadmin reload"));
        return true;
    }
}
