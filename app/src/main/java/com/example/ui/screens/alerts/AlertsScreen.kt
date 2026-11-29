package com.example.ui.screens.alerts

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.PortalDateUtils
import com.example.domain.model.AlertRule
import com.example.domain.model.OfferSummary
import com.example.domain.model.SearchCatalogs
import com.example.domain.model.SearchFilters
import com.example.domain.model.SelectOption
import com.example.ui.components.EmptyStateView
import com.example.ui.screens.jobs.SelectDropdownField
import com.example.ui.theme.LocalEmpleoColors
import com.example.ui.theme.LucideIcons
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    alerts: List<AlertRule>,
    catalogs: SearchCatalogs,
    cities: List<SelectOption>,
    loadingCities: Boolean,
    isCheckingNow: Boolean,
    statusBanner: String?,
    onProvinceChanged: (String) -> Unit,
    onResetCities: () -> Unit,
    onCreateRule: (filters: SearchFilters) -> Unit,
    onToggleRule: (id: String, enabled: Boolean) -> Unit,
    onDeleteRule: (id: String) -> Unit,
    onMarkRead: (id: String) -> Unit,
    onCheckNow: () -> Unit,
    onOpenAlertInJobs: (AlertRule) -> Unit,
    onOpenOffer: (OfferSummary) -> Unit,
    onDismissBanner: () -> Unit
) {
    val colors = LocalEmpleoColors.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val pullRefreshState = rememberPullToRefreshState()
    var showCreateSheet by remember { mutableStateOf(false) }

    LaunchedEffect(isCheckingNow) {
        if (!isCheckingNow && pullRefreshState.distanceFraction > 0f) {
            pullRefreshState.animateToHidden()
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )

    fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Alertas",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )

                if (!statusBanner.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.emeraldSoft)
                            .clickable(onClick = onDismissBanner)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.emerald,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = LucideIcons.X,
                            contentDescription = "Cerrar",
                            tint = colors.emerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                PullToRefreshBox(
                    isRefreshing = isCheckingNow,
                    onRefresh = {
                        if (alerts.isNotEmpty()) {
                            onCheckNow()
                        } else {
                            coroutineScope.launch { pullRefreshState.animateToHidden() }
                        }
                    },
                    state = pullRefreshState,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullRefreshState,
                            isRefreshing = isCheckingNow,
                            containerColor = colors.card,
                            color = colors.emerald,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (alerts.isEmpty()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 120.dp)
                        ) {
                            item {
                                Box(
                                    modifier = Modifier.fillParentMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateView(
                                        icon = LucideIcons.Bell,
                                        title = "Sin alertas configuradas",
                                        subtitle = "Toca el botón + para crear una regla y revisaremos nuevas vacantes cada hora sin molestar si no hay cambios."
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 160.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(alerts, key = { it.id }) { rule ->
                                AlertRuleCard(
                                    rule = rule,
                                    onClickCard = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenAlertInJobs(rule)
                                    },
                                    onToggle = { enabled ->
                                        if (enabled) requestNotifPermissionIfNeeded()
                                        onToggleRule(rule.id, enabled)
                                    },
                                    onDelete = { onDeleteRule(rule.id) },
                                    onMarkRead = { onMarkRead(rule.id) },
                                    onOpenOffer = onOpenOffer
                                )
                            }
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    requestNotifPermissionIfNeeded()
                    onResetCities()
                    showCreateSheet = true
                },
                shape = CircleShape,
                containerColor = colors.emerald,
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 6.dp,
                    pressedElevation = 10.dp
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 20.dp, bottom = 92.dp)
                    .size(56.dp)
                    .testTag("new_alert_button")
            ) {
                Icon(
                    imageVector = LucideIcons.Plus,
                    contentDescription = "Nueva alerta",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }

    if (showCreateSheet) {
        CreateAlertBottomSheet(
            catalogs = catalogs,
            cities = cities,
            loadingCities = loadingCities,
            onProvinceChanged = onProvinceChanged,
            onCreate = { filters ->
                onCreateRule(filters)
                showCreateSheet = false
            },
            onDismiss = { showCreateSheet = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertRuleCard(
    rule: AlertRule,
    onClickCard: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onMarkRead: () -> Unit,
    onOpenOffer: (OfferSummary) -> Unit
) {
    val colors = LocalEmpleoColors.current
    var expanded by remember(rule.id, rule.unreadOffers.size) {
        mutableStateOf(rule.unreadOffers.isNotEmpty())
    }

    val defaultLabels = remember { setOf("Todas", "Todos", "Cualquiera", "Seleccione") }
    val provinciaLabel = rule.labels["provincia"]?.takeIf { it.isNotBlank() && it !in defaultLabels }
    val ciudadLabel = rule.labels["ciudad"]?.takeIf { it.isNotBlank() && it !in defaultLabels }
    val locationLabel = when {
        provinciaLabel != null && ciudadLabel != null -> "$provinciaLabel · $ciudadLabel"
        provinciaLabel != null -> provinciaLabel
        ciudadLabel != null -> ciudadLabel
        else -> null
    }
    val areaLabel = rule.labels["area"]?.takeIf { it.isNotBlank() && it !in defaultLabels }
    val salaryLabel = rule.labels["remuneracion"]?.takeIf { it.isNotBlank() && it !in defaultLabels }
    val keywordLabel = rule.filters.vacante.takeIf { it.isNotBlank() }

    val hasAnyFilter = keywordLabel != null || locationLabel != null || areaLabel != null || salaryLabel != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClickCard)
            .testTag("alert_card_${rule.id}")
    ) {
        // Structured Header: Bell badge + Title/status + Switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (rule.enabled) colors.emeraldSoft else colors.control),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = LucideIcons.Bell,
                    contentDescription = null,
                    tint = if (rule.enabled) colors.emerald else colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (rule.enabled) {
                        "${rule.lastTotal} vacantes activas"
                    } else {
                        "Pausada · ${rule.lastTotal} vacantes activas"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rule.enabled) colors.emerald else colors.textSecondary
                )
            }

            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = colors.emerald,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.control
                )
            )
        }

        // Filter Chips Section
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!hasAnyFilter) {
                AlertFilterChip(
                    icon = LucideIcons.Briefcase,
                    text = "Todas las ofertas nuevas"
                )
            } else {
                keywordLabel?.let {
                    AlertFilterChip(icon = LucideIcons.Search, text = it)
                }
                locationLabel?.let {
                    AlertFilterChip(icon = LucideIcons.MapPin, text = it)
                }
                areaLabel?.let {
                    AlertFilterChip(icon = LucideIcons.Briefcase, text = it)
                }
                salaryLabel?.let {
                    AlertFilterChip(
                        icon = null,
                        text = it,
                        highlighted = true
                    )
                }
            }
        }

        // New Unread Matches Section (when new jobs are discovered)
        if (rule.unreadOffers.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.emeraldSoft)
                        .clickable { expanded = !expanded }
                        .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (rule.unreadOffers.size == 1) {
                            "1 vacante nueva encontrada"
                        } else {
                            "${rule.unreadOffers.size} vacantes nuevas encontradas"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.emerald,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onMarkRead,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Marcar leídas",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.emerald
                        )
                    }
                }

                AnimatedVisibility(visible = expanded) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rule.unreadOffers.forEach { offer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.control)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onOpenOffer(offer) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = offer.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = listOfNotNull(
                                            offer.company.takeIf { it.isNotBlank() },
                                            offer.salaryRange.takeIf { it.isNotBlank() }
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = LucideIcons.ChevronRight,
                                    contentDescription = "Ver detalle de oferta",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = colors.border
        )

        // Footer bar: last check timestamp + Ver en empleos hint + Delete
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = LucideIcons.Clock,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = PortalDateUtils.formatTimestamp(rule.lastCheckedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(
                        text = "Ver empleos",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.emerald
                    )
                    Icon(
                        imageVector = LucideIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.emerald,
                        modifier = Modifier.size(14.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("delete_alert_${rule.id}")
                ) {
                    Icon(
                        imageVector = LucideIcons.Trash2,
                        contentDescription = "Eliminar alerta",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertFilterChip(
    icon: ImageVector?,
    text: String,
    highlighted: Boolean = false
) {
    val colors = LocalEmpleoColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (highlighted) colors.emeraldSoft else colors.control)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) colors.emerald else colors.textSecondary,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (highlighted) colors.emerald else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateAlertBottomSheet(
    catalogs: SearchCatalogs,
    cities: List<SelectOption>,
    loadingCities: Boolean,
    onProvinceChanged: (String) -> Unit,
    onCreate: (filters: SearchFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalEmpleoColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var vacante by remember { mutableStateOf("") }
    var provincia by remember { mutableStateOf("-1") }
    var ciudad by remember { mutableStateOf("-1") }
    var area by remember { mutableStateOf("-1") }
    var remuneracion by remember { mutableStateOf("-1") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.textSecondary.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Nueva regla de alerta",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.emerald,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.control,
                unfocusedContainerColor = colors.control,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.emerald
            )

            OutlinedTextField(
                value = vacante,
                onValueChange = { vacante = it },
                label = { Text("Cargo o palabra clave") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            SelectDropdownField(
                label = "Provincia",
                selectedValue = provincia,
                options = catalogs.provinces.ifEmpty { listOf(SelectOption("-1", "Todas")) },
                onSelect = { selected ->
                    provincia = selected
                    ciudad = "-1"
                    onProvinceChanged(selected)
                }
            )

            if (loadingCities) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.emerald,
                    trackColor = colors.control
                )
            }

            SelectDropdownField(
                label = "Ciudad / Cantón",
                selectedValue = ciudad,
                options = cities.ifEmpty { listOf(SelectOption("-1", "Todas")) },
                enabled = provincia != "-1",
                onSelect = { ciudad = it }
            )

            SelectDropdownField(
                label = "Área laboral",
                selectedValue = area,
                options = catalogs.areas.ifEmpty { listOf(SelectOption("-1", "Todas")) },
                onSelect = { area = it }
            )

            SelectDropdownField(
                label = "Remuneración",
                selectedValue = remuneracion,
                options = catalogs.salaries.ifEmpty { listOf(SelectOption("-1", "Todos")) },
                onSelect = { remuneracion = it }
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    onCreate(
                        SearchFilters(
                            vacante = vacante.trim(),
                            provincia = provincia,
                            ciudad = ciudad,
                            area = area,
                            remuneracion = remuneracion,
                            pagina = 1
                        )
                    )
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.emerald,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_alert_rule_button")
            ) {
                Text("Guardar alerta", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
