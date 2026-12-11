package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.bookamigo.shared.model.SupportTicketDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch

@Composable
fun SupportScreen(apiClient: BookAmigoApiClient) {
    val scope = rememberCoroutineScope()
    var tickets by remember { mutableStateOf<List<SupportTicketDto>>(emptyList()) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { when (val result = apiClient.getSupportTickets()) { is ApiResult.Success -> tickets = result.data.tickets; is ApiResult.Error -> status = "Support history is temporarily unavailable." } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Support & payment help", style = MaterialTheme.typography.headlineSmall)
        Text("Never include OTPs, passwords or full bank details. Include a booking reference when you need payment help.", style = MaterialTheme.typography.bodySmall)
        BookAmigoCard {
            Text("Create a support request", style = MaterialTheme.typography.titleMedium)
            BookAmigoTextField(value = subject, onValueChange = { subject = it }, label = "Subject")
            BookAmigoTextField(value = message, onValueChange = { message = it }, label = "Describe the issue")
            BookAmigoPrimaryButton(text = "Send to support", enabled = subject.trim().length >= 3 && message.trim().length >= 10, onClick = {
                scope.launch {
                    when (val result = apiClient.createSupportTicket(subject.trim(), message.trim())) {
                        is ApiResult.Success -> { tickets = listOf(result.data.ticket) + tickets; subject = ""; message = ""; status = "Request submitted" }
                        is ApiResult.Error -> status = result.message
                    }
                }
            })
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        BookAmigoCard {
            Text("Payment FAQs", style = MaterialTheme.typography.titleMedium)
            Text("Payment status is confirmed from the booking record. Failed payments remain visible for support review; retry is enabled only when the payment provider is configured.", style = MaterialTheme.typography.bodySmall)
        }
        tickets.forEach { ticket ->
            BookAmigoCard { Text(ticket.subject, style = MaterialTheme.typography.titleMedium); Text(ticket.status); Text(ticket.message, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
