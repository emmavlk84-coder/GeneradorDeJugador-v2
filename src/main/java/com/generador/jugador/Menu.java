package com.generador.jugador;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Menu implements InventoryHolder {
    static final int SLOT_ACTIVAR = 11;
    static final int SLOT_SKIN = 13;
    static final int SLOT_POSE = 15;
    static final int SLOT_NOMBRE = 21;
    static final int SLOT_RECOGER = 23;

    private final UUID genId;
    private Inventory inv;

    private Menu(UUID genId) {
        this.genId = genId;
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    private static ItemStack item(GeneradorPlugin pl, Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(pl.c(name));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(pl.c(s));
        meta.lore(l);
        it.setItemMeta(meta);
        return it;
    }

    private static String poseName(Gen.Pose p) {
        return switch (p) {
            case STAND -> "De pie";
            case SNEAK -> "Agachado";
            case SIT -> "Sentado";
        };
    }

    public static void open(GeneradorPlugin pl, Player p, Gen g) {
        Menu m = new Menu(g.id);
        Inventory inv = Bukkit.createInventory(m, 27, pl.c("&8Generador De Jugador"));
        m.inv = inv;

        ItemStack pane = item(pl, Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);

        boolean on = g.botOn && g.active();
        String estado = on
                ? "&aActivo &7- quedan &f" + GeneradorPlugin.time(g.expires - System.currentTimeMillis())
                : "&cInactivo";

        inv.setItem(SLOT_ACTIVAR, item(pl, on ? Material.CLOCK : Material.EMERALD_BLOCK,
                on ? "&a&lExtender +" + pl.hours() + "h" : "&a&lActivar cargador (" + pl.hours() + "h)",
                List.of(
                        "&7Estado: " + estado,
                        "&7Carga &f3x3 chunks &7y actÃºa como jugador",
                        "&7(granjas de slimes y spawners).",
                        "",
                        "&7Precio: &6$" + GeneradorPlugin.money(pl.price()),
                        "&eClic para pagar")));

        inv.setItem(SLOT_SKIN, item(pl, Material.PLAYER_HEAD, "&b&lCambiar skin",
                List.of("&7Abre los ajustes del NPC.", "&7Solo disponible si estÃ¡ activo.", "", "&eClic para abrir")));

        inv.setItem(SLOT_POSE, item(pl, Material.OAK_STAIRS, "&d&lCambiar pose",
                List.of("&7Pose actual: &f" + poseName(g.pose), "&7De pie, agachado o sentado.",
                        "&7Solo disponible si estÃ¡ activo.", "", "&eClic para cambiar")));

        inv.setItem(SLOT_NOMBRE, item(pl, Material.NAME_TAG, "&6&lCambiar nombre",
                List.of("&7Nombre actual: &f" + g.displayName, "", "&eClic y escribe el nombre en el chat")));

        inv.setItem(SLOT_RECOGER, item(pl, Material.BARRIER, "&c&lRecoger generador",
                List.of("&7Devuelve el huevo y borra el NPC.", "&cSe pierde el tiempo restante.", "", "&eShift + clic")));

        p.openInventory(inv);
    }

    public static final class MenuListener implements Listener {
        private final GeneradorPlugin pl;

        public MenuListener(GeneradorPlugin pl) {
            this.pl = pl;
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
        }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
            e.setCancelled(true);
            if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
            if (!(e.getWhoClicked() instanceof Player p)) return;

            Gen g = pl.manager().get(m.genId);
            if (g == null) {
                p.closeInventory();
                return;
            }
            if (!pl.canManage(p, g)) {
                pl.msg(p, "&cEste generador no es tuyo.");
                p.closeInventory();
                return;
            }
            boolean on = g.botOn && g.active();

            switch (e.getSlot()) {
                case SLOT_ACTIVAR -> {
                    if (!p.hasPermission("generador.free")) {
                        if (!pl.eco().available()) {
                            pl.msg(p, "&cNo hay economÃ­a (Vault) instalada en el servidor.");
                            return;
                        }
                        if (!pl.eco().withdraw(p, pl.price())) {
                            pl.msg(p, "&cNo tienes suficiente dinero. Necesitas &6$" + GeneradorPlugin.money(pl.price()) + "&c.");
                            return;
                        }
                    }
                    pl.manager().activate(g, pl.hours() * 3_600_000L);
                    pl.msg(p, "&aGenerador activo. Tiempo restante: &f"
                            + GeneradorPlugin.time(g.expires - System.currentTimeMillis()));
                    open(pl, p, g);
                }
                case SLOT_SKIN -> {
                    if (!on) {
                        pl.msg(p, "&cActiva el cargador primero: el NPC solo existe mientras estÃ¡ activo.");
                        return;
                    }
                    p.closeInventory();
                    String cmd = pl.getConfig().getString("comandos.skin-jugador", "fpp settings {bot}")
                            .replace("{bot}", g.botName);
                    if (cmd.startsWith("/")) cmd = cmd.substring(1);
                    p.performCommand(cmd);
                }
                case SLOT_POSE -> {
                    if (!on) {
                        pl.msg(p, "&cActiva el cargador primero: el NPC solo existe mientras estÃ¡ activo.");
                        return;
                    }
                    boolean ok = pl.manager().cyclePose(g);
                    if (!ok) pl.msg(p, "&cNo se pudo sentar al NPC (se dejÃ³ de pie).");
                    open(pl, p, g);
                }
                case SLOT_NOMBRE -> {
                    p.closeInventory();
                    pl.pendingRename.put(p.getUniqueId(), g.id);
                    pl.msg(p, "&eEscribe el nuevo nombre en el chat (mÃ¡x. 32 caracteres, admite &&-colores). Escribe &fcancelar &epara salir.");
                }
                case SLOT_RECOGER -> {
                    if (!e.isShiftClick()) {
                        pl.msg(p, "&eUsa &fShift + clic &epara recoger el generador.");
                        return;
                    }
                    pl.manager().remove(g);
                    pl.give(p, pl.createEgg(1));
                    p.closeInventory();
                    pl.msg(p, "&aGenerador recogido.");
                }
                default -> {
                }
            }
        }
    }
}
