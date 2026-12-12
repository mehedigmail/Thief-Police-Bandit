package com.example.data

import kotlin.math.atan2
import kotlin.math.hypot

data class ChairPose(
    val seatIndex: Int,
    val x: Float,
    val z: Float,
    val yaw: Float
)

data class BoxCollider(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float
)

data class WorldBlock(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val minZ: Float,
    val maxZ: Float,
    val topColor: Long,
    val sideColorA: Long,
    val sideColorB: Long,
    val outlineColor: Long = 0x33000000
)

object MansionLayout {
    const val TABLE_X = 0f
    const val TABLE_Z = 10.2f

    // 4 chairs symmetrically placed around the circular table facing inward
    val chairs: List<ChairPose> = listOf(
        ChairPose(0, -2.35f, 10.2f, 90f),
        ChairPose(1, 0f, 12.55f, 180f),
        ChairPose(2, 2.35f, 10.2f, -90f),
        ChairPose(3, 0f, 7.85f, 0f)
    )

    fun chairPosition(seatIndex: Int): ChairPose =
        chairs[seatIndex.coerceIn(0, 3)]

    // World boundaries (Courtyard + Mansion)
    const val WORLD_MIN_X = -15.5f
    const val WORLD_MAX_X = 15.5f
    const val WORLD_MIN_Z = -15.2f
    const val WORLD_MAX_Z = 16.5f

    // Solid wall segments with wide, comfortable doorways
    val wallColliders: List<BoxCollider> = listOf(
        // Mansion outer back wall
        BoxCollider(-14.6f, 14.6f, -15.6f, -15.0f),
        // Mansion outer left & right walls
        BoxCollider(-14.8f, -14.2f, -15.4f, 1.8f),
        BoxCollider(14.2f, 14.8f, -15.4f, 1.8f),
        // Mansion front wall (doorway at x in -2.1..2.1)
        BoxCollider(-14.6f, -2.1f, 1.2f, 1.8f),
        BoxCollider(2.1f, 14.6f, 1.2f, 1.8f),

        // Interior wall between Kitchen (-14.5..-5.5) and Drawing Room (-5.5..5.5) with doorway z in -3.8..-0.6
        BoxCollider(-5.8f, -5.2f, -5.5f, -3.8f),
        BoxCollider(-5.8f, -5.2f, -0.6f, 1.4f),

        // Interior wall between Drawing Room and Office Room (5.5..14.5) with doorway z in -3.8..-0.6
        BoxCollider(5.2f, 5.8f, -5.5f, -3.8f),
        BoxCollider(5.2f, 5.8f, -0.6f, 1.4f),

        // Interior wall separating front rooms from Bedroom & Safe Room at z = -5.5
        // Doorway Kitchen -> Bedroom (x in -11.5..-8.2)
        // Doorway Drawing Room -> Bedroom (x in -4.3..-1.3)
        // Doorway Drawing Room -> Safe Room (x in 1.3..4.3)
        // Doorway Office -> Safe Room (x in 8.2..11.5)
        BoxCollider(-14.5f, -11.5f, -5.8f, -5.2f),
        BoxCollider(-8.2f, -4.3f, -5.8f, -5.2f),
        BoxCollider(-1.3f, 1.3f, -5.8f, -5.2f),
        BoxCollider(4.3f, 8.2f, -5.8f, -5.2f),
        BoxCollider(11.5f, 14.5f, -5.8f, -5.2f),

        // Wall between Bedroom and Safe Room at x = 0, z in -15.2..-5.5 (with small back doorway or solid)
        BoxCollider(-0.3f, 0.3f, -15.2f, -11.8f),
        BoxCollider(-0.3f, 0.3f, -8.8f, -5.5f),

        // Fountain & Circular Table colliders
        BoxCollider(-1.3f, 1.3f, 3.9f, 6.5f),
        BoxCollider(-1.1f, 1.1f, 9.1f, 11.3f)
    )

    // Decorative & structural 3D blocks for walls & furniture
    val architectureAndFurniture: List<WorldBlock> = buildList {
        // Walls (cream terracotta exterior, soft pastel interior)
        val wallTop = 0xFFFFE0B2
        val wallFront = 0xFFF2B880
        val wallSide = 0xFFE09F67
        val h = 3.2f
        wallColliders.dropLast(2).forEach { c ->
            add(WorldBlock(c.minX, c.maxX, 0f, h, c.minZ, c.maxZ, wallTop, wallFront, wallSide))
        }

        // Mansion porch pillars & arch header
        add(WorldBlock(-2.4f, -1.9f, 0f, 3.3f, 1.2f, 2.2f, 0xFFFFF8E1, 0xFFECE0C8, 0xFFD9C9AB))
        add(WorldBlock(1.9f, 2.4f, 0f, 3.3f, 1.2f, 2.2f, 0xFFFFF8E1, 0xFFECE0C8, 0xFFD9C9AB))
        add(WorldBlock(-2.5f, 2.5f, 2.85f, 3.55f, 1.15f, 2.25f, 0xFFD87A4A, 0xFFC56639, 0xFFB0552C))

        // --- COURTYARD ---
        // Circular table
        add(WorldBlock(-1.05f, 1.05f, 0.72f, 0.92f, 9.15f, 11.25f, 0xFFD79B5A, 0xFFB67B3E, 0xFF9C662F))
        add(WorldBlock(-0.28f, 0.28f, 0f, 0.72f, 9.92f, 10.48f, 0xFF9C662F, 0xFF845423, 0xFF6F451B))
        // 4 chairs
        chairs.forEach { ch ->
            add(WorldBlock(ch.x - 0.45f, ch.x + 0.45f, 0.35f, 0.50f, ch.z - 0.45f, ch.z + 0.45f, 0xFF8D5524, 0xFF75451C, 0xFF603715))
            // Chair backrest away from table
            val dx = ch.x - TABLE_X
            val dz = ch.z - TABLE_Z
            val dist = hypot(dx, dz).coerceAtLeast(0.01f)
            val bx = ch.x + (dx / dist) * 0.36f
            val bz = ch.z + (dz / dist) * 0.36f
            add(WorldBlock(bx - 0.25f, bx + 0.25f, 0.50f, 1.22f, bz - 0.25f, bz + 0.25f, 0xFFA26430, 0xFF8A5222, 0xFF724118))
        }

        // Fountain tiers
        add(WorldBlock(-1.35f, 1.35f, 0f, 0.42f, 3.85f, 6.55f, 0xFFCFD8DC, 0xFFB0BEC5, 0xFF90A4AE))
        add(WorldBlock(-1.05f, 1.05f, 0.42f, 0.55f, 4.15f, 6.25f, 0xFF4FC3F7, 0xFF29B6F6, 0xFF039BE5))
        add(WorldBlock(-0.42f, 0.42f, 0.55f, 1.38f, 4.78f, 5.62f, 0xFFECEFF1, 0xFFCFD8DC, 0xFFB0BEC5))

        // Garden lamp posts
        val lamps = listOf(-4.5f to 4.2f, 4.5f to 4.2f, -5.5f to 11.0f, 5.5f to 11.0f)
        lamps.forEach { (lx, lz) ->
            add(WorldBlock(lx - 0.14f, lx + 0.14f, 0f, 2.3f, lz - 0.14f, lz + 0.14f, 0xFF455A64, 0xFF37474F, 0xFF263238))
            add(WorldBlock(lx - 0.30f, lx + 0.30f, 2.3f, 2.75f, lz - 0.30f, lz + 0.30f, 0xFFFFF176, 0xFFFFEE58, 0xFFFDD835))
        }

        // --- 1. DRAWING ROOM (Center front: x -5..5, z -5..1) ---
        // Red Sofa
        add(WorldBlock(-4.4f, -1.6f, 0f, 0.62f, -4.6f, -3.4f, 0xFFE53935, 0xFFC62828, 0xFFB71C1C))
        add(WorldBlock(-4.4f, -1.6f, 0.62f, 1.25f, -4.6f, -4.2f, 0xFFEF5350, 0xFFD32F2F, 0xFFC62828))
        // Coffee Table
        add(WorldBlock(-2.4f, 0.2f, 0f, 0.56f, -2.5f, -1.2f, 0xFFBCAAA4, 0xFF8D6E63, 0xFF6D4C41))
        // TV Stand on right side of Drawing Room
        add(WorldBlock(2.2f, 4.6f, 0f, 0.72f, -4.8f, -3.8f, 0xFF5D4037, 0xFF4E342E, 0xFF3E2723))

        // --- 2. KITCHEN (Left front: x -14..-6, z -5..1) ---
        // Kitchen Counter
        add(WorldBlock(-13.8f, -12.2f, 0f, 0.95f, -4.8f, 0.6f, 0xFFECEFF1, 0xFFCFD8DC, 0xFFB0BEC5))
        // Fridge
        add(WorldBlock(-13.9f, -12.4f, 0.95f, 2.4f, -4.8f, -3.4f, 0xFFE0F7FA, 0xFFB2EBF2, 0xFF80DEEA))
        // Kitchen Dining Table & Chairs
        add(WorldBlock(-10.2f, -7.8f, 0f, 0.80f, -2.2f, -0.2f, 0xFFFFCC80, 0xFFFFB74D, 0xFFFFA726))
        add(WorldBlock(-10.8f, -10.3f, 0f, 0.55f, -1.5f, -0.9f, 0xFF8D6E63, 0xFF6D4C41, 0xFF5D4037))
        add(WorldBlock(-7.7f, -7.2f, 0f, 0.55f, -1.5f, -0.9f, 0xFF8D6E63, 0xFF6D4C41, 0xFF5D4037))

        // --- 3. BEDROOM (Left back: x -14..-1, z -15..-6) ---
        // Bed
        add(WorldBlock(-13.6f, -9.8f, 0f, 0.62f, -14.6f, -11.4f, 0xFF9575CD, 0xFF7E57C2, 0xFF673AB7))
        add(WorldBlock(-13.4f, -12.4f, 0.62f, 0.90f, -14.3f, -11.7f, 0xFFFFFFFF, 0xFFE8EAF6, 0xFFC5CAE9))
        // Cupboard / Almirah
        add(WorldBlock(-4.4f, -1.8f, 0f, 2.35f, -14.8f, -13.6f, 0xFF8D6E63, 0xFF6D4C41, 0xFF5D4037))
        // Dressing Table
        add(WorldBlock(-8.5f, -5.8f, 0f, 0.85f, -14.7f, -13.7f, 0xFFD7CCC8, 0xFFBCAAA4, 0xFFA1887F))

        // --- 4. OFFICE ROOM (Right front: x 6..14, z -5..1) ---
        // Office Desk
        add(WorldBlock(8.2f, 12.2f, 0f, 0.85f, -4.2f, -2.6f, 0xFFA1887F, 0xFF8D6E63, 0xFF6D4C41))
        // Office Chair
        add(WorldBlock(9.7f, 10.7f, 0f, 0.95f, -2.3f, -1.5f, 0xFF37474F, 0xFF263238, 0xFF1C252A))
        // Bookshelf / Cupboard
        add(WorldBlock(12.8f, 14.0f, 0f, 2.3f, -4.8f, -0.2f, 0xFF795548, 0xFF5D4037, 0xFF4E342E))

        // --- 5. SAFE ROOM (Right back: x 1..14, z -15..-6) ---
        // Heavy Steel Vault Safe
        add(WorldBlock(11.4f, 13.8f, 0f, 2.35f, -14.6f, -12.4f, 0xFF607D8B, 0xFF455A64, 0xFF37474F))
        // Treasure Display Pedestals
        add(WorldBlock(5.5f, 7.3f, 0f, 0.82f, -13.8f, -12.2f, 0xFFFFE082, 0xFFFFCA28, 0xFFFFB300))
        add(WorldBlock(8.2f, 10.0f, 0f, 0.82f, -11.2f, -9.6f, 0xFFB2EBF2, 0xFF80DEEA, 0xFF4DD0E1))
    }

    // Stealable items strictly divided between Thief (Electronics) and Bandit (Money & Gold/Diamonds)
    val allStealableItems: List<MansionItem> = listOf(
        // THIEF ITEMS (Electronics & expensive household devices)
        MansionItem("item_tv", "টেলিভিশন", MansionRoomId.DRAWING_ROOM, StealableCategory.ELECTRONICS_THIEF, 3.4f, 0.85f, -4.3f, "📺"),
        MansionItem("item_laptop", "ল্যাপটপ", MansionRoomId.DRAWING_ROOM, StealableCategory.ELECTRONICS_THIEF, -1.1f, 0.65f, -1.8f, "💻"),
        MansionItem("item_coffee_maker", "স্মার্ট কফি মেকার", MansionRoomId.KITCHEN, StealableCategory.ELECTRONICS_THIEF, -12.5f, 1.05f, -1.4f, "☕"),
        MansionItem("item_camera", "ডিএসএলআর ক্যামেরা", MansionRoomId.BEDROOM, StealableCategory.ELECTRONICS_THIEF, -7.2f, 0.92f, -14.1f, "📷"),
        MansionItem("item_watch", "দামি হাতঘড়ি", MansionRoomId.BEDROOM, StealableCategory.ELECTRONICS_THIEF, -10.4f, 0.68f, -12.5f, "⌚"),
        MansionItem("item_desktop", "ডেস্কটপ কম্পিউটার", MansionRoomId.OFFICE_ROOM, StealableCategory.ELECTRONICS_THIEF, 10.2f, 0.95f, -3.4f, "🖥️"),
        MansionItem("item_tablet", "দামি ট্যাবলেট", MansionRoomId.OFFICE_ROOM, StealableCategory.ELECTRONICS_THIEF, 8.8f, 0.92f, -3.3f, "📱"),

        // BANDIT ITEMS (Cash, gold bars, gold jewelry, diamonds, gemstones)
        MansionItem("item_gem_display", "মূল্যবান রত্ন", MansionRoomId.DRAWING_ROOM, StealableCategory.VALUABLES_BANDIT, -3.0f, 0.72f, -3.9f, "💠"),
        MansionItem("item_kitchen_cash", "নগদ টাকা", MansionRoomId.KITCHEN, StealableCategory.VALUABLES_BANDIT, -9.0f, 0.86f, -1.2f, "💵"),
        MansionItem("item_gold_jewelry", "সোনার গহনা", MansionRoomId.BEDROOM, StealableCategory.VALUABLES_BANDIT, -3.1f, 0.95f, -13.9f, "💍"),
        MansionItem("item_briefcase_cash", "টাকার ব্রিফকেস", MansionRoomId.OFFICE_ROOM, StealableCategory.VALUABLES_BANDIT, 11.6f, 0.92f, -3.4f, "💼"),
        MansionItem("item_gold_bars", "সোনার বার", MansionRoomId.SAFE_ROOM, StealableCategory.VALUABLES_BANDIT, 6.4f, 0.92f, -13.0f, "🪙"),
        MansionItem("item_diamonds", "হীরা (ডায়মন্ড)", MansionRoomId.SAFE_ROOM, StealableCategory.VALUABLES_BANDIT, 9.1f, 0.92f, -10.4f, "💎"),
        MansionItem("item_vault_cash", "ভল্টের নগদ টাকা", MansionRoomId.SAFE_ROOM, StealableCategory.VALUABLES_BANDIT, 10.8f, 0.50f, -13.4f, "💰")
    )

    fun roomAt(x: Float, z: Float): MansionRoomId {
        if (z > 1.5f) return MansionRoomId.COURTYARD
        return when {
            z <= -5.5f && x < 0f -> MansionRoomId.BEDROOM
            z <= -5.5f && x >= 0f -> MansionRoomId.SAFE_ROOM
            x < -5.5f -> MansionRoomId.KITCHEN
            x > 5.5f -> MansionRoomId.OFFICE_ROOM
            else -> MansionRoomId.DRAWING_ROOM
        }
    }

    fun resolveCollision(nextX: Float, nextZ: Float, radius: Float = 0.45f): Pair<Float, Float> {
        var rx = nextX.coerceIn(WORLD_MIN_X, WORLD_MAX_X)
        var rz = nextZ.coerceIn(WORLD_MIN_Z, WORLD_MAX_Z)
        for (c in wallColliders) {
            val closestX = rx.coerceIn(c.minX, c.maxX)
            val closestZ = rz.coerceIn(c.minZ, c.maxZ)
            val dx = rx - closestX
            val dz = rz - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < radius * radius) {
                val dist = kotlin.math.sqrt(distSq)
                if (dist > 0.0001f) {
                    val push = radius - dist
                    rx += (dx / dist) * push
                    rz += (dz / dist) * push
                } else {
                    // Push out along shallowest axis
                    val leftPen = kotlin.math.abs(rx - c.minX)
                    val rightPen = kotlin.math.abs(c.maxX - rx)
                    val topPen = kotlin.math.abs(rz - c.minZ)
                    val botPen = kotlin.math.abs(c.maxZ - rz)
                    val minPen = minOf(leftPen, rightPen, topPen, botPen)
                    when (minPen) {
                        leftPen -> rx = c.minX - radius
                        rightPen -> rx = c.maxX + radius
                        topPen -> rz = c.minZ - radius
                        else -> rz = c.maxZ + radius
                    }
                }
            }
        }
        return rx to rz
    }

    fun yawTowards(fromX: Float, fromZ: Float, toX: Float, toZ: Float): Float {
        return Math.toDegrees(atan2((toX - fromX).toDouble(), (toZ - fromZ).toDouble())).toFloat()
    }
}
