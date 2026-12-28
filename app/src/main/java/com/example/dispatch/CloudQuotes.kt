package com.example.dispatch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.FtlLeadStatus
import com.example.data.model.RateStatus
import com.example.data.model.VendorQuoteResponse
import com.example.firebase.CloudFtlLead
import com.example.firebase.FtlRateRepository
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/** Full Truck quotations that Supply Team shared from Cloud Leads, for the signed-in customer. */
@Composable
fun CloudQuotes(repository: FtlRateRepository) {
    val uid: String? = repository.currentUidOrNull()
    var message by remember { mutableStateOf("") }
    val leads by remember(uid) {
        (if (uid == null) emptyFlow<List<CloudFtlLead>>() else repository.observeVendorLeads(uid))
            .catch { message = "Could not load quotations." }
    }.collectAsState(initial = emptyList())
    val open = leads.filter { it.rateStatus == RateStatus.RATE_SHARED && it.leadStatus == FtlLeadStatus.RATE_SHARED }
    if (open.isEmpty() && message.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Quotations from Supply Team", style = MaterialTheme.typography.titleMedium)
        if (message.isNotEmpty()) Text(message)
        open.forEach { lead ->
            val scope = rememberCoroutineScope()
            var note by remember(lead.id) { mutableStateOf("") }
            var busy by remember(lead.id) { mutableStateOf(false) }
            fun respond(response: String) {
                busy = true
                scope.launch {
                    repository.respondToSharedQuote(lead.id, response, note)
                        .onSuccess { message = "Response sent for ${lead.bookingRef}." }
                        .onFailure { message = it.message ?: "Could not send your response." }
                    busy = false
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${lead.bookingRef}: ${lead.originCity} to ${lead.destCity}")
                    Text("Total ₹${lead.sharedTotalAmount?.toLong() ?: 0}, valid until ${lead.sharedValidUntil.orEmpty()}")
                    if (!lead.sharedRemarks.isNullOrBlank()) Text(lead.sharedRemarks)
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(500) },
                        label = { Text("Note (needed to reject or negotiate)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(enabled = !busy, onClick = { respond(VendorQuoteResponse.ACCEPTED) }) { Text("Accept quotation") }
                    OutlinedButton(enabled = !busy, onClick = { respond(VendorQuoteResponse.NEGOTIATION_REQUESTED) }) { Text("Negotiate") }
                    TextButton(enabled = !busy, onClick = { respond(VendorQuoteResponse.REJECTED) }) { Text("Reject") }
                }
            }
        }
    }
}
