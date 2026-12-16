# FStaffCore 1.2.1 · Reportes privados y moderación más segura

## Reportes y seguimiento

- La bandeja del staff se actualiza sin perder la página, el orden ni los filtros. Si falla la actualización, mantiene los resultados anteriores a la vista y desactiva sus enlaces hasta recargar. También permite saltar de página, acotar por fecha y marcar casos durante la sesión.
- `/misreportes` y `/myreports` permiten abrir un comprobante privado, consultar un ID propio, filtrar por estado y ver un resumen. Los avisos de resolución o descarte enlazan al comprobante del autor. No muestran quién revisó el caso, motivos internos ni sanciones.
- «Reportes recibidos» en el historial abre la bandeja del jugador seleccionado, respetando los permisos. El historial también tiene filtros por periodo y búsqueda por ID dentro del expediente.

## Revisiones y sanciones

- Una congelación activa puede continuar al reconectarse **al mismo servidor y en la misma ejecución**, si `freeze.keep-on-reconnect` está activado y no se aplicó un baneo. Se reponen el aviso y el marcador privado; la revisión activa no sobrevive a un reinicio de Paper.
- Las pantallas predeterminadas distinguen expulsión, baneo temporal y baneo permanente. El baneo temporal muestra el motivo público, el vencimiento UTC y el tiempo restante. La pantalla es estática: la cifra se recalcula al intentar entrar de nuevo. No muestra IP, motivo interno ni quién aplicó la sanción. Las plantillas personalizadas siguen teniendo prioridad.

## Modo staff, preferencias y apariencia

- Antes de entregar el kit, el modo staff guarda una copia del inventario, la armadura y el modo de juego. Una copia pendiente puede restaurarse en la próxima conexión sin reactivar el modo staff después de reiniciar. La recuperación no reconstruye inventarios de instalaciones anteriores que no hubieran guardado una copia.
- `/fs preferencias` (`/fs prefs`) muestra y guarda el idioma personal y el modo de desconexión: heredar, revisión, manual o auto. Ninguna preferencia activa sanciones si el servidor las deshabilitó. El modo automático requiere habilitación global y permisos vigentes.
- Los avisos de chat tienen un formato bilingüe renovado. Los controles cosméticos del autor quedan separados de los ajustes operativos y pueden desactivarse. No conceden ventajas ni permisos.

## Configuración y almacenamiento

- `/fs config` permite buscar por varias palabras, comparar con los valores predeterminados y copiar la ruta YAML de un ajuste. `/fs diag compact` resume el estado de SQLite, incluida una consulta de solo lectura, sin exponer datos de jugadores.
- Se sigue usando SQLite. La actualización no elimina historiales ni tablas que ya existan. En una base nueva ya no se crea la tabla `player_ips`, que no se utilizaba; esto no modifica los baneos por IP ni establece una política de borrado general.

## Antes de actualizar

Detén el servidor y respalda el JAR anterior y la carpeta `plugins/FStaffCore/` completa, incluida `fstaffcore.db`. Instala **un solo JAR** de la nueva versión. Usa la versión de Java que requiere tu compilación de Paper. Prueba primero un caso de reporte y una sesión de staff en un entorno de ensayo. Consulta el alcance de pruebas del artefacto que descargues; la matriz de 1.2.0 es histórica y no certifica automáticamente 1.2.1, Folia ni Spigot puro.

## English summary

FStaffCore 1.2.1 improves the report inbox and private receipts, can resume an active freeze after reconnecting to the same running server, and adds clearer kick and ban screens. Temporary-ban screens show the UTC expiry and time remaining when they open, not a live countdown. Staff mode stores a recovery snapshot before handing out the kit. `/fs prefs` saves personal language and disconnect preferences without overriding server policy. Back up the existing JAR and plugin data before upgrading.

## Verificación de esta versión

El JAR universal pasó 292 pruebas sin fallos ni omisiones. La revisión visual en Paper 1.20.4 (build 499, Java 17) incluyó la bandeja y el historial, preferencias en ambos idiomas, el marcador de congelación al reconectar y la pantalla de baneo temporal. [Ver capturas](docs/1.2.1/README.md).
