# Arquitectura e Integración Pública (PrimeFaces 6.2 / JSF)

EmpleoEC sigue una arquitectura **Clean Architecture + MVVM** pragmática, diseñada para aislar la complejidad del protocolo stateful de **JSF / PrimeFaces 6.2** detrás de repositorios limpios y flujos reactivos inmutables hacia Jetpack Compose, operando estrictamente en **modo de consulta pública de solo lectura (sin cuentas ni PII)**.

---

## 1. Vista general de capas

```text
┌────────────────────────────────────────────────────────────────────────────┐
│                           PRESENTACIÓN (ui/)                               │
│   Jetpack Compose · Material 3 · EmpleoNavGraph (Rutas @Serializable)      │
│                                                                            │
│   ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌───────────────┐  │
│   │   Empleos    │  │  Guardados   │  │   Alertas    │  │ Configuración │  │
│   │ Priv / Púb   │  │ Offline Room │  │ v2 + Badges  │  │ Tema / Legal  │  │
│   └──────┬───────┘  └──────┬───────┘  └──────┬───────┘  └───────┬───────┘  │
│          └─────────────────┴────────┬────────┴──────────────────┘          │
│                                     ▼                                      │
│        ViewModels (@HiltViewModel) -> StateFlow<SwrState<T>> + Eventos     │
└─────────────────────────────────────┬──────────────────────────────────────┘
                                      │ contratos (interfaces)
┌─────────────────────────────────────▼──────────────────────────────────────┐
│                             DOMINIO (domain/)                              │
│   Modelos @Serializable inmutables · SwrState<T> · Repositorios abstractos │
└─────────────────────────────────────┬──────────────────────────────────────┘
                                      │ implementaciones (@Singleton)
┌─────────────────────────────────────▼──────────────────────────────────────┐
│                              DATOS (data/)                                 │
│                                                                            │
│  ┌──────────────────────┐  ┌─────────────────────┐  ┌───────────────────┐  │
│  │ Persistencia Local   │  │ Parser Estructural  │  │ Trabajo en Fondo  │  │
│  │ • Room (5 tablas)    │  │ • JsfParser         │  │ • AlertCheckWorker│  │
│  │ • DataStore (tema)   │  │   (PrimeFaces 6.2)  │  │   (HiltWorker,    │  │
│  │ • Cero PII           │  │ • PortalTextFormat. │  │    cada 1 hora)   │  │
│  └──────────┬───────────┘  └──────────┬──────────┘  └─────────┬─────────┘  │
│             └─────────────────────────┼───────────────────────┘            │
│                                       ▼                                    │
│             PortalNetworkClient (OkHttp · 2 Contextos Públicos)            │
│        [1. SearchCookieJar]          [2. IsolatedPortalSession]            │
└───────────────────────────────────────┬────────────────────────────────────┘
                                        ▼
        https://encuentraempleo.trabajo.gob.ec/socioEmpleo-war (Consulta pública)
```

---

## 2. Responsabilidad de cada capa

### Capa de Presentación (`ui/`)
- **Navegación tipada:** `EmpleoNavGraph` utiliza **Navigation Compose con rutas `@Serializable`** (`RouteSplash`, `RouteHome`, `RouteOfferDetail`), evitando strings frágiles y errores de argumentos.
- **Contenedor principal (`HorizontalPager` + `FloatingBottomPill`):** Gestiona las 4 pestañas independientes (*Empleos, Guardados, Alertas y Configuración*), preservando estados de scroll elevados (`privateListState`, `publicListState`, `savedListState`) y ofreciendo scroll-to-top al volver a tocar la pestaña activa.
- **Redirección limpia al portal oficial:** En `OfferDetailScreen`, la acción principal **Abrir oferta** lanza la URL oficial de la vacante en el navegador del dispositivo mediante `Intent.ACTION_VIEW`.
- **Unidirectional Data Flow (UDF):** Los Composables reciben estado inmutable (`StateFlow` observado con `collectAsStateWithLifecycle`) y emiten lambdas puras de intención hacia el ViewModel.

### Capa de Dominio (`domain/`)
- Define los contratos puros (`JobsRepository`, `AlertsRepository`, `PreferencesRepository`) y modelos de negocio `@Serializable` (`OfferSummary`, `OfferDetail`, `SearchFilters`, `SearchCatalogs`, `SearchPageResult`, `PublicInstitution`, `PublicVacancy`, `AlertRule`, `SwrState`).
- Desacopla completamente la UI de detalles de HTML, PrimeFaces, Room o OkHttp.

### Capa de Datos (`data/`)
- **`JobsRepositoryImpl`:** Gestiona búsquedas privadas (con caché SWR en Room), concursos públicos, descarga de bases PDF públicas, resolución de códigos de oferta (`CodeMapEntity`), ofertas guardadas y búsquedas recientes. Serializa el estado JSF con `searchMutex` y `publicMutex`.
- **`AlertsRepositoryImpl`:** Administra reglas de alerta en Room, migración automática de versión de motor (`v1 -> v2`), verificación concurrente segura mediante `checkMutex` y sincronización de totales con la pestaña de Empleos.
- **`PreferencesRepositoryImpl` / `PreferencesStore`:** Persiste únicamente la preferencia de tema oscuro/claro en Jetpack DataStore (cero credenciales, cero datos personales).

### Inyección de Dependencias (`di/AppModules.kt`)
- **`NetworkModule`:** Provee `Json` tolerante (`ignoreUnknownKeys = true`, `isLenient = true`), un único `ConnectionPool` compartido (`keepAlive = 30s`, `HTTP/1.1`), `IsolatedCookieJar` (`@SearchCookieJar`) y los clientes `OkHttpClient` (`@SearchHttpClient` y `@SearchNoRedirectHttpClient`) con timeouts acotados (`connect = 15s`, `write = 15s`, `read = 20s`, `call = 35s`).
- **`DatabaseModule`:** Provee `AppDatabase` (`empleoec_local.db`) y sus 5 DAOs.
- **`RepositoryModule`:** Enlaza interfaces de dominio con sus implementaciones `@Singleton`.

---

## 3. Aislamiento de sesiones HTTP / JSF

El portal público utiliza **JavaServer Faces (JSF) con estado en servidor** (`JSESSIONID` + `javax.faces.ViewState` + cookie de balanceo `NSC_*`). Si dos consultas comparten la misma sesión, una sobrescribe los filtros o el `ViewState` de la otra.

Por ello `PortalNetworkClient` separa el tráfico en **2 contextos públicos independientes**:

```text
1. SearchCookieJar (@SearchHttpClient)
   └── Búsqueda interactiva en primer plano (pestaña Empleos: Privadas y Público)
       Mantiene paginación, provincia activa y catálogos sin interferencias.

2. createIsolatedSearchSession() (IsolatedPortalSession efímera)
   └── Verificación de Alertas (manual o WorkManager) y detalle directo de ofertas.
       Crea un CookieJar limpio por operación, pero REUTILIZA el mismo ConnectionPool
       de OkHttp (vía searchClient.newBuilder().cookieJar(jar).build()) para cero
       sobrecosto de handshakes TLS/TCP.
```

---

## 4. Flujos clave del protocolo PrimeFaces 6.2 (Solo lectura)

### A. Búsqueda privada y cascada de ciudades
1. `GET /paginas/procesos/busquedaOferta.jsf` inicializa `JSESSIONID`, extrae `javax.faces.ViewState`, el ID dinámico del botón **Buscar** y los catálogos (provincias, áreas, remuneraciones).
2. Al seleccionar provincia, un `POST` AJAX actualiza `formBuscaOferta:ciudad_input` devolviendo los cantones en cascada.
3. La búsqueda ejecuta un `POST` con los filtros elegidos, verifica que el portal haya aplicado realmente los filtros (`verifyPrivateSearchFiltersApplied`) y parsea las tarjetas, remuneración, ubicación, días transcurridos (`HACE: X DIAS`) y paginación.

### B. Detalle público de oferta y expiración
- Resuelve el `idOfeLab` desde el `actionId` o `CodeMapDao`, obtiene `verOferta.jsf?idOfeLab=<id>`, agrupa dinámicamente todos los campos en secciones editoriales y valida la fecha de finalización con cierre a las `23:59:59 UTC-5` (hora oficial de Ecuador).

### C. Concursos del sector público y bases PDF
- Consulta instituciones con concursos activos en `ofertaPublica.jsf`, filtra y ordena instituciones con vacantes abiertas (`vacanciesCount > 0`), abre sus vacantes paginadas en `PublicVacanciesBottomSheet` y descarga los documentos oficiales de bases en PDF (`expectBinary = true`) abriéndolos de forma segura mediante `FileProvider` (`PdfOpener`).
