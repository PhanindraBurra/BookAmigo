package com.bookamigo.shared.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun outlineIcon(path: String, name: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        .build()

object AuthIcons {
    val Roof = outlineIcon("M3 11 12 3l9 8M6 9v11h12V9M9 20v-5h6v5M9 9h2v2H9zM13 9h2v2h-2z", "Roof")
    val Customer = outlineIcon("M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8", "Customer")
    // Lucide HardHat geometry with a restrained wearer outline for role clarity.
    val Professional = outlineIcon("M2 12h20M10 12V6a2 2 0 1 1 4 0v6M4 12a8 8 0 0 1 16 0M4 12v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2M9 17a3 3 0 1 0 6 0M5 22v-1a5 5 0 0 1 5-5h4a5 5 0 0 1 5 5v1", "Professional")
    val Email = outlineIcon("M3 5h18v14H3zM3 6l9 7 9-7", "Email")
    val Password = outlineIcon("M5 11h14v10H5zM8 11V7a4 4 0 0 1 8 0v4M12 15v2", "Password")
    val Visibility = outlineIcon("M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6S2 12 2 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6", "Visibility")
    val Mobile = outlineIcon("M7 2h10v20H7zM11 19h2", "Mobile")
    val Location = outlineIcon("M12 21s7-6.2 7-12a7 7 0 1 0-14 0c0 5.8 7 12 7 12zM12 11a2 2 0 1 0 0-4 2 2 0 0 0 0 4", "Location")
    val Warning = outlineIcon("M12 3 2.5 20h19L12 3zM12 9v5M12 17h.01", "Warning")
    val Arrow = outlineIcon("M5 12h14M13 6l6 6-6 6", "Arrow")
}
