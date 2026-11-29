package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.PortalTextFormatter
import com.example.domain.model.OfferSummary
import com.example.ui.theme.LocalEmpleoColors
import com.example.ui.theme.LucideIcons

/**
 * Editorial minimal card: maximum 4 data points (Company, Title max 2 lines,
 * Emerald Salary Pill, City + Days ago) + Bookmark button.
 */
@Composable
fun OfferCard(
    offer: OfferSummary,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalEmpleoColors.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 14.dp)
            .testTag("offer_card_${offer.code.ifBlank { offer.index }}")
    ) {
        // 1. Company + Bookmark (48dp touch target, optically aligned with header)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = offer.company,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleSave()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("bookmark_button_${offer.code.ifBlank { offer.index }}")
            ) {
                Icon(
                    imageVector = if (isSaved) LucideIcons.BookmarkFilled else LucideIcons.Bookmark,
                    contentDescription = if (isSaved) "Quitar de guardados" else "Guardar oferta",
                    tint = if (isSaved) colors.emerald else colors.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        // 2. Title (max 2 lines, uppercase)
        Text(
            text = PortalTextFormatter.toDisplayUppercase(offer.title),
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 10.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Emerald Salary Pill (pure remuneration only)
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.emeraldSoft)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = offer.salaryRange.ifBlank { "A convenir" },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.emerald,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 4. Location (Provincia - Cantón) + Days ago
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = LucideIcons.MapPin,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = offer.location.ifBlank { "Ecuador" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            offer.daysAgo?.let { days ->
                Spacer(modifier = Modifier.width(12.dp))
                val label = when (days) {
                    0 -> "Hoy"
                    1 -> "Hace 1 día"
                    else -> "Hace $days días"
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
