package com.yt.App.survey.one.drawplan

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

enum class DrawTool(val label: String) {
    HAND_LINE("Hand Line"),
    WALL("Wall"),
    DOOR("Door"),
    WINDOW("Window"),
    SELECT("Select"),
    MOVE("Move"),
    ROOM("Room"),
    FURNITURE("Furniture"),
    PLOT("Plot Vertex"),
    ERASER("Erase"),
    PAN("Pan")
}

data class DrawPoint(val x: Float, val y: Float)

data class DrawWall(
    val id: String,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val thicknessM: Float = 0.22f,
    val heightM: Float = 3.0f,
    val colorHex: String = "#E5DDD0",
    val role: String = "exterior"
)

data class DrawRoom(
    val id: String,
    val name: String,
    val type: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val colorHex: String = "#2A343D"
)

data class DrawOpening(
    val id: String,
    val kind: String, // "door" or "window"
    val label: String,
    val x: Float,
    val y: Float,
    val widthM: Float,
    val angleDeg: Float = 0f,
    val heightM: Float = 2.1f,
    val openingDirection: String = "left_in",
    val wallId: String? = null
)

data class SmartSnapResult(
    val point: DrawPoint,
    val snapType: String, // "endpoint" | "intersection" | "edge" | "ortho" | "align" | "grid" | "free"
    val label: String,
    val guideFrom: DrawPoint? = null
)

data class WallOpeningHit(
    val wall: DrawWall,
    val t: Float,
    val projX: Float,
    val projY: Float,
    val angleDeg: Float,
    val dist: Float
)

data class DoorSplitResult(
    val walls: List<DrawWall>,
    val door: DrawOpening,
    val jambLeft: DrawPoint,
    val jambRight: DrawPoint
)

data class DrawFurniture(
    val id: String,
    val name: String,
    val category: String,
    val x: Float,
    val y: Float,
    val widthM: Float,
    val depthM: Float,
    val heightM: Float = 0.85f,
    val colorHex: String = "#C8AA6E"
)

data class DrawPlotState(
    val boundary: List<DrawPoint>,
    val setbackFrontM: Float = 3.0f,
    val setbackBackM: Float = 2.0f,
    val setbackLeftM: Float = 1.5f,
    val setbackRightM: Float = 1.5f,
    val roadSide: String = "South",
    val surveyStatus: String = "Drawing Estimate"
)

data class DrawPlanDocument(
    val activeFloorIndex: Int = 0,
    val floorNames: List<String> = listOf("Ground Floor"),
    val walls: List<DrawWall> = emptyList(),
    val rooms: List<DrawRoom> = emptyList(),
    val openings: List<DrawOpening> = emptyList(),
    val furniture: List<DrawFurniture> = emptyList(),
    val plot: DrawPlotState = DrawPlotState(
        boundary = listOf(
            DrawPoint(0f, 0f),
            DrawPoint(16f, 0f),
            DrawPoint(16f, 14f),
            DrawPoint(0f, 14f)
        )
    ),
    val roofVisible3D: Boolean = false
)

object DrawPlanGeometry {
    val PROJECT_CATEGORIES = listOf(
        "Residential House", "Apartment", "Villa", "Office Building",
        "Commercial Building", "Hotel", "Restaurant", "School",
        "Hospital", "Warehouse", "Land Plot", "Custom Project"
    )

    val UNITS = listOf("m", "cm", "mm", "ft", "in")

    val ROOM_TYPES = listOf(
        "Living Room", "Bedroom", "Master Bedroom", "Kitchen",
        "Bathroom", "Dining Room", "Office", "Garage",
        "Balcony", "Hallway", "Storage Room", "Laundry Room", "Custom Room"
    )

    val FURNITURE_TEMPLATES = listOf(
        DrawFurniture("f_sofa", "Sofa", "Living Room", 0f, 0f, 2.2f, 0.95f, 0.82f, "#B79E74"),
        DrawFurniture("f_bed", "King Bed", "Bedroom", 0f, 0f, 2.0f, 2.1f, 0.65f, "#9EA8B8"),
        DrawFurniture("f_table", "Dining Table", "Dining", 0f, 0f, 1.8f, 0.95f, 0.76f, "#A67C52"),
        DrawFurniture("f_kitchen", "Kitchen Counter", "Kitchen", 0f, 0f, 2.6f, 0.65f, 0.90f, "#C4BDB2"),
        DrawFurniture("f_fridge", "Refrigerator", "Kitchen", 0f, 0f, 0.85f, 0.75f, 1.85f, "#95A2AD"),
        DrawFurniture("f_toilet", "Toilet", "Bathroom", 0f, 0f, 0.50f, 0.72f, 0.78f, "#EAECEF"),
        DrawFurniture("f_shower", "Shower Enclosure", "Bathroom", 0f, 0f, 1.0f, 1.0f, 2.1f, "#9BD3E6"),
        DrawFurniture("f_desk", "Office Desk", "Office", 0f, 0f, 1.6f, 0.80f, 0.75f, "#A8845B")
    )

    fun snap(v: Float, gridM: Float = 0.5f, enabled: Boolean = true): Float {
        if (!enabled) return v
        return round(v / gridM) * gridM
    }

    fun wallLengthM(w: DrawWall): Float = hypot(w.x2 - w.x1, w.y2 - w.y1)

    fun polygonAreaSqM(pts: List<DrawPoint>): Float {
        if (pts.size < 3) return 0f
        var sum = 0f
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            sum += (a.x * b.y) - (b.x * a.y)
        }
        return abs(sum) * 0.5f
    }

    fun polygonPerimeterM(pts: List<DrawPoint>): Float {
        if (pts.size < 2) return 0f
        var p = 0f
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            p += hypot(b.x - a.x, b.y - a.y)
        }
        return p
    }

    fun totalBuildingAreaSqM(doc: DrawPlanDocument): Float =
        doc.rooms.sumOf { (it.width * it.height).toDouble() }.toFloat()

    fun formatLength(meters: Float, unit: String): String {
        val factor = when (unit) {
            "cm" -> 100f
            "mm" -> 1000f
            "ft" -> 3.28084f
            "in" -> 39.3701f
            else -> 1f
        }
        val v = meters * factor
        return if (unit == "mm" || unit == "cm") "${round(v).toInt()} $unit"
        else "${String.format("%.2f", v)} $unit"
    }

    fun formatArea(sqM: Float, unit: String): String {
        return when (unit) {
            "ft", "in" -> "${String.format("%.1f", sqM * 10.7639f)} sq ft"
            "cm", "mm" -> "${String.format("%.1f", sqM)} m²"
            else -> "${String.format("%.1f", sqM)} m²"
        }
    }

    fun createVillaTemplate(): DrawPlanDocument {
        val rooms = listOf(
            DrawRoom("r1", "Living Room", "Living Room", 2f, 2f, 5.5f, 4.5f, "#26333E"),
            DrawRoom("r2", "Kitchen", "Kitchen", 7.5f, 2f, 4.5f, 4.5f, "#352F27"),
            DrawRoom("r3", "Master Bedroom", "Master Bedroom", 2f, 6.5f, 5.5f, 4.5f, "#2E2B3A"),
            DrawRoom("r4", "Bathroom", "Bathroom", 7.5f, 6.5f, 4.5f, 4.5f, "#24393D")
        )
        val walls = listOf(
            DrawWall("w1", 2f, 2f, 12f, 2f, role = "exterior"),
            DrawWall("w2", 12f, 2f, 12f, 11f, role = "exterior"),
            DrawWall("w3", 12f, 11f, 2f, 11f, role = "exterior"),
            DrawWall("w4", 2f, 11f, 2f, 2f, role = "exterior"),
            DrawWall("w5", 7.5f, 2f, 7.5f, 11f, thicknessM = 0.14f, role = "interior"),
            DrawWall("w6", 2f, 6.5f, 12f, 6.5f, thicknessM = 0.14f, role = "interior")
        )
        val openings = listOf(
            DrawOpening("o1", "door", "Main Entrance", 4.5f, 2f, 1.1f, 0f),
            DrawOpening("o2", "door", "Interior Door", 7.5f, 4.2f, 0.9f, 90f),
            DrawOpening("o3", "window", "Standard Window", 9.8f, 2f, 1.6f, 0f),
            DrawOpening("o4", "window", "Bay Window", 2f, 8.7f, 1.8f, 90f)
        )
        val furniture = listOf(
            DrawFurniture("fn1", "Sofa", "Living Room", 4.2f, 4.4f, 2.2f, 0.95f, 0.82f, "#C8AA6E"),
            DrawFurniture("fn2", "Kitchen Counter", "Kitchen", 9.7f, 3.0f, 2.6f, 0.65f, 0.90f, "#C4BDB2"),
            DrawFurniture("fn3", "King Bed", "Bedroom", 4.4f, 8.8f, 2.0f, 2.1f, 0.65f, "#8E9BAE"),
            DrawFurniture("fn4", "Toilet", "Bathroom", 10.6f, 9.6f, 0.50f, 0.72f, 0.78f, "#EAECEF")
        )
        return DrawPlanDocument(
            walls = walls,
            rooms = rooms,
            openings = openings,
            furniture = furniture
        )
    }

    fun generateFromPrompt(prompt: String): DrawPlanDocument {
        val lower = prompt.lowercase()
        val bedrooms = Regex("(\\d+)\\s*bed").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 2
        val totalW = max(10f, bedrooms * 4f + 4f)
        val totalH = 10f
        val rooms = mutableListOf<DrawRoom>()
        val walls = mutableListOf(
            DrawWall("gw1", 2f, 2f, 2f + totalW, 2f),
            DrawWall("gw2", 2f + totalW, 2f, 2f + totalW, 2f + totalH),
            DrawWall("gw3", 2f + totalW, 2f + totalH, 2f, 2f + totalH),
            DrawWall("gw4", 2f, 2f + totalH, 2f, 2f)
        )
        rooms += DrawRoom("gr_living", "Living Room", "Living Room", 2f, 2f, 5.5f, 5f, "#26333E")
        rooms += DrawRoom("gr_kitchen", "Kitchen", "Kitchen", 7.5f, 2f, totalW - 5.5f, 5f, "#352F27")
        walls += DrawWall("gw_mid_h", 2f, 7f, 2f + totalW, 7f, thicknessM = 0.14f, role = "interior")
        walls += DrawWall("gw_top_v", 7.5f, 2f, 7.5f, 7f, thicknessM = 0.14f, role = "interior")

        val bedW = totalW / max(1, bedrooms).toFloat()
        for (i in 0 until bedrooms) {
            val rx = 2f + i * bedW
            rooms += DrawRoom("gr_bed_$i", "Bedroom ${i + 1}", "Bedroom", rx, 7f, bedW, 5f, "#2E2B3A")
            if (i > 0) {
                walls += DrawWall("gw_b_$i", rx, 7f, rx, 12f, thicknessM = 0.14f, role = "interior")
            }
        }
        return DrawPlanDocument(
            walls = walls,
            rooms = rooms,
            openings = listOf(DrawOpening("go1", "door", "Main Entrance", 4.5f, 2f, 1.1f)),
            furniture = listOf(
                DrawFurniture("gf1", "Sofa", "Living Room", 4.6f, 4.4f, 2.2f, 0.95f)
            )
        )
    }

    fun analyzeOffline(doc: DrawPlanDocument, unit: String): List<String> {
        val out = mutableListOf<String>()
        val plotArea = polygonAreaSqM(doc.plot.boundary)
        val bldArea = totalBuildingAreaSqM(doc)
        if (plotArea > 0f) {
            val pct = (bldArea / plotArea) * 100f
            out += "Site coverage: ${String.format("%.1f", pct)}% (${formatArea(bldArea, unit)} of ${formatArea(plotArea, unit)} plot)."
        }
        val doors = doc.openings.count { it.kind == "door" }
        val windows = doc.openings.count { it.kind == "window" }
        if (doors == 0) out += "Suggestion: Add at least one Main Entrance door on an exterior wall."
        if (windows < doc.rooms.size) out += "Natural light check: ${doc.rooms.size} rooms with $windows window(s). Consider adding windows to bedrooms/living areas."
        if (doc.rooms.isEmpty()) out += "Workspace ready: Use Room or Wall tool to sketch your first floor space."
        if (out.isEmpty()) out += "Plan passes baseline circulation, envelope, and plot coverage checks."
        return out
    }

    fun pointToSegmentDist(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Triple<Float, Float, Float> {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 0.0001f) return Triple(hypot(px - x1, py - y1), x1, y1)
        val t = max(0f, min(1f, ((px - x1) * dx + (py - y1) * dy) / lenSq))
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return Triple(hypot(px - projX, py - projY), projX, projY)
    }

    fun findWallIntersectionPoints(walls: List<DrawWall>): List<DrawPoint> {
        val pts = mutableListOf<DrawPoint>()
        for (i in walls.indices) {
            val a = walls[i]
            for (j in i + 1 until walls.size) {
                val b = walls[j]
                val denom = (a.x1 - a.x2) * (b.y1 - b.y2) - (a.y1 - a.y2) * (b.x1 - b.x2)
                if (abs(denom) < 0.0001f) continue
                val t = ((a.x1 - b.x1) * (b.y1 - b.y2) - (a.y1 - b.y1) * (b.x1 - b.x2)) / denom
                val u = -((a.x1 - a.x2) * (a.y1 - b.y1) - (a.y1 - a.y2) * (a.x1 - b.x1)) / denom
                if (t in 0.02f..0.98f && u in 0.02f..0.98f) {
                    pts += DrawPoint(
                        round((a.x1 + t * (a.x2 - a.x1)) * 100f) / 100f,
                        round((a.y1 + t * (a.y2 - a.y1)) * 100f) / 100f
                    )
                }
            }
        }
        return pts
    }

    fun computeSmartSnapPoint(
        rawPt: DrawPoint,
        walls: List<DrawWall>,
        anchorPoint: DrawPoint? = null,
        gridM: Float = 0.5f,
        snapToGrid: Boolean = true,
        autoStraight: Boolean = true,
        autoCorner: Boolean = true,
        autoSnap: Boolean = true
    ): SmartSnapResult {
        if (autoSnap) {
            var bestEndDist = 0.45f
            var bestEnd: DrawPoint? = null
            for (w in walls) {
                val d1 = hypot(rawPt.x - w.x1, rawPt.y - w.y1)
                if (d1 < bestEndDist) {
                    bestEndDist = d1; bestEnd = DrawPoint(w.x1, w.y1)
                }
                val d2 = hypot(rawPt.x - w.x2, rawPt.y - w.y2)
                if (d2 < bestEndDist) {
                    bestEndDist = d2; bestEnd = DrawPoint(w.x2, w.y2)
                }
            }
            if (bestEnd != null) return SmartSnapResult(bestEnd, "endpoint", "Corner Snap", anchorPoint)

            val intersections = findWallIntersectionPoints(walls)
            var bestInterDist = 0.4f
            var bestInter: DrawPoint? = null
            for (ip in intersections) {
                val d = hypot(rawPt.x - ip.x, rawPt.y - ip.y)
                if (d < bestInterDist) {
                    bestInterDist = d; bestInter = ip
                }
            }
            if (bestInter != null) return SmartSnapResult(bestInter, "intersection", "Intersection Snap", anchorPoint)

            var bestEdgeDist = 0.36f
            var bestEdge: DrawPoint? = null
            for (w in walls) {
                val (d, px, py) = pointToSegmentDist(rawPt.x, rawPt.y, w.x1, w.y1, w.x2, w.y2)
                if (d < bestEdgeDist) {
                    bestEdgeDist = d
                    bestEdge = DrawPoint(round(px * 100f) / 100f, round(py * 100f) / 100f)
                }
            }
            if (bestEdge != null) return SmartSnapResult(bestEdge, "edge", "Wall Edge", anchorPoint)
        }

        var workingX = rawPt.x
        var workingY = rawPt.y
        var guide: DrawPoint? = anchorPoint

        if (anchorPoint != null && (autoStraight || autoCorner)) {
            val dx = workingX - anchorPoint.x
            val dy = workingY - anchorPoint.y
            val len = hypot(dx, dy)
            if (len >= 0.15f) {
                val deg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0)
                val cardinal = listOf(0.0, 90.0, 180.0, 270.0, 360.0)
                val nearCardinal = cardinal.minByOrNull { abs(deg - it) } ?: 0.0
                if (abs(deg - nearCardinal) <= 14.0) {
                    val rad = Math.toRadians(nearCardinal)
                    val sLen = if (snapToGrid) max(gridM, round(len / gridM) * gridM) else len
                    val nx = round((anchorPoint.x + cos(rad) * sLen).toFloat() * 100f) / 100f
                    val ny = round((anchorPoint.y + sin(rad) * sLen).toFloat() * 100f) / 100f
                    val degInt = round(nearCardinal).toInt() % 360
                    val lbl = if (degInt == 0 || degInt == 180) "0° Horizontal" else "90° Vertical"
                    return SmartSnapResult(DrawPoint(nx, ny), "ortho", lbl, anchorPoint)
                }
            }
        }

        if (autoSnap) {
            var bestAlignX: Float? = null
            var bestAlignY: Float? = null
            var alignFrom: DrawPoint? = null
            for (w in walls) {
                for (ep in listOf(DrawPoint(w.x1, w.y1), DrawPoint(w.x2, w.y2))) {
                    if (abs(workingX - ep.x) < 0.24f && bestAlignX == null) {
                        bestAlignX = ep.x; alignFrom = ep
                    }
                    if (abs(workingY - ep.y) < 0.24f && bestAlignY == null) {
                        bestAlignY = ep.y; alignFrom = ep
                    }
                }
            }
            if (bestAlignX != null || bestAlignY != null) {
                workingX = bestAlignX ?: snap(workingX, gridM, snapToGrid)
                workingY = bestAlignY ?: snap(workingY, gridM, snapToGrid)
                return SmartSnapResult(DrawPoint(workingX, workingY), "align", "Axis Align", alignFrom)
            }
        }

        val gx = if (snapToGrid) snap(workingX, gridM, true) else round(workingX * 100f) / 100f
        val gy = if (snapToGrid) snap(workingY, gridM, true) else round(workingY * 100f) / 100f
        return SmartSnapResult(
            DrawPoint(gx, gy),
            if (snapToGrid) "grid" else "free",
            if (snapToGrid) "Grid" else "Free",
            guide
        )
    }

    fun detectWallHitForOpening(
        pt: DrawPoint,
        walls: List<DrawWall>,
        maxDistM: Float = 0.95f
    ): WallOpeningHit? {
        var best: WallOpeningHit? = null
        var bestDist = maxDistM
        for (w in walls) {
            val dx = w.x2 - w.x1
            val dy = w.y2 - w.y1
            val lenSq = dx * dx + dy * dy
            if (lenSq < 0.04f) continue
            val t = max(0.05f, min(0.95f, ((pt.x - w.x1) * dx + (pt.y - w.y1) * dy) / lenSq))
            val projX = round((w.x1 + t * dx) * 100f) / 100f
            val projY = round((w.y1 + t * dy) * 100f) / 100f
            val dist = hypot(pt.x - projX, pt.y - projY)
            if (dist < bestDist) {
                bestDist = dist
                val deg = round(Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))).toFloat()
                best = WallOpeningHit(w, t, projX, projY, deg, dist)
            }
        }
        return best
    }

    fun insertDoorAndSplitWall(
        walls: List<DrawWall>,
        targetWall: DrawWall,
        clickT: Float,
        doorType: String,
        widthM: Float,
        heightM: Float,
        openingDirection: String
    ): DoorSplitResult {
        val len = wallLengthM(targetWall).coerceAtLeast(0.1f)
        val clampedWidth = min(max(0.45f, widthM), max(0.45f, len - 0.16f))
        val ux = (targetWall.x2 - targetWall.x1) / len
        val uy = (targetWall.y2 - targetWall.y1) / len
        val angleDeg = round(Math.toDegrees(atan2((targetWall.y2 - targetWall.y1).toDouble(), (targetWall.x2 - targetWall.x1).toDouble()))).toFloat()

        val halfSpan = clampedWidth * 0.5f
        val minCenter = halfSpan + 0.05f
        val maxCenter = len - halfSpan - 0.05f
        val centerDist = max(minCenter, min(maxCenter, clickT * len))

        val leftDist = max(0f, centerDist - halfSpan)
        val rightDist = min(len, centerDist + halfSpan)

        val jambLeft = DrawPoint(
            round((targetWall.x1 + ux * leftDist) * 100f) / 100f,
            round((targetWall.y1 + uy * leftDist) * 100f) / 100f
        )
        val jambRight = DrawPoint(
            round((targetWall.x1 + ux * rightDist) * 100f) / 100f,
            round((targetWall.y1 + uy * rightDist) * 100f) / 100f
        )
        val doorCenter = DrawPoint(
            round((targetWall.x1 + ux * centerDist) * 100f) / 100f,
            round((targetWall.y1 + uy * centerDist) * 100f) / 100f
        )

        val ts = System.currentTimeMillis()
        val replacement = mutableListOf<DrawWall>()
        if (leftDist >= 0.12f) {
            replacement += targetWall.copy(
                id = "${targetWall.id}_L_$ts",
                x2 = jambLeft.x,
                y2 = jambLeft.y
            )
        }
        if (len - rightDist >= 0.12f) {
            replacement += targetWall.copy(
                id = "${targetWall.id}_R_$ts",
                x1 = jambRight.x,
                y1 = jambRight.y
            )
        }

        val updatedWalls = walls.flatMap { if (it.id == targetWall.id) replacement else listOf(it) }
        val door = DrawOpening(
            id = "door_$ts",
            kind = "door",
            label = doorType,
            x = doorCenter.x,
            y = doorCenter.y,
            widthM = round(clampedWidth * 100f) / 100f,
            angleDeg = angleDeg,
            heightM = round(heightM * 100f) / 100f,
            openingDirection = openingDirection,
            wallId = targetWall.id
        )
        return DoorSplitResult(updatedWalls, door, jambLeft, jambRight)
    }

    fun insertWindowAndSplitWall(
        walls: List<DrawWall>,
        targetWall: DrawWall,
        clickT: Float,
        windowType: String,
        widthM: Float,
        heightM: Float = 1.4f
    ): DoorSplitResult {
        val len = wallLengthM(targetWall).coerceAtLeast(0.1f)
        val clampedWidth = min(max(0.45f, widthM), max(0.45f, len - 0.16f))
        val ux = (targetWall.x2 - targetWall.x1) / len
        val uy = (targetWall.y2 - targetWall.y1) / len
        val angleDeg = round(
            Math.toDegrees(
                atan2(
                    (targetWall.y2 - targetWall.y1).toDouble(),
                    (targetWall.x2 - targetWall.x1).toDouble()
                )
            )
        ).toFloat()

        val halfSpan = clampedWidth * 0.5f
        val minCenter = halfSpan + 0.05f
        val maxCenter = len - halfSpan - 0.05f
        val centerDist = max(minCenter, min(maxCenter, clickT * len))

        val leftDist = max(0f, centerDist - halfSpan)
        val rightDist = min(len, centerDist + halfSpan)

        val jambLeft = DrawPoint(
            round((targetWall.x1 + ux * leftDist) * 100f) / 100f,
            round((targetWall.y1 + uy * leftDist) * 100f) / 100f
        )
        val jambRight = DrawPoint(
            round((targetWall.x1 + ux * rightDist) * 100f) / 100f,
            round((targetWall.y1 + uy * rightDist) * 100f) / 100f
        )
        val winCenter = DrawPoint(
            round((targetWall.x1 + ux * centerDist) * 100f) / 100f,
            round((targetWall.y1 + uy * centerDist) * 100f) / 100f
        )

        val ts = System.currentTimeMillis()
        val replacement = mutableListOf<DrawWall>()
        if (leftDist >= 0.12f) {
            replacement += targetWall.copy(
                id = "${targetWall.id}_WL_$ts",
                x2 = jambLeft.x,
                y2 = jambLeft.y
            )
        }
        if (len - rightDist >= 0.12f) {
            replacement += targetWall.copy(
                id = "${targetWall.id}_WR_$ts",
                x1 = jambRight.x,
                y1 = jambRight.y
            )
        }

        val updatedWalls = walls.flatMap { if (it.id == targetWall.id) replacement else listOf(it) }
        val windowOpening = DrawOpening(
            id = "win_$ts",
            kind = "window",
            label = windowType,
            x = winCenter.x,
            y = winCenter.y,
            widthM = round(clampedWidth * 100f) / 100f,
            angleDeg = angleDeg,
            heightM = round(heightM * 100f) / 100f,
            openingDirection = "sliding",
            wallId = targetWall.id
        )
        return DoorSplitResult(updatedWalls, windowOpening, jambLeft, jambRight)
    }

    fun convertHandStrokeToAutoCornerPolyline(
        rawPoints: List<DrawPoint>,
        orthoSnap: Boolean,
        gridM: Float,
        snapToGrid: Boolean,
        existingWalls: List<DrawWall>,
        autoCorner: Boolean = true,
        autoSnap: Boolean = true
    ): List<DrawPoint> {
        if (rawPoints.size < 2) return rawPoints
        val simplified = rdpSimplify(rawPoints, 0.28f)
        val filtered = mutableListOf(simplified.first())
        for (i in 1 until simplified.size) {
            val p = simplified[i]
            val prev = filtered.last()
            if (hypot(p.x - prev.x, p.y - prev.y) >= 0.3f || i == simplified.lastIndex) {
                filtered += p
            }
        }
        if (filtered.size < 2) return filtered

        val merged = mutableListOf(filtered.first())
        for (i in 1 until filtered.size - 1) {
            val a = merged.last()
            val b = filtered[i]
            val c = filtered[i + 1]
            val a1 = atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())
            val a2 = atan2((c.y - b.y).toDouble(), (c.x - b.x).toDouble())
            var diff = abs(a2 - a1)
            if (diff > Math.PI) diff = 2 * Math.PI - diff
            if (diff > Math.toRadians(20.0)) merged += b
        }
        merged += filtered.last()

        val startSnap = computeSmartSnapPoint(
            merged.first(), existingWalls, null, gridM, snapToGrid, orthoSnap, autoCorner, autoSnap
        ).point
        val result = mutableListOf(startSnap)
        for (i in 1 until merged.size) {
            val anchor = result.last()
            val target = merged[i]
            val isLast = i == merged.lastIndex
            if (autoSnap && isLast && result.size >= 3 && hypot(target.x - result[0].x, target.y - result[0].y) <= 0.65f) {
                result += result[0]
                break
            }
            if (autoSnap && isLast) {
                val sEnd = computeSmartSnapPoint(
                    target, existingWalls, null, gridM, false, false, false, true
                )
                if (sEnd.snapType == "endpoint" || sEnd.snapType == "intersection" || sEnd.snapType == "edge") {
                    result += sEnd.point
                    continue
                }
            }
            val dx = target.x - anchor.x
            val dy = target.y - anchor.y
            val len = hypot(dx, dy)
            if (len < 0.15f) continue
            if (orthoSnap) {
                val ang = atan2(dy.toDouble(), dx.toDouble())
                val step = if (autoCorner) Math.PI / 2.0 else Math.PI / 4.0
                val snapped = round(ang / step) * step
                val sLen = if (snapToGrid) max(gridM, round(len / gridM) * gridM) else len
                val nx = anchor.x + (cos(snapped) * sLen).toFloat()
                val ny = anchor.y + (sin(snapped) * sLen).toFloat()
                result += DrawPoint(round(nx * 100f) / 100f, round(ny * 100f) / 100f)
            } else {
                result += DrawPoint(snap(target.x, gridM, snapToGrid), snap(target.y, gridM, snapToGrid))
            }
        }
        return result
    }

    private fun rdpSimplify(pts: List<DrawPoint>, eps: Float): List<DrawPoint> {
        if (pts.size <= 2) return pts
        var maxD = 0f
        var idx = 0
        val a = pts.first()
        val b = pts.last()
        for (i in 1 until pts.size - 1) {
            val d = pointToSegmentDist(pts[i].x, pts[i].y, a.x, a.y, b.x, b.y).first
            if (d > maxD) {
                maxD = d; idx = i
            }
        }
        return if (maxD > eps) {
            rdpSimplify(pts.subList(0, idx + 1), eps).dropLast(1) + rdpSimplify(pts.subList(idx, pts.size), eps)
        } else listOf(a, b)
    }

    fun formatDualLength(meters: Float, unit: String): String {
        val cm = round(meters * 100f).toInt()
        return if (unit == "cm") "$cm cm (${String.format("%.2f", meters)} m)"
        else if (unit == "m") "${String.format("%.2f", meters)} m ($cm cm)"
        else "${formatLength(meters, unit)} ($cm cm)"
    }
}

object DrawPlanJsonCodec {
    fun encode(doc: DrawPlanDocument): String {
        val root = JSONObject()
        root.put("activeFloorIndex", doc.activeFloorIndex)
        root.put("roofVisible3D", doc.roofVisible3D)
        root.put("floorNames", JSONArray(doc.floorNames))

        val wallsArr = JSONArray()
        doc.walls.forEach { w ->
            wallsArr.put(JSONObject().apply {
                put("id", w.id); put("x1", w.x1); put("y1", w.y1); put("x2", w.x2); put("y2", w.y2)
                put("thicknessM", w.thicknessM); put("heightM", w.heightM); put("colorHex", w.colorHex); put("role", w.role)
            })
        }
        root.put("walls", wallsArr)

        val roomsArr = JSONArray()
        doc.rooms.forEach { r ->
            roomsArr.put(JSONObject().apply {
                put("id", r.id); put("name", r.name); put("type", r.type)
                put("x", r.x); put("y", r.y); put("width", r.width); put("height", r.height); put("colorHex", r.colorHex)
            })
        }
        root.put("rooms", roomsArr)

        val openArr = JSONArray()
        doc.openings.forEach { o ->
            openArr.put(JSONObject().apply {
                put("id", o.id); put("kind", o.kind); put("label", o.label)
                put("x", o.x); put("y", o.y); put("widthM", o.widthM); put("angleDeg", o.angleDeg)
                put("heightM", o.heightM); put("openingDirection", o.openingDirection)
                if (o.wallId != null) put("wallId", o.wallId)
            })
        }
        root.put("openings", openArr)

        val furnArr = JSONArray()
        doc.furniture.forEach { f ->
            furnArr.put(JSONObject().apply {
                put("id", f.id); put("name", f.name); put("category", f.category)
                put("x", f.x); put("y", f.y); put("widthM", f.widthM); put("depthM", f.depthM)
                put("heightM", f.heightM); put("colorHex", f.colorHex)
            })
        }
        root.put("furniture", furnArr)

        val plotObj = JSONObject().apply {
            val pts = JSONArray()
            doc.plot.boundary.forEach { p -> pts.put(JSONObject().put("x", p.x).put("y", p.y)) }
            put("boundary", pts)
            put("setbackFrontM", doc.plot.setbackFrontM)
            put("setbackBackM", doc.plot.setbackBackM)
            put("setbackLeftM", doc.plot.setbackLeftM)
            put("setbackRightM", doc.plot.setbackRightM)
            put("roadSide", doc.plot.roadSide)
            put("surveyStatus", doc.plot.surveyStatus)
        }
        root.put("plot", plotObj)
        return root.toString()
    }

    fun decode(jsonText: String): DrawPlanDocument {
        return try {
            val root = JSONObject(jsonText)
            val floorNames = mutableListOf<String>()
            val fnArr = root.optJSONArray("floorNames")
            if (fnArr != null) {
                for (i in 0 until fnArr.length()) floorNames += fnArr.optString(i, "Floor ${i + 1}")
            }
            if (floorNames.isEmpty()) floorNames += "Ground Floor"

            val walls = mutableListOf<DrawWall>()
            val wArr = root.optJSONArray("walls") ?: JSONArray()
            for (i in 0 until wArr.length()) {
                val o = wArr.getJSONObject(i)
                walls += DrawWall(
                    id = o.optString("id", "w_$i"),
                    x1 = o.optDouble("x1", 0.0).toFloat(),
                    y1 = o.optDouble("y1", 0.0).toFloat(),
                    x2 = o.optDouble("x2", 4.0).toFloat(),
                    y2 = o.optDouble("y2", 0.0).toFloat(),
                    thicknessM = o.optDouble("thicknessM", 0.2).toFloat(),
                    heightM = o.optDouble("heightM", 3.0).toFloat(),
                    colorHex = o.optString("colorHex", "#E5DDD0"),
                    role = o.optString("role", "exterior")
                )
            }

            val rooms = mutableListOf<DrawRoom>()
            val rArr = root.optJSONArray("rooms") ?: JSONArray()
            for (i in 0 until rArr.length()) {
                val o = rArr.getJSONObject(i)
                rooms += DrawRoom(
                    id = o.optString("id", "r_$i"),
                    name = o.optString("name", "Room"),
                    type = o.optString("type", "Living Room"),
                    x = o.optDouble("x", 0.0).toFloat(),
                    y = o.optDouble("y", 0.0).toFloat(),
                    width = o.optDouble("width", 4.0).toFloat(),
                    height = o.optDouble("height", 4.0).toFloat(),
                    colorHex = o.optString("colorHex", "#2A343D")
                )
            }

            val openings = mutableListOf<DrawOpening>()
            val oArr = root.optJSONArray("openings") ?: JSONArray()
            for (i in 0 until oArr.length()) {
                val o = oArr.getJSONObject(i)
                openings += DrawOpening(
                    id = o.optString("id", "o_$i"),
                    kind = o.optString("kind", "door"),
                    label = o.optString("label", "Door"),
                    x = o.optDouble("x", 0.0).toFloat(),
                    y = o.optDouble("y", 0.0).toFloat(),
                    widthM = o.optDouble("widthM", 0.9).toFloat(),
                    angleDeg = o.optDouble("angleDeg", 0.0).toFloat(),
                    heightM = o.optDouble("heightM", 2.1).toFloat(),
                    openingDirection = o.optString("openingDirection", "left_in"),
                    wallId = if (o.has("wallId")) o.optString("wallId") else null
                )
            }

            val furniture = mutableListOf<DrawFurniture>()
            val fArr = root.optJSONArray("furniture") ?: JSONArray()
            for (i in 0 until fArr.length()) {
                val o = fArr.getJSONObject(i)
                furniture += DrawFurniture(
                    id = o.optString("id", "fn_$i"),
                    name = o.optString("name", "Sofa"),
                    category = o.optString("category", "Living Room"),
                    x = o.optDouble("x", 2.0).toFloat(),
                    y = o.optDouble("y", 2.0).toFloat(),
                    widthM = o.optDouble("widthM", 1.2).toFloat(),
                    depthM = o.optDouble("depthM", 0.8).toFloat(),
                    heightM = o.optDouble("heightM", 0.8).toFloat(),
                    colorHex = o.optString("colorHex", "#C8AA6E")
                )
            }

            val plotObj = root.optJSONObject("plot")
            val pts = mutableListOf<DrawPoint>()
            val pArr = plotObj?.optJSONArray("boundary")
            if (pArr != null) {
                for (i in 0 until pArr.length()) {
                    val po = pArr.getJSONObject(i)
                    pts += DrawPoint(po.optDouble("x", 0.0).toFloat(), po.optDouble("y", 0.0).toFloat())
                }
            }
            if (pts.size < 3) {
                pts.clear()
                pts.addAll(listOf(DrawPoint(0f, 0f), DrawPoint(16f, 0f), DrawPoint(16f, 14f), DrawPoint(0f, 14f)))
            }

            DrawPlanDocument(
                activeFloorIndex = root.optInt("activeFloorIndex", 0),
                floorNames = floorNames,
                walls = walls,
                rooms = rooms,
                openings = openings,
                furniture = furniture,
                plot = DrawPlotState(
                    boundary = pts,
                    setbackFrontM = plotObj?.optDouble("setbackFrontM", 3.0)?.toFloat() ?: 3f,
                    setbackBackM = plotObj?.optDouble("setbackBackM", 2.0)?.toFloat() ?: 2f,
                    setbackLeftM = plotObj?.optDouble("setbackLeftM", 1.5)?.toFloat() ?: 1.5f,
                    setbackRightM = plotObj?.optDouble("setbackRightM", 1.5)?.toFloat() ?: 1.5f,
                    roadSide = plotObj?.optString("roadSide", "South") ?: "South",
                    surveyStatus = plotObj?.optString("surveyStatus", "Drawing Estimate") ?: "Drawing Estimate"
                ),
                roofVisible3D = root.optBoolean("roofVisible3D", false)
            )
        } catch (_: Exception) {
            DrawPlanGeometry.createVillaTemplate()
        }
    }
}
