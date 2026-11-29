# Motor de Alertas Inteligentes (v2)

El módulo de **Alertas** permite monitorear nuevas ofertas laborales según criterios personalizados del usuario sin interferir con la navegación interactiva en **Empleos** y sin generar falsos positivos por desplazamiento de páginas o reordenamientos del portal.

---

## 1. Arquitectura de ejecución aislada

Cuando `AlertsRepositoryImpl` verifica una regla (manualmente desde *Alertas* o en segundo plano cada hora mediante `AlertCheckWorker`):

1. **Serialización segura (`checkMutex`):** Evita ejecuciones superpuestas entre el botón *Comprobar ahora* y WorkManager.
2. **Sesión JSF efímera (`createIsolatedSearchSession()`):** Cada consulta de alerta usa un `IsolatedCookieJar` limpio mientras reutiliza el `ConnectionPool` TCP/TLS compartido. Así las alertas nunca alteran los filtros, la provincia ni la paginación activa en la pestaña **Empleos**.
3. **Verificación estricta de filtros aplicados:**
   - El portal JSF puede reiniciar silenciosamente los filtros si el `ViewState` caduca o si la cascada provincia → ciudad no se completó.
   - `JobsRepositoryImpl.executePrivateSearchWithSession()` ejecuta la secuencia real (carga inicial → cascada AJAX de ciudad si aplica → envío del botón `Buscar` detectado dinámicamente) y valida mediante `JsfParser.verifyPrivateSearchFiltersApplied()` que el HTML devuelto conserve realmente los criterios solicitados. Si detecta un reinicio silencioso, reintenta en una sesión fresca o descarta la ronda en lugar de disparar falsas alertas.

---

## 2. Guardia de recencia anti-falsos positivos (UTC-5)

Un problema clásico al monitorear bolsas de empleo paginadas es que, cuando caducan vacantes recientes, ofertas antiguas de la página 2 suben a la página 1 y aparecen como "códigos nunca vistos".

`AlertsRepositoryImpl.isOfferEligibleAsNew()` neutraliza este problema combinando tres reglas:

1. **Deduplicación histórica (`seenCodes`):** Ningún código ya visto para esa regla vuelve a notificarse.
2. **Línea base temporal (`createdAtMillis` / `lastCheckedAtMillis`):** Se calcula la antigüedad máxima permitida en días calendario de Ecuador (`America/Guayaquil`, `UTC-5`) desde la última comprobación exitosa (o creación de la regla), con un margen de `+1 día` para cubrir el cruce de medianoche.
3. **Filtro de `daysAgo` (`HACE: X DIAS`):**
   - Si una oferta no vista reporta `daysAgo` mayor al umbral permitido (por ejemplo, `HACE: 5 DIAS` en una alerta creada hoy), se registra en `seenCodes` para no reevaluarla pero **no se notifica como nueva**.
   - Si el teléfono estuvo sin conexión varios días (por ejemplo 3 días), el umbral crece proporcionalmente (`3 + 1 = 4 días`), capturando las vacantes publicadas durante ese periodo sin dejar pasar vacantes desplazadas de semanas anteriores.

---

## 3. Auto-migración de motor (`v1 -> v2`) y experiencia de usuario

- **Auto-migración transparente:** Cada `AlertRuleEntity` almacena `engineVersion`. Las reglas previas a `v2` se re-calibran automáticamente tomando una instantánea inicial limpia para evitar ráfagas heredadas.
- **Sincronización de totales:** Cuando el usuario consulta en **Empleos** los mismos filtros de una alerta, `syncTotalsForFilters()` actualiza el contador total de la tarjeta de alerta sin peticiones extra.
- **Navegación con un toque:** Al tocar una regla de alerta, la app salta a **Empleos → Privadas**, aplica todos los filtros de la regla (incluyendo carga ordenada de ciudades por provincia) y refresca los resultados al instante.
- **WorkManager eficiente (`AlertCheckWorker`):**
  - Periodicidad: **1 hora** (`ExistingPeriodicWorkPolicy.KEEP`), restricción `NetworkType.CONNECTED`.
  - Salida inmediata sin red cuando no existen alertas habilitadas.
  - Pausa breve entre reglas para no sobrecargar el portal y backoff exponencial de 15 minutos (máximo 2 reintentos) si todas las reglas fallan por red.
  - Notificación local silenciosa solo cuando existen ofertas genuinamente nuevas (`POST_NOTIFICATIONS` en Android 13+).
