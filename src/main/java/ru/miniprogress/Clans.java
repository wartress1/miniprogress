package ru.miniprogress;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class Clans implements CommandExecutor {
    private static final long INVITE_TIMEOUT_MS = 60_000L;

    private static class Invite {
        final String clanKey;
        final long time;

        Invite(String clanKey, long time) {
            this.clanKey = clanKey;
            this.time = time;
        }
    }

    private final MiniProgress plugin;
    private final Map<UUID, Invite> invites = new HashMap<>();

    public Clans(MiniProgress plugin) {
        this.plugin = plugin;
    }

    private YamlConfiguration y() {
        return plugin.data().yml();
    }

    private int maxMembers() {
        return Math.max(2, plugin.getConfig().getInt("clan.max-members", 10));
    }

    public String clanOf(UUID id) {
        ConfigurationSection s = y().getConfigurationSection("clans");
        if (s == null) {
            return null;
        }
        for (String k : s.getKeys(false)) {
            if (y().getStringList("clans." + k + ".members").contains(id.toString())) {
                return k;
            }
        }
        return null;
    }

    public String clanName(UUID id) {
        String k = clanOf(id);
        return k == null ? null : y().getString("clans." + k + ".name", k);
    }

    private boolean isLeader(String key, UUID id) {
        return id.toString().equals(y().getString("clans." + key + ".leader"));
    }

    private void broadcast(String key, String msg) {
        for (String s : y().getStringList("clans." + key + ".members")) {
            Player o = Bukkit.getPlayer(UUID.fromString(s));
            if (o != null) {
                o.sendMessage(Util.c(msg));
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Эта команда только для игроков.");
            return true;
        }
        if (a.length == 0) {
            help(p);
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "create":
                create(p, a);
                break;
            case "invite":
                invite(p, a);
                break;
            case "accept":
                accept(p);
                break;
            case "leave":
                leave(p);
                break;
            case "kick":
                kick(p, a);
                break;
            case "disband":
                disband(p);
                break;
            case "info":
                info(p, a);
                break;
            case "list":
                list(p);
                break;
            case "chat":
                chat(p, a);
                break;
            default:
                help(p);
        }
        return true;
    }

    private void help(Player p) {
        p.sendMessage(Util.c("&6&lКланы"));
        p.sendMessage(Util.c("&e/clan create <название> &7- создать клан"));
        p.sendMessage(Util.c("&e/clan invite <игрок> &7- пригласить"));
        p.sendMessage(Util.c("&e/clan accept &7- принять приглашение"));
        p.sendMessage(Util.c("&e/clan leave &7- выйти из клана"));
        p.sendMessage(Util.c("&e/clan kick <игрок> &7- выгнать (лидер)"));
        p.sendMessage(Util.c("&e/clan disband &7- распустить клан (лидер)"));
        p.sendMessage(Util.c("&e/clan info [название] &7- информация"));
        p.sendMessage(Util.c("&e/clan list &7- список кланов"));
        p.sendMessage(Util.c("&e/clan chat <текст> &7- чат клана"));
    }

    private void create(Player p, String[] a) {
        if (a.length < 2) {
            p.sendMessage(Util.c("&cИспользование: /clan create <название>"));
            return;
        }
        if (clanOf(p.getUniqueId()) != null) {
            p.sendMessage(Util.c("&cВы уже состоите в клане."));
            return;
        }
        String name = a[1];
        if (!name.matches("[\\p{L}\\p{N}_]{3,12}")) {
            p.sendMessage(Util.c("&cНазвание: 3-12 символов, только буквы, цифры и _."));
            return;
        }
        String key = name.toLowerCase(Locale.ROOT);
        if (y().contains("clans." + key)) {
            p.sendMessage(Util.c("&cКлан с таким названием уже есть."));
            return;
        }
        y().set("clans." + key + ".name", name);
        y().set("clans." + key + ".leader", p.getUniqueId().toString());
        List<String> members = new ArrayList<>();
        members.add(p.getUniqueId().toString());
        y().set("clans." + key + ".members", members);
        p.sendMessage(Util.c("&aКлан &e" + name + " &aсоздан!"));
    }

    private void invite(Player p, String[] a) {
        String key = clanOf(p.getUniqueId());
        if (key == null) {
            p.sendMessage(Util.c("&cВы не состоите в клане."));
            return;
        }
        if (!isLeader(key, p.getUniqueId())) {
            p.sendMessage(Util.c("&cПриглашать может только лидер."));
            return;
        }
        if (a.length < 2) {
            p.sendMessage(Util.c("&cИспользование: /clan invite <игрок>"));
            return;
        }
        Player t = Bukkit.getPlayerExact(a[1]);
        if (t == null) {
            p.sendMessage(Util.c("&cИгрок не в сети."));
            return;
        }
        if (clanOf(t.getUniqueId()) != null) {
            p.sendMessage(Util.c("&cИгрок уже состоит в клане."));
            return;
        }
        if (y().getStringList("clans." + key + ".members").size() >= maxMembers()) {
            p.sendMessage(Util.c("&cВ клане нет мест."));
            return;
        }
        invites.put(t.getUniqueId(), new Invite(key, System.currentTimeMillis()));
        String name = y().getString("clans." + key + ".name", key);
        p.sendMessage(Util.c("&aПриглашение отправлено игроку &e" + t.getName()));
        t.sendMessage(Util.c("&6Вас приглашают в клан &e" + name + "&6. Принять: &e/clan accept &7(60 секунд)"));
    }

    private void accept(Player p) {
        Invite inv = invites.remove(p.getUniqueId());
        if (inv == null || System.currentTimeMillis() - inv.time > INVITE_TIMEOUT_MS) {
            p.sendMessage(Util.c("&cУ вас нет действующих приглашений."));
            return;
        }
        if (clanOf(p.getUniqueId()) != null) {
            p.sendMessage(Util.c("&cВы уже состоите в клане."));
            return;
        }
        if (!y().contains("clans." + inv.clanKey)) {
            p.sendMessage(Util.c("&cЭтого клана больше нет."));
            return;
        }
        List<String> members = new ArrayList<>(y().getStringList("clans." + inv.clanKey + ".members"));
        if (members.size() >= maxMembers()) {
            p.sendMessage(Util.c("&cВ клане нет мест."));
            return;
        }
        members.add(p.getUniqueId().toString());
        y().set("clans." + inv.clanKey + ".members", members);
        broadcast(inv.clanKey, "&a" + p.getName() + " вступил в клан!");
    }

    private void leave(Player p) {
        String key = clanOf(p.getUniqueId());
        if (key == null) {
            p.sendMessage(Util.c("&cВы не состоите в клане."));
            return;
        }
        if (isLeader(key, p.getUniqueId())) {
            p.sendMessage(Util.c("&cЛидер не может выйти. Распустите клан: /clan disband"));
            return;
        }
        List<String> members = new ArrayList<>(y().getStringList("clans." + key + ".members"));
        members.remove(p.getUniqueId().toString());
        y().set("clans." + key + ".members", members);
        p.sendMessage(Util.c("&aВы вышли из клана."));
        broadcast(key, "&e" + p.getName() + " покинул клан.");
    }

    private void kick(Player p, String[] a) {
        String key = clanOf(p.getUniqueId());
        if (key == null) {
            p.sendMessage(Util.c("&cВы не состоите в клане."));
            return;
        }
        if (!isLeader(key, p.getUniqueId())) {
            p.sendMessage(Util.c("&cВыгонять может только лидер."));
            return;
        }
        if (a.length < 2) {
            p.sendMessage(Util.c("&cИспользование: /clan kick <игрок>"));
            return;
        }
        OfflinePlayer t = Bukkit.getOfflinePlayer(a[1]);
        List<String> members = new ArrayList<>(y().getStringList("clans." + key + ".members"));
        if (!members.contains(t.getUniqueId().toString())) {
            p.sendMessage(Util.c("&cЭтого игрока нет в вашем клане."));
            return;
        }
        if (t.getUniqueId().equals(p.getUniqueId())) {
            p.sendMessage(Util.c("&cСебя выгнать нельзя."));
            return;
        }
        members.remove(t.getUniqueId().toString());
        y().set("clans." + key + ".members", members);
        p.sendMessage(Util.c("&aИгрок " + a[1] + " исключён из клана."));
        Player online = t.getPlayer();
        if (online != null) {
            online.sendMessage(Util.c("&cВас исключили из клана."));
        }
    }

    private void disband(Player p) {
        String key = clanOf(p.getUniqueId());
        if (key == null) {
            p.sendMessage(Util.c("&cВы не состоите в клане."));
            return;
        }
        if (!isLeader(key, p.getUniqueId())) {
            p.sendMessage(Util.c("&cРаспустить клан может только лидер."));
            return;
        }
        broadcast(key, "&cКлан распущен.");
        y().set("clans." + key, null);
    }

    private void info(Player p, String[] a) {
        String key = a.length >= 2 ? a[1].toLowerCase(Locale.ROOT) : clanOf(p.getUniqueId());
        if (key == null || !y().contains("clans." + key)) {
            p.sendMessage(Util.c("&cКлан не найден."));
            return;
        }
        String leaderId = y().getString("clans." + key + ".leader", "");
        String leaderName = "?";
        try {
            String ln = Bukkit.getOfflinePlayer(UUID.fromString(leaderId)).getName();
            if (ln != null) {
                leaderName = ln;
            }
        } catch (IllegalArgumentException ignored) {
        }
        List<String> names = new ArrayList<>();
        for (String s : y().getStringList("clans." + key + ".members")) {
            String n = Bukkit.getOfflinePlayer(UUID.fromString(s)).getName();
            names.add(n == null ? "?" : n);
        }
        p.sendMessage(Util.c("&6&lКлан &e" + y().getString("clans." + key + ".name", key)));
        p.sendMessage(Util.c("&7Лидер: &f" + leaderName));
        p.sendMessage(Util.c("&7Участники (" + names.size() + "/" + maxMembers() + "): &f" + String.join(", ", names)));
    }

    private void list(Player p) {
        ConfigurationSection s = y().getConfigurationSection("clans");
        if (s == null || s.getKeys(false).isEmpty()) {
            p.sendMessage(Util.c("&7Кланов пока нет."));
            return;
        }
        List<String> keys = new ArrayList<>(s.getKeys(false));
        keys.sort((k1, k2) -> Integer.compare(
                y().getStringList("clans." + k2 + ".members").size(),
                y().getStringList("clans." + k1 + ".members").size()));
        p.sendMessage(Util.c("&6&lТоп кланов"));
        int shown = Math.min(10, keys.size());
        for (int i = 0; i < shown; i++) {
            String k = keys.get(i);
            p.sendMessage(Util.c("&e" + (i + 1) + ". &f" + y().getString("clans." + k + ".name", k)
                    + " &7(" + y().getStringList("clans." + k + ".members").size() + " чел.)"));
        }
    }

    private void chat(Player p, String[] a) {
        String key = clanOf(p.getUniqueId());
        if (key == null) {
            p.sendMessage(Util.c("&cВы не состоите в клане."));
            return;
        }
        if (a.length < 2) {
            p.sendMessage(Util.c("&cИспользование: /clan chat <текст>"));
            return;
        }
        String text = String.join(" ", Arrays.copyOfRange(a, 1, a.length));
        broadcast(key, "&8[&6Клан&8] &f" + p.getName() + "&7: &f" + text);
    }
}
