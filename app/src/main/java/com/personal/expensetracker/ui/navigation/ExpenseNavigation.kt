package com.personal.expensetracker.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.personal.expensetracker.ui.LedgerUiState
import com.personal.expensetracker.ui.LedgerViewModel
import com.personal.expensetracker.ui.addtransaction.TransactionEditor
import com.personal.expensetracker.ui.analytics.AnalyticsScreen
import com.personal.expensetracker.ui.history.HistoryScreen
import com.personal.expensetracker.ui.home.HomeScreen
import com.personal.expensetracker.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

private enum class Destination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    HISTORY("History", Icons.Outlined.History),
    ADD("Add", Icons.Outlined.Add),
    ANALYTICS("Analytics", Icons.Outlined.BarChart),
    SETTINGS("Settings", Icons.Outlined.Settings),
}

@Composable
fun ExpenseNavigation(state: LedgerUiState, model: LedgerViewModel) {
    val controller = rememberNavController()
    val entry by controller.currentBackStackEntryAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (String) -> Unit = { message ->
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun open(destination: Destination) {
        controller.navigate(destination.name) {
            popUpTo(controller.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = entry?.destination?.route == destination.name,
                        onClick = { open(destination) },
                        icon = {
                            if (destination == Destination.ADD) {
                                Surface(
                                    modifier = Modifier.size(42.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(destination.icon, contentDescription = null)
                                    }
                                }
                            } else {
                                Icon(destination.icon, contentDescription = null)
                            }
                        },
                        label = { Text(destination.label) },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.loading) LinearProgressIndicator()
            state.readError?.let {
                Text(it, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
            }
            NavHost(
                navController = controller,
                startDestination = Destination.HOME.name,
                modifier = Modifier.weight(1f),
            ) {
                composable(Destination.HOME.name) { HomeScreen(state) { open(Destination.HISTORY) } }
                composable(Destination.HISTORY.name) { HistoryScreen(state, model, notify) }
                composable(Destination.ADD.name) { TransactionEditor(state, model, notify = notify) }
                composable(Destination.ANALYTICS.name) { AnalyticsScreen(state) }
                composable(Destination.SETTINGS.name) { SettingsScreen(state, model, notify) }
            }
        }
    }
}
