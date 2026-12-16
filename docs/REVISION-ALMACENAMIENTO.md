# Revisión de almacenamiento y reportes

## Qué cambió

- **Solo SQLite.** FStaffCore guarda sus datos en `plugins/FStaffCore/fstaffcore.db`. Esta revisión no añade un controlador, una conexión ni un modo de almacenamiento MySQL.
- **Reportes por chat.** `/fs reportes chat` distingue una consulta fallida de una lista vacía. `/fs reportes resolver <id>` distingue entre una decisión guardada, un caso que ya no está pendiente o no existe, y un error al guardar. Los identificadores no numéricos, cero y negativos muestran la ayuda del comando.
- **Lecturas y decisiones.** Las consultas de historial, bandeja, resumen y comprobantes, y el guardado de decisiones, usan una ruta común de manejo de errores. Las operaciones siguen en el trabajador de almacenamiento y sus resultados vuelven al hilo principal. La consulta corta de pendientes se movió a `ReportRepository`, sin usar la paginación de la interfaz. Las consultas de activación de premios se centralizaron en `EasterEggRepository` sin cambiar el criterio de activación.

## Diagnóstico de SQLite

`/fs diagnostics` (o `/fs diag`) conserva el diagnóstico existente y añade el resultado de una consulta SQLite de solo lectura (`SELECT 1`). Requiere `fstaffmode.use` y `fstaffmode.diagnostics`. La consulta se ejecuta en el trabajador de SQLite y el resultado se envía al chat cuando termina. El tiempo, en milisegundos enteros, mide la ejecución de la consulta; no incluye la espera en la cola ni el envío al chat. Si falla, el aviso no muestra rutas ni datos de jugadores. Una respuesta correcta no equivale a una comprobación completa de integridad de la base.

## IP y datos existentes

- En una base nueva ya no se crean automáticamente la tabla sin uso `player_ips` ni su índice `idx_ips_address`. Si ya existen en una base anterior, no se eliminan ni se vacían. Tampoco se borra el historial de reportes, sanciones o acciones.
- Los bloqueos reales por IP y la limitación de premios de los *easter eggs* por cuenta o IP siguen siendo mecanismos independientes de `player_ips`. Esta revisión no cambia su comportamiento ni implementa una política general de retención, anonimización o purga de direcciones IP.

## Editor de configuración

- Combina palabras del nombre, la ruta y la categoría en una búsqueda. No hace falta escribirlas en el mismo orden. En los resultados globales, seleccionar un ajuste abre su ficha sin modificarlo.
- En la vista global de ajustes modificados, el reloj filtra por momento de aplicación: inmediato, próxima entrega de kit o siguiente reinicio. Consultar, filtrar y abrir la ficha no escribe en disco.
- La ficha muestra dos tarjetas comparables: valor actual y predeterminado del plugin. Las listas muestran el número de elementos y la tarjeta omite el contenido de texto libre. El control existente para proponer el restablecimiento de un solo ajuste sigue pasando por su vista previa y confirmación.
- La ficha puede enviar al chat un enlace que copia solo la ruta YAML del ajuste, sin copiar el valor ni editar el archivo.
- Al validar un cambio, el menú muestra las incidencias agrupadas por categoría, sin mostrar valores de configuración. Distingue un error de validación de un ajuste guardado que entrará en vigor tras reiniciar.

## Alcance pendiente

La migración integral a `CompletableFuture` y el rediseño general de interfaces quedan fuera de esta revisión. La [matriz de compatibilidad](COMPATIBILIDAD.md) identifica el artefacto con el que se hicieron las pruebas históricas; no acredita esta revisión automáticamente.
