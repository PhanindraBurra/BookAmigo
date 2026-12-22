package com.bookamigo.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.ui.components.AuthIcons
import com.bookamigo.shared.ui.components.BookAmigoBrandLockup
import com.bookamigo.shared.ui.components.BookAmigoLegalFooter

/**
 * Screen 01: Common Welcome & Role Selection entry screen shared across Customer and Agent modules.
 *
 * Role selection routes only to the corresponding authentication entry flow; actual authorization
 * and role verification always come from the backend after authentication.
 */
@Composable
fun WelcomeScreen(
    onSelectCustomer: () -> Unit,
    onSelectAgent: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BookAmigoBrandColors.LightBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Subtle ambient brand geometry behind the welcome layout
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.045f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.92f, size.height * 0.06f),
            )
            drawCircle(
                color = BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.09f),
                radius = size.minDimension * 0.30f,
                center = Offset(size.width * 0.08f, size.height * 0.94f),
            )
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
        ) {
            val isWideLayout = maxWidth >= 600.dp
            val containerMaxWidth = if (isWideLayout) 760.dp else 520.dp
            val viewportHeight = maxHeight

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = containerMaxWidth)
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = viewportHeight)
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                // Top branding & welcome copy
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    BookAmigoBrandLockup(
                        logoSize = if (isWideLayout) 88.dp else 76.dp,
                        tagline = "HOME SERVICES",
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Welcome to BookAmigo",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = BookAmigoBrandColors.PrimaryText,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Your home services, made simple and reliable.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = BookAmigoBrandColors.SecondaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 420.dp),
                        )
                    }
                }

                // Middle role selection cards (adaptive: 2-column on tablets, stacked on phones)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Choose how you want to continue",
                        style = MaterialTheme.typography.titleSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (isWideLayout) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            RoleSelectionCard(
                                title = "Continue as Customer",
                                description = "Book trusted professionals for your home.",
                                badge = "For Homeowners",
                                icon = AuthIcons.Customer,
                                accentColor = BookAmigoBrandColors.PrimaryNavy,
                                iconContainerColor = BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.10f),
                                iconTint = BookAmigoBrandColors.PrimaryNavy,
                                onClick = onSelectCustomer,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                            RoleSelectionCard(
                                title = "Continue as Agent",
                                description = "Manage your jobs and grow your business.",
                                badge = "For Professionals",
                                icon = AuthIcons.Professional,
                                accentColor = BookAmigoBrandColors.SecondaryGold,
                                iconContainerColor = BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.18f),
                                iconTint = BookAmigoBrandColors.PrimaryNavy,
                                onClick = onSelectAgent,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            RoleSelectionCard(
                                title = "Continue as Customer",
                                description = "Book trusted professionals for your home.",
                                badge = "For Homeowners",
                                icon = AuthIcons.Customer,
                                accentColor = BookAmigoBrandColors.PrimaryNavy,
                                iconContainerColor = BookAmigoBrandColors.PrimaryNavy.copy(alpha = 0.10f),
                                iconTint = BookAmigoBrandColors.PrimaryNavy,
                                onClick = onSelectCustomer,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            RoleSelectionCard(
                                title = "Continue as Agent",
                                description = "Manage your jobs and grow your business.",
                                badge = "For Professionals",
                                icon = AuthIcons.Professional,
                                accentColor = BookAmigoBrandColors.SecondaryGold,
                                iconContainerColor = BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.18f),
                                iconTint = BookAmigoBrandColors.PrimaryNavy,
                                onClick = onSelectAgent,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Footer with legal links
                BookAmigoLegalFooter(
                    termsLabel = "Terms and Conditions",
                    privacyLabel = "Privacy Policy",
                )
                }
            }
        }
    }
}

@Composable
private fun RoleSelectionCard(
    title: String,
    description: String,
    badge: String,
    icon: ImageVector,
    accentColor: Color,
    iconContainerColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = BookAmigoBrandColors.White,
        border = BorderStroke(1.5.dp, BookAmigoBrandColors.BorderSubtle),
        shadowElevation = 2.dp,
        modifier = modifier.defaultMinSize(minHeight = 96.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(iconContainerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(26.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    color = accentColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BookAmigoBrandColors.PrimaryText,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BookAmigoBrandColors.SecondaryText,
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(BookAmigoBrandColors.LightBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AuthIcons.Arrow,
                    contentDescription = title,
                    tint = BookAmigoBrandColors.PrimaryNavy,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
