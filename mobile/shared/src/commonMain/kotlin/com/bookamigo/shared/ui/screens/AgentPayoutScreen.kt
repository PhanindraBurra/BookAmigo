package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch

@Composable
fun AgentPayoutMethodScreen(apiClient: BookAmigoApiClient) {
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf("UPI") }
    var value by remember { mutableStateOf("") }
    var ifsc by remember { mutableStateOf("") }
    var masked by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { when (val result = apiClient.getPayoutMethod()) { is ApiResult.Success -> masked = result.data["payoutMethod"]; is ApiResult.Error -> status = "Unable to load payout details." } }
    val valid = if (type == "UPI") Regex("^[\\w.-]+@[\\w.-]+$").matches(value.trim()) else Regex("^\\d{9,18}$").matches(value.trim()) && Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(ifsc.trim())
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BookAmigoSectionHeader("Payout method", "Secure UPI or bank destination")
        Text("Your payout destination is protected and shown masked. Existing payout history is unchanged.", style = MaterialTheme.typography.bodySmall)
        BookAmigoCard {
            masked?.let { Text("Saved destination: $it", style = MaterialTheme.typography.titleMedium) }
            BookAmigoSecondaryButton(text = if (type == "UPI") "Use bank account" else "Use UPI", onClick = { type = if (type == "UPI") "BANK" else "UPI"; value = ""; ifsc = "" })
            if (type == "UPI") BookAmigoTextField(value = value, onValueChange = { value = it }, label = "UPI ID")
            else {
                BookAmigoTextField(value = value, onValueChange = { if (it.all(Char::isDigit)) value = it }, label = "Bank account number")
                BookAmigoTextField(value = ifsc, onValueChange = { ifsc = it.uppercase() }, label = "IFSC code")
            }
            BookAmigoPrimaryButton(text = if (saving) "Saving…" else "Save payout method", enabled = valid && !saving, onClick = {
                scope.launch {
                    saving = true
                    val result = apiClient.updatePayoutMethod(type, value.trim(), ifsc.trim().ifBlank { null })
                    when (result) { is ApiResult.Success -> { masked = result.data["payoutMethod"]; status = "Payout method saved securely." }; is ApiResult.Error -> status = result.message }
                    saving = false
                }
            })
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
