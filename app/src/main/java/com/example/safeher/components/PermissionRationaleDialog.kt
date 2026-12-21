package com.example.safeher.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun PermissionRationaleDialog(
    permissionName: String,
    rationaleText: String,
    isPermanentlyDenied: Boolean = false,
    onDismiss: () -> Unit,
    onGrant: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "$permissionName Permission Required") },
        text = {
            Text(
                text = if (isPermanentlyDenied) {
                    "$rationaleText\n\nPermission was permanently denied. Please tap 'App Settings' to enable it in system settings."
                } else {
                    rationaleText
                }
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (isPermanentlyDenied) {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                        onDismiss()
                    } else {
                        onGrant()
                    }
                }
            ) {
                Text(if (isPermanentlyDenied) "Open App Settings" else "Grant Permission")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
