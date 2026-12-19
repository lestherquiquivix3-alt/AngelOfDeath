package dev.altar.angelofdeath;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public class ConfigMenu implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final AngelOfDeathPlugin plugin;

    public ConfigMenu(AngelOfDeathPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(), 27,
                MM.deserialize("<dark_purple>ᴀɴɢᴇʟ ᴏꜰ ᴅᴇᴀᴛʜ ᴄᴏɴꜰɪɢ</dark_purple>"));
        populate(inv);
        player.openInventory(inv);
    }

    private void populate(Inventory inv) {
        inv.clear();
        FileConfiguration c = plugin.getConfig();

        ItemStack filler = makeIcon(Material.BLACK_STAINED_GLASS_PANE, "<dark_gray> </dark_gray>", List.of());
        for (int i = 0; i < 27; i++) inv.setItem(i, filler);

        inv.setItem(10, makeIcon(Material.CLOCK, "<light_purple>ꜰɪɴᴀʟ ʜᴏᴜʀ ᴄᴏᴏʟᴅᴏᴡɴ</light_purple>", List.of(
                "<gray>Current: <white>" + c.getInt("abilities.final-hour.cooldown-seconds") + "s</white></gray>",
                "<yellow>Left: +1s | Right: -1s (Shift ±5)</yellow>"
        )));
        inv.setItem(11, makeIcon(Material.IRON_SWORD, "<red>ꜰɪɴᴀʟ ʜᴏᴜʀ ᴅᴀᴍᴀɢᴇ (ʜᴇᴀʀᴛꜱ)</red>", List.of(
                "<gray>Current: <white>" + c.getDouble("abilities.final-hour.damage-hearts") + "❤</white> per stab</gray>",
                "<yellow>Left: +0.5 | Right: -0.5 (Shift ±2)</yellow>"
        )));
        inv.setItem(12, makeIcon(Material.ENDER_PEARL, "<aqua>ꜰɪɴᴀʟ ʜᴏᴜʀ ʀᴀᴅɪᴜꜱ</aqua>", List.of(
                "<gray>Current: <white>" + c.getDouble("abilities.final-hour.radius") + " blocks</white></gray>",
                "<yellow>Left: +1 | Right: -1 (Shift ±5)</yellow>"
        )));

        inv.setItem(13, makeIcon(Material.COMPASS, "<light_purple>ꜱᴏᴜʟ ꜱᴇᴠᴇʀ ᴄᴏᴏʟᴅᴏᴡɴ</light_purple>", List.of(
                "<gray>Current: <white>" + c.getInt("abilities.soul-sever.cooldown-seconds") + "s</white></gray>",
                "<yellow>Left: +1s | Right: -1s (Shift ±5)</yellow>"
        )));
        inv.setItem(14, makeIcon(Material.WITHER_ROSE, "<red>ꜱᴏᴜʟ ꜱᴇᴠᴇʀ ᴅᴀᴍᴀɢᴇ (ʜᴇᴀʀᴛꜱ)</red>", List.of(
                "<gray>Current: <white>" + c.getDouble("abilities.soul-sever.damage-hearts") + "❤</white> total</gray>",
                "<yellow>Left: +0.5 | Right: -0.5 (Shift ±2)</yellow>"
        )));
        inv.setItem(15, makeIcon(Material.ENDER_EYE, "<aqua>ꜱᴏᴜʟ ꜱᴇᴠᴇʀ ʀᴀᴅɪᴜꜱ</aqua>", List.of(
                "<gray>Current: <white>" + c.getDouble("abilities.soul-sever.radius") + " blocks</white></gray>",
                "<yellow>Left: +1 | Right: -1 (Shift ±5)</yellow>"
        )));

        inv.setItem(16, makeIcon(Material.BONE, "<gold>ᴘᴀꜱꜱɪᴠᴇ ʙᴏɴᴜꜱ ᴅᴀᴍᴀɢᴇ</gold>", List.of(
                "<gray>Current: <white>" + c.getDouble("abilities.passive.bonus-damage-hearts") + "❤</white></gray>",
                "<yellow>Left: +0.5 | Right: -0.5 (Shift ±2)</yellow>"
        )));
        inv.setItem(19, makeIcon(Material.WITHER_SKELETON_SKULL, "<dark_purple>ᴘᴀꜱꜱɪᴠᴇ ᴡɪᴛʜᴇʀ ʟᴇᴠᴇʟ</dark_purple>", List.of(
                "<gray>Current: <white>Level " + c.getInt("abilities.passive.wither-level") + "</white></gray>",
                "<yellow>Left: +1 | Right: -1</yellow>"
        )));
        inv.setItem(20, makeIcon(Material.FERMENTED_SPIDER_EYE, "<dark_purple>ᴘᴀꜱꜱɪᴠᴇ ᴡɪᴛʜᴇʀ ᴅᴜʀᴀᴛɪᴏɴ</dark_purple>", List.of(
                "<gray>Current: <white>" + c.getInt("abilities.passive.wither-duration-seconds") + "s</white></gray>",
                "<yellow>Left: +1s | Right: -1s (Shift ±5)</yellow>"
        )));
        inv.setItem(21, makeIcon(Material.FLINT, "<gold>ᴘᴀꜱꜱɪᴠᴇ ʜɪᴛꜱ ʀᴇǫᴜɪʀᴇᴅ</gold>", List.of(
                "<gray>Current: <white>" + c.getInt("abilities.passive.hits-required") + " hits</white></gray>",
                "<yellow>Left: +1 | Right: -1</yellow>"
        )));
        inv.setItem(25, makeIcon(Material.NETHER_STAR, "<green>ꜱᴀᴠᴇ & ʀᴇꜰʀᴇꜱʜ ꜱᴄʏᴛʜᴇꜱ</green>", List.of(
                "<gray>Updates lore on all held scythes</gray>"
        )));
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission(plugin.getAdminPermission())) return;

        ClickType click = event.getClick();
        int sign = click.isLeftClick() ? 1 : (click.isRightClick() ? -1 : 0);
        if (sign == 0) return;
        boolean shift = click.isShiftClick();

        FileConfiguration c = plugin.getConfig();
        int slot = event.getRawSlot();
        switch (slot) {
            case 10 -> c.set("abilities.final-hour.cooldown-seconds", Math.max(1, c.getInt("abilities.final-hour.cooldown-seconds") + sign * (shift ? 5 : 1)));
            case 11 -> c.set("abilities.final-hour.damage-hearts", Math.max(0.5, c.getDouble("abilities.final-hour.damage-hearts") + sign * (shift ? 2.0 : 0.5)));
            case 12 -> c.set("abilities.final-hour.radius", Math.max(2.0, c.getDouble("abilities.final-hour.radius") + sign * (shift ? 5.0 : 1.0)));
            case 13 -> c.set("abilities.soul-sever.cooldown-seconds", Math.max(1, c.getInt("abilities.soul-sever.cooldown-seconds") + sign * (shift ? 5 : 1)));
            case 14 -> c.set("abilities.soul-sever.damage-hearts", Math.max(0.5, c.getDouble("abilities.soul-sever.damage-hearts") + sign * (shift ? 2.0 : 0.5)));
            case 15 -> c.set("abilities.soul-sever.radius", Math.max(2.0, c.getDouble("abilities.soul-sever.radius") + sign * (shift ? 5.0 : 1.0)));
            case 16 -> c.set("abilities.passive.bonus-damage-hearts", Math.max(0.5, c.getDouble("abilities.passive.bonus-damage-hearts") + sign * (shift ? 2.0 : 0.5)));
            case 19 -> c.set("abilities.passive.wither-level", Math.max(1, Math.min(5, c.getInt("abilities.passive.wither-level") + sign)));
            case 20 -> c.set("abilities.passive.wither-duration-seconds", Math.max(1, c.getInt("abilities.passive.wither-duration-seconds") + sign * (shift ? 5 : 1)));
            case 21 -> c.set("abilities.passive.hits-required", Math.max(1, c.getInt("abilities.passive.hits-required") + sign));
            case 25 -> {
                plugin.saveConfig();
                ScytheItem.refreshOnlinePlayers(plugin);
                player.sendMessage(MM.deserialize("<green>Saved config and refreshed all online Angel Of Death scythes!</green>"));
                return;
            }
            default -> { return; }
        }

        plugin.saveConfig();
        ScytheItem.refreshOnlinePlayers(plugin);
        populate(event.getInventory());
    }

    private ItemStack makeIcon(Material mat, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(MM.deserialize(name).decoration(TextDecoration.ITALIC, false));
        meta.lore(loreLines.stream()
                .map(s -> (Component) MM.deserialize(s).decoration(TextDecoration.ITALIC, false))
                .toList());
        item.setItemMeta(meta);
        return item;
    }

    public static class MenuHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
