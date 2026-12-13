# Validación de FStaffCore 1.1.1

**Paper 1.20.4, compilación 499** · Java 17.0.12 · macOS arm64 · SQLite · 13 de diciembre de 2026

El servidor de ensayo escuchó en la interfaz local con lista de acceso, cuentas de prueba y métricas desactivadas. Se probó primero el JAR universal 1.1.0 publicado y después se instaló la actualización sobre la misma carpeta para comprobar la migración de datos e idiomas.

| Verificación | Resultado observado |
| --- | --- |
| Maven, JUnit, MockBukkit y SQLite | 202 pruebas en la ejecución final, sin fallos, errores ni omisiones. Incluye dos comprobaciones que cargan el JAR universal empaquetado. |
| Clientes de protocolo en Paper | 53 comprobaciones superadas. Incluyen la apertura de las 13 secciones de configuración, los dos idiomas y las preferencias por sesión. |
| Panel durante un ciclo | Los pulsos alcanzaron las 19 casillas decorativas. Los botones conservaron sus posiciones y materiales. |
| Inventario de solo lectura | Tras intentar retirar objetos y actualizar la copia, el jugador mantuvo sus tres manzanas. El moderador no recibió ninguna. |
| Modo construcción | Tras salir y volver a entrar en modo staff, el control volvió a OFF. |
| Reportes | Se envió un motivo por chat, se recibió el comprobante y se bloqueó un duplicado. El caso pendiente se conservó al reiniciar. |
| Concurrencia | Dos clientes intentaron resolver y descartar el mismo caso en paralelo. Solo se guardó la resolución de QAStaff. QAReview recibió el aviso de que el caso ya no estaba pendiente. |
| SQLite | La consulta de integridad rápida devolvió `ok`. |
| Interfaz gráfica | 44 capturas distintas de 2340 × 1520 píxeles del cliente Java conectado. |
| Cierre | Paper guardó el mundo y cerró el servidor de prueba. |

## Cómo se comprobó

El cliente gráfico utilizó los archivos de Minecraft Java 1.20.4 instalados localmente en un directorio de prueba separado. El equipo de prueba empleó Mineflayer para conectarse y realizar acciones mediante el protocolo del juego. Los cambios de casilla, los mensajes y los paquetes de sonido permitieron comprobar el comportamiento independientemente de las imágenes.

Para tomar capturas se cargó una utilidad temporal que solicitaba las vistas en Paper y se usó el renderizador del cliente para mostrar las ayudas. La comprobación final de cierre simultáneo, diagnóstico, actividad del staff y teletransporte aleatorio se repitió con FStaffCore como único plugin. Las herramientas del ensayo se mantuvieron fuera del JAR distribuido.

## Alcance

Se utilizó el proveedor de rangos integrado. Quedan sin comprobar las integraciones opcionales LuckPerms, PlaceholderAPI y WorldEdit, el inicio de la variante reducida en Linux y el rendimiento con muchos usuarios. La verificación utilizó identidades locales de ensayo. El cliente gráfico mostró un aviso de autenticación de servicios externos al arrancar sin una sesión de cuenta, y se conectó al servidor local. En el registro de Paper no hubo excepciones de FStaffCore.

La prueba recorre los flujos principales de las interfaces. Se evitaron operaciones irreversibles, como confirmar un bloqueo permanente de IP o eliminar un rango de producción.
