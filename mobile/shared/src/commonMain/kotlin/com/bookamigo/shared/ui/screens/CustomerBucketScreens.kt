package com.bookamigo.shared.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.model.AddressDto
import com.bookamigo.shared.model.AuthUser
import com.bookamigo.shared.model.AvailableSlotDto
import com.bookamigo.shared.model.BucketItemDto
import com.bookamigo.shared.model.BucketStateDto
import com.bookamigo.shared.model.ProviderDto
import com.bookamigo.shared.model.ServiceCatalogPolicies
import com.bookamigo.shared.model.ServiceDto
import com.bookamigo.shared.model.ServiceScopePolicy
import com.bookamigo.shared.network.ApiResult
import com.bookamigo.shared.network.BookAmigoApiClient
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.theme.BookAmigoColors
import com.bookamigo.shared.ui.components.BookAmigoCard
import com.bookamigo.shared.ui.components.BookAmigoEmptyState
import com.bookamigo.shared.ui.components.BookAmigoErrorBanner
import com.bookamigo.shared.ui.components.BookAmigoPrimaryButton
import com.bookamigo.shared.ui.components.BookAmigoQuantityStepper
import com.bookamigo.shared.ui.components.BookAmigoSecondaryButton
import com.bookamigo.shared.ui.components.BookAmigoSectionHeader
import com.bookamigo.shared.ui.components.BookAmigoSkeletonCard
import com.bookamigo.shared.ui.components.BookAmigoTextField
import com.bookamigo.shared.ui.components.ServiceVisualThumbnail
import com.bookamigo.shared.ui.components.TermsConsentDialog
import com.bookamigo.shared.ui.components.serviceSubCategoryDrawable
import com.bookamigo.shared.util.formatIstDateTime
import com.bookamigo.shared.util.formatIstTime
import kotlinx.coroutines.launch

@Composable
fun ServiceScopeBulletsSection(
    policy: ServiceScopePolicy,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        policy.estimatedTime?.let { eta ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF3F6FB),
                border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
            ) {
                Text(
                    text = "Estimated duration: $eta",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = BookAmigoColors.NightNavyPrimary,
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF1F9F4),
            border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "What's Included",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF14532D),
                )
                policy.whatsIncluded.forEach { bullet ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(15.dp).padding(top = 1.dp),
                        )
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF14532D),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFFFF5F5),
            border = BorderStroke(1.dp, Color(0xFFFECACA)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "What's Not Included",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF7F1D1D),
                )
                policy.whatsNotIncluded.forEach { bullet ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(15.dp).padding(top = 1.dp),
                        )
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7F1D1D),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VariantOptionItemCard(
    opt: ExpandableVariantOption,
    groupTitle: String,
    categorySlug: String,
    isSelected: Boolean,
    browseState: CustomerBrowseStateHolder,
    addingServiceId: String?,
    onSelectOption: (String) -> Unit,
    onAddOptionToBucket: (ExpandableVariantOption, Int) -> Unit,
    onConsultOption: (ServiceDto) -> Unit,
) {
    val isPendingPrice = opt.service.isPricePending || opt.service.basePrice <= 0
    val qty = browseState.quantityFor(opt.service.id, 1)
    val lineTotalPaise = if (isPendingPrice) 0 else computeBucketLineSubtotalPaise(opt.service.basePrice, qty)
    val isAdding = addingServiceId == opt.service.id
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) Color(0xFFFFFBEB) else Color(0xFFFAFAFC),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.BorderSubtle,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectOption(opt.subcategoryKey) },
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ServiceVisualThumbnail(
                    drawable = serviceSubCategoryDrawable(groupTitle, categorySlug, opt.service.id),
                    contentDescription = opt.displayTitle,
                    size = 56.dp,
                    cornerRadius = 12.dp,
                    highlighted = isSelected,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = opt.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                    Text(
                        text = opt.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoColors.NightNavySecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isPendingPrice) {
                            "Consultation Quote (pending inspection)"
                        } else {
                            "₹${opt.service.basePrice / 100} per unit · Total ₹${lineTotalPaise / 100}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                }
            }
            if (isPendingPrice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFF8E6),
                        border = BorderStroke(1.dp, BookAmigoColors.GoldenYellowAccent),
                        modifier = Modifier.clickable {
                            onSelectOption(opt.subcategoryKey)
                            onConsultOption(opt.service)
                        },
                    ) {
                        Text(
                            text = "Consultation Details",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BookAmigoQuantityStepper(
                        value = qty,
                        minValue = 1,
                        maxValue = 20,
                        compact = true,
                        onDecrement = {
                            onSelectOption(opt.subcategoryKey)
                            if (qty > 1) browseState.setQuantity(opt.service.id, qty - 1)
                        },
                        onIncrement = {
                            onSelectOption(opt.subcategoryKey)
                            if (qty < 20) browseState.setQuantity(opt.service.id, qty + 1)
                        },
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BookAmigoColors.NightNavyPrimary,
                        modifier = Modifier.clickable(enabled = !isAdding) {
                            onSelectOption(opt.subcategoryKey)
                            onAddOptionToBucket(opt, qty)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (isAdding) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = BookAmigoColors.GoldenYellowAccent,
                                )
                            }
                            Text(
                                text = if (isAdding) "Adding…" else "Add to Bucket · ₹${lineTotalPaise / 100}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = BookAmigoColors.GoldenYellowAccent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpandableServiceVariantGroupCard(
    groupKey: String,
    title: String,
    description: String,
    startingPriceRupees: Int?,
    headerServiceId: String,
    categorySlug: String,
    options: List<ExpandableVariantOption>,
    policy: ServiceScopePolicy,
    expanded: Boolean,
    selectedOptionKey: String,
    browseState: CustomerBrowseStateHolder,
    addingServiceId: String?,
    onToggleExpand: () -> Unit,
    onSelectOption: (String) -> Unit,
    onAddOptionToBucket: (ExpandableVariantOption, Int) -> Unit,
    onConsultOption: (ServiceDto) -> Unit = {},
) {
    val activeOption = options.firstOrNull { it.subcategoryKey == selectedOptionKey } ?: options.firstOrNull()
    val directOptions = options.filter { it.nestedSubGroupTitle == null }
    val nestedGroups = options.filter { it.nestedSubGroupTitle != null }.groupBy { it.nestedSubGroupTitle!! }
    BookAmigoCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ServiceVisualThumbnail(
                    drawable = serviceSubCategoryDrawable(title, categorySlug, headerServiceId),
                    contentDescription = title,
                    size = 76.dp,
                    cornerRadius = 14.dp,
                    highlighted = expanded,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoColors.NightNavySecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (startingPriceRupees != null && startingPriceRupees > 0) {
                                "Starting at ₹$startingPriceRupees"
                            } else {
                                "Consultation Quote"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (expanded) BookAmigoColors.NightNavyPrimary else Color(0xFFFFF8E6),
                            border = BorderStroke(
                                1.25.dp,
                                if (expanded) BookAmigoColors.NightNavyPrimary else BookAmigoColors.GoldenYellowAccent,
                            ),
                            modifier = Modifier.clickable(onClick = onToggleExpand),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (expanded) "Hide" else "+ Add",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (expanded) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavyPrimary,
                                )
                                Icon(
                                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = if (expanded) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavyPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.6f))
                    Text(
                        text = "Select type & quantity",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                    directOptions.forEach { opt ->
                        VariantOptionItemCard(
                            opt = opt,
                            groupTitle = title,
                            categorySlug = categorySlug,
                            isSelected = activeOption?.subcategoryKey == opt.subcategoryKey,
                            browseState = browseState,
                            addingServiceId = addingServiceId,
                            onSelectOption = onSelectOption,
                            onAddOptionToBucket = onAddOptionToBucket,
                            onConsultOption = onConsultOption,
                        )
                    }
                    nestedGroups.forEach { (nestedTitle, nestedOptions) ->
                        val nestedStateKey = "$groupKey::$nestedTitle"
                        val hasSelectedChild = nestedOptions.any { it.subcategoryKey == activeOption?.subcategoryKey }
                        val nestedExpanded = browseState.expandedNestedSubGroups[nestedStateKey] ?: hasSelectedChild
                        val nestedMinRupees = nestedOptions
                            .filter { !it.service.isPricePending && it.service.basePrice > 0 }
                            .minOfOrNull { it.service.basePrice }
                            ?.div(100)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (nestedExpanded || hasSelectedChild) Color(0xFFF5F8FF) else Color(0xFFFAFAFC),
                            border = BorderStroke(
                                width = if (nestedExpanded || hasSelectedChild) 1.5.dp else 1.dp,
                                color = if (nestedExpanded || hasSelectedChild) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.BorderSubtle,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            browseState.expandedNestedSubGroups[nestedStateKey] = !nestedExpanded
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = nestedTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BookAmigoColors.NightNavyPrimary,
                                        )
                                        Text(
                                            text = if (nestedMinRupees != null && nestedMinRupees > 0) {
                                                "Tap to choose Installation or Replacement · From ₹$nestedMinRupees"
                                            } else {
                                                "Tap to view options"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BookAmigoColors.NightNavySecondary,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (nestedExpanded) BookAmigoColors.NightNavyPrimary else Color(0xFFFFF8E6),
                                        border = BorderStroke(
                                            1.dp,
                                            if (nestedExpanded) BookAmigoColors.NightNavyPrimary else BookAmigoColors.GoldenYellowAccent,
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = if (nestedExpanded) "Hide" else "View",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (nestedExpanded) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavyPrimary,
                                            )
                                            Icon(
                                                imageVector = if (nestedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                tint = if (nestedExpanded) BookAmigoColors.GoldenYellowAccent else BookAmigoColors.NightNavyPrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                                AnimatedVisibility(visible = nestedExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        nestedOptions.forEach { opt ->
                                            VariantOptionItemCard(
                                                opt = opt,
                                                groupTitle = title,
                                                categorySlug = categorySlug,
                                                isSelected = activeOption?.subcategoryKey == opt.subcategoryKey,
                                                browseState = browseState,
                                                addingServiceId = addingServiceId,
                                                onSelectOption = onSelectOption,
                                                onAddOptionToBucket = onAddOptionToBucket,
                                                onConsultOption = onConsultOption,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ServiceScopeBulletsSection(policy = policy)
                }
            }
        }
    }
}

@Composable
fun BucketItemAddedDialog(
    serviceLabel: String,
    onContinueExploring: () -> Unit,
    onVisitBucket: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onContinueExploring,
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Surface(
                shape = CircleShape,
                color = Color(0xFFE7F6EC),
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Added",
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        },
        title = {
            Text(
                text = "Item added to your bucket!",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = BookAmigoColors.NightNavyPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = serviceLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = BookAmigoColors.NightNavyPrimary,
                )
                Text(
                    text = "You can continue booking more services or visit your bucket to review your selected services and choose your address.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BookAmigoColors.NightNavySecondary,
                )
            }
        },
        confirmButton = {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BookAmigoColors.NightNavyPrimary,
                modifier = Modifier.clickable(onClick = onVisitBucket),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = null,
                        tint = BookAmigoColors.GoldenYellowAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Visit Bucket",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.GoldenYellowAccent,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onContinueExploring) {
                Text(
                    text = "Continue Exploring",
                    fontWeight = FontWeight.SemiBold,
                    color = BookAmigoColors.NightNavyPrimary,
                )
            }
        },
    )
}

@Composable
fun FloatingBucketButton(
    bucket: BucketStateDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = BookAmigoColors.NightNavyPrimary,
        border = BorderStroke(1.5.dp, BookAmigoColors.GoldenYellowAccent),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                Icon(
                    imageVector = Icons.Default.ShoppingBag,
                    contentDescription = "Bucket",
                    tint = BookAmigoColors.GoldenYellowAccent,
                    modifier = Modifier.size(22.dp),
                )
                Surface(
                    shape = CircleShape,
                    color = BookAmigoColors.GoldenYellowAccent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = bucket.totalQuantity.coerceAtMost(99).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                }
            }
            Column {
                Text(
                    text = "View Bucket (${bucket.totalQuantity})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "₹${bucket.serviceSubtotalPaise / 100}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.GoldenYellowAccent,
                )
            }
        }
    }
}

@Composable
fun CustomerBucketScreen(
    bucket: BucketStateDto,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onUpdateQuantity: (itemId: String, nextQty: Int) -> Unit,
    onRemoveItem: (itemId: String) -> Unit,
    onClearBucket: () -> Unit,
    onProceedToAddressCheckout: () -> Unit,
    onExploreServices: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = BookAmigoColors.NightNavyPrimary)
                    }
                    Column {
                        Text(
                            text = "Your Service Bucket",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        Text(
                            text = if (bucket.itemCount > 0) "${bucket.totalQuantity} item(s) ready to book" else "Add services as you browse",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoColors.NightNavySecondary,
                        )
                    }
                }
                if (bucket.itemCount > 0) {
                    TextButton(onClick = onClearBucket) {
                        Text("Clear all", color = BookAmigoBrandColors.Error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        error?.let { err ->
            item { BookAmigoErrorBanner(err) }
        }
        if (loading && bucket.items.isEmpty()) {
            item { BookAmigoSkeletonCard() }
        } else if (bucket.items.isEmpty()) {
            item {
                BookAmigoCard {
                    BookAmigoEmptyState(
                        "Your bucket is empty",
                        "Explore Electricians, Plumbers, or House Cleaning and tap + Add / Add to Bucket on any service.",
                    )
                    BookAmigoPrimaryButton(
                        text = "Explore Services",
                        onClick = onExploreServices,
                    )
                }
            }
        } else {
            items(bucket.items, key = { it.id }) { item ->
                CustomerBucketItemRowCard(
                    item = item,
                    onUpdateQuantity = { next -> onUpdateQuantity(item.id, next) },
                    onRemove = { onRemoveItem(item.id) },
                )
            }
            item {
                BookAmigoCard {
                    BookAmigoSectionHeader("Price Breakdown", "Authoritative backend pricing")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Services Subtotal", color = BookAmigoColors.NightNavySecondary)
                        Text("₹${bucket.serviceSubtotalPaise / 100}", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Platform Fee (15%)", color = BookAmigoColors.NightNavySecondary)
                        Text("₹${bucket.platformFeePaise / 100}", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                    }
                    HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.6f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Total Payable", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                        Text(
                            text = "₹${bucket.totalPayablePaise / 100}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                    Text(
                        text = "15% platform fee applies to service charges only (excludes spare parts or additional materials).",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                    BookAmigoPrimaryButton(
                        text = "Choose Address & Schedule · ₹${bucket.totalPayablePaise / 100}",
                        onClick = onProceedToAddressCheckout,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerBucketItemRowCard(
    item: BucketItemDto,
    onUpdateQuantity: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    BookAmigoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            ServiceVisualThumbnail(
                drawable = serviceSubCategoryDrawable(item.cluster, item.categorySlug, item.serviceId),
                contentDescription = item.serviceName,
                size = 64.dp,
                cornerRadius = 12.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.subcategoryLabel?.takeIf { it.isNotBlank() } ?: item.serviceName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        if (!item.subcategoryLabel.isNullOrBlank() && item.subcategoryLabel != item.serviceName) {
                            Text(
                                text = item.serviceName,
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoColors.NightNavySecondary,
                            )
                        }
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove item",
                            tint = BookAmigoBrandColors.Error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                item.spec.summaryNote?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (item.spec.houseSizeBhk != null) {
                            "${item.spec.houseSizeBhk} BHK package"
                        } else {
                            "₹${item.unitPricePaise / 100} each"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (item.spec.houseSizeBhk == null) {
                            BookAmigoQuantityStepper(
                                value = item.quantity,
                                minValue = 1,
                                maxValue = 20,
                                compact = true,
                                onDecrement = {
                                    if (item.quantity > 1) onUpdateQuantity(item.quantity - 1)
                                },
                                onIncrement = {
                                    if (item.quantity < 20) onUpdateQuantity(item.quantity + 1)
                                },
                            )
                        }
                        Text(
                            text = "₹${item.lineSubtotalPaise / 100}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerBucketCheckoutScreen(
    bucket: BucketStateDto,
    apiClient: BookAmigoApiClient,
    currentUser: AuthUser?,
    onBack: () -> Unit,
    onCheckoutSuccess: (primaryBookingId: String, totalBooked: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val razorpayAdapter = remember { com.bookamigo.shared.platform.createRazorpayCheckoutAdapter() }
    var addresses by remember { mutableStateOf<List<AddressDto>>(emptyList()) }
    var selectedAddressId by remember { mutableStateOf<String?>(null) }
    var loadingAddresses by remember { mutableStateOf(true) }
    var showAddAddressForm by remember { mutableStateOf(false) }

    val primaryService = bucket.items.firstOrNull()
    val dateOptions = remember { com.bookamigo.shared.platform.upcomingIstDates(4) }
    var selectedDate by remember { mutableStateOf(dateOptions.firstOrNull()?.second ?: "") }
    var slots by remember { mutableStateOf<List<AvailableSlotDto>>(emptyList()) }
    var slotsLoaded by remember { mutableStateOf(false) }
    var slotsError by remember { mutableStateOf<String?>(null) }
    var selectedSlotIso by remember { mutableStateOf("") }
    var providers by remember { mutableStateOf<List<ProviderDto>>(emptyList()) }
    var selectedAgentId by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }
    var termsAccepted by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    if (showTermsDialog) {
        TermsConsentDialog(requireAcceptance = false, onDismiss = { showTermsDialog = false })
    }

    fun refreshAddresses() {
        scope.launch {
            loadingAddresses = true
            when (val res = apiClient.getAddresses()) {
                is ApiResult.Success -> {
                    addresses = res.data.addresses
                    selectedAddressId = addresses.firstOrNull { it.isDefault }?.id ?: addresses.firstOrNull()?.id
                    if (addresses.isEmpty()) showAddAddressForm = true
                }
                is ApiResult.Error -> error = res.message
            }
            loadingAddresses = false
        }
    }

    LaunchedEffect(Unit) { refreshAddresses() }

    LaunchedEffect(primaryService?.serviceId) {
        val sid = primaryService?.serviceId ?: return@LaunchedEffect
        when (val pRes = apiClient.getProvidersForService(sid)) {
            is ApiResult.Success -> providers = pRes.data.providers
            is ApiResult.Error -> Unit
        }
    }

    LaunchedEffect(primaryService?.serviceId, selectedAgentId, selectedDate) {
        val sid = primaryService?.serviceId ?: return@LaunchedEffect
        if (selectedDate.isBlank()) return@LaunchedEffect
        slotsLoaded = false
        slotsError = null
        when (val res = apiClient.getAvailableSlots(selectedAgentId ?: "ANY", sid, selectedDate, 60)) {
            is ApiResult.Success -> {
                slots = res.data.slots
                val firstAvail = res.data.slots.firstOrNull { it.available }?.startIso ?: ""
                if (selectedSlotIso.isBlank() || res.data.slots.none { it.startIso == selectedSlotIso && it.available }) {
                    selectedSlotIso = firstAvail
                }
                slotsLoaded = true
            }
            is ApiResult.Error -> {
                slotsError = res.message
                slots = emptyList()
                selectedSlotIso = ""
                slotsLoaded = true
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = BookAmigoColors.NightNavyPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Bucket Checkout",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                    Text(
                        text = "${bucket.totalQuantity} item(s) · Choose address, slot & pay",
                        style = MaterialTheme.typography.bodySmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                }
            }
        }

        item {
            BookAmigoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Service Address", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                    TextButton(onClick = { showAddAddressForm = !showAddAddressForm }) {
                        Text(if (showAddAddressForm) "Cancel" else "+ New Address", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (showAddAddressForm) {
                    AddAddressLocationCard(
                        apiClient = apiClient,
                        onAddressCreated = {
                            showAddAddressForm = false
                            refreshAddresses()
                        },
                        onCancel = { showAddAddressForm = false },
                    )
                }
                if (loadingAddresses) {
                    BookAmigoSkeletonCard()
                } else if (addresses.isEmpty()) {
                    Text("Please add your service address above.", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                } else {
                    addresses.forEach { addr ->
                        val selected = selectedAddressId == addr.id
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { selectedAddressId = addr.id },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) Color(0xFFFFF8E6) else Color.White,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.BorderSubtle,
                            ),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(addr.label, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                                    if (selected) Text("Selected", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                                }
                                Text("${addr.line1}, ${addr.city} ${addr.pincode}", style = MaterialTheme.typography.bodySmall, color = BookAmigoColors.NightNavySecondary)
                            }
                        }
                    }
                }
            }
        }

        item {
            BookAmigoCard {
                Text("Schedule Date & Time (IST)", fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dateOptions, key = { it.second }) { (label, isoDate) ->
                        SelectableOptionChip(
                            label = label,
                            selected = selectedDate == isoDate,
                            onClick = {
                                selectedDate = isoDate
                                selectedSlotIso = ""
                            },
                        )
                    }
                }
                if (!slotsLoaded) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = BookAmigoColors.NightNavyPrimary)
                } else if (slotsError != null) {
                    BookAmigoErrorBanner(slotsError!!)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(slots, key = { it.startIso }) { slot ->
                            val isSelected = slot.available && selectedSlotIso == slot.startIso
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isSelected -> Color(0xFF15803D)
                                    slot.available -> Color(0xFFE7F6EC)
                                    else -> Color(0xFFE4E7EC)
                                },
                                border = BorderStroke(1.dp, if (isSelected) Color(0xFF14532D) else Color(0xFFC5CCD4)),
                                modifier = Modifier.then(if (slot.available) Modifier.clickable { selectedSlotIso = slot.startIso } else Modifier),
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        formatIstTime(slot.startIso),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else Color(0xFF14532D),
                                    )
                                }
                            }
                        }
                    }
                }
                if (providers.isNotEmpty()) {
                    Text("Professional Preference", fontWeight = FontWeight.SemiBold, color = BookAmigoColors.NightNavyPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { SelectableOptionChip("Nearest Pro", selectedAgentId == null, { selectedAgentId = null }) }
                        items(providers, key = { it.id }) { p ->
                            SelectableOptionChip(p.name ?: "Pro", selectedAgentId == p.id, { selectedAgentId = p.id })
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
                BookAmigoSectionHeader("Order Summary", "${bucket.items.size} service line(s)")
                bucket.items.forEach { item ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${item.subcategoryLabel ?: item.serviceName} × ${item.quantity}",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoColors.NightNavyPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Text("₹${item.lineSubtotalPaise / 100}", fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color = BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.6f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Services Subtotal", color = BookAmigoColors.NightNavySecondary)
                    Text("₹${bucket.serviceSubtotalPaise / 100}", fontWeight = FontWeight.Medium)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Platform Fee (15%)", color = BookAmigoColors.NightNavySecondary)
                    Text("₹${bucket.platformFeePaise / 100}", fontWeight = FontWeight.Medium)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Total Payable", fontWeight = FontWeight.Bold)
                    Text("₹${bucket.totalPayablePaise / 100}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BookAmigoColors.NightNavyPrimary)
                }
                if (selectedSlotIso.isNotBlank()) {
                    Text("Arrival: ${formatIstDateTime(selectedSlotIso)}", style = MaterialTheme.typography.labelSmall, color = BookAmigoColors.NightNavySecondary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { termsAccepted = !termsAccepted },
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
                    Column(Modifier.weight(1f)) {
                        Text(
                            "I accept the Customer Terms & Conditions and Cancellation & Refund Policy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BookAmigoColors.NightNavyPrimary,
                        )
                        Text(
                            "Read full Terms & Conditions",
                            style = MaterialTheme.typography.labelSmall,
                            color = BookAmigoColors.NightNavyPrimary,
                            modifier = Modifier.clickable { showTermsDialog = true },
                        )
                    }
                }
                error?.let { BookAmigoErrorBanner(it) }
                BookAmigoPrimaryButton(
                    text = if (submitting) "Processing payment…" else "Confirm Bucket & Pay · ₹${bucket.totalPayablePaise / 100}",
                    loading = submitting,
                    enabled = !submitting && !selectedAddressId.isNullOrBlank() && selectedSlotIso.isNotBlank() && termsAccepted && bucket.items.isNotEmpty(),
                    onClick = {
                        val addrId = selectedAddressId ?: return@BookAmigoPrimaryButton
                        scope.launch {
                            submitting = true
                            error = null
                            when (
                                val res = apiClient.createBucketCheckout(
                                    addressId = addrId,
                                    scheduledAt = selectedSlotIso,
                                    durationMins = 60,
                                    agentId = selectedAgentId,
                                    notes = notes.trim().ifBlank { null },
                                )
                            ) {
                                is ApiResult.Error -> error = res.message
                                is ApiResult.Success -> {
                                    val order = res.data
                                    if (!razorpayAdapter.isConfigured()) {
                                        error = "Online payment gateway is unavailable on this device."
                                    } else {
                                        val checkoutRes = razorpayAdapter.openCheckout(
                                            keyId = order.keyId,
                                            orderId = order.orderId,
                                            amountPaise = order.amount,
                                            currency = order.currency,
                                            description = "BookAmigo Bucket (${bucket.totalQuantity} items)",
                                            customerName = currentUser?.name,
                                            customerEmail = currentUser?.email,
                                            customerPhone = currentUser?.phone,
                                        )
                                        when (checkoutRes) {
                                            is com.bookamigo.shared.platform.RazorpayCheckoutResult.Success -> {
                                                val resolvedOrderId = checkoutRes.orderId.ifBlank { order.orderId }
                                                when (
                                                    val verifyRes = apiClient.verifyBucketCheckout(
                                                        bookingIds = order.bookingIds,
                                                        orderId = resolvedOrderId,
                                                        paymentId = checkoutRes.paymentId,
                                                        signature = checkoutRes.signature,
                                                    )
                                                ) {
                                                    is ApiResult.Success -> {
                                                        onCheckoutSuccess(order.primaryBookingId, order.bookingIds.size)
                                                    }
                                                    is ApiResult.Error -> error = verifyRes.message
                                                }
                                            }
                                            is com.bookamigo.shared.platform.RazorpayCheckoutResult.Cancelled -> {
                                                error = "Payment cancelled. Complete online payment to confirm your bucket order."
                                            }
                                            is com.bookamigo.shared.platform.RazorpayCheckoutResult.Error -> {
                                                error = checkoutRes.reason
                                            }
                                        }
                                    }
                                }
                            }
                            submitting = false
                        }
                    },
                )
            }
        }
    }
}
