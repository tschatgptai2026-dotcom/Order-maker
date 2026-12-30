package com.tokyosat.ordermaker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.TextSecondary

@Composable
fun SalesmanIdDialog(
    currentId: String,
    currentName: String,
    currentCarNo: String,
    onDismiss: () -> Unit,
    onSave: (id: String, name: String, carNo: String) -> Unit
) {
    var salesmanId by remember { mutableStateOf(currentId) }
    var salesmanName by remember { mutableStateOf(currentName) }
    var carNo by remember { mutableStateOf(currentCarNo) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Badge, contentDescription = null, tint = NavyPrimary) },
        title = { Text("Salesman ID Profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter your Salesman ID, Name, and Car No. These will appear automatically on all your order PDFs.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = salesmanId,
                    onValueChange = { salesmanId = it.uppercase() },
                    label = { Text("Salesman ID (e.g. SM-01)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = salesmanName,
                    onValueChange = { salesmanName = it },
                    label = { Text("Salesman Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = carNo,
                    onValueChange = { carNo = it },
                    label = { Text("Car No. (e.g. 15)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                enabled = salesmanId.isNotBlank() || salesmanName.isNotBlank() || carNo.isNotBlank(),
                onClick = { onSave(salesmanId.trim(), salesmanName.trim(), carNo.trim()) }
            ) {
                Text("Save ID")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
