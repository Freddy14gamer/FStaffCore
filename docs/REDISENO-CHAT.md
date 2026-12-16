# FStaffCore · Rediseño del chat

En español e inglés. MiniMessage ya formaba parte del plugin; no hace falta
instalar ninguna dependencia adicional.

- Los avisos breves distinguen información, confirmaciones, advertencias y
  errores con un encabezado degradado. Las filas de listados son más discretas
  y el diagnóstico compacto conserva una sola línea.
- Reportes, moderación, actividad, configuración y turnos usan encabezados
  según su función. Los avisos clicables conservan el comando y su destinatario.
- Se localizaron textos de uso, rangos, actividad y vigilancia que antes
  estaban escritos directamente en Java. Los mensajes del chat privado siguen
  siendo privados y se muestran como texto literal.
- El formato es solo para el chat. Se respetan los textos personalizados ya
  guardados, los menús, la pantalla de expulsión y el formato de los mensajes
  normales de jugadores.
- La opción cosmética del autor salió de la búsqueda general. Quien administre
  el servidor puede abrir Configuración → Detalles de Freddyold → Detalles avanzados
  del autor, buscar el nombre completo de una clave, o editar
  `easter-egg.freddyold-enabled: false` en `config.yml`. No se agregaron poderes,
  permisos ni efectos de juego a la firma personal.
- Esta copia no sustituye por sí sola el JAR anterior ni reinicia la demo.
