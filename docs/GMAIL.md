# Gmail: por qué no hay integración en v1

Leer correo con Gmail API exige el scope restringido `gmail.readonly`
(`gmail.metadata` no basta: el número suele ir en el cuerpo, y también es
restringido). Para una app pública eso implica verificación OAuth de Google
(dominio, privacidad, vídeo demo, justificación; ~6 semanas orientativas) y
posible auditoría de seguridad anual CASA si Google considera que se
almacenan/transmiten datos restringidos (coste de laboratorio anual, inviable
para una app gratuita sin ingresos). Sin verificar: pantalla de app no
verificada y tope de 100 usuarios.

Conclusión: **v1 sin Gmail API**. Alternativas sin permisos, ya implementadas:
compartir el correo o enlace con Parcelvia (menú Compartir), seleccionar
texto («Añadir a Parcelvia») y pegar texto/enlace en Importar. La extracción
ocurre en el dispositivo y el usuario confirma antes de importar.

Si en el futuro hay demanda y confirmación escrita de Google sobre CASA para
un cliente puramente on-device, se reevaluará con OAuth oficial, permisos
mínimos, confirmación previa, desconexión y borrado de datos asociados.
