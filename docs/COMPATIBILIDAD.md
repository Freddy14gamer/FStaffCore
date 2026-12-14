# FStaffCore 1.2.0 · Compatibilidad con Paper

Validación local en macOS arm64, 14 de diciembre de 2026. El número de compilación identifica el servidor de Paper. Se utilizó el mismo JAR universal en cada versión y un mundo independiente para cada prueba.

| Minecraft | Paper | Java utilizada | Verificación |
| --- | ---: | ---: | --- |
| 1.19.4 | 550 | 17 | Flujo completo |
| 1.20.1 | 196 | 17 | Flujo completo |
| 1.20.4 | 499 | 17 | Flujo completo |
| 1.20.6 | 151 | 21 | Flujo completo (*) |
| 1.21.1 | 133 | 21 | Flujo completo (*) |
| 1.21.4 | 232 | 21 | Flujo completo |
| 1.21.8 | 60 | 21 | Flujo completo |
| 1.21.11 | 133 | 21 | Flujo completo |
| 26.1.2 | 74 | 25 | Flujo completo |
| 26.4 | 67 | 25 | Arranque · experimental |

## Cómo interpretar la tabla

**Flujo completo** indica que dos clientes de prueba entraron al servidor local y se comprobó el recorrido de moderación. Se abrió el panel, se recibieron cambios de casilla de la animación y se navegaron las vistas de configuración y rangos. Se envió un reporte, se consultó el comprobante, se entró en modo staff, se pidió el resumen, se cerró el caso y se comprobó la notificación al autor, el estado resuelto y la ayuda. La base SQLite conservó el cierre y pasó la comprobación de integridad.

**Arranque** indica que Paper cargó el plugin, inicializó SQLite y llegó al estado operativo. Por sí solo no acredita la interacción dentro del juego.

(*) Mineflayer avisó de una lectura parcial de datos del protocolo al conectarse. Las comprobaciones de moderación terminaron y Paper no registró errores del plugin en esos recorridos.

La tabla no certifica versiones intermedias, servidores con otros plugins, Folia ni Spigot puro. Las pruebas de clientes se hicieron con cuentas ficticias y acceso limitado al equipo local. Para tu servidor personal se dejó activa la autenticación de Minecraft. La variante Linux x86_64 se comparó con la universal en clases y recursos, sin ejecutarla en Linux.

## Pruebas automatizadas

208 pruebas pasaron sin errores ni omisiones en la ejecución final con Maven y Java 17. Se incluyen casos de aislamiento por autor, estados, límite de comprobantes, permisos, alias de partículas y carga del JAR.

- [Compilaciones oficiales de Paper](https://fill.papermc.io/v3/projects/paper)
- [Recomendaciones de Java de Paper](https://docs.papermc.io/paper/getting-started/)

SHA-256 del JAR universal

`32ae0e6057d8a8304b85a550023d82291110b60a9f3cce08dfd63e4666398e92`
