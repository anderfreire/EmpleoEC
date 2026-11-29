package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Crisp Lucide-style icons rendered with uniform 1.75dp stroke width,
 * round caps, and round joins matching the portfolio aesthetic.
 */
object LucideIcons {

    private fun lucideIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(pathData: PathBuilder.() -> Unit) {
        path(
            fill = null,
            fillAlpha = 1f,
            stroke = SolidColor(Color.Black),
            strokeAlpha = 1f,
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            strokeLineMiter = 4f,
            pathFillType = PathFillType.NonZero
        ) {
            pathData()
        }
    }

    val Briefcase: ImageVector by lazy {
        lucideIcon("Briefcase") {
            strokePath {
                moveTo(16f, 20f)
                verticalLineTo(4f)
                arcTo(2f, 2f, 0f, false, false, 14f, 2f)
                horizontalLineTo(10f)
                arcTo(2f, 2f, 0f, false, false, 8f, 4f)
                verticalLineTo(20f)
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 22f, 8f)
                verticalLineTo(18f)
                arcTo(2f, 2f, 0f, false, true, 20f, 20f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 2f, 18f)
                verticalLineTo(8f)
                arcTo(2f, 2f, 0f, false, true, 4f, 6f)
                close()
            }
        }
    }

    val CheckSquare: ImageVector by lazy {
        lucideIcon("CheckSquare") {
            strokePath {
                moveTo(9f, 11f)
                lineTo(12f, 14f)
                lineTo(22f, 4f)
                moveTo(21f, 12f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                horizontalLineTo(16f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        lucideIcon("Bell") {
            strokePath {
                moveTo(6f, 8f)
                arcTo(6f, 6f, 0f, false, true, 18f, 8f)
                curveTo(18f, 15f, 21f, 17f, 21f, 17f)
                horizontalLineTo(3f)
                reflectiveCurveTo(6f, 15f, 6f, 8f)
                moveTo(10.3f, 21f)
                arcTo(1.94f, 1.94f, 0f, false, false, 13.7f, 21f)
            }
        }
    }

    val Search: ImageVector by lazy {
        lucideIcon("Search") {
            strokePath {
                moveTo(11f, 19f)
                arcTo(8f, 8f, 0f, true, false, 11f, 3f)
                arcTo(8f, 8f, 0f, true, false, 11f, 19f)
                close()
                moveTo(21f, 21f)
                lineTo(16.65f, 16.65f)
            }
        }
    }

    val SlidersHorizontal: ImageVector by lazy {
        lucideIcon("SlidersHorizontal") {
            strokePath {
                moveTo(21f, 4f)
                horizontalLineTo(14f)
                moveTo(10f, 4f)
                horizontalLineTo(3f)
                moveTo(21f, 12f)
                horizontalLineTo(12f)
                moveTo(8f, 12f)
                horizontalLineTo(3f)
                moveTo(21f, 20f)
                horizontalLineTo(16f)
                moveTo(12f, 20f)
                horizontalLineTo(3f)
                moveTo(14f, 2f)
                verticalLineTo(6f)
                moveTo(8f, 10f)
                verticalLineTo(14f)
                moveTo(16f, 18f)
                verticalLineTo(22f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        lucideIcon("Bookmark") {
            strokePath {
                moveTo(19f, 21f)
                lineTo(12f, 17f)
                lineTo(5f, 21f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 7f, 3f)
                horizontalLineTo(17f)
                arcTo(2f, 2f, 0f, false, true, 19f, 5f)
                close()
            }
        }
    }

    val BookmarkFilled: ImageVector by lazy {
        lucideIcon("BookmarkFilled") {
            path(
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19f, 21f)
                lineTo(12f, 17f)
                lineTo(5f, 21f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 7f, 3f)
                horizontalLineTo(17f)
                arcTo(2f, 2f, 0f, false, true, 19f, 5f)
                close()
            }
        }
    }

    val X: ImageVector by lazy {
        lucideIcon("X") {
            strokePath {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
        }
    }

    val ArrowLeft: ImageVector by lazy {
        lucideIcon("ArrowLeft") {
            strokePath {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(12f, 19f)
                lineTo(5f, 12f)
                lineTo(12f, 5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        lucideIcon("ChevronRight") {
            strokePath {
                moveTo(9f, 18f)
                lineTo(15f, 12f)
                lineTo(9f, 6f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        lucideIcon("ChevronDown") {
            strokePath {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val Building2: ImageVector by lazy {
        lucideIcon("Building2") {
            strokePath {
                moveTo(6f, 22f)
                verticalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 8f, 2f)
                horizontalLineTo(16f)
                arcTo(2f, 2f, 0f, false, true, 18f, 4f)
                verticalLineTo(22f)
                close()
                moveTo(6f, 12f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, false, 2f, 14f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 4f, 22f)
                horizontalLineTo(6f)
                moveTo(18f, 9f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 22f, 11f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 20f, 22f)
                horizontalLineTo(18f)
                moveTo(10f, 6f)
                horizontalLineTo(14f)
                moveTo(10f, 10f)
                horizontalLineTo(14f)
                moveTo(10f, 14f)
                horizontalLineTo(14f)
                moveTo(10f, 18f)
                horizontalLineTo(14f)
            }
        }
    }

    val MapPin: ImageVector by lazy {
        lucideIcon("MapPin") {
            strokePath {
                moveTo(20f, 10f)
                curveTo(20f, 14.993f, 14.461f, 20.193f, 12.601f, 21.799f)
                arcTo(1f, 1f, 0f, false, true, 11.399f, 21.799f)
                curveTo(9.539f, 20.193f, 4f, 14.993f, 4f, 10f)
                arcTo(8f, 8f, 0f, false, true, 20f, 10f)
                close()
                moveTo(12f, 13f)
                arcTo(3f, 3f, 0f, true, false, 12f, 7f)
                arcTo(3f, 3f, 0f, true, false, 12f, 13f)
                close()
            }
        }
    }

    val Clock: ImageVector by lazy {
        lucideIcon("Clock") {
            strokePath {
                moveTo(12f, 22f)
                arcTo(10f, 10f, 0f, true, false, 12f, 2f)
                arcTo(10f, 10f, 0f, true, false, 12f, 22f)
                close()
                moveTo(12f, 6f)
                verticalLineTo(12f)
                lineTo(16f, 14f)
            }
        }
    }

    val FileText: ImageVector by lazy {
        lucideIcon("FileText") {
            strokePath {
                moveTo(15f, 2f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 4f, 4f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 6f, 22f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 20f, 20f)
                verticalLineTo(7f)
                close()
                moveTo(14f, 2f)
                verticalLineTo(8f)
                horizontalLineTo(20f)
                moveTo(16f, 13f)
                horizontalLineTo(8f)
                moveTo(16f, 17f)
                horizontalLineTo(8f)
                moveTo(10f, 9f)
                horizontalLineTo(8f)
            }
        }
    }

    val Download: ImageVector by lazy {
        lucideIcon("Download") {
            strokePath {
                moveTo(21f, 15f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(15f)
                moveTo(7f, 10f)
                lineTo(12f, 15f)
                lineTo(17f, 10f)
                moveTo(12f, 15f)
                verticalLineTo(3f)
            }
        }
    }

    val RefreshCw: ImageVector by lazy {
        lucideIcon("RefreshCw") {
            strokePath {
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, false, true, 18.36f, 5.64f)
                lineTo(21f, 8f)
                moveTo(21f, 3f)
                verticalLineTo(8f)
                horizontalLineTo(16f)
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, false, true, 5.64f, 18.36f)
                lineTo(3f, 16f)
                moveTo(3f, 21f)
                verticalLineTo(16f)
                horizontalLineTo(8f)
            }
        }
    }

    val WifiOff: ImageVector by lazy {
        lucideIcon("WifiOff") {
            strokePath {
                moveTo(2f, 2f)
                lineTo(22f, 22f)
                moveTo(8.5f, 16.5f)
                arcTo(5f, 5f, 0f, false, true, 15.5f, 16.5f)
                moveTo(5f, 12.859f)
                arcTo(10f, 10f, 0f, false, true, 10.17f, 10.17f)
                moveTo(16.72f, 11.06f)
                arcTo(10f, 10f, 0f, false, true, 19f, 12.859f)
                moveTo(2f, 8.82f)
                arcTo(15f, 15f, 0f, false, true, 6.17f, 6.17f)
                moveTo(10.71f, 5.058f)
                arcTo(15f, 15f, 0f, false, true, 22f, 8.82f)
                moveTo(12f, 20f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val AlertCircle: ImageVector by lazy {
        lucideIcon("AlertCircle") {
            strokePath {
                moveTo(12f, 22f)
                arcTo(10f, 10f, 0f, true, false, 12f, 2f)
                arcTo(10f, 10f, 0f, true, false, 12f, 22f)
                close()
                moveTo(12f, 8f)
                verticalLineTo(12f)
                moveTo(12f, 16f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        lucideIcon("Plus") {
            strokePath {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val Trash2: ImageVector by lazy {
        lucideIcon("Trash2") {
            strokePath {
                moveTo(3f, 6f)
                horizontalLineTo(21f)
                moveTo(19f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 17f, 22f)
                horizontalLineTo(7f)
                arcTo(2f, 2f, 0f, false, true, 5f, 20f)
                verticalLineTo(6f)
                moveTo(8f, 6f)
                verticalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 10f, 2f)
                horizontalLineTo(14f)
                arcTo(2f, 2f, 0f, false, true, 16f, 4f)
                verticalLineTo(6f)
            }
        }
    }

    val Check: ImageVector by lazy {
        lucideIcon("Check") {
            strokePath {
                moveTo(20f, 6f)
                lineTo(9f, 17f)
                lineTo(4f, 12f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        lucideIcon("Moon") {
            strokePath {
                moveTo(12f, 3f)
                arcTo(6f, 6f, 0f, false, false, 21f, 12.79f)
                arcTo(9f, 9f, 0f, true, true, 11.21f, 3f)
                close()
            }
        }
    }

    val Sun: ImageVector by lazy {
        lucideIcon("Sun") {
            strokePath {
                moveTo(12f, 16f)
                arcTo(4f, 4f, 0f, true, false, 12f, 8f)
                arcTo(4f, 4f, 0f, true, false, 12f, 16f)
                close()
                moveTo(12f, 2f)
                verticalLineTo(4f)
                moveTo(12f, 20f)
                verticalLineTo(22f)
                moveTo(4.93f, 4.93f)
                lineTo(6.34f, 6.34f)
                moveTo(17.66f, 17.66f)
                lineTo(19.07f, 19.07f)
                moveTo(2f, 12f)
                horizontalLineTo(4f)
                moveTo(20f, 12f)
                horizontalLineTo(22f)
                moveTo(6.34f, 17.66f)
                lineTo(4.93f, 19.07f)
                moveTo(19.07f, 4.93f)
                lineTo(17.66f, 6.34f)
            }
        }
    }

    val LogIn: ImageVector by lazy {
        lucideIcon("LogIn") {
            strokePath {
                moveTo(15f, 3f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 5f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(15f)
                moveTo(10f, 17f)
                lineTo(15f, 12f)
                lineTo(10f, 7f)
                moveTo(15f, 12f)
                horizontalLineTo(3f)
            }
        }
    }

    val LogOut: ImageVector by lazy {
        lucideIcon("LogOut") {
            strokePath {
                moveTo(9f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                horizontalLineTo(9f)
                moveTo(16f, 17f)
                lineTo(21f, 12f)
                lineTo(16f, 7f)
                moveTo(21f, 12f)
                horizontalLineTo(9f)
            }
        }
    }

    val Camera: ImageVector by lazy {
        lucideIcon("Camera") {
            strokePath {
                moveTo(14.5f, 4f)
                horizontalLineTo(9.5f)
                lineTo(7f, 7f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, false, 2f, 9f)
                verticalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 4f, 20f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 22f, 18f)
                verticalLineTo(9f)
                arcTo(2f, 2f, 0f, false, false, 20f, 7f)
                horizontalLineTo(17f)
                close()
                moveTo(12f, 16f)
                arcTo(3f, 3f, 0f, true, false, 12f, 10f)
                arcTo(3f, 3f, 0f, true, false, 12f, 16f)
                close()
            }
        }
    }

    val Eye: ImageVector by lazy {
        lucideIcon("Eye") {
            strokePath {
                moveTo(2f, 12f)
                reflectiveCurveTo(5f, 5f, 12f, 5f)
                reflectiveCurveTo(22f, 12f, 22f, 12f)
                reflectiveCurveTo(19f, 19f, 12f, 19f)
                reflectiveCurveTo(2f, 12f, 2f, 12f)
                close()
                moveTo(12f, 15f)
                arcTo(3f, 3f, 0f, true, false, 12f, 9f)
                arcTo(3f, 3f, 0f, true, false, 12f, 15f)
                close()
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        lucideIcon("EyeOff") {
            strokePath {
                moveTo(9.88f, 9.88f)
                arcTo(3f, 3f, 0f, true, false, 14.12f, 14.12f)
                moveTo(10.73f, 5.08f)
                arcTo(10.43f, 10.43f, 0f, false, true, 12f, 5f)
                curveTo(19f, 5f, 22f, 12f, 22f, 12f)
                arcTo(13.16f, 13.16f, 0f, false, true, 19.72f, 15.17f)
                moveTo(6.61f, 6.61f)
                arcTo(13.526f, 13.526f, 0f, false, false, 2f, 12f)
                reflectiveCurveTo(5f, 19f, 12f, 19f)
                arcTo(9.74f, 9.74f, 0f, false, false, 17.39f, 17.39f)
                moveTo(2f, 2f)
                lineTo(22f, 22f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        lucideIcon("Calendar") {
            strokePath {
                moveTo(8f, 2f)
                verticalLineTo(6f)
                moveTo(16f, 2f)
                verticalLineTo(6f)
                moveTo(3f, 10f)
                horizontalLineTo(21f)
                moveTo(5f, 4f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 19f, 22f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 20f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 5f, 4f)
                close()
            }
        }
    }

    val User: ImageVector by lazy {
        lucideIcon("User") {
            strokePath {
                moveTo(19f, 21f)
                verticalLineTo(19f)
                arcTo(4f, 4f, 0f, false, false, 15f, 15f)
                horizontalLineTo(9f)
                arcTo(4f, 4f, 0f, false, false, 5f, 19f)
                verticalLineTo(21f)
                moveTo(12f, 11f)
                arcTo(4f, 4f, 0f, true, false, 12f, 3f)
                arcTo(4f, 4f, 0f, true, false, 12f, 11f)
                close()
            }
        }
    }

    val ExternalLink: ImageVector by lazy {
        lucideIcon("ExternalLink") {
            strokePath {
                moveTo(15f, 3f)
                horizontalLineTo(21f)
                verticalLineTo(9f)
                moveTo(10f, 14f)
                lineTo(21f, 3f)
                moveTo(18f, 13f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 16f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(8f)
                arcTo(2f, 2f, 0f, false, true, 5f, 6f)
                horizontalLineTo(11f)
            }
        }
    }

    val Pencil: ImageVector by lazy {
        lucideIcon("Pencil") {
            strokePath {
                moveTo(17f, 3f)
                arcTo(2.85f, 2.83f, 0f, true, true, 21f, 7f)
                lineTo(7.5f, 20.5f)
                lineTo(2f, 22f)
                lineTo(3.5f, 16.5f)
                close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        lucideIcon("Settings") {
            strokePath {
                moveTo(12.22f, 2f)
                horizontalLineTo(11.78f)
                arcTo(2f, 2f, 0f, false, false, 9.78f, 3.67f)
                lineTo(9.62f, 4.74f)
                arcTo(2f, 2f, 0f, false, true, 8.43f, 6.22f)
                lineTo(7.57f, 6.58f)
                arcTo(2f, 2f, 0f, false, true, 5.83f, 6.33f)
                lineTo(4.97f, 5.68f)
                arcTo(2f, 2f, 0f, false, false, 2.34f, 6.08f)
                lineTo(2.12f, 6.46f)
                arcTo(2f, 2f, 0f, false, false, 2.52f, 9.09f)
                lineTo(3.38f, 9.74f)
                arcTo(2f, 2f, 0f, false, true, 4.13f, 11.49f)
                verticalLineTo(12.51f)
                arcTo(2f, 2f, 0f, false, true, 3.38f, 14.26f)
                lineTo(2.52f, 14.91f)
                arcTo(2f, 2f, 0f, false, false, 2.12f, 17.54f)
                lineTo(2.34f, 17.92f)
                arcTo(2f, 2f, 0f, false, false, 4.97f, 18.32f)
                lineTo(5.83f, 17.67f)
                arcTo(2f, 2f, 0f, false, true, 7.57f, 17.42f)
                lineTo(8.43f, 17.78f)
                arcTo(2f, 2f, 0f, false, true, 9.62f, 19.26f)
                lineTo(9.78f, 20.33f)
                arcTo(2f, 2f, 0f, false, false, 11.78f, 22f)
                horizontalLineTo(12.22f)
                arcTo(2f, 2f, 0f, false, false, 14.22f, 20.33f)
                lineTo(14.38f, 19.26f)
                arcTo(2f, 2f, 0f, false, true, 15.57f, 17.78f)
                lineTo(16.43f, 17.42f)
                arcTo(2f, 2f, 0f, false, true, 18.17f, 17.67f)
                lineTo(19.03f, 18.32f)
                arcTo(2f, 2f, 0f, false, false, 21.66f, 17.92f)
                lineTo(21.88f, 17.54f)
                arcTo(2f, 2f, 0f, false, false, 21.48f, 14.91f)
                lineTo(20.62f, 14.26f)
                arcTo(2f, 2f, 0f, false, true, 19.87f, 12.51f)
                verticalLineTo(11.49f)
                arcTo(2f, 2f, 0f, false, true, 20.62f, 9.74f)
                lineTo(21.48f, 9.09f)
                arcTo(2f, 2f, 0f, false, false, 21.88f, 6.46f)
                lineTo(21.66f, 6.08f)
                arcTo(2f, 2f, 0f, false, false, 19.03f, 5.68f)
                lineTo(18.17f, 6.33f)
                arcTo(2f, 2f, 0f, false, true, 16.43f, 6.58f)
                lineTo(15.57f, 6.22f)
                arcTo(2f, 2f, 0f, false, true, 14.38f, 4.74f)
                lineTo(14.22f, 3.67f)
                arcTo(2f, 2f, 0f, false, false, 12.22f, 2f)
                close()
                moveTo(12f, 15f)
                arcTo(3f, 3f, 0f, true, false, 12f, 9f)
                arcTo(3f, 3f, 0f, true, false, 12f, 15f)
                close()
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        lucideIcon("ShieldCheck") {
            strokePath {
                moveTo(20f, 13f)
                curveTo(20f, 18f, 16.5f, 20.5f, 12.34f, 21.95f)
                arcTo(1f, 1f, 0f, false, true, 11.66f, 21.95f)
                curveTo(7.5f, 20.5f, 4f, 18f, 4f, 13f)
                verticalLineTo(6f)
                arcTo(1f, 1f, 0f, false, true, 5f, 5f)
                curveTo(7f, 5f, 9.5f, 3.8f, 11.24f, 2.28f)
                arcTo(1.17f, 1.17f, 0f, false, true, 12.76f, 2.28f)
                curveTo(14.51f, 3.81f, 17f, 5f, 19f, 5f)
                arcTo(1f, 1f, 0f, false, true, 20f, 6f)
                close()
                moveTo(9f, 12f)
                lineTo(11f, 14f)
                lineTo(15f, 10f)
            }
        }
    }

    val Info: ImageVector by lazy {
        lucideIcon("Info") {
            strokePath {
                moveTo(12f, 22f)
                arcTo(10f, 10f, 0f, true, false, 12f, 2f)
                arcTo(10f, 10f, 0f, true, false, 12f, 22f)
                close()
                moveTo(12f, 16f)
                verticalLineTo(12f)
                moveTo(12f, 8f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val Github: ImageVector by lazy {
        lucideIcon("Github") {
            strokePath {
                moveTo(15f, 22f)
                verticalLineTo(18f)
                arcTo(4.8f, 4.8f, 0f, false, false, 14f, 14.5f)
                curveTo(17f, 14.5f, 20f, 12.5f, 20f, 9f)
                arcTo(5.4f, 5.4f, 0f, false, false, 19.1f, 5.5f)
                arcTo(5.07f, 5.07f, 0f, false, false, 19.01f, 2f)
                reflectiveCurveTo(17.83f, 1.65f, 15.09f, 3.48f)
                arcTo(13.38f, 13.38f, 0f, false, false, 8.91f, 3.48f)
                curveTo(6.17f, 1.65f, 4.99f, 2f, 4.99f, 2f)
                arcTo(5.07f, 5.07f, 0f, false, false, 4.9f, 5.5f)
                arcTo(5.44f, 5.44f, 0f, false, false, 4f, 9f)
                curveTo(4f, 12.5f, 7f, 14.5f, 10f, 14.5f)
                arcTo(4.8f, 4.8f, 0f, false, false, 9f, 18f)
                verticalLineTo(22f)
                moveTo(9f, 18f)
                curveTo(4.49f, 20f, 4f, 16f, 2f, 16f)
            }
        }
    }
}
