package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmpleoColors

@Composable
fun EmpleoVectorIsotipo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    accentColor: Color = EmpleoColors.Emerald,
    foregroundColor: Color = Color.White
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Rounded emerald squircle base
        drawRoundRect(
            color = accentColor,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.28f, h * 0.28f)
        )

        val stroke = w * 0.065f
        // Minimalist geometric briefcase + upward chevron
        val boxLeft = w * 0.22f
        val boxRight = w * 0.78f
        val boxTop = h * 0.36f
        val boxBottom = h * 0.76f

        drawRoundRect(
            color = foregroundColor,
            topLeft = Offset(boxLeft, boxTop),
            size = Size(boxRight - boxLeft, boxBottom - boxTop),
            cornerRadius = CornerRadius(w * 0.09f, h * 0.09f),
            style = Stroke(width = stroke, join = StrokeJoin.Round)
        )

        // Handle arch
        val handlePath = Path().apply {
            moveTo(w * 0.39f, boxTop)
            lineTo(w * 0.39f, h * 0.27f)
            lineTo(w * 0.61f, h * 0.27f)
            lineTo(w * 0.61f, boxTop)
        }
        drawPath(
            path = handlePath,
            color = foregroundColor,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Upward career chevron inside
        val chevronPath = Path().apply {
            moveTo(w * 0.38f, h * 0.60f)
            lineTo(w * 0.50f, h * 0.48f)
            lineTo(w * 0.62f, h * 0.60f)
        }
        drawPath(
            path = chevronPath,
            color = foregroundColor,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
