# Generador De Jugador (Paper 26.3)

Huevo de aldeano "Generador De Jugador" -> al colocarlo crea un NPC quieto.
Agáchate + clic derecho en el NPC -> menú:

- **Activar / Extender**: paga $100,000 (Vault) por 24 h. Mientras está activo carga 3x3 chunks
  (el del NPC + los 8 de alrededor) y el NPC es un bot de FakePlayerPlugin que cuenta como
  jugador (granjas de slimes, spawners).
- **Cambiar skin**: abre los ajustes del bot de FPP (ahí está la skin).
- **Cambiar pose**: de pie / agachado / sentado.
- **Cambiar nombre**: lo escribes en el chat.
- **Recoger**: Shift + clic, te devuelve el huevo.

Al acabarse las 24 h el bot desaparece, se sueltan los chunks y el generador queda
"inactivo" (se ve una cabeza con tu nombre) hasta que pagues otra vez.

## Requisitos en el servidor
1. Paper 26.3
2. **FakePlayerPlugin** (Modrinth: fake-player-plugin-fpp)
3. **Vault** + un plugin de economía (EssentialsX, etc.)

## Cómo compilar (necesitas JDK 25)
### Opción A: en tu PC
```
mvn package
```
El jar queda en `target/GeneradorDeJugador.jar`.

### Opción B: sin instalar nada (GitHub)
1. Crea un repositorio en github.com y sube TODO el contenido de esta carpeta
   (incluida la carpeta oculta `.github`).
2. Entra a la pestaña **Actions** -> workflow **build** -> espera a que termine.
3. Abre la ejecución y descarga el artefacto **GeneradorDeJugador** (es el .jar).

Pon el .jar en `plugins/` y reinicia.

## Uso
- `/generador give <jugador> [cantidad]` — da el huevo (permiso `generador.admin`).
- `/generador list` — lista generadores.
- `/generador reload` — recarga config.yml.

Para que los jugadores puedan cambiar la skin necesitan el permiso `fpp.settings` de FPP.

## Si algo falla
- **No compila / no baja paper-api**: en `pom.xml` cambia `<paper.version>` por una versión
  exacta de https://repo.papermc.io (busca `26.3.build.XX-stable`).
- **El bot no se crea o no se congela**: los comandos que usa están en `config.yml`
  (sección `comandos`). Compáralos con `/fpp help` y ajústalos sin recompilar.
- **"Sentado" no funciona**: depende de que el bot de FPP se pueda montar en una entidad.
  Si falla, el plugin lo deja de pie.
- **Cambiar nombre**: usa `/fpp rename`; si tu FPP lo trata distinto, edita `comandos.renombrar`.
