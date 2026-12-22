package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.BestAgentCandidateDto
import com.bookamigo.shared.model.BestAgentServiceDto
import com.bookamigo.shared.model.ChooseBestAgentsResponse
import com.bookamigo.shared.model.ServiceDto
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.platform.decodeImageBitmap
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.BookAmigoErrorBanner
import com.bookamigo.shared.ui.components.BookAmigoPrimaryButton
import com.bookamigo.shared.ui.components.BookAmigoSkeletonCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerChooseBestAgentScreen(
    categoryId: String,
    categoryName: String,
    apiClient: BookAmigoApiClient,
    onBack: () -> Unit,
    onBookAgentService: (service: ServiceDto, agentId: String) -> Unit,
    onOrderNowFallback: (service: ServiceDto) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var services by remember(categoryId) { mutableStateOf<List<ServiceDto>>(emptyList()) }
    var selectedServiceId by remember(categoryId) { mutableStateOf<String?>(null) }
    var response by remember(categoryId) { mutableStateOf<ChooseBestAgentsResponse?>(null) }
    var loading by remember(categoryId) { mutableStateOf(true) }
    var errorMsg by remember(categoryId) { mutableStateOf<String?>(null) }
    var inspectedAgent by remember { mutableStateOf<BestAgentCandidateDto?>(null) }

    suspend fun refreshData(svcId: String? = selectedServiceId) {
        loading = true
        errorMsg = null
        if (services.isEmpty()) {
            when (val svcRes = apiClient.getServices(categoryId)) {
                is ApiResult.Success -> services = svcRes.data.services
                is ApiResult.Error -> Unit
            }
        }
        when (val res = apiClient.chooseBestAgents(categoryId = categoryId, serviceId = svcId)) {
            is ApiResult.Success -> response = res.data
            is ApiResult.Error -> errorMsg = res.message
        }
        loading = false
    }

    LaunchedEffect(categoryId, selectedServiceId) {
        refreshData(selectedServiceId)
    }

    fun resolveServiceDto(bestSvc: BestAgentServiceDto?): ServiceDto? {
        if (bestSvc != null) {
            return services.firstOrNull { it.id == bestSvc.serviceId } ?: ServiceDto(
                id = bestSvc.serviceId,
                name = bestSvc.serviceName,
                basePrice = bestSvc.pricePaise,
                categoryId = bestSvc.categoryId ?: categoryId,
            )
        }
        return selectedServiceId?.let { sid -> services.firstOrNull { it.id == sid } } ?: services.firstOrNull()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BookAmigoColors.NightNavyPrimary)
                }
                Column {
                    Text(
                        text = "Choose Best Agent",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                    Text(
                        text = "$categoryName • Online & ranked by rating",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                }
            }
            IconButton(onClick = { scope.launch { refreshData() } }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = BookAmigoColors.NightNavyPrimary)
            }
        }

        if (services.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "all_services") {
                    FilterChip(
                        selected = selectedServiceId == null,
                        onClick = { selectedServiceId = null },
                        label = { Text("All Services") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BookAmigoColors.NightNavyPrimary,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
                items(services, key = { it.id }) { svc ->
                    FilterChip(
                        selected = selectedServiceId == svc.id,
                        onClick = { selectedServiceId = svc.id },
                        label = { Text(svc.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BookAmigoColors.NightNavyPrimary,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading && response == null) {
                item { BookAmigoSkeletonCard() }
                item { BookAmigoSkeletonCard() }
            } else if (!errorMsg.isNullOrBlank()) {
                item { BookAmigoErrorBanner(errorMsg!!) }
                item {
                    BookAmigoPrimaryButton(
                        text = "Retry",
                        onClick = { scope.launch { refreshData() } },
                    )
                }
            } else {
                val agents = response?.agents.orEmpty()
                if (agents.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = BookAmigoBrandColors.White,
                            border = BorderStroke(1.dp, BookAmigoColors.GoldenYellowAccent),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = response?.noOnlineAgentsMessage ?: "No agents are online right now.",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoColors.NightNavyPrimary,
                                )
                                Text(
                                    text = response?.fallbackHint
                                        ?: "You can still place your order. Your booking will be assigned to an eligible Agent when one becomes available.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BookAmigoColors.NightNavySecondary,
                                )
                                val fallbackSvc = resolveServiceDto(null)
                                if (fallbackSvc != null) {
                                    Spacer(Modifier.height(4.dp))
                                    BookAmigoPrimaryButton(
                                        text = "Order Now",
                                        onClick = { onOrderNowFallback(fallbackSvc) },
                                    )
                                } else {
                                    Text(
                                        text = "Select a specific service above to place a queued booking right away.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BookAmigoColors.NightNavySecondary,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(agents, key = { it.id }) { candidate ->
                        BestAgentCard(
                            agent = candidate,
                            apiClient = apiClient,
                            onViewProfile = { inspectedAgent = candidate },
                            onSelectAgent = {
                                val preferredSvc = candidate.services.firstOrNull {
                                    selectedServiceId == null || it.serviceId == selectedServiceId
                                } ?: candidate.services.firstOrNull()
                                val dto = resolveServiceDto(preferredSvc)
                                if (dto != null) {
                                    onBookAgentService(dto, candidate.id)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    inspectedAgent?.let { agent ->
        AlertDialog(
            onDismissRequest = { inspectedAgent = null },
            containerColor = BookAmigoBrandColors.White,
            title = {
                Text(
                    text = agent.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.NightNavyPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (agent.averageRating != null) {
                            "${agent.averageRating} ★ (${agent.reviewCount} verified reviews)"
                        } else {
                            "New Partner (0 verified reviews)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                    Text(
                        text = buildString {
                            append(agent.workTypeLabel)
                            agent.experienceYears?.let { append(" • $it yrs exp") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                    if (agent.languages.isNotEmpty()) {
                        Text(
                            text = "Languages: ${agent.languages.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoColors.NightNavySecondary,
                        )
                    }
                    if (!agent.bio.isNullOrBlank()) {
                        Text(
                            text = agent.bio.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                    HorizontalDivider()
                    Text("Offered Services", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    agent.services.forEach { svc ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(svc.serviceName, style = MaterialTheme.typography.bodySmall)
                            Text("₹${svc.pricePaise / 100}/hr", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val preferredSvc = agent.services.firstOrNull {
                            selectedServiceId == null || it.serviceId == selectedServiceId
                        } ?: agent.services.firstOrNull()
                        val dto = resolveServiceDto(preferredSvc)
                        inspectedAgent = null
                        if (dto != null) onBookAgentService(dto, agent.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoColors.NightNavyPrimary,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Select & Book")
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedAgent = null }) {
                    Text("Close", color = BookAmigoColors.NightNavyPrimary)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BestAgentCard(
    agent: BestAgentCandidateDto,
    apiClient: BookAmigoApiClient,
    onViewProfile: () -> Unit,
    onSelectAgent: () -> Unit,
) {
    var avatarBitmap by remember(agent.profilePhotoUrl) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(agent.profilePhotoUrl) {
        val url = agent.profilePhotoUrl
        if (!url.isNullOrBlank()) {
            avatarBitmap = apiClient.fetchMediaBytes(url)?.let { decodeImageBitmap(it) }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.dp, BookAmigoColors.WarmBeigeSurface),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.size(54.dp).clip(CircleShape).background(BookAmigoColors.WarmBeigeSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = avatarBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = agent.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Default.Person, contentDescription = null, tint = BookAmigoColors.NightNavyPrimary)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = agent.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFE6F6EC),
                        ) {
                            Text(
                                text = "Online",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF137333),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Star, null, tint = BookAmigoColors.GoldenYellowAccent, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (agent.averageRating != null) {
                                "${agent.averageRating} (${agent.reviewCount} reviews)"
                            } else {
                                "New Partner"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                }
                agent.startingPricePaise?.let { p ->
                    Text(
                        text = "From ₹${p / 100}/hr",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                }
            }

            Text(
                text = buildString {
                    agent.experienceYears?.let { append("$it yrs exp") }
                    if (agent.languages.isNotEmpty()) {
                        if (isNotEmpty()) append(" • ")
                        append(agent.languages.joinToString(", "))
                    }
                    agent.distanceKm?.let { d ->
                        if (isNotEmpty()) append(" • ")
                        append("$d km away")
                    }
                }.ifBlank { agent.workTypeLabel },
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoColors.NightNavySecondary,
            )

            if (agent.services.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    agent.services.take(3).forEach { s ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BookAmigoColors.WarmBeigeSurface,
                        ) {
                            Text(
                                text = "${s.serviceName} • ₹${s.pricePaise / 100}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoColors.NightNavyPrimary,
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onViewProfile,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BookAmigoColors.NightNavyPrimary),
                ) {
                    Text("View Profile", color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onSelectAgent,
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoColors.NightNavyPrimary,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Select & Book", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
