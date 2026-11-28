package com.generador.jugador;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class Cmd implements TabExecutor {
    private final GeneradorPlugin pl;

    public Cmd(GeneradorPlugin pl) {
        this.pl = pl;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase();

        if (sub.equals("give")) {
            if (!s.hasPermission("generador.admin")) {
                pl.msg(s, "&cNo tienes permiso.");
                return true;
            }
            Player target = null;
            if (args.length > 1) target = Bukkit.getPlayerExact(args[1]);
            else if (s instanceof Player p) target = p;
            if (target == null) {
                pl.msg(s, "&cUso: /" + label + " give <jugador> [cantidad]");
                return true;
            }
            int amount = 1;
            if (args.length > 2) {
                try {
                    amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
                } catch (NumberFormatException ignored) {
                }
            }
            pl.give(target, pl.createEgg(amount));
            pl.msg(s, "&aLe diste &f" + amount + " &aGenerador(es) De Jugador a &f" + target.getName() + "&a.");
            return true;
        }

        if (sub.equals("reload")) {
            if (!s.hasPermission("generador.admin")) {
                pl.msg(s, "&cNo tienes permiso.");
                return true;
            }
            pl.reloadConfig();
            pl.msg(s, "&aConfiguraciÃ³n recargada.");
            return true;
        }

        if (sub.equals("list")) {
            boolean admin = s.hasPermission("generador.admin");
            int n = 0;
            for (Gen g : pl.manager().all()) {
                if (!admin && !(s instanceof Player p && p.getUniqueId().equals(g.owner))) continue;
                n++;
                String estado = (g.botOn && g.active())
                        ? "&aactivo (" + GeneradorPlugin.time(g.expires - System.currentTimeMillis()) + ")"
                        : "&cinactivo";
                pl.msg(s, "&f" + g.displayName + " &8| &7" + (int) g.x + " " + (int) g.y + " " + (int) g.z + " &8| " + estado);
            }
            if (n == 0) pl.msg(s, "&7No hay generadores.");
            return true;
        }

        pl.msg(s, "&eComandos: &f/" + label + " give <jugador> [cantidad] &7| &f/" + label + " list &7| &f/" + label + " reload");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String o : List.of("give", "list", "reload")) {
                if (o.startsWith(args[0].toLowerCase())) out.add(o);
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) out.add(p.getName());
            }
        }
        return out;
    }
}
