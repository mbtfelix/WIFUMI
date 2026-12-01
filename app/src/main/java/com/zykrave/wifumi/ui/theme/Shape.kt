package com.zykrave.wifumi.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

object CreamInkShapes {
    val Small = RoundedCornerShape(12.dp)
    val Medium = RoundedCornerShape(16.dp)
    val Hero = RoundedCornerShape(28.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Pill = RoundedCornerShape(50)
    val SquirclePlate = RoundedCornerShape(14.dp)

    val MaterialShapes = Shapes(
        extraSmall = Small,
        small = Small,
        medium = Medium,
        large = Hero,
        extraLarge = Hero
    )
}

/**
 * Cream Ink active navigation plate: rounded-square with ONE clipped diagonal corner
 * at the bottom-right (>= 6dp notch).
 */
class CornerNotchShape(
    private val cornerRadius: Dp = 12.dp,
    private val notchSize: Dp = 9.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(size.minDimension / 2f)
        val n = with(density) { notchSize.toPx() }.coerceAtLeast(with(density) { 6.dp.toPx() })
        val w = size.width
        val h = size.height

        val path = Path().apply {
            // Start top-left after top-left arc
            moveTo(r, 0f)
            // Top edge to top-right
            lineTo(w - r, 0f)
            arcTo(
                rect = Rect(w - 2 * r, 0f, w, 2 * r),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Right edge down to notch start
            lineTo(w, h - n)
            // Clipped diagonal corner notch at bottom-right
            lineTo(w - n, h)
            // Bottom edge to bottom-left
            lineTo(r, h)
            arcTo(
                rect = Rect(0f, h - 2 * r, 2 * r, h),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Left edge up to top-left
            lineTo(0f, r)
            arcTo(
                rect = Rect(0f, 0f, 2 * r, 2 * r),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            close()
        }
        return Outline.Generic(path)
    }
}
