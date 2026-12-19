# Changelog

## 0.2.2-alpha — 2026-12-19
Repaso de diseño completo: iconos propios de Parcelvia (45, trazo redondeado,
un solo estilo) en navegación, acciones, estados, ajustes, importación, mapa,
atajos y widgets; fuera la dependencia de iconos de Material. Lenguaje visual
único Material 3 Expressive: formas suaves, tipografía con jerarquía,
superficies cálidas, tarjetas limpias con borde fino, chips de estado con
icono, ajustes agrupados con icono por apartado, estados vacíos y onboarding
renovados. Personalización (estilos/colores/densidad/forma) intacta.
Detección automática de paquetería en vivo: al escribir/pegar el número en
Añadir/Editar se selecciona sola la transportista más probable, con insignia
de nombre y confianza, alternativas de un toque en formatos ambiguos (números
españoles solapados) y respeto a la elección manual hasta borrar/sustituir el
número. Prefijos inconfundibles (1Z, TBA, LP, YT, 4PX, PK, FV...) detectan
antes de completar el número; pegar un enlace o una frase extrae el número
limpio. Importar detecta en vivo al pegar, sin botón, con corrección de
paquetería por candidato. Tests JVM nuevos de detección automática.
Notas en docs/releases/v0.2.2-alpha.md.

## 0.2.0-alpha — 2026-12-19
Parcelvia 100% tuya: 97 funciones nuevas de
personalización, mapa OpenStreetMap, actualizador GitHub y notificaciones
completas. Lista numerada completa en docs/releases/v0.2.0-alpha.md.
Resumen: perfil con saludo, 6 estilos propios, Inicio/tarjetas a tu manera,
color por transportista, iconos alternativos, acciones rápidas, ordenación,
cuadrícula, agrupación, filtros, estadísticas, calendario mensual, selección
múltiple con deshacer, CSV, copia automática, demo, accesos directos,
widgets con tu color, mapa OSM honesto, actualizaciones in-app desde GitHub
y notificaciones por canales con acciones, horas tranquilas, aviso de
entrega estimada, aviso por días sin cambios y resumen diario.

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
