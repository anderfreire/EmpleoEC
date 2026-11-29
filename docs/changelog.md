# Registro de Cambios (Changelog)

Este archivo documenta las principales evoluciones, correcciones técnicas y pruebas de regresión de **EmpleoEC**.

---

## 2026-11-23 — Edición Pública Open Source (Solo lectura, 4 pestañas independientes y Privacidad 100 % local)

- **Motivación:** Preparar **EmpleoEC** para su publicación abierta en GitHub y portafolio profesional garantizando cumplimiento estricto de minimización de datos (LOPDP) y claridad jurídica (cero recolección de datos personales, cero autenticación de terceros, redirección transparente al portal oficial).
- **Cambios arquitectónicos y de privacidad:**
  - Eliminación integral de todos los módulos que manipulaban sesiones autenticadas o datos personales (inicio de sesión, cifrado de credenciales, Postulaciones, asistente de postulación, Hoja de Vida de 11 secciones, descarga de CV en PDF y selector de avatar).
  - `PreferencesStore` y `PreferencesRepository` reducidos exclusivamente a la preferencia local de tema oscuro/claro (`android:allowBackup="false"` en `AndroidManifest.xml`).
  - `PortalNetworkClient` y `AppModules` simplificados a **2 contextos públicos** (`SearchCookieJar` e `IsolatedPortalSession`), comentando dependencias ociosas (`coil.compose`) para optimizar el tamaño del APK.
- **Cambios de navegación y UX:**
  - Reorganización en **4 pestañas independientes** en `FloatingBottomPill`: **Empleos** (2 segmentos: *Privadas* y *Público*), **Guardados** (nueva pantalla dedicada con estado vacío editorial y contador de vacantes offline), **Alertas** (motor v2 intacto) y **Configuración** (identidad local, tema oscuro/claro, limpieza de caché y búsquedas, acceso al portal oficial y bloque completo de **Legal y Privacidad**).
  - En `OfferDetailScreen`, el botón principal fijo pasó a ser **Abrir oferta** (con ícono de enlace externo), redirigiendo directamente a la publicación oficial en el navegador del dispositivo.
- **Higiene del repositorio y documentación:**
  - Agregada licencia **MIT** (`LICENSE`), eliminados binarios precompilados y archivos internos residuales, y actualizados `README.md` y toda la documentación modular en `docs/`.
- **Verificación:** Compilación limpia y suite completa de pruebas unitarias JVM y Robolectric aprobada.

---

## 2026-11-22 — Resiliencia de red, transporte OkHttp cancelable y control de caducidad JSF/NetScaler

- **Causas raíz corregidas:**
  - Desfase entre `JSESSIONID` y cookie de balanceo `NSC_*` tras periodos de inactividad.
  - Llamadas bloqueantes de OkHttp que ignoraban la cancelación de corrutinas y retenían `Mutex` durante timeouts.
  - Pools de conexión múltiples sin `callTimeout` ni limpieza tras reposo prolongado del dispositivo.
  - Llamadas concurrentes redundantes a catálogos en arranque en frío.
- **Soluciones aplicadas:**
  - Unificación sobre un único `ConnectionPool` (`keepAlive` de 30s, `HTTP/1.1`, `callTimeout` acotado), ejecución asíncrona cancelable (`suspendCancellableCoroutine` + `call.cancel()`) y desalojo de sockets ociosos al reanudar tras >90s.
  - Control proactivo de frescura en `IsolatedCookieJar` (`> 20 min` o pérdida de `NSC_*`) y propagación segura de `CancellationException` (`runCatchingNonCancellation`).
  - Caché de catálogos de 24h con doble comprobación bajo `searchMutex` y salida rápida sin red en `AlertCheckWorker` cuando no hay reglas activas.
- **Pruebas añadidas:** Suite completa `NetworkResilienceTest`.

---

## 2026-11-22 — Pulido visual, tipografía, splash Android 12+ e ícono adaptativo

- **Identidad y Splash:** Adopción del isotipo vectorial (`EmpleoVectorIsotipo`) como ícono adaptativo, monocromático (Material You) y mipmaps raster; eliminación del doble ícono de arranque en Android 12+ (`windowSplashScreenAnimatedIcon` transparente + `setOnExitAnimationListener`).
- **Tipografía y contraste:** Habilitación de síntesis real de negrita en `PlusJakartaFamily` para el título **EmpleoEC**; títulos de vacantes en mayúsculas con `Locale("es", "EC")` (`PortalTextFormatter.toDisplayUppercase()`).
- **Transiciones y bordes:** Eliminación del destello oscuro en `SegmentedPillControl` y `FloatingBottomPill` en modo claro usando `copy(alpha = 0f)`; corrección de opacidad en divisores (`colors.border` al 8% sin sobreescribir alfa); chip directo **Quitar filtros** en el encabezado de Empleos; alineación vertical de estados vacíos y encabezados en todas las pestañas.

---

## 2026-11-22 — Motor de Alertas v2, parser robusto de ofertas y documentación base

- Implementación de sesiones JSF aisladas para alertas, validación de filtros aplicados (`verifyPrivateSearchFiltersApplied`), guardia de recencia en zona horaria de Ecuador (`UTC-5`) y escáner XML lineal O(N) con soporte de CDATA dividido (`]]]]><![CDATA[>`).
- Separación limpia de salario y ubicación en variantes del portal (`JsfParser.parsePrivateSearchResult`), agrupación temática de campos en `OfferDetailScreen` y creación de la documentación modular en `docs/`.
