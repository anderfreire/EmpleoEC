package com.example.ui.screens.jobs

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.Brand
import com.example.core.PortalTextFormatter
import com.example.domain.model.OfferDetail
import com.example.domain.model.OfferSummary
import com.example.domain.model.SwrState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.OfferSkeletonList
import com.example.ui.theme.LocalEmpleoColors
import com.example.ui.theme.LucideIcons
import java.text.Normalizer

internal data class OfferDetailSection(
    val title: String,
    val icon: ImageVector,
    val fields: List<Pair<String, String>>
)

internal fun groupOfferDetailFields(fields: Map<String, String>): List<OfferDetailSection> {
    val conditions = mutableListOf<Pair<String, String>>()
    val profile = mutableListOf<Pair<String, String>>()
    val functions = mutableListOf<Pair<String, String>>()
    val others = mutableListOf<Pair<String, String>>()

    fields.forEach { (rawLabel, value) ->
        val normalized = normalizeLabelForGrouping(rawLabel)
        val entry = rawLabel to value
        when {
            normalized.containsAny(
                "actividad",
                "conocimiento",
                "informacion adicional",
                "descripci",
                "observaci",
                "funcion",
                "responsabilidad"
            ) -> functions.add(entry)

            normalized.containsAny(
                "instrucci",
                "area de estudios",
                "experiencia",
                "capacitaci",
                "certificaci",
                "idioma",
                "licencia",
                "formacion",
                "titulo",
                "area "
            ) -> profile.add(entry)

            normalized.containsAny(
                "cargo",
                "contrato",
                "remuneraci",
                "jornada",
                "numero de cargos",
                "ciudad",
                "parroquia",
                "sector",
                "fecha",
                "codigo",
                "provincia",
                "canton",
                "sueldo",
                "salario",
                "vacante"
            ) -> conditions.add(entry)

            else -> others.add(entry)
        }
    }

    return buildList {
        if (conditions.isNotEmpty()) {
            add(OfferDetailSection("Condiciones laborales", LucideIcons.Briefcase, conditions))
        }
        if (profile.isNotEmpty()) {
            add(OfferDetailSection("Perfil y requisitos", LucideIcons.User, profile))
        }
        if (functions.isNotEmpty()) {
            add(OfferDetailSection("Funciones y detalles del puesto", LucideIcons.FileText, functions))
        }
        if (others.isNotEmpty()) {
            add(OfferDetailSection("Otros datos del portal", LucideIcons.CheckSquare, others))
        }
    }
}

private fun normalizeLabelForGrouping(label: String): String {
    val decomposed = Normalizer.normalize(label, Normalizer.Form.NFD)
    return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase()
        .trim()
}

private fun String.containsAny(vararg keywords: String): Boolean {
    return keywords.any { this.contains(it) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfferDetailScreen(
    summary: OfferSummary,
    detailState: SwrState<OfferDetail>,
    isSaved: Boolean,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onRetry: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = LocalEmpleoColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val detailData = (detailState as? SwrState.Data)?.value

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = LucideIcons.ArrowLeft,
                            contentDescription = "Volver",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.control)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = summary.code.ifBlank { "Detalle de oferta" },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleSave()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("detail_save_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) LucideIcons.BookmarkFilled else LucideIcons.Bookmark,
                            contentDescription = if (isSaved) "Quitar de guardados" else "Guardar oferta",
                            tint = if (isSaved) colors.emerald else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (detailData != null && detailData.active) {
                val rawUrl = detailData.url.trim()
                val targetUrl = when {
                    rawUrl.startsWith("https://", ignoreCase = true) ||
                        rawUrl.startsWith("http://", ignoreCase = true) -> rawUrl
                    detailData.idOfeLab.isNotBlank() ->
                        "${Brand.BASE_URL}/paginas/ofertas/verOferta.jsf?idOfeLab=${detailData.idOfeLab}"
                    else -> Brand.BASE_URL
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.card)
                ) {
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                                    context.startActivity(intent)
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("open_offer_button")
                        ) {
                            Icon(
                                imageVector = LucideIcons.ExternalLink,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Abrir oferta",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero header card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                        .padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Building2,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = summary.company.ifBlank { "Empresa confidencial" },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = PortalTextFormatter.toDisplayUppercase(summary.title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 30.sp
                        ),
                        color = colors.textPrimary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.emeraldSoft)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = summary.salaryRange.ifBlank { "A convenir" },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.emerald
                            )
                        }

                        if (summary.location.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.control)
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = LucideIcons.MapPin,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = summary.location,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        if (detailData != null && detailData.expired) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.dangerSoft)
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Clock,
                                    contentDescription = null,
                                    tint = colors.danger,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Oferta finalizada",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.danger
                                )
                            }
                        }
                    }
                }

                when (detailState) {
                    is SwrState.Loading -> OfferSkeletonList(count = 3)
                    is SwrState.Error -> ErrorStateView(
                        message = detailState.message,
                        isNetworkError = detailState.isNetworkError,
                        onRetry = onRetry
                    )

                    is SwrState.Data -> {
                        val sections = remember(detailState.value.fields) {
                            groupOfferDetailFields(detailState.value.fields)
                        }
                        sections.forEach { section ->
                            OfferDetailSectionCard(section = section)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun OfferDetailSectionCard(section: OfferDetailSection) {
    val colors = LocalEmpleoColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.emeraldSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = section.icon,
                    contentDescription = null,
                    tint = colors.emerald,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
        }

        HorizontalDivider(thickness = 1.dp, color = colors.border)

        section.fields.forEachIndexed { index, (label, value) ->
            val isUnspecified = value.equals("No especificado", ignoreCase = true)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = value,
                    style = if (isUnspecified) {
                        MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic)
                    } else {
                        MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp)
                    },
                    color = if (isUnspecified) {
                        colors.textSecondary.copy(alpha = 0.78f)
                    } else {
                        colors.textPrimary
                    }
                )
            }
            if (index < section.fields.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = colors.border
                )
            }
        }
    }
}
