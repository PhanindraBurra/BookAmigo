package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.BookAmigoCategoryCatalog
import com.bookamigo.shared.model.AgentServiceItemRequest
import com.bookamigo.shared.model.AgentServicesConfigResponse
import com.bookamigo.shared.model.CatalogCategoryWithServicesDto
import com.bookamigo.shared.model.CatalogServiceDto
import com.bookamigo.shared.model.SaveAgentServicesRequest
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.BookAmigoLogo
import com.bookamigo.shared.ui.components.ServiceVisualThumbnail
import com.bookamigo.shared.ui.components.serviceCategoryDrawable
import com.bookamigo.shared.ui.components.serviceSubCategoryDrawable
import kotlinx.coroutines.launch

/**
 * Pure helper computing summary counts & unsaved diff for Screen 16.
 */
internal data class ServiceSettingsSummary(
    val activeCategoriesCount: Int,
    val activeServicesCount: Int,
    val configuredServicesCount: Int,
    val radiusKm: Int,
    val defaultRateInr: Int,
)

internal fun computeServiceSettingsSummary(
    categories: List<CatalogCategoryWithServicesDto>,
    selectedServiceIds: Set<String>,
    activeMap: Map<String, Boolean>,
    radiusInput: String,
    defaultRateInput: String,
    fallbackRadius: Int,
    fallbackRate: Int,
): ServiceSettingsSummary {
    val activeIds = selectedServiceIds.filter { activeMap[it] ?: true }.toSet()
    val activeCatCount = categories.count { cat -> cat.services.any { it.id in activeIds } }
    return ServiceSettingsSummary(
        activeCategoriesCount = activeCatCount,
        activeServicesCount = activeIds.size,
        configuredServicesCount = selectedServiceIds.size,
        radiusKm = radiusInput.trim().toIntOrNull()?.takeIf { it > 0 } ?: fallbackRadius,
        defaultRateInr = defaultRateInput.trim().toIntOrNull()?.takeIf { it > 0 } ?: fallbackRate,
    )
}

/**
 * Screen 16 — Service Settings.
 *
 * Reuses the Agent's saved Screen 03/07 services, INR hourly rates, and coverage radius
 * from `GET /agent/services` without duplication, supports per-service activation/deactivation
 * with active-booking warnings and confirmation dialogs, and persists atomically to `PUT /agent/services`
 * so Customer booking discovery & eligibility sync immediately.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentServiceSettingsScreen(
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var responseData by remember { mutableStateOf<AgentServicesConfigResponse?>(null) }

    var configuredServiceIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeMap by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var ratesInrMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var activeBookingsByService by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var radiusInput by remember { mutableStateOf("10") }
    var defaultRateInput by remember { mutableStateOf("") }
    var hasUnsavedChanges by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var showAddMore by remember { mutableStateOf(false) }
    var validationErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var saving by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    var pendingDeactivate by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showSaveConfirmation by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    fun hydrateFromResponse(res: AgentServicesConfigResponse) {
        responseData = res
        configuredServiceIds = res.selectedServices.map { it.serviceId }.toSet()
        activeMap = res.selectedServices.associate { it.serviceId to it.isActive }
        ratesInrMap = res.selectedServices.associate { it.serviceId to it.rateInr.toString() }
        activeBookingsByService = res.selectedServices.associate { it.serviceId to it.activeBookingsCount }
        radiusInput = res.configuration.coverageRadiusKm.toString()
        val inferredRate = res.configuration.hourlyRateInr
        defaultRateInput = inferredRate?.takeIf { it > 0 }?.toString().orEmpty()
        hasUnsavedChanges = false
        validationErrors = emptyMap()
    }

    suspend fun loadServices(initial: Boolean) {
        if (initial) loading = true else isRefreshing = true
        loadError = null
        when (val res = apiClient.getAgentServicesConfig()) {
            is ApiResult.Success -> hydrateFromResponse(res.data)
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) onSessionExpired()
                else loadError = res.message
            }
        }
        loading = false
        isRefreshing = false
    }

    LaunchedEffect(Unit) { loadServices(initial = true) }

    val config = responseData?.configuration
    val minRadius = config?.minRadiusKm ?: 1
    val maxRadius = config?.maxRadiusKm ?: 200
    val radiusPresets = config?.radiusOptionsKm?.takeIf { it.isNotEmpty() } ?: listOf(5, 10, 15, 25, 50)
    val categories = responseData?.categories.orEmpty()
    val categoryDescByName = remember {
        BookAmigoCategoryCatalog.defaultCategories.associate { it.name.lowercase() to it.description }
    }

    val summary = computeServiceSettingsSummary(
        categories = categories,
        selectedServiceIds = configuredServiceIds,
        activeMap = activeMap,
        radiusInput = radiusInput,
        defaultRateInput = defaultRateInput,
        fallbackRadius = config?.coverageRadiusKm ?: 10,
        fallbackRate = config?.hourlyRateInr ?: 0,
    )

    fun handleBackPress() {
        if (hasUnsavedChanges && !saving) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    fun requestToggleService(service: CatalogServiceDto, nextActive: Boolean) {
        if (!nextActive && service.id in configuredServiceIds) {
            pendingDeactivate = service.id to service.name
            return
        }
        if (service.id !in configuredServiceIds) {
            configuredServiceIds = configuredServiceIds + service.id
            val baseRate = (service.basePrice / 100).takeIf { it > 0 }
            val fallbackRate = defaultRateInput.trim().toIntOrNull()?.takeIf { it > 0 } ?: baseRate
            if (ratesInrMap[service.id].isNullOrBlank() && fallbackRate != null) {
                ratesInrMap = ratesInrMap + (service.id to fallbackRate.toString())
            }
        }
        activeMap = activeMap + (service.id to nextActive)
        hasUnsavedChanges = true
        statusBanner = null
        validationErrors = validationErrors - "services"
    }

    fun validateBeforeConfirm(): Boolean {
        val effectiveDefault = defaultRateInput.trim().ifBlank {
            configuredServiceIds.firstNotNullOfOrNull { ratesInrMap[it]?.trim()?.takeIf { r -> r.isNotEmpty() } }.orEmpty()
        }
        val errors = validateAgentServiceConfiguration(
            selectedServiceIds = configuredServiceIds,
            perServiceRatesInr = ratesInrMap,
            defaultRateInrInput = effectiveDefault,
            radiusKmInput = radiusInput,
            minRadiusKm = minRadius,
            maxRadiusKm = maxRadius,
        )
        validationErrors = errors
        return errors.isEmpty()
    }

    fun commitSave() {
        if (saving) return
        val fallbackDefault = defaultRateInput.trim().toIntOrNull()?.takeIf { it > 0 }
        val radiusKm = radiusInput.trim().toIntOrNull() ?: return
        val items = configuredServiceIds.map { sid ->
            val rate = ratesInrMap[sid]?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: (fallbackDefault ?: 0)
            AgentServiceItemRequest(
                serviceId = sid,
                rateInr = rate,
                isActive = activeMap[sid] ?: true,
            )
        }
        scope.launch {
            saving = true
            statusBanner = null
            val req = SaveAgentServicesRequest(
                coverageRadiusKm = radiusKm,
                hourlyRateInr = fallbackDefault,
                items = items,
            )
            when (val res = apiClient.saveAgentServicesConfig(req)) {
                is ApiResult.Success -> {
                    hydrateFromResponse(res.data)
                    statusBanner = "Service settings saved and synced for customer bookings."
                    statusIsError = false
                    onSaved()
                }
                is ApiResult.Error -> {
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        statusBanner = res.message
                        statusIsError = true
                    }
                }
            }
            saving = false
        }
    }

    if (pendingDeactivate != null) {
        val (sid, sname) = pendingDeactivate!!
        val activeJobs = activeBookingsByService[sid] ?: 0
        AlertDialog(
            onDismissRequest = { pendingDeactivate = null },
            title = { Text("Deactivate $sname?", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("You will pause receiving new customer booking requests for $sname until you reactivate it.")
                    Text(
                        text = if (activeJobs > 0) {
                            "Warning: You currently have $activeJobs accepted/active booking(s) for this service. Existing bookings stay intact and are never cancelled."
                        } else {
                            "Any existing accepted bookings remain active and unaffected."
                        },
                        color = if (activeJobs > 0) BookAmigoBrandColors.Error else BookAmigoBrandColors.SecondaryText,
                        fontWeight = if (activeJobs > 0) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        activeMap = activeMap + (sid to false)
                        hasUnsavedChanges = true
                        statusBanner = null
                        pendingDeactivate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                ) { Text("Confirm Deactivate") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeactivate = null }) {
                    Text("Keep Active", color = BookAmigoBrandColors.SecondaryText)
                }
            },
        )
    }

    if (showSaveConfirmation) {
        AlertDialog(
            onDismissRequest = { showSaveConfirmation = false },
            title = { Text("Save Service Changes?", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = {
                Text(
                    "Active categories: ${summary.activeCategoriesCount} • Active services: ${summary.activeServicesCount} • Coverage radius: ${summary.radiusKm} km.\n\nNew bookings will reflect your updated rates and eligibility immediately. Existing bookings will not be altered or cancelled.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveConfirmation = false
                        commitSave()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                ) { Text("Save Changes") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveConfirmation = false }) {
                    Text("Cancel", color = BookAmigoBrandColors.SecondaryText)
                }
            },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard unsaved changes?", fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy) },
            text = { Text("You have modified your service rates, activation, or radius without saving.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.Error),
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Stay Here", color = BookAmigoBrandColors.PrimaryNavy)
                }
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
            Surface(modifier = Modifier.fillMaxWidth(), color = BookAmigoBrandColors.White, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = ::handleBackPress) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                        BookAmigoLogo(size = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Service Settings",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                            Text(
                                text = if (config?.isBookableByCustomers == true) "Approved • Synced with Customer Booking" else "Status: ${config?.verificationStatus ?: "PENDING"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (config?.isBookableByCustomers == true) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                    IconButton(onClick = { scope.launch { loadServices(initial = false) } }, enabled = !isRefreshing && !loading && !saving) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.PrimaryNavy)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh services", tint = BookAmigoBrandColors.PrimaryNavy)
                        }
                    }
                }
            }

            if (loading && responseData == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                        Text("Loading your configured services...", style = MaterialTheme.typography.bodyMedium, color = BookAmigoBrandColors.SecondaryText)
                    }
                }
                return@Column
            }

            if (loadError != null && responseData == null) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    SectionCard(title = "Services Unavailable") {
                        Text(loadError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { scope.launch { loadServices(initial = true) } },
                            colors = ButtonDefaults.buttonColors(containerColor = BookAmigoBrandColors.PrimaryNavy),
                        ) { Text("Retry") }
                    }
                }
                return@Column
            }

            val q = searchQuery.trim().lowercase()
            val configuredCategories = categories.filter { cat ->
                cat.services.any { it.id in configuredServiceIds }
            }.filter { cat ->
                q.isBlank() || cat.name.lowercase().contains(q) || cat.services.any { it.name.lowercase().contains(q) }
            }
            val unconfiguredCategories = categories.filter { cat ->
                cat.services.isNotEmpty() && cat.services.any { it.id !in configuredServiceIds }
            }.filter { cat ->
                q.isBlank() || cat.name.lowercase().contains(q) || cat.services.any { it.name.lowercase().contains(q) }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!statusBanner.isNullOrBlank()) {
                    item { StatusAlertCard(message = statusBanner.orEmpty(), isError = statusIsError) }
                }
                if (validationErrors.isNotEmpty()) {
                    item {
                        StatusAlertCard(
                            message = validationErrors.values.first(),
                            isError = true,
                        )
                    }
                }

                // Current Service Summary
                item {
                    SectionCard(title = "Current Service Overview") {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ServiceMetricPill(
                                label = "Active Categories",
                                value = summary.activeCategoriesCount.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            ServiceMetricPill(
                                label = "Active Services",
                                value = "${summary.activeServicesCount}/${summary.configuredServicesCount}",
                                modifier = Modifier.weight(1f),
                            )
                            ServiceMetricPill(
                                label = "Coverage Radius",
                                value = "${summary.radiusKm} km",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if ((config?.activeBookingsTotal ?: 0) > 0) {
                            Text(
                                text = "Active bookings in progress/scheduled: ${config?.activeBookingsTotal}. Updating rates or deactivating services affects future bookings only.",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.PrimaryNavy,
                            )
                        }
                    }
                }

                // Search bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("Search your services or add a category") },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
                            unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
                            focusedContainerColor = BookAmigoBrandColors.White,
                            unfocusedContainerColor = BookAmigoBrandColors.White,
                        ),
                    )
                }

                // Configured Categories & Services
                item {
                    Text(
                        text = "Your Configured Services",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }

                if (configuredCategories.isEmpty()) {
                    item {
                        SectionCard(title = "No Matching Configured Services") {
                            Text(
                                text = if (q.isNotBlank()) "No configured services match \"$searchQuery\"." else "Use Add Supported Services below to enable categories you are approved to offer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                    }
                } else {
                    items(configuredCategories, key = { it.id }) { cat ->
                        val catDesc = categoryDescByName[cat.name.lowercase()]
                        val catServices = cat.services.filter { it.id in configuredServiceIds }
                        ServiceCategorySettingsCard(
                            category = cat,
                            description = catDesc,
                            services = catServices,
                            activeMap = activeMap,
                            ratesInrMap = ratesInrMap,
                            activeBookingsByService = activeBookingsByService,
                            validationErrors = validationErrors,
                            onToggleService = ::requestToggleService,
                            onRateChange = { sid, nextRate ->
                                val filtered = nextRate.filter { it.isDigit() }.take(6)
                                ratesInrMap = ratesInrMap + (sid to filtered)
                                validationErrors = validationErrors - "rate:$sid"
                                hasUnsavedChanges = true
                                statusBanner = null
                            },
                        )
                    }
                }

                // Add Additional Approved Categories/Services
                item {
                    OutlinedButton(
                        onClick = { showAddMore = !showAddMore },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy),
                    ) {
                        Icon(Icons.Default.AddCircleOutline, null, tint = BookAmigoBrandColors.PrimaryNavy, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (showAddMore) "Hide Additional Categories" else "Add Supported Categories & Services (${unconfiguredCategories.size})",
                            color = BookAmigoBrandColors.PrimaryNavy,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (showAddMore && unconfiguredCategories.isNotEmpty()) {
                    items(unconfiguredCategories, key = { "add-${it.id}" }) { cat ->
                        val catDesc = categoryDescByName[cat.name.lowercase()]
                        val addable = cat.services.filter { it.id !in configuredServiceIds }
                        SectionCard(title = cat.name) {
                            if (!catDesc.isNullOrBlank()) {
                                Text(catDesc, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.SecondaryText)
                            }
                            addable.groupBy { it.cluster?.takeIf(String::isNotBlank) ?: "Services" }.forEach { (clusterName, clusterAddable) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 4.dp),
                                ) {
                                    ServiceVisualThumbnail(
                                        drawable = serviceSubCategoryDrawable(clusterName, cat.name),
                                        contentDescription = clusterName,
                                        size = 28.dp,
                                        cornerRadius = 8.dp,
                                    )
                                    Text(
                                        text = clusterName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                }
                                clusterAddable.forEach { svc ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ServiceVisualThumbnail(
                                            drawable = serviceSubCategoryDrawable(svc.cluster ?: clusterName, cat.name, svc.name),
                                            contentDescription = svc.name,
                                            size = 40.dp,
                                            cornerRadius = 10.dp,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(svc.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = BookAmigoBrandColors.PrimaryText)
                                            Text("Fixed rate ₹${(svc.basePrice / 100).coerceAtLeast(1)}", style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
                                        }
                                        OutlinedButton(
                                            onClick = { requestToggleService(svc, true) },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        ) {
                                            Text("Add", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Service Radius Section
                item {
                    SectionCard(title = "Service Radius") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.EditLocationAlt, null, tint = BookAmigoBrandColors.SecondaryGold)
                            Text(
                                text = "Customers within this radius from your saved service location can book your active services.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            radiusPresets.forEach { km ->
                                val selected = radiusInput.trim().toIntOrNull() == km
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        radiusInput = km.toString()
                                        validationErrors = validationErrors - "radius"
                                        hasUnsavedChanges = true
                                        statusBanner = null
                                    },
                                    label = { Text("$km km") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                        selectedLabelColor = BookAmigoBrandColors.SecondaryGold,
                                    ),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = radiusInput,
                            onValueChange = { next ->
                                radiusInput = next.filter { it.isDigit() }.take(3)
                                validationErrors = validationErrors - "radius"
                                hasUnsavedChanges = true
                                statusBanner = null
                            },
                            label = { Text("Custom Radius ($minRadius–$maxRadius km)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = validationErrors.containsKey("radius"),
                            supportingText = validationErrors["radius"]?.let { err -> { Text(err) } },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
                                unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
                            ),
                        )
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }

            // Bottom Save Bar
            Surface(modifier = Modifier.fillMaxWidth(), color = BookAmigoBrandColors.White, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasUnsavedChanges) {
                        OutlinedButton(
                            onClick = { scope.launch { loadServices(initial = false) } },
                            enabled = !saving,
                            modifier = Modifier.weight(0.9f).height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Reset", color = BookAmigoBrandColors.PrimaryNavy, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Button(
                        onClick = {
                            if (validateBeforeConfirm()) {
                                showSaveConfirmation = true
                            }
                        },
                        enabled = !saving && configuredServiceIds.isNotEmpty(),
                        modifier = Modifier.weight(1.6f).height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoBrandColors.PrimaryNavy,
                            contentColor = BookAmigoBrandColors.White,
                        ),
                    ) {
                        if (saving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BookAmigoBrandColors.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Saving...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp), tint = BookAmigoBrandColors.SecondaryGold)
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasUnsavedChanges) "Save Service Settings" else "Saved & Synced", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = BookAmigoBrandColors.LightBackground,
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BookAmigoBrandColors.PrimaryNavy)
            Text(label, style = MaterialTheme.typography.labelSmall, color = BookAmigoBrandColors.SecondaryText)
        }
    }
}

@Composable
private fun ServiceCategorySettingsCard(
    category: CatalogCategoryWithServicesDto,
    description: String?,
    services: List<CatalogServiceDto>,
    activeMap: Map<String, Boolean>,
    ratesInrMap: Map<String, String>,
    activeBookingsByService: Map<String, Int>,
    validationErrors: Map<String, String>,
    onToggleService: (CatalogServiceDto, Boolean) -> Unit,
    onRateChange: (String, String) -> Unit,
) {
    val activeCount = services.count { activeMap[it.id] ?: true }
    SectionCard(title = category.name) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ServiceVisualThumbnail(
                drawable = serviceCategoryDrawable(category.name),
                contentDescription = category.name,
                size = 44.dp,
                cornerRadius = 11.dp,
                highlighted = activeCount > 0,
            )
            Text(
                text = description ?: "BookAmigo approved service category",
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = if (activeCount > 0) BookAmigoBrandColors.Success.copy(alpha = 0.12f) else BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.3f),
            ) {
                Text(
                    text = if (activeCount > 0) "$activeCount Active" else "Inactive",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (activeCount > 0) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryText,
                )
            }
        }

        val groupedServices = services.groupBy { it.cluster?.takeIf(String::isNotBlank) ?: "Services" }
        var svcCounter = 0
        groupedServices.forEach { (clusterName, clusterServices) ->
            if (groupedServices.size > 1 || clusterName != "Services") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    ServiceVisualThumbnail(
                        drawable = serviceSubCategoryDrawable(clusterName, category.name),
                        contentDescription = clusterName,
                        size = 28.dp,
                        cornerRadius = 8.dp,
                    )
                    Text(
                        text = clusterName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }
            clusterServices.forEach { svc ->
                val idx = svcCounter++
                if (idx > 0) HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.55f))
                val isActive = activeMap[svc.id] ?: true
                val rateValue = ratesInrMap[svc.id].orEmpty()
                val activeJobs = activeBookingsByService[svc.id] ?: 0
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ServiceVisualThumbnail(
                            drawable = serviceSubCategoryDrawable(svc.cluster ?: clusterName, category.name, svc.name),
                            contentDescription = svc.name,
                            size = 40.dp,
                            cornerRadius = 10.dp,
                            highlighted = isActive,
                        )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(svc.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = BookAmigoBrandColors.PrimaryText)
                        Text(
                            text = if (isActive) "Eligible for new Customer bookings" else "Paused — hidden from new Customer bookings",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryText,
                        )
                    }
                    Switch(
                        checked = isActive,
                        onCheckedChange = { checked -> onToggleService(svc, checked) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BookAmigoBrandColors.White,
                            checkedTrackColor = BookAmigoBrandColors.Success,
                        ),
                    )
                }
                if (activeJobs > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, null, tint = BookAmigoBrandColors.SecondaryGold, modifier = Modifier.size(15.dp))
                        Text(
                            text = "$activeJobs active booking(s) on this service (rate/status edits won't alter existing bookings)",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoBrandColors.SecondaryText,
                        )
                    }
                }
                OutlinedTextField(
                    value = rateValue,
                    onValueChange = { onRateChange(svc.id, it) },
                    label = { Text("Hourly Rate ₹ INR (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = validationErrors.containsKey("rate:${svc.id}"),
                    supportingText = validationErrors["rate:${svc.id}"]?.let { err -> { Text(err) } },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
                        unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
                    ),
                )
            }
        }
    }
}
}
