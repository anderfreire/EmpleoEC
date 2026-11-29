package com.example.ui.screens.jobs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.core.Brand
import com.example.domain.model.OfferSummary
import com.example.domain.model.PublicInstitutionsPageResult
import com.example.domain.model.SearchCatalogs
import com.example.domain.model.SearchFilters
import com.example.domain.model.SearchPageResult
import com.example.domain.model.SelectOption
import com.example.domain.model.SwrState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.OfferCard
import com.example.ui.components.OfferSkeletonCard
import com.example.ui.components.OfferSkeletonList
import com.example.ui.components.SegmentedPillControl
import com.example.ui.theme.LocalEmpleoColors
import com.example.ui.theme.LucideIcons
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsScreen(
    segment: JobsSegment,
    filters: SearchFilters,
    privateState: SwrState<SearchPageResult>,
    isRefreshing: Boolean,
    isLoadingMorePrivate: Boolean,
    privateLoadMoreError: String?,
    privateListState: LazyListState = rememberLazyListState(),
    publicListState: LazyListState = rememberLazyListState(),
    catalogs: SearchCatalogs,
    cities: List<SelectOption>,
    loadingCities: Boolean,
    savedOffers: List<OfferSummary>,
    recentSearches: List<String>,
    publicQuery: String,
    publicState: SwrState<PublicInstitutionsPageResult>,
    onSelectSegment: (JobsSegment) -> Unit,
    onSearchQuery: (String) -> Unit,
    onApplyFilters: (SearchFilters) -> Unit,
    onClearFilters: () -> Unit,
    onProvinceChanged: (String) -> Unit,
    onCreateAlert: (SearchFilters) -> Unit,
    onRefreshPrivate: () -> Unit,
    onLoadMorePrivate: () -> Unit,
    onRetryLoadMorePrivate: () -> Unit,
    onOpenOffer: (OfferSummary) -> Unit,
    onToggleSaveOffer: (OfferSummary) -> Unit,
    onSearchPublic: (String) -> Unit,
    onPublicPageChange: (Int) -> Unit,
    onOpenInstitution: (name: String, actionId: String) -> Unit
) {
    val colors = LocalEmpleoColors.current
    var showFiltersSheet by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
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
                    text = buildAnnotatedString {
                        val brandName = Brand.APP_NAME
                        if (brandName.endsWith("EC", ignoreCase = false)) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Normal)) {
                                append(brandName.removeSuffix("EC"))
                            }
                            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                                append("EC")
                            }
                        } else {
                            append(brandName)
                        }
                    },
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Normal),
                    color = colors.textPrimary
                )
                if (segment == JobsSegment.PRIVADAS && filters.hasActiveFilters()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.emeraldSoft)
                            .clickable { onClearFilters() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("clear_filters_chip"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.X,
                            contentDescription = null,
                            tint = colors.emerald,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Quitar filtros",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.emerald
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SegmentedPillControl(
                options = JobsSegment.entries,
                selectedOption = segment,
                labelProvider = { it.label },
                onOptionSelected = onSelectSegment,
                tagPrefix = "jobs_segment"
            )

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = segment,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                },
                label = "jobsSegmentContent",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { currentSegment ->
                when (currentSegment) {
                    JobsSegment.PRIVADAS -> PrivateJobsTab(
                        filters = filters,
                        state = privateState,
                        isRefreshing = isRefreshing,
                        isLoadingMore = isLoadingMorePrivate,
                        loadMoreError = privateLoadMoreError,
                        listState = privateListState,
                        recentSearches = recentSearches,
                        savedOffers = savedOffers,
                        onSearchQuery = onSearchQuery,
                        onOpenFilters = { showFiltersSheet = true },
                        onClearFilters = onClearFilters,
                        onCreateAlert = { onCreateAlert(filters) },
                        onRefresh = onRefreshPrivate,
                        onLoadMore = onLoadMorePrivate,
                        onRetryLoadMore = onRetryLoadMorePrivate,
                        onOpenOffer = onOpenOffer,
                        onToggleSaveOffer = onToggleSaveOffer
                    )

                    JobsSegment.PUBLICO -> PublicJobsTab(
                        query = publicQuery,
                        state = publicState,
                        listState = publicListState,
                        onSearchPublic = onSearchPublic,
                        onPageChange = onPublicPageChange,
                        onOpenInstitution = onOpenInstitution
                    )
                }
            }
        }
    }

    if (showFiltersSheet) {
        FiltersBottomSheet(
            initialFilters = filters,
            catalogs = catalogs,
            cities = cities,
            loadingCities = loadingCities,
            onProvinceChanged = onProvinceChanged,
            onApply = onApplyFilters,
            onCreateAlert = onCreateAlert,
            onClear = onClearFilters,
            onDismiss = { showFiltersSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrivateJobsTab(
    filters: SearchFilters,
    state: SwrState<SearchPageResult>,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    loadMoreError: String?,
    listState: LazyListState,
    recentSearches: List<String>,
    savedOffers: List<OfferSummary>,
    onSearchQuery: (String) -> Unit,
    onOpenFilters: () -> Unit,
    onClearFilters: () -> Unit,
    onCreateAlert: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryLoadMore: () -> Unit,
    onOpenOffer: (OfferSummary) -> Unit,
    onToggleSaveOffer: (OfferSummary) -> Unit
) {
    val colors = LocalEmpleoColors.current
    val focusManager = LocalFocusManager.current
    val pullRefreshState = rememberPullToRefreshState()
    var queryText by remember(filters.vacante) { mutableStateOf(filters.vacante) }
    var searchFocused by remember { mutableStateOf(false) }

    val savedKeys = remember(savedOffers) {
        savedOffers.map { it.code.ifBlank { "${it.company}:${it.title}" } }.toSet()
    }

    // Guarantee the PullToRefresh indicator smoothly retracts to hidden when refreshing finishes
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing && pullRefreshState.distanceFraction > 0f) {
            pullRefreshState.animateToHidden()
        }
    }

    // Proactive prefetch: trigger next page 2-3 cards before hitting the bottom
    val latestState by rememberUpdatedState(state)
    val latestIsLoadingMore by rememberUpdatedState(isLoadingMore)
    val latestIsRefreshing by rememberUpdatedState(isRefreshing)
    val latestLoadMoreError by rememberUpdatedState(loadMoreError)
    val latestOnLoadMore by rememberUpdatedState(onLoadMore)

    LaunchedEffect(listState) {
        snapshotFlow {
            val data = (latestState as? SwrState.Data)?.value
            val loadedCount = data?.offers?.size ?: 0
            val hasMore = data != null && data.currentPage < data.totalPages
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            val canLoad = hasMore &&
                loadedCount > 0 &&
                !latestIsLoadingMore &&
                !latestIsRefreshing &&
                latestLoadMoreError == null
            // Header is index 0, offers occupy indices 1..loadedCount -> trigger 1-2 cards before bottom
            canLoad && lastVisible >= (loadedCount - 1).coerceAtLeast(1)
        }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                latestOnLoadMore()
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Floating search bar with SlidersHorizontal button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.card)
                .border(1.dp, colors.border, RoundedCornerShape(999.dp))
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = LucideIcons.Search,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (queryText.isEmpty()) {
                    Text(
                        text = "Buscar cargo o palabra clave...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = queryText,
                    onValueChange = { queryText = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.emerald),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onSearchQuery(queryText)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { searchFocused = it.isFocused }
                        .testTag("jobs_search_input")
                )
            }
            if (queryText.isNotEmpty()) {
                IconButton(
                    onClick = {
                        queryText = ""
                        onSearchQuery("")
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.X,
                        contentDescription = "Limpiar búsqueda",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    onOpenFilters()
                },
                modifier = Modifier
                    .size(44.dp)
                    .testTag("open_filters_button")
            ) {
                Icon(
                    imageVector = LucideIcons.SlidersHorizontal,
                    contentDescription = "Filtros",
                    tint = if (filters.hasActiveFilters()) colors.emerald else colors.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        // Clean recent searches when focused and empty
        AnimatedVisibility(visible = searchFocused && queryText.isEmpty() && recentSearches.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    text = "Búsquedas recientes",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
                recentSearches.forEach { recent ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                queryText = recent
                                focusManager.clearFocus()
                                onSearchQuery(recent)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = LucideIcons.Clock,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = recent,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (state is SwrState.Data && state.isRevalidating) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = colors.emerald,
                trackColor = colors.control
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            state = pullRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullRefreshState,
                    isRefreshing = isRefreshing,
                    containerColor = colors.card,
                    color = colors.emerald,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier.fillMaxSize()
        ) {
            when (state) {
                is SwrState.Loading -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { OfferSkeletonList(count = 5) }
                    }
                }

                is SwrState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ErrorStateView(
                            message = state.message,
                            isNetworkError = state.isNetworkError,
                            onRetry = onRefresh
                        )
                    }
                }

                is SwrState.Data -> {
                    val result = state.value
                    if (result.offers.isEmpty()) {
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
                                        icon = LucideIcons.Search,
                                        title = "No encontramos vacantes con esos filtros",
                                        subtitle = "Prueba limpiando tus filtros o crea una alerta para recibir novedades.",
                                        actionLabel = if (filters.hasActiveFilters()) "Limpiar filtros" else "Crear alerta",
                                        onAction = if (filters.hasActiveFilters()) onClearFilters else onCreateAlert
                                    )
                                }
                            }
                        }
                    } else {
                        val hasMore = result.currentPage < result.totalPages
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "private_header_count") {
                                val headerText = if (result.offers.size < result.totalRecords) {
                                    "Mostrando ${result.offers.size} de ${result.totalRecords} ofertas vigentes"
                                } else {
                                    "${result.totalRecords} ofertas vigentes"
                                }
                                Text(
                                    text = headerText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }

                            items(
                                items = result.offers,
                                key = { offer ->
                                    offer.code.ifBlank { "${offer.sourcePage}_${offer.index}_${offer.actionId}" }
                                }
                            ) { offer ->
                                val key = offer.code.ifBlank { "${offer.company}:${offer.title}" }
                                OfferCard(
                                    offer = offer,
                                    isSaved = savedKeys.contains(key),
                                    onClick = { onOpenOffer(offer) },
                                    onToggleSave = { onToggleSaveOffer(offer) }
                                )
                            }

                            if (isLoadingMore) {
                                item(key = "load_more_skeleton_1") {
                                    OfferSkeletonCard()
                                }
                                item(key = "load_more_skeleton_2") {
                                    OfferSkeletonCard()
                                }
                            } else if (loadMoreError != null) {
                                item(key = "load_more_error_footer") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(colors.card)
                                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = loadMoreError,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 10.dp)
                                        )
                                        OutlinedButton(
                                            onClick = onRetryLoadMore,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.testTag("private_retry_load_more")
                                        ) {
                                            Text("Reintentar")
                                        }
                                    }
                                }
                            } else if (!hasMore && result.offers.size >= 5) {
                                item(key = "private_end_of_list") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Has visto todas las ofertas disponibles",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicJobsTab(
    query: String,
    state: SwrState<PublicInstitutionsPageResult>,
    listState: LazyListState,
    onSearchPublic: (String) -> Unit,
    onPageChange: (Int) -> Unit,
    onOpenInstitution: (name: String, actionId: String) -> Unit
) {
    val colors = LocalEmpleoColors.current
    val focusManager = LocalFocusManager.current
    var text by remember(query) { mutableStateOf(query) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.card)
                .border(1.dp, colors.border, RoundedCornerShape(999.dp))
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = LucideIcons.Building2,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (text.isEmpty()) {
                    Text(
                        text = "Buscar institución pública...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.emerald),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onSearchPublic(text)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("public_search_input")
                )
            }
            if (text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        text = ""
                        onSearchPublic("")
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.X,
                        contentDescription = "Limpiar",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Concursos de méritos y oposición",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        when (state) {
            is SwrState.Loading -> OfferSkeletonList(count = 4)
            is SwrState.Error -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorStateView(
                        message = state.message,
                        onRetry = { onSearchPublic(query) }
                    )
                }
            }

            is SwrState.Data -> {
                val result = state.value
                val activeInstitutions = result.institutions.filter { it.vacanciesCount > 0 }
                if (activeInstitutions.isEmpty()) {
                    val hasQuery = query.isNotBlank()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = LucideIcons.Building2,
                            title = if (hasQuery) {
                                "Sin vacantes activas para tu búsqueda"
                            } else {
                                "No hay vacantes públicas activas"
                            },
                            subtitle = if (hasQuery) {
                                "Ninguna institución coincidente reporta concursos con vacantes abiertas."
                            } else {
                                "Ninguna institución reporta concursos con vacantes abiertas en este momento."
                            },
                            actionLabel = if (hasQuery) "Limpiar búsqueda" else "Actualizar",
                            onAction = {
                                text = ""
                                onSearchPublic("")
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = activeInstitutions,
                            key = { "${it.index}_${it.name}_${it.actionId}" }
                        ) { inst ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.card)
                                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                                    .clickable { onOpenInstitution(inst.name, inst.actionId) }
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = inst.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(colors.emeraldSoft)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (inst.vacanciesCount == 1) {
                                                "1 vacante"
                                            } else {
                                                "${inst.vacanciesCount} vacantes"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = colors.emerald
                                        )
                                    }
                                    Icon(
                                        imageVector = LucideIcons.ChevronRight,
                                        contentDescription = "Ver vacantes",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (result.totalPages > 1) {
                            item {
                                PaginationBar(
                                    currentPage = result.currentPage,
                                    totalPages = result.totalPages,
                                    onPageChange = onPageChange
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaginationBar(
    currentPage: Int,
    totalPages: Int,
    onPageChange: (Int) -> Unit
) {
    val colors = LocalEmpleoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = { onPageChange(currentPage - 1) },
            enabled = currentPage > 1,
            shape = RoundedCornerShape(999.dp)
        ) {
            Text("Anterior")
        }
        Text(
            text = "$currentPage / $totalPages",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        OutlinedButton(
            onClick = { onPageChange(currentPage + 1) },
            enabled = currentPage < totalPages,
            shape = RoundedCornerShape(999.dp)
        ) {
            Text("Siguiente")
        }
    }
}
