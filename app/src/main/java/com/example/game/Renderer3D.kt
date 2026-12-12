package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.GameRole
import com.example.data.MansionItem
import com.example.data.MansionLayout
import com.example.data.PlayerMatchState
import com.example.data.StealableCategory
import com.example.data.WorldBlock
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class Camera3D(
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float,
    val pitchDeg: Float
)

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class ProjectedPoly(
    val depth: Float,
    val points: List<Offset>,
    val fill: Color,
    val stroke: Color? = null
)

private data class ProjectedLabel(
    val depth: Float,
    val screenPos: Offset,
    val text: String,
    val bgColor: Int,
    val textColor: Int,
    val subText: String? = null
)

private class ProjectionContext(
    val width: Float,
    val height: Float,
    cam: Camera3D
) {
    private val yawRad = Math.toRadians(cam.yawDeg.toDouble()).toFloat()
    private val pitchRad = Math.toRadians(cam.pitchDeg.toDouble()).toFloat()
    private val cosY = cos(yawRad)
    private val sinY = sin(yawRad)
    private val cosP = cos(pitchRad)
    private val sinP = sin(pitchRad)
    private val camX = cam.x
    private val camY = cam.y
    private val camZ = cam.z
    private val focal = height * 0.95f

    fun toCameraSpace(p: Vec3): Vec3 {
        val dx = p.x - camX
        val dy = p.y - camY
        val dz = p.z - camZ
        // Yaw around Y
        val rx = dx * cosY - dz * sinY
        val rz = dx * sinY + dz * cosY
        // Pitch around X
        val ry = dy * cosP - rz * sinP
        val fz = dy * sinP + rz * cosP
        return Vec3(rx, ry, fz)
    }

    fun projectCam(c: Vec3): Offset? {
        if (c.z <= 0.35f) return null
        val sx = width * 0.5f + (c.x / c.z) * focal
        val sy = height * 0.52f - (c.y / c.z) * focal
        return Offset(sx, sy)
    }

    fun projectWorld(p: Vec3): Pair<Offset, Float>? {
        val c = toCameraSpace(p)
        val o = projectCam(c) ?: return null
        return o to c.z
    }
}

@Composable
fun Mansion3DViewport(
    camera: Camera3D,
    players: List<PlayerMatchState>,
    policeUid: String,
    safeUid: String,
    localUid: String,
    localRole: GameRole,
    collectedGlobalIds: Set<String>,
    nearbyItemId: String?,
    animTimeSec: Float,
    captureAnimProgress: Float,
    modifier: Modifier = Modifier
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
    }
    val subPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
    }
    val badgeBgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF4FC3F7), Color(0xFFB3E5FC), Color(0xFFFFF3E0))
            )
        )

        val proj = ProjectionContext(size.width, size.height, camera)
        val polys = ArrayList<ProjectedPoly>(700)
        val labels = ArrayList<ProjectedLabel>(32)

        // 1. Ground surfaces: Courtyard Grass, Stone Pathways, & 5 Mansion Room Floors
        fun addFloorQuad(minX: Float, maxX: Float, minZ: Float, maxZ: Float, y: Float, color: Color, step: Float = 4f) {
            var x = minX
            while (x < maxX - 0.01f) {
                val nx = minOf(x + step, maxX)
                var z = minZ
                while (z < maxZ - 0.01f) {
                    val nz = minOf(z + step, maxZ)
                    val pts = listOf(
                        Vec3(x, y, z),
                        Vec3(nx, y, z),
                        Vec3(nx, y, nz),
                        Vec3(x, y, nz)
                    ).map { proj.toCameraSpace(it) }
                    if (pts.all { it.z > 0.35f }) {
                        val screenPts = pts.mapNotNull { proj.projectCam(it) }
                        if (screenPts.size == 4) {
                            val avgZ = pts.sumOf { it.z.toDouble() }.toFloat() / 4f + 40f
                            polys.add(ProjectedPoly(avgZ, screenPts, color, Color(0x14000000)))
                        }
                    }
                    z = nz
                }
                x = nx
            }
        }

        // Courtyard lush grass
        addFloorQuad(-16f, 16f, 1.5f, 17f, 0f, Color(0xFF5DC456), 5f)
        // Stone pathways from table to fountain to porch
        addFloorQuad(-1.6f, 1.6f, 1.5f, 13.5f, 0.02f, Color(0xFFD5C4A1), 3f)
        addFloorQuad(-3.2f, 3.2f, 7.6f, 12.8f, 0.02f, Color(0xFFCBB894), 3f)

        // 5 Mansion Room Floors (distinct vibrant tile tones)
        addFloorQuad(-5.5f, 5.5f, -5.5f, 1.5f, 0.01f, Color(0xFFF6E3BA), 3.5f)   // Drawing Room
        addFloorQuad(-14.5f, -5.5f, -5.5f, 1.5f, 0.01f, Color(0xFFE0F2F1), 3.5f) // Kitchen
        addFloorQuad(5.5f, 14.5f, -5.5f, 1.5f, 0.01f, Color(0xFFD7CCC8), 3.5f)   // Office Room
        addFloorQuad(-14.5f, 0f, -15.3f, -5.5f, 0.01f, Color(0xFFEDE7F6), 3.5f)  // Bedroom
        addFloorQuad(0f, 14.5f, -15.3f, -5.5f, 0.01f, Color(0xFFCFD8DC), 3.5f)   // Safe Room

        // Helper to emit a 3D shaded box
        fun emitBox(b: WorldBlock, yawDeg: Float = 0f, pivotX: Float = 0f, pivotZ: Float = 0f) {
            val rad = Math.toRadians(yawDeg.toDouble()).toFloat()
            val cR = cos(rad)
            val sR = sin(rad)
            fun rot(x: Float, y: Float, z: Float): Vec3 {
                if (yawDeg == 0f) return Vec3(x, y, z)
                val dx = x - pivotX
                val dz = z - pivotZ
                return Vec3(pivotX + dx * cR + dz * sR, y, pivotZ - dx * sR + dz * cR)
            }
            val v = arrayOf(
                rot(b.minX, b.minY, b.minZ), // 0
                rot(b.maxX, b.minY, b.minZ), // 1
                rot(b.maxX, b.maxY, b.minZ), // 2
                rot(b.minX, b.maxY, b.minZ), // 3
                rot(b.minX, b.minY, b.maxZ), // 4
                rot(b.maxX, b.minY, b.maxZ), // 5
                rot(b.maxX, b.maxY, b.maxZ), // 6
                rot(b.minX, b.maxY, b.maxZ)  // 7
            )
            val camV = v.map { proj.toCameraSpace(it) }
            val faces = listOf(
                listOf(3, 2, 6, 7) to Color(b.topColor),    // top
                listOf(4, 5, 6, 7) to Color(b.sideColorA),  // front (+z)
                listOf(0, 1, 2, 3) to Color(b.sideColorA),  // back (-z)
                listOf(0, 3, 7, 4) to Color(b.sideColorB),  // left (-x)
                listOf(1, 2, 6, 5) to Color(b.sideColorB)   // right (+x)
            )
            for ((indices, col) in faces) {
                val fCam = indices.map { camV[it] }
                if (fCam.any { it.z <= 0.35f }) continue
                val pts = fCam.mapNotNull { proj.projectCam(it) }
                if (pts.size != 4) continue
                // Backface / winding check in screen space
                val cross = (pts[1].x - pts[0].x) * (pts[2].y - pts[0].y) -
                    (pts[1].y - pts[0].y) * (pts[2].x - pts[0].x)
                if (abs(cross) < 2f) continue
                val depth = fCam.sumOf { it.z.toDouble() }.toFloat() / 4f
                polys.add(ProjectedPoly(depth, pts, col, Color(b.outlineColor)))
            }
        }

        // 2. Architecture & Furniture
        for (block in MansionLayout.architectureAndFurniture) {
            emitBox(block)
        }

        // 3. Courtyard Trees & Flowers & Animated Fountain Droplets
        val trees = listOf(
            -12.5f to 7.0f, -13.0f to 13.0f, 12.5f to 7.0f, 13.0f to 13.0f,
            -8.2f to 14.5f, 8.2f to 14.5f
        )
        for ((tx, tz) in trees) {
            emitBox(WorldBlock(tx - 0.35f, tx + 0.35f, 0f, 2.0f, tz - 0.35f, tz + 0.35f, 0xFF795548, 0xFF6D4C41, 0xFF5D4037))
            emitBox(WorldBlock(tx - 1.35f, tx + 1.35f, 1.9f, 3.3f, tz - 1.35f, tz + 1.35f, 0xFF66BB6A, 0xFF4CAF50, 0xFF43A047))
            emitBox(WorldBlock(tx - 0.85f, tx + 0.85f, 3.2f, 4.1f, tz - 0.85f, tz + 0.85f, 0xFF81C784, 0xFF66BB6A, 0xFF4CAF50))
        }

        val flowerSpots = listOf(
            -3.2f to 3.2f to 0xFFFF4081L,
            -3.8f to 6.5f to 0xFFFFEB3BL,
            3.2f to 3.2f to 0xFFAB47BCL,
            3.8f to 6.5f to 0xFFFF5252L,
            -7.5f to 4.5f to 0xFFFF4081L,
            7.5f to 4.5f to 0xFFFFEB3BL,
            -6.2f to 9.2f to 0xFF40C4FFL,
            6.2f to 9.2f to 0xFFFF7043L
        )
        for ((pos, col) in flowerSpots) {
            val (fx, fz) = pos
            emitBox(WorldBlock(fx - 0.3f, fx + 0.3f, 0f, 0.25f, fz - 0.3f, fz + 0.3f, 0xFF388E3C, 0xFF2E7D32, 0xFF1B5E20))
            emitBox(WorldBlock(fx - 0.22f, fx + 0.22f, 0.25f, 0.48f, fz - 0.22f, fz + 0.22f, col, col, col))
        }

        // Animated water fountain spray
        for (i in 0..5) {
            val phase = (animTimeSec * 2.2f + i * 0.4f) % 1f
            val angle = i * (PI.toFloat() * 2f / 6f) + animTimeSec * 0.8f
            val r = phase * 0.85f
            val wx = cos(angle) * r
            val wz = 5.2f + sin(angle) * r
            val wy = 1.45f + (1f - (phase - 0.4f) * (phase - 0.4f) * 3.5f).coerceAtLeast(0f) * 0.7f
            emitBox(WorldBlock(wx - 0.1f, wx + 0.1f, wy, wy + 0.2f, wz - 0.1f, wz + 0.1f, 0xFFB3E5FC, 0xFF4FC3F7, 0xFF29B6F6))
        }

        // 4. Stealable Mansion Items (skip already stolen items!)
        for (item in MansionLayout.allStealableItems) {
            if (collectedGlobalIds.contains(item.id)) continue
            val isNearby = item.id == nearbyItemId
            val bob = if (isNearby) sin(animTimeSec * 6f) * 0.12f else sin(animTimeSec * 2.5f + item.x) * 0.04f
            val (topC, sideA, sideB) = when (item.category) {
                StealableCategory.ELECTRONICS_THIEF -> Triple(0xFF64B5F6L, 0xFF1E88E5L, 0xFF1565C0L)
                StealableCategory.VALUABLES_BANDIT -> Triple(0xFFFFE082L, 0xFFFFB300L, 0xFFFF8F00L)
            }
            val s = if (isNearby) 0.34f else 0.26f
            emitBox(
                WorldBlock(
                    item.x - s, item.x + s,
                    item.y + bob, item.y + bob + s * 1.5f,
                    item.z - s, item.z + s,
                    topC, sideA, sideB,
                    outlineColor = if (isNearby) 0xFFFFFFFF else 0x55000000
                )
            )
            // Show label for Thief/Bandit when close or inside room
            if ((localRole == GameRole.THIEF || localRole == GameRole.BANDIT) && isNearby) {
                proj.projectWorld(Vec3(item.x, item.y + 0.95f + bob, item.z))?.let { (pt, d) ->
                    labels.add(
                        ProjectedLabel(
                            depth = d,
                            screenPos = pt,
                            text = "${item.iconLabel} ${item.bengaliName}",
                            bgColor = 0xDD152338.toInt(),
                            textColor = 0xFFFFFFFF.toInt(),
                            subText = if (GameRulesEngine.canRoleStealItem(localRole, item)) "সংগ্রহযোগ্য!" else "অন্য রোলের জিনিস"
                        )
                    )
                }
            }
        }

        // 5. Four Articulated 3D Cartoon Characters
        for (p in players) {
            val isPolice = p.playerUid == policeUid
            val isSafe = p.playerUid == safeUid
            val px = p.posX.toFloat()
            val py = p.posY.toFloat()
            val pz = p.posZ.toFloat()
            val yaw = p.yaw.toFloat()

            val swing = if (!p.seated) sin(animTimeSec * 10f + p.seatIndex) * 0.16f else 0f
            val legBaseY = if (p.seated) 0.35f else 0.18f

            // Shoes & Pants
            val shoeTop = if (isPolice) 0xFF212121 else 0xFFFFFFFF
            val shoeSide = if (isPolice) 0xFF111111 else 0xFF1565C0
            val pantsTop = if (isPolice) 0xFF1565C0 else 0xFF263238
            val pantsSide = if (isPolice) 0xFF0D47A1 else 0xFF1A2327

            // Left & right legs
            emitBox(WorldBlock(px - 0.24f, px - 0.04f, py, py + 0.16f, pz - 0.12f + swing, pz + 0.14f + swing, shoeTop, shoeSide, shoeSide), yaw, px, pz)
            emitBox(WorldBlock(px + 0.04f, px + 0.24f, py, py + 0.16f, pz - 0.12f - swing, pz + 0.14f - swing, shoeTop, shoeSide, shoeSide), yaw, px, pz)
            emitBox(WorldBlock(px - 0.24f, px - 0.04f, py + 0.16f, py + legBaseY + 0.54f, pz - 0.12f + swing * 0.5f, pz + 0.12f + swing * 0.5f, pantsTop, pantsSide, pantsSide), yaw, px, pz)
            emitBox(WorldBlock(px + 0.04f, px + 0.24f, py + 0.16f, py + legBaseY + 0.54f, pz - 0.12f - swing * 0.5f, pz + 0.12f - swing * 0.5f, pantsTop, pantsSide, pantsSide), yaw, px, pz)

            // Torso: Police uniform vs identical Blue Hoodie
            val torsoTop = if (isPolice) 0xFF1E88E5 else 0xFF2979FF
            val torsoFront = if (isPolice) 0xFF1565C0 else 0xFF1E88E5
            val torsoSide = if (isPolice) 0xFF0D47A1 else 0xFF1565C0
            val torsoBottom = py + legBaseY + 0.54f
            val torsoCeiling = torsoBottom + 0.62f

            emitBox(WorldBlock(px - 0.30f, px + 0.30f, torsoBottom, torsoCeiling, pz - 0.16f, pz + 0.16f, torsoTop, torsoFront, torsoSide), yaw, px, pz)

            // Arms
            emitBox(WorldBlock(px - 0.44f, px - 0.30f, torsoBottom + 0.05f, torsoCeiling - 0.02f, pz - 0.10f - swing, pz + 0.10f - swing, torsoFront, torsoSide, torsoSide), yaw, px, pz)
            emitBox(WorldBlock(px + 0.30f, px + 0.44f, torsoBottom + 0.05f, torsoCeiling - 0.02f, pz - 0.10f + swing, pz + 0.10f + swing, torsoFront, torsoSide, torsoSide), yaw, px, pz)

            if (isPolice) {
                // Police belt + gold buckle
                emitBox(WorldBlock(px - 0.31f, px + 0.31f, torsoBottom, torsoBottom + 0.11f, pz - 0.17f, pz + 0.17f, 0xFF212121, 0xFF111111, 0xFF111111), yaw, px, pz)
                emitBox(WorldBlock(px - 0.07f, px + 0.07f, torsoBottom + 0.01f, torsoBottom + 0.10f, pz + 0.15f, pz + 0.19f, 0xFFFFD54F, 0xFFFFB300, 0xFFFFA000), yaw, px, pz)
                // Police golden badge on chest
                emitBox(WorldBlock(px + 0.09f, px + 0.21f, torsoCeiling - 0.26f, torsoCeiling - 0.12f, pz + 0.15f, pz + 0.19f, 0xFFFFE082, 0xFFFFCA28, 0xFFFFB300), yaw, px, pz)
            } else {
                // Standard Blue Hoodie collar/hood bump on back
                emitBox(WorldBlock(px - 0.24f, px + 0.24f, torsoCeiling - 0.12f, torsoCeiling + 0.08f, pz - 0.24f, pz - 0.08f, 0xFF42A5F5, 0xFF1E88E5, 0xFF1565C0), yaw, px, pz)
            }

            // Head (identical cartoon face & hairstyle for all 4)
            val headBottom = torsoCeiling + 0.02f
            val headTop = headBottom + 0.48f
            emitBox(WorldBlock(px - 0.23f, px + 0.23f, headBottom, headTop, pz - 0.21f, pz + 0.21f, 0xFFFFDDBF, 0xFFF7C9A6, 0xFFEBB690), yaw, px, pz)
            // Hair (dark brown)
            emitBox(WorldBlock(px - 0.24f, px + 0.24f, headTop - 0.08f, headTop + 0.08f, pz - 0.23f, pz + 0.14f, 0xFF4E342E, 0xFF3E2723, 0xFF2E1B16), yaw, px, pz)

            // Police Cap ONLY for Police!
            if (isPolice) {
                emitBox(WorldBlock(px - 0.26f, px + 0.26f, headTop + 0.02f, headTop + 0.22f, pz - 0.24f, pz + 0.24f, 0xFF1565C0, 0xFF0D47A1, 0xFF0A367A), yaw, px, pz)
                emitBox(WorldBlock(px - 0.22f, px + 0.22f, headTop + 0.01f, headTop + 0.07f, pz + 0.20f, pz + 0.34f, 0xFF212121, 0xFF111111, 0xFF111111), yaw, px, pz)
                emitBox(WorldBlock(px - 0.06f, px + 0.06f, headTop + 0.09f, headTop + 0.18f, pz + 0.22f, pz + 0.26f, 0xFFFFD54F, 0xFFFFB300, 0xFFFFA000), yaw, px, pz)
            }

            // Capture net/cage animation over Thief & Bandit when Police wins!
            if (captureAnimProgress > 0f && !isPolice && !isSafe) {
                val cageY = (1f - captureAnimProgress) * 3.5f
                emitBox(
                    WorldBlock(
                        px - 0.55f, px + 0.55f,
                        py + cageY, py + cageY + 1.95f,
                        pz - 0.55f, pz + 0.55f,
                        0x55FFD54F, 0x5542A5F5, 0x551E88E5,
                        outlineColor = 0xFFFFD54F
                    )
                )
            }

            // Floating Bengali Name + PUBLIC Role badge ONLY (Police / Safe; NEVER reveal Thief or Bandit!)
            proj.projectWorld(Vec3(px, headTop + 0.55f, pz))?.let { (pt, d) ->
                val publicTag = when {
                    isPolice -> "👮 পুলিশ"
                    isSafe -> "🛡️ সেফ"
                    p.playerUid == localUid && localRole == GameRole.THIEF -> "🕵️ আপনি (চোর)"
                    p.playerUid == localUid && localRole == GameRole.BANDIT -> "🦹 আপনি (ডাকাত)"
                    else -> "❓ লুকানো রোল"
                }
                val bgCol = when {
                    isPolice -> 0xDD1565C0.toInt()
                    isSafe -> 0xDD2E7D32.toInt()
                    else -> 0xDD263238.toInt()
                }
                labels.add(
                    ProjectedLabel(
                        depth = d,
                        screenPos = pt,
                        text = p.displayName.take(12),
                        bgColor = bgCol,
                        textColor = 0xFFFFFFFF.toInt(),
                        subText = publicTag
                    )
                )
            }
        }

        // Painter's algorithm sort (far to near)
        polys.sortByDescending { it.depth }
        for (poly in polys) {
            val path = Path().apply {
                moveTo(poly.points[0].x, poly.points[0].y)
                for (i in 1 until poly.points.size) {
                    lineTo(poly.points[i].x, poly.points[i].y)
                }
                close()
            }
            drawPath(path = path, color = poly.fill)
            poly.stroke?.let {
                drawPath(path = path, color = it, style = Stroke(width = 1.4f))
            }
        }

        // Draw floating labels sorted far to near
        labels.sortByDescending { it.depth }
        val nc = drawContext.canvas.nativeCanvas
        for (lbl in labels) {
            val w = maxOf(labelPaint.measureText(lbl.text), lbl.subText?.let { subPaint.measureText(it) } ?: 0f) + 28f
            val h = if (lbl.subText != null) 62f else 38f
            val left = lbl.screenPos.x - w / 2f
            val top = lbl.screenPos.y - h
            badgeBgPaint.color = lbl.bgColor
            nc.drawRoundRect(left, top, left + w, top + h, 14f, 14f, badgeBgPaint)
            labelPaint.color = lbl.textColor
            nc.drawText(lbl.text, lbl.screenPos.x, top + 26f, labelPaint)
            lbl.subText?.let { sub ->
                subPaint.color = 0xFFFFE082.toInt()
                nc.drawText(sub, lbl.screenPos.x, top + 52f, subPaint)
            }
        }
    }
}
