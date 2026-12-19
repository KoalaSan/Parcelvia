# Matriz de compatibilidad de transportistas

Criterio: **operativo** = verificado de extremo a extremo con un número real
por una vía pública sin autenticación ni CAPTCHA; **limitado** = exige clave
propia (BYOK); **pendiente** = detección + enlace oficial + estado manual,
aún sin vía automática verificada; **incompatible** = sin vía legítima para
una app de destinatario. Nunca se inventan estados ni fechas: sin datos, el
estado es «Desconocido» y se conserva el mensaje original si existe.

Investigación previa (2026-12-19): las APIs oficiales españolas son B2B con
contrato de transporte; no sirven sin credenciales del remitente. Correos y
Cainiao tienen localizadores web públicos, pero en esta alfa **no** se
verificaron con un número propio sin auth/CAPTCHA, así que no se implementó
scraping ni se declaran operativos: quedan pendientes de verificación.

| Transportista | Clase v0.1 | Vía actual en Parcelvia |
|---|---|---|
| Correos | Pendiente | Detección S10/PR, enlace oficial con número, estado manual |
| Correos Express | Pendiente | Detección, web oficial, estado manual |
| SEUR | Pendiente | Detección (formatos variables, confirmar), web oficial, manual |
| MRW | Pendiente | Detección franquicia/envío, web oficial, manual |
| GLS España | Pendiente | Detección, web oficial, manual |
| NACEX | Pendiente | Detección agencia/albarán, web oficial, manual |
| CTT Express | Pendiente | Detección, web oficial, manual |
| InPost España | Pendiente | Detección FV, web oficial, manual |
| Paack | Pendiente | Detección PK, web oficial, manual |
| TIPSA | Pendiente | Detección, web oficial, manual |
| Sending | Pendiente | Detección, web oficial, manual |
| DHL | Limitado | API oficial Shipment Tracking con clave propia (BYOK) |
| UPS | Limitado | Clave guardada; API oficial exige OAuth, pendiente de implementar |
| FedEx | Limitado | Clave guardada; API oficial exige OAuth, pendiente de implementar |
| Amazon Logistics | Incompatible | Sin API pública de destinatario; enlace a pedidos, manual |
| Cainiao | Pendiente | Detección LP/CNG/AP, web oficial, manual |
| YunExpress | Incompatible | Su web exige firma/WAF; no se eluden protecciones |
| 4PX | Pendiente | Detección, web oficial, manual |
| USPS | Pendiente | Detección, enlace oficial con número, manual |
| Royal Mail | Pendiente | Detección S10 GB, enlace oficial, manual |
| China Post | Pendiente | Detección S10 CN, web oficial, manual |
| DPD | Pendiente | Detección, web oficial, manual |
| PostNL | Pendiente | Detección, web oficial, manual |
| Japan Post | Pendiente | Detección S10 JP, web oficial, manual |
| Singapore Post | Pendiente | Detección S10 SG, enlace oficial, manual |
| Colissimo | Pendiente | Detección, enlace oficial con número, manual |

Los formatos numéricos españoles se solapan (10/12/14/22 dígitos): la
detección usa confianza y siempre permite confirmar/corregir el transportista.
