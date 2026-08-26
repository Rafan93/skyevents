# SkyEvents

Plugin de Paper (1.21.4, Java 21) que organiza eventos comunitarios temporizados en
servidores Skyblock: **Cultivos**, **Pesca** y **Caza de mobs**. Los jugadores puntúan
desde su propia isla y al terminar el evento se reparten recompensas al top 5.

## Qué hace, en detalle

SkyEvents lanza periódicamente un "evento" de duración fija (por defecto 3 minutos)
de uno de estos tres tipos, y durante ese tiempo cualquier jugador que realice la
acción correspondiente **desde su propia isla** suma puntos a una clasificación en
vivo:

- **Cultivos**: romper (o cosechar, en el caso de bayas/uvas de caverna) un cultivo
  configurado en `points.farming.materials`. Por defecto solo cuenta si el cultivo
  está totalmente crecido (`require-fully-grown: true`) **y** si lo plantó el propio
  jugador (`require-player-planted: true` — ver "Seguridad" más abajo), con un tope
  de puntos de Cultivos por jugador y evento (`max-points-per-player-per-event`).
- **Pesca**: pescar un objeto con caña. La puntuación depende de su rareza, resuelta
  por `RarityResolver` a partir del material (o, si se configura, del nombre/lore del
  objeto pescado) según `points.fishing.rarities`.
- **Caza de mobs**: matar una entidad. La puntuación depende del tipo de mob según
  `points.mob_killing.entities`, con un valor por defecto (`points.mob_killing.default`)
  para los que no estén listados.

Un evento se puede iniciar de dos formas:

1. **Automáticamente**: `EventManager` programa el siguiente evento con un retraso
   aleatorio entre `min-interval-minutes` y `max-interval-minutes` (si
   `general.auto-schedule.enabled` es `true`), de un tipo aleatorio entre los
   listados en `general.enabled-event-types`.
2. **Manualmente**: un admin con `skyevents.admin` usa `/skyevent start [tipo]`.

Mientras el evento está activo, todos los jugadores conectados ven una boss bar con
el tipo de evento, el tiempo restante y quién va en cabeza, se lanzan avisos por
chat/actionbar en los instantes definidos en `general.warning-times-seconds`, y cada
jugador recibe feedback en su actionbar cada vez que puntúa (`points-gained`). Al
terminar (por tiempo o con `/skyevent stop`), se anuncia la clasificación final por
chat y `RewardManager` ejecuta, como consola, los comandos configurados en
`rewards.top1`..`top5` (sustituyendo `%player%`) para el top 5 — normalmente para
darles algo (dinero, ítems, kits) a través del plugin de economía del servidor.

Toda la puntuación de una isla depende de `IslandChecker`: con **BentoBox**
instalado se comprueba la isla real del jugador (dueño o miembro); sin BentoBox se
usa un modo más permisivo por lista de mundos (ver siguiente sección y la sección
de seguridad más abajo).

## Detección de isla

- Si el plugin **BentoBox** está presente, se enlaza con él por reflexión
  (`BentoBoxIslandChecker`) para saber si un jugador está dentro de su propia isla.
  No hay dependencia dura de BentoBox en el `pom.xml` a propósito, porque su API
  cambia entre versiones; solo hace falta que `BentoBox.jar` esté en el servidor
  en tiempo de ejecución.
- Si BentoBox no está instalado (o falla el enlace), se usa `WorldIslandChecker`,
  que valida contra la lista `general.fallback-worlds` del config.

## Comandos

`/skyevent` (alias `/se`, `/evento`)

| Uso | Permiso | Descripción |
|---|---|---|
| `/skyevent` o `/skyevent top` | `skyevents.use` | Muestra la clasificación del evento activo |
| `/skyevent start [tipo]` | `skyevents.admin` | Fuerza el inicio de un evento (tipo aleatorio si se omite) |
| `/skyevent stop` | `skyevents.admin` | Detiene el evento activo y reparte premios según la clasificación actual |
| `/skyevent reload` | `skyevents.admin` | Recarga `config.yml` |

Tipos válidos: `farming`, `fishing`, `mob_killing`.

## Configuración (`config.yml`)

- `general.auto-schedule`: activa/desactiva la programación automática y el
  intervalo aleatorio (min/max minutos) entre eventos.
- `general.event-duration-minutes`: duración de cada evento (actualmente 3 min).
- `general.warning-times-seconds`: instantes (segundos restantes) en los que se
  avisa en chat/actionbar antes de que acabe el evento.
- `general.enabled-event-types`: qué tipos pueden salir sorteados automáticamente.
- `points.farming` / `points.mob_killing` / `points.fishing`: puntuación por
  material, entidad o rareza de pesca. Cada valor está comentado explicando el
  criterio (dificultad, riesgo, disponibilidad de spawners, etc.).
- `points.farming.require-player-planted`: solo puntúa un cultivo si lo plantó el
  propio jugador (no generación natural). Ver "Seguridad" más abajo.
- `points.farming.max-points-per-player-per-event`: tope de puntos de Cultivos por
  jugador en un mismo evento (`0` = sin límite). Ver "Seguridad" más abajo.
- `points.integrations`: bloque comentado, preparado pero **inactivo**, para
  enganchar con un plugin de spawners (Pecces) y con `/aventura`. Hay TODOs en
  `EventConfig.java` y `MobKillListener.java` indicando qué añadir si se activa.
- `rewards.top1`..`top5`: comandos de consola ejecutados al terminar el evento
  (`%player%` se sustituye por el nombre).
- `messages.*`: todos los textos del plugin, con códigos de color `&`.

## Seguridad y posibles vulnerabilidades

Revisión de todo el código fuente (`src/main/java`). No es un plugin con superficie
de red, base de datos ni entrada externa serializada, así que no hay vectores
clásicos de inyección SQL/XSS/deserialización. El riesgo real está en el **abuso
de la puntuación**, porque esa puntuación se traduce en recompensas reales
(`rewards.topN` ejecuta comandos de economía). Hallazgos, de más a menos
relevante:

1. ~~**Granja de puntos sin comprobar que el jugador plantó el cultivo**~~ —
   **corregido.** `FarmingListener` ahora exige (`points.farming.require-player-planted`,
   activo por defecto) que el bloque roto/cosechado lo haya plantado un jugador: se
   marca al colocar la semilla/caña/bambú/etc. (`onPlace`, `BlockPlaceEvent`) y la
   marca se propaga a los bloques nuevos que aparecen al crecer — caña/bambú
   creciendo hacia arriba, melón/calabaza saliendo del tallo — (`onGrow`,
   `BlockGrowEvent`), comprobando siempre un vecino ya marcado. La marca se guarda en
   el `PersistentDataContainer` del **chunk** del bloque (los cultivos normales no
   son tile entities y no tienen PDC propio) con una clave por posición, y se borra
   al romper el bloque para no acumularse indefinidamente. Esto bloquea puntuar con
   generación natural — bayas dulces silvestres, bambú salvaje, cacao salvaje en
   jungla — y, en particular, las uvas de caverna (`CAVE_VINES`/`CAVE_VINES_PLANT`)
   nunca vuelven a puntuar porque en vanilla no se pueden plantar. Además se añadió
   `points.farming.max-points-per-player-per-event` (tope de puntos de Cultivos por
   jugador y evento, por defecto 60), para que ni siquiera una granja propia ya
   crecida de antes (o una automática muy grande) pueda arrasarse entera en segundos
   en cuanto empieza el evento. Código: `FarmingListener.java`
   (`src/main/java/com/rafan/skyevents/listeners/FarmingListener.java`).

   **Limitación conocida que queda abierta** (no cubierta por esta corrección):
   un jugador podría "pre-preparar" un evento de Caza de mobs encerrando de antemano
   varios mobs en una jaula/trampa y matarlos todos de golpe en cuanto empieza —
   los puntos de mob-killing/pesca no tienen el equivalente al tope por evento de
   Cultivos porque sus valores (hasta 100 pts por un Ender Dragon) están pensados
   para premiar un único kill difícil, así que un tope genérico penalizaría también
   esos kills legítimos. Habría que diseñarlo por tipo si se quiere cerrar del todo.
2. **`WorldIslandChecker` no comprueba "isla propia", solo "mundo permitido"**
   (`src/main/java/com/rafan/skyevents/island/WorldIslandChecker.java`). Sin
   BentoBox instalado, *cualquier* jugador presente en uno de los
   `fallback-worlds` puntúa, aunque esté sobre la isla/base de otro jugador. El
   nombre de la clase sugiere una comprobación de propiedad que en este modo no
   existe; merece la pena dejarlo claro a quien administre el servidor sin
   BentoBox.
3. **Sanitización correcta de nombres de jugador y comandos de recompensa**
   (`RewardManager.giveRewards`, `EventManager.java`). Los `%player%` que se
   inyectan en los comandos de consola vienen siempre de `Bukkit.getOfflinePlayer`
   (nombre real de Mojang, charset restringido `[A-Za-z0-9_]`), nunca de texto
   libre del jugador (chat, carteles, nombres de ítem), así que no hay inyección
   de comandos por esta vía. **Regla a mantener**: si en el futuro se añade
   cualquier placeholder que pueda contener texto libre del jugador (nombre de
   ítem renombrado en yunque, lore, texto de cartel), no debe pasarse nunca a
   `Bukkit.dispatchCommand` sin filtrar.
4. **Regex de rareza de pesca configurable (`display-name-regex` /
   `lore-regex` en `RarityResolver`) — actualmente sin uso** porque
   `points.fishing.rarities` no trae ninguna entrada con esas claves en el
   `config.yml` por defecto. El regex lo escribe un admin (no un jugador), así
   que hoy no es explotable, pero si se activa: (a) verificar que el
   nombre/lore del objeto pescado no pueda ser influido por el jugador (p. ej.
   si viene de un plugin de pesca que permite personalizar drops), porque si no
   un jugador podría fingir un pez "legendario" con solo renombrar un ítem; y
   (b) evitar regex con posible backtracking catastrófico (ReDoS), ya que se
   evalúa en cada captura.
5. **`BentoBoxIslandChecker` falla cerrado (fail-closed), correcto.** Cualquier
   fallo de reflexión (cambio de API de BentoBox, método inesperado) se captura
   y devuelve `false` (no puntúa) en vez de asumir que sí está en su isla — es
   el comportamiento seguro. Si se toca este fichero, mantener ese criterio:
   ante la duda, no dar puntos.
6. **Permisos por defecto razonables** (`plugin.yml`): `skyevents.use` es
   público (`default: true`, solo consulta el ranking) y `skyevents.admin`
   (start/stop/reload) requiere OP. No hay ningún comando administrativo
   accesible sin permiso.

En resumen: no hay vulnerabilidades de seguridad de la aplicación en el sentido
clásico, pero sí varios agujeros de **integridad del juego** (puntos "gratis" sin
esfuerzo real) que, al estar ligados a recompensas económicas, conviene tratar como
si lo fueran. El punto 1 (Cultivos) ya está corregido; el 2 (islas sin BentoBox) y
la limitación de mob-killing/pesca anotada dentro del punto 1 siguen abiertos.

## Integraciones pendientes (bloqueadas por plugins que aún no existen)

Hay dos integraciones dejadas a medio preparar porque dependen de otros plugins
del servidor que todavía no están hechos. El código y el config ya tienen el
hueco listo; falta escribir la lógica en cuanto ese plugin exista.

### Pecces (plugin de spawners)

Objetivo: diferenciar un kill de mob "de spawner" (Pecces) de uno salvaje, para
poder aplicarle un multiplicador aparte del +0.25 ya fijado a mano en
`config.yml` para Zombified Piglin, Magma Cube, Enderman y Blaze.

- **Descomentar** `points.integrations.pecces` en `src/main/resources/config.yml`
  (línea ~158) y ajustar `spawner-kill-multiplier`.
- **Añadir un getter** `getPeccesSpawnerMultiplier()` en
  `src/main/java/com/rafan/skyevents/config/EventConfig.java` que lea
  `points.integrations.pecces.spawner-kill-multiplier`.
- **Implementar la detección** en
  `src/main/java/com/rafan/skyevents/listeners/MobKillListener.java` (línea 37,
  ya hay un TODO con el código de ejemplo): cuando Pecces exponga una forma de
  marcar el mob como spawneado por él (metadata en el `CreatureSpawnEvent` con
  `SpawnReason.SPAWNER`, o la API que exponga Pecces), leer esa marca en
  `onEntityDeath` y multiplicar `points` por el valor del getter de arriba.

### `/aventura`

Objetivo: excluir del evento (o aplicar un multiplicador propio a) los kills
que un jugador hace dentro de una instancia de `/aventura`.

- **Descomentar** `points.integrations.aventura` en
  `src/main/resources/config.yml` (línea ~165) y ajustar `world-name` /
  `points-multiplier`.
- **Añadir getters** `getAventuraWorldName()` y `getAventuraPointsMultiplier()`
  en `EventConfig.java`, leyendo `points.integrations.aventura.*`.
- **Implementar la comprobación** en `MobKillListener.java` (línea 50, TODO con
  ejemplo): comparar `killer.getWorld().getName()` (o el permiso que dé el
  plugin de `/aventura`, si en vez de mundo aparte usa una instancia sin mundo
  propio) contra `getAventuraWorldName()`, y según eso excluir el kill o
  multiplicar `points`.

Mientras estos plugins no existan, `points.integrations` debe seguir comentado
y no hace falta tocar nada más.

## Estructura del código

```
com.rafan.skyevents
├── SkyEventsPlugin          Bootstrap: registra listeners, comando y arranca la auto-programación
├── commands/                /skyevent y su tab-completado
├── config/EventConfig       Lectura tipada de config.yml
├── events/                  EventManager (ciclo de vida), EventSession (puntuación en curso), EventType
├── island/                  IslandChecker, BentoBoxIslandChecker, WorldIslandChecker
├── listeners/                FarmingListener, FishingListener, MobKillListener, PlayerConnectionListener
├── rewards/RewardManager     Ejecuta los comandos de recompensa al terminar el evento
├── scoring/                 RarityResolver / RarityTier (pesca)
└── util/MessageUtil          Formateo de mensajes con placeholders y colores
```

## Build

```
mvn package
```

Genera `target/skyevents-1.0.0.jar`. Colócalo en la carpeta `plugins/` de un
servidor Paper 1.21.x (con BentoBox si quieres detección real de islas) y
arranca el servidor.

Si no tienes `mvn` en el PATH, cualquier Maven sirve, incluido el que trae
empaquetado un IDE — por ejemplo IntelliJ lo tiene en
`plugins/maven/lib/maven3/bin/mvn` dentro de su carpeta de instalación.

## Guía para quien se sume al proyecto

### Requisitos

- JDK 21 (el `pom.xml` fija `maven.compiler.release` a 21).
- Maven (standalone o el que traiga tu IDE).
- Un IDE con soporte de Maven va bien para el autocompletado de la API de
  Paper (IntelliJ, VS Code + Extension Pack for Java...), pero no es
  obligatorio: con `mvn package` en línea de comandos basta.

### Levantar un servidor de pruebas local

Este repositorio **no incluye ningún servidor** (se descartó a propósito
para no versionar mundos/logs/librerías). Para probar un cambio en vivo:

1. Crea una carpeta aparte, fuera del repo (por ejemplo `../sky-test-server`).
2. Descarga un `paper.jar` de la versión que marca el `pom.xml`
   (`1.21.4`, o superior si migras la dependencia) desde
   [papermc.io/downloads](https://papermc.io/downloads) y colócalo en esa carpeta.
3. Arráncalo una vez (`java -jar paper.jar --nogui`) para que genere `eula.txt`,
   `server.properties`, etc.; pon `eula=true` en `eula.txt`.
4. (Opcional pero recomendado) Descarga **BentoBox** y su addon de Skyblock
   en `plugins/` para poder probar la detección real de islas; si no, el
   plugin usará automáticamente el modo de respaldo por mundo
   (`WorldIslandChecker`, ver más abajo por qué eso es menos fiable).
5. Tras cada `mvn package`, copia `target/skyevents-1.0.0.jar` a la carpeta
   `plugins/` del servidor de pruebas y reinícialo (o usa un plugin de
   reload de jars si prefieres iterar más rápido).
6. Revisa `logs/latest.log` al arrancar: la línea
   `SkyEvents habilitado. Deteccion de islas: ...` confirma si enlazó con
   BentoBox o cayó al modo de respaldo.

Para forzar un evento sin esperar a la programación automática (útil en
pruebas): `/skyevent start farming` (o `fishing` / `mob_killing`), y
`/skyevent stop` para cortarlo y ver el reparto de recompensas.

No hay tests automatizados en el proyecto — todo se verifica manualmente en
un servidor así. Si tocas lógica de puntuación, prueba al menos: puntuar
correctamente, no puntuar fuera de la isla propia, y (si tocas Cultivos)
que un bloque **no plantado por ti** (generación natural o de otro jugador)
no puntúe.

### Convenciones del código

- **`EventConfig` es el único punto de acceso a `config.yml`.** Los
  listeners y managers no llaman a `plugin.getConfig()` directamente; se
  añade un getter tipado en `EventConfig` y se lee ahí. Así `/skyevent
  reload` (que llama a `EventConfig.reload()`) refresca todo de una vez y
  los valores por defecto quedan en un solo sitio.
- **Los listeners son finos**: comprueban las condiciones específicas del
  evento de Bukkit (material, si está crecido, etc.) y delegan la decisión
  de puntuar a `EventManager.awardPoints(...)`, que es quien centraliza la
  comprobación de isla, tipo de evento activo y el mensaje de feedback.
  No dupliques esas comprobaciones dentro de un listener nuevo.
- **Todo lo que ve el jugador vive en `messages.*` de `config.yml`**, nunca
  como texto literal en Java — pasa por `MessageUtil.build`/`buildRaw` con
  placeholders `%algo%`. Si añades un mensaje nuevo, añade también su clave
  y valor por defecto en `config.yml`.
- **Los comentarios de `config.yml` están en castellano y explican el
  *porqué*** de cada número (dificultad, riesgo de abuso, etc.), no solo
  qué hace la clave. Mantén ese estilo si añades opciones nuevas: a quien
  administre el servidor sin leer el código le tiene que quedar claro qué
  toca ajustar y por qué.
- **BentoBox se integra por reflexión a propósito** (`BentoBoxIslandChecker`)
  para no fijar una versión suya en el `pom.xml`. Si tocas ese fichero,
  mantén el criterio fail-closed: ante cualquier fallo de reflexión, no dar
  puntos en vez de asumir que el jugador está en su isla.
- Antes de dar por cerrado un cambio de comportamiento visible (config
  nueva, mensaje nuevo, comando nuevo), actualiza este README en la sección
  que corresponda — se ha quedado desactualizado alguna vez y cuesta más
  arreglarlo después que al momento.
