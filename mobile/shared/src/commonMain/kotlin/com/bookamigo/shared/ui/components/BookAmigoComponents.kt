package com.bookamigo.shared.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Plumbing
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import com.bookamigo.shared.theme.BookAmigoColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookAmigoTopBar(
    title: String,
    subtitle: String? = null,
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoColors.OnDark,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoColors.GoldenYellowHighlight,
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = BookAmigoColors.NightNavyPrimary,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookAmigoCompactTopBar(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
) {
    TopAppBar(
        title = { Text(title, color = BookAmigoColors.NightNavyPrimary, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            if (showBack) IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = BookAmigoColors.NightNavyPrimary)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = BookAmigoColors.WarmBeigeBackground),
    )
}

/** Branded, data-driven service symbol used on photographic category surfaces. */
@Composable
fun ServiceCategoryIconBadge(
    slug: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val icon = when (slug.lowercase()) {
        "electrician", "electricians", "electrical" -> Icons.Default.ElectricalServices
        "plumber", "plumbers", "plumbing" -> Icons.Default.Plumbing
        "home-cleaning", "house-cleaning", "cleaning" -> Icons.Default.CleaningServices
        "home-cooks", "home-cook", "cooks" -> Icons.Default.HomeWork
        else -> Icons.Default.Search
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .shadow(3.dp, CircleShape)
            .clip(CircleShape)
            .background(BookAmigoColors.NightNavyPrimary)
            .border(2.dp, BookAmigoColors.GoldenYellowAccent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = BookAmigoColors.GoldenYellowAccent, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun BookAmigoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = BookAmigoColors.NightNavyPrimary,
            contentColor = BookAmigoColors.OnDark,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = BookAmigoColors.GoldenYellowAccent,
            )
        } else {
            Text(text = text, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun BookAmigoSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BookAmigoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    errorText: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            isError = errorText != null,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (errorText != null) {
            Text(
                text = errorText,
                color = BookAmigoColors.ErrorRed,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        }
    }
}

@Composable
fun BookAmigoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BookAmigoColors.WarmBeigeSurface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
fun BookAmigoErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BookAmigoColors.ErrorRed.copy(alpha = 0.12f))
            .padding(12.dp),
    ) {
        Text(
            text = message,
            color = BookAmigoColors.ErrorRed,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun BookAmigoEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    BookAmigoCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun BookAmigoStatusBadge(
    label: String,
    isPositive: Boolean = false,
    isWarning: Boolean = false,
) {
    val bg = when {
        isPositive -> BookAmigoColors.GoldenYellowHighlight.copy(alpha = 0.35f)
        isWarning -> BookAmigoColors.ErrorRed.copy(alpha = 0.14f)
        else -> BookAmigoColors.NightNavyPrimary.copy(alpha = 0.10f)
    }
    val fg = if (isWarning) BookAmigoColors.ErrorRed else BookAmigoColors.NightNavyPrimary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun BookAmigoSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel, color = BookAmigoColors.NightNavySecondary) }
        }
    }
}

@Composable
fun BookAmigoServiceCard(
    name: String,
    priceLabel: String,
    supportingText: String,
    onClick: () -> Unit,
    thumbnailDrawable: DrawableResource? = null,
    badgeLabel: String? = null,
    trailingControl: (@Composable () -> Unit)? = null,
    actionHint: String = "Tap to book  ›",
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, com.bookamigo.shared.theme.BookAmigoBrandColors.BorderSubtle),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (thumbnailDrawable != null) {
                    ServiceVisualThumbnail(
                        drawable = thumbnailDrawable,
                        contentDescription = name,
                        size = 76.dp,
                        cornerRadius = 14.dp,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(BookAmigoColors.NightNavyPrimary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            name.take(1).uppercase(),
                            color = BookAmigoColors.GoldenYellowHighlight,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (supportingText.isNotBlank()) {
                        Text(
                            text = supportingText,
                            style = MaterialTheme.typography.bodySmall,
                            color = com.bookamigo.shared.theme.BookAmigoBrandColors.SecondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!badgeLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFFFF4D6),
                            border = BorderStroke(1.dp, BookAmigoColors.GoldenYellowAccent.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoColors.NightNavyPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = com.bookamigo.shared.theme.BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.65f),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (trailingControl != null) {
                        trailingControl()
                    }
                    Text(
                        text = actionHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = BookAmigoColors.NightNavySecondary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = com.bookamigo.shared.theme.BookAmigoBrandColors.GoldTintSurface,
                    border = BorderStroke(1.dp, BookAmigoColors.GoldenYellowAccent.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = priceLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = BookAmigoColors.NightNavyPrimary,
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BookAmigoSkeletonCard(modifier: Modifier = Modifier) {
    BookAmigoCard(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(16.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(BookAmigoColors.NightNavyPrimary.copy(alpha = 0.10f)),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(BookAmigoColors.NightNavyPrimary.copy(alpha = 0.06f)),
        )
    }
}
