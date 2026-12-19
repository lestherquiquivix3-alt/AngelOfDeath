package dev.altar.angelofdeath;

import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class AngelOfDeathPlugin extends JavaPlugin {

    private NamespacedKey weaponKey;
    private AbilityManager abilityManager;
    private ConfigMenu configMenu;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.weaponKey = new NamespacedKey(this, "angel_of_death");
        this.abilityManager = new AbilityManager(this);
        this.configMenu = new ConfigMenu(this);

        getServer().getPluginManager().registerEvents(new ScytheListener(this), this);
        getServer().getPluginManager().registerEvents(this.configMenu, this);

        PluginCommand cmd = getCommand("angelofdeath");
        if (cmd != null) {
            AodCommand handler = new AodCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }

        abilityManager.startTasks();
        getLogger().info("AngelOfDeath enabled for Paper 1.21.11.");
    }

    @Override
    public void onDisable() {
        if (abilityManager != null) {
            abilityManager.shutdown();
        }
    }

    public NamespacedKey getWeaponKey() {
        return weaponKey;
    }

    public AbilityManager getAbilityManager() {
        return abilityManager;
    }

    public ConfigMenu getConfigMenu() {
        return configMenu;
    }

    public String getAdminPermission() {
        return getConfig().getString("permissions.admin", "angelofdeath.admin");
    }

    public String getUsePermission() {
        return getConfig().getString("permissions.use", "angelofdeath.use");
    }
}
