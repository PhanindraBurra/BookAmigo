package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.*
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch

@Composable
fun CustomerHomeScreen(
    userName: String?,
    apiClient: BookAmigoApiClient,
    onSelectCategory: (ServiceCategoryDto) -> Unit,
) {
    var categories by remember { mutableStateOf<List<ServiceCategoryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        error = null
        when (val res = apiClient.getCategories()) {
            is ApiResult.Success -> categories = res.data.categories
            is ApiResult.Error -> error = "${res.code}: ${res.message}"
        }
        loading = false
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            BookAmigoCard {
                Text("Welcome, ${userName ?: "Customer"}", fontWeight = FontWeight.Bold)
                Text("Browse verified home services in Rajahmundry.")
            }
        }
        if (loading) {
            item { BookAmigoSkeletonCard() }
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item { BookAmigoErrorBanner(error!!) }
        } else if (categories.isEmpty()) {
            item { BookAmigoEmptyState("No Service Categories", "Categories will appear once configured in BookAmigo-Dev.") }
        } else {
            items(categories) { cat ->
                BookAmigoCard(modifier = Modifier.clickable { onSelectCategory(cat) }) {
                    Text(cat.name, fontWeight = FontWeight.SemiBold)
                    if (!cat.group.isNullOrBlank()) BookAmigoStatusBadge(label = cat.group)
                }
            }
        }
    }
}

@Composable
fun CustomerServicesScreen(
    categoryId: String,
    categoryName: String,
    apiClient: BookAmigoApiClient,
    onSelectService: (ServiceDto) -> Unit,
) {
    var services by remember(categoryId) { mutableStateOf<List<ServiceDto>>(emptyList()) }
    var loading by remember(categoryId) { mutableStateOf(true) }
    var error by remember(categoryId) { mutableStateOf<String?>(null) }

    LaunchedEffect(categoryId) {
        loading = true
        error = null
        when (val res = apiClient.getServices(categoryId)) {
            is ApiResult.Success -> services = res.data.services
            is ApiResult.Error -> error = "${res.code}: ${res.message}"
        }
        loading = false
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(categoryName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item { BookAmigoErrorBanner(error!!) }
        } else if (services.isEmpty()) {
            item { BookAmigoEmptyState("No Services", "No active services in this category.") }
        } else {
            items(services) { svc ->
                BookAmigoCard(modifier = Modifier.clickable { onSelectService(svc) }) {
                    Text(svc.name, fontWeight = FontWeight.SemiBold)
                    Text("Base price: ₹${svc.basePrice / 100}/hr")
                }
            }
        }
    }
}

@Composable
fun CustomerBookScreen(
    service: ServiceDto,
    apiClient: BookAmigoApiClient,
    onBookingCreated: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var addresses by remember { mutableStateOf<List<AddressDto>>(emptyList()) }
    var selectedAddressId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        when (val res = apiClient.getAddresses()) {
            is ApiResult.Success -> {
                addresses = res.data.addresses
                selectedAddressId = addresses.firstOrNull()?.id
            }
            is ApiResult.Error -> error = "${res.code}: ${res.message}"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        BookAmigoCard {
            Text(service.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Price: ₹${service.basePrice / 100}/hr")
        }
        if (error != null) BookAmigoErrorBanner(error!!)
        if (addresses.isEmpty()) {
            BookAmigoEmptyState("No Saved Addresses", "Add an address in your profile to book.")
        } else {
            addresses.forEach { addr ->
                BookAmigoCard(modifier = Modifier.clickable { selectedAddressId = addr.id }) {
                    Text("${addr.label} · ${addr.city}", fontWeight = FontWeight.SemiBold)
                    Text(addr.line1)
                    if (selectedAddressId == addr.id) BookAmigoStatusBadge(label = "Selected", isPositive = true)
                }
            }
        }
        BookAmigoPrimaryButton(
            text = "Confirm Booking",
            loading = loading,
            enabled = selectedAddressId != null,
            onClick = {
                val addrId = selectedAddressId ?: return@BookAmigoPrimaryButton
                scope.launch {
                    loading = true
                    error = null
                    when (val res = apiClient.createBooking(service.id, addrId, "2026-12-08T10:00:00.000Z")) {
                        is ApiResult.Success -> onBookingCreated()
                        is ApiResult.Error -> error = "${res.code}: ${res.message}"
                    }
                    loading = false
                }
            },
        )
    }
}

@Composable
fun CustomerBookingsScreen(apiClient: BookAmigoApiClient) {
    val scope = rememberCoroutineScope()
    var bookings by remember { mutableStateOf<List<BookingSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val res = apiClient.getCustomerBookings()) {
                is ApiResult.Success -> bookings = res.data.bookings
                is ApiResult.Error -> error = "${res.code}: ${res.message}"
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item { BookAmigoErrorBanner(error!!) }
        } else if (bookings.isEmpty()) {
            item { BookAmigoEmptyState("No Bookings Yet", "Your upcoming and past bookings will appear here.") }
        } else {
            items(bookings) { b ->
                BookAmigoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Booking #${b.id.takeLast(6)}", fontWeight = FontWeight.SemiBold)
                        BookAmigoStatusBadge(label = b.status, isPositive = b.status == "COMPLETED")
                    }
                    Text("Total: ₹${b.totalAmount / 100}")
                    if (b.status in listOf("PENDING_PAYMENT", "AWAITING_AGENT", "ACCEPTED")) {
                        BookAmigoSecondaryButton(
                            text = "Cancel Booking",
                            onClick = {
                                scope.launch {
                                    when (val res = apiClient.cancelBooking(b.id)) {
                                        is ApiResult.Success -> refresh()
                                        is ApiResult.Error -> error = "${res.code}: ${res.message}"
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
