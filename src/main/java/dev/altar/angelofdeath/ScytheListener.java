package dev.altar.angelofdeath;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;

public class ScytheListener implements Listener {

    private final AngelOfDeathPlugin plugin;

    public ScytheListener(AngelOfDeathPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!ScytheItem.isScythe(plugin, player.getInventory().getItemInMainHand())) {
            return;
        }

        event.setCancelled(true);
        if (player.isSneaking()) {
            plugin.getAbilityManager().castSoulSever(player);
        } else {
            plugin.getAbilityManager().castFinalHour(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(event.getDamager() instanceof Player attacker)) return;
        if (!(event.getEntity() instanceof LivingEntity victim)) return;
        if (plugin.getAbilityManager().isBypassingDamage(victim.getUniqueId())) return;
        if (!ScytheItem.isScythe(plugin, attacker.getInventory().getItemInMainHand())) return;

        plugin.getAbilityManager().handleMeleeHit(attacker, victim);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        AbilityManager.ActiveReaperSession session = plugin.getAbilityManager().getSession(player.getUniqueId());
        if (session == null) return;

        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()
                || (session.lockLook && (from.getYaw() != to.getYaw() || from.getPitch() != to.getPitch()))) {
            Location locked = from.clone();
            if (!session.lockLook) {
                locked.setYaw(to.getYaw());
                locked.setPitch(to.getPitch());
            }
            event.setTo(locked);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getAbilityManager().handleDisconnect(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        plugin.getAbilityManager().handleTargetDeath(event.getEntity());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ScytheItem.refreshIfScythe(plugin, event.getPlayer().getInventory().getItemInMainHand());
    }

    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent event) {
        ScytheItem.refreshIfScythe(plugin, event.getPlayer().getInventory().getItem(event.getNewSlot()));
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        if (event.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            plugin.getAbilityManager().setPackLoaded(event.getPlayer().getUniqueId(), true);
        } else if (event.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED
                || event.getStatus() == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD) {
            plugin.getAbilityManager().setPackLoaded(event.getPlayer().getUniqueId(), false);
        }
    }
}
