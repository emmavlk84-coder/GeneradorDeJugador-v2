package com.generador.jugador;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class GenManager {
    private record ChunkKey(UUID world, int x, int z) {}

    private final GeneradorPlugin pl;
    private final Map<UUID, Gen> gens = new LinkedHashMap<>();
    private final Set<ChunkKey> ticketed = new HashSet<>();
    private final File file;

    public GenManager(GeneradorPlugin pl) {
        this.pl = pl;
        this.file = new File(pl.getDataFolder(), "data.yml");
    }

    // ---------------------------------------------------------------- consulta

    public Gen get(UUID id) {
        return gens.get(id);
    }

    public Collection<Gen> all() {
        return gens.values();
    }

    public Gen byBotName(String name) {
        for (Gen g : gens.values()) {
            if (g.botName.equalsIgnoreCase(name)) return g;
        }
        return null;
    }

    public int countOwned(UUID owner) {
        int n = 0;
        for (Gen g : gens.values()) if (g.owner.equals(owner)) n++;
        return n;
    }

    public Location loc(Gen g) {
        World w = Bukkit.getWorld(g.world);
        return w == null ? null : new Location(w, g.x, g.y, g.z);
    }

    // ---------------------------------------------------------------- datos

    private static UUID uuidOrNull(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("generators");
        if (s == null) return;
        for (String key : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(key);
            if (c == null) continue;
            try {
                Gen g = new Gen(UUID.fromString(key));
                g.owner = UUID.fromString(Objects.requireNonNull(c.getString("owner")));
                g.world = UUID.fromString(Objects.requireNonNull(c.getString("world")));
                g.x = c.getDouble("x");
                g.y = c.getDouble("y");
                g.z = c.getDouble("z");
                g.botName = c.getString("bot", "Gen_" + key.substring(0, 6));
                g.displayName = c.getString("name", "Generador");
                g.expires = c.getLong("expires", 0L);
                g.botOn = c.getBoolean("botOn", false);
                try {
                    g.pose = Gen.Pose.valueOf(c.getString("pose", "STAND"));
                } catch (IllegalArgumentException ignored) {
                    g.pose = Gen.Pose.STAND;
                }
                g.placeholder = uuidOrNull(c.getString("placeholder"));
                g.hitbox = uuidOrNull(c.getString("hitbox"));
                g.seat = uuidOrNull(c.getString("seat"));
                gens.put(g.id, g);
            } catch (Exception ex) {
                pl.getLogger().warning("No se pudo leer el generador " + key + ": " + ex.getMessage());
            }
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Gen g : gens.values()) {
            String p = "generators." + g.id + ".";
            y.set(p + "owner", g.owner.toString());
            y.set(p + "world", g.world.toString());
            y.set(p + "x", g.x);
            y.set(p + "y", g.y);
            y.set(p + "z", g.z);
            y.set(p + "bot", g.botName);
            y.set(p + "name", g.displayName);
            y.set(p + "expires", g.expires);
            y.set(p + "botOn", g.botOn);
            y.set(p + "pose", g.pose.name());
            y.set(p + "placeholder", g.placeholder == null ? null : g.placeholder.toString());
            y.set(p + "hitbox", g.hitbox == null ? null : g.hitbox.toString());
            y.set(p + "seat", g.seat == null ? null : g.seat.toString());
        }
        try {
            pl.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException e) {
            pl.getLogger().severe("No se pudo guardar data.yml: " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- comandos al bot

    private static String fmt(double d) {
        return String.format(Locale.US, "%.2f", d);
    }

    private String ownerName(Gen g) {
        String n = Bukkit.getOfflinePlayer(g.owner).getName();
        return n == null ? "desconocido" : n;
    }

    public void run(String key, Gen g, String value) {
        String t = pl.getConfig().getString("comandos." + key, "");
        if (t == null || t.isBlank()) return;
        World w = Bukkit.getWorld(g.world);
        String cmd = t.replace("{bot}", g.botName)
                .replace("{x}", fmt(g.x))
                .replace("{y}", fmt(g.y))
                .replace("{z}", fmt(g.z))
                .replace("{world}", w == null ? "world" : w.getName())
                .replace("{owner}", ownerName(g))
                .replace("{value}", value);
        if (cmd.startsWith("/")) cmd = cmd.substring(1);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
    }

    // ---------------------------------------------------------------- entidades

    private void removeEntity(UUID id) {
        if (id == null) return;
        Entity e = Bukkit.getEntity(id);
        if (e != null) e.remove();
    }

    private void spawnHitbox(Gen g) {
        Location l = loc(g);
        if (l == null) return;
        Interaction in = l.getWorld().spawn(l, Interaction.class, i -> {
            i.setInteractionWidth(0.9f);
            i.setInteractionHeight(2.0f);
            i.setResponsive(true);
            i.setPersistent(true);
            i.getPersistentDataContainer().set(pl.genKey, PersistentDataType.STRING, g.id.toString());
        });
        g.hitbox = in.getUniqueId();
    }

    private void spawnPlaceholder(Gen g) {
        Location l = loc(g);
        if (l == null) return;
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        if (head.getItemMeta() instanceof SkullMeta sm) {
            sm.setOwningPlayer(Bukkit.getOfflinePlayer(g.owner));
            head.setItemMeta(sm);
        }
        ArmorStand a = l.getWorld().spawn(l, ArmorStand.class, s -> {
            s.setMarker(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setPersistent(true);
            s.setBasePlate(false);
            s.setArms(true);
            s.customName(pl.c("&7" + g.displayName + " &c(inactivo)"));
            s.setCustomNameVisible(true);
            if (s.getEquipment() != null) s.getEquipment().setHelmet(head);
            s.getPersistentDataContainer().set(pl.genKey, PersistentDataType.STRING, g.id.toString());
        });
        g.placeholder = a.getUniqueId();
    }

    public Player findBot(Gen g) {
        Location l = loc(g);
        if (l == null) return null;
        for (Entity e : l.getWorld().getNearbyEntities(l, 4, 4, 4)) {
            if (e instanceof Player p && p.getName().equalsIgnoreCase(g.botName)) return p;
        }
        return null;
    }

    // ---------------------------------------------------------------- ciclo de vida

    public Gen create(Player owner, Location blockCenter) {
        Gen g = new Gen(UUID.randomUUID());
        g.owner = owner.getUniqueId();
        g.world = blockCenter.getWorld().getUID();
        g.x = blockCenter.getX();
        g.y = blockCenter.getY();
        g.z = blockCenter.getZ();
        g.botName = pl.getConfig().getString("bot.prefijo-nombre", "Gen_") + g.id.toString().substring(0, 6);
        gens.put(g.id, g);
        spawnHitbox(g);
        spawnPlaceholder(g);
        save();
        return g;
    }

    /** Suma tiempo; si estaba inactivo, crea el bot. */
    public void activate(Gen g, long millis) {
        long now = System.currentTimeMillis();
        boolean wasOn = g.botOn && g.active();
        g.expires = Math.max(now, g.expires) + millis;
        if (!wasOn) {
            removeEntity(g.placeholder);
            g.placeholder = null;
            g.botOn = true;
            ensureBot(g);
        }
        refreshTickets();
        save();
    }

    /** Ordena crear el bot (si FPP ya lo tiene, lo rechazarÃ¡ sin problema). */
    private void ensureBot(Gen g) {
        run("spawn", g, "");
        long delay = pl.getConfig().getLong("bot.retraso-ticks", 60L);
        Bukkit.getScheduler().runTaskLater(pl, () -> postSpawn(g), delay);
    }

    private void postSpawn(Gen g) {
        if (!gens.containsKey(g.id) || !g.botOn || !g.active()) return;
        run("propietario", g, "");
        run("congelar", g, "");
        run("renombrar", g, g.displayName);
        if (g.pose != Gen.Pose.STAND) applyPose(g);
    }

    public void deactivate(Gen g) {
        removeSeat(g);
        if (g.botOn) {
            run("quitar", g, "");
            g.botOn = false;
        }
        g.pose = Gen.Pose.STAND;
        if (g.placeholder == null) spawnPlaceholder(g);
        refreshTickets();
        save();
    }

    public void remove(Gen g) {
        removeSeat(g);
        if (g.botOn) run("quitar", g, "");
        removeEntity(g.hitbox);
        removeEntity(g.placeholder);
        gens.remove(g.id);
        refreshTickets();
        save();
    }

    public void rename(Gen g, String name) {
        g.displayName = name;
        if (g.placeholder != null) {
            Entity e = Bukkit.getEntity(g.placeholder);
            if (e != null) e.customName(pl.c("&7" + name + " &c(inactivo)"));
        }
        if (g.botOn) run("renombrar", g, name);
        save();
    }

    // ---------------------------------------------------------------- pose

    private void removeSeat(Gen g) {
        removeEntity(g.seat);
        g.seat = null;
    }

    private boolean sit(Gen g) {
        Player bot = findBot(g);
        Location l = loc(g);
        if (bot == null || l == null) return false;
        ArmorStand seat = l.getWorld().spawn(l.clone().add(0, -0.1, 0), ArmorStand.class, s -> {
            s.setMarker(true);
            s.setInvisible(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setPersistent(true);
            s.getPersistentDataContainer().set(pl.genKey, PersistentDataType.STRING, g.id.toString());
        });
        g.seat = seat.getUniqueId();
        if (!seat.addPassenger(bot)) {
            removeSeat(g);
            return false;
        }
        return true;
    }

    /** Aplica g.pose. Devuelve false si no se pudo (solo puede fallar al sentarse). */
    public boolean applyPose(Gen g) {
        removeSeat(g);
        switch (g.pose) {
            case STAND -> run("agachar-no", g, "");
            case SNEAK -> run("agachar-si", g, "");
            case SIT -> {
                run("agachar-no", g, "");
                return sit(g);
            }
        }
        return true;
    }

    /** De pie -> agachado -> sentado -> de pie. Devuelve false si no pudo sentarse. */
    public boolean cyclePose(Gen g) {
        g.pose = switch (g.pose) {
            case STAND -> Gen.Pose.SNEAK;
            case SNEAK -> Gen.Pose.SIT;
            case SIT -> Gen.Pose.STAND;
        };
        boolean ok = applyPose(g);
        if (!ok) {
            g.pose = Gen.Pose.STAND;
            applyPose(g);
        }
        save();
        return ok;
    }

    // ---------------------------------------------------------------- chunks

    /** Mantiene cargados los 3x3 chunks de cada generador activo. */
    public void refreshTickets() {
        Set<ChunkKey> want = new HashSet<>();
        for (Gen g : gens.values()) {
            if (!(g.botOn && g.active())) continue;
            int cx = ((int) Math.floor(g.x)) >> 4;
            int cz = ((int) Math.floor(g.z)) >> 4;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    want.add(new ChunkKey(g.world, cx + dx, cz + dz));
                }
            }
        }
        for (ChunkKey k : new ArrayList<>(ticketed)) {
            if (want.contains(k)) continue;
            World w = Bukkit.getWorld(k.world());
            if (w != null) w.removePluginChunkTicket(k.x(), k.z(), pl);
            ticketed.remove(k);
        }
        for (ChunkKey k : want) {
            if (ticketed.contains(k)) continue;
            World w = Bukkit.getWorld(k.world());
            if (w != null) {
                w.addPluginChunkTicket(k.x(), k.z(), pl);
                ticketed.add(k);
            }
        }
    }

    // ---------------------------------------------------------------- tareas

    public void tickExpiry() {
        for (Gen g : new ArrayList<>(gens.values())) {
            if (g.botOn && !g.active()) {
                deactivate(g);
                Player o = Bukkit.getPlayer(g.owner);
                if (o != null) {
                    pl.msg(o, "&cTu generador &f" + g.displayName + " &cse quedÃ³ sin tiempo. ActÃ­valo otra vez desde su menÃº.");
                }
            }
        }
    }

    /** Tras reiniciar: vuelve a pedir los bots de los generadores activos y apaga los vencidos. */
    public void startupSync() {
        for (Gen g : new ArrayList<>(gens.values())) {
            if (!g.botOn) continue;
            if (g.active()) ensureBot(g);
            else deactivate(g);
        }
    }
    }
