# FStaffCore 1.1.1 · Correcciones verificadas en Paper

- **Rangos**. Las claves de idioma `on` y `off` se leen como texto. La migración recupera las etiquetas personalizadas que YAML había convertido en claves booleanas. Ahora el botón de volver distingue la navegación normal de una propuesta pendiente.
- **Animación**. Un refresco conserva el color temporal del borde cuando el material base sigue siendo el mismo. Los cambios de tema se aplican sin reemplazar objetos inspeccionados.
- **Legibilidad**. Se acortaron los títulos de rangos y se aumentó el contraste. Las descripciones largas se distribuyen en líneas conservando los estilos, los saltos explícitos y los caracteres Unicode.
- **Construcción**. El panel explica cómo activar el modo staff. Al salir de la sesión se desactiva la construcción y el comando vuelve a comprobar el permiso y el modo de formación.

## Actualizar desde 1.1.0

Detén Paper y respalda el JAR anterior y la carpeta completa `plugins/FStaffCore/`. Instala solo una de las variantes 1.1.1 en `plugins/` y conserva los archivos de configuración y SQLite. Reinicia y comprueba `/fs diagnostics`. Los textos predeterminados se actualizan sin sustituir las personalizaciones reconocidas.

[Guía con 44 capturas](docs/REVIEW.md) · [Pruebas y limitaciones](docs/PRUEBAS.md) · [Cambios de 1.1.0](CAMBIOS-1.1.0.md)
