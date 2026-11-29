<div align="center">

<img src="docs/assets/logo.svg" width="96" height="96" alt="EmpleoEC Logo" />

<h1>Empleo<b>EC</b></h1>

<p>
  <strong>Encuentra ofertas de empleo privadas y públicas en Ecuador desde tu teléfono.<br />
  Rápida, minimalista, sin anuncios y sin crear cuentas.</strong>
</p>

<p>
  <a href="https://github.com/anderfeire/EmpleoEC/releases/tag/v1.0.0">
    <img src="https://img.shields.io/github/v/release/anderfreire/EmpleoEC?label=Versi%C3%B3n&color=10A37F&style=flat-square" alt="Última versión" />
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin y Jetpack Compose" />
  <img src="https://img.shields.io/badge/Privacidad-Sin%20cuentas-10A37F?style=flat-square" alt="Sin cuentas ni recolección de datos" />
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/Licencia-MIT-blue?style=flat-square" alt="Licencia MIT" />
  </a>
</p>

<p>
  <a href="https://github.com/anderfreire/EmpleoEC/releases/latest">
    <img src="https://img.shields.io/badge/Descargar%20APK-GitHub%20Releases-10A37F?style=for-the-badge&logo=android&logoColor=white" alt="Descargar APK desde GitHub Releases" />
  </a>
</p>

<p>
  <a href="#capturas">Capturas</a> •
  <a href="#qué-puedes-hacer-con-empleoec">Características</a> •
  <a href="#descarga">Descarga</a> •
  <a href="#privacidad-y-aviso-legal">Privacidad y aviso legal</a> •
  <a href="#para-desarrolladores">Para desarrolladores</a>
</p>

</div>

---

## Capturas

<div align="center">
  <table>
    <tr>
      <td align="center" valign="top" width="50%">
        <img src="docs/assets/mockup-empleos.png" alt="Pantalla de Empleos" width="240" /><br />
        <b>Empleos</b><br />
        <sub>Visualiza todas las ofertas privadas y públicas disponibles</sub>
      </td>
      <td align="center" valign="top" width="50%">
        <img src="docs/assets/mockup-filtros.png" alt="Filtros de búsqueda" width="240" /><br />
        <b>Filtros</b><br />
        <sub>Filtra por provincia, ciudad, área laboral y salario</sub>
      </td>
    </tr>
    <tr>
      <td align="center" valign="top" width="50%">
        <img src="docs/assets/mockup-guardados.png" alt="Ofertas guardadas" width="240" /><br />
        <b>Guardados</b><br />
        <sub>Guarda tus vacantes favoritas para revisarlas sin conexión</sub>
      </td>
      <td align="center" valign="top" width="50%">
        <img src="docs/assets/mockup-alertas.png" alt="Alertas automáticas" width="240" /><br />
        <b>Alertas</b><br />
        <sub>Modo de alertas automáticas con tus propios filtros</sub>
      </td>
    </tr>
  </table>
</div>

---

## ¿Qué puedes hacer con EmpleoEC?

**EmpleoEC** reúne en una experiencia móvil limpia y veloz las vacantes publicadas abiertamente en el portal de empleo del Ecuador (*Encuentra Empleo*), organizada en cuatro secciones claras:

- **Empleos privados y sector público:** Busca por cargo o palabra clave, filtra por provincia, ciudad, área laboral, remuneración, jornada o tipo de contrato, consulta concursos abiertos por institución pública y descarga las bases oficiales en PDF.
- **Guardados sin conexión:** Marca las vacantes que te interesan y revísalas cuando quieras desde la pestaña dedicada de *Guardados*, incluso sin internet.
- **Alertas automáticas:** Crea reglas con tus filtros favoritos y recibe avisos en tu teléfono cuando aparezcan vacantes nuevas, sin tener que repetir la búsqueda manualmente cada día.
- **Apertura directa en el portal oficial:** Al tocar **Abrir oferta** en cualquier vacante, la app te lleva directamente a la publicación oficial en tu navegador para que puedas postular con total seguridad.
- **Modo oscuro y claro:** Interfaz pensada para leer decenas de ofertas cómodamente, sin publicidad ni distracciones.

---

## Descarga

<a href="https://github.com/anderfreire/EmpleoEC/releases/latest">
  <img src="https://img.shields.io/badge/Descargar%20APK-Android%207.0%2B-10A37F?style=for-the-badge&logo=android&logoColor=white" alt="Descargar APK para Android" />
</a>

---

## Privacidad y aviso legal

- **Sin cuentas ni datos personales:** EmpleoEC no solicita registro, cédula, contraseñas, correo ni hoja de vida.
- **Todo se guarda solo en tu teléfono:** Tus ofertas guardadas, búsquedas recientes, alertas y preferencia de tema viven únicamente en tu dispositivo, sin servidores propios, sin analítica y sin rastreadores.
- **Proyecto independiente (sin afiliación oficial):** Esta es una aplicación de código abierto creada con fines educativos y de portafolio. **No está afiliada ni respaldada por el Ministerio del Trabajo del Ecuador**. Consulta únicamente ofertas de acceso público abierto y redirige siempre al sitio oficial para cualquier trámite o postulación.

---

## Para desarrolladores

EmpleoEC está construida con **Kotlin**, **Jetpack Compose (Material 3)**, **Clean Architecture + MVVM**, **Hilt**, **Room**, **DataStore**, **OkHttp** y **WorkManager** (`minSdk 24` / `targetSdk 36`).

<details>
<summary><strong>Compilación, pruebas y documentación técnica</strong></summary>

### Comandos rápidos

```bash
# Ejecutar la suite de pruebas unitarias JVM y Robolectric
gradle :app:testDebugUnitTest

# Compilar el APK de depuración
gradle :app:assembleDebug
```

### Documentación modular

- [Arquitectura e integración pública](docs/architecture.md)
- [Filosofía de código, privacidad y pruebas](docs/code-philosophy.md)
- [Filosofía de diseño y experiencia de usuario](docs/design-philosophy.md)
- [Rendimiento y arquitectura Local-First](docs/performance-local-first.md)
- [Motor de Alertas v2](docs/alerts-engine.md)
- [Registro de cambios (Changelog)](docs/changelog.md)

</details>

---

## Licencia

Distribuido bajo la **[Licencia MIT](LICENSE)**. Puedes explorar, estudiar y reutilizar el código respetando los términos de la licencia.
