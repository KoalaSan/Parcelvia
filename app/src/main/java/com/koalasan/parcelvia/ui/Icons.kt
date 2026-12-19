package com.koalasan.parcelvia.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Iconos propios de Parcelvia: trazados originales, un solo estilo
 * (trazo redondeado de 1.9 sobre lienzo 24, esquinas suaves).
 * El tinte lo pone el tema en cada uso; sin emojis como iconos.
 */
object PIcons {
    private fun icon(name: String, path: String, filled: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = if (filled) null else SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    val Home: ImageVector = icon("Home", "M4 11 L12 4 L20 11 M6.5 9.5 V20 H17.5 V9.5 M10 20 V15 H14 V20")
    val Parcel: ImageVector = icon("Parcel", "M12 3 L20 7.5 V16.5 L12 21 L4 16.5 V7.5 Z M4 7.5 L12 12 L20 7.5 M12 12 V21")
    val Calendar: ImageVector = icon("Calendar", "M5 6.5 H19 V20 H5 Z M5 10.5 H19 M8.5 3.5 V7.5 M15.5 3.5 V7.5 M8.5 14.5 h0.1 M12 14.5 h0.1 M15.5 14.5 h0.1")
    val Sliders: ImageVector = icon("Sliders", "M4 7 H13 M17.5 7 H20 M4 12 H7.5 M12 12 H20 M4 17 H15 M19.5 17 H20 M13.0 7 a2.2 2.2 0 1 0 4.4 0 a2.2 2.2 0 1 0 -4.4 0 M7.499999999999999 12 a2.2 2.2 0 1 0 4.4 0 a2.2 2.2 0 1 0 -4.4 0 M15.0 17 a2.2 2.2 0 1 0 4.4 0 a2.2 2.2 0 1 0 -4.4 0")
    val Search: ImageVector = icon("Search", "M4.5 11 a6.5 6.5 0 1 0 13.0 0 a6.5 6.5 0 1 0 -13.0 0 M16 16 L20.5 20.5")
    val Add: ImageVector = icon("Add", "M12 5 V19 M5 12 H19")
    val Close: ImageVector = icon("Close", "M6 6 L18 18 M18 6 L6 18")
    val Edit: ImageVector = icon("Edit", "M5 19 L6.2 15 L16.5 4.7 L19.3 7.5 L9 17.8 Z M14.5 6.7 L17.3 9.5")
    val Paste: ImageVector = icon("Paste", "M7 5.5 H17 V20.5 H7 Z M9.5 3.5 H14.5 V7 H9.5 Z M10 12 H14 M10 15.5 H14")
    val Scan: ImageVector = icon("Scan", "M4 9 V4.5 H8.5 M15.5 4.5 H20 V9 M20 15 V19.5 H15.5 M8.5 19.5 H4 V15 M4.5 12 H19.5")
    val Back: ImageVector = icon("Back", "M14.5 5 L7.5 12 L14.5 19")
    val Star: ImageVector = icon("Star", "M12 4 L14.6 9.4 L20.5 10.1 L16.1 14.1 L17.4 20 L12 17 L6.6 20 L7.9 14.1 L3.5 10.1 L9.4 9.4 Z")
    val Refresh: ImageVector = icon("Refresh", "M19.5 12 a7.5 7.5 0 1 1 -2.2 -5.3 M19.8 3.8 V8.2 H15.4")
    val Share: ImageVector = icon("Share", "M12 15 V4.5 M8.2 7.8 L12 4 L15.8 7.8 M5 12.5 V20 H19 V12.5")
    val CheckCircle: ImageVector = icon("CheckCircle", "M3.5 12 a8.5 8.5 0 1 0 17.0 0 a8.5 8.5 0 1 0 -17.0 0 M8.5 12.5 L11 15 L15.5 9.5")
    val Check: ImageVector = icon("Check", "M5 12.5 L10 17.5 L19 7")
    val Photo: ImageVector = icon("Photo", "M4 5.5 H20 V18.5 H4 Z M7.2 10 a1.8 1.8 0 1 0 3.6 0 a1.8 1.8 0 1 0 -3.6 0 M4 17 L10 12 L14 15.5 L17 13 L20 16")
    val Up: ImageVector = icon("Up", "M6 14.5 L12 8.5 L18 14.5")
    val Down: ImageVector = icon("Down", "M6 9.5 L12 15.5 L18 9.5")
    val External: ImageVector = icon("External", "M10 5 H5 V19 H19 V14 M14 5 H19 V10 M19 5 L11.5 12.5")
    val Archive: ImageVector = icon("Archive", "M4 5 H20 V9 H4 Z M6 9 V19.5 H18 V9 M10 13.5 H14")
    val Truck: ImageVector = icon("Truck", "M3 7 H13.5 V16.5 H3 Z M13.5 10.5 H17.5 L20.5 13.8 V16.5 H13.5 M5.1 17.8 a1.9 1.9 0 1 0 3.8 0 a1.9 1.9 0 1 0 -3.8 0 M14.9 17.8 a1.9 1.9 0 1 0 3.8 0 a1.9 1.9 0 1 0 -3.8 0")
    val Pin: ImageVector = icon("Pin", "M12 21 C12 21 5.5 15.3 5.5 10 a6.5 6.5 0 1 1 13 0 C18.5 15.3 12 21 12 21 Z M9.7 10 a2.3 2.3 0 1 0 4.6 0 a2.3 2.3 0 1 0 -4.6 0")
    val Bell: ImageVector = icon("Bell", "M6.5 16 V10.5 a5.5 5.5 0 1 1 11 0 V16 L19 19 H5 Z M10 21 a2.3 2.3 0 0 0 4 0")
    val Palette: ImageVector = icon("Palette", "M3.5 12 a8.5 8.5 0 1 0 17.0 0 a8.5 8.5 0 1 0 -17.0 0 M7.4 10 a1.1 1.1 0 1 0 2.2 0 a1.1 1.1 0 1 0 -2.2 0 M10.9 7.5 a1.1 1.1 0 1 0 2.2 0 a1.1 1.1 0 1 0 -2.2 0 M14.4 10 a1.1 1.1 0 1 0 2.2 0 a1.1 1.1 0 1 0 -2.2 0 M12 20.5 C10 18.5 13 16.5 15.5 16.8")
    val Person: ImageVector = icon("Person", "M8.2 8.5 a3.8 3.8 0 1 0 7.6 0 a3.8 3.8 0 1 0 -7.6 0 M5 20 C6.2 16.3 17.8 16.3 19 20")
    val Warning: ImageVector = icon("Warning", "M12 4.5 L20.8 19.5 H3.2 Z M12 10.5 V14.5 M12 17.2 h0.1")
    val Clock: ImageVector = icon("Clock", "M3.5 12 a8.5 8.5 0 1 0 17.0 0 a8.5 8.5 0 1 0 -17.0 0 M12 7.5 V12 L15.5 14")
    val Info: ImageVector = icon("Info", "M3.5 12 a8.5 8.5 0 1 0 17.0 0 a8.5 8.5 0 1 0 -17.0 0 M12 11 V16 M12 7.8 h0.1")
    val Tag: ImageVector = icon("Tag", "M4 4 H12 L20 12 L12 20 L4 12 Z M6.6 8 a1.4 1.4 0 1 0 2.8 0 a1.4 1.4 0 1 0 -2.8 0")
    val Copy: ImageVector = icon("Copy", "M9.5 9.5 H19.5 V19.5 H9.5 Z M14.5 5.5 H5.5 V14.5")
    val Trash: ImageVector = icon("Trash", "M5 6.5 H19 M10 6.5 V4.5 H14 V6.5 M7 6.5 L8 20 H16 L17 6.5 M10.5 10.5 V16 M13.5 10.5 V16")
    val Filter: ImageVector = icon("Filter", "M4 5 H20 L14 12.5 V18.5 L10 20.5 V12.5 Z")
    val Sort: ImageVector = icon("Sort", "M7 5 V19 M4.2 8 L7 5 L9.8 8 M13 7 H20 M13 12 H17.5 M13 17 H15")
    val Grid: ImageVector = icon("Grid", "M5 5 H11 V11 H5 Z M13 5 H19 V11 H13 Z M5 13 H11 V19 H5 Z M13 13 H19 V19 H13 Z")
    val Globe: ImageVector = icon("Globe", "M3.5 12 a8.5 8.5 0 1 0 17.0 0 a8.5 8.5 0 1 0 -17.0 0 M3.5 12 H20.5 M12 3.5 C15 7 15 17 12 20.5 C9 17 9 7 12 3.5")
    val Shield: ImageVector = icon("Shield", "M12 3.5 L19 6 V11 C19 16 16 19 12 20.5 C8 19 5 16 5 11 V6 Z M9 11.5 L11.2 13.7 L15 9.8")
    val Download: ImageVector = icon("Download", "M12 4 V15 M7.5 10.5 L12 15 L16.5 10.5 M5 19.5 H19")
    val Database: ImageVector = icon("Database", "M5 6 C5 4.4 19 4.4 19 6 V18 C19 19.6 5 19.6 5 18 Z M5 6 C5 7.6 19 7.6 19 6 M5 12 C5 13.6 19 13.6 19 12")
    val Key: ImageVector = icon("Key", "M3.5 15.5 a4.5 4.5 0 1 0 9.0 0 a4.5 4.5 0 1 0 -9.0 0 M11.3 12.2 L20 3.5 M16.2 7.3 L19 10.1 M13.8 9.7 L16.2 12.1")
    val Moon: ImageVector = icon("Moon", "M19.5 14.8 A8.2 8.2 0 1 1 9.2 4.5 A6.6 6.6 0 0 0 19.5 14.8 Z")
    val Eye: ImageVector = icon("Eye", "M3 12 C6 6.5 18 6.5 21 12 C18 17.5 6 17.5 3 12 Z M9 12 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0")
    val Mail: ImageVector = icon("Mail", "M4 6 H20 V18 H4 Z M4.5 7 L12 13 L19.5 7")
    val BoxOpen: ImageVector = icon("BoxOpen", "M3.5 9 L12 5 L20.5 9 L12 13 Z M5.5 11 V19 L12 21.5 L18.5 19 V11 M12 13 V21.5")
    val StarFilled: ImageVector = icon("StarFilled", "M12 4 L14.6 9.4 L20.5 10.1 L16.1 14.1 L17.4 20 L12 17 L6.6 20 L7.9 14.1 L3.5 10.1 L9.4 9.4 Z", filled = true)
}
