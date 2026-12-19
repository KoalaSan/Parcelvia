# Changelog

## 0.1.0-alpha — 2026-12-19
Primera versión alfa funcional:
- Añadir/editar paquetes con autodetección de transportista y confirmación,
  notas, etiquetas, favoritos, foto, fecha estimada manual y estado manual.
- Importación pegando texto/correo/enlace, importación múltiple (una línea por
  paquete), menú Compartir y selección de texto de Android.
- Catálogo de 15 transportistas de España + 11 internacionales + manual, con
  clasificación honesta y enlace oficial (ver docs/TRANSPORTISTAS.md).
- DHL con clave propia (BYOK, cifrada con Android Keystore); UPS/FedEx guardan
  la clave para una futura integración OAuth verificada.
- Inicio (en reparto, próximas entregas, incidencias, en tránsito, recientes),
  Paquetes con buscador/filtros/etiquetas, Calendario de entregas estimadas,
  detalle con línea temporal y estadísticas simples.
- Temas claro/oscuro/AMOLED, color dinámico y color principal personalizable;
  español e inglés; onboarding breve.
- Actualización automática configurable con WorkManager y notificaciones de
  cambio de estado; archivado automático configurable.
- Widgets 2x2 (próximo paquete), 4x2 (resumen) y 4x4 (lista de activos).
- Exportación/importación JSON y copia de seguridad local.
- Sin Gmail API en v1 (ver docs/GMAIL.md): alternativa compartir/pegar.
