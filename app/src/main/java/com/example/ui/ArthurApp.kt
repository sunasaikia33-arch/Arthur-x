package com.example.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.ArthurPrimaryTab
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillBar
import com.example.ui.components.LiquidBackdrop
import com.example.ui.screens.DeviceControlScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.glassTextFieldColors
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.IcePearl
import com.example.ui.theme.MistText
import com.example.ui.theme.ModalGlassSurface
import com.example.ui.theme.MutedSlateText

object ArthurRoutes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val LIVE = "live"
    const val VAULT = "vault"
    const val DEVICE_CONTROLS = "device_controls"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArthurApp(
    viewModel: ArthurViewModel,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ArthurRoutes.HOME
    val isPrimaryScreen = currentRoute == ArthurRoutes.HOME || currentRoute == ArthurRoutes.LIBRARY

    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSearchSheet by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val selectedTab = if (currentRoute == ArthurRoutes.LIBRARY) {
        ArthurPrimaryTab.LIBRARY
    } else {
        ArthurPrimaryTab.HOME
    }

    val navigateToTab: (ArthurPrimaryTab) -> Unit = { tab ->
        val route = if (tab == ArthurPrimaryTab.HOME) ArthurRoutes.HOME else ArthurRoutes.LIBRARY
        navController.navigate(route) {
            popUpTo(ArthurRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LiquidBackdrop(modifier = modifier) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedWidth = maxWidth >= 840.dp

            Row(modifier = Modifier.fillMaxSize()) {
                // Canonical NavigationRail on tablets / foldables
                if (isExpandedWidth && isPrimaryScreen) {
                    NavigationRail(
                        containerColor = DeepSlateSurface.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(24.dp))
                        NavigationRailItem(
                            selected = selectedTab == ArthurPrimaryTab.HOME,
                            onClick = { navigateToTab(ArthurPrimaryTab.HOME) },
                            icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_home)) }
                        )
                        NavigationRailItem(
                            selected = selectedTab == ArthurPrimaryTab.LIBRARY,
                            onClick = { navigateToTab(ArthurPrimaryTab.LIBRARY) },
                            icon = { Icon(Icons.Outlined.Book, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_library)) }
                        )
                        NavigationRailItem(
                            selected = false,
                            onClick = { showSearchSheet = true },
                            icon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_search)) }
                        )
                        NavigationRailItem(
                            selected = false,
                            onClick = { navController.navigate(ArthurRoutes.LIVE) },
                            icon = { Icon(Icons.Outlined.GraphicEq, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_live)) }
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ArthurRoutes.HOME,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() }
                    ) {
                        composable(ArthurRoutes.HOME) {
                            HomeScreen(
                                viewModel = viewModel,
                                onOpenVault = { navController.navigate(ArthurRoutes.VAULT) },
                                onOpenControls = { navController.navigate(ArthurRoutes.DEVICE_CONTROLS) },
                                onOpenLive = { navController.navigate(ArthurRoutes.LIVE) },
                                bottomBarInsetDp = if (isExpandedWidth) 16 else 92
                            )
                        }
                        composable(ArthurRoutes.LIBRARY) {
                            LibraryScreen(
                                viewModel = viewModel,
                                onOpenVault = { navController.navigate(ArthurRoutes.VAULT) },
                                onOpenControls = { navController.navigate(ArthurRoutes.DEVICE_CONTROLS) },
                                bottomBarInsetDp = if (isExpandedWidth) 16 else 92
                            )
                        }
                        composable(ArthurRoutes.LIVE) {
                            LiveScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ArthurRoutes.VAULT) {
                            VaultScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ArthurRoutes.DEVICE_CONTROLS) {
                            DeviceControlScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    // Floating translucent Liquid Glass pill bar on handheld/compact screens
                    if (!isExpandedWidth && isPrimaryScreen) {
                        GlassPillBar(
                            selectedTab = selectedTab,
                            onSelectTab = navigateToTab,
                            onSearchClick = {
                                viewModel.searchMemories("")
                                showSearchSheet = true
                            },
                            onLiveClick = { navController.navigate(ArthurRoutes.LIVE) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isPrimaryScreen && !isExpandedWidth) 88.dp else 20.dp)
                            .padding(horizontal = 16.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = ModalGlassSurface,
                            contentColor = IcePearl,
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSearchSheet) {
        val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
        var query by remember { mutableStateOf("") }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { showSearchSheet = false },
            sheetState = sheetState,
            containerColor = ModalGlassSurface,
            contentColor = IcePearl
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Search Memory & Notes",
                    style = MaterialTheme.typography.titleLarge,
                    color = IcePearl
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        viewModel.searchMemories(it)
                    },
                    placeholder = {
                        Text("Hybrid FTS4 + vector search…", color = MutedSlateText)
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = CyanGlow)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = glassTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_search_input")
                )

                if (searchResults.isEmpty()) {
                    Text(
                        text = "No matching memories found locally.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlateText,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(searchResults, key = { it.entry.id }) { scored ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = 12.dp,
                                onClick = {
                                    showSearchSheet = false
                                    navigateToTab(ArthurPrimaryTab.HOME)
                                    viewModel.sendMessage("Tell me more about: ${scored.entry.title}")
                                }
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = scored.entry.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = IcePearl
                                        )
                                        Text(
                                            text = "score ${"%.2f".format(scored.score)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanGlow
                                        )
                                    }
                                    Text(
                                        text = scored.entry.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MistText,
                                        maxLines = 2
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
