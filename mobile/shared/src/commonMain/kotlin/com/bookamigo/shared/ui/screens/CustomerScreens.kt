package com.bookamigo.shared.ui.screens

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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bookamigo.shared.model.*
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.*
import kotlinx.coroutines.launch
import bookamigo.shared.generated.resources.Res
import bookamigo.shared.generated.resources.rajahmundry_bridge_hero
import bookamigo.shared.generated.resources.service_category_cleaning
import bookamigo.shared.generated.resources.service_category_electrical
import bookamigo.shared.generated.resources.service_category_plumbing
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
    onLogout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var confirmLogout by remember { mutableStateOf(false) }
    var loggingOut by remember { mutableStateOf(false) }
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
                    Column {
                        Text(user?.name?.ifBlank { "BookAmigo customer" } ?: "BookAmigo customer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.OnDark)
                        Text(user?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.OnDark.copy(alpha = .82f))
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
                Text("Manage your personal information, saved addresses and notification preferences from the account shortcuts.", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
            }
        }
        item {
            OutlinedButton(
                onClick = { if (!loggingOut) confirmLogout = true },
                enabled = !loggingOut,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BookAmigoColors.ErrorRed),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BookAmigoColors.ErrorRed),
            ) {
                Icon(Icons.Default.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (loggingOut) "Logging out…" else "Log out")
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
fun CustomerAddressSelectorScreen(apiClient: BookAmigoApiClient) {
    var addresses by remember { mutableStateOf<List<AddressDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val result = apiClient.getAddresses()) {
                is ApiResult.Success -> {
                    addresses = result.data.addresses
                    selectedId = result.data.addresses.firstOrNull()?.id
                }
                is ApiResult.Error -> error = customerError(result.message)
            }
            loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BookAmigoSectionHeader("Choose service address", "Nearest-professional dispatch uses this saved address") }
        if (loading) item { BookAmigoSkeletonCard() }
        else if (error != null) item { BookAmigoErrorBanner(error!!); BookAmigoSecondaryButton("Try again", onClick = { refresh() }) }
        else if (addresses.isEmpty()) item { BookAmigoEmptyState("No saved addresses", "Add an address before booking a professional.") }
        else items(addresses) { address ->
            BookAmigoCard(modifier = Modifier.clickable { selectedId = address.id }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(address.label, fontWeight = FontWeight.Bold)
                        Text(address.line1, style = MaterialTheme.typography.bodySmall)
                        Text("${address.city} · ${address.pincode}", style = MaterialTheme.typography.labelSmall)
                    }
                    if (selectedId == address.id) BookAmigoStatusBadge("Selected", isPositive = true)
                }
            }
        }
        if (!loading && error == null && addresses.isNotEmpty()) item {
            Text("Selected address will be revalidated during booking.", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
        }
    }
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
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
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
        loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }

    val visibleCategories = categories.filter { category ->
        query.isBlank() || category.name.contains(query, ignoreCase = true) || category.group.orEmpty().contains(query, ignoreCase = true)
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Surface(color = BookAmigoColors.WarmBeigeBackground, shape = androidx.compose.foundation.shape.RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.clickable(onClick = onOpenLocation), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = BookAmigoColors.NightNavyPrimary, shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp), modifier = Modifier.size(34.dp)) { Box(contentAlignment = Alignment.Center) { Text("A", color = BookAmigoColors.GoldenYellowAccent, fontWeight = FontWeight.Bold) } }
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) { Text("Danavaipeta", color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.SemiBold); Icon(Icons.Default.ExpandMore, contentDescription = "Choose address", tint = BookAmigoColors.NightNavyPrimary) }
                                Text("Rajahmundry • Choose address", color = BookAmigoColors.NightNavySecondary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(onClick = onOpenNotifications) { Icon(Icons.Default.NotificationsNone, contentDescription = "Notifications", tint = BookAmigoColors.NightNavyPrimary) }
                    }
                    Text("Good day, ${userName ?: "there"}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary, maxLines = 1)
                    Text("What can we help you with today?", color = BookAmigoColors.NightNavySecondary)
                    OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Search for a service", maxLines = 1) }, leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") }, trailingIcon = { if (query.isNotBlank()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear search") } }, singleLine = true, shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).onFocusChanged { searchFocused = it.isFocused }, colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(unfocusedContainerColor = BookAmigoColors.WarmBeigeBackground, focusedContainerColor = BookAmigoColors.WarmBeigeBackground, unfocusedBorderColor = BookAmigoColors.WarmBeigeSurface, focusedBorderColor = BookAmigoColors.GoldenYellowAccent))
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
            }
        }
        if (searchFocused || query.isNotBlank()) {
            item { Text("Search results", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary) }
            if (loading) item { BookAmigoSkeletonCard() }
            else if (error != null) item { BookAmigoErrorBanner(error!!); BookAmigoSecondaryButton(text = "Try again", onClick = { refresh() }) }
            else if (visibleCategories.isEmpty()) item { BookAmigoEmptyState("No matching services", "Try electrician, plumbing or home cleaning.") }
            else item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleCategories.forEach { cat ->
                        Surface(color = BookAmigoColors.WarmBeigeSurface, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { onSelectCategory(cat) }) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(64.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                    when (cat.slug.lowercase()) {
                                        "electrician", "electricians", "electrical" -> Image(painterResource(Res.drawable.service_category_electrical), cat.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        "plumber", "plumbers", "plumbing" -> Image(painterResource(Res.drawable.service_category_plumbing), cat.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        "home-cleaning", "house-cleaning", "cleaning" -> Image(painterResource(Res.drawable.service_category_cleaning), cat.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        else -> Text(cat.name.take(1).uppercase(), color = BookAmigoColors.GoldenYellowAccent, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(cat.name, color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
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
            item {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleCategories.take(3).forEach { cat ->
                        Surface(
                            color = BookAmigoColors.NightNavyPrimary,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight().clickable { onSelectCategory(cat) },
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)), contentAlignment = Alignment.Center) {
                                    when (cat.slug.lowercase()) {
                                        "electrician", "electricians", "electrical" -> Image(painterResource(Res.drawable.service_category_electrical), cat.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        "plumber", "plumbers", "plumbing" -> Image(painterResource(Res.drawable.service_category_plumbing), cat.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        "home-cleaning", "house-cleaning", "cleaning" -> Image(painterResource(Res.drawable.service_category_cleaning), cat.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        else -> Text(cat.name.take(1).uppercase(), color = BookAmigoColors.GoldenYellowAccent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Column(Modifier.fillMaxWidth().heightIn(min = 82.dp).padding(horizontal = 5.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        ServiceCategoryIconBadge(slug = cat.slug, modifier = Modifier.size(34.dp), contentDescription = "${cat.name} service")
                                        Text(cat.name, color = BookAmigoColors.OnDark, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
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
    var professional by remember(agentId) { mutableStateOf<Map<String, String>?>(null) }
    var loading by remember(agentId) { mutableStateOf(true) }
    var error by remember(agentId) { mutableStateOf<String?>(null) }
    var saved by remember(agentId) { mutableStateOf(false) }
    LaunchedEffect(agentId) {
        when (val result = apiClient.getProviders()) {
            is ApiResult.Success -> professional = result.data["providers"].orEmpty().firstOrNull { it["id"] == agentId }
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
                            Text(profile["name"].orEmpty().ifBlank { "P" }.take(1).uppercase(), color = BookAmigoColors.GoldenYellowHighlight, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(profile["name"].orEmpty().ifBlank { "BookAmigo professional" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            profile["verificationStatus"]?.let { BookAmigoStatusBadge(it, isPositive = it == "APPROVED") }
                        }
                    }
                    profile["bio"]?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    profile["experienceYears"]?.let { Text("$it years experience", style = MaterialTheme.typography.bodySmall) }
                    profile["rating"]?.let { Text("★ $it · verified reviews", color = BookAmigoColors.NightNavySecondary) }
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
    onSelectService: (ServiceDto) -> Unit,
) {
    var services by remember(categoryId) { mutableStateOf<List<ServiceDto>>(emptyList()) }
    var loading by remember(categoryId) { mutableStateOf(true) }
    var error by remember(categoryId) { mutableStateOf<String?>(null) }
    var query by remember(categoryId) { mutableStateOf("") }
    var sortByPrice by remember(categoryId) { mutableStateOf(false) }

    LaunchedEffect(categoryId) {
        loading = true
        error = null
        when (val res = apiClient.getServices(categoryId)) {
            is ApiResult.Success -> services = res.data.services
            is ApiResult.Error -> error = customerError(res.message)
        }
        loading = false
    }

    val categorySlug = categoryName.lowercase().replace(' ', '-')
    val categoryDescription = when {
        categorySlug.contains("electric") -> "Trusted electrical help for everyday home repairs."
        categorySlug.contains("plumb") -> "Reliable plumbing support for repairs and installations."
        categorySlug.contains("clean") -> "Thoughtful home cleaning from local professionals."
        else -> "Choose a verified home service for your address."
    }
    val categoryHeading = when {
        categorySlug.contains("electric") -> "Electrical services"
        categorySlug.contains("plumb") -> "Plumbing services"
        categorySlug.contains("clean") -> "Professional home cleaning"
        else -> categoryName
    }
    val searchAliases = when {
        categorySlug.contains("electric") -> listOf("electric", "electrical", "wiring", "light", "fan", "switch", "socket", "mcb", "fuse")
        categorySlug.contains("plumb") -> listOf("plumb", "tap", "pipe", "drain", "bathroom", "water", "flush", "toilet")
        categorySlug.contains("clean") -> listOf("clean", "bathroom", "kitchen", "bedroom", "deep", "move")
        else -> emptyList()
    }
    val visibleServices = services
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) || searchAliases.any { alias -> query.contains(alias, ignoreCase = true) && it.name.contains(alias, ignoreCase = true) } }
        .let { if (sortByPrice) it.sortedBy(ServiceDto::basePrice) else it }
    val hasConfiguredPrices = services.any { it.basePrice > 0 }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            Column(Modifier.fillMaxWidth().height(176.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))) {
                val image = when {
                    categorySlug.contains("electric") -> Res.drawable.service_banner_electrical
                    categorySlug.contains("plumb") -> Res.drawable.service_banner_plumbing
                    categorySlug.contains("clean") -> Res.drawable.service_banner_cleaning
                    else -> Res.drawable.rajahmundry_bridge_hero
                }
                Box(Modifier.fillMaxWidth().weight(1f).background(BookAmigoColors.WarmBeigeSurface), contentAlignment = Alignment.Center) {
                    Image(painterResource(image), categoryName, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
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
        if (loading) {
            item { BookAmigoSkeletonCard() }
        } else if (error != null) {
            item { BookAmigoErrorBanner(error!!) }
        } else if (visibleServices.isEmpty()) {
            item { BookAmigoEmptyState(if (query.isBlank()) "Services are being prepared" else "No matching services", if (query.isBlank()) "Configured services will appear here once pricing and availability are approved." else "Try a different service name.") }
        } else {
            items(visibleServices) { svc ->
                BookAmigoServiceCard(
                    name = svc.name,
                    priceLabel = if (svc.basePrice > 0) "₹${svc.basePrice / 100}" else "Price on request",
                    supportingText = if (svc.basePrice > 0) "Server-confirmed starting price" else "Pricing is being configured",
                    onClick = { onSelectService(svc) },
                )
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
    var professionals by remember(service.id) { mutableStateOf<List<Map<String, String>>>(emptyList()) }
    var loading by remember(service.id) { mutableStateOf(true) }
    var error by remember(service.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(service.id) {
        when (val result = apiClient.getProviders()) {
            is ApiResult.Success -> professionals = result.data["providers"].orEmpty()
            is ApiResult.Error -> error = customerError(result.message)
        }
        loading = false
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BookAmigoSectionHeader("Choose a professional", service.name) }
        item {
            BookAmigoCard {
                Text("${service.name} · from ₹${service.basePrice / 100}/hr", fontWeight = FontWeight.SemiBold)
                Text("Availability and pricing are confirmed by the server before booking.", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (loading) item { BookAmigoSkeletonCard() }
        else if (error != null) item { BookAmigoErrorBanner(error!!) }
        else if (professionals.isEmpty()) item {
            BookAmigoEmptyState("No professionals available", "Try another service or check again later.")
        } else {
            items(professionals) { professional ->
                val id = professional["id"] ?: return@items
                val name = professional["name"]?.takeIf { it.isNotBlank() } ?: "BookAmigo professional"
                val bio = professional["bio"]?.takeIf { it.isNotBlank() }
                BookAmigoCard(modifier = Modifier.clickable { onSelectProfessional(id) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.Bold)
                            bio?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            professional["experienceYears"]?.let { Text("$it years experience", style = MaterialTheme.typography.labelMedium) }
                            professional["verificationStatus"]?.let { BookAmigoStatusBadge(label = it) }
                        }
                        Text("View", color = BookAmigoColors.NightNavyPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerBookScreen(
    service: ServiceDto,
    apiClient: BookAmigoApiClient,
    initialAgentId: String? = null,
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
            is ApiResult.Error -> error = customerError(res.message)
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
        var providers by remember { mutableStateOf<List<Map<String, String>>>(emptyList()) }
        var selectedAgentId by remember { mutableStateOf(initialAgentId) }
        LaunchedEffect(service.id) {
            when (val pRes = apiClient.getProviders()) {
                is ApiResult.Success -> {
                    providers = pRes.data["providers"] ?: emptyList()
                    if (selectedAgentId == null) selectedAgentId = providers.firstOrNull()?.get("id")
                }
                is ApiResult.Error -> Unit
            }
        }
        if (providers.isNotEmpty()) {
            Text("Select Professional", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                providers.take(3).forEach { prov ->
                    val pid = prov["id"] ?: return@forEach
                    val pname = prov["name"] ?: "Pro"
                    BookAmigoSecondaryButton(
                        text = if (selectedAgentId == pid) "✓ $pname" else pname,
                        onClick = { selectedAgentId = pid },
                    )
                }
            }
        }
        val dateOptions = remember { com.bookamigo.shared.platform.upcomingIstDates(4) }
        var selectedDate by remember { mutableStateOf(dateOptions.firstOrNull()?.second ?: "") }
        var selectedSlotIso by remember { mutableStateOf("${selectedDate}T04:30:00.000Z") }
        var slots by remember { mutableStateOf<List<String>>(emptyList()) }
        var slotsLoaded by remember { mutableStateOf(false) }
        var serverQuotation by remember { mutableStateOf<QuotationDto?>(null) }
        var durationMins by remember { mutableStateOf(60) }
        LaunchedEffect(selectedAgentId, selectedDate, durationMins) {
            val agentId = selectedAgentId ?: return@LaunchedEffect
            when (val res = apiClient.getAvailableSlots(agentId, service.id, selectedDate, durationMins)) {
                is ApiResult.Success -> {
                    slots = res.data.slots.map { it.startIso }
                    serverQuotation = res.data.quotation
                    slotsLoaded = true
                }
                is ApiResult.Error -> error = customerError(res.message)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dateOptions.forEach { (label, isoDate) ->
                BookAmigoSecondaryButton(
                    text = if (selectedDate == isoDate) "✓ $label" else label,
                    onClick = {
                        selectedDate = isoDate
                        scope.launch {
                            slots = emptyList()
                            slotsLoaded = false
                            serverQuotation = null
                            val agentId = selectedAgentId
                            if (agentId == null) {
                                error = "Select a professional to see available times."
                            } else {
                                when (val res = apiClient.getAvailableSlots(agentId, service.id, isoDate, durationMins)) {
                                    is ApiResult.Success -> {
                                        slots = res.data.slots.map { it.startIso }
                                        serverQuotation = res.data.quotation
                                        slotsLoaded = true
                                        if (slots.isEmpty()) error = "No times are available on $label. Choose another date."
                                    }
                                    is ApiResult.Error -> error = customerError(res.message)
                                }
                            }
                        }
                    },
                )
            }
        }
        if (slots.isNotEmpty()) {
            Text("Choose a time", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.take(6).forEach { slot ->
                    BookAmigoSecondaryButton(
                        text = if (selectedSlotIso == slot) "✓ ${slot.substringAfter("T").take(5)}" else slot.substringAfter("T").take(5),
                        onClick = { selectedSlotIso = if (slot.contains("T")) slot else "${selectedDate}T$slot:00.000Z" },
                    )
                }
            }
        } else if (slotsLoaded) {
            BookAmigoEmptyState("No slots available", "This professional is fully booked for the selected date.")
        }
        Text("Choose duration", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 120, 180).forEach { minutes ->
                BookAmigoSecondaryButton(
                    text = if (durationMins == minutes) "✓ ${minutes / 60} hr" else "${minutes / 60} hr",
                    onClick = { durationMins = minutes },
                )
            }
        }
        var couponCode by remember { mutableStateOf("") }
        var couponStatus by remember { mutableStateOf<String?>(null) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookAmigoTextField(
                value = couponCode,
                onValueChange = { couponCode = it },
                label = "Coupon Code",
                modifier = Modifier.weight(1f),
            )
            BookAmigoSecondaryButton(
                text = if (couponStatus == "Coupon applied") "Remove" else "Apply",
                onClick = {
                    if (couponStatus == "Coupon applied") {
                        couponCode = ""
                        couponStatus = null
                    } else if (couponCode.isNotBlank()) {
                        scope.launch {
                            when (val res = apiClient.validateCoupon(couponCode.trim(), service.basePrice)) {
                                is ApiResult.Success -> couponStatus = "Coupon applied"
                                is ApiResult.Error -> couponStatus = res.message
                            }
                        }
                    }
                },
            )
        }
        couponStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Text(
            "Estimated Total: ₹${(service.basePrice * durationMins / 60) / 100}${if (couponStatus == "Coupon applied") " (Coupon applied)" else ""}",
            fontWeight = FontWeight.SemiBold,
        )
        serverQuotation?.let { quotation ->
            BookAmigoCard {
                BookAmigoSectionHeader("Booking summary", "Final amount is calculated by BookAmigo")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${service.name} · ${durationMins / 60} hr")
                    Text("₹${quotation.totalAmount / 100}", fontWeight = FontWeight.Bold)
                }
                Text("Server quotation confirmed for the selected slot.", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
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
                    when (val res = apiClient.createBooking(service.id, addrId, selectedSlotIso, durationMins)) {
                        is ApiResult.Success -> onBookingCreated()
                        is ApiResult.Error -> error = customerError(res.message)
                    }
                    loading = false
                }
            },
        )
    }
}

@Composable
fun CustomerBookingsScreen(
    apiClient: BookAmigoApiClient,
    onTrackBooking: (String) -> Unit = {},
    onBookService: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var bookings by remember { mutableStateOf<List<BookingSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedFilter by remember { mutableStateOf("ALL") }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            when (val res = apiClient.getCustomerBookings()) {
                is ApiResult.Success -> bookings = res.data.bookings
                is ApiResult.Error -> error = bookingsError(res.code, res.message)
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val filteredBookings = bookings.filter { booking ->
        when (selectedFilter) {
            "UPCOMING" -> booking.status in setOf("AWAITING_AGENT", "ASSIGNED", "ACCEPTED")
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
            items(filteredBookings) { b ->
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
                    var payment by remember(b.id) { mutableStateOf<PaymentStatusResponse?>(null) }
                    var paymentLoading by remember(b.id) { mutableStateOf(true) }
                    LaunchedEffect(b.id) {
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
                            "FAILED" -> "Payment failed — retry is available when the provider is configured."
                            "PENDING" -> "Payment pending — you can safely return to this booking later."
                            else -> "Payment not started"
                        }
                        BookAmigoStatusBadge(label = paymentCopy, isPositive = paymentLabel == "PAID", isWarning = paymentLabel == "FAILED")
                        if (paymentLabel == "FAILED") {
                            Text("Need help? Contact support with booking #${b.id.takeLast(6)}.", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    val timeline = listOf("AWAITING_AGENT", "ACCEPTED", "IN_PROGRESS", "COMPLETED")
                    val currentStep = timeline.indexOf(b.status)
                    if (currentStep >= 0) {
                        Text("Status timeline", fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            timeline.forEachIndexed { index, step ->
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        color = if (index <= currentStep) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.WarmBeigeBackground,
                                        shape = androidx.compose.foundation.shape.CircleShape,
                                        modifier = Modifier.size(12.dp),
                                    ) {}
                                    Text(step.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (b.status in listOf("PENDING_PAYMENT", "AWAITING_AGENT", "ACCEPTED")) {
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
                            var reschedSlot by remember(b.id) { mutableStateOf("${reschedDate}T04:30:00.000Z") }
                            var reschedStatus by remember(b.id) { mutableStateOf<String?>(null) }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                dateOptions.forEach { (label, isoDate) ->
                                    BookAmigoSecondaryButton(
                                        text = if (reschedDate == isoDate) "✓ $label" else label,
                                        onClick = {
                                            reschedDate = isoDate
                                            reschedSlot = "${isoDate}T04:30:00.000Z"
                                            scope.launch {
                                                when (val sRes = apiClient.getAvailableSlots(b.agentId ?: "", b.serviceId ?: "", isoDate, excludeBookingId = b.id)) {
                                                    is ApiResult.Success -> reschedStatus = "Slots loaded for $label"
                                                    is ApiResult.Error -> reschedStatus = sRes.message
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                            reschedStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            BookAmigoPrimaryButton(
                                text = "Confirm Reschedule",
                                onClick = {
                                    scope.launch {
                                        when (val res = apiClient.rescheduleBooking(b.id, reschedSlot)) {
                                            is ApiResult.Success -> {
                                                showReschedule = false
                                                refresh()
                                            }
                                            is ApiResult.Error -> error = customerError(res.message)
                                        }
                                    }
                                },
                            )
                        }
                    }
                    if (b.status == "COMPLETED") {
                        var showReview by remember(b.id) { mutableStateOf(false) }
                        var reviewRating by remember(b.id) { mutableStateOf(5) }
                        var reviewComment by remember(b.id) { mutableStateOf("") }
                        var reviewExists by remember(b.id) { mutableStateOf(false) }
                        var reviewLoading by remember(b.id) { mutableStateOf(false) }
                        var reviewError by remember(b.id) { mutableStateOf<String?>(null) }
                        BookAmigoSecondaryButton(
                            text = "Rate & Review",
                            onClick = {
                                showReview = !showReview
                                if (showReview) {
                                    reviewError = null
                                    reviewLoading = true
                                    scope.launch {
                                        when (val rRes = apiClient.getReview(b.id)) {
                                            is ApiResult.Success -> {
                                                reviewExists = rRes.data["rating"] != null
                                                rRes.data["rating"]?.toIntOrNull()?.let { reviewRating = it }
                                                rRes.data["comment"]?.let { reviewComment = it }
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
                                    enabled = reviewRating in 1..5 && reviewComment.trim().isNotEmpty() && !reviewLoading,
                                    onClick = {
                                        if (reviewComment.trim().isEmpty()) {
                                            reviewError = "Please add a short comment before submitting."
                                        } else {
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
                                                        reviewError = customerError(res.message)
                                                    }
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    if (b.status in listOf("ASSIGNED", "IN_PROGRESS")) {
                        BookAmigoPrimaryButton(
                            text = "Track professional",
                            onClick = { onTrackBooking(b.id) },
                        )
                    }
                }
            }
        }
    }
}
