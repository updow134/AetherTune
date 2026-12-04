package com.aethertune.optimizer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aethertune.optimizer.ui.theme.Ink
import com.aethertune.optimizer.ui.theme.TextDim
import com.aethertune.optimizer.ui.theme.TextMain
import com.aethertune.optimizer.ui.theme.Violet
import kotlinx.coroutines.launch

private data class Dest(val route: String, val label: String)

private val dests = listOf(
    Dest("dashboard", "Painel"),
    Dest("performance", "Desempenho"),
    Dest("memory", "Memória"),
    Dest("optimize", "Otimização"),
    Dest("tools", "Ferramentas"),
    Dest("system", "Sistema"),
    Dest("settings", "Configurações"),
    Dest("about", "Sobre"),
)

private val tabs = listOf(
    Dest("dashboard", "Início"),
    Dest("performance", "Performance"),
    Dest("tools", "Ferramentas"),
    Dest("settings", "Ajustes"),
)

@Composable
fun AetherTuneNav(vm: OptimizerViewModel) {
    val nav = rememberNavController()
    val drawer = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val back by nav.currentBackStackEntryAsState()
    val current = back?.destination?.route ?: "dashboard"
    val open: () -> Unit = { scope.launch { drawer.open() } }
    val go: (String) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo("dashboard") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        scope.launch { drawer.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Ink, modifier = Modifier.width(280.dp)) {
                Column(Modifier.fillMaxHeight().padding(20.dp)) {
                    Text("AetherTune", color = TextMain, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                    Text("v1.3.0", color = Violet, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = Violet.copy(0.35f))
                    Spacer(Modifier.height(8.dp))
                    dests.forEach { dest ->
                        NavigationDrawerItem(
                            label = { Text(dest.label) },
                            selected = current == dest.route,
                            onClick = { go(dest.route) },
                            modifier = Modifier.padding(vertical = 2.dp),
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = Violet.copy(0.22f),
                                unselectedContainerColor = Color.Transparent,
                                selectedTextColor = TextMain,
                                unselectedTextColor = TextDim,
                            ),
                        )
                    }
                }
            }
        },
    ) {
        Column(Modifier.fillMaxHeight().background(Ink)) {
            NavHost(navController = nav, startDestination = "dashboard", modifier = Modifier.weight(1f)) {
                composable("dashboard") { DashboardScreen(vm, open) }
                composable("performance") { PerformanceScreen(vm, open) }
                composable("memory") { MemoryScreen(vm, open) }
                composable("optimize") { OptimizeScreen(vm, open) }
                composable("tools") { ToolsScreen(vm, open) }
                composable("system") { SystemScreen(vm, open) }
                composable("settings") { SettingsScreen(vm, open) }
                composable("about") { AboutScreen(open) }
            }
            NavigationBar(containerColor = Color(0xFF0C0E16)) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = { go(tab.route) },
                        label = { Text(tab.label) },
                        icon = { Spacer(Modifier.width(1.dp)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Violet,
                            selectedTextColor = Violet,
                            unselectedTextColor = TextDim,
                            indicatorColor = Violet.copy(0.18f),
                        ),
                    )
                }
            }
        }
    }
}
