package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Plumbing
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bookamigo.shared.model.*
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.InteractiveLocationPickerMap
import com.bookamigo.shared.platform.createLocationProvider
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.*
import com.bookamigo.shared.util.formatDurationLabel
import com.bookamigo.shared.util.formatIstDateTime
import com.bookamigo.shared.util.formatIstTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import bookamigo.shared.generated.resources.Res
import bookamigo.shared.generated.resources.rajahmundry_bridge_hero
import bookamigo.shared.generated.resources.service_category_babysitters
import bookamigo.shared.generated.resources.service_category_bridal_makeup
import bookamigo.shared.generated.resources.service_category_cleaning
import bookamigo.shared.generated.resources.service_category_drivers
import bookamigo.shared.generated.resources.service_category_elder_care
import bookamigo.shared.generated.resources.service_category_electrical
import bookamigo.shared.generated.resources.service_category_flower_decorations
import bookamigo.shared.generated.resources.service_category_gardening
import bookamigo.shared.generated.resources.service_category_handymen
import bookamigo.shared.generated.resources.service_category_home_cooks
import bookamigo.shared.generated.resources.service_category_laundry
import bookamigo.shared.generated.resources.service_category_packers_movers
import bookamigo.shared.generated.resources.service_category_personal_trainers
import bookamigo.shared.generated.resources.service_category_plumbing
import bookamigo.shared.generated.resources.service_category_rent_a_car
import bookamigo.shared.generated.resources.service_category_saree_draping
import bookamigo.shared.generated.resources.service_category_tech_support
import bookamigo.shared.generated.resources.service_category_tutors
import bookamigo.shared.generated.resources.service_banner_cleaning
import bookamigo.shared.generated.resources.service_banner_electrical
import bookamigo.shared.generated.resources.service_banner_plumbing
import org.jetbrains.compose.resources.painterResource

@Composable
fun CustomerProfileScreen(
    user: AuthUser?,
    apiClient: BookAmigoApiClient,
    onOpenBookings: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenSupport: () -> Unit,
    onUserUpdated: (AuthUser) -> Unit = {},
    onLogout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var confirmLogout by remember { mutableStateOf(false) }
    var loggingOut by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf(false) }
    var editName by remember(user?.id, user?.name) { mutableStateOf(user?.name.orEmpty()) }
    var savingProfile by remember { mutableStateOf(false) }
    var profileStatus by remember { mutableStateOf<String?>(null) }
    var profileError by remember { mutableStateOf<String?>(null) }

    if (showLegalDialog) {
        TermsConsentDialog(
            requireAcceptance = false,
            onDismiss = { showLegalDialog = false },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
            Text("Your BookAmigo account", color = BookAmigoColors.NightNavySecondary)
        }
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = BookAmigoColors.NightNavyPrimary)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Default.AccountCircle, contentDescription = "Profile avatar", tint = BookAmigoColors.GoldenYellowAccent, modifier = Modifier.size(54.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(user?.name?.ifBlank { "BookAmigo customer" } ?: "BookAmigo customer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.OnDark)
                            user?.email?.takeIf { it.isNotBlank() }?.let { email ->
                                Text(email, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.OnDark.copy(alpha = .82f))
                            }
                            user?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                                Text(phone, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.GoldenYellowHighlight)
                            }
                        }
                    }
                }
            }
        }
        item {
            Text("Your account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BookAmigoAccountShortcut("▣", "Bookings", onOpenBookings, Modifier.weight(1f))
                BookAmigoAccountShortcut("◉", "Alerts", onOpenAlerts, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BookAmigoAccountShortcut("₹", "Wallet", onOpenWallet, Modifier.weight(1f))
                BookAmigoAccountShortcut("?", "Support", onOpenSupport, Modifier.weight(1f))
            }
        }
        item {
            BookAmigoCard {
                Text("Account settings", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                Text("Update your display name and review BookAmigo's privacy and legal policies.", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                BookAmigoTextField(
                    value = editName,
                    onValueChange = { editName = it; profileStatus = null; profileError = null },
                    label = "Full Name",
                )
                profileStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.SemiBold) }
                profileError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.ErrorRed) }
                BookAmigoPrimaryButton(
                    text = "Save profile",
                    loading = savingProfile,
                    onClick = {
                        val trimmed = editName.trim()
                        if (trimmed.isEmpty()) {
                            profileError = "Please enter your name."
                            return@BookAmigoPrimaryButton
                        }
                        savingProfile = true
                        profileStatus = null
                        profileError = null
                        scope.launch {
                            when (val res = apiClient.updateProfile(trimmed, user?.phone.orEmpty())) {
                                is ApiResult.Success -> {
                                    user?.copy(name = trimmed)?.let { updated ->
                                        apiClient.updateStoredUser(updated)
                                        onUserUpdated(updated)
                                    }
                                    profileStatus = "Profile updated."
                                }
                                is ApiResult.Error -> profileError = customerError(res.message)
                            }
                            savingProfile = false
                        }
                    },
                )
                BookAmigoSecondaryButton(
                    text = "Terms of Service & Privacy Policy",
                    onClick = { showLegalDialog = true },
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { if (!loggingOut) confirmLogout = true },
                    enabled = !loggingOut && !deletingAccount,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BookAmigoColors.ErrorRed),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoColors.ErrorRed),
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (loggingOut) "Logging out…" else "Log out")
                }
                TextButton(
                    onClick = { if (!deletingAccount) confirmDelete = true },
                    enabled = !loggingOut && !deletingAccount,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (deletingAccount) "Deleting account…" else "Delete account",
                        color = BookAmigoColors.NightNavySecondary,
                    )
                }
            }
        }
    }
    if (confirmLogout) AlertDialog(
        onDismissRequest = { if (!loggingOut) confirmLogout = false },
        title = { Text("Log out of BookAmigo?") },
        text = { Text("You will need to sign in again to access your account and bookings.") },
        dismissButton = { TextButton(onClick = { confirmLogout = false }, enabled = !loggingOut) { Text("Cancel") } },
        confirmButton = {
            TextButton(onClick = {
                if (!loggingOut) {
                    loggingOut = true
                    scope.launch {
                        apiClient.logout()
                        confirmLogout = false
                        onLogout()
                    }
                }
            }, enabled = !loggingOut) { Text("Log out", color = BookAmigoColors.ErrorRed) }
        },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { if (!deletingAccount) confirmDelete = false },
        title = { Text("Delete your account?") },
        text = { Text("This permanently removes your personal details after any active bookings are resolved. Tax and payment records are retained as required by law.") },
        dismissButton = { TextButton(onClick = { confirmDelete = false }, enabled = !deletingAccount) { Text("Cancel") } },
        confirmButton = {
            TextButton(onClick = {
                if (!deletingAccount) {
                    deletingAccount = true
                    profileError = null
                    scope.launch {
                        when (val res = apiClient.deleteAccount()) {
                            is ApiResult.Success -> {
                                apiClient.logout()
                                confirmDelete = false
                                onLogout()
                            }
                            is ApiResult.Error -> {
                                confirmDelete = false
                                profileError = res.message
                            }
                        }
                        deletingAccount = false
                    }
                }
            }, enabled = !deletingAccount) { Text("Delete", color = BookAmigoColors.ErrorRed) }
        },
    )
}

@Composable
fun FavoritesScreen(apiClient: BookAmigoApiClient) {
    val scope = rememberCoroutineScope()
    var favorites by remember { mutableStateOf<List<FavoriteDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    fun refresh() { scope.launch { loading = true; error = null; when (val result = apiClient.getFavorites()) { is ApiResult.Success -> favorites = result.data.favorites; is ApiResult.Error -> error = "Saved professionals unavailable (${result.code}). Please try again." }; loading = false } }
    LaunchedEffect(Unit) { refresh() }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Saved Professionals", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text("Your trusted professionals, ready when you are.", style = MaterialTheme.typography.bodySmall) }
        if (loading) item { BookAmigoSkeletonCard() }
        else if (error != null) item { BookAmigoErrorBanner(error!!); BookAmigoSecondaryButton(text = "Try again", onClick = { refresh() }) }
        else if (favorites.isEmpty()) item { BookAmigoEmptyState("No saved professionals", "Tap the heart on a professional profile to save it here.") }
        else items(favorites, key = { it.id }) { favorite ->
            BookAmigoCard {
                Text(favorite.agent?.name ?: "Professional", fontWeight = FontWeight.SemiBold)
                favorite.agent?.bio?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                favorite.agent?.experienceYears?.let { Text("$it years experience", style = MaterialTheme.typography.labelMedium) }
                BookAmigoSecondaryButton(text = "Remove", onClick = { scope.launch { if (apiClient.removeFavorite(favorite.agentId) is ApiResult.Success) favorites = favorites.filterNot { it.id == favorite.id } } })
            }
        }
    }
}

private fun customerError(message: String): String = when {
    message.contains("timeout", ignoreCase = true) || message.contains("connect", ignoreCase = true) -> "We couldn't reach BookAmigo right now. Check your connection and try again."
    message.contains("unauthorized", ignoreCase = true) || message.contains("forbidden", ignoreCase = true) -> "Your session needs attention. Please sign in again."
    else -> "Something went wrong. Please try again."
}

private fun bookingsError(code: String, message: String): String = when (code) {
    "SESSION_EXPIRED", "HTTP_401", "UNAUTHORIZED", "SESSION_REVOKED" -> "Your session has expired. Please sign in again."
    "HTTP_403", "FORBIDDEN" -> "You don't have access to these bookings."
    "NETWORK_ERROR" -> "We couldn't connect. Check your internet connection and try again."
    else -> "We couldn't load your bookings right now. Please try again."
}

@Composable
fun BookAmigoAccountShortcut(
    icon: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = BookAmigoColors.WarmBeigeSurface,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            val shortcutIcon = when (label) {
                "Bookings" -> Icons.Default.CalendarMonth
                "Alerts", "Notifications" -> Icons.Default.NotificationsNone
                "Wallet" -> Icons.Default.AccountBalanceWallet
                "Support" -> Icons.Default.HelpOutline
                "Saved", "Saved Professionals" -> Icons.Default.FavoriteBorder
                else -> Icons.Default.AccountCircle
            }
            Icon(shortcutIcon, contentDescription = label, tint = BookAmigoColors.NightNavyPrimary, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AddAddressLocationCard(
    apiClient: BookAmigoApiClient,
    onAddressCreated: (AddressDto) -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val locationProvider = remember { createLocationProvider() }
    var label by remember { mutableStateOf("Home") }
    var line1 by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Rajahmundry") }
    var pincode by remember { mutableStateOf("") }
    var gpsLat by remember { mutableStateOf<Double?>(null) }
    var gpsLng by remember { mutableStateOf<Double?>(null) }
    var mapPreviewLat by remember { mutableStateOf(17.0005) }
    var mapPreviewLng by remember { mutableStateOf(81.7885) }
    var mapMarkerLabel by remember { mutableStateOf("Service Location") }
    var placeSuggestions by remember { mutableStateOf<List<PlaceSuggestionDto>>(emptyList()) }
    var placeSearching by remember { mutableStateOf(false) }
    var suppressSearchFor by remember { mutableStateOf<String?>(null) }
    var pinnedPlaceHint by remember { mutableStateOf<PlaceSuggestionDto?>(null) }
    var mapUserMoved by remember { mutableStateOf(false) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var gpsBusy by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(line1, suppressSearchFor) {
        val trimmed = line1.trim()
        if (suppressSearchFor != null && trimmed == suppressSearchFor?.trim()) {
            placeSuggestions = emptyList()
            placeSearching = false
            return@LaunchedEffect
        }
        if (trimmed.length < 2) {
            placeSuggestions = emptyList()
            placeSearching = false
            return@LaunchedEffect
        }
        placeSearching = true
        delay(280L)
        when (val res = apiClient.searchPlaces(trimmed)) {
            is ApiResult.Success -> placeSuggestions = res.data.suggestions
            is ApiResult.Error -> placeSuggestions = emptyList()
        }
        placeSearching = false
    }

    LaunchedEffect(mapPreviewLat, mapPreviewLng, mapUserMoved) {
        if (!mapUserMoved) return@LaunchedEffect
        delay(450L)
        when (val res = apiClient.reversePlaceLookup(mapPreviewLat, mapPreviewLng)) {
            is ApiResult.Success -> {
                val place = res.data
                pinnedPlaceHint = place
                mapMarkerLabel = place.title
                gpsStatus = "Pinned on map: ${place.title} (${place.city} ${place.pincode})"
                if (line1.isBlank()) {
                    suppressSearchFor = place.line1
                    line1 = place.line1
                }
                if (landmark.isBlank() && place.landmark.isNotBlank()) landmark = place.landmark
                if (place.city.isNotBlank()) city = place.city
                if (pincode.length != 6 && place.pincode.length == 6) pincode = place.pincode
            }
            is ApiResult.Error -> Unit
        }
    }

    BookAmigoCard {
        Text("Add Service Address & GPS Location", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Home", "Work", "Other").forEach { tag ->
                FilterChip(
                    selected = label == tag,
                    onClick = { label = tag },
                    label = { Text(tag) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BookAmigoColors.NightNavyPrimary,
                        selectedLabelColor = BookAmigoColors.GoldenYellowAccent,
                    ),
                )
            }
        }
        BookAmigoTextField(
            value = line1,
            onValueChange = { next ->
                if (next != suppressSearchFor) suppressSearchFor = null
                line1 = next
                error = null
            },
            label = "Search street, area or House / Flat No. (e.g. Devi Chowk)",
        )
        if (placeSearching) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = BookAmigoColors.NightNavyPrimary)
                Text("Searching matching streets & places…", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
            }
        }
        if (placeSuggestions.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    placeSuggestions.take(5).forEachIndexed { idx, sug ->
                        if (idx > 0) HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    suppressSearchFor = sug.line1
                                    line1 = sug.line1
                                    if (sug.landmark.isNotBlank()) landmark = sug.landmark
                                    if (sug.city.isNotBlank()) city = sug.city
                                    if (sug.pincode.length == 6) pincode = sug.pincode
                                    gpsLat = sug.lat
                                    gpsLng = sug.lng
                                    mapPreviewLat = sug.lat
                                    mapPreviewLng = sug.lng
                                    mapMarkerLabel = sug.title
                                    mapUserMoved = false
                                    pinnedPlaceHint = sug
                                    placeSuggestions = emptyList()
                                    gpsStatus = "Selected: ${sug.title} (${sug.city} ${sug.pincode})"
                                    error = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = BookAmigoColors.NightNavyPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sug.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BookAmigoColors.NightNavyPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = sug.subtitle.ifBlank { sug.fullAddress },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BookAmigoColors.NightNavySecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        BookAmigoTextField(value = landmark, onValueChange = { landmark = it }, label = "Landmark (optional)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BookAmigoTextField(value = city, onValueChange = { city = it; error = null }, label = "City", modifier = Modifier.weight(1f))
            BookAmigoTextField(value = pincode, onValueChange = { v -> pincode = v.filter(Char::isDigit).take(6); error = null }, label = "6-digit Pincode", modifier = Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Pin Street / Service Location on Map",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = BookAmigoColors.NightNavyPrimary,
            )
            InteractiveLocationPickerMap(
                latitude = mapPreviewLat,
                longitude = mapPreviewLng,
                markerLabel = mapMarkerLabel,
                onLocationChanged = { newLat, newLng ->
                    mapPreviewLat = newLat
                    mapPreviewLng = newLng
                    gpsLat = newLat
                    gpsLng = newLng
                    mapUserMoved = true
                },
            )
            pinnedPlaceHint?.let { hint ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = hint.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoColors.NightNavySecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (line1.trim() != hint.line1.trim()) {
                        TextButton(
                            onClick = {
                                suppressSearchFor = hint.line1
                                line1 = hint.line1
                                if (hint.landmark.isNotBlank()) landmark = hint.landmark
                                if (hint.city.isNotBlank()) city = hint.city
                                if (hint.pincode.length == 6) pincode = hint.pincode
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text("Fill street from pin", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                scope.launch {
                    gpsBusy = true
                    gpsStatus = null
                    error = null
                    val granted = locationProvider.requestPermission()
                    if (!granted) {
                        gpsStatus = "Location permission is required to pin your GPS coordinates."
                    } else {
                        val sample = locationProvider.getCurrentLocation()
                        if (sample != null) {
                            gpsLat = sample.latitude
                            gpsLng = sample.longitude
                            mapPreviewLat = sample.latitude
                            mapPreviewLng = sample.longitude
                            mapUserMoved = false
                            val geo = locationProvider.reverseGeocode(sample.latitude, sample.longitude)
                            val fallbackPlace = if (geo == null) {
                                (apiClient.reversePlaceLookup(sample.latitude, sample.longitude) as? ApiResult.Success)?.data
                            } else null
                            if (geo != null) {
                                if (line1.isBlank() && geo.line1.isNotBlank()) {
                                    suppressSearchFor = geo.line1
                                    line1 = geo.line1
                                }
                                if (geo.city.isNotBlank()) city = geo.city
                                if (pincode.isBlank() && geo.pincode.length == 6) pincode = geo.pincode
                                if (landmark.isBlank() && !geo.landmark.isNullOrBlank()) landmark = geo.landmark
                                mapMarkerLabel = geo.line1.ifBlank { geo.city }
                                gpsStatus = "Location auto-filled (${sample.latitude.toString().take(7)}, ${sample.longitude.toString().take(7)})"
                            } else if (fallbackPlace != null) {
                                if (line1.isBlank()) {
                                    suppressSearchFor = fallbackPlace.line1
                                    line1 = fallbackPlace.line1
                                }
                                if (fallbackPlace.city.isNotBlank()) city = fallbackPlace.city
                                if (pincode.isBlank() && fallbackPlace.pincode.length == 6) pincode = fallbackPlace.pincode
                                if (landmark.isBlank() && fallbackPlace.landmark.isNotBlank()) landmark = fallbackPlace.landmark
                                mapMarkerLabel = fallbackPlace.title
                                gpsStatus = "Pinned GPS: ${fallbackPlace.title}"
                            } else {
                                gpsStatus = "GPS pinned: ${sample.latitude.toString().take(8)}, ${sample.longitude.toString().take(8)}"
                            }
                        } else {
                            gpsStatus = "GPS signal unavailable indoors — search street above or tap the map."
                        }
                    }
                    gpsBusy = false
                }
            },
            enabled = !gpsBusy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (gpsBusy) "Getting GPS location..." else if (gpsLat != null) "Refresh GPS Location" else "Use Current GPS Location")
        }
        gpsStatus?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodySmall, color = if (gpsLat != null) BookAmigoColors.NightNavyPrimary else BookAmigoColors.NightNavySecondary)
        }
        error?.let { BookAmigoErrorBanner(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            onCancel?.let { cancel ->
                BookAmigoSecondaryButton(text = "Cancel", modifier = Modifier.weight(1f), onClick = cancel)
            }
            BookAmigoPrimaryButton(
                text = "Save Address",
                loading = saving,
                modifier = Modifier.weight(1f),
                onClick = {
                    val trimmedLine = line1.trim()
                    val trimmedCity = city.trim()
                    val trimmedPin = pincode.filter(Char::isDigit).take(6)
                    if (trimmedLine.length < 2 || trimmedCity.length < 2 || trimmedPin.length != 6) {
                        error = "Enter your street address, city, and a valid 6-digit pincode."
                        return@BookAmigoPrimaryButton
                    }
                    scope.launch {
                        saving = true
                        error = null
                        when (val res = apiClient.createAddress(
                            label = label,
                            line1 = trimmedLine,
                            city = trimmedCity,
                            pincode = trimmedPin,
                            landmark = landmark.trim().takeIf { it.isNotEmpty() },
                            lat = gpsLat,
                            lng = gpsLng,
                            isDefault = true,
                        )) {
                            is ApiResult.Success -> onAddressCreated(res.data.address)
                            is ApiResult.Error -> error = res.message
                        }
                        saving = false
                    }
                },
            )
        }
    }
}

@Composable
fun CustomerAddressSelectorScreen(apiClient: BookAmigoApiClient) {
    var addresses by remember { mutableStateOf<List<AddressDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var showAddForm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val result = apiClient.getAddresses()) {
                is ApiResult.Success -> {
                    addresses = result.data.addresses
                    selectedId = result.data.addresses.firstOrNull { it.isDefault }?.id ?: result.data.addresses.firstOrNull()?.id
                    if (addresses.isEmpty()) showAddForm = true
                }
                is ApiResult.Error -> error = customerError(result.message)
            }
            loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    BookAmigoSectionHeader("Choose service address", "Nearest-professional dispatch uses this saved address")
                }
                TextButton(onClick = { showAddForm = !showAddForm }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (showAddForm) "Close" else "Add New")
                }
            }
        }
        if (showAddForm) {
            item {
                AddAddressLocationCard(
                    apiClient = apiClient,
                    onAddressCreated = { created ->
                        addresses = listOf(created) + addresses.filterNot { it.id == created.id }
                        selectedId = created.id
                        showAddForm = false
                    },
                    onCancel = if (addresses.isNotEmpty()) ({ showAddForm = false }) else null,
                )
            }
        }
        if (loading) item { BookAmigoSkeletonCard() }
        else if (error != null) item { BookAmigoErrorBanner(error!!); BookAmigoSecondaryButton("Try again", onClick = { refresh() }) }
        else if (addresses.isEmpty()) item { BookAmigoEmptyState("No saved addresses", "Add an address with GPS location above before booking.") }
        else items(addresses, key = { it.id }) { address ->
            BookAmigoCard(modifier = Modifier.clickable {
                selectedId = address.id
                scope.launch { apiClient.setDefaultAddress(address.id) }
            }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(address.label, fontWeight = FontWeight.Bold)
                        Text(address.line1, style = MaterialTheme.typography.bodySmall)
                        val gpsNote = if (address.lat != null && address.lng != null) " · GPS pinned" else ""
                        Text("${address.city} · ${address.pincode}$gpsNote", style = MaterialTheme.typography.labelSmall)
                    }
                    if (selectedId == address.id || address.isDefault) BookAmigoStatusBadge("Selected", isPositive = true)
                }
            }
        }
        if (!loading && error == null && addresses.isNotEmpty()) item {
            Text("Selected address will be revalidated during booking.", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
        }
    }
}

@Composable
private fun ServiceCategoryPhoto(
    slug: String,
    name: String,
    modifier: Modifier = Modifier,
) {
    val norm = slug.lowercase()
    val res = when {
        norm.contains("electric") -> Res.drawable.service_category_electrical
        norm.contains("plumb") -> Res.drawable.service_category_plumbing
        norm.contains("clean") -> Res.drawable.service_category_cleaning
        norm.contains("cook") -> Res.drawable.service_category_home_cooks
        norm.contains("elder") -> Res.drawable.service_category_elder_care
        norm.contains("baby") -> Res.drawable.service_category_babysitters
        norm.contains("handym") -> Res.drawable.service_category_handymen
        norm.contains("garden") -> Res.drawable.service_category_gardening
        norm.contains("tech") -> Res.drawable.service_category_tech_support
        norm.contains("driver") -> Res.drawable.service_category_drivers
        norm.contains("rent") -> Res.drawable.service_category_rent_a_car
        norm.contains("packer") || norm.contains("mover") -> Res.drawable.service_category_packers_movers
        norm.contains("tutor") -> Res.drawable.service_category_tutors
        norm.contains("trainer") -> Res.drawable.service_category_personal_trainers
        norm.contains("laundry") -> Res.drawable.service_category_laundry
        norm.contains("saree") -> Res.drawable.service_category_saree_draping
        norm.contains("makeup") || norm.contains("bridal") -> Res.drawable.service_category_bridal_makeup
        norm.contains("flower") || norm.contains("floral") -> Res.drawable.service_category_flower_decorations
        else -> Res.drawable.rajahmundry_bridge_hero
    }
    Image(painterResource(res), name, contentScale = ContentScale.Crop, modifier = modifier)
}

private fun categoryTagline(slug: String): String = when (slug.lowercase()) {
    "house-cleaning", "home-cleaning", "cleaning" -> "Regular, deep & full home cleaning"
    "home-cooks" -> "Daily meals & special occasion cooks"
    "elder-care" -> "Compassionate daily & personal care"
    "babysitters" -> "Trusted hourly & full-day childcare"
    "plumbers", "plumbing" -> "Pipe repairs, taps, drainage & baths"
    "electricians", "electrical" -> "Wiring, lights, fans & fault checks"
    "handymen" -> "Furniture assembly & household fixes"
    "gardening" -> "Plant care, lawn & garden cleaning"
    "tech-support" -> "PC repair, software & Wi-Fi setup"
    "drivers" -> "Personal, daily & outstation drivers"
    "rent-a-car" -> "Daily, family trip & business cars"
    "packers-movers" -> "Packing, loading & home shifting"
    "tutors" -> "School subjects & exam prep"
    "personal-trainers" -> "Workout, strength & fitness coaching"
    "laundry" -> "Washing, drying & steam ironing"
    "saree-draping" -> "Silk, bridal & party saree draping"
    "bridal-makeup" -> "Wedding, reception & party makeup"
    "flower-decorations" -> "Weddings, birthdays & floral events"
    else -> "Trusted home professionals"
}

@Composable
fun CustomerHomeScreen(
    userName: String?,
    apiClient: BookAmigoApiClient,
    onSelectCategory: (ServiceCategoryDto) -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenLocation: () -> Unit = onOpenProfile,
    onBackHandlerChanged: ((() -> Boolean)?) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var categories by remember { mutableStateOf<List<ServiceCategoryDto>>(emptyList()) }
    var defaultAddress by remember { mutableStateOf<AddressDto?>(null) }
    var unreadNotifications by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var showFilterChips by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val currentBackHandler by rememberUpdatedState {
        when {
            searchFocused -> {
                keyboardController?.hide()
                searchFocused = false
                true
            }
            query.isNotBlank() -> {
                query = ""
                true
            }
            else -> false
        }
    }
    DisposableEffect(Unit) {
        onBackHandlerChanged { currentBackHandler() }
        onDispose { onBackHandlerChanged(null) }
    }

    fun refresh() {
        // Real catalogue data only; an empty response remains an intentional empty state.
        scope.launch {
        loading = true
        error = null
        when (val res = apiClient.getCategories()) {
            is ApiResult.Success -> categories = res.data.categories
            is ApiResult.Error -> error = customerError(res.message)
        }
        when (val addrRes = apiClient.getAddresses()) {
            is ApiResult.Success -> defaultAddress = addrRes.data.addresses.firstOrNull { it.isDefault } ?: addrRes.data.addresses.firstOrNull()
            is ApiResult.Error -> Unit
        }
        when (val notifRes = apiClient.getNotifications()) {
            is ApiResult.Success -> unreadNotifications = notifRes.data.notifications.count { !it.isRead }
            is ApiResult.Error -> Unit
        }
        loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }

    val availableGroups = remember(categories) {
        categories.mapNotNull { it.group?.trim()?.takeIf { g -> g.isNotEmpty() } }.distinct()
    }
    val visibleCategories = categories.filter { category ->
        val matchesGroup = selectedGroup == null || category.group.equals(selectedGroup, ignoreCase = true)
        val matchesQuery = query.isBlank() ||
            category.name.contains(query, ignoreCase = true) ||
            category.group.orEmpty().contains(query, ignoreCase = true) ||
            categoryTagline(category.slug).contains(query, ignoreCase = true)
        matchesGroup && matchesQuery
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            val displayName = userName?.trim()?.takeIf { it.isNotEmpty() } ?: "BookAmigo Guest"
            val avatarInitial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "B"
            Surface(
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFE7F0FA),
                                    BookAmigoColors.WarmBeigeBackground,
                                    Color(0xFFF9ECE7),
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).clickable(onClick = onOpenProfile),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                color = BookAmigoColors.NightNavyPrimary,
                                shape = androidx.compose.foundation.shape.CircleShape,
                                border = androidx.compose.foundation.BorderStroke(2.dp, BookAmigoColors.GoldenYellowAccent),
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = avatarInitial,
                                        color = BookAmigoColors.GoldenYellowAccent,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Hello 👋",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BookAmigoColors.NightNavySecondary,
                                )
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoColors.NightNavyPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                        Box(modifier = Modifier.size(50.dp).clickable(onClick = onOpenNotifications)) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp),
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(44.dp).align(Alignment.BottomStart),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsNone,
                                        contentDescription = "Notifications",
                                        tint = BookAmigoColors.NightNavyPrimary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            if (unreadNotifications > 0) {
                                Surface(
                                    color = Color(0xFF1E7BFF),
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    modifier = Modifier.size(20.dp).align(Alignment.TopEnd),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (unreadNotifications > 9) "9+" else unreadNotifications.toString(),
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = {
                                Text(
                                    "Search for any service...",
                                    color = BookAmigoColors.NightNavySecondary.copy(alpha = 0.72f),
                                    maxLines = 1,
                                )
                            },
                            trailingIcon = {
                                if (query.isNotBlank()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = BookAmigoColors.NightNavySecondary)
                                    }
                                } else {
                                    Icon(Icons.Default.Search, contentDescription = "Search", tint = BookAmigoColors.NightNavyPrimary)
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .onFocusChanged { searchFocused = it.isFocused },
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = Color.White,
                                focusedContainerColor = Color.White,
                                unfocusedBorderColor = Color.White,
                                focusedBorderColor = BookAmigoColors.GoldenYellowAccent,
                            ),
                        )
                        Surface(
                            onClick = { showFilterChips = !showFilterChips },
                            color = if (showFilterChips || selectedGroup != null) BookAmigoColors.NightNavyPrimary else Color.White,
                            shape = RoundedCornerShape(14.dp),
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(50.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Filter categories",
                                    tint = if (showFilterChips || selectedGroup != null) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavyPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    if (showFilterChips && availableGroups.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedGroup == null,
                                    onClick = { selectedGroup = null },
                                    label = { Text("All") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BookAmigoColors.NightNavyPrimary,
                                        selectedLabelColor = BookAmigoColors.GoldenYellowAccent,
                                    ),
                                )
                            }
                            items(availableGroups) { grp ->
                                FilterChip(
                                    selected = selectedGroup.equals(grp, ignoreCase = true),
                                    onClick = { selectedGroup = if (selectedGroup.equals(grp, ignoreCase = true)) null else grp },
                                    label = { Text(grp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BookAmigoColors.NightNavyPrimary,
                                        selectedLabelColor = BookAmigoColors.GoldenYellowAccent,
                                    ),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.clickable(onClick = onOpenLocation),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Selected address",
                            tint = BookAmigoColors.NightNavyPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = defaultAddress?.let { "${it.label}: ${it.line1.take(26)} · ${it.city}" } ?: "Rajahmundry • Choose service address",
                            color = BookAmigoColors.NightNavySecondary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = "Change address",
                            tint = BookAmigoColors.NightNavySecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        if (!searchFocused && query.isBlank()) item {
            Box(Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 180.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))) {
                Image(painterResource(Res.drawable.rajahmundry_bridge_hero), "Rajahmundry Godavari Bridge at golden hour", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(BookAmigoColors.NightNavyPrimary.copy(alpha = .92f), BookAmigoColors.NightNavyPrimary.copy(alpha = .42f)))))
                Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Rajahmundry's own", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.GoldenYellowHighlight, fontWeight = FontWeight.Bold)
                    Text("Home services, made personal.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.OnDark)
                    Text("Trusted local professionals, right at your doorstep.", color = BookAmigoColors.WarmBeigeSurface, style = MaterialTheme.typography.bodySmall)
                }
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(10.dp).background(BookAmigoColors.GoldenYellowAccent, androidx.compose.foundation.shape.RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)))
            }
        }
        if (!searchFocused && query.isBlank()) item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Browse services", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Trusted professionals for your home", style = MaterialTheme.typography.bodySmall)
                }
                Text("${categories.size} categories", style = MaterialTheme.typography.labelMedium, color = BookAmigoColors.NightNavySecondary)
            }
        }
        if (searchFocused || query.isNotBlank()) {
            item { Text("Search results", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary) }
            if (loading) item { BookAmigoSkeletonCard() }
            else if (error != null) item { BookAmigoErrorBanner(error!!); BookAmigoSecondaryButton(text = "Try again", onClick = { refresh() }) }
            else if (visibleCategories.isEmpty()) item { BookAmigoEmptyState("No matching services", "Try electrician, plumbing, cleaning, cooks, drivers or makeup.") }
            else item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleCategories.forEach { cat ->
                        Surface(color = BookAmigoColors.WarmBeigeSurface, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { onSelectCategory(cat) }) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(64.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(BookAmigoColors.NightNavyPrimary), contentAlignment = Alignment.Center) {
                                    ServiceCategoryPhoto(cat.slug, cat.name, Modifier.fillMaxSize())
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(cat.name, color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(categoryTagline(cat.slug), color = BookAmigoColors.NightNavySecondary, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("›", color = BookAmigoColors.NightNavyPrimary, style = MaterialTheme.typography.headlineSmall)
                            }
                        }
                    }
                }
            }
        } else if (loading) {
            item { BookAmigoSkeletonCard() }
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item { BookAmigoErrorBanner(error!!); BookAmigoSecondaryButton(text = "Try again", onClick = { refresh() }) }
        } else if (categories.isEmpty()) {
            item { BookAmigoEmptyState("No Service Categories", "Categories will appear once configured in BookAmigo-Dev.") }
        } else {
            items(visibleCategories.chunked(2)) { pair ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { cat ->
                        Surface(
                            color = BookAmigoColors.NightNavyPrimary,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight().clickable { onSelectCategory(cat) },
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.fillMaxWidth().aspectRatio(1.18f).clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))) {
                                    ServiceCategoryPhoto(cat.slug, cat.name, Modifier.fillMaxSize())
                                }
                                Column(
                                    Modifier.fillMaxWidth().heightIn(min = 78.dp).padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = cat.name,
                                        color = BookAmigoColors.OnDark,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = categoryTagline(cat.slug),
                                        color = BookAmigoColors.WarmBeigeSurface.copy(alpha = 0.85f),
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (visibleCategories.isEmpty()) item { BookAmigoEmptyState("No Matching Categories", "Try a different service or browse all services.") }
        }
    }
}

@Composable
fun CustomerProfessionalDetailScreen(
    service: ServiceDto,
    agentId: String,
    apiClient: BookAmigoApiClient,
    onBook: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var professional by remember(agentId) { mutableStateOf<ProviderDto?>(null) }
    var loading by remember(agentId) { mutableStateOf(true) }
    var error by remember(agentId) { mutableStateOf<String?>(null) }
    var saved by remember(agentId) { mutableStateOf(false) }
    LaunchedEffect(agentId) {
        when (val result = apiClient.getProviders()) {
            is ApiResult.Success -> professional = result.data.providers.firstOrNull { it.id == agentId }
            is ApiResult.Error -> error = customerError(result.message)
        }
        loading = false
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { BookAmigoSectionHeader("Professional profile", service.name) }
        if (loading) item { BookAmigoSkeletonCard() }
        else if (error != null) item { BookAmigoErrorBanner(error!!) }
        else if (professional == null) item { BookAmigoEmptyState("Profile unavailable", "This professional is no longer available for this service.") }
        else {
            val profile = professional!!
            item {
                BookAmigoCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(64.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(BookAmigoColors.NightNavyPrimary), contentAlignment = Alignment.Center) {
                            Text(profile.name.orEmpty().ifBlank { "P" }.take(1).uppercase(), color = BookAmigoColors.GoldenYellowHighlight, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(profile.name.orEmpty().ifBlank { "BookAmigo professional" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            profile.verificationStatus?.let { BookAmigoStatusBadge(it, isPositive = it == "APPROVED") }
                        }
                    }
                    profile.bio?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    profile.experienceYears?.let { Text("$it years experience", style = MaterialTheme.typography.bodySmall) }
                    val ratingText = profile.rating?.let { "★ $it (${profile.reviewCount} reviews)" } ?: "New verified professional"
                    Text(ratingText, color = BookAmigoColors.NightNavySecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BookAmigoSecondaryButton(text = if (saved) "Saved" else "♡ Save", onClick = { if (!saved) scope.launch { if (apiClient.addFavorite(agentId) is ApiResult.Success) saved = true } }, modifier = Modifier.weight(1f))
                        BookAmigoPrimaryButton(text = "Book ${service.name}", onClick = onBook, modifier = Modifier.weight(1f))
                    }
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
    onBack: () -> Unit,
    onSelectAddress: () -> Unit,
    onSelectService: (ServiceDto, Int) -> Unit,
    onChooseBestAgent: () -> Unit = {},
) {
    var services by remember(categoryId) { mutableStateOf<List<ServiceDto>>(emptyList()) }
    var loading by remember(categoryId) { mutableStateOf(true) }
    var error by remember(categoryId) { mutableStateOf<String?>(null) }
    var query by remember(categoryId) { mutableStateOf("") }
    var sortByPrice by remember(categoryId) { mutableStateOf(false) }
    var selectedCluster by remember(categoryId) { mutableStateOf<String?>(null) }
    var serviceQuantities by remember(categoryId) { mutableStateOf<Map<String, Int>>(emptyMap()) }

    LaunchedEffect(categoryId) {
        loading = true
        error = null
        when (val res = apiClient.getServices(categoryId)) {
            is ApiResult.Success -> services = res.data.services
            is ApiResult.Error -> error = customerError(res.message)
        }
        loading = false
    }

    val categorySlug = categoryName.lowercase().replace(" & ", "-").replace(" ", "-")
    val categoryDescription = when {
        categorySlug.contains("clean") -> "Keep your home spotless with trusted cleaners for regular, deep & full home cleaning."
        categorySlug.contains("cook") -> "Enjoy delicious, freshly prepared meals at home with experienced cooks."
        categorySlug.contains("elder") -> "Compassionate caregivers assisting elderly loved ones with daily activities & care."
        categorySlug.contains("baby") -> "Caring and responsible babysitters for trusted childcare support at home."
        categorySlug.contains("plumb") -> "Quick and reliable solutions for pipe repairs, tap installations, drainage & bath fittings."
        categorySlug.contains("electric") -> "Qualified electricians for wiring, lighting installations, repairs & maintenance."
        categorySlug.contains("handym") -> "Skilled professionals for furniture assembly, minor repairs & household fixes."
        categorySlug.contains("garden") -> "Gardening professionals for plant care, lawn maintenance & landscaping."
        categorySlug.contains("tech") -> "Expert computer repair, software installation & troubleshooting support."
        categorySlug.contains("driver") -> "Reliable drivers for personal travel, daily commutes & outstation trips."
        categorySlug.contains("rent") -> "Right vehicles for daily rentals, family trips, business & long-distance travel."
        categorySlug.contains("packer") -> "Packing, loading, transport & unloading for stress-free home shifting."
        categorySlug.contains("tutor") -> "Personalized 1-on-1 teaching for school subjects, exams & skill coaching."
        categorySlug.contains("trainer") -> "Personalized home workouts, strength training & weight management guidance."
        categorySlug.contains("laundry") -> "Convenient washing, drying, steam ironing & garment care."
        categorySlug.contains("saree") -> "Beautiful, pin-perfect classic & bridal saree draping for celebrations."
        categorySlug.contains("makeup") -> "Expert bridal & party makeup artists for weddings, receptions & events."
        categorySlug.contains("flower") -> "Creative floral arrangements for weddings, birthdays, engagements & events."
        else -> "Choose a verified home service for your address."
    }
    val categoryHeading = when {
        categorySlug.contains("electric") -> "Electrical services"
        categorySlug.contains("plumb") -> "Plumbing services"
        categorySlug.contains("clean") -> "House Cleaning services"
        else -> categoryName
    }
    val visibleServices = services
        .filter {
            query.isBlank() ||
                it.name.contains(query, ignoreCase = true) ||
                it.cluster.orEmpty().contains(query, ignoreCase = true) ||
                it.description.orEmpty().contains(query, ignoreCase = true)
        }
        .let { if (sortByPrice) it.sortedBy(ServiceDto::basePrice) else it }
    val hasConfiguredPrices = services.any { it.basePrice > 0 && !it.isPricePending }
    val clusterOrder = remember(categorySlug) {
        when {
            categorySlug.contains("electric") -> listOf(
                "Book a Consultant",
                "Switch & Sockets",
                "Fans",
                "Lights",
                "Wiring",
                "Doorbell & Security",
                "MCB & Submeter",
                "UPS Inverter & Stabiliser",
                "Festival Lights",
            )
            categorySlug.contains("plumb") -> listOf(
                "Book a Consultation",
                "Toilet",
                "Bath & Shower",
                "Basin, Sink & Drain",
                "Water Tank",
                "Water Motor",
            )
            categorySlug.contains("clean") -> listOf(
                "Home Cleaning",
                "Bathroom Cleaning",
                "Kitchen Cleaning",
                "Water Tank Cleaning",
            )
            else -> emptyList()
        }
    }
    val groupedServices = remember(visibleServices, clusterOrder) {
        visibleServices
            .groupBy { it.cluster?.takeIf { c -> c.isNotBlank() } ?: "Services" }
            .entries
            .sortedBy { (clusterName, _) ->
                val idx = clusterOrder.indexOfFirst { it.equals(clusterName, ignoreCase = true) }
                if (idx >= 0) idx else Int.MAX_VALUE
            }
    }
    val allClusters = remember(services, clusterOrder) {
        services
            .groupBy { it.cluster?.takeIf { c -> c.isNotBlank() } ?: "Services" }
            .entries
            .sortedBy { (clusterName, _) ->
                val idx = clusterOrder.indexOfFirst { it.equals(clusterName, ignoreCase = true) }
                if (idx >= 0) idx else Int.MAX_VALUE
            }
            .map { it.key to it.value.size }
    }
    val consultationService = remember(services) {
        services.firstOrNull {
            !it.isPricePending &&
                it.basePrice > 0 &&
                (it.name.contains("Consultation", ignoreCase = true) ||
                    it.cluster.orEmpty().contains("Consult", ignoreCase = true))
        }
    }
    val displayedGroups = remember(groupedServices, selectedCluster) {
        if (selectedCluster == null) groupedServices
        else groupedServices.filter { it.key.equals(selectedCluster, ignoreCase = true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                Column(Modifier.weight(1f)) {
                    Text(categoryHeading, color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("Rajahmundry", color = BookAmigoColors.NightNavySecondary, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onSelectAddress) { Icon(Icons.Default.LocationOn, contentDescription = "Choose service address", tint = BookAmigoColors.NightNavyPrimary) }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().height(190.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))) {
                Box(Modifier.fillMaxWidth().weight(1f).background(BookAmigoColors.WarmBeigeSurface), contentAlignment = Alignment.Center) {
                    if (categorySlug.contains("electric")) {
                        Image(painterResource(Res.drawable.service_banner_electrical), categoryName, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    } else if (categorySlug.contains("plumb")) {
                        Image(painterResource(Res.drawable.service_banner_plumbing), categoryName, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    } else if (categorySlug.contains("clean")) {
                        Image(painterResource(Res.drawable.service_banner_cleaning), categoryName, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    } else {
                        ServiceCategoryPhoto(categorySlug, categoryName, Modifier.fillMaxSize())
                    }
                }
                Column(Modifier.fillMaxWidth().background(BookAmigoColors.NightNavyPrimary).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(categoryHeading, color = BookAmigoColors.OnDark, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(categoryDescription, color = BookAmigoColors.WarmBeigeSurface, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
            }
        }
        item { BookAmigoTextField(value = query, onValueChange = { query = it }, label = "Search ${categoryName.lowercase()} services") }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${visibleServices.size} services", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (hasConfiguredPrices) FilterChip(selected = sortByPrice, onClick = { sortByPrice = !sortByPrice }, label = { Text(if (sortByPrice) "Lowest price" else "Sort by price") })
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BookAmigoColors.NightNavyPrimary,
                modifier = Modifier.fillMaxWidth().clickable { onChooseBestAgent() },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Choose Best Agent",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.GoldenYellowAccent,
                        )
                        Text(
                            text = "Pick from online ${categoryName.lowercase()} partners ranked highest by customer ratings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoColors.WarmBeigeSurface,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BookAmigoColors.GoldenYellowAccent,
                    ) {
                        Text(
                            text = "Choose",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                }
            }
        }
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item { BookAmigoErrorBanner(error!!) }
        } else if (visibleServices.isEmpty()) {
            item { BookAmigoEmptyState(if (query.isBlank()) "Services are being prepared" else "No matching services", if (query.isBlank()) "Configured services will appear here once pricing and availability are approved." else "Try a different service name.") }
        } else {
            if (query.isBlank() && (allClusters.size > 1 || consultationService != null)) {
                consultationService?.let { consultSvc ->
                    item(key = "consultation_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFFFF8E6),
                            border = BorderStroke(1.5.dp, BookAmigoColors.GoldenYellowAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectService(consultSvc, 1) },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ServiceVisualThumbnail(
                                    drawable = serviceSubCategoryDrawable("Book a Consultation", categorySlug, consultSvc.id),
                                    contentDescription = consultSvc.name,
                                    size = 54.dp,
                                    cornerRadius = 12.dp,
                                    highlighted = true,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Book a consultation",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoColors.NightNavyPrimary,
                                    )
                                    Text(
                                        text = "${consultSvc.name} · ₹${consultSvc.basePrice / 100}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BookAmigoColors.NightNavySecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = BookAmigoColors.NightNavyPrimary,
                                ) {
                                    Text(
                                        text = "Book",
                                        color = BookAmigoColors.GoldenYellowAccent,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (allClusters.size > 1) {
                    item(key = "subcategories_grid") {
                        BookAmigoCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sub-categories",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoColors.NightNavyPrimary,
                                    )
                                    Text(
                                        text = selectedCluster?.let { "Showing $it · tap to clear" } ?: "Tap a sub-category to filter instantly",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BookAmigoColors.NightNavySecondary,
                                    )
                                }
                                if (selectedCluster != null) {
                                    TextButton(
                                        onClick = { selectedCluster = null },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) {
                                        Text("Show all (${services.size})", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            allClusters.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { (clusterName, itemCount) ->
                                        val isSelected = selectedCluster.equals(clusterName, ignoreCase = true)
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clickable {
                                                    selectedCluster = if (isSelected) null else clusterName
                                                },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) Color(0xFFFFF4D6) else Color(0xFFFDFBF4),
                                            border = BorderStroke(
                                                width = if (isSelected) 1.75.dp else 1.dp,
                                                color = if (isSelected) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.BorderSubtle,
                                            ),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                ServiceVisualThumbnail(
                                                    drawable = serviceSubCategoryDrawable(clusterName, categorySlug),
                                                    contentDescription = clusterName,
                                                    size = 52.dp,
                                                    cornerRadius = 12.dp,
                                                    highlighted = isSelected,
                                                )
                                                Text(
                                                    text = clusterName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = BookAmigoColors.NightNavyPrimary,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "$itemCount ${if (itemCount == 1) "service" else "services"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = BookAmigoColors.NightNavySecondary,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            displayedGroups.forEach { (clusterName, clusterItems) ->
                item(key = "cluster_$clusterName") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = clusterName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        Text(
                            text = "${clusterItems.size} ${if (clusterItems.size == 1) "item" else "items"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoColors.NightNavySecondary,
                        )
                    }
                }
                items(clusterItems, key = { it.id }) { svc ->
                    val isSwitchboard = svc.id == "svc_el_switchboard"
                    val quoteRequired = !isSwitchboard && (svc.isPricePending || svc.basePrice <= 0)
                    val qty = serviceQuantities[svc.id] ?: 1
                    val linePricePaise = if (isSwitchboard) 4900 else svc.basePrice * qty
                    BookAmigoServiceCard(
                        name = svc.name,
                        priceLabel = when {
                            isSwitchboard -> "₹49–₹99 / item"
                            quoteRequired -> "Consultation Quote"
                            qty > 1 -> "₹${linePricePaise / 100} ($qty×)"
                            else -> "₹${svc.basePrice / 100}"
                        },
                        supportingText = svc.description?.takeIf { it.isNotBlank() }
                            ?: if (quoteRequired) "Final quote shared after inspection." else "Fixed service price",
                        thumbnailDrawable = serviceSubCategoryDrawable(svc.cluster, categorySlug, svc.id),
                        badgeLabel = when {
                            isSwitchboard -> "Configure Switches & Sockets"
                            svc.id in HOUSE_BHK_SERVICE_IDS -> "1–5 BHK"
                            svc.id in TANK_SURCHARGE_SERVICE_IDS -> "+₹100 / +1000L"
                            else -> null
                        },
                        trailingControl = if (!quoteRequired && !isSwitchboard) {
                            {
                                BookAmigoQuantityStepper(
                                    value = qty,
                                    minValue = 1,
                                    maxValue = 20,
                                    compact = true,
                                    onDecrement = {
                                        if (qty > 1) serviceQuantities = serviceQuantities + (svc.id to (qty - 1))
                                    },
                                    onIncrement = {
                                        if (qty < 20) serviceQuantities = serviceQuantities + (svc.id to (qty + 1))
                                    },
                                )
                            }
                        } else null,
                        actionHint = if (isSwitchboard) "Configure board & book  ›" else "Continue to book  ›",
                        onClick = { onSelectService(svc, qty) },
                    )
                }
            }
        }
    }
}

@Composable
fun CustomerProfessionalsScreen(
    service: ServiceDto,
    apiClient: BookAmigoApiClient,
    onSelectProfessional: (String) -> Unit,
) {
    var professionals by remember(service.id) { mutableStateOf<List<ProviderDto>>(emptyList()) }
    var loading by remember(service.id) { mutableStateOf(true) }
    var error by remember(service.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(service.id) {
        when (val result = apiClient.getProviders()) {
            is ApiResult.Success -> professionals = result.data.providers
            is ApiResult.Error -> error = customerError(result.message)
        }
        loading = false
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BookAmigoSectionHeader("Choose a professional", service.name) }
        item {
            BookAmigoCard {
                val priceLabel = if (service.isPricePending || service.basePrice <= 0) {
                    "Consultation Quote"
                } else {
                    "₹${service.basePrice / 100} fixed price"
                }
                Text("${service.name} · $priceLabel", fontWeight = FontWeight.SemiBold)
                Text("Availability and pricing are confirmed by the server before booking.", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (loading) item { BookAmigoSkeletonCard() }
        else if (error != null) item { BookAmigoErrorBanner(error!!) }
        else if (professionals.isEmpty()) item {
            BookAmigoEmptyState("No professionals available", "Try another service or check again later.")
        } else {
            items(professionals, key = { it.id }) { professional ->
                val name = professional.name?.takeIf { it.isNotBlank() } ?: "BookAmigo professional"
                BookAmigoCard(modifier = Modifier.clickable { onSelectProfessional(professional.id) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.Bold)
                            professional.bio?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            professional.experienceYears?.let { Text("$it years experience", style = MaterialTheme.typography.labelMedium) }
                            professional.rating?.let { Text("★ $it (${professional.reviewCount} reviews)", style = MaterialTheme.typography.labelMedium, color = BookAmigoColors.NightNavySecondary) }
                            professional.verificationStatus?.let { BookAmigoStatusBadge(label = it) }
                        }
                        Text("View", color = BookAmigoColors.NightNavyPrimary)
                    }
                }
            }
        }
    }
}

private val HOUSE_BHK_SERVICE_IDS = setOf(
    "svc_hc_full_home",
    "svc_hc_dust_mop",
    "svc_hc_window_combo",
)

private val TANK_SURCHARGE_SERVICE_IDS = setOf(
    "svc_hc_tank_1000",
    "svc_hc_conc_tank_1000",
    "svc_hc_sump_5000",
)

private fun switchUnitPaiseForVariant(variant: String): Int = when (variant.uppercase()) {
    "POWER" -> 5900
    "SMART" -> 9900
    else -> 4900
}

private fun computeLocalSpecSubtotalPaise(service: ServiceDto, spec: BookingServiceSpec): Int {
    if (service.id == "svc_el_switchboard") {
        val swRate = switchUnitPaiseForVariant(spec.switchVariant)
        val sockRate = 5900
        return ((spec.switchCount * swRate) + (spec.socketCount * sockRate)) * spec.boardCount.coerceAtLeast(1)
    }
    val base = maxOf(0, service.basePrice) * spec.quantity.coerceAtLeast(1)
    val extra = if (service.id in TANK_SURCHARGE_SERVICE_IDS) spec.extraUnits.coerceAtLeast(0) * 10000 else 0
    return base + extra
}

@Composable
fun CustomerBookScreen(
    service: ServiceDto,
    apiClient: BookAmigoApiClient,
    initialAgentId: String? = null,
    initialSpec: BookingServiceSpec = BookingServiceSpec(),
    onNextAddress: (durationMins: Int, couponCode: String?, discountPaise: Int, spec: BookingServiceSpec) -> Unit,
    onBack: () -> Unit = {},
) {
    val fixedSlotMins = 60
    val isSwitchboard = service.id == "svc_el_switchboard"
    val isBhkHomeService = service.id in HOUSE_BHK_SERVICE_IDS
    val isTankService = service.id in TANK_SURCHARGE_SERVICE_IDS
    val isQuoteOnly = !isSwitchboard && (service.isPricePending || service.basePrice <= 0)

    var quantity by remember(service.id) { mutableStateOf(initialSpec.quantity.coerceIn(1, 20)) }
    var houseSizeBhk by remember(service.id) { mutableStateOf(initialSpec.houseSizeBhk ?: 2) }
    var extraTankUnits by remember(service.id) { mutableStateOf(initialSpec.extraUnits.coerceIn(0, 20)) }
    var switchCount by remember(service.id) { mutableStateOf(if (initialSpec.switchCount > 0) initialSpec.switchCount else 1) }
    var socketCount by remember(service.id) { mutableStateOf(if (initialSpec.socketCount > 0) initialSpec.socketCount else 1) }
    var boardCount by remember(service.id) { mutableStateOf(initialSpec.boardCount.coerceIn(1, 20)) }
    var switchVariant by remember(service.id) { mutableStateOf(initialSpec.switchVariant.ifBlank { "NORMAL" }) }

    val specSummaryNote = when {
        isSwitchboard -> {
            val variantLabel = when (switchVariant) {
                "POWER" -> "Power"
                "SMART" -> "Smart"
                else -> "Normal"
            }
            "Switchboard: $switchCount $variantLabel switch(es), $socketCount socket(s) × $boardCount board(s)"
        }
        isBhkHomeService -> "House size: $houseSizeBhk BHK · Quantity: $quantity"
        isTankService -> buildString {
            append("Tank/Sump Qty: $quantity")
            if (extraTankUnits > 0) append(" · Extra +${extraTankUnits * 1000}L")
        }
        quantity > 1 -> "Quantity: $quantity unit(s)"
        else -> null
    }
    val currentSpec = BookingServiceSpec(
        quantity = quantity,
        houseSizeBhk = if (isBhkHomeService) houseSizeBhk else null,
        extraUnits = if (isTankService) extraTankUnits else 0,
        switchCount = if (isSwitchboard) switchCount else 0,
        socketCount = if (isSwitchboard) socketCount else 0,
        boardCount = if (isSwitchboard) boardCount else 1,
        switchVariant = if (isSwitchboard) switchVariant else "NORMAL",
        summaryNote = specSummaryNote,
    )

    val serviceSubtotalPaise = if (isQuoteOnly) 0 else computeLocalSpecSubtotalPaise(service, currentSpec)
    val platformFeePaise = if (isQuoteOnly) 0 else kotlin.math.round(serviceSubtotalPaise * 0.15).toInt()
    val payablePaise = if (isQuoteOnly) 0 else if (serviceSubtotalPaise > 0) maxOf(100, serviceSubtotalPaise + platformFeePaise) else 0
    val canProceed = !isQuoteOnly && (!isSwitchboard || (switchCount + socketCount) > 0) && payablePaise > 0

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                Column(Modifier.weight(1f)) {
                    Text("Step 1 of 3 · Service Details & Price", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    Text(service.cluster?.takeIf { it.isNotBlank() } ?: service.name, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                }
            }
        }
        item {
            BookAmigoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    ServiceVisualThumbnail(
                        drawable = serviceSubCategoryDrawable(service.cluster, null, service.id),
                        contentDescription = service.name,
                        size = 64.dp,
                        cornerRadius = 14.dp,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        service.cluster?.takeIf { it.isNotBlank() }?.let { cluster ->
                            Surface(
                                color = BookAmigoColors.WarmBeigeSurface,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = cluster,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BookAmigoColors.NightNavyPrimary,
                                )
                            }
                        }
                        Text(service.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    }
                }
                service.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = BookAmigoColors.NightNavySecondary)
                }
                Surface(
                    color = BookAmigoColors.WarmBeigeSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                isSwitchboard -> "Estimated Board Service Price"
                                isQuoteOnly -> "Pricing"
                                else -> "Unit Service Price"
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        Text(
                            text = when {
                                isSwitchboard -> "₹${serviceSubtotalPaise / 100}"
                                isQuoteOnly -> "Consultation Quote"
                                else -> "₹${service.basePrice / 100}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                }
            }
        }
        if (isQuoteOnly) {
            item {
                BookAmigoCard {
                    Text("Price Finalized on Consultation", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    Text(
                        "This item does not have a fixed rate yet. Please go back and book the Consultation service under this category — the consultation fee is adjusted in your final repair quote.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                    BookAmigoSecondaryButton(
                        text = "← Back to Category Services",
                        onClick = onBack,
                    )
                }
            }
        } else {
            item {
                BookAmigoCard {
                    when {
                        isSwitchboard -> {
                            Text("Configure Switchboard", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                            Text("Switch Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavySecondary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    Triple("NORMAL", "Normal", "₹49"),
                                    Triple("POWER", "Power", "₹59"),
                                    Triple("SMART", "Smart", "₹99"),
                                ).forEach { (code, title, priceText) ->
                                    val selected = switchVariant == code
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { switchVariant = code },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) BookAmigoColors.NightNavyPrimary else Color.White,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.BorderSubtle,
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.White else BookAmigoColors.NightNavyPrimary,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = priceText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavySecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.55f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Switches", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                                    Text("₹${switchUnitPaiseForVariant(switchVariant) / 100} per switch", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                                }
                                BookAmigoQuantityStepper(
                                    value = switchCount,
                                    minValue = 0,
                                    maxValue = 50,
                                    onDecrement = { if (switchCount > 0) switchCount -= 1 },
                                    onIncrement = { if (switchCount < 50) switchCount += 1 },
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Sockets", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                                    Text("₹59 per socket", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                                }
                                BookAmigoQuantityStepper(
                                    value = socketCount,
                                    minValue = 0,
                                    maxValue = 50,
                                    onDecrement = { if (socketCount > 0) socketCount -= 1 },
                                    onIncrement = { if (socketCount < 50) socketCount += 1 },
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Number of boards", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                                    Text("Switchboard units to repair/install", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                                }
                                BookAmigoQuantityStepper(
                                    value = boardCount,
                                    minValue = 1,
                                    maxValue = 20,
                                    onDecrement = { if (boardCount > 1) boardCount -= 1 },
                                    onIncrement = { if (boardCount < 20) boardCount += 1 },
                                )
                            }
                            if (switchCount + socketCount == 0) {
                                BookAmigoErrorBanner("Add at least 1 switch or 1 socket to proceed.")
                            } else {
                                Text(
                                    text = "Calculation: ($switchCount × ₹${switchUnitPaiseForVariant(switchVariant) / 100} + $socketCount × ₹59) × $boardCount board(s) = ₹${serviceSubtotalPaise / 100}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BookAmigoColors.NightNavySecondary,
                                )
                            }
                        }
                        isBhkHomeService -> {
                            Text("Size of house (BHK)", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                (1..5).forEach { bhk ->
                                    SelectableOptionChip(
                                        label = "$bhk",
                                        selected = houseSizeBhk == bhk,
                                        onClick = { houseSizeBhk = bhk },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.55f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Quantity", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                                    Text("₹${service.basePrice / 100} per booking unit", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                                }
                                BookAmigoQuantityStepper(
                                    value = quantity,
                                    minValue = 1,
                                    maxValue = 20,
                                    onDecrement = { if (quantity > 1) quantity -= 1 },
                                    onIncrement = { if (quantity < 20) quantity += 1 },
                                )
                            }
                        }
                        isTankService -> {
                            Text("Tank / Sump Size & Quantity", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Number of tanks", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                                    Text("Base ₹${service.basePrice / 100} per tank", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                                }
                                BookAmigoQuantityStepper(
                                    value = quantity,
                                    minValue = 1,
                                    maxValue = 20,
                                    onDecrement = { if (quantity > 1) quantity -= 1 },
                                    onIncrement = { if (quantity < 20) quantity += 1 },
                                )
                            }
                            HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.55f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Extra capacity (+1000L)", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                                    Text("+₹100 for every additional 1000 litres", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                                }
                                BookAmigoQuantityStepper(
                                    value = extraTankUnits,
                                    minValue = 0,
                                    maxValue = 20,
                                    onDecrement = { if (extraTankUnits > 0) extraTankUnits -= 1 },
                                    onIncrement = { if (extraTankUnits < 20) extraTankUnits += 1 },
                                )
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Quantity", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                                    Text("₹${service.basePrice / 100} per unit", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                                }
                                BookAmigoQuantityStepper(
                                    value = quantity,
                                    minValue = 1,
                                    maxValue = 20,
                                    onDecrement = { if (quantity > 1) quantity -= 1 },
                                    onIncrement = { if (quantity < 20) quantity += 1 },
                                )
                            }
                        }
                    }
                }
            }
            item {
                BookAmigoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Service Subtotal", style = MaterialTheme.typography.bodyMedium, color = BookAmigoColors.NightNavySecondary)
                        Text("₹${serviceSubtotalPaise / 100}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = BookAmigoColors.NightNavyPrimary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Platform Fee (15%)", style = MaterialTheme.typography.bodyMedium, color = BookAmigoColors.NightNavySecondary)
                        Text("₹${platformFeePaise / 100}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = BookAmigoColors.NightNavyPrimary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Estimated Payable", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                        Text("₹${payablePaise / 100}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    }
                    Text(
                        "15% platform fee applies to the service price only (excludes spare parts, materials & applicable taxes). Prepaid online payment only — no Cash on Delivery.",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                    BookAmigoPrimaryButton(
                        text = "Next: Address & Location →",
                        enabled = canProceed,
                        onClick = { onNextAddress(fixedSlotMins, null, 0, currentSpec) },
                    )
                }
            }
        }
    }
}

@Composable
fun CustomerBookAddressScreen(
    service: ServiceDto,
    durationMins: Int,
    discountPaise: Int,
    apiClient: BookAmigoApiClient,
    spec: BookingServiceSpec = BookingServiceSpec(),
    onNextSummary: (AddressDto) -> Unit,
    onBack: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var addresses by remember { mutableStateOf<List<AddressDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedAddressId by remember { mutableStateOf<String?>(null) }
    var showAddAddressForm by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val res = apiClient.getAddresses()) {
                is ApiResult.Success -> {
                    addresses = res.data.addresses
                    selectedAddressId = addresses.firstOrNull { it.isDefault }?.id ?: addresses.firstOrNull()?.id
                    if (addresses.isEmpty()) showAddAddressForm = true
                }
                is ApiResult.Error -> error = res.message
            }
            loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }

    val selectedAddress = addresses.firstOrNull { it.id == selectedAddressId }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                Column(Modifier.weight(1f)) {
                    Text("Step 2 of 3 · Address & GPS Location", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    val subtotalPreviewPaise = computeLocalSpecSubtotalPaise(service, spec)
                    Text("${service.name} · ₹${maxOf(100, subtotalPreviewPaise - discountPaise) / 100} service price", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                }
                TextButton(onClick = { showAddAddressForm = !showAddAddressForm }) {
                    Text(if (showAddAddressForm) "Hide" else "+ New")
                }
            }
        }
        if (showAddAddressForm) {
            item {
                AddAddressLocationCard(
                    apiClient = apiClient,
                    onAddressCreated = { created ->
                        addresses = listOf(created) + addresses.filterNot { it.id == created.id }
                        selectedAddressId = created.id
                        showAddAddressForm = false
                        error = null
                    },
                    onCancel = if (addresses.isNotEmpty()) ({ showAddAddressForm = false }) else null,
                )
            }
        }
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item {
                BookAmigoErrorBanner(error!!)
                BookAmigoSecondaryButton(text = "Retry", onClick = { refresh() })
            }
        } else if (addresses.isNotEmpty()) {
            item {
                Text("Select Saved Address", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
            }
            items(addresses, key = { it.id }) { addr ->
                val isSelected = selectedAddressId == addr.id
                Surface(
                    color = if (isSelected) BookAmigoColors.NightNavyPrimary else BookAmigoColors.WarmBeigeSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        selectedAddressId = addr.id
                        scope.launch { apiClient.setDefaultAddress(addr.id) }
                    },
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${addr.label} · ${addr.city}", fontWeight = FontWeight.Bold, color = if (isSelected) Color.White else BookAmigoColors.NightNavyPrimary)
                            Text("${addr.line1}${addr.landmark?.let { ", $it" } ?: ""} · ${addr.pincode}", style = MaterialTheme.typography.bodySmall, color = if (isSelected) BookAmigoColors.WarmBeigeSurface else BookAmigoColors.NightNavySecondary)
                            if (addr.lat != null && addr.lng != null) {
                                Text("GPS Pinned", style = MaterialTheme.typography.labelSmall, color = if (isSelected) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavyPrimary)
                            }
                        }
                        if (isSelected) BookAmigoStatusBadge(label = "Selected", isPositive = true)
                    }
                }
            }
        }
        item {
            BookAmigoPrimaryButton(
                text = "Next: Booking Summary →",
                enabled = selectedAddress != null,
                onClick = { selectedAddress?.let(onNextSummary) },
            )
        }
    }
}

@Composable
private fun SelectableOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) BookAmigoColors.NightNavyPrimary else Color.White,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (selected) BookAmigoColors.NightNavyPrimary else BookAmigoColors.NightNavySecondary.copy(alpha = 0.35f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = BookAmigoColors.GoldenYellowAccent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else BookAmigoColors.NightNavyPrimary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun CustomerBookSummaryScreen(
    service: ServiceDto,
    durationMins: Int,
    couponCode: String?,
    discountPaise: Int,
    address: AddressDto,
    apiClient: BookAmigoApiClient,
    currentUser: AuthUser? = null,
    initialAgentId: String? = null,
    spec: BookingServiceSpec = BookingServiceSpec(),
    onBrowseProfessionals: () -> Unit = {},
    onBookingCreated: (String) -> Unit,
    onBack: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val razorpayAdapter = remember { com.bookamigo.shared.platform.createRazorpayCheckoutAdapter() }
    var providers by remember { mutableStateOf<List<ProviderDto>>(emptyList()) }
    var selectedAgentId by remember { mutableStateOf(initialAgentId) }

    val dateOptions = remember { com.bookamigo.shared.platform.upcomingIstDates(4) }
    var selectedDate by remember { mutableStateOf(dateOptions.firstOrNull()?.second ?: "") }
    var selectedSlotIso by remember { mutableStateOf("") }
    var slots by remember { mutableStateOf<List<AvailableSlotDto>>(emptyList()) }
    var slotsLoaded by remember { mutableStateOf(false) }
    var slotsError by remember { mutableStateOf<String?>(null) }
    var slotsRefreshTick by remember { mutableStateOf(0) }
    var serverQuotation by remember { mutableStateOf<QuotationDto?>(null) }
    var notes by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var agentUnavailableError by remember { mutableStateOf(false) }
    var termsAccepted by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

    if (showTermsDialog) {
        TermsConsentDialog(
            requireAcceptance = false,
            onDismiss = { showTermsDialog = false },
        )
    }

    LaunchedEffect(service.id) {
        when (val pRes = apiClient.getProvidersForService(service.id)) {
            is ApiResult.Success -> providers = pRes.data.providers
            is ApiResult.Error -> Unit
        }
    }

    LaunchedEffect(selectedAgentId, selectedDate, durationMins, slotsRefreshTick, spec) {
        if (selectedDate.isBlank()) return@LaunchedEffect
        slotsLoaded = false
        slotsError = null
        when (val res = apiClient.getAvailableSlots(selectedAgentId ?: "ANY", service.id, selectedDate, durationMins, spec = spec)) {
            is ApiResult.Success -> {
                val nextSlots = res.data.slots
                slots = nextSlots
                serverQuotation = res.data.quotation
                val availableIsos = nextSlots.filter { it.available }.map { it.startIso }
                selectedSlotIso = when {
                    availableIsos.isEmpty() -> ""
                    selectedSlotIso in availableIsos -> selectedSlotIso
                    else -> availableIsos.first()
                }
                slotsLoaded = true
            }
            is ApiResult.Error -> {
                slots = emptyList()
                selectedSlotIso = ""
                slotsError = res.message
                slotsLoaded = true
            }
        }
    }

    val fallbackServiceSubtotalPaise = computeLocalSpecSubtotalPaise(service, spec)
    val serviceSubtotalPaise = serverQuotation?.serviceAmount?.takeIf { it > 0 } ?: fallbackServiceSubtotalPaise
    val platformFeePaise = serverQuotation?.platformFeeAmount?.takeIf { it > 0 } ?: kotlin.math.round(serviceSubtotalPaise * 0.15).toInt()
    val baseTotalPaise = serverQuotation?.totalAmount?.takeIf { it > 0 } ?: (serviceSubtotalPaise + platformFeePaise)
    val payablePaise = maxOf(100, baseTotalPaise - discountPaise)

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                Column(Modifier.weight(1f)) {
                    Text("Step 3 of 3 · Booking Summary & Confirm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    Text("Review details before placing your order", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                }
            }
        }
        item {
            BookAmigoCard {
                Text("Schedule Date & Time (IST)", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(dateOptions, key = { it.second }) { (label, isoDate) ->
                        SelectableOptionChip(
                            label = label,
                            selected = selectedDate == isoDate,
                            onClick = {
                                if (selectedDate != isoDate) {
                                    selectedDate = isoDate
                                    selectedSlotIso = ""
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                when {
                    !slotsLoaded -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BookAmigoColors.NightNavyPrimary,
                            )
                            Text("Loading available arrival times…", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                        }
                    }
                    slotsError != null -> {
                        BookAmigoErrorBanner(slotsError!!)
                        BookAmigoSecondaryButton(
                            text = "Retry slots",
                            onClick = { slotsRefreshTick += 1 },
                        )
                    }
                    slots.isNotEmpty() -> {
                        val isTodaySelected = selectedDate == dateOptions.firstOrNull()?.second
                        Text("Select arrival time (IST)", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                        if (isTodaySelected) {
                            Text(
                                text = "Today's slots start 1 hour from the current time based on live agent schedules.",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoColors.NightNavySecondary,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    modifier = Modifier.size(10.dp),
                                    shape = RoundedCornerShape(3.dp),
                                    color = Color(0xFF16A34A),
                                ) {}
                                Text("Available", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    modifier = Modifier.size(10.dp),
                                    shape = RoundedCornerShape(3.dp),
                                    color = Color(0xFFD5D9DF),
                                    border = BorderStroke(1.dp, Color(0xFFB6BDC6)),
                                ) {}
                                Text("Unavailable / No Agent", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                            }
                        }
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items(slots, key = { it.startIso }) { slot ->
                                val isSelected = slot.available && selectedSlotIso == slot.startIso
                                val chipBg = when {
                                    isSelected -> Color(0xFF15803D)
                                    slot.available -> Color(0xFFE7F6EC)
                                    else -> Color(0xFFE4E7EC)
                                }
                                val chipBorder = when {
                                    isSelected -> Color(0xFF14532D)
                                    slot.available -> Color(0xFF22C55E)
                                    else -> Color(0xFFC5CCD4)
                                }
                                val chipText = when {
                                    isSelected -> Color.White
                                    slot.available -> Color(0xFF14532D)
                                    else -> Color(0xFF7B848F)
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = chipBg,
                                    border = BorderStroke(1.dp, chipBorder),
                                    modifier = Modifier.then(
                                        if (slot.available) Modifier.clickable { selectedSlotIso = slot.startIso } else Modifier,
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = formatIstTime(slot.startIso),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = chipText,
                                        )
                                        Text(
                                            text = when {
                                                slot.available -> if (isSelected) "Selected" else "Available"
                                                slot.unavailableReason == "ON_BREAK" -> "Break"
                                                slot.unavailableReason == "BOOKED" -> "Booked"
                                                slot.unavailableReason == "HOLIDAY" -> "Off"
                                                else -> "Unavailable"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = chipText.copy(alpha = 0.9f),
                                        )
                                    }
                                }
                            }
                        }
                        if (slots.none { it.available }) {
                            Text(
                                text = "All remaining slots on this date are unavailable (Light Cement). Choose another date above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.Error,
                            )
                        }
                    }
                    else -> {
                        BookAmigoEmptyState("No slots left on this date", "Choose another date above.")
                    }
                }

                if (providers.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Professional preference", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                        TextButton(onClick = onBrowseProfessionals) { Text("View profiles") }
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item(key = "nearest_pro") {
                            SelectableOptionChip(
                                label = "Nearest Pro",
                                selected = selectedAgentId == null,
                                onClick = { selectedAgentId = null },
                            )
                        }
                        items(providers, key = { it.id }) { prov ->
                            val label = prov.name ?: "Pro"
                            val starSuffix = prov.rating?.let { " ★$it" } ?: ""
                            SelectableOptionChip(
                                label = "$label$starSuffix",
                                selected = selectedAgentId == prov.id,
                                onClick = { selectedAgentId = prov.id },
                            )
                        }
                    }
                }
                BookAmigoTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = "Notes for professional (optional)",
                )
            }
        }
        item {
            BookAmigoCard {
                BookAmigoSectionHeader("Booking summary", "Final amount is calculated by BookAmigo")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Service", color = BookAmigoColors.NightNavySecondary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        service.name,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                }
                spec.summaryNote?.takeIf { it.isNotBlank() }?.let { optSummary ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Selected Options", color = BookAmigoColors.NightNavySecondary)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            optSummary,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.End,
                            color = BookAmigoColors.NightNavyPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Address", color = BookAmigoColors.NightNavySecondary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${address.label} · ${address.city} ${address.pincode}",
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (selectedSlotIso.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Scheduled", color = BookAmigoColors.NightNavySecondary)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            formatIstDateTime(selectedSlotIso),
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (discountPaise > 0 && !couponCode.isNullOrBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Coupon ($couponCode)", color = BookAmigoColors.NightNavySecondary)
                        Text("-₹${discountPaise / 100}", fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Service Price", color = BookAmigoColors.NightNavySecondary)
                    Text("₹${serviceSubtotalPaise / 100}", fontWeight = FontWeight.Medium)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Platform Fee (15%)", color = BookAmigoColors.NightNavySecondary)
                    Text("₹${platformFeePaise / 100}", fontWeight = FontWeight.Medium)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Total Payable", fontWeight = FontWeight.Bold)
                    Text("₹${payablePaise / 100}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                }
                Text(
                    "15% platform fee is calculated on service price only, excluding spare parts, materials & applicable taxes. Approved refunds are initiated within 48 hours. Additional work requires your approval through BookAmigo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoColors.NightNavySecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { termsAccepted = !termsAccepted },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = termsAccepted,
                        onCheckedChange = { termsAccepted = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = BookAmigoColors.NightNavyPrimary,
                            checkmarkColor = BookAmigoColors.GoldenYellowAccent,
                        ),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "I accept the Customer Terms & Conditions and Cancellation & Refund Policy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoColors.NightNavyPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Read full Terms & Conditions (Effective 1 Jan 2027)",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoColors.NightNavyPrimary,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                            modifier = Modifier.clickable { showTermsDialog = true },
                        )
                    }
                }
                Text("Prepaid online payment only (UPI, cards, net banking via Razorpay). No Cash on Delivery. Payment is held securely in the BookAmigo Admin escrow wallet until work completes, then split automatically (15% platform fee to Admin, service fee to professional).", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                error?.let { BookAmigoErrorBanner(it) }
                if (agentUnavailableError && selectedAgentId != null) {
                    OutlinedButton(
                        onClick = {
                            selectedAgentId = null
                            agentUnavailableError = false
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Switch to Auto-Assign (Any Available Agent)", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                    }
                }
                BookAmigoPrimaryButton(
                    text = if (loading) "Processing payment…" else "Confirm Booking & Pay · ₹${payablePaise / 100}",
                    loading = loading,
                    enabled = selectedSlotIso.isNotBlank() && termsAccepted && !loading,
                    onClick = {
                        scope.launch {
                            loading = true
                            error = null
                            agentUnavailableError = false
                            val combinedNotes = listOfNotNull(
                                spec.summaryNote?.takeIf { it.isNotBlank() },
                                notes.trim().takeIf { it.isNotEmpty() },
                            ).joinToString(" | ").take(500).ifBlank { null }
                            when (val res = apiClient.createBooking(
                                serviceId = service.id,
                                addressId = address.id,
                                scheduledAt = selectedSlotIso,
                                durationMins = durationMins,
                                agentId = selectedAgentId,
                                notes = combinedNotes,
                                couponCode = couponCode,
                                spec = spec,
                            )) {
                                is ApiResult.Success -> {
                                    val bookingId = res.data.booking.id
                                    when (val orderRes = apiClient.createRazorpayOrder(bookingId)) {
                                        is ApiResult.Error -> {
                                            error = "${orderRes.message} Your booking is saved as unpaid — complete payment to send it to professionals."
                                            onBookingCreated(bookingId)
                                        }
                                        is ApiResult.Success -> {
                                            val order = orderRes.data
                                            if (order.alreadyPaid) {
                                                onBookingCreated(bookingId)
                                            } else if (!razorpayAdapter.isConfigured()) {
                                                error = "Online payment gateway is unavailable on this device. No Cash on Delivery is available."
                                                onBookingCreated(bookingId)
                                            } else {
                                                val checkoutRes = razorpayAdapter.openCheckout(
                                                    keyId = order.keyId,
                                                    orderId = order.orderId,
                                                    amountPaise = order.amount,
                                                    currency = order.currency,
                                                    description = "${service.name} (Prepaid Escrow)",
                                                    customerName = currentUser?.name,
                                                    customerEmail = currentUser?.email,
                                                    customerPhone = currentUser?.phone,
                                                )
                                                when (checkoutRes) {
                                                    is com.bookamigo.shared.platform.RazorpayCheckoutResult.Success -> {
                                                        val resolvedOrderId = checkoutRes.orderId.ifBlank { order.orderId }
                                                        when (val verifyRes = apiClient.verifyRazorpayPayment(
                                                            bookingId = bookingId,
                                                            orderId = resolvedOrderId,
                                                            paymentId = checkoutRes.paymentId,
                                                            signature = checkoutRes.signature,
                                                        )) {
                                                            is ApiResult.Success -> onBookingCreated(bookingId)
                                                            is ApiResult.Error -> {
                                                                error = verifyRes.message
                                                                onBookingCreated(bookingId)
                                                            }
                                                        }
                                                    }
                                                    is com.bookamigo.shared.platform.RazorpayCheckoutResult.Cancelled -> {
                                                        error = "Payment cancelled. Professionals are notified only after online payment is completed."
                                                        onBookingCreated(bookingId)
                                                    }
                                                    is com.bookamigo.shared.platform.RazorpayCheckoutResult.Error -> {
                                                        apiClient.markRazorpayPaymentFailed(bookingId, order.orderId)
                                                        error = checkoutRes.reason
                                                        onBookingCreated(bookingId)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                is ApiResult.Error -> {
                                    error = res.message
                                    agentUnavailableError = res.code == "AGENT_UNAVAILABLE" && selectedAgentId != null
                                }
                            }
                            loading = false
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun CustomerBookingsScreen(
    apiClient: BookAmigoApiClient,
    onTrackBooking: (String) -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    onBookService: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var bookings by remember { mutableStateOf<List<BookingSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedFilter by remember { mutableStateOf("ALL") }

    fun refresh(silent: Boolean = false) {
        scope.launch {
            if (!silent) loading = true
            error = null
            when (val res = apiClient.getCustomerBookings()) {
                is ApiResult.Success -> bookings = res.data.bookings
                is ApiResult.Error -> if (!silent) error = bookingsError(res.code, res.message)
            }
            if (!silent) loading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh()
        while (true) {
            kotlinx.coroutines.delay(15_000)
            refresh(silent = true)
        }
    }

    val filteredBookings = bookings.filter { booking ->
        when (selectedFilter) {
            "UPCOMING" -> booking.status in setOf("PENDING_PAYMENT", "AWAITING_AGENT", "CONFIRMED", "ASSIGNED", "ACCEPTED")
            "IN_PROGRESS" -> booking.status in setOf("ON_THE_WAY", "ARRIVED", "IN_PROGRESS")
            "COMPLETED" -> booking.status == "COMPLETED"
            "CANCELLED" -> booking.status in setOf("CANCELLED", "REJECTED")
            else -> true
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Bookings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    Text("Manage and track your appointments", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                }
                IconButton(onClick = { refresh() }) { Icon(Icons.Default.Refresh, contentDescription = "Refresh bookings", tint = BookAmigoColors.NightNavyPrimary) }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ALL" to "All", "UPCOMING" to "Upcoming", "IN_PROGRESS" to "In progress", "COMPLETED" to "Completed", "CANCELLED" to "Cancelled")) { (value, label) ->
                    FilterChip(
                        selected = selectedFilter == value,
                        onClick = { selectedFilter = value },
                        label = { Text(label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BookAmigoColors.NightNavyPrimary,
                            selectedLabelColor = BookAmigoColors.GoldenYellowAccent,
                            containerColor = BookAmigoColors.WarmBeigeSurface,
                            labelColor = BookAmigoColors.NightNavyPrimary,
                        ),
                    )
                }
            }
        }
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item {
                BookAmigoErrorBanner(error!!)
                BookAmigoSecondaryButton(
                    text = if (error == "Your session has expired. Please sign in again.") "Sign in again" else "Try again",
                    onClick = if (error == "Your session has expired. Please sign in again.") onSessionExpired else ({ refresh() }),
                )
            }
        } else if (filteredBookings.isEmpty()) {
            item {
                BookAmigoCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.EventAvailable, contentDescription = null, tint = BookAmigoColors.GoldenYellowAccent, modifier = Modifier.size(48.dp))
                        Text(if (bookings.isEmpty()) "No bookings yet" else "No ${selectedFilter.lowercase().replace('_', ' ')} bookings", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                        Text(if (bookings.isEmpty()) "Choose a service and book your first appointment." else "Try another filter to see your appointments.", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (bookings.isEmpty()) Button(
                    onClick = onBookService,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoColors.GoldenYellowAccent, contentColor = BookAmigoColors.NightNavyPrimary),
                ) { Text("Book a Service", fontWeight = FontWeight.Bold) }
            }
        } else {
            items(filteredBookings, key = { it.id }) { b ->
                BookAmigoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Booking #${b.id.takeLast(6).uppercase()}", fontWeight = FontWeight.SemiBold)
                        BookAmigoStatusBadge(label = b.status.replace("_", " "), isPositive = b.status == "COMPLETED")
                    }
                    Text("${b.service?.name ?: "Home Service"} · ₹${b.totalAmount / 100}", fontWeight = FontWeight.Medium)
                    if (b.scheduledAt.isNotBlank()) {
                        Text("Scheduled: ${formatIstDateTime(b.scheduledAt)}", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                    }
                    b.agent?.name?.let { pro -> Text("Professional: $pro", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary) }
                    var payment by remember(b.id) { mutableStateOf<PaymentStatusResponse?>(null) }
                    var paymentLoading by remember(b.id) { mutableStateOf(true) }
                    LaunchedEffect(b.id, b.status) {
                        when (val result = apiClient.getBookingPaymentStatus(b.id)) {
                            is ApiResult.Success -> payment = result.data
                            is ApiResult.Error -> payment = null
                        }
                        paymentLoading = false
                    }
                    if (paymentLoading) {
                        Text("Checking payment status…", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val paymentLabel = payment?.payment?.status ?: "NOT_STARTED"
                        val paymentCopy = when (paymentLabel) {
                            "PAID" -> "Payment confirmed"
                            "FAILED" -> "Payment failed — retry available in Tracking."
                            "PENDING" -> "Payment pending — pay anytime in Tracking."
                            else -> "Payment not started"
                        }
                        BookAmigoStatusBadge(label = paymentCopy, isPositive = paymentLabel == "PAID", isWarning = paymentLabel == "FAILED")
                        if (paymentLabel == "FAILED") {
                            Text("Need help? Contact support with booking #${b.id.takeLast(6).uppercase()}.", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    val normalizedTimelineStatus = when (b.status.uppercase()) {
                        "CONFIRMED", "ASSIGNED" -> "ACCEPTED"
                        else -> b.status.uppercase()
                    }
                    val timeline = listOf("PENDING_PAYMENT", "AWAITING_AGENT", "ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS", "COMPLETED")
                    val currentStep = timeline.indexOf(normalizedTimelineStatus)
                    if (currentStep >= 0) {
                        Text("Status timeline", fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            timeline.forEachIndexed { index, step ->
                                val shortLabel = when (step) {
                                    "PENDING_PAYMENT" -> "Placed"
                                    "AWAITING_AGENT" -> "Requested"
                                    "ACCEPTED" -> "Accepted"
                                    "ON_THE_WAY" -> "On way"
                                    "ARRIVED" -> "Arrived"
                                    "IN_PROGRESS" -> "Working"
                                    else -> "Done"
                                }
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        color = if (index <= currentStep) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.WarmBeigeBackground,
                                        shape = androidx.compose.foundation.shape.CircleShape,
                                        modifier = Modifier.size(10.dp),
                                    ) {}
                                    Text(shortLabel, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (b.status in listOf("PENDING_PAYMENT", "AWAITING_AGENT", "ACCEPTED", "CONFIRMED", "ASSIGNED")) {
                        var showReschedule by remember(b.id) { mutableStateOf(false) }
                        var confirmCancel by remember(b.id) { mutableStateOf(false) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookAmigoSecondaryButton(
                                text = "Reschedule",
                                modifier = Modifier.weight(1f),
                                onClick = { showReschedule = !showReschedule },
                            )
                            BookAmigoSecondaryButton(
                                text = if (confirmCancel) "Keep Booking" else "Cancel Booking",
                                modifier = Modifier.weight(1f),
                                onClick = { confirmCancel = !confirmCancel },
                            )
                        }
                        if (confirmCancel) {
                            BookAmigoPrimaryButton(
                                text = "Confirm Cancel",
                                onClick = {
                                    scope.launch {
                                        when (val res = apiClient.cancelBooking(b.id)) {
                                            is ApiResult.Success -> {
                                                confirmCancel = false
                                                refresh()
                                            }
                                            is ApiResult.Error -> error = customerError(res.message)
                                        }
                                    }
                                },
                            )
                        }
                        if (showReschedule) {
                            val dateOptions = remember { com.bookamigo.shared.platform.upcomingIstDates(4) }
                            var reschedDate by remember(b.id) { mutableStateOf(dateOptions.firstOrNull()?.second ?: "") }
                            var availableSlots by remember(b.id) { mutableStateOf<List<AvailableSlotDto>>(emptyList()) }
                            var reschedSlot by remember(b.id) { mutableStateOf("") }
                            var loadingSlots by remember(b.id) { mutableStateOf(false) }
                            var reschedBusy by remember(b.id) { mutableStateOf(false) }
                            var reschedStatus by remember(b.id) { mutableStateOf<String?>(null) }

                            suspend fun loadSlotsForDate(isoDate: String) {
                                loadingSlots = true
                                reschedStatus = null
                                availableSlots = emptyList()
                                reschedSlot = ""
                                when (val sRes = apiClient.getAvailableSlots(b.agentId ?: "", b.serviceId ?: "", isoDate, excludeBookingId = b.id)) {
                                    is ApiResult.Success -> {
                                        availableSlots = sRes.data.slots
                                        reschedSlot = availableSlots.firstOrNull()?.startIso.orEmpty()
                                        if (availableSlots.isEmpty()) {
                                            reschedStatus = "No open slots on this date. Pick another date."
                                        }
                                    }
                                    is ApiResult.Error -> reschedStatus = sRes.message
                                }
                                loadingSlots = false
                            }

                            LaunchedEffect(showReschedule, reschedDate) {
                                if (showReschedule && reschedDate.isNotBlank()) {
                                    loadSlotsForDate(reschedDate)
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(dateOptions) { (label, isoDate) ->
                                    SelectableOptionChip(
                                        label = label,
                                        selected = reschedDate == isoDate,
                                        onClick = { reschedDate = isoDate },
                                    )
                                }
                            }
                            if (loadingSlots) {
                                Text("Loading open time slots…", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                            } else if (availableSlots.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(availableSlots.take(10), key = { it.startIso }) { slot ->
                                        SelectableOptionChip(
                                            label = formatIstTime(slot.startIso),
                                            selected = reschedSlot == slot.startIso,
                                            onClick = { reschedSlot = slot.startIso },
                                        )
                                    }
                                }
                            }
                            reschedStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.ErrorRed) }
                            BookAmigoPrimaryButton(
                                text = if (reschedBusy) "Rescheduling..." else "Confirm Reschedule",
                                loading = reschedBusy,
                                enabled = reschedSlot.isNotBlank() && !loadingSlots && !reschedBusy,
                                onClick = {
                                    scope.launch {
                                        reschedBusy = true
                                        reschedStatus = null
                                        when (val res = apiClient.rescheduleBooking(b.id, reschedSlot)) {
                                            is ApiResult.Success -> {
                                                showReschedule = false
                                                refresh()
                                            }
                                            is ApiResult.Error -> reschedStatus = res.message
                                        }
                                        reschedBusy = false
                                    }
                                },
                            )
                        }
                    }
                    if (b.status == "COMPLETED") {
                        var showReview by remember(b.id) { mutableStateOf(false) }
                        var reviewRating by remember(b.id) { mutableStateOf(b.review?.rating ?: 5) }
                        var reviewComment by remember(b.id) { mutableStateOf(b.review?.comment.orEmpty()) }
                        var reviewExists by remember(b.id) { mutableStateOf(b.review != null) }
                        var reviewLoading by remember(b.id) { mutableStateOf(false) }
                        var reviewError by remember(b.id) { mutableStateOf<String?>(null) }
                        BookAmigoSecondaryButton(
                            text = if (reviewExists) "Edit Rating (${reviewRating}★)" else "Rate & Review",
                            onClick = {
                                showReview = !showReview
                                if (showReview) {
                                    reviewError = null
                                    reviewLoading = true
                                    scope.launch {
                                        when (val rRes = apiClient.getReview(b.id)) {
                                            is ApiResult.Success -> {
                                                val rev = rRes.data.review
                                                reviewExists = rev != null
                                                if (rev != null) {
                                                    if (rev.rating in 1..5) reviewRating = rev.rating
                                                    reviewComment = rev.comment.orEmpty()
                                                }
                                            }
                                            is ApiResult.Error -> reviewError = customerError(rRes.message)
                                        }
                                        reviewLoading = false
                                    }
                                }
                            },
                        )
                        if (showReview) {
                            if (reviewLoading) {
                                Text("Loading your review…", style = MaterialTheme.typography.bodySmall)
                            } else {
                                Text(
                                    if (reviewExists) "Update your review" else "Share your experience",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    (1..5).forEach { star ->
                                        BookAmigoSecondaryButton(
                                            text = if (star <= reviewRating) "★" else "☆",
                                            onClick = { reviewRating = star },
                                        )
                                    }
                                }
                                BookAmigoTextField(
                                    value = reviewComment,
                                    onValueChange = {
                                        reviewComment = it.take(1000)
                                        reviewError = null
                                    },
                                    label = "Your Review",
                                )
                                reviewError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                                BookAmigoPrimaryButton(
                                    text = if (reviewExists) "Update Review" else "Submit Review",
                                    enabled = reviewRating in 1..5 && !reviewLoading,
                                    onClick = {
                                        reviewLoading = true
                                        reviewError = null
                                        scope.launch {
                                            when (val res = apiClient.submitReview(b.id, reviewRating, reviewComment.trim())) {
                                                is ApiResult.Success -> {
                                                    reviewExists = true
                                                    reviewLoading = false
                                                    showReview = false
                                                    refresh()
                                                }
                                                is ApiResult.Error -> {
                                                    reviewLoading = false
                                                    reviewError = res.message
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    if (b.status !in listOf("CANCELLED", "REJECTED", "DISPUTED")) {
                        val trackLabel = when {
                            b.status == "PENDING_PAYMENT" -> "Track & Pay (Razorpay)"
                            b.status in listOf("ASSIGNED", "ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS") -> "Track & Extra Work"
                            b.status == "COMPLETED" -> "Pay, Review & Details"
                            else -> "View Order Tracking"
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookAmigoSecondaryButton(
                                text = "Chat with Pro",
                                modifier = Modifier.weight(0.9f),
                                onClick = { onOpenChat(b.id) },
                            )
                            BookAmigoPrimaryButton(
                                text = trackLabel,
                                modifier = Modifier.weight(1.3f),
                                onClick = { onTrackBooking(b.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
