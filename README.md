# FStaffCore 1.2.1

**Moderación para servidores Paper** · Compilado para Java 17 · SQLite · Español e inglés

FStaffCore conecta el reporte de un jugador con el trabajo del moderador. El jugador recibe un número de caso cuando SQLite confirma el registro. El equipo puede consultar el historial y el inventario desde la ficha, volver a la bandeja y dejar constancia de quién atendió el reporte. Cerrar un caso y sancionar son acciones independientes.

[Descargas](https://github.com/Freddy14gamer/FStaffCore/releases) · [Cambios de la versión](CAMBIOS-1.2.1.md) · [Configuración](src/main/resources/config.yml) · [Comandos y permisos](src/main/resources/plugin.yml)

## Seguimiento de casos

| Acceso | Función |
| --- | --- |
| `/misreportes` o `/myreports` | Consulta tus reportes recientes. Haz clic en uno o escribe su ID (`/misreportes #12`). También puedes usar `/misreportes pagina 2`, `/misreportes estado pendiente` o `/misreportes resumen`. |
| `/fs reportes resumen` o `/fs reports stats` | Muestra los totales globales por estado y la espera del caso pendiente más antiguo. El reloj inferior de la bandeja da acceso al mismo resumen. |
| Aviso privado | Al cerrar un caso solo se avisa al autor conectado; puede abrir su comprobante haciendo clic en el aviso. Si está desconectado, puede consultar el resultado al volver. |
| Inicio de turno | Al activar el modo staff con `/fs` aparece un aviso pulsable si hay casos pendientes. |
| `/fs ayuda` o `/fs help` | Muestra los accesos principales según los permisos actuales y el modo de formación. |

El seguimiento personal usa el UUID del autor y muestra solo número, jugador reportado y estado. No expone el nombre del moderador, los motivos internos ni las sanciones del jugador.

[Versiones de Paper y alcance de las pruebas](docs/COMPATIBILIDAD.md) · [Compatibility in English](docs/COMPATIBILIDAD.md#english-summary)

## FStaffCore 1.2.1 en imágenes

[Ver capturas de la bandeja, el historial, las preferencias y las sanciones](docs/1.2.1/README.md).

## Archivo: FStaffCore 1.2.0 en imágenes

[**Ver las 18 capturas**](docs/1.2.0/README.md) · [English screenshots](docs/1.2.0/README.md#case-2)

| Consulta personal | Aviso privado y comprobante |
| --- | --- |
| [![Consulta personal](docs/1.2.0/personal.jpg)](docs/1.2.0/personal.jpg) | [![Aviso privado y comprobante](docs/1.2.0/resuelto.jpg)](docs/1.2.0/resuelto.jpg) |

| Inicio del turno | Nuevo reloj de la bandeja |
| --- | --- |
| [![Inicio del turno](docs/1.2.0/recordatorio.jpg)](docs/1.2.0/recordatorio.jpg) | [![Nuevo reloj de la bandeja](docs/1.2.0/reloj.png)](docs/1.2.0/reloj.png) |

| La espera más larga | Ayuda por permisos |
| --- | --- |
| [![La espera más larga](docs/1.2.0/estadisticas.jpg)](docs/1.2.0/estadisticas.jpg) | [![Ayuda por permisos](docs/1.2.0/ayudar.jpg)](docs/1.2.0/ayudar.jpg) |

[Archivo de la versión 1.1.1 con 44 capturas](docs/REVIEW.md)

## Instalación y actualización

1. Detén el servidor. Si utilizas una versión anterior, guarda una copia del JAR y de toda la carpeta `plugins/FStaffCore/`, incluida `fstaffcore.db`.
2. Coloca **un solo JAR** en `plugins/`. Retira el de la versión anterior y conserva la carpeta de datos.
3. Inicia el servidor con la [versión de Java que requiere tu compilación de Paper](https://docs.papermc.io/paper/getting-started/#requirements), no necesariamente Java 17. Comprueba el inicio de FStaffCore en la consola y abre `/fs panel` con una cuenta autorizada.
4. En un servidor de pruebas, envía un reporte, revisa la bandeja y reinicia para comprobar la persistencia antes de actualizar producción.

| Archivo | Servidor de destino |
| --- | --- |
| `FStaffCore-1.2.1-universal.jar` | macOS Intel o Apple Silicon, Windows y Linux. Recomendado si tienes dudas. |

El paquete incluye el controlador SQLite y bStats. Puedes desactivar las métricas con `metrics.enabled: false` antes del arranque. LuckPerms y PlaceholderAPI son opcionales. Esta versión se compila contra la API de Paper 1.20.4 y declara `api-version: 1.19`. La comprobación visual de 1.2.1 se hizo en Paper 1.20.4 con Java 17. La [matriz de otras combinaciones](docs/COMPATIBILIDAD.md) es histórica. Folia y Spigot puro no se probaron.

## Flujo de moderación

| Comando | Función |
| --- | --- |
| `/report` | Elige un jugador visible, una de seis categorías o un motivo escrito. Revisa el contenido antes de enviar. |
| `/report Alex` | Abre el formulario para un jugador conectado. |
| `/report Alex Mensajes repetidos` | Registra directamente el motivo. |
| `/fs` y `/fs panel` | Activa o desactiva el modo staff y abre el panel, respectivamente. |
| `/fs reportes` o `/fs reports` | Busca por autor, jugador o ID. Actualiza sin perder la página, el orden ni los filtros. Si falla la actualización, las filas anteriores quedan visibles, pero no pueden abrirse hasta volver a cargar. |
| `/fs reportes chat` | Muestra los diez pendientes más recientes en el chat. |
| `/fs historial Alex` | Abre el expediente con filtros y navegación entre entradas. |
| `/fs sanciones Alex` | Revisa tipo, duración, motivos, anuncio y confirmación. |
| `/fs config` y `/fs rangos` | Consulta [configuración y resultados de validación](docs/REVISION-ALMACENAMIENTO.md#editor-de-configuración) o revisa permisos sensibles de los rangos. |
| `/fs diagnostics` o `/fs diag` | Muestra el estado del sistema y comprueba si SQLite responde a una consulta de solo lectura, sin bloquear el hilo principal del servidor. |
| `/fs preferencias` o `/fs prefs` | Guarda tu idioma y tu preferencia para las desconexiones durante una revisión, dentro de los permisos del servidor. |

Cada autor puede tener hasta cinco reportes pendientes y uno por jugador. La espera predeterminada entre envíos aceptados es de 60 segundos. Si dos moderadores intentan cerrar el mismo reporte, solo se guarda la primera decisión. La ruta directa `/fs reportes resolver 42` cierra el caso indicado sin pasar por la confirmación visual.

## Permisos y privacidad

- El formulario `/report` es público. El selector omite jugadores ocultos y datos internos como el mundo y la latencia.
- `fstaffmode.use` permite abrir el panel y consultar la bandeja. El permiso `fstaffmode.trainee` restringe las decisiones de moderación.
- La inspección de inventario requiere `fstaffmode.invsee`. El historial requiere `fstaffmode.logs` y su gestión exige permisos adicionales, entre ellos `fstaffmode.history.manage`.
- `fstaffmode.sanciones`, `fstaffmode.config` y `fstaffmode.ranks` controlan las herramientas correspondientes. Asigna cada permiso solo al personal que lo necesite.
- Los nuevos bloqueos y expulsiones muestran el motivo público. Los bloqueos anteriores mantienen el texto ya registrado en el servidor. Protege los permisos de historial, las copias de seguridad y el acceso a SQLite.

## Panel y accesibilidad

El panel muestra la latencia, los jugadores visibles y las acciones disponibles. Cada moderador puede desactivar los sonidos o el movimiento durante su sesión. Una tarea compartida anima únicamente los elementos decorativos y se detiene al cerrar el último menú animado.

```yaml
gui:
  theme:
    animate-borders: true
    motion-interval-ticks: 6
    pulse-material: LIGHT_BLUE_STAINED_GLASS_PANE
    click-sounds: true
```

Edita las claves existentes en `config.yml`. El intervalo admite de 5 a 40 ticks. A 20 ticks por segundo, el valor predeterminado equivale a 0,3 segundos. Usa `/fs reload` después de cambiar el tema.

## Compilar y probar

Con JDK 17 y Maven 3.9, ejecuta desde la raíz del proyecto en macOS o Linux lo siguiente.

```sh
mvn -B -ntp -P universal clean package
mvn -B -ntp -P universal -Dfstaffcore.artifact="$PWD/target/FStaffCore-1.2.1-universal.jar" test
```

El primer comando genera el JAR en `target/`. El segundo activa también las dos pruebas que necesitan el archivo empaquetado. Para la variante reducida se utiliza `mvn -B -ntp clean package`. Guarda antes el JAR universal fuera de `target/`.

El JAR universal publicado de la versión 1.2.0 superó 208 pruebas, incluida la consulta privada de reportes. La [matriz de compatibilidad](docs/COMPATIBILIDAD.md) registra la validación de ese artefacto, no la de compilaciones posteriores.

La versión 1.1.1 superó **202 pruebas automatizadas** y **53 comprobaciones en un servidor local de Paper 1.20.4**. La prueba final con dos moderadores confirmó que SQLite solo admite una decisión por caso. Consulta los [resultados y límites de la prueba](docs/PRUEBAS.md).

## Código

- [Interfaz](src/main/java/com/freddyold/fstaffcore/gui) contiene las vistas, los eventos de inventario y los efectos de menú.
- [Reportes](src/main/java/com/freddyold/fstaffcore/reports) valida envíos, visibilidad, tiempos de espera y notificaciones.
- [Persistencia](src/main/java/com/freddyold/fstaffcore/storage) ejecuta consultas preparadas en un trabajador dedicado. Los repositorios encapsulan la paginación y los cambios de estado. Consulta la [revisión de almacenamiento y reportes](docs/REVISION-ALMACENAMIENTO.md) para ver el alcance y lo pendiente.
- [Pruebas](src/test/java/com/freddyold/fstaffcore) cubren las reglas de autorización, migración, navegación y empaquetado.

**Autor** · Freddyold · [Ficha de FStaffCore en SpigotMC](https://www.spigotmc.org/resources/fstaffcore.138986/)

El flujo de reportes tomó como referencia funcional [AdvancedStaff de NikV2](https://github.com/NikV2/AdvancedStaff). La implementación utiliza los menús, servicios y almacenamiento de FStaffCore. El proyecto de referencia y su JAR se mantienen separados.
