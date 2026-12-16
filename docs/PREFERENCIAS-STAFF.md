# Preferencias personales de staff

`/fs preferencias` abre el resumen privado de tus ajustes. También funcionan
`/fs prefs`, `/fs pref` y `/fs preferences`. El comando es para la persona
conectada con permiso `fstaffmode.use`: no consulta ni cambia los ajustes de otro
moderador ni edita `config.yml`.

## Comandos

| Qué quieres hacer | Español | Inglés |
| --- | --- | --- |
| Ver tu idioma y modo guardado | `/fs preferencias` | `/fs prefs` |
| Cambiar los mensajes al español | `/fs preferencias idioma es` | `/fs prefs lang es` |
| Cambiar los mensajes al inglés | `/fs preferencias idioma en` | `/fs prefs lang en` |
| Seguir la política global | `/fs preferencias desconexion heredar` | `/fs prefs disconnect inherit` |
| Mantener solo la revisión | `/fs preferencias desconexion revision` | `/fs prefs disconnect review` |
| Pedir confirmación privada | `/fs preferencias desconexion manual` | `/fs prefs disconnect manual` |
| Solicitar el modo automático, si está habilitado | `/fs preferencias desconexion auto` | `/fs prefs disconnect auto` |

`/fs idioma es` y `/fs lang en` siguen siendo válidos y usan las mismas
preferencias. Se puede elegir `es`, `en` u otro idioma ya cargado por FStaffCore.
Sin una elección personal se usa el idioma por defecto del servidor. El idioma
afecta a tu interfaz y avisos; no cambia los del jugador revisado ni los de
otros moderadores.

Se guardan únicamente dos campos opcionales, el idioma y el modo de desconexión,
en `staff-preferences/<uuid>.yml` dentro de la carpeta de datos del plugin.
Sobreviven a una reconexión y al reinicio; no guardan notas, IP, inventarios ni
datos de otros jugadores. Perder `fstaffmode.use` elimina las preferencias y
restablece el idioma por defecto. Perder permisos de sanción o de autoban no
da permisos nuevos ni fuerza un cambio en la configuración global.

## Si un jugador se desconecta durante una revisión

La preferencia de **quien inició la congelación** interviene en la decisión
sobre sanciones. No es una sanción en sí. La configuración global
`freeze.disconnect-ban.enabled` precede a cualquier preferencia: si está en
`false`, no se propone ni se aplica un baneo por desconexión.

| Modo guardado | Con la sanción global habilitada |
| --- | --- |
| **Heredar** · `inherit` (predeterminado) | Sigue la política global: con `freeze.disconnect-ban.auto: true` permite el baneo automático global; de lo contrario ofrece la confirmación privada. En ambos casos exige un responsable conectado y con autoridad vigente. |
| **Revisión** · `review` | No crea confirmación ni baneo automático. |
| **Manual** | Ofrece una confirmación privada al moderador responsable, conectado y autorizado. Solo esa persona puede confirmar y la política se comprueba de nuevo al pulsar. |
| **Automático** · `auto` | Requiere aprobación global para automatizar y el permiso separado `fstaffmode.freeze.autoban`. Si deja de cumplir esos requisitos, pasa a confirmación manual únicamente si el responsable todavía puede sancionar; si no, queda en revisión. |

La automatización **personal** requiere que `freeze.disconnect-ban.auto` o
`freeze.disconnect-ban.allow-personal-auto` estén activados, además del
interruptor general. El segundo permite que personas autorizadas opten por
`auto` sin cambiar el modo heredado de todos; por defecto está en `false`.
El autoban ya dispuesto por la política global en modo **Heredar** no es una
elección personal y no usa el permiso de opt-in.

Para cualquier sanción por desconexión se comprueba que quien inició la revisión
siga conectado, tenga `fstaffmode.use`, `fstaffmode.freeze` y
`fstaffmode.sanciones`, y no sea aprendiz (`fstaffmode.trainee`). Si se
desconecta o no cumple esas condiciones, solo queda la revisión. El resumen
personal distingue el modo guardado de las restricciones globales y de permisos.

### Continuidad y tiempos

- Con `freeze.keep-on-reconnect: true`, una revisión **sin baneo aplicado**
  puede continuar si el jugador vuelve al mismo servidor mientras este sigue
  ejecutándose. El aviso y el marcador privado se reponen. El ajuste global
  puede desactivarlo; la revisión activa no se restaura después de reiniciar
  Paper. Es independiente de guardar un idioma o una preferencia personal.
- En pantalla de baneo temporal, la fecha de expiración está en UTC y el
  **tiempo restante** se calcula cuando se presenta la pantalla. No corre en
  vivo en ese cuadro del cliente; se recalcula al intentar conectarse de nuevo.
  El marcador dentro del juego durante una revisión activa es otra pantalla.
- El baneo permanente no muestra tiempo restante. La pantalla pública no
  expone IP, notas internas ni quién aplicó la sanción.

## Pruebas y alcance

En la **demo anterior** se verificó el archivo cargado, entraron las dos
cuentas de la sesión, apareció el aviso de congelación y se vio la pantalla de
sanción temporal. El servidor de esa demo **sí perdió la congelación al
desconectar**. La corrección para reanudarla y la del tiempo restante se
comprobaron con pruebas de código, pero **no se cargaron ni se vieron en juego**
en esa demo. Se describen en [REVISION-EN-DEMO.md](REVISION-EN-DEMO.md).
Las pruebas anteriores de reportes, diagnóstico, historial y `/fshift`
tampoco prueban las preferencias. La nueva versión **no se ha instalado** en
la demo.

| Caso de la nueva versión | Qué comprobar | Estado de prueba en juego |
| --- | --- | --- |
| Idiomas y aislamiento | Cambiar ES ↔ EN, reconectar, abrir el resumen y confirmar que otro moderador conserva su elección. | Pendiente en la demo. |
| Visibilidad y validación | Sin `fstaffmode.use`, no se pueden usar los comandos. Un modo o idioma inválido no cambia lo guardado. | Pendiente en la demo. |
| Política de desconexión | Revisar las cuatro elecciones con la configuración global y los permisos actuales; ningún modo personal puede saltarse la desactivación global. | Verificar con pruebas de política; no activar autoban en la demo. |
| Pérdida de autoridad | La pérdida de autoban degrada a manual si aún puede sancionar; sin autoridad, queda en revisión. Perder el permiso base también borra la preferencia. | Verificar con pruebas de política; no quitar permisos reales. |
| Continuidad de congelación | Reconectar a una cuenta de prueba con revisión activa bajo el modo `review` y comprobar que vuelve el marcador, sin sanción. | Pendiente en la misma demo. |
| Persistencia después de reinicio | Probar lectura de las preferencias desde disco. La congelación de la ejecución anterior no se reanuda. | Comprobar persistencia mediante pruebas de almacenamiento. Reiniciar la demo para comprobarla requeriría autorización aparte. |
| Reloj de baneo temporal | La cifra de la pantalla no cambia sola y se vuelve a calcular al reconectar. | Separada de las preferencias; no se necesita un baneo para su prueba manual. |

## Recorrido breve en la misma demo

Solo tras autorizar que la **misma** demo cargue la versión nueva. Usar las
cuentas de prueba ya disponibles y el permiso habitual; no arrancar otro
servidor ni tocar cuentas reales.

1. Abrir `/fs preferencias`, elegir `en`, abrir `/fs prefs` y volver a
   `es`. Desconectar y reconectar solo el cliente de prueba si está autorizado;
   comprobar que mantiene la elección.
2. Cambiar el modo personal a `revision`; confirmar en el resumen que
   `freeze.disconnect-ban.enabled` sigue sin habilitarse para el ensayo. No
   activar `auto`, confirmar baneos ni modificar la configuración global.
3. Si hay un segundo cliente de prueba y está autorizado, iniciar una revisión,
   desconectar y reconectar **ese cliente**, y confirmar que reaparece el
   marcador en el mismo servidor. Terminar la revisión y devolver las
   preferencias de las cuentas de prueba a sus valores iniciales.
