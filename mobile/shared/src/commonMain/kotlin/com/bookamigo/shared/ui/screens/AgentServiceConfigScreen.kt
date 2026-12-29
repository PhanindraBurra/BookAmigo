package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.auth.BookAmigoCategoryCatalog
import com.bookamigo.shared.model.AgentOnboardingStateDto
import com.bookamigo.shared.model.AgentServiceItemRequest
import com.bookamigo.shared.model.AgentServicesConfigResponse
import com.bookamigo.shared.model.CatalogCategoryWithServicesDto
import com.bookamigo.shared.model.SaveAgentServicesRequest
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.ServiceVisualThumbnail
import com.bookamigo.shared.ui.components.serviceCategoryDrawable
import com.bookamigo.shared.ui.components.serviceSubCategoryDrawable
import kotlinx.coroutines.launch

/**
 * Pure validation helper for Screen 07 service selections, INR rates, and radius.
 */
internal fun validateAgentServiceConfiguration(
    selectedServiceIds: Set<String>,
    perServiceRatesInr: Map<String, String>,
    defaultRateInrInput: String,
    radiusKmInput: String,
    minRadiusKm: Int,
    maxRadiusKm: Int,
): Map<String, String> {
    val errors = mutableMapOf<String, String>()
    if (selectedServiceIds.isEmpty()) {
        errors["services"] = "Select at least one service category and offering."
    }
    val defaultRate = defaultRateInrInput.trim().toIntOrNull()
    if (defaultRateInrInput.isNotBlank() && (defaultRate == null || defaultRate <= 0)) {
        errors["defaultRate"] = "Enter a valid positive hourly rate in ₹ INR, or leave blank."
    }
    val radius = radiusKmInput.trim().toIntOrNull()
    if (radiusKmInput.isBlank() || radius == null || radius < minRadiusKm || radius > maxRadiusKm) {
        errors["radius"] = "Enter a valid service radius between $minRadiusKm and $maxRadiusKm km."
    }
    for (serviceId in selectedServiceIds) {
        val explicitRaw = perServiceRatesInr[serviceId].orEmpty().trim()
        val effectiveRaw = explicitRaw.ifBlank { defaultRateInrInput.trim() }
        if (effectiveRaw.isNotEmpty()) {
            val parsed = effectiveRaw.toIntOrNull()
            if (parsed == null || parsed <= 0) {
                errors["rate:$serviceId"] = "Enter a valid positive ₹ rate, or leave blank."
            }
        }
    }
    return errors
}

/**
 * Screen 07: Service Categories, Offered Services & Service Configuration.
 *
 * Uses the authoritative 18 BookAmigo categories + live marketplace services from
 * `GET /agent/services`, restores Screen 03/DB selections, configures INR hourly rates
 * and km radius without requesting continuous background location, and persists atomically
 * via `PUT /agent/services`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentServiceConfigScreen(
    apiClient: BookAmigoApiClient,
    onboarding: AgentOnboardingStateDto?,
    onBack: () -> Unit,
    onServicesSaved: (AgentOnboardingStateDto?) -> Unit,
    onSessionExpired: () -> Unit,
    onLogout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var expandedCategoryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedSubClusterByCat by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    var configResponse by remember { mutableStateOf<AgentServicesConfigResponse?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedServiceIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var serviceRatesInr by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var serviceActiveMap by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var defaultRateInput by remember { mutableStateOf("") }
    var radiusInput by remember { mutableStateOf("10") }

    var validationErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var saveSuccess by remember { mutableStateOf<String?>(null) }

    suspend fun loadServices() {
        loading = true
        loadError = null
        when (val res = apiClient.getAgentServicesConfig()) {
            is ApiResult.Success -> {
                configResponse = res.data
                // Only pre-check services when this agent has explicitly saved Screen 07 configuration;
                // otherwise present every category and offering with unchecked boxes so the user selects intentionally.
                val hasSavedConfiguration = res.data.configuration.servicesConfigured || res.data.configuration.hourlyRateInr != null
                val selected = if (hasSavedConfiguration) res.data.selectedServices else emptyList()
                selectedServiceIds = selected.map { it.serviceId }.toSet()
                serviceRatesInr = selected.associate { it.serviceId to it.rateInr.toString() }
                serviceActiveMap = selected.associate { it.serviceId to it.isActive }
                val initialDefaultRate = res.data.configuration.hourlyRateInr
                defaultRateInput = initialDefaultRate?.toString().orEmpty()
                radiusInput = res.data.configuration.coverageRadiusKm.toString()
            }
            is ApiResult.Error -> {
                if (isSessionFailureCode(res.code)) {
                    onSessionExpired()
                    return
                }
                loadError = res.message
            }
        }
        loading = false
    }

    LaunchedEffect(apiClient) {
        loadServices()
    }

    val descriptionBySlug = remember {
        BookAmigoCategoryCatalog.defaultCategories.associate { it.slug.lowercase() to it.description }
    }

    val backendCategories: List<CatalogCategoryWithServicesDto> = remember(configResponse) {
        val remote = configResponse?.categories.orEmpty()
        val remoteBySlug = remote.associateBy { it.slug.lowercase() }
        // Preserve exact 18 category order & names from the authoritative client catalogue
        BookAmigoCategoryCatalog.defaultCategories.map { canon ->
            val live = remoteBySlug[canon.slug.lowercase()]
            CatalogCategoryWithServicesDto(
                id = live?.id ?: canon.id,
                name = canon.name,
                slug = canon.slug,
                icon = live?.icon ?: canon.iconKey,
                isActive = live?.isActive ?: false,
                services = live?.services.orEmpty(),
            )
        }
    }

    val filteredCategories = remember(backendCategories, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            backendCategories
        } else {
            backendCategories.filter { cat ->
                cat.name.lowercase().contains(q) ||
                    (descriptionBySlug[cat.slug.lowercase()]?.lowercase()?.contains(q) == true) ||
                    cat.services.any { it.name.lowercase().contains(q) }
            }
        }
    }

    val minRadius = configResponse?.configuration?.minRadiusKm ?: 1
    val maxRadius = configResponse?.configuration?.maxRadiusKm ?: 200
    val radiusOptions = configResponse?.configuration?.radiusOptionsKm ?: listOf(5, 10, 15, 25, 50)
    val isBookable = configResponse?.configuration?.isBookableByCustomers == true

    fun toggleCategorySelection(category: CatalogCategoryWithServicesDto) {
        if (!category.isActive || category.services.isEmpty()) return
        val categoryServiceIds = category.services.map { it.id }.toSet()
        val hasAnySelected = categoryServiceIds.any { it in selectedServiceIds }
        if (hasAnySelected) {
            selectedServiceIds = selectedServiceIds - categoryServiceIds
        } else {
            val primaryService = category.services.first()
            selectedServiceIds = selectedServiceIds + primaryService.id
            if (serviceRatesInr[primaryService.id].isNullOrBlank()) {
                val fallbackInr = defaultRateInput.trim().toIntOrNull()?.takeIf { it > 0 }
                    ?: (primaryService.basePrice / 100).takeIf { it > 0 }
                if (fallbackInr != null) {
                    serviceRatesInr = serviceRatesInr + (primaryService.id to fallbackInr.toString())
                }
            }
            if (primaryService.id !in serviceActiveMap) {
                serviceActiveMap = serviceActiveMap + (primaryService.id to true)
            }
        }
        validationErrors = validationErrors - "services"
        saveError = null
        saveSuccess = null
    }

    fun toggleSingleService(serviceId: String, basePricePaise: Int) {
        if (serviceId in selectedServiceIds) {
            selectedServiceIds = selectedServiceIds - serviceId
        } else {
            selectedServiceIds = selectedServiceIds + serviceId
            if (serviceRatesInr[serviceId].isNullOrBlank()) {
                val fallbackInr = defaultRateInput.trim().toIntOrNull()?.takeIf { it > 0 }
                    ?: (basePricePaise / 100).takeIf { it > 0 }
                if (fallbackInr != null) {
                    serviceRatesInr = serviceRatesInr + (serviceId to fallbackInr.toString())
                }
            }
            if (serviceId !in serviceActiveMap) {
                serviceActiveMap = serviceActiveMap + (serviceId to true)
            }
        }
        validationErrors = validationErrors - "services"
        saveError = null
        saveSuccess = null
    }

    fun submitConfiguration() {
        if (saving) return
        saveError = null
        saveSuccess = null

        val errors = validateAgentServiceConfiguration(
            selectedServiceIds = selectedServiceIds,
            perServiceRatesInr = serviceRatesInr,
            defaultRateInrInput = defaultRateInput,
            radiusKmInput = radiusInput,
            minRadiusKm = minRadius,
            maxRadiusKm = maxRadius,
        )
        validationErrors = errors
        if (errors.isNotEmpty()) return

        val defaultRate = defaultRateInput.trim().toIntOrNull()?.takeIf { it > 0 }
        val radiusKm = radiusInput.trim().toIntOrNull() ?: return
        val items = selectedServiceIds.map { sid ->
            val rate = (serviceRatesInr[sid].orEmpty().ifBlank { defaultRateInput }).trim().toIntOrNull()?.takeIf { it > 0 } ?: 0
            AgentServiceItemRequest(
                serviceId = sid,
                rateInr = rate,
                isActive = serviceActiveMap[sid] ?: true,
            )
        }

        scope.launch {
            saving = true
            val req = SaveAgentServicesRequest(
                coverageRadiusKm = radiusKm,
                hourlyRateInr = defaultRate,
                items = items,
            )
            when (val res = apiClient.saveAgentServicesConfig(req)) {
                is ApiResult.Success -> {
                    configResponse = res.data
                    saveSuccess = "Services and configuration saved."
                    saving = false
                    onServicesSaved(res.data.onboarding)
                }
                is ApiResult.Error -> {
                    saving = false
                    if (isSessionFailureCode(res.code)) {
                        onSessionExpired()
                    } else {
                        saveError = res.message
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AgentOnboardingTopHeader(
                activeStage = AgentOnboardingUiStage.SERVICES,
                onboarding = configResponse?.onboarding ?: onboarding,
                canNavigateBack = true,
                onBack = onBack,
                onLogout = onLogout,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Choose Your Services",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = "Select the services you are qualified and willing to provide.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }

            if (loading) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = BookAmigoBrandColors.PrimaryNavy)
                        Text("Loading authoritative service catalogue…", color = BookAmigoBrandColors.SecondaryText)
                    }
                }
            } else if (loadError != null && configResponse == null) {
                OnboardingErrorRetryBanner(
                    message = loadError!!,
                    onRetry = { scope.launch { loadServices() } },
                )
            } else {
                // Visibility & Selected Summary Banner
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Selected Offerings (${selectedServiceIds.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoBrandColors.PrimaryText,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (selectedServiceIds.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            selectedServiceIds = emptySet()
                                            saveError = null
                                            saveSuccess = null
                                        },
                                    ) {
                                        Text(
                                            text = "Clear all",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BookAmigoBrandColors.PrimaryNavy,
                                        )
                                    }
                                }
                                VerificationStatusBadge(
                                    label = if (isBookable) "Verified & Eligible" else "Customer Visibility: Pending Approval",
                                    isPositive = isBookable,
                                )
                            }
                        }
                        if (selectedServiceIds.isEmpty()) {
                            Text(
                                text = "No services selected yet. Choose one or more categories below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                backendCategories.forEach { cat ->
                                    val count = cat.services.count { it.id in selectedServiceIds }
                                    if (count > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.09f),
                                            border = BorderStroke(1.dp, BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.25f)),
                                        ) {
                                            Text(
                                                text = "${cat.name} ($count)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = BookAmigoBrandColors.PrimaryNavy,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Search filter
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search 18 BookAmigo categories or services…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = serviceFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )

                validationErrors["services"]?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                }

                // Authoritative 18 Categories List with Document-Based Sub-Categories
                filteredCategories.forEach { category ->
                    val catSelectedCount = category.services.count { it.id in selectedServiceIds }
                    val isCategorySelected = catSelectedCount > 0
                    val isCategoryExpanded = (category.id in expandedCategoryIds) || isCategorySelected || searchQuery.isNotBlank()
                    val description = descriptionBySlug[category.slug.lowercase()].orEmpty()
                    val subGroups = category.services.groupBy { svc ->
                        svc.cluster?.takeIf { it.isNotBlank() } ?: "General Services"
                    }
                    val activeSubFilter = selectedSubClusterByCat[category.id]
                    val displayedSubGroups = if (activeSubFilter != null && subGroups.containsKey(activeSubFilter)) {
                        subGroups.filterKeys { it == activeSubFilter }
                    } else {
                        subGroups
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isCategorySelected) BookAmigoBrandColors.GoldTintSurface else BookAmigoBrandColors.White,
                        border = BorderStroke(
                            width = if (isCategorySelected) 1.5.dp else 1.dp,
                            color = if (isCategorySelected) BookAmigoBrandColors.SecondaryGold else BookAmigoBrandColors.BorderSubtle,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = category.isActive && category.services.isNotEmpty()) {
                                        expandedCategoryIds = if (isCategoryExpanded && !isCategorySelected) {
                                            expandedCategoryIds - category.id
                                        } else {
                                            expandedCategoryIds + category.id
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = isCategorySelected,
                                    onCheckedChange = if (category.isActive && category.services.isNotEmpty()) {
                                        {
                                            toggleCategorySelection(category)
                                            expandedCategoryIds = expandedCategoryIds + category.id
                                        }
                                    } else null,
                                    enabled = category.isActive && category.services.isNotEmpty(),
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = BookAmigoBrandColors.SecondaryGold,
                                        checkmarkColor = BookAmigoBrandColors.PrimaryNavy,
                                        uncheckedColor = BookAmigoBrandColors.SecondaryText,
                                    ),
                                )
                                ServiceVisualThumbnail(
                                    drawable = serviceCategoryDrawable(category.slug.ifBlank { category.name }),
                                    contentDescription = category.name,
                                    size = 44.dp,
                                    cornerRadius = 11.dp,
                                    highlighted = isCategorySelected,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BookAmigoBrandColors.PrimaryText,
                                    )
                                    if (description.isNotBlank()) {
                                        Text(
                                            text = description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BookAmigoBrandColors.SecondaryText,
                                        )
                                    }
                                    if (subGroups.size > 1) {
                                        Text(
                                            text = "${subGroups.size} sub-categories · $catSelectedCount/${category.services.size} selected",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BookAmigoBrandColors.PrimaryNavy,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                if (!category.isActive) {
                                    VerificationStatusBadge(label = "Inactive", isPositive = false, isWarning = true)
                                } else if (category.services.isNotEmpty()) {
                                    Icon(
                                        imageVector = if (isCategoryExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.ExpandMore,
                                        contentDescription = if (isCategoryExpanded) "Collapse sub-categories" else "Expand sub-categories",
                                        tint = BookAmigoBrandColors.PrimaryNavy,
                                    )
                                }
                            }

                            if (isCategoryExpanded && category.services.isNotEmpty()) {
                                if (subGroups.size > 1) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Sub-categories",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = BookAmigoBrandColors.PrimaryNavy,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            FilterChip(
                                                selected = activeSubFilter == null,
                                                onClick = {
                                                    selectedSubClusterByCat = selectedSubClusterByCat + (category.id to null)
                                                },
                                                label = { Text("All (${subGroups.size})") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                                    selectedLabelColor = BookAmigoBrandColors.GoldenYellowHighlight,
                                                ),
                                            )
                                            subGroups.forEach { (clusterName, clusterSvcs) ->
                                                val clusterSelCount = clusterSvcs.count { it.id in selectedServiceIds }
                                                val selected = activeSubFilter == clusterName
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = {
                                                        selectedSubClusterByCat = selectedSubClusterByCat + (
                                                            category.id to if (selected) null else clusterName
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            if (clusterSelCount > 0) "$clusterName ($clusterSelCount/${clusterSvcs.size})"
                                                            else clusterName,
                                                        )
                                                    },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                                                        selectedLabelColor = BookAmigoBrandColors.GoldenYellowHighlight,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }

                                displayedSubGroups.forEach { (clusterName, clusterSvcs) ->
                                    val allClusterSelected = clusterSvcs.all { it.id in selectedServiceIds }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            ServiceVisualThumbnail(
                                                drawable = serviceSubCategoryDrawable(clusterName, category.slug.ifBlank { category.name }),
                                                contentDescription = clusterName,
                                                size = 30.dp,
                                                cornerRadius = 8.dp,
                                            )
                                            Text(
                                                text = clusterName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = BookAmigoBrandColors.PrimaryNavy,
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                val ids = clusterSvcs.map { it.id }.toSet()
                                                if (allClusterSelected) {
                                                    selectedServiceIds = selectedServiceIds - ids
                                                } else {
                                                    selectedServiceIds = selectedServiceIds + ids
                                                    clusterSvcs.forEach { s ->
                                                        if (!serviceRatesInr.containsKey(s.id)) {
                                                            val defRate = (s.basePrice / 100).takeIf { it > 0 }?.toString()
                                                                ?: defaultRateInput.ifBlank { "149" }
                                                            serviceRatesInr = serviceRatesInr + (s.id to defRate)
                                                        }
                                                    }
                                                }
                                                validationErrors = validationErrors - "services"
                                            },
                                        ) {
                                            Text(
                                                text = if (allClusterSelected) "Clear" else "Select all (${clusterSvcs.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = BookAmigoBrandColors.PrimaryNavy,
                                            )
                                        }
                                    }

                                    clusterSvcs.forEach { service ->
                                        val serviceSelected = service.id in selectedServiceIds
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (serviceSelected) BookAmigoBrandColors.LightBackground else BookAmigoBrandColors.White,
                                            border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { toggleSingleService(service.id, service.basePrice) },
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        Checkbox(
                                                            checked = serviceSelected,
                                                            onCheckedChange = { toggleSingleService(service.id, service.basePrice) },
                                                            colors = CheckboxDefaults.colors(
                                                                checkedColor = BookAmigoBrandColors.SecondaryGold,
                                                                checkmarkColor = BookAmigoBrandColors.PrimaryNavy,
                                                                uncheckedColor = BookAmigoBrandColors.SecondaryText,
                                                            ),
                                                        )
                                                        ServiceVisualThumbnail(
                                                            drawable = serviceSubCategoryDrawable(service.cluster ?: clusterName, category.slug.ifBlank { category.name }, service.name),
                                                            contentDescription = service.name,
                                                            size = 38.dp,
                                                            cornerRadius = 10.dp,
                                                            highlighted = serviceSelected,
                                                        )
                                                        Text(
                                                            text = service.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = BookAmigoBrandColors.PrimaryText,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    }
                                                }
                                                if (serviceSelected) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    ) {
                                                        OutlinedTextField(
                                                            value = serviceRatesInr[service.id].orEmpty(),
                                                            onValueChange = { raw ->
                                                                val clean = raw.filter { it.isDigit() }.take(6)
                                                                serviceRatesInr = serviceRatesInr + (service.id to clean)
                                                                validationErrors = validationErrors - "rate:${service.id}"
                                                            },
                                                            label = { Text("Service Rate ₹ (Optional)") },
                                                            placeholder = { Text(if (service.basePrice > 0) "Std ₹${service.basePrice / 100}" else "Optional") },
                                                            prefix = { Text("₹ ") },
                                                            singleLine = true,
                                                            isError = validationErrors.containsKey("rate:${service.id}"),
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            colors = serviceFieldColors(),
                                                            shape = RoundedCornerShape(10.dp),
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text(
                                                                text = if (serviceActiveMap[service.id] != false) "Active" else "Paused",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = BookAmigoBrandColors.SecondaryText,
                                                            )
                                                            Switch(
                                                                checked = serviceActiveMap[service.id] ?: true,
                                                                onCheckedChange = { checked ->
                                                                    serviceActiveMap = serviceActiveMap + (service.id to checked)
                                                                },
                                                                colors = SwitchDefaults.colors(
                                                                    checkedThumbColor = BookAmigoBrandColors.White,
                                                                    checkedTrackColor = BookAmigoBrandColors.PrimaryNavy,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                    validationErrors["rate:${service.id}"]?.let { err ->
                                                        Text(err, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Default Hourly Rate & Service Radius Configuration Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BookAmigoBrandColors.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Rate & Service Radius",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryText,
                        )
                        OutlinedTextField(
                            value = defaultRateInput,
                            onValueChange = { raw ->
                                defaultRateInput = raw.filter { it.isDigit() }.take(6)
                                validationErrors = validationErrors - "defaultRate"
                            },
                            label = { Text("Standard Hourly Rate ₹ INR (Optional)") },
                            prefix = { Text("₹ ") },
                            placeholder = { Text("Optional — uses service rate if blank") },
                            singleLine = true,
                            isError = validationErrors.containsKey("defaultRate"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = serviceFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        validationErrors["defaultRate"]?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                        }

                        Text(
                            text = "Service Area Radius (km)",
                            style = MaterialTheme.typography.labelLarge,
                            color = BookAmigoBrandColors.PrimaryText,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            radiusOptions.forEach { km ->
                                val selected = radiusInput.trim() == km.toString()
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        radiusInput = km.toString()
                                        validationErrors = validationErrors - "radius"
                                    },
                                    label = { Text("$km km") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BookAmigoBrandColors.SecondaryGold,
                                        selectedLabelColor = BookAmigoBrandColors.PrimaryNavy,
                                    ),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = radiusInput,
                            onValueChange = { raw ->
                                radiusInput = raw.filter { it.isDigit() }.take(3)
                                validationErrors = validationErrors - "radius"
                            },
                            label = { Text("Custom Radius ($minRadius–$maxRadius km)") },
                            suffix = { Text("km") },
                            singleLine = true,
                            isError = validationErrors.containsKey("radius"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = serviceFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        validationErrors["radius"]?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = BookAmigoBrandColors.Error)
                        }
                    }
                }

                saveError?.let { err -> OnboardingErrorRetryBanner(message = err) }
                saveSuccess?.let { msg -> OnboardingSuccessBanner(message = msg) }

                Button(
                    onClick = ::submitConfiguration,
                    enabled = !saving,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoBrandColors.SecondaryGold,
                        contentColor = BookAmigoBrandColors.PrimaryNavy,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = BookAmigoBrandColors.PrimaryNavy,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Saving Services…", fontWeight = FontWeight.Bold)
                    } else {
                        Text(
                            text = "Save & Continue",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun serviceFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = BookAmigoBrandColors.PrimaryText,
    unfocusedTextColor = BookAmigoBrandColors.PrimaryText,
    focusedBorderColor = BookAmigoBrandColors.PrimaryNavy,
    unfocusedBorderColor = BookAmigoBrandColors.BorderSubtle,
    errorBorderColor = BookAmigoBrandColors.Error,
    focusedContainerColor = BookAmigoBrandColors.White,
    unfocusedContainerColor = BookAmigoBrandColors.White,
)
