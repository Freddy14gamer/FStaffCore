# FStaffCore 1.2.0 · 30 funciones nuevas

Estas funciones se desarrollaron en una copia separada. La reparación anterior de almacenamiento, el manejo de errores de consulta y el cambio de privacidad de `player_ips` no cuentan en la lista.

## 1. Bandeja del moderador
1. Refresco sin ocultar los reportes actuales. Las filas quedan bloqueadas mientras la vista está desactualizada.
2. Restablecer filtros, orden y página en un paso.
3. Ir directamente a una página válida.
4. Acotar la lista a las últimas 24 horas o 7 días.
5. Guardar hasta 50 reportes en una lista personal de sesión. Se limpia al desconectar y no escribe en la base.

## 2. Comprobantes privados del jugador
6. Abrir comprobantes haciendo clic en el chat.
7. Filtrar los casos propios por estado: pendiente, resuelto o descartado.
8. Navegar entre páginas de diez resultados.
9. Ver el número de casos propios de cada estado.
10. Consultar el detalle con fecha UTC, antigüedad y significado del estado. No se revela quién atendió el reporte ni su motivo privado.

Comandos: `/misreportes`, `/misreportes pagina 2`, `/misreportes estado pendiente`, `/misreportes resumen`, `/misreportes #12`. El alias `/myreports` también se conserva.

## 3. Diagnóstico
11. Comprobar que SQLite responde con una consulta real de solo lectura.
12. Ver el tiempo de actividad de la JVM del servidor.
13. Ver el tiempo de actividad del plugin por separado.
14. Ver cuántas operaciones esperan en la cola de base de datos, sin mostrar su contenido.
15. Obtener una salida de diagnóstico de una línea, sin rutas, credenciales ni identificadores privados.

Comandos: `/fs diag` y `/fs diag compact`.

## 4. Configuración
16. Buscar por varias palabras en las claves, etiquetas y categorías.
17. Filtrar ajustes modificados por cuándo se aplican.
18. Comparar el valor actual con el incluido por defecto, sin mostrar texto libre; las listas muestran sus tamaños.
19. Copiar la ruta exacta de una clave YAML al portapapeles.
20. Ver los resultados de validación y los avisos de reinicio agrupados por categoría.

La búsqueda y el filtro se abren en modo de revisión. Editar requiere usar el control explícito del ajuste.

## 5. Historial de moderación
21. Filtro de periodo: todas las fechas, 24 horas, 7 días o 30 días.
22. Vista centrada en bans y mutes vigentes según el historial; ejecutar acciones sigue requiriendo la comprobación habitual del estado real.
23. Cambiar entre orden reciente y antiguo, con desempate estable.
24. Ver el recuento por categoría dentro del periodo elegido.
25. Saltar a una entrada por su ID visible dentro del expediente del mismo jugador.

## 6. Herramientas de turno
26. `/fshift status`: ver el estado y duración del turno propio.
27. `/fshift break 15`: activar un recordatorio privado de descanso de 5 a 120 minutos, desactivado por defecto.
28. `/fshift snooze`: posponer cinco minutos un recordatorio ya mostrado.
29. `/fshift check`: revisar o marcar una lista personal de tareas durante el turno.
30. `/fshift end`: previsualizar el cierre, sin finalizar el turno ni modificar sanciones.

Los datos personales del turno viven solo durante la sesión. No se guardan ni se comparten.

## Mi recomendación

Empezaría por la bandeja y los comprobantes: un moderador puede organizar casos sin perder su lugar, y un jugador puede revisar qué pasó sin tener que preguntarle al staff. En segundo lugar pondría el diagnóstico: ahora puedes distinguir un plugin que arrancó bien de una base que ya no está respondiendo.
