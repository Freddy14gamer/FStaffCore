# FStaffCore 1.1.1 · Guía visual

**44 capturas de Minecraft Java 1.20.4** · Paper 499 · Español e inglés

La reseña sigue las tareas de un moderador desde el primer reporte hasta el cierre del caso. Pulsa una imagen para consultar su resolución original. Todas las cuentas y acciones son de prueba.

[Panel](#panel) · [Reportes](#reportes) · [Inspección](#inspección) · [Sanciones](#sanciones) · [Rangos](#rangos) · [Ajustes](#ajustes)

[Descargar la galería interactiva para verla sin conexión](https://github.com/Freddy14gamer/FStaffCore/releases/download/v1.1.1/FStaffCore-1.1.1-Review.html) · [Resultados técnicos](PRUEBAS.md)

## Panel

### El centro de operaciones

`/fs panel` · Los botones disponibles dependen de los permisos. Arriba se ven la conexión, el perfil y el número de acciones.

[![El centro de operaciones](capturas/01-panel.png)](capturas/01-panel.png)

### Animación del borde

`/fs panel` · Dos luces recorren las casillas decorativas. El saco de tinta permite detener el movimiento durante la sesión.

[![Animación del borde](capturas/02-animacion.png)](capturas/02-animacion.png)

### Sonido por sesión

`/fs panel` · El bloque musical silencia o reactiva el sonido de los clics para un solo moderador.

[![Sonido por sesión](capturas/03-sonido.png)](capturas/03-sonido.png)

### Buscar a un jugador

`/fs panel` · El selector de staff permite buscar por nombre, invertir el orden y limitar los resultados al mundo actual.

[![Buscar a un jugador](capturas/04-busqueda.png)](capturas/04-busqueda.png)

### Interfaz en inglés

`/fs idioma en` · El cambio de idioma es individual. La ficha conserva el nombre del jugador y el estado del modo staff.

[![Interfaz en inglés](capturas/38-english.png)](capturas/38-english.png)

### En el mundo de prueba

`/fs panel` · Captura completa del cliente local, con el mundo de prueba y un segundo jugador al fondo. El resto de la galería utiliza un fondo uniforme para que se lean las ayudas.

[![En el mundo de prueba](capturas/42-minecraft.png)](capturas/42-minecraft.png)

### Pulso junto al perfil

`/fs panel` · Primera de dos tomas consecutivas del borde. Observa las casillas que rodean el perfil y los controles inferiores.

[![Pulso junto al perfil](capturas/43-pulso.png)](capturas/43-pulso.png)

### Avance del pulso

`/fs panel` · La segunda toma muestra el desplazamiento de las luces. Los iconos de acción conservan sus posiciones.

[![Avance del pulso](capturas/44-recorrido.png)](capturas/44-recorrido.png)

## Reportes

### Selector público

`/report` · El jugador elige a quién reportar. Las cuentas ocultas se excluyen y las fichas públicas omiten mundo y latencia.

[![Selector público](capturas/14-jugadores.png)](capturas/14-jugadores.png)

### Seis categorías o texto libre

`/report QATarget` · Hay motivos predefinidos para trampas, acoso, spam, daños, estafas y abuso de errores. El libro admite hasta 256 caracteres.

[![Seis categorías o texto libre](capturas/15-categorias.png)](capturas/15-categorias.png)

### Revisar el envío

`/report QATarget` · El jugador puede corregir su elección. El comprobante aparece cuando la base de datos confirma el guardado.

[![Revisar el envío](capturas/16-envio.png)](capturas/16-envio.png)

### Cola de pendientes

`/fs reportes` · Los casos se ordenan por antigüedad. Es posible buscar por jugador, autor o número de caso.

[![Cola de pendientes](capturas/17-bandeja.png)](capturas/17-bandeja.png)

### Investigar un caso

`/fs reportes` · El equipo puede consultar el historial y el inventario y volver a la misma búsqueda.

[![Investigar un caso](capturas/18-caso.png)](capturas/18-caso.png)

### Confirmar una decisión

`/fs reportes` · Resolver y descartar requieren confirmación. Ninguna opción sanciona al jugador automáticamente.

[![Confirmar una decisión](capturas/19-decision.png)](capturas/19-decision.png)

### Revisar casos cerrados

`/fs reportes` · La vista de resueltos identifica al moderador que tomó la decisión. El registro se mantuvo después de reiniciar Paper.

[![Revisar casos cerrados](capturas/20-resueltos.png)](capturas/20-resueltos.png)

### Navegación de la bandeja

`/fs reportes` · El embudo controla el orden, la campana cambia de estado y el catalejo inicia una búsqueda.

[![Navegación de la bandeja](capturas/39-reportes.png)](capturas/39-reportes.png)

## Inspección

### Inventario de solo lectura

`/fs panel` · La vista muestra una copia. El reloj vuelve a consultar los objetos sin moverlos. En la prueba se conservaron las tres manzanas del jugador.

[![Inventario de solo lectura](capturas/05-inventario.png)](capturas/05-inventario.png)

### Historial del jugador

`/fs historial QATarget` · La ficha resume el estado de la sanción, quién la aplicó y cuánto tiempo falta para que venza.

[![Historial del jugador](capturas/06-historial.png)](capturas/06-historial.png)

### Filtrar los antecedentes

`/fs historial QATarget` · El embudo permite combinar categoría y motivo antes de volver a la lista.

[![Filtrar los antecedentes](capturas/07-filtros.png)](capturas/07-filtros.png)

### Detalle de una medida

`/fs historial QATarget` · Un moderador autorizado puede revisar el registro original y las opciones de gestión de una sanción activa.

[![Detalle de una medida](capturas/08-ficha.png)](capturas/08-ficha.png)

### Cofre en modo lectura

`Vista de inspección` · Esta copia conserva la distribución del cofre de prueba. Se omiten los bordes animados para distinguir las casillas vacías.

[![Cofre en modo lectura](capturas/37-cofre.png)](capturas/37-cofre.png)

## Sanciones

### Elegir una medida

`/fs sanciones QATarget` · El asistente adapta los pasos a la medida elegida. Una expulsión, por ejemplo, omite la duración.

[![Elegir una medida](capturas/09-tipo.png)](capturas/09-tipo.png)

### Estimar el vencimiento

`/fs sanciones QATarget` · Cada plazo muestra una hora estimada en UTC. El plazo efectivo comienza al aplicar la medida.

[![Estimar el vencimiento](capturas/10-plazo.png)](capturas/10-plazo.png)

### Elegir el motivo

`/fs sanciones QATarget` · Las plantillas separan el detalle que ve el equipo del mensaje que recibe el jugador.

[![Elegir el motivo](capturas/11-motivo.png)](capturas/11-motivo.png)

### Controlar la visibilidad

`/fs sanciones QATarget` · Antes de confirmar puedes revisar el texto público, el interno y el anuncio al servidor.

[![Controlar la visibilidad](capturas/12-visibilidad.png)](capturas/12-visibilidad.png)

### Revisar antes de aplicar

`/fs sanciones QATarget` · La última pantalla reúne jugador, medida, duración y visibilidad. La confirmación ocupa una casilla distinta del botón anterior.

[![Revisar antes de aplicar](capturas/13-resumen.png)](capturas/13-resumen.png)

## Rangos

### Organizar el equipo

`/fs rangos` · La lista muestra peso y permisos explícitos de cada rango. Se utilizó el proveedor integrado de FStaffCore.

[![Organizar el equipo](capturas/21-rangos.png)](capturas/21-rangos.png)

### Ficha de un rango

`/fs rangos` · La ficha distingue el resumen de permisos de las opciones de editar el prefijo, el peso y las asignaciones.

[![Ficha de un rango](capturas/22-rango.png)](capturas/22-rango.png)

### Estado de cada permiso

`/fs rangos` · Los indicadores ON y OFF muestran asignaciones directas. La prueba verificó las traducciones en español y en inglés.

[![Estado de cada permiso](capturas/23-permisos.png)](capturas/23-permisos.png)

### Permisos sensibles

`/fs rangos` · El escudo filtra los permisos que requieren especial cuidado. El equipo puede revisar cada cambio antes de guardarlo.

[![Permisos sensibles](capturas/24-sensibles.png)](capturas/24-sensibles.png)

### Filtrar por función

`/fs rangos` · Las categorías permiten separar herramientas de moderación, investigación y administración.

[![Filtrar por función](capturas/25-grupos.png)](capturas/25-grupos.png)

### Asignaciones temporales

`/fs rangos` · El selector ofrece duraciones predefinidas, permanentes o personalizadas para la asignación.

[![Asignaciones temporales](capturas/26-duracion.png)](capturas/26-duracion.png)

### Confirmar una asignación

`/fs rangos` · La vista muestra el proveedor, la cuenta y el plazo. En la prueba se revisó esta operación y se volvió atrás sin asignar privilegios.

[![Confirmar una asignación](capturas/27-asignacion.png)](capturas/27-asignacion.png)

## Ajustes

### Trece secciones

`/fs config` · El editor agrupa los ajustes por tarea. Puedes consultar solo los modificados y buscar por título o ruta.

[![Trece secciones](capturas/28-ajustes.png)](capturas/28-ajustes.png)

### Presentación del menú

`/fs config` · Las opciones de color, refresco, historial y botones se agrupan dentro de Menús y presentación.

[![Presentación del menú](capturas/29-temas.png)](capturas/29-temas.png)

### Velocidad de la animación

`/fs config` · El intervalo inicial es de 6 ticks. Con el servidor a 20 ticks por segundo equivale a 0,3 segundos.

[![Velocidad de la animación](capturas/30-efectos.png)](capturas/30-efectos.png)

### Control numérico

`/fs config` · Las flechas permiten cambiar el intervalo por pasos. También se puede escribir un valor exacto.

[![Control numérico](capturas/31-intervalo.png)](capturas/31-intervalo.png)

### Elegir un material

`/fs config` · El selector paginado muestra los objetos disponibles y permite buscar por nombre.

[![Elegir un material](capturas/32-materiales.png)](capturas/32-materiales.png)

### Reglas de moderación

`/fs config` · Desde una pantalla se revisan los avisos privados, la doble aprobación y los motivos predefinidos.

[![Reglas de moderación](capturas/33-reglas.png)](capturas/33-reglas.png)

### Plantillas de motivos

`/fs config` · Cada entrada reúne la explicación interna y el texto público. El editor permite añadir, editar y retirar plantillas.

[![Plantillas de motivos](capturas/34-plantillas.png)](capturas/34-plantillas.png)

### Editar cada mensaje

`/fs config` · Los botones independientes ayudan a distinguir qué detalle verá el equipo y cuál recibirá el jugador.

[![Editar cada mensaje](capturas/35-edicion.png)](capturas/35-edicion.png)

### Recargar con confirmación

`/fs config` · El editor solicita una confirmación antes de volver a leer la configuración y los idiomas.

[![Recargar con confirmación](capturas/36-recarga.png)](capturas/36-recarga.png)

### Personalizar el panel

`/fs config` · Cada herramienta se puede configurar por separado desde el menú de botones.

[![Personalizar el panel](capturas/40-personalizar.png)](capturas/40-personalizar.png)

### Opciones de un botón

`/fs config` · El editor permite ajustar la visibilidad, posición, material, nombre y descripción de cada botón.

[![Opciones de un botón](capturas/41-detalles.png)](capturas/41-detalles.png)

El cliente de pruebas usa el renderizador de Minecraft con el menú que recibe de Paper. La captura 42 incluye el mundo. En las demás se utiliza un fondo uniforme y una posición definida para mostrar la ayuda de la casilla. Las imágenes son estáticas. Las pruebas de animación se hicieron midiendo las actualizaciones de los inventarios en clientes conectados.
