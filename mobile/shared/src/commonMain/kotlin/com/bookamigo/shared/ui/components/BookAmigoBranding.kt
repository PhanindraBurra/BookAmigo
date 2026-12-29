package com.bookamigo.shared.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import bookamigo.shared.generated.resources.Res
import bookamigo.shared.generated.resources.bookamigo_official_logo
import bookamigo.shared.generated.resources.bookamigo_official_mark
import com.bookamigo.shared.theme.BookAmigoBrandColors
import org.jetbrains.compose.resources.painterResource

/**
 * Centralized official BookAmigo emblem mark (`'B'` handyman & checkmark badge).
 */
@Composable
fun BookAmigoLogo(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    contentDescription: String = "BookAmigo logo",
) {
    Image(
        painter = painterResource(Res.drawable.bookamigo_official_mark),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .aspectRatio(1f),
    )
}

/**
 * Reusable official BookAmigo full brand lockup (`'B'` mark, `BookAmigo` wordmark,
 * and `Book. Relax. We'll Take Care.` tagline) rendered cleanly at adaptive mobile sizes.
 */
@Composable
fun BookAmigoBrandLockup(
    modifier: Modifier = Modifier,
    logoSize: Dp = 112.dp,
    tagline: String? = null,
    showAccentBar: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(
            painter = painterResource(Res.drawable.bookamigo_official_logo),
            contentDescription = "BookAmigo — Book. Relax. We'll Take Care.",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .heightIn(max = (logoSize * 1.45f).coerceAtLeast(108.dp))
                .aspectRatio(1164f / 1020f),
        )
        if (!tagline.isNullOrBlank()) {
            Text(
                text = tagline,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = BookAmigoBrandColors.PrimaryNavy,
                textAlign = TextAlign.Center,
            )
        }
    }
}
