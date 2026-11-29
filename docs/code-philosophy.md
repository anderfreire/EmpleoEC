# Filosofía de Código, Privacidad y Calidad

El código de **EmpleoEC** está diseñado alrededor de cinco principios prácticos: **integración real de solo lectura**, **privacidad por diseño (cero PII)**, **resiliencia ante HTML legacy**, **modularidad mantenible** y **verificación determinista**.

---

## 1. Integración real, cero simulaciones

- **Sin datos falsos ni respuestas simuladas:** Cada búsqueda privada, filtro en cascada, concurso público, descarga de bases PDF y alerta ejecuta llamadas HTTP/AJAX reales contra las páginas públicas de `encuentraempleo.trabajo.gob.ec`.
- **Sin botones muertos:** Cada acción visible tiene respaldo real; cuando una operación pertenece al ámbito autenticado del portal (como postular o gestionar hoja de vida), la app redirige de forma transparente al navegador oficial mediante **Abrir oferta**.
- **Errores honestos y accionables:** `PortalErrorFormatter` traduce timeouts, caídas DNS y códigos HTTP a mensajes claros en español sin corromper la caché local ni mostrar falsos estados vacíos.

---

## 2. Privacidad y minimización de datos por defecto (LOPDP)

### Cero datos personales (Zero PII)
- **Sin cuentas ni credenciales:** La app no solicita ni almacena cédula, contraseñas, nombres, correos, teléfonos, hoja de vida ni fotografías de perfil.
- **Sin copias de seguridad automáticas en la nube:** `AndroidManifest.xml` declara `android:allowBackup="false"`, evitando que el sistema operativo replique datos locales de la aplicación en servicios externos.
- **Almacenamiento estrictamente local:** Solo se guardan en el dispositivo las ofertas marcadas como guardadas, búsquedas recientes, reglas de alertas configuradas por el usuario, caché temporal de resultados públicos y la preferencia de tema claro/oscuro.

### Higiene del repositorio y permisos mínimos
- **Cero secretos ni datos reales en el repositorio:** Las pruebas unitarias emplean únicamente fixtures HTML/XML sintéticos.
- **Permisos de mínimo privilegio:**
  - `INTERNET` y `ACCESS_NETWORK_STATE` (instalación).
  - `POST_NOTIFICATIONS` (solicitado en tiempo de ejecución en Android 13+ únicamente si el usuario activa notificaciones de alertas).
  - **Cero permisos de almacenamiento o galería.**

---

## 3. Resiliencia ante HTML legacy (PrimeFaces 6.2)

Integrarse con un portal JSF gubernamental exige defensas explícitas frente a HTML irregular:

1. **Escaneo estructural y lineal O(N):**
   - `JsfParser.extractAllUpdates()` y `unwrapXmlCdata()` analizan `<partial-response>` en tiempo lineal, uniendo bloques CDATA divididos (`]]]]><![CDATA[>`) y tolerando atributos adicionales en `<update>`.
   - Detección explícita de errores JSF (`<error-name>`, `<error-message>`, `ViewExpiredException`) y de reinicios silenciosos de filtros (`verifyPrivateSearchFiltersApplied`).
2. **Saneamiento de texto del portal (`PortalTextFormatter` & `JsfParser`):**
   - Decodificación completa de entidades HTML nombradas (`&aacute;`, `&ntilde;`, `&nbsp;`, etc.) y numéricas (`&#...;`, `&#x...;`).
   - Normalización de textos en MAYÚSCULAS preservando acentos y siglas (`PortalTextFormatter`), reparación defensiva de registros en caché y presentación limpia de rangos salariales y ubicaciones.
3. **Zona horaria oficial (`PortalDateUtils`):**
   - Todas las validaciones de vigencia y recencia respetan la zona horaria oficial de Ecuador (`America/Guayaquil`, `UTC-5`), considerando el cierre de ofertas a las `23:59:59 UTC-5`.

---

## 4. Concurrencia segura y arquitectura limpia

- **Estados sellados explícitos:** Toda carga asíncrona usa `sealed interface SwrState<out T>` (`Loading`, `Data(value, isRevalidating, fromCache)`, `Error(message, isNetworkError)`), eliminando combinaciones ambiguas de múltiples booleanos.
- **Cancelación cooperativa real en red:** `PortalNetworkClient` ejecuta OkHttp de forma asíncrona con `suspendCancellableCoroutine` + `invokeOnCancellation { call.cancel() }` y protege todas las corrutinas con `runCatchingNonCancellation`, evitando que peticiones lentas retengan un `Mutex` tras cancelar la vista o cambiar de filtro.
- **Control de sesiones JSF/NetScaler:** `IsolatedCookieJar` monitoriza la inactividad (`> 20 min`) y la caducidad de la cookie de balanceo `NSC_*` para renovar sesiones proactivamente sin quedar atascado con un `JSESSIONID` huérfano.
- **Identificadores de prueba y accesibilidad:** Los elementos interactivos primarios exponen `Modifier.testTag("snake_case")` y `contentDescription` descriptivos.

---

## 5. Estrategia de pruebas

EmpleoEC prioriza **pruebas unitarias JVM y Robolectric rápidas y deterministas** sobre la lógica crítica de parsing, fechas, alertas y resiliencia de red:

- **`JsfParserTest`:** Validación de parseo de ofertas privadas y variantes del portal, saneamiento de texto heredado, deduplicación de paginación, detalle de oferta y agrupación por secciones, detección de botón `Buscar`/paginación, verificación de filtros aplicados, expiración UTC-5, guardia de recencia de alertas (`isOfferEligibleAsNew`), extracción XML O(N) con CDATA dividido y detección de errores JSF/growl.
- **`NetworkResilienceTest`:** Verificación de caducidad de `IsolatedCookieJar` (TTL + cookie `NSC_*`), propagación estricta de `CancellationException`, traducción de errores en `PortalErrorFormatter`, cancelación inmediata de sockets bloqueados (`ServerSocket`), deduplicación concurrente de `getCatalogs()` y lectura offline de detalles cacheados sin llamadas extra de red.
- **`ExampleUnitTest` / `ExampleRobolectricTest`:** Verificación base del entorno JVM y recursos de Android con Robolectric.

Ejecución rápida:

```bash
gradle :app:testDebugUnitTest
```
