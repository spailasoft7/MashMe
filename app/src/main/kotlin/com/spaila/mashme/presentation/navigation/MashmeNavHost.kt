package com.spaila.mashme.presentation.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.spaila.mashme.core.model.PeerConnectionState
import com.spaila.mashme.presentation.screens.ChatDetailScreen
import com.spaila.mashme.presentation.screens.ChatsScreen
import com.spaila.mashme.presentation.screens.HomeScreen
import com.spaila.mashme.presentation.screens.NearbyDevicesScreen
import com.spaila.mashme.presentation.screens.SettingsScreen
import com.spaila.mashme.presentation.theme.NavyDeep
import com.spaila.mashme.presentation.theme.NavySurface
import com.spaila.mashme.presentation.theme.RoyalBlue
import com.spaila.mashme.presentation.theme.RoyalBlueSoft
import com.spaila.mashme.presentation.theme.TextMuted
import com.spaila.mashme.presentation.theme.TextPrimary
import com.spaila.mashme.presentation.viewmodel.MashmeViewModel

private sealed class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    data object Home : BottomTab("home", "Home", Icons.Rounded.Home)
    data object Chats : BottomTab("chats", "Chats", Icons.Rounded.ChatBubble)
    data object Nearby : BottomTab("nearby", "Nearby", Icons.Rounded.Hub)
    data object Settings : BottomTab("settings", "Settings", Icons.Rounded.Settings)
}

@Composable
fun MashmeNavHost(
    viewModel: MashmeViewModel,
    onRequestPermissions: () -> Unit
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.lastError) {
        val err = uiState.lastError
        if (err != null) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    val tabs = listOf(BottomTab.Home, BottomTab.Chats, BottomTab.Nearby, BottomTab.Settings)
    val showBottomBar = tabs.any { it.route == currentRoute }

    Scaffold(
        containerColor = NavyDeep,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = NavySurface) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(BottomTab.Home.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = RoyalBlueSoft,
                                selectedTextColor = TextPrimary,
                                indicatorColor = RoyalBlue.copy(alpha = 0.22f),
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(
                navController = navController,
                startDestination = BottomTab.Home.route
            ) {
                composable(BottomTab.Home.route) {
                    HomeScreen(
                        uiState = uiState,
                        onToggleMeshRadio = viewModel::toggleMeshRadio,
                        onRequestPermissions = onRequestPermissions,
                        onOpenNearby = { navController.navigate(BottomTab.Nearby.route) },
                        onOpenChats = { navController.navigate(BottomTab.Chats.route) },
                        onOpenSettings = { navController.navigate(BottomTab.Settings.route) },
                        onOpenConversation = { convo ->
                            navController.navigate(
                                "chat/${Uri.encode(convo.conversationId)}/${Uri.encode(convo.peerName)}"
                            )
                        }
                    )
                }

                composable(BottomTab.Chats.route) {
                    ChatsScreen(
                        conversations = uiState.conversations,
                        onOpenConversation = { convo ->
                            navController.navigate(
                                "chat/${Uri.encode(convo.conversationId)}/${Uri.encode(convo.peerName)}"
                            )
                        }
                    )
                }

                composable(BottomTab.Nearby.route) {
                    NearbyDevicesScreen(
                        uiState = uiState,
                        onRequestPermissions = onRequestPermissions,
                        onStartAdvertising = viewModel::startAdvertising,
                        onStopAdvertising = viewModel::stopAdvertising,
                        onStartDiscovery = viewModel::startDiscovery,
                        onStopDiscovery = viewModel::stopDiscovery,
                        onRequestConnection = viewModel::requestConnection,
                        onAcceptConnection = viewModel::acceptConnection,
                        onRejectConnection = viewModel::rejectConnection,
                        onDisconnect = viewModel::disconnectPeer,
                        onOpenChat = { peer ->
                            viewModel.openChatWithPeer(peer) { conversationId, peerName ->
                                navController.navigate(
                                    "chat/${Uri.encode(conversationId)}/${Uri.encode(peerName)}"
                                )
                            }
                        }
                    )
                }

                composable(BottomTab.Settings.route) {
                    SettingsScreen(
                        uiState = uiState,
                        onUpdateDisplayName = viewModel::updateDisplayName
                    )
                }

                composable(
                    route = "chat/{conversationId}/{peerName}",
                    arguments = listOf(
                        navArgument("conversationId") { type = NavType.StringType },
                        navArgument("peerName") { type = NavType.StringType }
                    )
                ) { entry ->
                    val conversationId = Uri.decode(entry.arguments?.getString("conversationId") ?: "")
                    val peerName = Uri.decode(entry.arguments?.getString("peerName") ?: "Peer")
                    val messages by viewModel.observeMessages(conversationId)
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val isConnected = uiState.peers.any {
                        it.deviceId == conversationId &&
                            it.connectionState == PeerConnectionState.CONNECTED
                    }

                    LaunchedEffect(conversationId) {
                        viewModel.markConversationRead(conversationId)
                    }

                    ChatDetailScreen(
                        peerName = peerName,
                        isPeerConnected = isConnected,
                        messages = messages,
                        onBack = { navController.popBackStack() },
                        onSendMessage = { text ->
                            viewModel.sendMessage(conversationId, peerName, text)
                        }
                    )
                }
            }
        }
    }
}
