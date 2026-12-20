package com.expensetracker

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.expensetracker.feature.budgets.BudgetsScreen
import com.expensetracker.feature.categories.CategoriesScreen
import com.expensetracker.feature.dashboard.DashboardScreen
import com.expensetracker.feature.debug.NotificationLogScreen
import com.expensetracker.feature.transactions.TransactionsScreen
import com.expensetracker.notifications.ExpenseNotificationListener
import com.expensetracker.ui.theme.ExpenseTrackerTheme
import dagger.hilt.android.AndroidEntryPoint

private sealed class Screen(val route: String, val label: String) {
    data object Dashboard : Screen("dashboard", "Dashboard")
    data object Transactions : Screen("transactions", "Transactions")
    data object Budgets : Screen("budgets", "Budgets")
    data object Categories : Screen("categories", "Categories")
    data object NotifLog : Screen("notif_log", "Debug")
}

private val bottomNavItems = listOf(
    Screen.Dashboard,
    Screen.Transactions,
    Screen.Budgets,
    Screen.Categories,
    Screen.NotifLog,
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExpenseTrackerTheme {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                // Show a one-time prompt if the notification listener permission is not granted.
                var showPermissionDialog by remember {
                    mutableStateOf(!isNotificationListenerEnabled())
                }

                if (showPermissionDialog) {
                    AlertDialog(
                        onDismissRequest = { showPermissionDialog = false },
                        title = { Text("Acceso a notificaciones") },
                        text = {
                            Text(
                                "Para capturar automáticamente tus gastos de BBVA y Hey Banco, " +
                                "activa el acceso a notificaciones para esta app en Ajustes."
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showPermissionDialog = false
                                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }) {
                                Text("Ir a Ajustes")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showPermissionDialog = false }) {
                                Text("Ahora no")
                            }
                        }
                    )
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar {
                            bottomNavItems.forEach { screen ->
                                val icon = when (screen) {
                                        Screen.Dashboard -> Icons.Default.BarChart
                                        Screen.Transactions -> Icons.Default.Receipt
                                        Screen.Budgets -> Icons.Default.Wallet
                                        Screen.Categories -> Icons.Default.Category
                                        Screen.NotifLog -> Icons.Default.BugReport
                                    }
                                NavigationBarItem(
                                    icon = { Icon(icon, contentDescription = screen.label) },
                                    label = { Text(screen.label) },
                                    selected = currentDestination?.hierarchy?.any {
                                        it.route == screen.route
                                    } == true,
                                    onClick = {
                                        navController.navigate(screen.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Dashboard.route,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(Screen.Dashboard.route) { DashboardScreen() }
                        composable(Screen.Transactions.route) { TransactionsScreen() }
                        composable(Screen.Budgets.route) { BudgetsScreen() }
                        composable(Screen.Categories.route) { CategoriesScreen() }
                        composable(Screen.NotifLog.route) { NotificationLogScreen() }
                    }
                }
            }
        }
    }

    /**
     * Returns true if [ExpenseNotificationListener] is currently enabled in
     * Settings → Notifications → Notification Access.
     */
    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val cn = ComponentName(this, ExpenseNotificationListener::class.java)
        return flat.split(":").any { part ->
            TextUtils.equals(part.trim(), cn.flattenToString())
        }
    }
}
