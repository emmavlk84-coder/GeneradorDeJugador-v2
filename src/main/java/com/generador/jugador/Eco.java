package com.generador.jugador;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;

/** Acceso a Vault por reflexiĂłn (asĂ­ no hace falta compilar contra Vault). */
public final class Eco {
    private Object provider;
    private Method balance;
    private Method withdraw;
    private Method success;

    private boolean resolve() {
        if (provider != null) return true;
        try {
            Class<?> c = Class.forName("net.milkbowl.vault.economy.Economy");
            RegisteredServiceProvider<?> rsp = Bukkit.getServicesManager().getRegistration(c);
            if (rsp == null) return false;
            provider = rsp.getProvider();
            balance = c.getMethod("getBalance", OfflinePlayer.class);
            withdraw = c.getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
            Class<?> r = Class.forName("net.milkbowl.vault.economy.EconomyResponse");
            success = r.getMethod("transactionSuccess");
            return true;
        } catch (Throwable t) {
            provider = null;
            return false;
        }
    }

    public boolean available() {
        return resolve();
    }

    public boolean withdraw(OfflinePlayer p, double amount) {
        if (!resolve()) return false;
        try {
            double bal = (double) balance.invoke(provider, p);
            if (bal < amount) return false;
            Object resp = withdraw.invoke(provider, p, amount);
            return (boolean) success.invoke(resp);
        } catch (Throwable t) {
            return false;
        }
    }
}
