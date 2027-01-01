package com.spaila.mashme.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spaila.mashme.core.model.PeerConnectionState
import com.spaila.mashme.core.model.PeerDevice
import com.spaila.mashme.core.model.TransportStatus
import com.spaila.mashme.presentation.theme.AmberPending
import com.spaila.mashme.presentation.theme.EmeraldConnected
import com.spaila.mashme.presentation.theme.NavyBorder
import com.spaila.mashme.presentation.theme.NavyCard
import com.spaila.mashme.presentation.theme.NavyCardElevated
import com.spaila.mashme.presentation.theme.NavyDeep
import com.spaila.mashme.presentation.theme.RoseAlert
import com.spaila.mashme.presentation.theme.RoyalBlue
import com.spaila.mashme.presentation.theme.RoyalBlueSoft
import com.spaila.mashme.presentation.theme.TextMuted
import com.spaila.mashme.presentation.viewmodel.MashmeUiState

@Composable
fun NearbyDevicesScreen(
    uiState: MashmeUiState,
    onRequestPermissions: () -> Unit,
    onStartAdvertising: () -> Unit,
    onStopAdvertising: () -> Unit,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onRequestConnection: (PeerDevice) -> Unit,
    onAcceptConnection: (PeerDevice) -> Unit,
    onRejectConnection: (PeerDevice) -> Unit,
    onDisconnect: (PeerDevice) -> Unit,
    onOpenChat: (PeerDevice) -> Unit
) {
    val isAdvertising = uiState.transportStatus == TransportStatus.ADVERTISING ||
        uiState.transportStatus == TransportStatus.ACTIVE_BOTH
    val isDiscovering = uiState.transportStatus == TransportStatus.DISCOVERING ||
        uiState.transportStatus == TransportStatus.ACTIVE_BOTH

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDeep),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Nearby Devices",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Discover and pair with nearby phones using Google Nearby Connections (Bluetooth & Wi-Fi).",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (!uiState.hasNearbyPermissions) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(NavyCard)
                        .border(1.dp, AmberPending.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Permissions Required",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberPending
                    )
                    Text(
                        text = "Bluetooth and Nearby Wi-Fi permissions are required to advertise and discover nearby phones without internet.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = onRequestPermissions,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Allow Nearby Access")
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = if (isAdvertising) onStopAdvertising else onStartAdvertising,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAdvertising) RoyalBlue else NavyCardElevated
                        )
                    ) {
                        Icon(Icons.Rounded.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isAdvertising) "Visible: ON" else "Advertise")
                    }

                    Button(
                        onClick = if (isDiscovering) onStopDiscovery else onStartDiscovery,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDiscovering) RoyalBlue else NavyCardElevated
                        )
                    ) {
                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isDiscovering) "Scanning: ON" else "Discover")
                    }
                }
            }
        }

        if (uiState.peers.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(NavyCard)
                        .border(1.dp, NavyBorder, RoundedCornerShape(18.dp))
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
                            contentDescription = null,
                            tint = RoyalBlueSoft,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No nearby devices found yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Turn on both Advertise and Discover on two phones to pair them.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(uiState.peers, key = { it.endpointId }) { peer ->
                PeerCard(
                    peer = peer,
                    onRequestConnection = { onRequestConnection(peer) },
                    onAcceptConnection = { onAcceptConnection(peer) },
                    onRejectConnection = { onRejectConnection(peer) },
                    onDisconnect = { onDisconnect(peer) },
                    onOpenChat = { onOpenChat(peer) }
                )
            }
        }
    }
}

@Composable
private fun PeerCard(
    peer: PeerDevice,
    onRequestConnection: () -> Unit,
    onAcceptConnection: () -> Unit,
    onRejectConnection: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenChat: () -> Unit
) {
    val statusColor = when (peer.connectionState) {
        PeerConnectionState.CONNECTED -> EmeraldConnected
        PeerConnectionState.AWAITING_LOCAL_APPROVAL,
        PeerConnectionState.REQUESTING_OUTGOING -> AmberPending
        PeerConnectionState.DISCOVERED -> RoyalBlueSoft
        PeerConnectionState.DISCONNECTED -> TextMuted
    }

    val statusText = when (peer.connectionState) {
        PeerConnectionState.DISCOVERED -> "Available nearby"
        PeerConnectionState.REQUESTING_OUTGOING -> "Waiting for peer approval..."
        PeerConnectionState.AWAITING_LOCAL_APPROVAL -> "Incoming connection request"
        PeerConnectionState.CONNECTED -> "Connected"
        PeerConnectionState.DISCONNECTED -> "Disconnected"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(NavyCard)
            .border(1.dp, NavyBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peer.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ID: ${peer.deviceId.take(8)} • $statusText",
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
            }
        }

        if (peer.connectionState == PeerConnectionState.AWAITING_LOCAL_APPROVAL) {
            peer.authenticationToken?.let { code ->
                Text(
                    text = "Verification code: $code",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberPending
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAcceptConnection,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldConnected)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve")
                }
                OutlinedButton(
                    onClick = onRejectConnection,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = RoseAlert, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reject", color = RoseAlert)
                }
            }
        } else if (peer.connectionState == PeerConnectionState.CONNECTED) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenChat,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Chat")
                }
                OutlinedButton(
                    onClick = onDisconnect,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = RoseAlert, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Disconnect", color = RoseAlert)
                }
            }
        } else if (peer.connectionState == PeerConnectionState.DISCOVERED ||
            peer.connectionState == PeerConnectionState.DISCONNECTED
        ) {
            Button(
                onClick = onRequestConnection,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
            ) {
                Text("Request Connection")
            }
        }
    }
}
