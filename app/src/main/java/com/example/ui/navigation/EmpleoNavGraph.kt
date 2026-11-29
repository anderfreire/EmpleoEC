package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.FloatingBottomPill
import com.example.ui.components.MainTab
import com.example.ui.screens.alerts.AlertsScreen
import com.example.ui.screens.alerts.AlertsViewModel
import com.example.ui.screens.jobs.JobsScreen
import com.example.ui.screens.jobs.JobsSegment
import com.example.ui.screens.jobs.JobsViewModel
import com.example.ui.screens.jobs.OfferDetailScreen
import com.example.ui.screens.jobs.PublicVacanciesBottomSheet
import com.example.ui.screens.main.MainViewModel
import com.example.ui.screens.saved.SavedScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.theme.LocalEmpleoColors
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object RouteSplash

@Serializable
data object RouteHome

@Serializable
data object RouteOfferDetail

@Composable
fun EmpleoNavGraph(
    mainViewModel: MainViewModel
) {
    val navController = rememberNavController()
    val colors = LocalEmpleoColors.current

    val jobsViewModel: JobsViewModel = hiltViewModel()
    val alertsViewModel: AlertsViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()

    val isDarkTheme by mainViewModel.isDarkTheme.collectAsStateWithLifecycle()
    val unreadAlertsCount by mainViewModel.unreadAlertsCount.collectAsStateWithLifecycle()

    val jobsToast by jobsViewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(jobsToast) {
        val msg = jobsToast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        jobsViewModel.clearToast()
    }

    val mainTabs = MainTab.entries
    val pagerState = rememberPagerState(
        initialPage = MainTab.JOBS.ordinal,
        pageCount = { mainTabs.size }
    )

    // Hoisted scroll states survive OfferDetail back navigation and segment/tab switching
    val privateListState = rememberLazyListState()
    val publicListState = rememberLazyListState()
    val savedListState = rememberLazyListState()
    val navCoroutineScope = rememberCoroutineScope()
    val privateScrollResetVersion by jobsViewModel.privateScrollResetVersion.collectAsStateWithLifecycle()
    var lastConsumedPrivateReset by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(privateScrollResetVersion) {
        if (privateScrollResetVersion > lastConsumedPrivateReset) {
            lastConsumedPrivateReset = privateScrollResetVersion
            if (privateListState.firstVisibleItemIndex > 0 || privateListState.firstVisibleItemScrollOffset > 0) {
                privateListState.scrollToItem(0)
            }
        }
    }

    val vacanciesModalState by jobsViewModel.vacanciesModalState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = colors.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 86.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.card,
                    contentColor = colors.textPrimary,
                    actionColor = colors.emerald
                )
            }
        }
    ) { _ ->
        NavHost(
            navController = navController,
            startDestination = RouteSplash,
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(180)) }
        ) {
            composable<RouteSplash> {
                SplashScreen(
                    onFinished = {
                        navController.navigate(RouteHome) {
                            popUpTo(RouteSplash) { inclusive = true }
                        }
                    }
                )
            }

            composable<RouteHome>(
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = {
                    slideOutHorizontally(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        targetOffsetX = { -it }
                    )
                },
                popEnterTransition = {
                    slideInHorizontally(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        initialOffsetX = { -it }
                    )
                }
            ) {
                val segment by jobsViewModel.segment.collectAsStateWithLifecycle()
                val filters by jobsViewModel.filters.collectAsStateWithLifecycle()
                val privateState by jobsViewModel.privateState.collectAsStateWithLifecycle()
                val isRefreshing by jobsViewModel.isRefreshing.collectAsStateWithLifecycle()
                val isLoadingMorePrivate by jobsViewModel.isLoadingMorePrivate.collectAsStateWithLifecycle()
                val privateLoadMoreError by jobsViewModel.privateLoadMoreError.collectAsStateWithLifecycle()
                val catalogs by jobsViewModel.catalogs.collectAsStateWithLifecycle()
                val cities by jobsViewModel.cities.collectAsStateWithLifecycle()
                val loadingCities by jobsViewModel.loadingCities.collectAsStateWithLifecycle()
                val savedOffers by jobsViewModel.savedOffers.collectAsStateWithLifecycle()
                val recentSearches by jobsViewModel.recentSearches.collectAsStateWithLifecycle()
                val publicQuery by jobsViewModel.publicQuery.collectAsStateWithLifecycle()
                val publicState by jobsViewModel.publicState.collectAsStateWithLifecycle()

                val alerts by alertsViewModel.alerts.collectAsStateWithLifecycle()
                val alertCatalogs by alertsViewModel.catalogs.collectAsStateWithLifecycle()
                val alertCities by alertsViewModel.cities.collectAsStateWithLifecycle()
                val alertLoadingCities by alertsViewModel.loadingCities.collectAsStateWithLifecycle()
                val isCheckingNow by alertsViewModel.isCheckingNow.collectAsStateWithLifecycle()
                val alertBanner by alertsViewModel.statusBanner.collectAsStateWithLifecycle()

                val settingsFeedback by settingsViewModel.feedbackMessage.collectAsStateWithLifecycle()

                BackHandler(enabled = pagerState.currentPage != MainTab.JOBS.ordinal) {
                    navCoroutineScope.launch {
                        pagerState.animateScrollToPage(
                            page = MainTab.JOBS.ordinal,
                            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (mainTabs[page]) {
                            MainTab.JOBS -> JobsScreen(
                                segment = segment,
                                filters = filters,
                                privateState = privateState,
                                isRefreshing = isRefreshing,
                                isLoadingMorePrivate = isLoadingMorePrivate,
                                privateLoadMoreError = privateLoadMoreError,
                                privateListState = privateListState,
                                publicListState = publicListState,
                                catalogs = catalogs,
                                cities = cities,
                                loadingCities = loadingCities,
                                savedOffers = savedOffers,
                                recentSearches = recentSearches,
                                publicQuery = publicQuery,
                                publicState = publicState,
                                onSelectSegment = jobsViewModel::selectSegment,
                                onSearchQuery = jobsViewModel::searchWithQuery,
                                onApplyFilters = jobsViewModel::applyFilters,
                                onClearFilters = jobsViewModel::clearFilters,
                                onProvinceChanged = jobsViewModel::loadCitiesForProvince,
                                onCreateAlert = jobsViewModel::createAlertFromFilters,
                                onRefreshPrivate = jobsViewModel::refreshPrivate,
                                onLoadMorePrivate = jobsViewModel::loadNextPrivatePage,
                                onRetryLoadMorePrivate = jobsViewModel::retryLoadMorePrivate,
                                onOpenOffer = { offer ->
                                    jobsViewModel.openOfferDetail(offer)
                                    navController.navigate(RouteOfferDetail)
                                },
                                onToggleSaveOffer = jobsViewModel::toggleSaveOffer,
                                onSearchPublic = jobsViewModel::searchPublic,
                                onPublicPageChange = jobsViewModel::loadPublicInstitutions,
                                onOpenInstitution = { name, actionId ->
                                    jobsViewModel.openInstitutionVacancies(name, actionId, 1)
                                }
                            )

                            MainTab.SAVED -> SavedScreen(
                                savedOffers = savedOffers,
                                listState = savedListState,
                                onOpenOffer = { offer ->
                                    jobsViewModel.openOfferDetail(offer)
                                    navController.navigate(RouteOfferDetail)
                                },
                                onToggleSaveOffer = jobsViewModel::toggleSaveOffer,
                                onExploreJobs = {
                                    jobsViewModel.selectSegment(JobsSegment.PRIVADAS)
                                    navCoroutineScope.launch {
                                        pagerState.animateScrollToPage(
                                            page = MainTab.JOBS.ordinal,
                                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                                        )
                                    }
                                }
                            )

                            MainTab.ALERTS -> AlertsScreen(
                                alerts = alerts,
                                catalogs = alertCatalogs,
                                cities = alertCities,
                                loadingCities = alertLoadingCities,
                                isCheckingNow = isCheckingNow,
                                statusBanner = alertBanner,
                                onProvinceChanged = alertsViewModel::loadCitiesForProvince,
                                onResetCities = alertsViewModel::resetCities,
                                onCreateRule = alertsViewModel::createRule,
                                onToggleRule = alertsViewModel::toggleRule,
                                onDeleteRule = alertsViewModel::deleteRule,
                                onMarkRead = alertsViewModel::markRead,
                                onCheckNow = alertsViewModel::checkNow,
                                onOpenAlertInJobs = { rule ->
                                    jobsViewModel.applyAlertFilters(rule.filters)
                                    navCoroutineScope.launch {
                                        pagerState.animateScrollToPage(
                                            page = MainTab.JOBS.ordinal,
                                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                                        )
                                    }
                                },
                                onOpenOffer = { offer ->
                                    jobsViewModel.openOfferDetail(offer)
                                    navController.navigate(RouteOfferDetail)
                                },
                                onDismissBanner = alertsViewModel::clearBanner
                            )

                            MainTab.SETTINGS -> SettingsScreen(
                                isDarkTheme = isDarkTheme,
                                feedbackMessage = settingsFeedback,
                                onToggleTheme = settingsViewModel::setDarkTheme,
                                onClearCache = settingsViewModel::clearCacheAndSearches,
                                onDismissFeedback = settingsViewModel::clearFeedback
                            )
                        }
                    }

                    FloatingBottomPill(
                        selectedTab = mainTabs[pagerState.currentPage],
                        unreadAlertsCount = unreadAlertsCount,
                        onSelectTab = { tab ->
                            navCoroutineScope.launch {
                                pagerState.animateScrollToPage(
                                    page = tab.ordinal,
                                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                                )
                            }
                        },
                        onReselectTab = { tab ->
                            val activeListState = when (tab) {
                                MainTab.JOBS -> when (segment) {
                                    JobsSegment.PRIVADAS -> privateListState
                                    JobsSegment.PUBLICO -> publicListState
                                }
                                MainTab.SAVED -> savedListState
                                else -> null
                            }
                            if (activeListState != null &&
                                (activeListState.firstVisibleItemIndex > 0 ||
                                    activeListState.firstVisibleItemScrollOffset > 0)
                            ) {
                                navCoroutineScope.launch {
                                    if (activeListState.firstVisibleItemIndex > 15) {
                                        activeListState.scrollToItem(10)
                                    }
                                    activeListState.animateScrollToItem(0)
                                }
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            composable<RouteOfferDetail>(
                enterTransition = {
                    slideInHorizontally(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        initialOffsetX = { it }
                    )
                },
                exitTransition = {
                    slideOutHorizontally(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        targetOffsetX = { -it }
                    )
                },
                popEnterTransition = {
                    slideInHorizontally(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        initialOffsetX = { -it }
                    )
                },
                popExitTransition = {
                    slideOutHorizontally(
                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                        targetOffsetX = { it }
                    )
                }
            ) {
                val summary by jobsViewModel.selectedOfferSummary.collectAsStateWithLifecycle()
                val detailState by jobsViewModel.offerDetailState.collectAsStateWithLifecycle()
                val savedOffers by jobsViewModel.savedOffers.collectAsStateWithLifecycle()

                val offer = summary
                if (offer != null && detailState != null) {
                    val key = offer.code.ifBlank { "${offer.company}:${offer.title}" }
                    val isSaved = savedOffers.any {
                        it.code.ifBlank { "${it.company}:${it.title}" } == key
                    }
                    OfferDetailScreen(
                        summary = offer,
                        detailState = detailState!!,
                        isSaved = isSaved,
                        onBack = {
                            navController.popBackStack()
                        },
                        onToggleSave = { jobsViewModel.toggleSaveOffer(offer) },
                        onRetry = { jobsViewModel.openOfferDetail(offer) }
                    )
                }
            }
        }
    }

    vacanciesModalState?.let { modalState ->
        PublicVacanciesBottomSheet(
            state = modalState,
            onDownloadBasesPdf = jobsViewModel::downloadBasesPdf,
            onPageChange = jobsViewModel::loadInstitutionVacanciesPage,
            onRetry = {
                jobsViewModel.loadInstitutionVacanciesPage(1)
            },
            onDismiss = jobsViewModel::closeInstitutionVacancies
        )
    }
}
