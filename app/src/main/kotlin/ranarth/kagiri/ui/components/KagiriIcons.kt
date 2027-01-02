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

    val Star: ImageVector by lazy {
        strokeIcon("Star") {
            stroke(this) {
                moveTo(12f, 3f)
                lineTo(14.7f, 8.6f)
                lineTo(20.8f, 9.3f)
                lineTo(16.3f, 13.5f)
                lineTo(17.6f, 19.5f)
                lineTo(12f, 16.4f)
                lineTo(6.4f, 19.5f)
                lineTo(7.7f, 13.5f)
                lineTo(3.2f, 9.3f)
                lineTo(9.3f, 8.6f)
                close()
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

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            stroke(this) {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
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

    val CheckCircle: ImageVector by lazy {
        strokeIcon("CheckCircle") {
            stroke(this) {
                moveTo(21f, 12f); arcTo(9f, 9f, 0f, true, true, 3f, 12f)
                moveTo(3f, 12f); arcTo(9f, 9f, 0f, true, true, 21f, 12f)
                moveTo(8.5f, 12.5f); lineTo(11f, 15f); lineTo(15.5f, 9.5f)
            }
        }
    }

    val MinusCircle: ImageVector by lazy {
        strokeIcon("MinusCircle") {
            stroke(this) {
                moveTo(21f, 12f); arcTo(9f, 9f, 0f, true, true, 3f, 12f)
                moveTo(3f, 12f); arcTo(9f, 9f, 0f, true, true, 21f, 12f)
                moveTo(8f, 12f); lineTo(16f, 12f)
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

    val Upload: ImageVector by lazy {
        strokeIcon("Upload") {
            stroke(this) {
                moveTo(12f, 16f)
                lineTo(12f, 4f)
                moveTo(6f, 10f)
                lineTo(12f, 4f)
                lineTo(18f, 10f)
                moveTo(4f, 20f)
                lineTo(20f, 20f)
            }
        }
    }

    val Pencil: ImageVector by lazy {
        strokeIcon("Pencil") {
            stroke(this) {
                moveTo(4f, 20f)
                lineTo(5f, 16f)
                lineTo(16.5f, 4.5f)
                lineTo(19.5f, 7.5f)
                lineTo(8f, 19f)
                close()
                moveTo(14.5f, 6.5f)
                lineTo(17.5f, 9.5f)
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

    val Sparkles: ImageVector by lazy {
        strokeIcon("Sparkles") {
            stroke(this) {
                moveTo(12f, 3f); lineTo(13.8f, 8.2f); lineTo(19f, 10f); lineTo(13.8f, 11.8f)
                lineTo(12f, 17f); lineTo(10.2f, 11.8f); lineTo(5f, 10f); lineTo(10.2f, 8.2f); close()
                moveTo(19f, 16f); lineTo(19.01f, 16f)
                moveTo(5f, 19f); lineTo(5.01f, 19f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            stroke(this) {
                moveTo(20f, 12f); arcTo(8f, 8f, 0f, true, true, 12f, 4f)
                moveTo(12f, 4f); arcTo(8f, 8f, 0f, true, true, 4f, 12f)
                moveTo(4f, 12f); arcTo(8f, 8f, 0f, true, true, 12f, 20f)
                moveTo(12f, 20f); arcTo(8f, 8f, 0f, true, true, 20f, 12f)
                moveTo(20f, 4f); lineTo(20f, 9f); lineTo(15f, 9f)
            }
        }
    }

    val Link: ImageVector by lazy {
        strokeIcon("Link") {
            stroke(this) {
                moveTo(10f, 14f); lineTo(14f, 10f)
                moveTo(11f, 6f); lineTo(13f, 4f); arcTo(4.24f, 4.24f, 0f, false, true, 19f, 10f)
                lineTo(17f, 12f)
                moveTo(13f, 18f); lineTo(11f, 20f); arcTo(4.24f, 4.24f, 0f, false, true, 5f, 14f)
                lineTo(7f, 12f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        strokeIcon("Bell") {
            stroke(this) {
                moveTo(6f, 16f); lineTo(18f, 16f)
                moveTo(7f, 16f); lineTo(7f, 10f); arcTo(5f, 5f, 0f, true, true, 17f, 10f); lineTo(17f, 16f)
                moveTo(10f, 20f); arcTo(2f, 2f, 0f, false, false, 14f, 20f)
            }
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info") {
            stroke(this) {
                moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
                moveTo(12f, 11f); lineTo(12f, 16f)
                moveTo(12f, 8f); lineTo(12.01f, 8f)
            }
        }
    }

    val Database: ImageVector by lazy {
        strokeIcon("Database") {
            stroke(this) {
                moveTo(5f, 5f); arcTo(7f, 3f, 0f, true, true, 19f, 5f)
                moveTo(5f, 5f); lineTo(5f, 19f); arcTo(7f, 3f, 0f, false, false, 19f, 19f); lineTo(19f, 5f)
                moveTo(5f, 12f); arcTo(7f, 3f, 0f, false, false, 19f, 12f)
            }
        }
    }

    val Minus: ImageVector by lazy {
        strokeIcon("Minus") {
            stroke(this) { moveTo(5f, 12f); lineTo(19f, 12f) }
        }
    }

    val Extensions: ImageVector by lazy {
        strokeIcon("Extensions") {
            stroke(this) {
                moveTo(9f, 3f); lineTo(15f, 3f); lineTo(15f, 7f); lineTo(21f, 7f)
                lineTo(21f, 15f); lineTo(17f, 15f); lineTo(17f, 21f); lineTo(9f, 21f)
                lineTo(9f, 17f); lineTo(3f, 17f); lineTo(3f, 9f); lineTo(9f, 9f); close()
            }
        }
    }

    val Play: ImageVector by lazy {
        strokeIcon("Play") {
            stroke(this) {
                moveTo(7f, 4.5f)
                lineTo(19f, 12f)
                lineTo(7f, 19.5f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        strokeIcon("Pause") {
            stroke(this) {
                moveTo(8f, 5f)
                lineTo(8f, 19f)
                moveTo(16f, 5f)
                lineTo(16f, 19f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        strokeIcon("Bookmark") {
            stroke(this) {
                moveTo(6f, 3.5f)
                lineTo(18f, 3.5f)
                lineTo(18f, 20.5f)
                lineTo(12f, 16f)
                lineTo(6f, 20.5f)
                close()
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown") {
            stroke(this) {
                moveTo(5f, 9f)
                lineTo(12f, 16f)
                lineTo(19f, 9f)
            }
        }
    }

    val ArrowUpDown: ImageVector by lazy {
        strokeIcon("ArrowUpDown") {
            stroke(this) {
                moveTo(21f, 16f)
                lineTo(17f, 20f)
                lineTo(13f, 16f)
                moveTo(17f, 20f)
                lineTo(17f, 4f)
                moveTo(3f, 8f)
                lineTo(7f, 4f)
                lineTo(11f, 8f)
                moveTo(7f, 4f)
                lineTo(7f, 20f)
            }
        }
    }

    val FolderInput: ImageVector by lazy {
        strokeIcon("FolderInput") {
            stroke(this) {
                moveTo(3f, 7f)
                lineTo(9f, 7f)
                lineTo(11f, 9.5f)
                lineTo(21f, 9.5f)
                lineTo(21f, 19f)
                lineTo(3f, 19f)
                close()
                moveTo(9f, 14.5f)
                lineTo(15f, 14.5f)
                moveTo(13f, 12.5f)
                lineTo(15f, 14.5f)
                lineTo(13f, 16.5f)
            }
        }
    }

    val FolderPlus: ImageVector by lazy {
        strokeIcon("FolderPlus") {
            stroke(this) {
                moveTo(3f, 7f)
                lineTo(9f, 7f)
                lineTo(11f, 9.5f)
                lineTo(21f, 9.5f)
                lineTo(21f, 19f)
                lineTo(3f, 19f)
                close()
                moveTo(12f, 12f)
                lineTo(12f, 17f)
                moveTo(9.5f, 14.5f)
                lineTo(14.5f, 14.5f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        strokeIcon("Eye") {
            stroke(this) {
                moveTo(2.5f, 12f)
                curveTo(6f, 5.5f, 6f, 5.5f, 12f, 5.5f)
                curveTo(18f, 5.5f, 18f, 5.5f, 21.5f, 12f)
                curveTo(18f, 18.5f, 18f, 18.5f, 12f, 18.5f)
                curveTo(6f, 18.5f, 6f, 18.5f, 2.5f, 12f)
                close()
                moveTo(15f, 12f)
                arcTo(3f, 3f, 0f, true, true, 9f, 12f)
                arcTo(3f, 3f, 0f, true, true, 15f, 12f)
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        strokeIcon("EyeOff") {
            stroke(this) {
                moveTo(3f, 3f)
                lineTo(21f, 21f)
                moveTo(9.9f, 6f)
                curveTo(11f, 5.6f, 11f, 5.6f, 12f, 5.6f)
                curveTo(18f, 5.6f, 18f, 5.6f, 21.5f, 12f)
                curveTo(19.8f, 15.2f, 17.3f, 17.2f, 14.3f, 18f)
                moveTo(6.6f, 6.7f)
                curveTo(4.4f, 8.2f, 2.8f, 10.2f, 2.5f, 12f)
                curveTo(6f, 18.4f, 6f, 18.4f, 12f, 18.4f)
                curveTo(13f, 18.4f, 13.9f, 18.2f, 14.8f, 17.9f)
                moveTo(9.9f, 9.9f)
                arcTo(3f, 3f, 0f, true, false, 14.1f, 14.1f)
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        strokeIcon("ArrowRight") {
            stroke(this) {
                moveTo(5f, 12f); lineTo(19f, 12f)
                moveTo(13f, 6f); lineTo(19f, 12f); lineTo(13f, 18f)
            }
        }
    }

    val Bug: ImageVector by lazy {
        strokeIcon("Bug") {
            stroke(this) {
                moveTo(8f, 8f); lineTo(16f, 8f); lineTo(16f, 17f)
                arcTo(4f, 4f, 0f, false, true, 8f, 17f); close()
                moveTo(9f, 8f); curveTo(9f, 5f, 15f, 5f, 15f, 8f)
                moveTo(12f, 8f); lineTo(12f, 20f)
                moveTo(8f, 12f); lineTo(4f, 10f)
                moveTo(8f, 16f); lineTo(4f, 18f)
                moveTo(16f, 12f); lineTo(20f, 10f)
                moveTo(16f, 16f); lineTo(20f, 18f)
            }
        }
    }

    val FileText: ImageVector by lazy {
        strokeIcon("FileText") {
            stroke(this) {
                moveTo(6f, 3f); lineTo(15f, 3f); lineTo(19f, 7f); lineTo(19f, 21f)
                lineTo(6f, 21f); close()
                moveTo(15f, 3f); lineTo(15f, 7f); lineTo(19f, 7f)
                moveTo(9f, 12f); lineTo(16f, 12f)
                moveTo(9f, 16f); lineTo(16f, 16f)
            }
        }
    }
    val Funnel: ImageVector by lazy {
        strokeIcon("Funnel") {
            stroke(this) {
                moveTo(3.5f, 4.5f)
                lineTo(20.5f, 4.5f)
                lineTo(14.2f, 12.2f)
                lineTo(14.2f, 19.5f)
                lineTo(9.8f, 21f)
                lineTo(9.8f, 12.2f)
                close()
            }
        }
    }

    val SlidersHorizontal: ImageVector by lazy {
        strokeIcon("SlidersHorizontal") {
            stroke(this) {
                moveTo(4f, 7f); lineTo(10f, 7f)
                moveTo(14f, 7f); lineTo(20f, 7f)
                moveTo(12f, 4.5f); lineTo(12f, 9.5f)
                moveTo(4f, 17f); lineTo(8f, 17f)
                moveTo(12f, 17f); lineTo(20f, 17f)
                moveTo(10f, 14.5f); lineTo(10f, 19.5f)
            }
        }
    }

    val MoreVertical: ImageVector by lazy {
        strokeIcon("MoreVertical") {
            stroke(this) {
                moveTo(12f, 5f); lineTo(12.01f, 5f)
                moveTo(12f, 12f); lineTo(12.01f, 12f)
                moveTo(12f, 19f); lineTo(12.01f, 19f)
            }
        }
    }

    val ArrowLeftRight: ImageVector by lazy {
        strokeIcon("ArrowLeftRight") {
            stroke(this) {
                moveTo(8f, 7f)
                lineTo(4f, 7f)
                moveTo(6f, 4f)
                lineTo(3f, 7f)
                lineTo(6f, 10f)
                moveTo(3f, 7f)
                lineTo(21f, 7f)
                moveTo(16f, 17f)
                lineTo(20f, 17f)
                moveTo(18f, 14f)
                lineTo(21f, 17f)
                lineTo(18f, 20f)
                moveTo(21f, 17f)
                lineTo(3f, 17f)
            }
        }
    }

    val Code: ImageVector by lazy {
        strokeIcon("Code") {
            stroke(this) {
                moveTo(8f, 7f); lineTo(3f, 12f); lineTo(8f, 17f)
                moveTo(16f, 7f); lineTo(21f, 12f); lineTo(16f, 17f)
                moveTo(13.5f, 4f); lineTo(10.5f, 20f)
            }
        }
    }
    val Folder: ImageVector by lazy {
        strokeIcon("Folder") { stroke(this) {
            moveTo(3f, 7f); lineTo(9f, 7f); lineTo(11f, 9f); lineTo(21f, 9f)
            lineTo(21f, 19f); lineTo(3f, 19f); close()
        } }
    }

    val Ghost: ImageVector by lazy {
        strokeIcon("Ghost") { stroke(this) {
            moveTo(5f, 20f); lineTo(5f, 11f)
            curveTo(5f, 6f, 8f, 3f, 12f, 3f)
            curveTo(16f, 3f, 19f, 6f, 19f, 11f); lineTo(19f, 20f)
            lineTo(16f, 17.5f); lineTo(13.5f, 20f); lineTo(11f, 17.5f)
            lineTo(8.5f, 20f); close()
            moveTo(9.5f, 11f); lineTo(9.51f, 11f)
            moveTo(14.5f, 11f); lineTo(14.51f, 11f)
        } }
    }

    val Swords: ImageVector by lazy {
        strokeIcon("Swords") { stroke(this) {
            moveTo(5f, 3f); lineTo(16f, 14f); moveTo(19f, 3f); lineTo(8f, 14f)
            moveTo(14f, 16f); lineTo(19f, 21f); moveTo(10f, 16f); lineTo(5f, 21f)
            moveTo(15f, 19f); lineTo(19f, 15f); moveTo(9f, 19f); lineTo(5f, 15f)
        } }
    }

    val Flame: ImageVector by lazy {
        strokeIcon("Flame") { stroke(this) {
            moveTo(12f, 3f)
            curveTo(13f, 7f, 18f, 9f, 18f, 14f)
            curveTo(18f, 18f, 15.5f, 21f, 12f, 21f)
            curveTo(8.5f, 21f, 6f, 18f, 6f, 14.5f)
            curveTo(6f, 11f, 8f, 9f, 9.5f, 7f)
            curveTo(10f, 9f, 11f, 10f, 12f, 10f)
            curveTo(11.5f, 7.5f, 11.5f, 5f, 12f, 3f)
        } }
    }

    val Rss: ImageVector by lazy {
        strokeIcon("Rss") { stroke(this) {
            moveTo(5f, 19f); lineTo(5.01f, 19f)
            moveTo(4f, 11f); curveTo(9f, 11f, 13f, 15f, 13f, 20f)
            moveTo(4f, 4f); curveTo(13f, 4f, 20f, 11f, 20f, 20f)
        } }
    }

    val Feather: ImageVector by lazy {
        strokeIcon("Feather") { stroke(this) {
            moveTo(20f, 4f)
            curveTo(14f, 4f, 7f, 9f, 5f, 16f); lineTo(4f, 20f); lineTo(8f, 19f)
            curveTo(15f, 17f, 20f, 10f, 20f, 4f); close()
            moveTo(4f, 20f); curveTo(8f, 15f, 13f, 10f, 18f, 6f)
        } }
    }
}
