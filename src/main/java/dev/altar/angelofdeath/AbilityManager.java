package dev.altar.angelofdeath;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.*;

public class AbilityManager {

    public static final String ABILITY_FINAL_HOUR = "final_hour";
    public static final String ABILITY_SOUL_SEVER = "soul_sever";

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final AngelOfDeathPlugin plugin;
    private final File cooldownFile;

    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, ActiveReaperSession> activeSessions = new HashMap<>();
    private final Map<UUID, Integer> hitCounters = new HashMap<>();
    private final Set<UUID> internalDamageBypass = new HashSet<>();
    private final Set<UUID> packLoadedPlayers = new HashSet<>();

    private final Map<UUID, BossBar> activeBossBars = new HashMap<>();
    private BukkitTask auraTask;
    private BukkitTask hudTask;

    public AbilityManager(AngelOfDeathPlugin plugin) {
        this.plugin = plugin;
        this.cooldownFile = new File(plugin.getDataFolder(), "cooldowns.yml");
        loadCooldowns();
    }

    public void startTasks() {
        // Black aura particles around players holding The Angel Of Death
        this.auraTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!plugin.getConfig().getBoolean("weapon.aura-particles", true)) return;
            Particle.DustOptions blackDust = new Particle.DustOptions(Color.fromRGB(10, 10, 14), 1.15f);
            Particle.DustOptions violetDust = new Particle.DustOptions(Color.fromRGB(45, 12, 70), 0.9f);

            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!ScytheItem.isScythe(plugin, p.getInventory().getItemInMainHand())) continue;
                Location base = p.getLocation().add(0, 1.0, 0);
                World w = p.getWorld();
                w.spawnParticle(Particle.DUST, base, 5, 0.45, 0.55, 0.45, 0, blackDust);
                w.spawnParticle(Particle.DUST, base, 2, 0.4, 0.45, 0.4, 0, violetDust);
                w.spawnParticle(Particle.SMOKE, base, 2, 0.35, 0.45, 0.35, 0.01);
            }
        }, 4L, 4L);

        // Live BossBar / ActionBar cooldown HUD
        this.hudTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                boolean holding = ScytheItem.isScythe(plugin, p.getInventory().getItemInMainHand());
                if (!holding) {
                    hideHud(p);
                    continue;
                }
                updateHud(p);
            }
        }, 5L, 5L);
    }

    public void shutdown() {
        if (auraTask != null) auraTask.cancel();
        if (hudTask != null) hudTask.cancel();

        for (UUID targetId : new ArrayList<>(activeSessions.keySet())) {
            cancelSession(targetId, true);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            hideHud(p);
        }
        saveCooldowns();
    }

    public void setPackLoaded(UUID playerId, boolean loaded) {
        if (loaded) packLoadedPlayers.add(playerId);
        else packLoadedPlayers.remove(playerId);
    }

    public boolean isFrozen(UUID playerId) {
        return activeSessions.containsKey(playerId);
    }

    public ActiveReaperSession getSession(UUID targetId) {
        return activeSessions.get(targetId);
    }

    public boolean isBypassingDamage(UUID targetId) {
        return internalDamageBypass.contains(targetId);
    }

    public void handleDisconnect(Player player) {
        UUID id = player.getUniqueId();
        hideHud(player);
        packLoadedPlayers.remove(id);

        // Clean up if player was a victim
        if (activeSessions.containsKey(id)) {
            cancelSession(id, true);
        }
        // Clean up if player was the caster of any active Reaper
        for (ActiveReaperSession session : new ArrayList<>(activeSessions.values())) {
            if (session.casterId.equals(id)) {
                cancelSession(session.targetId, true);
            }
        }
        saveCooldowns();
    }

    public void handleTargetDeath(Player target) {
        if (activeSessions.containsKey(target.getUniqueId())) {
            cancelSession(target.getUniqueId(), true);
        }
    }

    // ==================== COOLDOWNS ====================

    public long getRemainingSeconds(UUID playerId, String ability) {
        Map<String, Long> map = cooldowns.get(playerId);
        if (map == null) return 0;
        long expiry = map.getOrDefault(ability, 0L);
        long diff = expiry - System.currentTimeMillis();
        return diff <= 0 ? 0 : (long) Math.ceil(diff / 1000.0);
    }

    public void setCooldown(UUID playerId, String ability, int seconds) {
        if (seconds <= 0) return;
        cooldowns.computeIfAbsent(playerId, k -> new HashMap<>())
                .put(ability, System.currentTimeMillis() + (seconds * 1000L));
        saveCooldowns();
    }

    public void resetCooldowns(UUID playerId) {
        cooldowns.remove(playerId);
        saveCooldowns();
    }

    private void loadCooldowns() {
        if (!cooldownFile.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(cooldownFile);
        long now = System.currentTimeMillis();
        for (String uuidStr : yml.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                ConfigurationSection sec = yml.getConfigurationSection(uuidStr);
                if (sec == null) continue;
                Map<String, Long> map = new HashMap<>();
                for (String ab : sec.getKeys(false)) {
                    long exp = sec.getLong(ab);
                    if (exp > now) map.put(ab, exp);
                }
                if (!map.isEmpty()) cooldowns.put(uuid, map);
            } catch (IllegalArgumentException ignored) {}
        }
    }

    public void saveCooldowns() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        YamlConfiguration yml = new YamlConfiguration();
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Map<String, Long>> entry : cooldowns.entrySet()) {
            for (Map.Entry<String, Long> ab : entry.getValue().entrySet()) {
                if (ab.getValue() > now) {
                    yml.set(entry.getKey().toString() + "." + ab.getKey(), ab.getValue());
                }
            }
        }
        try {
            yml.save(cooldownFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save cooldowns.yml: " + e.getMessage());
        }
    }

    // ==================== HUD ====================

    private void updateHud(Player p) {
        long fhLeft = getRemainingSeconds(p.getUniqueId(), ABILITY_FINAL_HOUR);
        long ssLeft = getRemainingSeconds(p.getUniqueId(), ABILITY_SOUL_SEVER);

        String fhText = fhLeft > 0 ? "<red>ꜰɪɴᴀʟ ʜᴏᴜʀ: " + fhLeft + "s</red>" : "<green>ꜰɪɴᴀʟ ʜᴏᴜʀ: ʀᴇᴀᴅʏ</green>";
        String ssText = ssLeft > 0 ? "<red>ꜱᴏᴜʟ ꜱᴇᴠᴇʀ: " + ssLeft + "s</red>" : "<green>ꜱᴏᴜʟ ꜱᴇᴠᴇʀ: ʀᴇᴀᴅʏ</green>";
        Component title = MM.deserialize("<dark_purple>☠</dark_purple> " + fhText + " <dark_gray>|</dark_gray> " + ssText);

        int fhMax = Math.max(1, plugin.getConfig().getInt("abilities.final-hour.cooldown-seconds", 60));
        int ssMax = Math.max(1, plugin.getConfig().getInt("abilities.soul-sever.cooldown-seconds", 45));
        float progress = 1.0f;
        BossBar.Color color = BossBar.Color.PURPLE;
        if (fhLeft > 0 || ssLeft > 0) {
            float fhRatio = (float) fhLeft / fhMax;
            float ssRatio = (float) ssLeft / ssMax;
            progress = Math.max(0.0f, Math.min(1.0f, Math.max(fhRatio, ssRatio)));
            color = BossBar.Color.RED;
        }

        BossBar bar = activeBossBars.get(p.getUniqueId());
        if (bar == null) {
            bar = BossBar.bossBar(title, progress, color, BossBar.Overlay.PROGRESS);
            activeBossBars.put(p.getUniqueId(), bar);
            p.showBossBar(bar);
        } else {
            bar.name(title);
            bar.progress(progress);
            bar.color(color);
        }
    }

    private void hideHud(Player p) {
        BossBar bar = activeBossBars.remove(p.getUniqueId());
        if (bar != null) {
            p.hideBossBar(bar);
        }
    }

    // ==================== TARGETING & TEAM CHECK ====================

    public boolean isTeammate(Player a, Player b) {
        if (!plugin.getConfig().getBoolean("rules.ignore-teammates", true)) return false;
        if (a.getUniqueId().equals(b.getUniqueId())) return true;

        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        Team tA = main.getEntryTeam(a.getName());
        Team tB = main.getEntryTeam(b.getName());
        if (tA != null && tA.equals(tB)) return true;

        Team pA = a.getScoreboard().getEntryTeam(a.getName());
        Team pB = a.getScoreboard().getEntryTeam(b.getName());
        return pA != null && pA.equals(pB);
    }

    private Player findTarget(Player caster, double radius) {
        boolean ignoreCreative = plugin.getConfig().getBoolean("rules.ignore-creative", false);
        Location eye = caster.getEyeLocation();
        Vector look = eye.getDirection().normalize();

        Player best = null;
        double bestScore = Double.MAX_VALUE;

        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof Player candidate)) continue;
            if (candidate.getUniqueId().equals(caster.getUniqueId())) continue;
            if (!candidate.isValid() || candidate.isDead()) continue;
            if (candidate.getGameMode() == GameMode.SPECTATOR) continue;
            if (ignoreCreative && candidate.getGameMode() == GameMode.CREATIVE) continue;
            if (isTeammate(caster, candidate)) continue;
            if (activeSessions.containsKey(candidate.getUniqueId())) continue;

            double dist = candidate.getLocation().distance(caster.getLocation());
            if (dist > radius) continue;

            Vector toTarget = candidate.getEyeLocation().toVector().subtract(eye.toVector()).normalize();
            double align = Math.max(0.0, look.dot(toTarget)); // 0..1
            double score = dist - (align * 3.0); // slight preference for who caster is looking at
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    // ==================== ABILITY 1: THE FINAL HOUR (F) ====================

    public void castFinalHour(Player caster) {
        if (!caster.hasPermission(plugin.getUsePermission())) {
            caster.sendActionBar(MM.deserialize("<red>You do not have permission to use this weapon.</red>"));
            return;
        }
        long cdLeft = getRemainingSeconds(caster.getUniqueId(), ABILITY_FINAL_HOUR);
        if (cdLeft > 0) {
            caster.sendActionBar(MM.deserialize("<red>ᴛʜᴇ ꜰɪɴᴀʟ ʜᴏᴜʀ on cooldown: " + cdLeft + "s</red>"));
            return;
        }

        double radius = plugin.getConfig().getDouble("abilities.final-hour.radius", 12.0);
        Player target = findTarget(caster, radius);
        if (target == null) {
            caster.sendActionBar(MM.deserialize("<gray>No valid enemy within " + (int) radius + " blocks (or already targeted).</gray>"));
            return;
        }

        int cooldownSec = plugin.getConfig().getInt("abilities.final-hour.cooldown-seconds", 60);
        double damageHp = plugin.getConfig().getDouble("abilities.final-hour.damage-hearts", 3.0) * 2.0;
        int hits = Math.max(1, plugin.getConfig().getInt("abilities.final-hour.hits", 3));
        int intervalTicks = Math.max(10, plugin.getConfig().getInt("abilities.final-hour.hit-interval-ticks", 40));
        int blackoutTicks = Math.max(5, plugin.getConfig().getInt("abilities.final-hour.blackout-ticks", 20));

        setCooldown(caster.getUniqueId(), ABILITY_FINAL_HOUR, cooldownSec);

        int totalTicks = blackoutTicks + (hits * intervalTicks) + 10;

        // Black out opponent screen & freeze them
        applyBlackout(target, totalTicks);
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, totalTicks, 10, false, false, false));

        caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.8f, 0.75f);
        target.playSound(target.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.0f, 0.5f);
        caster.sendActionBar(MM.deserialize("<dark_purple>☠ Cast ᴛʜᴇ ꜰɪɴᴀʟ ʜᴏᴜʀ on <white>" + target.getName() + "</white></dark_purple>"));

        ActiveReaperSession session = new ActiveReaperSession(target.getUniqueId(), caster.getUniqueId(), true);
        activeSessions.put(target.getUniqueId(), session);

        BukkitTask task = new BukkitRunnable() {
            int tick = 0;
            int hitsDone = 0;

            @Override
            public void run() {
                if (!target.isOnline() || target.isDead() || !activeSessions.containsKey(target.getUniqueId())) {
                    cancelSession(target.getUniqueId(), true);
                    cancel();
                    return;
                }

                // Spawn Reaper right after initial blackout
                if (tick == blackoutTicks) {
                    Location reaperLoc = locationInFrontOf(target, 1.35);
                    ArmorStand reaper = spawnGrimReaper(reaperLoc, 1.15, true);
                    session.reaper = reaper;
                    target.getWorld().spawnParticle(Particle.LARGE_SMOKE, reaperLoc.clone().add(0, 1.1, 0), 25, 0.4, 0.7, 0.4, 0.03);
                    target.getWorld().playSound(reaperLoc, Sound.ENTITY_WITHER_AMBIENT, 1.0f, 0.65f);
                }

                // Stab every intervalTicks
                if (tick >= blackoutTicks && (tick - blackoutTicks) % intervalTicks == 0) {
                    if (hitsDone >= hits) {
                        cancelSession(target.getUniqueId(), true);
                        cancel();
                        return;
                    }
                    hitsDone++;
                    performReaperStab(session, target, caster, damageHp);
                    if (hitsDone >= hits) {
                        // Brief linger before vanishing
                        Bukkit.getScheduler().runTaskLater(plugin, () -> cancelSession(target.getUniqueId(), true), 12L);
                        cancel();
                        return;
                    }
                }

                // Reset arm pose smoothly 8 ticks after a stab
                if (session.reaper != null && !session.reaper.isDead() && tick > blackoutTicks && (tick - blackoutTicks) % intervalTicks == 8) {
                    session.reaper.setRightArmPose(new EulerAngle(Math.toRadians(-35), 0, 0));
                    session.reaper.teleport(locationInFrontOf(target, 1.35));
                }

                tick += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);

        session.task = task;
    }

    private void performReaperStab(ActiveReaperSession session, Player target, Player caster, double damageHp) {
        if (session.reaper != null && !session.reaper.isDead()) {
            // Lunge closer & swing scythe arm forward
            session.reaper.teleport(locationInFrontOf(target, 0.95));
            session.reaper.setRightArmPose(new EulerAngle(Math.toRadians(-105), Math.toRadians(-10), 0));
        }
        World w = target.getWorld();
        Location chest = target.getLocation().add(0, 1.1, 0);
        w.spawnParticle(Particle.SWEEP_ATTACK, chest, 2, 0.2, 0.2, 0.2, 0);
        w.spawnParticle(Particle.SOUL, chest, 10, 0.3, 0.4, 0.3, 0.04);
        w.spawnParticle(Particle.LARGE_SMOKE, chest, 12, 0.3, 0.4, 0.3, 0.02);
        w.playSound(chest, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.7f);
        w.playSound(chest, Sound.ENTITY_WITHER_HURT, 0.9f, 0.75f);

        damageTargetSafely(target, caster, damageHp);
    }

    // ==================== ABILITY 2: SOUL SEVER (SHIFT + F) ====================

    public void castSoulSever(Player caster) {
        if (!caster.hasPermission(plugin.getUsePermission())) {
            caster.sendActionBar(MM.deserialize("<red>You do not have permission to use this weapon.</red>"));
            return;
        }
        long cdLeft = getRemainingSeconds(caster.getUniqueId(), ABILITY_SOUL_SEVER);
        if (cdLeft > 0) {
            caster.sendActionBar(MM.deserialize("<red>ꜱᴏᴜʟ ꜱᴇᴠᴇʀ on cooldown: " + cdLeft + "s</red>"));
            return;
        }

        double radius = plugin.getConfig().getDouble("abilities.soul-sever.radius", 8.0);
        Player target = findTarget(caster, radius);
        if (target == null) {
            caster.sendActionBar(MM.deserialize("<gray>No valid enemy within " + (int) radius + " blocks (or already targeted).</gray>"));
            return;
        }

        int cooldownSec = plugin.getConfig().getInt("abilities.soul-sever.cooldown-seconds", 45);
        double totalDamageHp = plugin.getConfig().getDouble("abilities.soul-sever.damage-hearts", 4.0) * 2.0;
        int durationTicks = Math.max(20, plugin.getConfig().getInt("abilities.soul-sever.duration-ticks", 60));
        double reaperScale = plugin.getConfig().getDouble("abilities.soul-sever.reaper-scale", 1.28);

        setCooldown(caster.getUniqueId(), ABILITY_SOUL_SEVER, cooldownSec);

        // Make victim look forward toward the Reaper standing right in front of them
        Location reaperLoc = locationInFrontOf(target, 0.92);
        ArmorStand reaper = spawnGrimReaper(reaperLoc, reaperScale, false);
        // Right hand extends straight forward onto the target's chest
        reaper.setRightArmPose(new EulerAngle(Math.toRadians(-86), Math.toRadians(12), 0));
        reaper.setLeftArmPose(new EulerAngle(Math.toRadians(-75), Math.toRadians(-15), 0));

        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, durationTicks, 10, false, false, false));
        target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, durationTicks, 0, false, false, false));

        World w = target.getWorld();
        w.playSound(reaperLoc, Sound.ENTITY_WITHER_SPAWN, 0.9f, 0.6f);
        w.playSound(reaperLoc, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.7f);
        caster.sendActionBar(MM.deserialize("<dark_purple>✦ Cast ꜱᴏᴜʟ ꜱᴇᴠᴇʀ on <white>" + target.getName() + "</white></dark_purple>"));

        ActiveReaperSession session = new ActiveReaperSession(target.getUniqueId(), caster.getUniqueId(), true);
        session.reaper = reaper;
        activeSessions.put(target.getUniqueId(), session);

        final int pulses = 2;
        final int pulseEvery = Math.max(10, durationTicks / pulses);
        final double dmgPerPulse = totalDamageHp / pulses;
        final Particle.DustOptions soulBlack = new Particle.DustOptions(Color.fromRGB(15, 5, 25), 1.3f);

        BukkitTask task = new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (!target.isOnline() || target.isDead() || !activeSessions.containsKey(target.getUniqueId())) {
                    cancelSession(target.getUniqueId(), true);
                    cancel();
                    return;
                }

                Location chest = target.getLocation().add(0, 1.15, 0);
                w.spawnParticle(Particle.SOUL, chest, 3, 0.15, 0.15, 0.15, 0.02);
                w.spawnParticle(Particle.DUST, chest, 5, 0.18, 0.18, 0.18, 0, soulBlack);

                if (tick > 0 && tick % pulseEvery == 0) {
                    w.playSound(chest, Sound.ENTITY_WITHER_HURT, 0.9f, 0.65f);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, chest, 10, 0.2, 0.2, 0.2, 0.04);
                    damageTargetSafely(target, caster, dmgPerPulse);
                }

                if (tick >= durationTicks) {
                    w.spawnParticle(Particle.LARGE_SMOKE, reaperLoc.clone().add(0, 1.2, 0), 20, 0.3, 0.6, 0.3, 0.03);
                    cancelSession(target.getUniqueId(), true);
                    cancel();
                    return;
                }

                tick += 4;
            }
        }.runTaskTimer(plugin, 0L, 4L);

        session.task = task;
    }

    // ==================== PASSIVE: EVERY 6 HITS ====================

    public void handleMeleeHit(Player attacker, LivingEntity victim) {
        if (victim instanceof Player pVictim && isTeammate(attacker, pVictim)) {
            return;
        }

        int required = Math.max(1, plugin.getConfig().getInt("abilities.passive.hits-required", 6));
        int count = hitCounters.getOrDefault(attacker.getUniqueId(), 0) + 1;

        if (count < required) {
            hitCounters.put(attacker.getUniqueId(), count);
            attacker.sendActionBar(MM.deserialize("<gray>ᴅᴇᴀᴛʜ'ꜱ ᴛᴏʟʟ: <dark_purple>" + count + "/" + required + "</dark_purple></gray>"));
            return;
        }

        // Trigger on 6th hit
        hitCounters.put(attacker.getUniqueId(), 0);

        double bonusDamageHp = plugin.getConfig().getDouble("abilities.passive.bonus-damage-hearts", 3.0) * 2.0;
        int witherLevel = Math.max(1, plugin.getConfig().getInt("abilities.passive.wither-level", 2));
        int witherSeconds = Math.max(1, plugin.getConfig().getInt("abilities.passive.wither-duration-seconds", 4));

        World w = victim.getWorld();
        Location loc = victim.getLocation().add(0, 1.0, 0);
        w.playSound(loc, Sound.ENTITY_WITHER_AMBIENT, 1.0f, 0.85f);
        w.playSound(loc, Sound.ENTITY_WITHER_SHOOT, 0.7f, 0.7f);
        w.spawnParticle(Particle.SOUL, loc, 16, 0.35, 0.5, 0.35, 0.05);
        w.spawnParticle(Particle.LARGE_SMOKE, loc, 12, 0.3, 0.4, 0.3, 0.02);

        victim.addPotionEffect(new PotionEffect(
                PotionEffectType.WITHER,
                witherSeconds * 20,
                witherLevel - 1,
                false, true, true
        ));

        damageTargetSafely(victim, attacker, bonusDamageHp);
        attacker.sendActionBar(MM.deserialize("<dark_purple>⚓ ᴅᴇᴀᴛʜ'ꜱ ᴛᴏʟʟ ᴛʀɪɢɢᴇʀᴇᴅ! ⚓</dark_purple>"));
    }

    // ==================== HELPERS ====================

    private void applyBlackout(Player target, int ticks) {
        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, ticks, 1, false, false, false));
        target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, ticks, 0, false, false, false));

        if (plugin.getConfig().getBoolean("rules.use-blackout-font-when-pack-loaded", true)
                && packLoadedPlayers.contains(target.getUniqueId())) {
            long stayMs = Math.max(250L, ticks * 50L);
            Title blackout = Title.title(
                    Component.text("\uE900").font(Key.key("angelofdeath", "blackout")).color(NamedTextColor.WHITE),
                    Component.empty(),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(stayMs), Duration.ofMillis(300))
            );
            target.showTitle(blackout);
        }
    }

    private Location locationInFrontOf(Player target, double distance) {
        Location eye = target.getLocation();
        Vector forward = eye.getDirection().setY(0);
        if (forward.lengthSquared() < 0.001) {
            forward = new Vector(0, 0, 1);
        }
        forward.normalize();
        Location loc = target.getLocation().add(forward.multiply(distance));
        // Make Reaper face the target
        Vector toTarget = target.getLocation().toVector().subtract(loc.toVector()).setY(0);
        if (toTarget.lengthSquared() > 0.001) {
            loc.setDirection(toTarget.normalize());
        }
        return loc;
    }

    private ArmorStand spawnGrimReaper(Location loc, double scale, boolean holdScythe) {
        World w = loc.getWorld();
        return w.spawn(loc, ArmorStand.class, stand -> {
            stand.setVisible(false);
            stand.setBasePlate(false);
            stand.setArms(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setCanPickupItems(false);
            stand.setMarker(true);
            stand.setPersistent(false);

            AttributeInstance scaleAttr = stand.getAttribute(Attribute.SCALE);
            if (scaleAttr != null) {
                scaleAttr.setBaseValue(scale);
            }

            EntityEquipment eq = stand.getEquipment();
            if (eq != null) {
                eq.setHelmet(new ItemStack(Material.WITHER_SKELETON_SKULL));
                eq.setChestplate(dyedBlackArmor(Material.LEATHER_CHESTPLATE));
                eq.setLeggings(dyedBlackArmor(Material.LEATHER_LEGGINGS));
                eq.setBoots(dyedBlackArmor(Material.LEATHER_BOOTS));
                if (holdScythe) {
                    eq.setItemInMainHand(ScytheItem.create(plugin));
                }
            }
            stand.setRightArmPose(new EulerAngle(Math.toRadians(-35), 0, 0));
        });
    }

    private ItemStack dyedBlackArmor(Material mat) {
        ItemStack armor = new ItemStack(mat);
        if (armor.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.fromRGB(8, 8, 12));
            armor.setItemMeta(meta);
        }
        return armor;
    }

    private void damageTargetSafely(LivingEntity target, Player caster, double amount) {
        if (target.isDead() || amount <= 0) return;
        internalDamageBypass.add(target.getUniqueId());
        try {
            target.damage(amount, caster);
        } finally {
            internalDamageBypass.remove(target.getUniqueId());
        }
    }

    public void cancelSession(UUID targetId, boolean clearEffects) {
        ActiveReaperSession session = activeSessions.remove(targetId);
        if (session == null) return;

        if (session.task != null) {
            session.task.cancel();
        }
        if (session.reaper != null && !session.reaper.isDead()) {
            session.reaper.remove();
        }
        if (clearEffects) {
            Player target = Bukkit.getPlayer(targetId);
            if (target != null && target.isOnline()) {
                target.removePotionEffect(PotionEffectType.BLINDNESS);
                target.removePotionEffect(PotionEffectType.DARKNESS);
                target.removePotionEffect(PotionEffectType.SLOWNESS);
                target.clearTitle();
            }
        }
    }

    public static class ActiveReaperSession {
        public final UUID targetId;
        public final UUID casterId;
        public final boolean lockLook;
        public ArmorStand reaper;
        public BukkitTask task;

        public ActiveReaperSession(UUID targetId, UUID casterId, boolean lockLook) {
            this.targetId = targetId;
            this.casterId = casterId;
            this.lockLook = lockLook;
        }
    }
}
