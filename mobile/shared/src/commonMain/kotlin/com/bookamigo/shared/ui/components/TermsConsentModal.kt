package com.bookamigo.shared.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bookamigo.shared.theme.BookAmigoColors
import kotlinx.coroutines.launch

const val BOOKAMIGO_LEGAL_VERSION = "2026-12-02"

@Composable
fun TermsConsentDialog(
    requireAcceptance: Boolean,
    showOptionalMarketing: Boolean = false,
    initialMarketingConsent: Boolean = false,
    onboardingSubtitle: String? = null,
    onAccept: (marketingConsent: Boolean) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var reachedEnd by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var marketingChecked by remember { mutableStateOf(initialMarketingConsent) }

    LaunchedEffect(scrollState.value, scrollState.maxValue) {
        if (!scrollState.canScrollForward && (scrollState.maxValue == 0 || scrollState.value >= scrollState.maxValue - 24)) {
            reachedEnd = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = BookAmigoColors.WarmBeigeBackground,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, BookAmigoColors.WarmBeigeSurface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 620.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Terms of Service & Privacy Policy",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoColors.NightNavyPrimary,
                    )
                    Text(
                        text = onboardingSubtitle ?: "Version $BOOKAMIGO_LEGAL_VERSION · BookAmigo Home Services",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoColors.NightNavySecondary,
                    )
                }

                Surface(
                    color = BookAmigoColors.WarmBeigeSurface.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BookAmigoColors.WarmBeigeSurface),
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 200.dp, max = 340.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LegalSectionHeading("1. Terms of Service")
                        LegalBodyText("These terms govern your use of the BookAmigo mobile app and services. By creating an account or making a booking, you agree to these terms.")
                        LegalSubHeading("What BookAmigo is")
                        LegalBodyText("BookAmigo is an online marketplace connecting customers with independent service professionals for home and lifestyle services booked by the hour. Service professionals are independent providers, not BookAmigo employees. We verify professionals before listing, while the service itself is performed by the professional.")
                        LegalSubHeading("Accounts & Eligibility")
                        LegalBodyText("• You must be at least 18 years old and provide accurate information.\n• Keep access to your phone number and email secure; you are responsible for activity on your account.\n• We may suspend accounts involved in fraud, abuse, or breach of these terms.")
                        LegalSubHeading("Bookings, Pricing & Payments")
                        LegalBodyText("• Prices shown before confirmation include the service rate for your selected duration, platform fees, and applicable taxes, less eligible coupons or wallet credits.\n• Online payments are processed securely by Razorpay (UPI, cards, net banking, and wallets). Bookings are dispatched after payment succeeds. If a professional declines or an approved cancellation applies, refunds follow our Refund & Cancellation Policy.")
                        LegalSubHeading("Conduct, Disputes & Governing Law")
                        LegalBodyText("• Treat customers and professionals respectfully and do not arrange off-platform bookings.\n• Disputes can be raised through in-app Support or support@bookamigo.in.\n• Governed by the laws of India with exclusive jurisdiction of courts at Rajahmundry, Andhra Pradesh.")

                        Box(Modifier.fillMaxWidth().height(1.dp).background(BookAmigoColors.NightNavySecondary.copy(alpha = 0.2f)))

                        LegalSectionHeading("2. Privacy Policy (DPDP Act, 2023)")
                        LegalBodyText("Published under the Information Technology Act, 2000 and the Digital Personal Data Protection Act, 2023.")
                        LegalSubHeading("Data We Collect & Why")
                        LegalBodyText("• Account details: mobile number, email address, and full name to create and secure your account.\n• Saved addresses & location: coordinates you save or share when selecting an address so nearby professionals can serve you. Professionals share active-job location only while en route.\n• Bookings, chat & payments: service records, chat messages, Razorpay payment references, and wallet ledger entries (we never store your card number, CVV, or UPI PIN).")
                        LegalSubHeading("Data Sharing, Retention & Rights")
                        LegalBodyText("• We do not sell your personal data. Necessary details are shared only with your assigned professional, Razorpay for payment processing, and hosting providers.\n• When you delete your account in-app, personal data is erased or anonymised within 30 days, except tax/accounting records retained for up to 8 years under Indian law.\n• Grievance Officer: BookAmigo Home Services, Rajahmundry, Andhra Pradesh, India (support@bookamigo.in). Grievances are acknowledged within 48 hours and resolved within 30 days.")
                    }
                }

                if (requireAcceptance) {
                    if (!reachedEnd) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Scroll to the bottom to enable acceptance.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BookAmigoColors.NightNavySecondary,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                onClick = {
                                    scope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                                },
                                color = BookAmigoColors.NightNavyPrimary,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = "Scroll to end",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BookAmigoColors.GoldenYellowAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = reachedEnd) { checked = !checked }
                            .semantics { contentDescription = "Accept Terms of Service and Privacy Policy" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { if (reachedEnd) checked = it },
                            enabled = reachedEnd,
                            colors = CheckboxDefaults.colors(
                                checkedColor = BookAmigoColors.NightNavyPrimary,
                                checkmarkColor = BookAmigoColors.GoldenYellowAccent,
                            ),
                        )
                        Text(
                            text = "I have read and accept the BookAmigo Terms of Service and Privacy Policy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (reachedEnd) BookAmigoColors.NightNavyPrimary else BookAmigoColors.NightNavySecondary.copy(alpha = 0.6f),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (showOptionalMarketing) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { marketingChecked = !marketingChecked },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = marketingChecked,
                                onCheckedChange = { marketingChecked = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = BookAmigoColors.NightNavyPrimary,
                                    checkmarkColor = BookAmigoColors.GoldenYellowAccent,
                                ),
                            )
                            Text(
                                text = "Send me service updates and offers via WhatsApp/notifications (optional).",
                                style = MaterialTheme.typography.bodySmall,
                                color = BookAmigoColors.NightNavySecondary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BookAmigoColors.NightNavySecondary),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Text("Cancel", color = BookAmigoColors.NightNavyPrimary)
                        }
                        Button(
                            onClick = { onAccept(marketingChecked) },
                            enabled = reachedEnd && checked,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BookAmigoColors.GoldenYellowAccent,
                                contentColor = BookAmigoColors.NightNavyPrimary,
                                disabledContainerColor = BookAmigoColors.WarmBeigeSurface,
                                disabledContentColor = BookAmigoColors.NightNavySecondary.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Text("Accept & Continue", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BookAmigoColors.NightNavyPrimary,
                            contentColor = BookAmigoColors.OnDark,
                        ),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) {
                        Text("Close", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalSectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = BookAmigoColors.NightNavyPrimary,
    )
}

@Composable
private fun LegalSubHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = BookAmigoColors.NightNavyPrimary,
    )
}

@Composable
private fun LegalBodyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = BookAmigoColors.NightNavySecondary,
    )
}
