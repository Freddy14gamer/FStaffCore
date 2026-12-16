# FStaffCore 1.2.0 · Compatibilidad con Paper

Validación local del JAR universal publicado de FStaffCore 1.2.0 en macOS arm64, el 14 de diciembre de 2026. Se usó el mismo JAR en cada compilación de Paper y un mundo independiente por prueba. Estos resultados se refieren al JAR identificado al final por su SHA-256; no se trasladan automáticamente a compilaciones posteriores.

## Requisitos declarados frente a pruebas

- El [proyecto Maven](../pom.xml) genera bytecode para Java 17 y compila contra Paper API `1.20.4-R0.1-SNAPSHOT`.
- El [descriptor del plugin](../src/main/resources/plugin.yml) declara `api-version: '1.19'`. Es metadato de carga de Paper, no prueba de compatibilidad con toda la serie 1.19 ni con otros servidores.
- La columna «Java utilizada» describe cada ensayo. Para instalar el plugin, usa la [versión de Java que requiere tu compilación de Paper](https://docs.papermc.io/paper/getting-started/#requirements).

## Combinaciones probadas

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

Las versiones y compilaciones no listadas quedan sin verificar. La matriz no cubre Folia, Spigot puro, combinaciones con otros plugins ni cargas de producción. Los clientes de ensayo usaron cuentas ficticias y acceso local. Se compararon las clases propias y los recursos YAML de la variante reducida para Linux x86_64 con los del JAR universal; no se ejecutó esa variante en Linux.

## Pruebas automatizadas

En la validación de este JAR publicado, Maven con Java 17 ejecutó 208 pruebas sin fallos, errores ni omisiones. Incluyeron aislamiento por autor, estados, límite de comprobantes, permisos, alias de partículas y carga del JAR.

- [Compilaciones oficiales de Paper](https://fill.papermc.io/v3/projects/paper)
- [Recomendaciones de Java de Paper](https://docs.papermc.io/paper/getting-started/)

## English summary

FStaffCore 1.2.0 targets Java 17 bytecode, compiles against Paper API 1.20.4 and declares `api-version: '1.19'`. These are build and loading details, not a tested range. Run your server with the Java version required by your Paper build.

The table records the exact Paper builds tested with the published universal JAR on macOS arm64. **Flujo completo** means the main moderation flow passed in a local test; **Arranque** means startup only. Paper 26.4 build 67 was experimental and was only checked for startup. (*) marks a test-client protocol warning that did not stop the moderation checks. Unlisted versions, Folia, stock Spigot and combinations with other plugins were not verified. The slim Linux x86_64 JAR was compared with the universal JAR but was not run on Linux.

## SHA-256 del JAR universal / Universal JAR SHA-256

`32ae0e6057d8a8304b85a550023d82291110b60a9f3cce08dfd63e4666398e92`
