package org.percin.dizifilm.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Poster kartlarının köşesine bindirilen dairesel izleme ilerlemesi rozeti.
 * Bölüm bazlı doğrusal ilerleme çubuğu yerine, kartı büyütmeden "ne kadarını
 * izledim" bilgisini kompakt biçimde taşımak için kullanılır.
 *
 * @param progress 0f..1f aralığında ilerleme oranı.
 * @param label Halkanın ortasında gösterilecek kısa metin (ör. "62%", "✓").
 */
@Composable
fun ProgressRing(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
    ringSize: Dp = 40.dp,
    trackColor: Color = Color.White.copy(alpha = 0.16f),
    progressColor: Color = DarkSecondaryColor,
    labelColor: Color = Color.White,
    labelFontSize: TextUnit = 9.sp
) {
    Box(modifier = modifier.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(ringSize)) {
            val strokeWidth = ringSize.toPx() * 0.14f
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                size = arcSize,
                topLeft = Offset(inset, inset)
            )

            if (progress > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    size = arcSize,
                    topLeft = Offset(inset, inset)
                )
            }
        }
        Text(text = label, color = labelColor, fontSize = labelFontSize, fontWeight = FontWeight.Bold)
    }
}
