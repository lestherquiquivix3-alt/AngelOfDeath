package dev.altar.angelofdeath;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Stream;

public class AodCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final AngelOfDeathPlugin plugin;

    public AodCommand(AngelOfDeathPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(plugin.getAdminPermission())) {
            sender.sendMessage(MM.deserialize("<red>No permission.</red>"));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "give" -> {
                Player target = (args.length >= 2) ? Bukkit.getPlayer(args[1]) : (sender instanceof Player p ? p : null);
                if (target == null) {
                    sender.sendMessage(MM.deserialize("<red>Player not found.</red>"));
                    return true;
                }
                target.getInventory().addItem(ScytheItem.create(plugin));
                sender.sendMessage(MM.deserialize("<dark_purple>☠ Gave <white>ᴛʜᴇ ᴀɴɢᴇʟ ᴏꜰ ᴅᴇᴀᴛʜ</white> to " + target.getName() + ".</dark_purple>"));
            }
            case "menu", "config" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(MM.deserialize("<red>Only players can open the GUI menu. Use /aod set instead.</red>"));
                    return true;
                }
                plugin.getConfigMenu().open(player);
            }
            case "set" -> {
                if (args.length < 3) {
                    sender.sendMessage(MM.deserialize("<yellow>Usage: /aod set <setting> <value></yellow>"));
                    return true;
                }
                handleSet(sender, args[1].toLowerCase(), args[2]);
            }
            case "resetcooldown" -> {
                Player target = (args.length >= 2) ? Bukkit.getPlayer(args[1]) : (sender instanceof Player p ? p : null);
                if (target == null) {
                    sender.sendMessage(MM.deserialize("<red>Player not found.</red>"));
                    return true;
                }
                plugin.getAbilityManager().resetCooldowns(target.getUniqueId());
                sender.sendMessage(MM.deserialize("<green>Reset cooldowns for " + target.getName() + ".</green>"));
            }
            case "reload" -> {
                plugin.reloadConfig();
                ScytheItem.refreshOnlinePlayers(plugin);
                sender.sendMessage(MM.deserialize("<green>Config reloaded and scythe lore updated.</green>"));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleSet(CommandSender sender, String key, String raw) {
        try {
            switch (key) {
                case "finalhour.cooldown" -> plugin.getConfig().set("abilities.final-hour.cooldown-seconds", Math.max(1, Integer.parseInt(raw)));
                case "finalhour.damage" -> plugin.getConfig().set("abilities.final-hour.damage-hearts", Math.max(0.5, Double.parseDouble(raw)));
                case "finalhour.radius" -> plugin.getConfig().set("abilities.final-hour.radius", Math.max(1.0, Double.parseDouble(raw)));
                case "finalhour.hits" -> plugin.getConfig().set("abilities.final-hour.hits", Math.max(1, Integer.parseInt(raw)));
                case "soulsever.cooldown" -> plugin.getConfig().set("abilities.soul-sever.cooldown-seconds", Math.max(1, Integer.parseInt(raw)));
                case "soulsever.damage" -> plugin.getConfig().set("abilities.soul-sever.damage-hearts", Math.max(0.5, Double.parseDouble(raw)));
                case "soulsever.radius" -> plugin.getConfig().set("abilities.soul-sever.radius", Math.max(1.0, Double.parseDouble(raw)));
                case "passive.damage" -> plugin.getConfig().set("abilities.passive.bonus-damage-hearts", Math.max(0.5, Double.parseDouble(raw)));
                case "passive.wither-level" -> plugin.getConfig().set("abilities.passive.wither-level", Math.max(1, Integer.parseInt(raw)));
                case "passive.wither-duration" -> plugin.getConfig().set("abilities.passive.wither-duration-seconds", Math.max(1, Integer.parseInt(raw)));
                case "passive.hits" -> plugin.getConfig().set("abilities.passive.hits-required", Math.max(1, Integer.parseInt(raw)));
                default -> {
                    sender.sendMessage(MM.deserialize("<red>Unknown setting: " + key + "</red>"));
                    return;
                }
            }
            plugin.saveConfig();
            ScytheItem.refreshOnlinePlayers(plugin);
            sender.sendMessage(MM.deserialize("<green>Updated <white>" + key + "</white> to <white>" + raw + "</white> and refreshed scythes!</green>"));
        } catch (NumberFormatException e) {
            sender.sendMessage(MM.deserialize("<red>Invalid number: " + raw + "</red>"));
        }
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(MM.deserialize("<dark_purple><b>ᴛʜᴇ ᴀɴɢᴇʟ ᴏꜰ ᴅᴇᴀᴛʜ Commands:</b></dark_purple>"));
        sender.sendMessage(MM.deserialize("<gray>/aod give [player] <white>- Give the scythe</white></gray>"));
        sender.sendMessage(MM.deserialize("<gray>/aod menu <white>- Open config GUI</white></gray>"));
        sender.sendMessage(MM.deserialize("<gray>/aod set <setting> <value> <white>- Edit cooldown/damage/radius/wither</white></gray>"));
        sender.sendMessage(MM.deserialize("<gray>/aod resetcooldown [player] <white>- Clear cooldowns</white></gray>"));
        sender.sendMessage(MM.deserialize("<gray>/aod reload <white>- Reload config.yml</white></gray>"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(plugin.getAdminPermission())) return List.of();
        if (args.length == 1) {
            return Stream.of("give", "menu", "set", "resetcooldown", "reload")
                    .filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            return Stream.of(
                    "finalhour.cooldown", "finalhour.damage", "finalhour.radius", "finalhour.hits",
                    "soulsever.cooldown", "soulsever.damage", "soulsever.radius",
                    "passive.damage", "passive.wither-level", "passive.wither-duration", "passive.hits"
            ).filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        return List.of();
    }
}
