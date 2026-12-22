package com.bookamigo.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.theme.BookAmigoBrandColors

enum class BookAmigoLegalDocument {
    TERMS,
    PRIVACY,
}

object BookAmigoLegalContent {
    fun title(doc: BookAmigoLegalDocument): String = when (doc) {
        BookAmigoLegalDocument.TERMS -> "Terms & Conditions"
        BookAmigoLegalDocument.PRIVACY -> "Privacy Policy"
    }

    /**
     * Exact policy sections aligned with `src/app/(legal)/terms/page.tsx` and `privacy/page.tsx`.
     */
    fun paragraphs(doc: BookAmigoLegalDocument): List<String> = when (doc) {
        BookAmigoLegalDocument.TERMS -> listOf(
            "Last updated: 2026-12-02. These terms govern your use of the BookAmigo website and mobile app. By creating an account or making a booking you agree to them.",
            "What BookAmigo is: BookAmigo is an online marketplace that connects customers with independent service professionals for home and lifestyle services, booked by the hour. The professionals are independent providers, not our employees. We verify them before they are listed, but the service itself is performed by the professional.",
            "Accounts: You must be at least 18 years old and give accurate information. You are responsible for activity on your account. Keep access to your phone or email secure. We may suspend accounts involved in fraud, abuse, or breach of these terms.",
            "Bookings and pricing: The price shown before a booking is confirmed includes the professional's hourly rate for the chosen duration, platform fee, and applicable taxes, less any coupon or wallet credit.",
            "Payments: Online payments are processed securely by Razorpay (UPI, cards, net banking and wallets). Cancellations and refunds follow our Refund & Cancellation Policy.",
            "Conduct: Treat professionals and customers with respect; harassment or unsafe behaviour leads to removal. Do not arrange to take bookings off the platform to avoid fees. Reviews must be honest and about a real booking.",
            "Disputes & Governing Law: Contact support@bookamigo.in if something goes wrong. Governed by the laws of India with jurisdiction in Rajahmundry, Andhra Pradesh.",
        )
        BookAmigoLegalDocument.PRIVACY -> listOf(
            "Last updated: 2026-12-02. This policy explains what personal data we collect when you use BookAmigo, why we collect it, and the choices you have. Published under the Information Technology Act, 2000 and the Digital Personal Data Protection Act, 2023.",
            "Account details: Your mobile number or email address, and your name. Service professionals also provide a bio, experience, languages spoken, service area, and verification documents.",
            "Addresses and location: Service addresses and coordinates are used to match professionals and fulfil bookings. Professionals' live location is shared with an active job's customer only while marked On the way and stops when marked arrived.",
            "Bookings and payments: Services booked, dates and times, prices, chat messages, and payment/refund reference IDs (processed via Razorpay). BookAmigo never sees or stores card numbers, CVVs, UPI PINs, or net-banking passwords.",
            "Security & Storage: Authentication tokens are stored in encrypted platform storage (Android Keystore / iOS Keychain). Private verification documents are restricted to authorised administrators and permitted backend services.",
            "Your Rights & Contact: You may request access, correction, or deletion of your account after resolving active bookings by contacting our Grievance Officer at support@bookamigo.in.",
        )
    }
}

/**
 * Shared legal footer and policy viewer reused across Welcome (Screen 01) and Agent Login (Screen 02).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookAmigoLegalFooter(
    modifier: Modifier = Modifier,
    termsLabel: String = "Terms & Conditions",
    privacyLabel: String = "Privacy Policy",
    caption: String? = "By continuing, you agree to BookAmigo’s policies.",
    footnote: String? = "BookAmigo Home Services • Verified Marketplace",
) {
    var activeLegalDoc by remember { mutableStateOf<BookAmigoLegalDocument?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(
            color = BookAmigoBrandColors.BorderSubtle,
            thickness = 1.dp,
        )
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
                textAlign = TextAlign.Center,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.Center,
        ) {
            BookAmigoLegalLink(
                label = termsLabel,
                onClick = { activeLegalDoc = BookAmigoLegalDocument.TERMS },
            )
            Text(
                text = "  •  ",
                style = MaterialTheme.typography.bodySmall,
                color = BookAmigoBrandColors.SecondaryText,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            BookAmigoLegalLink(
                label = privacyLabel,
                onClick = { activeLegalDoc = BookAmigoLegalDocument.PRIVACY },
            )
        }
        if (!footnote.isNullOrBlank()) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = BookAmigoBrandColors.SecondaryText.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
    }

    activeLegalDoc?.let { doc ->
        BookAmigoLegalDialog(
            doc = doc,
            requireScrollToEnd = false,
            onScrolledToEnd = {},
            onDismiss = { activeLegalDoc = null },
        )
    }
}

@Composable
private fun BookAmigoLegalLink(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 40.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = BookAmigoBrandColors.PrimaryNavy,
            textDecoration = TextDecoration.Underline,
        )
    }
}

/**
 * Policy dialog supporting optional scroll-to-end enforcement (required for Screen 03 legal acceptance).
 */
@Composable
fun BookAmigoLegalDialog(
    doc: BookAmigoLegalDocument,
    requireScrollToEnd: Boolean = false,
    onScrolledToEnd: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scrollState = rememberScrollState()
    var hasReachedEnd by remember(doc) { mutableStateOf(!requireScrollToEnd) }

    LaunchedEffect(scrollState.value, scrollState.maxValue, requireScrollToEnd) {
        if (requireScrollToEnd && scrollState.maxValue >= 0 && scrollState.value >= scrollState.maxValue - 8) {
            if (!hasReachedEnd) {
                hasReachedEnd = true
                onScrolledToEnd()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BookAmigoBrandColors.White,
        titleContentColor = BookAmigoBrandColors.PrimaryText,
        textContentColor = BookAmigoBrandColors.SecondaryText,
        title = {
            Text(
                text = BookAmigoLegalContent.title(doc),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BookAmigoLegalContent.paragraphs(doc).forEach { paragraph ->
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodyMedium,
                            color = BookAmigoBrandColors.PrimaryText,
                        )
                    }
                }
                if (requireScrollToEnd) {
                    Text(
                        text = if (hasReachedEnd) {
                            "You have scrolled to the end. You may now check the acceptance box on the form."
                        } else {
                            "Please scroll to the end of this policy to enable acceptance."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasReachedEnd) BookAmigoBrandColors.Success else BookAmigoBrandColors.SecondaryText,
                    )
                }
            }
        },
        confirmButton = {
            if (requireScrollToEnd) {
                Button(
                    onClick = onDismiss,
                    enabled = hasReachedEnd,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoBrandColors.PrimaryNavy,
                        contentColor = BookAmigoBrandColors.White,
                    ),
                ) {
                    Text(if (hasReachedEnd) "Done Reading" else "Scroll to End")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Close",
                        color = BookAmigoBrandColors.PrimaryNavy,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
        dismissButton = if (requireScrollToEnd) {
            {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = BookAmigoBrandColors.SecondaryText)
                }
            }
        } else null,
    )
}
