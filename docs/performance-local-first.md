# Objetivos de Rapidez, Fluidez y Arquitectura Local-First

El portal oficial puede responder con latencias variables según la hora del día. Por eso **EmpleoEC** está construido bajo una filosofía **Local-First** cuyo objetivo es que la interfaz se sienta **instantánea** incluso cuando el servidor tarda varios segundos.

---

## 1. Objetivos clave de rendimiento

| Objetivo | Meta práctica | Mecanismo implementado |
| :--- | :--- | :--- |
| **Arranque instantáneo** | `0` llamadas de red bloqueantes al abrir la app | Hidratación inmediata del tema desde DataStore; la pantalla de Empleos muestra caché local de Room al instante y deduplica la carga concurrente de catálogos. |
| **Percepción de latencia cero en búsquedas repetidas** | Render inmediato desde SQLite | Estrategia **Stale-While-Revalidate (SWR)** con ventana fresca de 60s y revalidación silenciosa hasta 10 min. |
| **Cero bloqueo de UI** | 60+ FPS durante red y parseo | Llamadas OkHttp asíncronas (`enqueue` + `suspendCancellableCoroutine`) y lecturas Room en `Dispatchers.IO`; `remember` minimiza recomposiciones en Compose. |
| **Cero interferencia entre tareas en fondo y primer plano** | Alertas jamás reinician filtros ni rompen paginación | `createIsolatedSearchSession()` aísla las cookies de alertas mientras reutiliza el mismo `ConnectionPool` TCP/TLS de OkHttp. |
| **Consumo responsable de batería y datos** | Verificaciones discretas en segundo plano | `AlertCheckWorker` corre cada 1 hora solo con red disponible (`NetworkType.CONNECTED`), sale sin red si no hay alertas activas y opera en silencio si no hay novedades. |
| **APK liviano y sin dependencias ociosas** | Binario compacto | Dependencias sin uso comentadas en `app/build.gradle.kts`, fuentes `.ttf` locales y vectores nativos Compose. |

---

## 2. Estrategia Stale-While-Revalidate (SWR)

```text
Usuario solicita búsqueda (filtros)
        │
        ▼
┌───────────────────────────────────────────┐
│ Buscar en Room (CacheEntryEntity)         │
└───────────────┬───────────────────────────┘
                │
    ┌───────────┼──────────────────────────────┐
    ▼           ▼                              ▼
[edad < 60s]  [60s <= edad < 10 min]       [Sin caché o edad >= 10 min]
 FRESH         STALE                        MISS / EXPIRADO
    │           │                              │
    ▼           ▼                              ▼
Emitir caché  1. Emitir caché YA            1. Emitir SwrState.Loading
(0 red!)         (isRevalidating = true)    2. Consultar portal (OkHttp)
              2. Consultar portal en fondo  3. Guardar en Room
              3. Si éxito -> actualizar     4. Emitir SwrState.Data fresca
                 Room y emitir datos nuevos    (o fallback a caché / Error)
              4. Si fallo -> mantener caché
                 sin romper la pantalla
```

### Tiempos de vida (TTLs) configurados (`Brand.kt`)
- **`FRESH_SEARCH_CACHE_MS = 60_000 ms` (1 minuto):** Respuesta inmediata desde Room sin tráfico de red.
- **`STALE_SEARCH_CACHE_MS = 600_000 ms` (10 minutos):** Muestra resultados en milisegundos y refresca en segundo plano con indicador sutil.
- **`METADATA_CACHE_MS = 1_800_000 ms` (30 minutos):** Caché de detalles de oferta (`verOferta.jsf`) con verificación offline de fecha de vencimiento.
- **`CATALOG_CACHE_MS = 86_400_000 ms` (24 horas):** Catálogos de provincias, áreas, salarios y ciudades por provincia cacheados para abrir filtros al instante y evitar peticiones redundantes al iniciar.
- **`PORTAL_SESSION_TTL_MS = 1_200_000 ms` (20 minutos):** Umbral de frescura para renovar proactivamente la sesión pública antes de que expire en el servidor.
- **`IDLE_EVICT_THRESHOLD_MS = 90_000 ms` (90 segundos):** Desalojo limpio de sockets ociosos al reanudar la app tras reposo prolongado.

---

## 3. Esquema local en Room (`empleoec_local.db`)

La base de datos local almacena 5 entidades enfocadas en velocidad, continuidad offline y cero PII:

| Tabla / Entidad | Propósito |
| :--- | :--- |
| `CacheEntryEntity` | Caché SWR serializada en JSON para páginas de ofertas privadas, detalles públicos, catálogos y ciudades. |
| `CodeMapEntity` | Mapa local `OFERTA-XXXXX -> idOfeLab` para abrir detalles de oferta sin re-buscar el código en el portal. |
| `SavedOfferEntity` | Ofertas marcadas en **Guardados** por el usuario con acceso offline inmediato. |
| `RecentSearchEntity` | Historial acotado (`MAX_RECENT_SEARCHES = 8`) para repetir consultas con un toque. |
| `AlertRuleEntity` | Reglas de alerta persistidas (filtros, etiquetas, códigos vistos, no leídas, versión del motor y fecha de creación). |

---

## 4. Red, timeouts y eficiencia en segundo plano

- **Transporte OkHttp unificado y cancelable:** Un único `ConnectionPool` (`maxIdleConnections = 5`, `keepAlive = 30s`), `HTTP/1.1` explícito y timeouts calibrados (`connect = 15s`, `write = 15s`, `read = 20s`, `call = 35s`). Al cancelar una corrutina, `call.cancel()` aborta el socket inmediatamente y `evictAll()` sanea conexiones defectuosas tras `IOException`.
- **WorkManager (`AlertCheckWorker`):**
  - Programado con `ExistingPeriodicWorkPolicy.KEEP` cada **1 hora** (`PeriodicWorkRequestBuilder`) únicamente cuando hay conectividad (`NetworkType.CONNECTED`) y con backoff exponencial de 15 minutos (máximo 2 reintentos).
  - **Salida rápida sin red:** Si no existen reglas habilitadas, termina de inmediato sin abrir conexiones.
  - **Modo silencioso:** Si ninguna regla detecta vacantes genuinamente nuevas, finaliza con `Result.success()` sin molestar al usuario.
