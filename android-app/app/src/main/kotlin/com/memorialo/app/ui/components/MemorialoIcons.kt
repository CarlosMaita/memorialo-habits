package com.memorialo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.memorialo.app.ui.theme.LocalMemorialoPalette

object MemorialoIcons {
    val ArrowBack: ImageVector get() = Icons.AutoMirrored.Rounded.ArrowBack
    val Add: ImageVector get() = Icons.Rounded.Add
    val Check: ImageVector get() = Icons.Rounded.Check
    val Close: ImageVector get() = Icons.Rounded.Close
    val Delete: ImageVector get() = Icons.Rounded.Delete
    val Edit: ImageVector get() = Icons.Rounded.Edit
    val Notifications: ImageVector get() = Icons.Rounded.Notifications
    val Person: ImageVector get() = Icons.Rounded.Person
    val PlayArrow: ImageVector get() = Icons.Rounded.PlayArrow
    val Refresh: ImageVector get() = Icons.Rounded.Refresh
    val Settings: ImageVector get() = Icons.Rounded.Settings
    val Star: ImageVector get() = Icons.Rounded.Star

    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "Pause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 5f)
                horizontalLineTo(10f)
                verticalLineTo(19f)
                horizontalLineTo(7f)
                close()
                moveTo(14f, 5f)
                horizontalLineTo(17f)
                verticalLineTo(19f)
                horizontalLineTo(14f)
                close()
            }
        }.build()
    }

    val Flame: ImageVector by lazy {
        ImageVector.Builder(
            name = "Flame",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero,
            ) {
                moveTo(12.8f, 2.4f)
                curveTo(12.8f, 2.4f, 16.9f, 5.9f, 16.9f, 10.2f)
                curveTo(16.9f, 11.1f, 16.6f, 12.0f, 16.1f, 12.7f)
                curveTo(16.9f, 12.1f, 17.5f, 11.2f, 17.8f, 10.1f)
                curveTo(19.0f, 11.5f, 19.6f, 13.3f, 19.6f, 15.1f)
                curveTo(19.6f, 19.1f, 16.2f, 22.0f, 12.0f, 22.0f)
                curveTo(7.8f, 22.0f, 4.4f, 19.1f, 4.4f, 15.1f)
                curveTo(4.4f, 11.3f, 7.1f, 8.7f, 9.5f, 6.4f)
                curveTo(11.1f, 4.9f, 12.2f, 3.6f, 12.8f, 2.4f)
                close()
                moveTo(12.0f, 19.5f)
                curveTo(13.9f, 19.5f, 15.4f, 18.1f, 15.4f, 16.2f)
                curveTo(15.4f, 14.8f, 14.5f, 13.7f, 13.3f, 12.6f)
                curveTo(12.5f, 13.7f, 11.5f, 14.3f, 10.5f, 14.7f)
                curveTo(9.4f, 15.2f, 8.6f, 16.0f, 8.6f, 17.1f)
                curveTo(8.6f, 18.4f, 10.1f, 19.5f, 12.0f, 19.5f)
                close()
            }
        }.build()
    }

    val Stopwatch: ImageVector by lazy {
        ImageVector.Builder(
            name = "Stopwatch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10f, 2f)
                horizontalLineTo(14f)
                moveTo(12f, 14f)
                lineTo(15f, 11f)
                moveTo(12f, 6f)
                curveTo(7.86f, 6f, 4.5f, 9.36f, 4.5f, 13.5f)
                curveTo(4.5f, 17.64f, 7.86f, 21f, 12f, 21f)
                curveTo(16.14f, 21f, 19.5f, 17.64f, 19.5f, 13.5f)
                curveTo(19.5f, 9.36f, 16.14f, 6f, 12f, 6f)
                close()
            }
        }.build()
    }

    val Archive: ImageVector by lazy {
        ImageVector.Builder(
            name = "Archive",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 4f)
                horizontalLineTo(21f)
                verticalLineTo(8f)
                horizontalLineTo(3f)
                close()
                moveTo(5f, 8f)
                verticalLineTo(20f)
                horizontalLineTo(19f)
                verticalLineTo(8f)
                moveTo(10f, 12f)
                horizontalLineTo(14f)
            }
        }.build()
    }

    val Restore: ImageVector by lazy {
        ImageVector.Builder(
            name = "Restore",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 12f)
                curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(8.8f, 21f, 6.0f, 19.3f, 4.4f, 16.8f)
                moveTo(3f, 7f)
                verticalLineTo(12f)
                horizontalLineTo(8f)
                moveTo(12f, 8f)
                verticalLineTo(12f)
                lineTo(15f, 14f)
            }
        }.build()
    }

    val BarChart: ImageVector by lazy {
        ImageVector.Builder(
            name = "BarChart",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6f, 20f)
                verticalLineTo(14f)
                moveTo(12f, 20f)
                verticalLineTo(6f)
                moveTo(18f, 20f)
                verticalLineTo(10f)
            }
        }.build()
    }

    val Snowflake: ImageVector by lazy {
        ImageVector.Builder(
            name = "Snowflake",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 2f)
                verticalLineTo(22f)
                moveTo(3.34f, 7f)
                lineTo(20.66f, 17f)
                moveTo(20.66f, 7f)
                lineTo(3.34f, 17f)
            }
        }.build()
    }

    val Palette: ImageVector by lazy {
        ImageVector.Builder(
            name = "Palette",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f)
                curveTo(7.03f, 3f, 3f, 7.03f, 3f, 12f)
                curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
                curveTo(13.1f, 21f, 14f, 20.1f, 14f, 19f)
                curveTo(14f, 18.4f, 13.8f, 17.9f, 13.4f, 17.5f)
                curveTo(13.1f, 17.1f, 13.4f, 16.5f, 13.9f, 16.5f)
                horizontalLineTo(16f)
                curveTo(18.76f, 16.5f, 21f, 14.26f, 21f, 11.5f)
                curveTo(21f, 6.81f, 16.97f, 3f, 12f, 3f)
                close()
            }
        }.build()
    }

    val Alarm: ImageVector by lazy {
        ImageVector.Builder(
            name = "Alarm",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 13f)
                verticalLineTo(9f)
                moveTo(12f, 13f)
                lineTo(15f, 15f)
                moveTo(5f, 3f)
                lineTo(2f, 6f)
                moveTo(19f, 3f)
                lineTo(22f, 6f)
                moveTo(12f, 5f)
                curveTo(7.58f, 5f, 4f, 8.58f, 4f, 13f)
                curveTo(4f, 17.42f, 7.58f, 21f, 12f, 21f)
                curveTo(16.42f, 21f, 20f, 17.42f, 20f, 13f)
                curveTo(20f, 8.58f, 16.42f, 5f, 12f, 5f)
                close()
            }
        }.build()
    }

    val Sparkles: ImageVector by lazy {
        ImageVector.Builder(
            name = "Sparkles",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2f)
                lineTo(13.9f, 8.1f)
                lineTo(20f, 10f)
                lineTo(13.9f, 11.9f)
                lineTo(12f, 18f)
                lineTo(10.1f, 11.9f)
                lineTo(4f, 10f)
                lineTo(10.1f, 8.1f)
                close()
                moveTo(18.5f, 15f)
                lineTo(19.3f, 17.7f)
                lineTo(22f, 18.5f)
                lineTo(19.3f, 19.3f)
                lineTo(18.5f, 22f)
                lineTo(17.7f, 19.3f)
                lineTo(15f, 18.5f)
                lineTo(17.7f, 17.7f)
                close()
            }
        }.build()
    }
}

@Composable
fun MemorialoBrandMark(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMemorialoPalette.current
    val gap = (size * 0.14f).coerceAtLeast(2.dp)
    val cell = ((size - gap) / 2f).coerceAtLeast(4.dp)
    val radius = (cell * 0.25f).coerceAtLeast(2.dp)

    Column(
        modifier = modifier.size(size),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            Box(
                modifier = Modifier
                    .size(cell)
                    .clip(RoundedCornerShape(radius))
                    .background(palette.heat2),
            )
            Box(
                modifier = Modifier
                    .size(cell)
                    .clip(RoundedCornerShape(radius))
                    .background(palette.heat4),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            Box(
                modifier = Modifier
                    .size(cell)
                    .clip(RoundedCornerShape(radius))
                    .background(palette.heat3),
            )
            Box(
                modifier = Modifier
                    .size(cell)
                    .clip(RoundedCornerShape(radius))
                    .background(palette.heat4),
            )
        }
    }
}
