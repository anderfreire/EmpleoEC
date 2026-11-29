package com.example.ui.screens.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.OfferSummary
import com.example.ui.components.EmptyStateView
import com.example.ui.components.OfferCard
import com.example.ui.theme.LocalEmpleoColors
import com.example.ui.theme.LucideIcons

@Composable
fun SavedScreen(
    savedOffers: List<OfferSummary>,
    listState: LazyListState = rememberLazyListState(),
    onOpenOffer: (OfferSummary) -> Unit,
    onToggleSaveOffer: (OfferSummary) -> Unit,
    onExploreJobs: () -> Unit
) {
    val colors = LocalEmpleoColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("saved_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Guardados",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )

                if (savedOffers.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.emeraldSoft)
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (savedOffers.size == 1) {
                                "1 oferta"
                            } else {
                                "${savedOffers.size} ofertas"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.emerald
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (savedOffers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = LucideIcons.Bookmark,
                        title = "Aún no tienes ofertas guardadas",
                        subtitle = "Guarda vacantes interesantes para consultarlas más tarde, incluso sin conexión.",
                        actionLabel = "Explorar empleos",
                        onAction = onExploreJobs
                    )
                }
            } else {
                Text(
                    text = "Almacenadas localmente en tu dispositivo",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(
                        items = savedOffers,
                        key = { it.code.ifBlank { "${it.company}_${it.title}" } }
                    ) { offer ->
                        OfferCard(
                            offer = offer,
                            isSaved = true,
                            onClick = { onOpenOffer(offer) },
                            onToggleSave = { onToggleSaveOffer(offer) }
                        )
                    }
                }
            }
        }
    }
}
