package ranarth.kagiri.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object KagiriIcons {
    private fun strokeIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun stroke(
        builder: ImageVector.Builder,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) {
        builder.path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    val Home: ImageVector by lazy {
        strokeIcon("Home") {
            stroke(this) {
                moveTo(3f, 10.5f)
                lineTo(12f, 3f)
                lineTo(21f, 10.5f)
                moveTo(5f, 9.5f)
                lineTo(5f, 20f)
                lineTo(19f, 20f)
                lineTo(19f, 9.5f)
            }
        }
    }

    val Library: ImageVector by lazy {
        strokeIcon("Library") {
            stroke(this) {
                moveTo(4f, 3f)
                lineTo(4f, 21f)
                moveTo(9f, 3f)
                lineTo(9f, 21f)
                moveTo(13.5f, 4f)
                lineTo(18.5f, 20f)
                moveTo(2f, 21f)
                lineTo(22f, 21f)
            }
        }
    }

    val Compass: ImageVector by lazy {
        strokeIcon("Compass") {
            stroke(this) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
                moveTo(16f, 8f)
                lineTo(14f, 14f)
                lineTo(8f, 16f)
                lineTo(10f, 10f)
                close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            stroke(this) {
                moveTo(3f, 6f)
                lineTo(9f, 6f)
                moveTo(15f, 6f)
                lineTo(21f, 6f)
                moveTo(12f, 3.8f)
                arcTo(2.2f, 2.2f, 0f, true, true, 11.99f, 3.8f)
                moveTo(3f, 12f)
                lineTo(5f, 12f)
                moveTo(11f, 12f)
                lineTo(21f, 12f)
                moveTo(8f, 9.8f)
                arcTo(2.2f, 2.2f, 0f, true, true, 7.99f, 9.8f)
                moveTo(3f, 18f)
                lineTo(13f, 18f)
                moveTo(19f, 18f)
                lineTo(21f, 18f)
                moveTo(16f, 15.8f)
                arcTo(2.2f, 2.2f, 0f, true, true, 15.99f, 15.8f)
            }
        }
    }

    val Tracker: ImageVector by lazy {
        strokeIcon("Tracker") {
            stroke(this) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
                moveTo(12f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, true, true, 11.99f, 7.5f)
                moveTo(12f, 12f)
                lineTo(12.01f, 12f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon("ArrowBack") {
            stroke(this) {
                moveTo(19f, 12f)
                lineTo(5f, 12f)
                moveTo(12f, 19f)
                lineTo(5f, 12f)
                lineTo(12f, 5f)
            }
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            stroke(this) {
                moveTo(11f, 4f)
                arcTo(7f, 7f, 0f, true, true, 10.99f, 4f)
                moveTo(20f, 20f)
                lineTo(16.2f, 16.2f)
            }
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            stroke(this) {
                moveTo(12f, 4f)
                lineTo(12f, 15f)
                moveTo(7f, 10f)
                lineTo(12f, 15f)
                lineTo(17f, 10f)
                moveTo(4f, 19f)
                lineTo(20f, 19f)
            }
        }
    }

    val Globe: ImageVector by lazy {
        strokeIcon("Globe") {
            stroke(this) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
                moveTo(3f, 12f)
                lineTo(21f, 12f)
                moveTo(12f, 3f)
                curveTo(15f, 6f, 15f, 18f, 12f, 21f)
                moveTo(12f, 3f)
                curveTo(9f, 6f, 9f, 18f, 12f, 21f)
            }
        }
    }

    val BookOpen: ImageVector by lazy {
        strokeIcon("BookOpen") {
            stroke(this) {
                moveTo(2f, 5f)
                lineTo(9f, 5f)
                curveTo(11f, 5f, 12f, 6.5f, 12f, 8f)
                lineTo(12f, 20f)
                curveTo(11f, 18.5f, 9.5f, 18f, 8f, 18f)
                lineTo(2f, 18f)
                close()
                moveTo(22f, 5f)
                lineTo(15f, 5f)
                curveTo(13f, 5f, 12f, 6.5f, 12f, 8f)
                lineTo(12f, 20f)
                curveTo(13f, 18.5f, 14.5f, 18f, 16f, 18f)
                lineTo(22f, 18f)
                close()
            }
        }
    }

    val Translate: ImageVector by lazy {
        strokeIcon("Translate") {
            stroke(this) {
                moveTo(4f, 6f)
                lineTo(14f, 6f)
                moveTo(9f, 4f)
                lineTo(9f, 6f)
                moveTo(6f, 6f)
                curveTo(6f, 10f, 8f, 13f, 12f, 15f)
                moveTo(12f, 6f)
                curveTo(11f, 10f, 8.5f, 13f, 5f, 15f)
                moveTo(13f, 20f)
                lineTo(16.5f, 11f)
                lineTo(20f, 20f)
                moveTo(14.3f, 17f)
                lineTo(18.7f, 17f)
            }
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            stroke(this) {
                moveTo(5f, 13f)
                lineTo(10f, 18f)
                lineTo(19f, 6f)
            }
        }
    }

    val ArrowUp: ImageVector by lazy {
        strokeIcon("ArrowUp") {
            stroke(this) {
                moveTo(12f, 19f)
                lineTo(12f, 5f)
                moveTo(6f, 11f)
                lineTo(12f, 5f)
                lineTo(18f, 11f)
            }
        }
    }

    val ArrowDown: ImageVector by lazy {
        strokeIcon("ArrowDown") {
            stroke(this) {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
                moveTo(6f, 13f)
                lineTo(12f, 19f)
                lineTo(18f, 13f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            stroke(this) {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
                moveTo(5f, 12f)
                lineTo(19f, 12f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            stroke(this) {
                moveTo(4f, 7f)
                lineTo(20f, 7f)
                moveTo(9f, 4f)
                lineTo(15f, 4f)
                moveTo(6f, 7f)
                lineTo(7f, 20f)
                lineTo(17f, 20f)
                lineTo(18f, 7f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            stroke(this) {
                moveTo(9f, 6f)
                lineTo(15f, 12f)
                lineTo(9f, 18f)
            }
        }
    }
}
