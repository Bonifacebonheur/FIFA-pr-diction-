package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppDestination
import com.example.ui.PredictorViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TeamsScreen
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.FifaVirtualPredictorTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            FifaVirtualPredictorTheme {
                FifaVirtualPredictorApp()
            }
        }
    }
}

private data class NavItemSpec(
    val destination: AppDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavItemSpec(AppDestination.HOME, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavItemSpec(AppDestination.MATCHES, Icons.Rounded.SportsSoccer, Icons.Outlined.SportsSoccer, "nav_matches"),
    NavItemSpec(AppDestination.TEAMS, Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_teams"),
    NavItemSpec(AppDestination.HISTORY, Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_history"),
    NavItemSpec(AppDestination.SETTINGS, Icons.Rounded.Key, Icons.Outlined.Key, "nav_settings")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FifaVirtualPredictorApp(
    viewModel: PredictorViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Return to Home on back press when viewing a secondary tab
    BackHandler(enabled = state.currentTab != AppDestination.HOME) {
        viewModel.selectTab(AppDestination.HOME)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SlateSurface.copy(alpha = 0.96f),
                        titleContentColor = TextPrimary
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(listOf(EmeraldPrimary, CyanAccent))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "FV",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ObsidianBg
                                )
                            }
                            Column {
                                Text(
                                    text = "FIFA VIRTUAL",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "PREDICTOR PRO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSoft
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.refreshAll(seedDemoIfEmpty = state.config.demoMode) },
                            enabled = !state.isLoading,
                            modifier = Modifier.testTag("top_refresh_button")
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = EmeraldSoft
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Actualiser les données",
                                    tint = EmeraldSoft
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    Surface(
                        color = SlateSurface,
                        tonalElevation = 0.dp
                    ) {
                        NavigationBar(
                            containerColor = SlateSurface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = state.currentTab == item.destination
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.destination.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.destination.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = EmeraldSoft,
                                        selectedTextColor = EmeraldSoft,
                                        indicatorColor = EmeraldContainer,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = state.currentTab == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.destination.label
                                    )
                                },
                                label = { Text(item.destination.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldSoft,
                                    selectedTextColor = EmeraldSoft,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(SlateOutline)
                            .padding(end = 1.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp)
                        .fillMaxHeight()

                    when (state.currentTab) {
                        AppDestination.HOME -> HomeScreen(
                            state = state,
                            onPredictMatch = { viewModel.predictMatch(it) },
                            onOpenSettings = { viewModel.selectTab(AppDestination.SETTINGS) },
                            onEnableDemo = { viewModel.setDemoMode(true) },
                            onDismissAlert = { viewModel.dismissAlert() },
                            modifier = contentModifier
                        )
                        AppDestination.MATCHES -> MatchesScreen(
                            state = state,
                            onQuickPredict = { match ->
                                viewModel.selectTab(AppDestination.HOME)
                                viewModel.predictMatch(match)
                            },
                            modifier = contentModifier
                        )
                        AppDestination.TEAMS -> TeamsScreen(
                            state = state,
                            onSelectTeamA = { viewModel.selectTeamA(it) },
                            onSelectTeamB = { viewModel.selectTeamB(it) },
                            modifier = contentModifier
                        )
                        AppDestination.HISTORY -> HistoryScreen(
                            state = state,
                            onReconcile = { viewModel.refreshAll(seedDemoIfEmpty = false) },
                            modifier = contentModifier
                        )
                        AppDestination.SETTINGS -> SettingsScreen(
                            state = state,
                            onSaveConfig = { provider, key, minH, opts ->
                                viewModel.saveApiConfig(provider, key, minH, opts)
                            },
                            onTestConnection = { viewModel.testApiConnection() },
                            onClearApiKey = { viewModel.clearApiKey() },
                            onToggleDemoMode = { viewModel.setDemoMode(it) },
                            onResetDemo = { viewModel.resetDemoHistory() },
                            onDismissAlert = { viewModel.dismissAlert() },
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}
