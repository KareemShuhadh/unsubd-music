package com.unsubd.music.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unsubd.music.data.HomeServerMonitor
import com.unsubd.music.data.HomeServerStore
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm
import kotlinx.coroutines.launch

/**
 * Settings for the home-server connection: on/off, address, token and a
 * "Test connection" button. Saving re-syncs the monitor and the library.
 */
@Composable
fun HomeServerDialog(
    onSaved: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { HomeServerStore.get(context) }
    val scope = rememberCoroutineScope()

    var enabled by remember { mutableStateOf(store.enabled) }
    var address by remember { mutableStateOf(store.address) }
    var token by remember { mutableStateOf(store.token) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }

    fun save() {
        store.enabled = enabled
        store.address = address
        store.token = token
        HomeServerMonitor.sync(context)
        onSaved()
    }

    AlertDialog(
        onDismissRequest = { save(); onDismiss() },
        containerColor = OliveSurface,
        title = { Text("Home server", color = TextWarm, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { enabled = !enabled }
                        .padding(vertical = 6.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Stream from my server", color = TextWarm, fontSize = 16.sp)
                        Text(
                            "songs show in the library with a cloud icon",
                            color = Faint, fontSize = 12.sp,
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it; testResult = null },
                    label = { Text("Address", color = Faint) },
                    placeholder = { Text("100.x.y.z:8787", color = Faint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it; testResult = null },
                    label = { Text("Token", color = Faint) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Run server/unsubd_server.py on the computer that has your " +
                        "music. Over Tailscale the address is the machine's " +
                        "Tailscale IP — the connection stays private.",
                    color = Subtle, fontSize = 12.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            testing = true
                            testResult = null
                            // test against what is typed, not what was saved
                            store.enabled = enabled
                            store.address = address
                            store.token = token
                            scope.launch {
                                val ok = HomeServerMonitor.checkNow(context)
                                testing = false
                                testResult = if (ok) "Connected ✓"
                                else "Can't reach the server — check address, " +
                                    "token and that the server is running."
                            }
                        },
                        enabled = !testing && address.isNotBlank() && token.isNotBlank(),
                    ) {
                        Text("Test connection", color = Bone, fontWeight = FontWeight.Bold)
                    }
                    if (testing) {
                        Spacer(Modifier.width(10.dp))
                        CircularProgressIndicator(color = Bone, modifier = Modifier.width(18.dp).height(18.dp))
                    }
                }
                testResult?.let {
                    Text(it, color = if (it.startsWith("Connected")) Bone else Subtle,
                        fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { save(); onDismiss() }) {
                Text("Save", color = Bone, fontWeight = FontWeight.Bold)
            }
        },
    )
}
