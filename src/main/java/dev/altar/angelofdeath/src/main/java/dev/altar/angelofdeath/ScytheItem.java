package dev.altar.angelofdeath;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class ScytheItem {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final NamespacedKey SCYTHE_MODEL = new NamespacedKey("angelofdeath", "angel_scythe");

    private ScytheItem() {}

    public static ItemStack create(AngelOfDeathPlugin plugin) {
        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        applyMeta(plugin, item);
        return item;
    }

    public static boolean isScythe(AngelOfDeathPlugin plugin, ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(plugin.getWeaponKey(), PersistentDataType.BYTE);
    }

    public static void refreshIfScythe(AngelOfDeathPlugin plugin, ItemStack item) {
        if (isScythe(plugin, item)) {
            applyMeta(plugin, item);
        }
    }

    public static void refreshOnlinePlayers(AngelOfDeathPlugin plugin) {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            for (ItemStack item : p.getInventory().getContents()) {
                refreshIfScythe(plugin, item);
            }
        }
    }

    private static void applyMeta(AngelOfDeathPlugin plugin, ItemStack item) {
        FileConfiguration cfg = plugin.getConfig();

        int fhCd = cfg.getInt("abilities.final-hour.cooldown-seconds", 60);
        double fhDmg = cfg.getDouble("abilities.final-hour.damage-hearts", 3.0);
        int fhHits = cfg.getInt("abilities.final-hour.hits", 3);
        double fhInterval = cfg.getInt("abilities.final-hour.hit-interval-ticks", 40) / 20.0;
        double fhRad = cfg.getDouble("abilities.final-hour.radius", 12.0);

        int ssCd = cfg.getInt("abilities.soul-sever.cooldown-seconds", 45);
        double ssDmg = cfg.getDouble("abilities.soul-sever.damage-hearts", 4.0);
        double ssRad = cfg.getDouble("abilities.soul-sever.radius", 8.0);

        int passHits = cfg.getInt("abilities.passive.hits-required", 6);
        double passDmg = cfg.getDouble("abilities.passive.bonus-damage-hearts", 3.0);
        int witherLvl = cfg.getInt("abilities.passive.wither-level", 2);
        int witherSec = cfg.getInt("abilities.passive.wither-duration-seconds", 4);

        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(plugin.getWeaponKey(), PersistentDataType.BYTE, (byte) 1);
        meta.setUnbreakable(true);
        meta.setItemModel(SCYTHE_MODEL);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);

        Component title = MM.deserialize("<bold><gradient:#1f1f29:#8b5cf6:#1f1f29>ᴛʜᴇ ᴀɴɢᴇʟ ᴏꜰ ᴅᴇᴀᴛʜ</gradient></bold>")
                .decoration(TextDecoration.ITALIC, false);
        meta.displayName(title);

        List<Component> lore = new ArrayList<>();
        lore.add(line(" "));
        lore.add(line("<dark_gray>-- <white>ᴏꜰꜰʜᴀɴᴅ (ꜰ)</white> --</dark_gray>"));
        lore.add(line("<dark_purple>☠ <light_purple>ᴛʜᴇ ꜰɪɴᴀʟ ʜᴏᴜʀ</light_purple></dark_purple>"));
        lore.add(line("<gray>> Blacks out target's vision & freezes them</gray>"));
        lore.add(line("<gray>> Reaper stabs <red>" + fhHits + "x</red> (<red>" + fmt(fhDmg) + "❤</red> every " + fmt(fhInterval) + "s) [<white>" + fmt(fhRad) + "b</white>]</gray>"));
        lore.add(line("<yellow>⏳ ᴄᴏᴏʟᴅᴏᴡɴ: <white>" + fhCd + "s</white></yellow>"));
        lore.add(line(" "));
        lore.add(line("<dark_gray>-- <white>ꜱʜɪꜰᴛ + ᴏꜰꜰʜᴀɴᴅ</white> --</dark_gray>"));
        lore.add(line("<dark_purple>✦ <light_purple>ꜱᴏᴜʟ ꜱᴇᴠᴇʀ</light_purple></dark_purple>"));
        lore.add(line("<gray>> Towering Reaper grabs & freezes target</gray>"));
        lore.add(line("<gray>> Crushes their chest for <red>" + fmt(ssDmg) + "❤</red> [<white>" + fmt(ssRad) + "b</white>]</gray>"));
        lore.add(line("<yellow>⏳ ᴄᴏᴏʟᴅᴏᴡɴ: <white>" + ssCd + "s</white></yellow>"));
        lore.add(line(" "));
        lore.add(line("<gold>⚓ ᴘᴀꜱꜱɪᴠᴇ: ᴅᴇᴀᴛʜ'ꜱ ᴛᴏʟʟ ⚓</gold>"));
        lore.add(line("<gray>> Every <white>" + passHits + "</white> hits: Wither shriek, <red>" + fmt(passDmg) + "❤</red></gray>"));
        lore.add(line("<gray>> Applies <dark_purple>Wither " + roman(witherLvl) + "</dark_purple> for <white>" + witherSec + "s</white></gray>"));

        meta.lore(lore);
        item.setItemMeta(meta);
    }

    private static Component line(String mini) {
        return MM.deserialize(mini).decoration(TextDecoration.ITALIC, false);
    }

    private static String fmt(double val) {
        return (val == Math.floor(val)) ? String.valueOf((long) val) : String.format("%.1f", val);
    }

    private static String roman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(n);
        };
    }
}
