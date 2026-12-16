# Ajustes hechos tras revisar FStaffCore en la demo

- **Modo staff:** antes de entregar el kit se guarda una copia del inventario, la armadura y el modo de juego. Si el servidor se detiene, la sesión no se reactiva automáticamente y la siguiente conexión puede restaurar la copia. Con instalaciones anteriores que no tenían copia, se limpian solo herramientas marcadas por FStaffCore; no se reconstruyen datos inexistentes.
- **Historial:** el acceso «Reportes recibidos» abre la bandeja filtrada por la identidad exacta del jugador. Se mantienen los estados de la bandeja y la flecha devuelve a su historial. La vista respeta los permisos de reportes e historial.
- **Congelación:** marcador privado en español o inglés, con encabezado MiniMessage, tiempo transcurrido e instrucciones. Acepta plantillas anteriores en formato &. Al terminar la revisión devuelve el tablero anterior.
- **Sanciones:** rediseño de la pantalla de expulsión y baneo. Muestra motivo público y tipo de sanción, con la hora UTC de vencimiento solo cuando procede. No muestra IP, motivo interno ni autor. Si otro plugin emitió el bloqueo, se conserva el texto de ese plugin. Las plantillas personalizadas de expulsión o baneo conservan prioridad.

La copia se verifica sin reiniciar la demo en la que se encuentra el usuario.

## Revisión y tiempo restante
- Una desconexión ya no cierra por defecto una revisión del mismo servidor.
  Al regresar se reponen el aviso, el marcador y las instrucciones, y se
  avisa en privado a quien inició la revisión si está conectado. El ajuste
  `freeze.keep-on-reconnect` puede desactivarse. No aplica un baneo nuevo ni
  cambia los permisos existentes. El estado no se conserva tras reiniciar Paper.
- La pantalla de baneo temporal muestra fecha UTC y tiempo restante calculado
  al abrirla. La pantalla del cliente es estática: el valor se recalcula en
  cada nuevo intento de entrar. El baneo permanente no muestra un contador.
