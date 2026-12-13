# FStaffCore 1.1.0 · Reportes y moderación

## Para jugadores

- `/report` abre un selector de jugadores visibles. El formulario permite elegir una categoría o describir lo ocurrido en hasta 256 caracteres.
- La vista previa permite corregir el motivo. Una vez guardado, el jugador recibe un comprobante con el número del caso.
- Se conservan el comando directo y la espera configurable. Los envíos duplicados pendientes se bloquean incluso tras volver a conectarse.

## Para moderadores

- La bandeja muestra hasta 28 casos por página. Puedes buscar por nombre o ID, ordenar por antigüedad y consultar los casos cerrados.
- La ficha permite consultar el historial y una copia del inventario con los permisos correspondientes. Al volver se conserva la consulta de la bandeja.
- Resolver y descartar requieren una segunda acción en otra casilla. El sistema comprueba de nuevo los permisos y el estado del caso.
- El asistente de sanciones presenta los pasos, el vencimiento estimado en UTC y una revisión final. Las expulsiones y bloqueos nuevos utilizan el motivo público.
- El panel ofrece controles individuales de sonido y movimiento. El historial permite recorrer entradas consecutivas y el editor de rangos permite aislar permisos sensibles.

## Datos y actualización

La base actual conserva sus registros. Los valores de `player_reports.resolved` son 0 para pendiente, 1 para resuelto y 2 para descartado. Se añaden un índice por autor y una columna opcional `player_bans.runtime_reason` para mantener estable el motivo que reconoce el servidor al editar notas internas. Las sanciones previas siguen usando su texto original.

La actualización incorpora claves de idioma faltantes. Si personalizaste mensajes de la versión anterior, revisa las traducciones existentes de `dashboard.buttons.reports` y `reports.staff-alert` para adoptar los nuevos textos. Guarda una copia completa antes de actualizar y restaura la carpeta y el JAR previos juntos si necesitas revertir la migración.

## Verificación

Se probaron la persistencia SQLite, la resolución concurrente condicionada al estado pendiente, el acceso de personal en formación, los marcos animados, las traducciones y el recorrido entre menús en MockBukkit. La ejecución del controlador SQLite empaquetado se comprobó en macOS con el archivo universal. La variante Linux se verificó por compilación e inspección de su contenido.
