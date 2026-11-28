package com.generador.jugador;

import java.util.UUID;

/** Datos de un generador colocado en el mundo. */
public final class Gen {
    public enum Pose { STAND, SNEAK, SIT }

    public final UUID id;
    public UUID owner;
    public UUID world;
    public double x, y, z;
    public String botName;
    public String displayName = "Generador";
    public long expires;          // milisegundos (epoch) en que termina la activaciÃ³n
    public boolean botOn;         // true si se ordenÃ³ crear el bot
    public Pose pose = Pose.STAND;
    public UUID placeholder;      // armor stand mostrado cuando estÃ¡ inactivo
    public UUID hitbox;           // entidad Interaction donde se hace clic
    public UUID seat;             // armor stand usado como asiento

    public Gen(UUID id) {
        this.id = id;
    }

    public boolean active() {
        return expires > System.currentTimeMillis();
    }
}
