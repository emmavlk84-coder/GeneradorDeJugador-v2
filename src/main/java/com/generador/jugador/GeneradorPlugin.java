package com.generador.jugador;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class GeneradorPlugin extends JavaPlugin {
    public NamespacedKey eggKey;
    public NamespacedKey genKey;
    /** jugador -> generador que estÃ¡ renombrando (esperando mensaje en el chat). */
    public final Map<UUID, UUID> pendingRename = new ConcurrentHashMap<>();

    private GenManager manager;
    private final Eco eco = new Eco();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        eggKey = new NamespacedKey(this, "generator_egg");
        genKey = new NamespacedKey(this, "generator_id");

        manager = new GenManager(this);
        manager.load();

        getServer().getPluginManager().registerEvents(new Listeners(this), this);
        getServer().getPluginManager().registerEvents(new Menu.MenuListener(this), this);

        PluginCommand cmd = getCommand("generador");
        if (cmd != null) {
            Cmd c = new Cmd(this);
            cmd.setExecutor(c);
            cmd.setTabCompleter(c);
        }

        manager.refreshTickets();
        getServer().getScheduler().runTaskTimer(this, manager::tickExpiry, 200L, 200L);
        getServer().getScheduler().runTaskLater(this, manager::startupSync, 100L);
    }

    @Override
    public void onDisable() {
        if (manager != null) manager.save();
        for (var w : Bukkit.getWorlds()) w.removePluginChunkTickets(this);
    }

    public GenManager manager() {
        return manager;
    }

    public Eco eco() {
        return eco;
    }

    // ---------------------------------------------------------------- utilidades

    /** Texto con cÃ³digos &, sin cursiva. */
    public Component c(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public void msg(CommandSender to, String s) {
        String prefix = getConfig().getString("prefijo", "&8[&6Generador&8] &7");
        to.sendMessage(c(prefix + s));
    }

    public double price() {
        return getConfig().getDouble("precio", 100000);
    }

    public long hours() {
        return getConfig().getLong("horas", 24);
    }

    public static String money(double d) {
        return String.format(Locale.US, "%,.0f", d);
    }

    public static String time(long ms) {
        if (ms < 0) ms = 0;
        long h = ms / 3_600_000L;
        long m = (ms / 60_000L) % 60;
        return h + "h " + m + "m";
    }

    public boolean canManage(Player p, Gen g) {
        return p.getUniqueId().equals(g.owner) || p.hasPermission("generador.admin");
    }

    // ---------------------------------------------------------------- huevo

    public ItemStack createEgg(int amount) {
        ItemStack it = new ItemStack(Material.VILLAGER_SPAWN_EGG, amount);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(c("&e&lGenerador De Jugador"));
        meta.lore(List.of(
                c("&7ColÃ³calo en el suelo para crear un NPC."),
                c("&7AgÃ¡chate y haz clic derecho sobre Ã©l"),
                c("&7para abrir su menÃº.")));
        meta.getPersistentDataContainer().set(eggKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(meta);
        return it;
    }

    public boolean isEgg(ItemStack it) {
        if (it == null || it.getType() != Material.VILLAGER_SPAWN_EGG || !it.hasItemMeta()) return false;
        return it.getItemMeta().getPersistentDataContainer().has(eggKey, PersistentDataType.BYTE);
    }

    public void give(Player p, ItemStack item) {
        for (ItemStack left : p.getInventory().addItem(item).values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), left);
        }
    }
}
