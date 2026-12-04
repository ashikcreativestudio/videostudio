package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.AppLang
import com.example.data.NoticeAssetLoader
import com.example.data.StudioTab
import com.example.ui.MainViewModel
import com.example.ui.Strings
import com.example.ui.screens.AiVoiceScreen
import com.example.ui.screens.AutoClipCutScreen
import com.example.ui.screens.BrandingEffectsScreen
import com.example.ui.screens.GrowthToolsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SeoToolsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.VideoStudioTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            VideoStudioApp()
        }
    }
}

private fun tabIcon(tab: StudioTab): ImageVector = when (tab) {
    StudioTab.HOME -> Icons.Filled.Home
    StudioTab.STUDIO -> Icons.Filled.Movie
    StudioTab.CLIPS -> Icons.Filled.ContentCut
    StudioTab.AI -> Icons.Filled.AutoAwesome
    StudioTab.BRAND -> Icons.Filled.Style
    StudioTab.SEO -> Icons.Filled.Search
    StudioTab.GROWTH -> Icons.Filled.TrendingUp
    StudioTab.HISTORY -> Icons.Filled.History
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoStudioApp(vm: MainViewModel = viewModel()) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val uiState by vm.ui.collectAsStateWithLifecycle()
    val history by vm.historyVideos.collectAsStateWithLifecycle()

    val darkTheme = prefs.isDark ?: isSystemInDarkTheme()
    val lang = prefs.lang

    VideoStudioTheme(darkTheme = darkTheme, accentHue = prefs.accentHue) {
        val navController = rememberNavController()
        val backStack by navController.currentBackStackEntryAsState()
        val currentRoute = backStack?.destination?.route ?: StudioTab.HOME.route
        val currentTab = StudioTab.entries.find { it.route == currentRoute } ?: StudioTab.HOME

        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val context = LocalContext.current
        val logoBitmap = remember { NoticeAssetLoader.loadAssetBitmap(context, "Logo.png") }

        val navigateToTab: (StudioTab) -> Unit = { tab ->
            vm.selectTab(tab)
            navController.navigate(tab.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        LaunchedEffect(uiState.currentTab) {
            if (uiState.currentTab.route != currentRoute) {
                navController.navigate(uiState.currentTab.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }

        LaunchedEffect(uiState.toastMessage) {
            val msg = uiState.toastMessage
            if (msg != null) {
                snackbarHostState.showSnackbar(msg)
                vm.clearToast()
            }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 14.dp)
                    ) {
                        Text(
                            text = "Video Studio Pro",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        StudioTab.entries.forEach { tab ->
                            NavigationDrawerItem(
                                icon = { Icon(tabIcon(tab), contentDescription = null) },
                                label = { Text(Strings.tabTitle(tab, lang)) },
                                selected = currentTab == tab,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navigateToTab(tab)
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 840.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background
                                ),
                                navigationIcon = {
                                    if (!isWide) {
                                        IconButton(
                                            onClick = { scope.launch { drawerState.open() } },
                                            modifier = Modifier.testTag("menu_drawer_button")
                                        ) {
                                            Icon(Icons.Filled.Menu, contentDescription = "Menu")
                                        }
                                    }
                                },
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (logoBitmap != null) {
                                            Image(
                                                bitmap = logoBitmap.asImageBitmap(),
                                                contentDescription = "Video Studio Pro",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.height(34.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "Video Studio Pro",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = vm::shuffleAccentColor,
                                        modifier = Modifier.testTag("shuffle_color_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Palette,
                                            contentDescription = "Random colours"
                                        )
                                    }
                                    IconButton(
                                        onClick = { vm.toggleTheme(darkTheme) },
                                        modifier = Modifier.testTag("theme_toggle_button")
                                    ) {
                                        Icon(
                                            imageVector = if (darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                            contentDescription = "Toggle theme"
                                        )
                                    }
                                    Surface(
                                        onClick = vm::toggleLang,
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .testTag("lang_toggle_button")
                                    ) {
                                        Text(
                                            text = if (lang == AppLang.EN) "বাং" else "EN",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            )

                            if (!isWide) {
                                HorizontalTabStrip(
                                    currentTab = currentTab,
                                    lang = lang,
                                    onSelect = navigateToTab
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        if (isWide) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                StudioTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { navigateToTab(tab) },
                                        icon = { Icon(tabIcon(tab), contentDescription = Strings.tabTitle(tab, lang)) },
                                        label = { Text(Strings.tabTitle(tab, lang), maxLines = 1) }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = StudioTab.HOME.route,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 980.dp)
                            ) {
                                composable(StudioTab.HOME.route) {
                                    HomeScreen(
                                        uiState = uiState,
                                        historyCount = history.size,
                                        lang = lang,
                                        onNavigate = navigateToTab
                                    )
                                }
                                composable(StudioTab.STUDIO.route) {
                                    StudioScreen(uiState = uiState, lang = lang, vm = vm)
                                }
                                composable(StudioTab.CLIPS.route) {
                                    AutoClipCutScreen(uiState = uiState, lang = lang, vm = vm)
                                }
                                composable(StudioTab.AI.route) {
                                    AiVoiceScreen(uiState = uiState, prefs = prefs, lang = lang, vm = vm)
                                }
                                composable(StudioTab.BRAND.route) {
                                    BrandingEffectsScreen(uiState = uiState, prefs = prefs, lang = lang, vm = vm)
                                }
                                composable(StudioTab.SEO.route) {
                                    SeoToolsScreen(uiState = uiState, lang = lang, vm = vm)
                                }
                                composable(StudioTab.GROWTH.route) {
                                    GrowthToolsScreen(uiState = uiState, prefs = prefs, lang = lang, vm = vm)
                                }
                                composable(StudioTab.HISTORY.route) {
                                    HistoryScreen(uiState = uiState, videos = history, lang = lang, vm = vm)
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
private fun HorizontalTabStrip(
    currentTab: StudioTab,
    lang: AppLang,
    onSelect: (StudioTab) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(StudioTab.entries) { tab ->
            val selected = currentTab == tab
            Surface(
                onClick = { onSelect(tab) },
                shape = RoundedCornerShape(999.dp),
                color = if (selected) Color.Transparent else MaterialTheme.colorScheme.surface,
                border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("tab_${tab.route}")
            ) {
                Box(
                    modifier = if (selected) {
                        Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                    } else Modifier
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = null,
                            tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = Strings.tabTitle(tab, lang),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
