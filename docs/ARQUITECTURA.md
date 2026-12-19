# Arquitectura

Un solo módulo `app`, organizado por paquetes modulares (extraíbles a módulos
Gradle cuando crezca el número de proveedores):

- `core/model`: estados universales (14), dirección, clasificación.
- `core/db`: Room (`ParcelEntity`, `EventEntity`, `LabelEntity`) con índice
  único por número de seguimiento (deduplicación).
- `core/datastore`: ajustes (DataStore) y cifrado BYOK con Android Keystore
  (AES-GCM); las claves nunca se guardan en claro.
- `providers`: interfaz `TrackingProvider` + registro + catálogo. Añadir un
  transportista = nueva entrada/proveedor, sin tocar el núcleo. HTTP con
  `HttpURLConnection` (sin Retrofit) y parseo defensivo: ante cualquier duda,
  error y se conserva el estado conocido.
- `detection`: regex propias desde formatos públicos, dígito de control S10,
  extracción desde texto/enlaces/compartir, deduplicación y normalización de
  estados por palabras clave ES/EN conservando el mensaje original.
- `data`: repositorio (CRUD, refresco, importación, copia JSON con
  kotlinx-serialization).
- `sync`: WorkManager periódico configurable con backoff exponencial, **sin**
  constraint de red CONNECTED (exigiría ACCESS_NETWORK_STATE; sin él,
  SecurityException). Notificaciones solo cuando cambia el estado.
- `ui`: Compose Material 3, navegación por estado (Inicio/Paquetes/
  Calendario/Ajustes + detalle/editar/importar), temas y onboarding.
- `widgets`: Glance 2x2/4x2/4x4 leyendo Room; actualización del sistema cada
  30 min como máximo, sin trabajo extra en segundo plano.

Decisiones:
- **Rust no** en v1: la carga (regex, JSON, red) no muestra ventaja
  demostrable frente a Kotlin y añadiría toolchain y tamaño.
- **Escaneo**: interfaz preparada delegando en una app de códigos del sistema
  si existe; CameraX+ML Kit no se incluye en v0.1 para mantener la APK ligera
  y sin dependencias de Google. Pegar/escribir el número siempre funciona.
- **Sin mapa** en v0.1: los eventos guardan ubicación textual; un mapa exige
  geocodificación fiable por transportista (no inventar coordenadas).
- minSdk 26 (Android 8). Color dinámico solo API 31+ con alternativa propia.
