package com.dialectical.council.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dialectical.council.AppContainer
import com.dialectical.council.ui.screens.diwan.DiwanArchiveScreen
import com.dialectical.council.ui.screens.diwan.DiwanArchiveViewModel
import com.dialectical.council.ui.screens.settings.SettingsScreen
import com.dialectical.council.ui.screens.settings.SettingsViewModel
import com.dialectical.council.ui.screens.stage.CouncilStageScreen
import com.dialectical.council.ui.screens.stage.CouncilStageViewModel
import com.dialectical.council.ui.screens.vault.KnowledgeVaultScreen
import com.dialectical.council.ui.screens.vault.KnowledgeVaultViewModel
import com.dialectical.council.ui.theme.CouncilColors
import kotlinx.coroutines.launch

enum class CouncilDestination(
    val label: String,
    val icon: ImageVector
) {
    STAGE("المسرح", Icons.Rounded.AutoAwesome),
    VAULT("الخزينة", Icons.Rounded.MenuBook),
    DIWAN("الديوان", Icons.Rounded.FormatQuote),
    SETTINGS("المحرك", Icons.Rounded.Tune)
}

@Composable
fun CouncilAppRoot(container: AppContainer) {
    var currentDestination by rememberSaveable { mutableStateOf(CouncilDestination.STAGE) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val showSnackbar: (String) -> Unit = remember {
        { message ->
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    val stageViewModel: CouncilStageViewModel = viewModel(
        factory = CouncilStageViewModel.Factory(
            repository = container.knowledgeRepository,
            orchestrator = container.councilOrchestrator,
            exporter = container.sessionMarkdownExporter,
            settingsStore = container.secureSettingsStore
        )
    )
    val vaultViewModel: KnowledgeVaultViewModel = viewModel(
        factory = KnowledgeVaultViewModel.Factory(
            repository = container.knowledgeRepository,
            contextRetriever = container.localContextRetriever
        )
    )
    val diwanViewModel: DiwanArchiveViewModel = viewModel(
        factory = DiwanArchiveViewModel.Factory(
            repository = container.knowledgeRepository,
            exporter = container.sessionMarkdownExporter
        )
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            settingsStore = container.secureSettingsStore,
            sseClient = container.openRouterSseClient
        )
    )

    Scaffold(
        containerColor = CouncilColors.StageObsidian,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = CouncilColors.NavBarObsidian,
                contentColor = CouncilColors.IvoryText
            ) {
                CouncilDestination.entries.forEach { destination ->
                    val selected = currentDestination == destination
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentDestination = destination },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label
                            )
                        },
                        label = {
                            Text(text = destination.label, fontSize = 11.5.sp)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CouncilColors.StageObsidian,
                            selectedTextColor = CouncilColors.AntiqueGold,
                            indicatorColor = CouncilColors.AntiqueGold,
                            unselectedIconColor = CouncilColors.AshText,
                            unselectedTextColor = CouncilColors.DimText
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentDestination) {
                CouncilDestination.STAGE -> CouncilStageScreen(
                    viewModel = stageViewModel,
                    onShowSnackbar = showSnackbar
                )

                CouncilDestination.VAULT -> KnowledgeVaultScreen(
                    viewModel = vaultViewModel,
                    onShowSnackbar = showSnackbar
                )

                CouncilDestination.DIWAN -> DiwanArchiveScreen(
                    viewModel = diwanViewModel,
                    onOpenSessionInStage = { sessionId ->
                        stageViewModel.openSession(sessionId)
                        currentDestination = CouncilDestination.STAGE
                    },
                    onShowSnackbar = showSnackbar
                )

                CouncilDestination.SETTINGS -> SettingsScreen(
                    viewModel = settingsViewModel,
                    onShowSnackbar = showSnackbar
                )
            }
        }
    }
}
