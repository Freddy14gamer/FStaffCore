# FStaffCore 1.2.0 · Seguimiento de reportes y compatibilidad

## Cinco funciones nuevas

1. Los jugadores pueden consultar sus diez reportes recientes con `/misreportes` o uno concreto con `/myreports 12`. La consulta filtra por UUID antes de devolver resultados.
2. La bandeja incluye un reloj de resumen. También puedes usar `/fs reportes resumen` para ver pendientes, resueltos, descartados y espera máxima.
3. El autor conectado recibe un aviso privado cuando se resuelve o descarta su caso. Se envía tras confirmar el cambio de estado en SQLite.
4. Al comenzar un turno se muestra el número de casos pendientes, con acceso directo a la bandeja. Si no hay casos, se omite el aviso.
5. Usa `/fs ayuda` para ver las acciones principales que permite tu rol. Hay textos en español e inglés.

## Actualización

El mismo JAR universal adapta los nombres de 16 pares de partículas y consulta los sonidos disponibles en tiempo de ejecución. Se conservan los archivos de idioma y se agregan las nuevas claves. No hay cambios de esquema en la base de datos respecto de 1.1.1.

Detén el servidor y guarda una copia del JAR, la carpeta plugins/FStaffCore y el mundo. Sustituye el JAR anterior por una sola variante de 1.2.0. Reinicia el servidor y ejecuta `/fs diagnostics`. Si también cambias de versión de Minecraft, prueba primero sobre una copia del mundo y evita abrir un mundo actualizado en una versión anterior.

Consulta [la matriz de pruebas](docs/COMPATIBILIDAD.md) antes de elegir una versión del servidor.
