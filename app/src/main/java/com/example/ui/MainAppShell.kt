package com.example.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.di.AppContainer
import com.humanpoweracademy.core.model.LocalDataSnapshot
import com.humanpoweracademy.core.model.UserPreferences
import com.humanpoweracademy.core.navigation.AppRoute
import com.humanpoweracademy.core.navigation.PrimaryDestination
import com.humanpoweracademy.core.navigation.isPrimaryDestinationSelected
import com.humanpoweracademy.core.navigation.isSettingsDestination
import com.humanpoweracademy.core.navigation.navigateToPrimaryDestination
import com.humanpoweracademy.core.navigation.navigateToSettings
import com.humanpoweracademy.core.navigation.shouldShowBottomBar
import com.humanpoweracademy.core.ui.R as CoreUiR
import com.humanpoweracademy.core.ui.components.HpaBottomNavigationBar
import com.humanpoweracademy.core.ui.components.HpaNavItem
import com.humanpoweracademy.core.ui.components.HpaNavigationRail
import com.humanpoweracademy.core.ui.components.HpaTopAppBar
import com.humanpoweracademy.core.ui.theme.HumanPowerTheme
import com.humanpoweracademy.feature.ascent.AscentScreen
import com.humanpoweracademy.feature.ascent.AscentViewModel
import com.humanpoweracademy.feature.home.HomeScreen
import com.humanpoweracademy.feature.home.HomeViewModel
import com.humanpoweracademy.feature.library.LibraryScreen
import com.humanpoweracademy.feature.library.LibraryViewModel
import com.humanpoweracademy.feature.practice.PracticeScreen
import com.humanpoweracademy.feature.practice.PracticeViewModel
import com.humanpoweracademy.feature.progress.ProgressScreen
import com.humanpoweracademy.feature.progress.ProgressViewModel
import com.humanpoweracademy.feature.settings.SettingsScreen
import com.humanpoweracademy.feature.settings.SettingsViewModel
import java.util.Locale

@Composable
fun MainAppShell(
  appContainer: AppContainer,
  startRoute: AppRoute = AppRoute.Splash,
  navController: NavHostController = rememberNavController(),
) {
  val preferences by
    appContainer.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
      initialValue = UserPreferences()
    )
  val localData by
    appContainer.databaseRepository.localDataSnapshotFlow.collectAsStateWithLifecycle(
      initialValue = LocalDataSnapshot()
    )

  val baseContext = LocalContext.current
  val localizedContext =
    remember(baseContext, preferences.language) {
      val locale = Locale(preferences.language.code)
      val config = Configuration(baseContext.resources.configuration)
      config.setLocale(locale)
      config.setLayoutDirection(locale)
      baseContext.createConfigurationContext(config)
    }

  CompositionLocalProvider(
    LocalContext provides localizedContext,
    LocalConfiguration provides localizedContext.resources.configuration,
  ) {
    HumanPowerTheme(
      themeMode = preferences.themeMode,
      language = preferences.language,
    ) {
      val backStackEntry by navController.currentBackStackEntryAsState()
      val currentDestination = backStackEntry?.destination
      val showBottomBar = currentDestination.shouldShowBottomBar()
      val isSettings = currentDestination.isSettingsDestination()
      val isSplash = currentDestination?.hasRoute<AppRoute.Splash>() == true

      val topBarTitle =
        when {
          currentDestination?.hasRoute<AppRoute.Home>() == true ->
            stringResource(CoreUiR.string.brand_title_localized)
          currentDestination?.hasRoute<AppRoute.Ascent>() == true ->
            stringResource(CoreUiR.string.nav_ascent)
          currentDestination?.hasRoute<AppRoute.Library>() == true ->
            stringResource(CoreUiR.string.nav_library)
          currentDestination?.hasRoute<AppRoute.Practice>() == true ->
            stringResource(CoreUiR.string.nav_practice)
          currentDestination?.hasRoute<AppRoute.Progress>() == true ->
            stringResource(CoreUiR.string.nav_progress)
          currentDestination?.hasRoute<AppRoute.Settings>() == true ->
            stringResource(CoreUiR.string.nav_settings)
          else -> stringResource(CoreUiR.string.brand_title_localized)
        }

      val navItems =
        listOf(
          HpaNavItem(
            label = stringResource(CoreUiR.string.nav_home),
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home,
            selected = currentDestination.isPrimaryDestinationSelected(PrimaryDestination.HOME),
            testTag = PrimaryDestination.HOME.testTag,
            onClick = { navController.navigateToPrimaryDestination(PrimaryDestination.HOME) },
          ),
          HpaNavItem(
            label = stringResource(CoreUiR.string.nav_ascent),
            selectedIcon = Icons.Filled.Terrain,
            unselectedIcon = Icons.Outlined.Terrain,
            selected = currentDestination.isPrimaryDestinationSelected(PrimaryDestination.ASCENT),
            testTag = PrimaryDestination.ASCENT.testTag,
            onClick = { navController.navigateToPrimaryDestination(PrimaryDestination.ASCENT) },
          ),
          HpaNavItem(
            label = stringResource(CoreUiR.string.nav_library),
            selectedIcon = Icons.Filled.AutoStories,
            unselectedIcon = Icons.Outlined.AutoStories,
            selected = currentDestination.isPrimaryDestinationSelected(PrimaryDestination.LIBRARY),
            testTag = PrimaryDestination.LIBRARY.testTag,
            onClick = { navController.navigateToPrimaryDestination(PrimaryDestination.LIBRARY) },
          ),
          HpaNavItem(
            label = stringResource(CoreUiR.string.nav_practice),
            selectedIcon = Icons.Filled.Flag,
            unselectedIcon = Icons.Outlined.Flag,
            selected = currentDestination.isPrimaryDestinationSelected(PrimaryDestination.PRACTICE),
            testTag = PrimaryDestination.PRACTICE.testTag,
            onClick = { navController.navigateToPrimaryDestination(PrimaryDestination.PRACTICE) },
          ),
          HpaNavItem(
            label = stringResource(CoreUiR.string.nav_progress),
            selectedIcon = Icons.Filled.Insights,
            unselectedIcon = Icons.Outlined.Insights,
            selected = currentDestination.isPrimaryDestinationSelected(PrimaryDestination.PROGRESS),
            testTag = PrimaryDestination.PROGRESS.testTag,
            onClick = { navController.navigateToPrimaryDestination(PrimaryDestination.PROGRESS) },
          ),
        )

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
          modifier = Modifier.fillMaxSize(),
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing,
          topBar = {
            if (!isSplash) {
              HpaTopAppBar(
                title = topBarTitle,
                showBackNavigation = isSettings,
                showSettingsAction = !isSettings,
                onBackClick = { navController.popBackStack() },
                onSettingsClick = { navController.navigateToSettings() },
              )
            }
          },
          bottomBar = {
            if (showBottomBar && !useNavigationRail) {
              HpaBottomNavigationBar(items = navItems)
            }
          },
        ) { innerPadding ->
          Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (showBottomBar && useNavigationRail) {
              HpaNavigationRail(items = navItems)
            }

            NavHost(
              navController = navController,
              startDestination = startRoute,
              modifier = Modifier.weight(1f).fillMaxSize(),
            ) {
              composable<AppRoute.Splash> {
                SplashScreen(
                  isFoundationReady = localData.isDatabaseInitialized,
                  onSplashComplete = {
                    navController.navigate(AppRoute.Home) {
                      popUpTo<AppRoute.Splash> { inclusive = true }
                      launchSingleTop = true
                    }
                  },
                )
              }

              composable<AppRoute.Home> {
                val vm: HomeViewModel =
                  viewModel(factory = HomeViewModel.Factory(appContainer.databaseRepository))
                HomeScreen(
                  viewModel = vm,
                  onNavigateToAscent = {
                    navController.navigateToPrimaryDestination(PrimaryDestination.ASCENT)
                  },
                  onNavigateToLibrary = {
                    navController.navigateToPrimaryDestination(PrimaryDestination.LIBRARY)
                  },
                )
              }

              composable<AppRoute.Ascent> {
                val vm: AscentViewModel = viewModel(factory = AscentViewModel.Factory())
                AscentScreen(viewModel = vm)
              }

              composable<AppRoute.Library> {
                val vm: LibraryViewModel =
                  viewModel(
                    factory =
                      LibraryViewModel.Factory(
                        databaseRepository = appContainer.databaseRepository,
                        registryRepository = appContainer.referenceRegistryRepository,
                        contentPackageRepository = appContainer.contentPackageRepository,
                        jsonProcessor = appContainer.jsonProcessor,
                        resolutionEngine = appContainer.referenceResolutionEngine,
                        dispatchers = appContainer.dispatchers,
                      )
                  )
                LibraryScreen(viewModel = vm)
              }

              composable<AppRoute.Practice> {
                val vm: PracticeViewModel = viewModel(factory = PracticeViewModel.Factory())
                PracticeScreen(viewModel = vm)
              }

              composable<AppRoute.Progress> {
                val vm: ProgressViewModel =
                  viewModel(factory = ProgressViewModel.Factory(appContainer.databaseRepository))
                ProgressScreen(viewModel = vm)
              }

              composable<AppRoute.Settings> {
                val vm: SettingsViewModel =
                  viewModel(
                    factory =
                      SettingsViewModel.Factory(
                        preferencesRepository = appContainer.preferencesRepository,
                        databaseRepository = appContainer.databaseRepository,
                      )
                  )
                SettingsScreen(viewModel = vm)
              }
            }
          }
        }
      }
    }
  }
}
