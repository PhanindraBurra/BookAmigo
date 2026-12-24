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
            "Operated by: SAAWIKA TECHNOLOGIES PRIVATE LIMITED · Effective Date: 1 January 2027 · Registered Office: 1-206/4, Saduvupeta, Aryapuram bank road, Diwancheruvu, Rajanagaram, East Godavari district, Andhra Pradesh – 533296.",
            "About BookAmigo: BookAmigo connects customers with independent service providers for home cleaning, plumbing, electrical work, appliance repair and other listed services. Service providers are independent contractors, not BookAmigo employees.",
            "Customer Pricing, Prepaid Escrow & 15% Platform Fee: A customer-facing platform fee of 15% is calculated on the service price only, excluding spare parts, materials and taxes. Online payment via Razorpay is required when confirming a booking (no Cash on Delivery). Payments are held in the BookAmigo Admin escrow wallet until service completion, then split (15% platform fee to Admin, service fee to provider). If BookAmigo cannot arrange a booked service or acceptable replacement, it refunds the full amount paid including the platform fee. Approved refunds are initiated within 48 hours.",
            "Service Providers (0% Commission & Saturday Payouts): BookAmigo currently charges no commission on provider payouts (0% provider commission). Eligible completed bookings are settled every Saturday to the provider's registered bank account or UPI.",
            "Additional Work & Off-Platform Rules: Additional work, spare parts or materials must be disclosed and approved through BookAmigo before work begins. Off-platform arrangements and customer diversion are prohibited; separate off-platform work is outside BookAmigo's responsibility, subject to applicable law.",
            "Conduct, Safety & Governing Law: Respectful conduct, genuine documents and honest reviews are required. Governed by the laws of India with jurisdiction of competent courts in Andhra Pradesh.",
            "Support & Grievance Redressal: Support Email: bookamigo.Support@gmail.com · Phone: 7989322332 · Grievance Officer: Amarnath Padala (Padalaamar@gmail.com). Complaints are acknowledged within 48 hours with a tracking reference and redressed within one month of receipt.",
        )
        BookAmigoLegalDocument.PRIVACY -> listOf(
            "Operated by: SAAWIKA TECHNOLOGIES PRIVATE LIMITED · Effective Date: 1 January 2027. Published under the Information Technology Act, 2000 and the Digital Personal Data Protection Act, 2023.",
            "Account details: Your mobile number or email address, and your name. Service professionals also provide a bio, experience, languages spoken, service area, bank/UPI settlement details, and verification documents.",
            "Addresses and location: Service addresses and coordinates are used to match professionals and fulfil bookings. Professionals' live location is shared with an active job's customer only while en route and stops when marked arrived or completed.",
            "Bookings and payments: Services booked, dates and times, prices, approved additional work, chat messages, and payment/refund reference IDs (processed via Razorpay). BookAmigo never sees or stores card numbers, CVVs, UPI PINs, or net-banking passwords.",
            "Security & Storage: Authentication tokens are stored in encrypted platform storage (Android Keystore / iOS Keychain). Private verification documents are restricted to authorised administrators and permitted backend services.",
            "Grievance Officer: Amarnath Padala (Padalaamar@gmail.com) · Support: bookamigo.Support@gmail.com · Phone: 7989322332 · Address: 1-206/4, Saduvupeta, Aryapuram bank road, Diwancheruvu, Rajanagaram, East Godavari district, Andhra Pradesh – 533296. Grievances are acknowledged within 48 hours and redressed within one month.",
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
    footnote: String? = "SAAWIKA TECHNOLOGIES PRIVATE LIMITED • Effective 1 Jan 2027",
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
