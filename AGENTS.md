# Parcelvia — instrucciones persistentes

- App Android original e independiente (MIT). NO copiar código, catálogo ni
  patrones de Peek (AGPL/PolyForm Noncommercial) ni de Deliveries (GPL).
- Kotlin + Jetpack Compose + Material 3, Room, WorkManager, DataStore, Glance.
  minSdk 26, target/compile 36, paquete `com.koalasan.parcelvia`.
- Sin publicidad, cuentas, rastreadores ni servidor obligatorio. Local-first.
- Nunca inventar estados/fechas ni declarar operativo un transportista sin
  verificarlo con un número real por una vía pública sin auth/CAPTCHA.
  Clasificación honesta en `docs/TRANSPORTISTAS.md`.
- No eludir CAPTCHA, autenticación ni límites de APIs. BYOK para DHL/UPS/FedEx.
- Textos siempre en `values-es` y `values`/`values-en`; nada incrustado en UI.
- WorkManager sin constraint CONNECTED (exige ACCESS_NETWORK_STATE y provoca
  SecurityException si no se declara; no declararlo).
- Rust no en v1: sin ventaja demostrable frente a Kotlin para esta carga.
- Cada función nueva: tests JVM cuando sea lógica pura (detección, estados,
  importación) y actualización de CHANGELOG/matriz de transportistas.
