# Filosofía de Diseño y Experiencia de Usuario

El lenguaje visual de **EmpleoEC** transforma un portal institucional denso en una experiencia móvil **serena, moderna, rápida de escanear y libre de ruido visual**.

---

## 1. Principios rectores de diseño

1. **Dark-First Minimalista (con soporte Light nativo):**
   El modo oscuro grafito profundo es el predeterminado para reducir la fatiga visual al explorar decenas de vacantes, ofreciendo además un modo claro de alto contraste con los mismos tokens semánticos.
2. **Arquitectura de información en 4 pestañas claras:**
   - **Empleos:** Selector segmentado limpio de 2 opciones (*Privadas* y *Público*) con barra de búsqueda flotante, filtros en cascada y carga progresiva.
   - **Guardados:** Espacio dedicado para revisar y gestionar tus vacantes favoritas offline.
   - **Alertas:** Reglas automáticas numeradas (`Alerta 1`, `Alerta 2`, ...) con salto directo a **Empleos** y todos los filtros aplicados en un toque.
   - **Configuración:** Preferencias locales, limpieza de caché, acceso al portal oficial y transparencia legal/privacidad.
3. **Jerarquía editorial en tarjetas y detalle:**
   - Cada `OfferCard` muestra como máximo 4 datos esenciales (empresa, cargo en mayúsculas de hasta 2 líneas, píldora salarial esmeralda y ubicación + antigüedad) más el botón de guardado rápido.
   - `OfferDetailScreen` agrupa los campos del portal en tarjetas temáticas claras (*Condiciones laborales, Perfil y requisitos, Funciones y detalles*) con una única acción fija inferior: **Abrir oferta** hacia el navegador oficial.
4. **Transiciones sin fricción ni destellos:**
   - Animaciones suaves en `SegmentedPillControl` y `FloatingBottomPill` usando colores alfa del mismo tono (`copy(alpha = 0f)` en lugar de `Color.Transparent`) para eliminar parpadeos oscuros en modo claro.
   - Estados vacíos y de error centrados ópticamente respetando el margen inferior de la píldora flotante.

---

## 2. Sistema de color (Tokens semánticos)

Todos los Composables consumen colores exclusivamente a través de `LocalEmpleoColors.current` y `MaterialTheme.colorScheme` (nunca hexadecimales hardcodeados en pantallas).

| Token semántico | Modo Oscuro (Default) | Modo Claro | Uso principal |
| :--- | :--- | :--- | :--- |
| `background` | `#0D0D0F` (Grafito profundo) | `#F7F8FA` (Gris papel) | Lienzo base de pantallas |
| `card` | `#17171A` | `#FFFFFF` | Tarjetas de ofertas, alertas y ajustes |
| `control` | `#212126` | `#EEF0F4` | Campos de texto, chips, botones secundarios y filas |
| `border` | `rgba(255,255,255, 8%)` | `rgba(15,23,42, 8%)` | Separadores sutiles de 0.5–1dp sin ruido visual |
| `textPrimary` | `#F4F4F5` | `#0F172A` | Títulos, cargos y valores principales |
| `textSecondary` | `#9CA3AF` | `#64748B` | Metadatos, subtítulos, etiquetas y placeholders |
| `emerald` (Acento) | `#10A37F` | `#10A37F` | CTA principal (*Abrir oferta*), estados activos, marcadores y chips |
| `emeraldSoft` | `rgba(16,163,127, 14%)` | `rgba(16,163,127, 14%)` | Fondos de píldoras salariales, badges y pestaña activa |
| `danger` | `#EF4444` | `#EF4444` | Acciones destructivas (Eliminar alerta), ofertas finalizadas y errores |
| `warning` | `#F59E0B` | `#F59E0B` | Avisos preventivos y estados intermedios |
| `glassPill` | `rgba(23,23,26, 80%)` | `rgba(255,255,255, 90%)` | Barra flotante inferior (`FloatingBottomPill`) |

---

## 3. Tipografía tripartita (`Type.kt`)

Las fuentes se empaquetan localmente en `res/font/*.ttf` (sin dependencia de Google Play Services ni descargas en tiempo de ejecución):

| Familia | Rol visual | Estilos donde aplica |
| :--- | :--- | :--- |
| **Plus Jakarta Sans** | Identidad y jerarquía estructural | `headlineLarge` (26sp Bold), `headlineSmall` (20sp SemiBold), `titleMedium` (16sp SemiBold) |
| **Inter** | Lectura prolongada y controles | `titleSmall` (14sp), `bodyLarge` (15sp), `bodyMedium` (13sp), `labelMedium` (12sp) |
| **JetBrains Mono** | Precisión técnica y códigos | `labelSmall` (11sp) — códigos `OFERTA-XXXXX`, badges numéricos y rangos salariales |

---

## 4. Geometría, ritmo espacial e iconografía

- **Retícula de 8dp:** Márgenes laterales consistentes de `16.dp`, separación vertical de `10–14.dp` entre tarjetas y padding interno de `14–16.dp`.
- **Encabezados alineados en las 4 pestañas:** Todas las pantallas raíz comparten `10.dp` de margen superior tras `WindowInsets.statusBars` y tipografía `headlineLarge`.
- **Radios coherentes:**
  - Tarjetas contenedoras: `18–20.dp`
  - Controles, campos y sub-elementos: `10–14.dp`
  - Botones primarios, badges y barra flotante: `999.dp` (pill)
- **Iconografía (`LucideIcons`):** Trazos vectoriales uniformes en toda la app (maletín, marcador, campana, engranaje, lupa, filtros, enlace externo, escudo de privacidad), sin mezclar estilos gráficos.
- **Navegación Edge-to-Edge:** Uso obligatorio de `enableEdgeToEdge()` con respeto estricto de `WindowInsets.statusBars` y `WindowInsets.navigationBars` y splash unificado sin doble ícono en Android 12+.

---

## 5. Accesibilidad y diseño adaptable

- **Áreas táctiles mínimas:** Todos los botones, iconos accionables y filas interactivas cumplen con un mínimo de **`48.dp`** de tamaño táctil.
- **Lectores de pantalla (TalkBack):** Cada `IconButton` e ícono funcional declara `contentDescription` significativo en español.
- **Ancho fluido para pantallas grandes:** Los contenedores principales usan `fillMaxWidth()` con `Modifier.widthIn(max = 600.dp)` centrado horizontalmente, manteniendo una lectura cómoda en tablets y plegables.
- **Feedback claro y no intrusivo:**
  - *Skeleton loaders* (`OfferSkeletonList`) durante cargas iniciales y carga de páginas siguientes.
  - Indicador lineal superior (`LinearProgressIndicator`) de `2.dp` durante revalidaciones SWR sin bloquear la lectura.
  - Estados vacíos y de error dedicados (`EmptyStateView`, `ErrorStateView`) siempre con acción útil.
