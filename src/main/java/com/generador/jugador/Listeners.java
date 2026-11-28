package com.generador.jugador;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.UUID;

public final class Listeners implements Listener {
    private final GeneradorPlugin pl;

    public Listeners(GeneradorPlugin pl) {
        this.pl = pl;
    }

    /** Colocar el huevo = crear el generador. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!pl.isEgg(e.getItem())) return;
        e.setCancelled(true); // evita que salga un aldeano

        Player p = e.getPlayer();
        if (!p.hasPermission("generador.use")) {
            pl.msg(p, "&cNo tienes permiso para usar esto.");
            return;
        }
        Block clicked = e.getClickedBlock();
        if (clicked == null) return;
        Block target = clicked.getRelative(e.getBlockFace());
        if (!target.isPassable() || !target.getRelative(BlockFace.UP).isPassable()) {
            pl.msg(p, "&cNo hay espacio para el NPC ahÃ­.");
            return;
        }
        int max = pl.getConfig().getInt("max-por-jugador", 5);
        if (max > 0 && !p.hasPermission("generador.admin") && pl.manager().countOwned(p.getUniqueId()) >= max) {
            pl.msg(p, "&cYa tienes el mÃ¡ximo de generadores (&f" + max + "&c).");
            return;
        }

        Location loc = target.getLocation().add(0.5, 0, 0.5);
        pl.manager().create(p, loc);

        ItemStack hand = p.getInventory().getItemInMainHand();
        hand.setAmount(hand.getAmount() - 1);
        p.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);

        pl.msg(p, "&aGenerador colocado. &7AgÃ¡chate y haz clic derecho sobre Ã©l para abrir el menÃº.");
    }

    /** Agacharse + clic derecho sobre el NPC = abrir menÃº. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onClickEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Entity ent = e.getRightClicked();

        String id = ent.getPersistentDataContainer().get(pl.genKey, PersistentDataType.STRING);
        Gen g = null;
        if (id != null) {
            try {
                g = pl.manager().get(UUID.fromString(id));
            } catch (IllegalArgumentException ignored) {
            }
            e.setCancelled(true);
        } else if (ent instanceof Player bot) {
            g = pl.manager().byBotName(bot.getName());
            if (g != null) e.setCancelled(true);
        }
        if (g == null) return;

        Player p = e.getPlayer();
        if (!pl.canManage(p, g)) {
            pl.msg(p, "&cEste generador no es tuyo.");
            return;
        }
        if (!p.isSneaking()) {
            pl.msg(p, "&eAgÃ¡chate (shift) y haz clic derecho para abrir el menÃº.");
            return;
        }
        Menu.open(pl, p, g);
    }

    /** Protege las entidades del plugin. */
    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity().getPersistentDataContainer().has(pl.genKey, PersistentDataType.STRING)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onStand(PlayerArmorStandManipulateEvent e) {
        if (e.getRightClicked().getPersistentDataContainer().has(pl.genKey, PersistentDataType.STRING)) {
            e.setCancelled(true);
        }
    }

    /** Renombrar escribiendo en el chat. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        UUID gid = pl.pendingRename.remove(p.getUniqueId());
        if (gid == null) return;
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();

        Bukkit.getScheduler().runTask(pl, () -> {
            Gen g = pl.manager().get(gid);
            if (g == null) return;
            if (text.equalsIgnoreCase("cancelar")) {
                pl.msg(p, "&7Cancelado.");
                return;
            }
            if (text.isEmpty() || text.length() > 32) {
                pl.msg(p, "&cEl nombre debe tener entre 1 y 32 caracteres.");
                return;
            }
            pl.manager().rename(g, text);
            pl.msg(p, "&aNombre cambiado a &f" + text);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pl.pendingRename.remove(e.getPlayer().getUniqueId());
    }
}
