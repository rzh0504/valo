package com.rzh.valo.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 轻量内置矢量图标集（Material 24dp 路径），由 [ValoSymbolResolver] 统一映射给 Glasmio 的 `SfIcon`。
 */
object ValoIcons {

    val ExitToApp: ImageVector by lazy {
        materialIcon("ExitToApp", autoMirror = true) {
            add("M10.79,16.29c0.39,0.39 1.02,0.39 1.41,0l3.59,-3.59c0.39,-0.39 0.39,-1.02 0,-1.41L12.2,7.7c-0.39,-0.39 -1.02,-0.39 -1.41,0c-0.39,0.39 -0.39,1.02 0,1.41L12.67,11H4c-0.55,0 -1,0.45 -1,1s0.45,1 1,1h8.67l-1.88,1.88C10.4,15.27 10.4,15.9 10.79,16.29zM19,3H5C3.89,3 3,3.9 3,5v3c0,0.55 0.45,1 1,1s1,-0.45 1,-1V6c0,-0.55 0.45,-1 1,-1h12c0.55,0 1,0.45 1,1v12c0,0.55 -0.45,1 -1,1H6c-0.55,0 -1,-0.45 -1,-1v-2c0,-0.55 -0.45,-1 -1,-1s-1,0.45 -1,1v3c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3z")
        }
    }

    val Today: ImageVector by lazy {
        materialIcon("Today") {
            add("M19,3h-1V2c0,-0.55 -0.45,-1 -1,-1s-1,0.45 -1,1v1H8V2c0,-0.55 -0.45,-1 -1,-1S6,1.45 6,2v1H5C3.89,3 3,3.9 3,5v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM18,19H6c-0.55,0 -1,-0.45 -1,-1V8h14v10C19,18.55 18.55,19 18,19zM8,10h3c0.55,0 1,0.45 1,1v3c0,0.55 -0.45,1 -1,1H8c-0.55,0 -1,-0.45 -1,-1v-3C7,10.45 7.45,10 8,10z")
        }
    }

    val CalendarMonth: ImageVector by lazy {
        materialIcon("CalendarMonth") {
            add("M19,4h-1V3c0,-0.55 -0.45,-1 -1,-1s-1,0.45 -1,1v1H8V3c0,-0.55 -0.45,-1 -1,-1S6,2.45 6,3v1H5C3.89,4 3.01,4.9 3.01,6L3,20c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM19,20H5V10h14V20zM9,14H7v-2h2V14zM13,14h-2v-2h2V14zM17,14h-2v-2h2V14zM9,18H7v-2h2V18zM13,18h-2v-2h2V18zM17,18h-2v-2h2V18z")
        }
    }

    val EmojiEvents: ImageVector by lazy {
        materialIcon("EmojiEvents") {
            add("M19,5h-2V4c0,-0.55 -0.45,-1 -1,-1H8C7.45,3 7,3.45 7,4v1H5C3.9,5 3,5.9 3,7v1c0,2.55 1.92,4.63 4.39,4.94c0.63,1.5 1.98,2.63 3.61,2.96V19H8c-0.55,0 -1,0.45 -1,1s0.45,1 1,1h8c0.55,0 1,-0.45 1,-1s-0.45,-1 -1,-1h-3v-3.1c1.63,-0.33 2.98,-1.46 3.61,-2.96C19.08,12.63 21,10.55 21,8V7C21,5.9 20.1,5 19,5zM5,8V7h2v3.82C5.84,10.4 5,9.3 5,8zM19,8c0,1.3 -0.84,2.4 -2,2.82V7h2V8z")
        }
    }

    val Settings: ImageVector by lazy {
        materialIcon("Settings") {
            add("M19.5,12c0,-0.23 -0.01,-0.45 -0.03,-0.68l1.86,-1.41c0.4,-0.3 0.51,-0.86 0.26,-1.3l-1.87,-3.23c-0.25,-0.44 -0.79,-0.62 -1.25,-0.42l-2.15,0.91c-0.37,-0.26 -0.76,-0.49 -1.17,-0.68l-0.29,-2.31C14.8,2.38 14.37,2 13.87,2h-3.73C9.63,2 9.2,2.38 9.14,2.88L8.85,5.19c-0.41,0.19 -0.8,0.42 -1.17,0.68L5.53,4.96c-0.46,-0.2 -1,-0.02 -1.25,0.42L2.41,8.62c-0.25,0.44 -0.14,0.99 0.26,1.3l1.86,1.41C4.51,11.55 4.5,11.77 4.5,12s0.01,0.45 0.03,0.68l-1.86,1.41c-0.4,0.3 -0.51,0.86 -0.26,1.3l1.87,3.23c0.25,0.44 0.79,0.62 1.25,0.42l2.15,-0.91c0.37,0.26 0.76,0.49 1.17,0.68l0.29,2.31C9.2,21.62 9.63,22 10.13,22h3.73c0.5,0 0.93,-0.38 0.99,-0.88l0.29,-2.31c0.41,-0.19 0.8,-0.42 1.17,-0.68l2.15,0.91c0.46,0.2 1,0.02 1.25,-0.42l1.87,-3.23c0.25,-0.44 0.14,-0.99 -0.26,-1.3l-1.86,-1.41C19.49,12.45 19.5,12.23 19.5,12zM12.04,15.5c-1.93,0 -3.5,-1.57 -3.5,-3.5s1.57,-3.5 3.5,-3.5s3.5,1.57 3.5,3.5S13.97,15.5 12.04,15.5z")
        }
    }

    val ChevronLeft: ImageVector by lazy {
        materialIcon("ChevronLeft") {
            add("M15.41,7.41L14,6l-6,6 6,6 1.41,-1.41L10.83,12z")
        }
    }

    val ChevronRight: ImageVector by lazy {
        materialIcon("ChevronRight") {
            add("M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z")
        }
    }

    val ChevronUp: ImageVector by lazy {
        materialIcon("ChevronUp") {
            add("M7.41,15.41L12,10.83l4.59,4.58L18,14l-6,-6 -6,6z")
        }
    }

    val ChevronDown: ImageVector by lazy {
        materialIcon("ChevronDown") {
            add("M7.41,8.59L12,13.17l4.59,-4.58L18,10l-6,6 -6,-6 1.41,-1.41z")
        }
    }

    val UnfoldMore: ImageVector by lazy {
        materialIcon("UnfoldMore") {
            add("M12,5.83L15.17,9l1.41,-1.41L12,3 7.41,7.59 8.83,9 12,5.83zM12,18.17L8.83,15l-1.41,1.41L12,21l4.59,-4.59L15.17,15 12,18.17z")
        }
    }

    val Close: ImageVector by lazy {
        materialIcon("Close") {
            add("M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z")
        }
    }

    val Check: ImageVector by lazy {
        materialIcon("Check") {
            add("M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z")
        }
    }

    val CheckCircle: ImageVector by lazy {
        materialIcon("CheckCircle") {
            add("M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM10,17l-5,-5 1.41,-1.41L10,14.17l7.59,-7.59L19,8l-9,9z")
        }
    }

    val CircleOutlined: ImageVector by lazy {
        materialIcon("CircleOutlined") {
            add("M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z")
        }
    }

    val FilterList: ImageVector by lazy {
        materialIcon("FilterList") {
            add("M10,18h4v-2h-4v2zM3,6v2h18V6H3zM6,13h12v-2H6v2z")
        }
    }

    val Search: ImageVector by lazy {
        materialIcon("Search") {
            add("M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z")
        }
    }

    /** 定位到今天（靶心定位图标，与日历网格区分） */
    val LocateToday: ImageVector by lazy {
        materialIcon("LocateToday") {
            add("M12,8c-2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4 -1.79,-4 -4,-4zM20.94,11c-0.46,-4.17 -3.77,-7.48 -7.94,-7.94V1h-2v2.06C6.83,3.52 3.52,6.83 3.06,11H1v2h2.06c0.46,4.17 3.77,7.48 7.94,7.94V23h2v-2.06c4.17,-0.46 7.48,-3.77 7.94,-7.94H23v-2h-2.06zM12,19c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z")
        }
    }

    /** 返回近期（回退箭头） */
    val ReturnToRecent: ImageVector by lazy {
        materialIcon("ReturnToRecent", autoMirror = true) {
            add("M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88 3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z")
        }
    }

    /** 更多（横向三点） */
    val MoreHoriz: ImageVector by lazy {
        materialIcon("MoreHoriz") {
            add("M6,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM18,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z")
        }
    }

    /** 日历头部月份切换用：同一 Material chevron 放大到网格约 80%，弥补 24dp 网格的留白 */
    val ChevronLeftLarge: ImageVector by lazy {
        materialIcon("ChevronLeftLarge") {
            add("M15.41,7.41L14,6l-6,6 6,6 1.41,-1.41L10.83,12z", scale = 1.6f)
        }
    }

    val ChevronRightLarge: ImageVector by lazy {
        materialIcon("ChevronRightLarge") {
            add("M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z", scale = 1.6f)
        }
    }

    val ChevronDownLarge: ImageVector by lazy {
        materialIcon("ChevronDownLarge") {
            add("M7.41,8.59L12,13.17l4.59,-4.58L18,10l-6,6 -6,-6 1.41,-1.41z", scale = 1.6f)
        }
    }

    private fun materialIcon(
        name: String,
        autoMirror: Boolean = false,
        block: IconBuilder.() -> Unit,
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = "ValoIcons.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror,
        )
        IconBuilder(builder).block()
        return builder.build()
    }

    private class IconBuilder(private val builder: ImageVector.Builder) {
        fun add(pathData: String, scale: Float = 1f) {
            if (scale != 1f) {
                builder.addGroup("", 0f, 12f, 12f, scale, scale, 0f, 0f, emptyList())
            }
            builder.addPath(
                pathData = addPathNodes(pathData),
                fill = SolidColor(Color.Black),
            )
            if (scale != 1f) {
                builder.clearGroup()
            }
        }
    }
}
