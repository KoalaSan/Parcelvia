# Parcelvia

Seguimiento universal de paquetes para Android: gratuito, ligero, privado y
sin publicidad. Sin cuentas, sin rastreadores y sin servidor propio: tus
paquetes viven en tu dispositivo.

> Estado: **0.2.0-alpha**. La gestión completa de paquetes funciona; la
> consulta automática de transportistas está limitada a DHL con tu propia
> clave de API. El resto de transportistas se clasifica honestamente en
> [docs/TRANSPORTISTAS.md](docs/TRANSPORTISTAS.md): detección, enlace oficial
> y estado manual hasta verificar una vía pública legítima para cada uno.
> Parcelvia nunca inventa estados ni fechas.

## Funciones
- Añade paquetes a mano, pegando un correo/enlace, compartiendo desde otra
  app o importando varios números a la vez; detección automática del
  transportista con confirmación.
- 15 transportistas prioritarios de España (Correos, Correos Express, SEUR,
  MRW, GLS, NACEX, CTT Express, InPost, Paack, TIPSA, Sending, DHL, UPS,
  FedEx, Amazon Logistics) + internacionales (Cainiao, YunExpress, 4PX, USPS,
  Royal Mail, China Post, DPD, PostNL, Japan Post, Singapore Post, Colissimo).
- Inicio con en reparto/próximas entregas/en tránsito/incidencias, buscador y
  filtros, etiquetas, favoritos, notas, fotos, devoluciones y archivados.
- Calendario de entregas estimadas, línea temporal por paquete y estadísticas.
- Notificaciones de cambio de estado y actualización automática configurable.
- Widgets 2x2, 4x2 y 4x4. Temas claro/oscuro/AMOLED, Material You y color
  principal personalizable. Español e inglés.
- Exportación/importación JSON. Gmail: ver [docs/GMAIL.md](docs/GMAIL.md).

## Personalización (0.2.0)
Parcelvia es 100% tuya: perfil con saludo por hora, ciudad y código postal,
avatar, 6 estilos propios (Koala, Valencia, Mediterráneo, Grafito, Bosque,
Atardecer), color personalizado, contraste, tamaño de texto, densidad,
forma de tarjetas con vista previa en vivo, secciones de Inicio
mostrables/reordenables, campos de tarjeta configurables, color por
transportista, iconos alternativos, notificaciones a tu manera (canales,
acciones, horas tranquilas, resumen diario), mapa OpenStreetMap de
ubicaciones conocidas y actualizaciones in-app desde GitHub Releases.
Lista completa de funciones en `docs/releases/v0.2.0-alpha.md`.

## Compilar
Requisitos: JDK 21 y Android SDK 36.

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

La APK queda en `app/build/outputs/apk/debug/`. En CI, GitHub Actions compila
y prueba en cada push; al añadir `docs/releases/vX.Y.Z-alpha.md` publica una
release alfa con APK y sha256 (firma debug estándar salvo que se configuren
los secrets de firma persistente; ver `.github/workflows/alpha-release.yml`).

## Privacidad
Sin publicidad, suscripciones, telemetría ni cuentas. Solo se conecta a los
transportistas que consultes (DHL con tu clave, cifrada con Android Keystore).
Permisos: INTERNET y notificaciones.

## Licencia
MIT. Implementación original e independiente; ver `THIRD_PARTY_NOTICES.md`.
