package io.dualmesh.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.dualmesh.app.DualMeshManager
import io.dualmesh.app.backend.MultiDeviceBackend
import io.dualmesh.app.model.ConnectionState
import io.dualmesh.app.model.MeshNetwork

internal enum class AppDestination(val label: String) {
    CHANNELS("Channels"), NODES("Nodes"), MAP("Map"), SETTINGS("Settings"), CONNECTIONS("Connections"),
}

@Composable
internal fun DestinationIcon(destination: AppDestination) {
    val icon = when (destination) {
        AppDestination.CHANNELS -> io.dualmesh.app.R.drawable.ic_nav_forum
        AppDestination.NODES -> io.dualmesh.app.R.drawable.ic_nav_nodes
        AppDestination.MAP -> io.dualmesh.app.R.drawable.ic_nav_map
        AppDestination.SETTINGS -> io.dualmesh.app.R.drawable.ic_nav_settings
        AppDestination.CONNECTIONS -> io.dualmesh.app.R.drawable.ic_map_radio
    }
    // Unselected tabs hide their text label, so the icon carries the name for accessibility.
    Icon(androidx.compose.ui.res.painterResource(icon), contentDescription = destination.label, modifier = Modifier.size(24.dp))
}

@Composable
internal fun RadioSettingsScreen(manager: DualMeshManager, layout: PhoneLayoutMode,
    onLayoutChange: (PhoneLayoutMode) -> Unit, onPacketLogs: () -> Unit) {
    val mc by manager.meshCore.deviceConnections.collectAsStateWithLifecycle()
    val mt by manager.meshtastic.deviceConnections.collectAsStateWithLifecycle()
    val connections = mt + mc
    val nodes by manager.nodes.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text("Settings", Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge)
            NodeSectionHeader("Radios")
        }
        items(connections, key = { MultiDeviceBackend.targetId(it.profile) }) { connection ->
            val id = MultiDeviceBackend.targetId(connection.profile)
            val connected = connection.state == ConnectionState.CONNECTED
            val ownNode = ownNodeFor(nodes, id)
            Surface(
                onClick = { editingId = id }, enabled = connected,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), color = ModalSurface,
                border = androidx.compose.foundation.BorderStroke(1.5.dp, if (connected) SignalGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    if (ownNode != null) NodeChip(ownNode) else MeshTag(connection.profile.network)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(connection.profile.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${connection.profile.network.label} · ${connection.profile.transport.displayName()} · ${connection.state.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.labelMedium, color = if (connected) SignalGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(if (connected) "Configure ›" else "Connect first", style = MaterialTheme.typography.labelLarge, color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            if (connections.isEmpty()) Text("Choose a radio in Connections to view its settings.", Modifier.padding(16.dp))
            Spacer(Modifier.height(16.dp))
            NodeSectionHeader("App")
            Text("Phone layout", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyLarge)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhoneLayoutMode.entries.forEach { mode ->
                    FilterChip(selected = layout == mode, onClick = { onLayoutChange(mode) }, label = { Text(mode.label) })
                }
            }
            Text("Focused shows one mesh; Stacked shows both. Tablets use side by side.", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
            ListItem(headlineContent = { Text("Packet logs") }, supportingContent = { Text("Inspect or record protocol traffic") },
                trailingContent = { Text("›") }, modifier = Modifier.clickable(onClick = onPacketLogs))
        }
    }
    val editing = connections.firstOrNull { MultiDeviceBackend.targetId(it.profile) == editingId }
    if (editing != null) {
        val backend = if (editing.profile.network == MeshNetwork.MESHCORE) manager.meshCore else manager.meshtastic
        val access = backend.settingsFor(editingId!!)
        if (access != null) RadioSettingsDialog(access, editing.profile.name, editing.state == ConnectionState.CONNECTED, onDismiss = { editingId = null })
    }
}
