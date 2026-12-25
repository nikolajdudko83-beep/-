package com.example.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.data.ConnectionType
import com.example.data.MaterialSpec
import com.example.data.MaterialsCatalog
import com.example.data.MechConnection
import com.example.data.MechPart
import com.example.data.PartShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z)
        return if (len < 1e-6f) Vec3(0f, 1f, 0f) else Vec3(x / len, y / len, z / len)
    }
}

data class Camera3D(
    val yawDeg: Float = 38f,
    val pitchDeg: Float = 26f,
    val distance: Float = 9.5f,
    val targetX: Float = 0f,
    val targetY: Float = 0.85f,
    val targetZ: Float = 0f,
)

enum class ViewportRenderMode(val labelRu: String) {
    SOLID("Шейдинг"),
    WIREFRAME("Чертёж"),
    THERMAL("Теплокарта"),
}

data class ProjectedPartBounds(
    val partId: String,
    val center: Offset,
    val radiusPx: Float,
    val depth: Float,
)

data class RenderParticle(
    val x: Float,
    val y: Float,
    val z: Float,
    val size: Float,
    val color: Color,
    val alpha: Float,
)

object Mech3DRenderer {

    private val lightDir = Vec3(0.45f, 0.78f, 0.42f).normalized()
    private val rimLightDir = Vec3(-0.65f, 0.35f, -0.55f).normalized()

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF7F93A4)): Color {
        return try {
            val clean = hex.trim().removePrefix("#")
            val value = clean.toLong(16)
            when (clean.length) {
                6 -> Color((0xFF000000L or value).toInt())
                8 -> Color(value.toInt())
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun rotateEuler(v: Vec3, rxDeg: Float, ryDeg: Float, rzDeg: Float): Vec3 {
        val rx = (rxDeg * PI / 180.0).toFloat()
        val ry = (ryDeg * PI / 180.0).toFloat()
        val rz = (rzDeg * PI / 180.0).toFloat()

        // X
        var y = v.y * cos(rx) - v.z * sin(rx)
        var z = v.y * sin(rx) + v.z * cos(rx)
        var x = v.x

        // Y
        val x2 = x * cos(ry) + z * sin(ry)
        val z2 = -x * sin(ry) + z * cos(ry)
        x = x2; z = z2

        // Z
        val x3 = x * cos(rz) - y * sin(rz)
        val y3 = x * sin(rz) + y * cos(rz)
        return Vec3(x3, y3, z)
    }

    fun project(p: Vec3, cam: Camera3D, w: Float, h: Float): Triple<Float, Float, Float>? {
        val yaw = (cam.yawDeg * PI / 180.0).toFloat()
        val pitch = (cam.pitchDeg * PI / 180.0).toFloat()

        val dx = p.x - cam.targetX
        val dy = p.y - cam.targetY
        val dz = p.z - cam.targetZ

        // Rotate around Y (yaw)
        val x1 = dx * cos(yaw) - dz * sin(yaw)
        val z1 = dx * sin(yaw) + dz * cos(yaw)

        // Rotate around X (pitch)
        val y2 = dy * cos(pitch) - z1 * sin(pitch)
        val z2 = dy * sin(pitch) + z1 * cos(pitch) + cam.distance

        if (z2 <= 0.35f) return null
        val fov = min(w, h) * 1.15f
        val sx = w * 0.5f + (x1 / z2) * fov
        val sy = h * 0.5f - (y2 / z2) * fov
        return Triple(sx, sy, z2)
    }

    private data class Face3D(
        val verts: List<Vec3>,
        val color: Color,
        val emissive: Color = Color.Transparent,
        val metallic: Float = 0.5f,
        val strokeColor: Color = Color(0x33FFFFFF),
        val drawEdges: Boolean = true,
    )

    private fun boxFaces(hx: Float, hy: Float, hz: Float, col: Color, emissive: Color, met: Float): List<Face3D> {
        val p000 = Vec3(-hx, -hy, -hz)
        val p100 = Vec3(hx, -hy, -hz)
        val p110 = Vec3(hx, hy, -hz)
        val p010 = Vec3(-hx, hy, -hz)
        val p001 = Vec3(-hx, -hy, hz)
        val p101 = Vec3(hx, -hy, hz)
        val p111 = Vec3(hx, hy, hz)
        val p011 = Vec3(-hx, hy, hz)
        return listOf(
            Face3D(listOf(p001, p101, p111, p011), col, emissive, met), // front
            Face3D(listOf(p100, p000, p010, p110), col, emissive, met), // back
            Face3D(listOf(p011, p111, p110, p010), col, emissive, met), // top
            Face3D(listOf(p000, p100, p101, p001), col, emissive, met), // bottom
            Face3D(listOf(p101, p100, p110, p111), col, emissive, met), // right
            Face3D(listOf(p000, p001, p011, p010), col, emissive, met), // left
        )
    }

    private fun prismFaces(sides: Int, rTop: Float, rBot: Float, hy: Float, col: Color, emissive: Color, met: Float, zAxis: Boolean = false): List<Face3D> {
        val faces = mutableListOf<Face3D>()
        val top = mutableListOf<Vec3>()
        val bot = mutableListOf<Vec3>()
        for (i in 0 until sides) {
            val a = (2.0 * PI * i / sides).toFloat()
            val ct = cos(a); val st = sin(a)
            if (zAxis) {
                top += Vec3(ct * rTop, st * rTop, hy)
                bot += Vec3(ct * rBot, st * rBot, -hy)
            } else {
                top += Vec3(ct * rTop, hy, st * rTop)
                bot += Vec3(ct * rBot, -hy, st * rBot)
            }
        }
        for (i in 0 until sides) {
            val n = (i + 1) % sides
            faces += Face3D(listOf(bot[i], bot[n], top[n], top[i]), col, emissive, met)
        }
        if (rTop > 0.01f) faces += Face3D(top, col, emissive, met)
        if (rBot > 0.01f) faces += Face3D(bot.reversed(), col, emissive, met)
        return faces
    }

    private fun buildPartFaces(
        part: MechPart,
        baseColor: Color,
        emissive: Color,
        metallic: Float,
        timeSec: Float,
    ): List<Face3D> {
        val s = part.spawnProgress.coerceIn(0.05f, 1f)
        val hx = part.sx * 0.5f * s
        val hy = part.sy * 0.5f * s
        val hz = part.sz * 0.5f * s

        val rawFaces = when (part.shape) {
            PartShape.BOX, PartShape.PLATE, PartShape.ARMOR_PLATE, PartShape.BATTERY, PartShape.CONVEYOR ->
                boxFaces(hx, hy, hz, baseColor, emissive, metallic)
            PartShape.SOLAR_PANEL ->
                boxFaces(hx, hy, hz, lerp(baseColor, Color(0xFF0A4D8C), 0.72f), Color(0x2200E5FF), 0.85f)
            PartShape.CYLINDER, PartShape.SHAFT, PartShape.PISTON, PartShape.PIPE, PartShape.HAB_MODULE ->
                prismFaces(10, min(hx, hz).coerceAtLeast(0.08f), min(hx, hz).coerceAtLeast(0.08f), hy, baseColor, emissive, metallic)
            PartShape.HEX_PRISM, PartShape.VALVE, PartShape.SERVO, PartShape.CAPACITOR ->
                prismFaces(6, min(hx, hz).coerceAtLeast(0.1f), min(hx, hz).coerceAtLeast(0.1f), hy, baseColor, emissive, metallic)
            PartShape.CONE, PartShape.NOZZLE, PartShape.ANTENNA ->
                prismFaces(10, min(hx, hz) * 0.16f, min(hx, hz).coerceAtLeast(0.1f), hy, baseColor, emissive, metallic)
            PartShape.COOLING_TOWER ->
                prismFaces(12, min(hx, hz) * 0.62f, min(hx, hz) * 1.05f, hy, baseColor, emissive, metallic)
            PartShape.SPHERE, PartShape.SENSOR ->
                prismFaces(8, min(hx, hy) * 0.82f, min(hx, hy) * 0.82f, hy * 0.65f, baseColor, Color(0x5500E5FF), metallic)
            PartShape.REACTOR_CORE -> {
                val pulse = 0.55f + 0.35f * sin(timeSec * 3.8f)
                prismFaces(8, min(hx, hz) * 0.88f, min(hx, hz) * 0.88f, hy, Color(0xFF00E5FF), Color(0xFF00E5FF).copy(alpha = pulse), 0.6f)
            }
            PartShape.GEAR, PartShape.WHEEL, PartShape.ROTOR -> {
                val r = max(hx, hy)
                val thick = hz.coerceAtLeast(0.1f)
                val spin = part.animAngle * 180f / PI.toFloat()
                val ring = prismFaces(12, r * 0.92f, r * 0.92f, thick, baseColor, emissive, metallic, zAxis = true)
                val hub = prismFaces(6, r * 0.34f, r * 0.34f, thick * 1.35f, lerp(baseColor, Color.White, 0.25f), emissive, metallic, zAxis = true)
                val spokes = (0 until 4).flatMap { i ->
                    val ang = spin * PI.toFloat() / 180f + i * PI.toFloat() / 2f
                    val ox = cos(ang) * r * 0.7f
                    val oy = sin(ang) * r * 0.7f
                    boxFaces(r * 0.24f, r * 0.11f, thick * 0.92f, lerp(baseColor, Color(0xFFFFB74D), 0.2f), emissive, metallic).map { f ->
                        f.copy(verts = f.verts.map { v ->
                            val rv = rotateEuler(v, 0f, 0f, spin + i * 90f)
                            Vec3(rv.x + ox, rv.y + oy, rv.z)
                        })
                    }
                }
                ring + hub + spokes
            }
            PartShape.TURBINE -> {
                val r = min(hx, hy).coerceAtLeast(0.28f)
                val hub = prismFaces(10, r, r * 0.82f, hz, baseColor, emissive, metallic, zAxis = true)
                val core = prismFaces(8, r * 0.4f, r * 0.4f, hz * 1.25f, Color(0xFFFF9100), Color(0x66FF9100), 0.9f, zAxis = true)
                hub + core
            }
            PartShape.GENERATOR, PartShape.TRANSFORMER, PartShape.PUMP -> {
                val body = boxFaces(hx, hy * 0.82f, hz, baseColor, emissive, metallic)
                val cap = boxFaces(hx * 0.65f, hy * 0.25f, hz * 0.65f, lerp(baseColor, Color(0xFFFF9100), 0.35f), emissive, 0.9f)
                    .map { f -> f.copy(verts = f.verts.map { it + Vec3(0f, hy * 0.9f, 0f) }) }
                body + cap
            }
            PartShape.RADIATOR -> {
                val fins = (-2..2).flatMap { i ->
                    boxFaces(hx * 0.95f, hy, hz * 0.11f, baseColor, emissive, metallic)
                        .map { f -> f.copy(verts = f.verts.map { it + Vec3(0f, 0f, i * hz * 0.42f) }) }
                }
                fins
            }
            PartShape.FRAME -> {
                val top = boxFaces(hx, hy * 0.28f, hz, baseColor, emissive, metallic)
                val base = boxFaces(hx * 0.85f, hy * 0.22f, hz * 0.85f, lerp(baseColor, Color.Black, 0.25f), emissive, metallic)
                    .map { f -> f.copy(verts = f.verts.map { it - Vec3(0f, hy * 0.6f, 0f) }) }
                top + base
            }
            PartShape.ROBOT_ARM -> {
                val lower = boxFaces(hx * 0.42f, hy * 0.55f, hz * 0.42f, baseColor, emissive, metallic)
                val upper = boxFaces(hx * 0.32f, hy * 0.55f, hz * 0.32f, lerp(baseColor, Color(0xFFFF9100), 0.35f), emissive, 0.85f)
                    .map { f ->
                        val swing = sin(timeSec * 1.9f + part.px) * 18f
                        f.copy(verts = f.verts.map { rotateEuler(it, 0f, 0f, swing) + Vec3(hx * 0.45f, hy * 0.72f, 0f) })
                    }
                lower + upper
            }
        }

        // Apply part's own rotation & animated motion
        val animRx = 0f
        val animRy = if (part.shape == PartShape.TURBINE || part.shape == PartShape.ROTOR || part.shape == PartShape.ANTENNA) {
            part.animAngle * 180f / PI.toFloat()
        } else 0f
        val animRz = if (part.shape == PartShape.GEAR || part.shape == PartShape.WHEEL) {
            part.animAngle * 180f / PI.toFloat()
        } else 0f
        val pistonBounce = if (part.shape == PartShape.PISTON) sin(part.animAngle * 2.5f) * 0.14f else 0f

        return rawFaces.map { face ->
            face.copy(
                verts = face.verts.map { v ->
                    val r = rotateEuler(v, part.rx + animRx, part.ry + animRy, part.rz + animRz)
                    Vec3(r.x + part.px, r.y + part.py + pistonBounce, r.z + part.pz)
                }
            )
        }
    }

    private fun thermalColor(tempC: Float): Color {
        return when {
            tempC < 40f -> Color(0xFF1565C0)
            tempC < 120f -> lerp(Color(0xFF1565C0), Color(0xFF00E5FF), (tempC - 40f) / 80f)
            tempC < 300f -> lerp(Color(0xFF00E5FF), Color(0xFFFFD600), (tempC - 120f) / 180f)
            tempC < 650f -> lerp(Color(0xFFFFD600), Color(0xFFFF6D00), (tempC - 300f) / 350f)
            else -> lerp(Color(0xFFFF6D00), Color(0xFFFF1744), ((tempC - 650f) / 500f).coerceIn(0f, 1f))
        }
    }

    fun DrawScope.drawMechScene(
        parts: List<MechPart>,
        connections: List<MechConnection>,
        materials: List<MaterialSpec>,
        camera: Camera3D,
        selectedPartId: String?,
        renderMode: ViewportRenderMode,
        timeSec: Float,
        showGrid: Boolean = true,
        particles: List<RenderParticle> = emptyList(),
    ): List<ProjectedPartBounds> {
        val w = size.width
        val h = size.height

        // Deep radial vignette backdrop
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF121D2B), Color(0xFF090E15), Color(0xFF05080C)),
                center = Offset(w * 0.5f, h * 0.42f),
                radius = max(w, h) * 0.78f,
            )
        )

        // Blueprint grid floor
        if (showGrid) {
            val gridRange = 5
            for (i in -gridRange..gridRange) {
                val isAxis = i == 0
                val col = when {
                    isAxis -> Color(0x6600E5FF)
                    else -> Color(0x1E4D6B8A)
                }
                val stroke = if (isAxis) 1.5f else 1f
                val a1 = project(Vec3(i.toFloat(), 0f, -gridRange.toFloat()), camera, w, h)
                val b1 = project(Vec3(i.toFloat(), 0f, gridRange.toFloat()), camera, w, h)
                if (a1 != null && b1 != null) drawLine(col, Offset(a1.first, a1.second), Offset(b1.first, b1.second), stroke)

                val a2 = project(Vec3(-gridRange.toFloat(), 0f, i.toFloat()), camera, w, h)
                val b2 = project(Vec3(gridRange.toFloat(), 0f, i.toFloat()), camera, w, h)
                if (a2 != null && b2 != null) drawLine(col, Offset(a2.first, a2.second), Offset(b2.first, b2.second), stroke)
            }
        }

        // Connection beams (power, coolant, shaft, sensor automation)
        val byId = parts.associateBy { it.id }
        connections.forEach { conn ->
            val a = byId[conn.fromId] ?: return@forEach
            val b = byId[conn.toId] ?: return@forEach
            val pa = project(Vec3(a.px, a.py, a.pz), camera, w, h) ?: return@forEach
            val pb = project(Vec3(b.px, b.py, b.pz), camera, w, h) ?: return@forEach
            val c = parseHexColor(conn.type.colorHex)
            val strokeW = when (conn.type) {
                ConnectionType.WIRE, ConnectionType.PIPE -> 3.4f
                ConnectionType.SHAFT -> 4.2f
                else -> 2.4f
            }
            val dash = when (conn.type) {
                ConnectionType.SENSOR_LINK -> PathEffect.dashPathEffect(floatArrayOf(10f, 8f), -timeSec * 36f)
                ConnectionType.WIRE -> PathEffect.dashPathEffect(floatArrayOf(16f, 8f), -timeSec * 52f)
                else -> null
            }
            drawLine(
                color = c.copy(alpha = 0.85f),
                start = Offset(pa.first, pa.second),
                end = Offset(pb.first, pb.second),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
                pathEffect = dash,
            )
            // Animated pulse dot traveling along connection
            if (conn.type == ConnectionType.WIRE || conn.type == ConnectionType.PIPE || conn.type == ConnectionType.SENSOR_LINK) {
                val t = (timeSec * 0.9f + conn.hashCode() * 0.13f) % 1f
                val u = if (t < 0f) t + 1f else t
                val px = pa.first + (pb.first - pa.first) * u
                val py = pa.second + (pb.second - pa.second) * u
                drawCircle(c, radius = 5.2f, center = Offset(px, py))
                drawCircle(Color.White, radius = 2.2f, center = Offset(px, py))
            }
        }

        // Collect all faces across all parts for global Painter depth sort
        data class DrawnFace(
            val pts: List<Offset>,
            val depth: Float,
            val fill: Color,
            val stroke: Color,
            val wireframe: Boolean,
        )

        val drawnFaces = mutableListOf<DrawnFace>()
        val bounds = mutableListOf<ProjectedPartBounds>()

        parts.forEach { part ->
            val mat = MaterialsCatalog.resolve(part.materialId, materials)
            val isSelected = part.id == selectedPartId
            val baseCol = when (renderMode) {
                ViewportRenderMode.THERMAL -> thermalColor(part.temperatureC)
                ViewportRenderMode.WIREFRAME -> Color(0xFF00E5FF)
                ViewportRenderMode.SOLID -> parseHexColor(mat.colorHex)
            }
            val emissive = when {
                isSelected -> Color(0x3800E5FF)
                part.shape == PartShape.REACTOR_CORE -> Color(0x5500E5FF)
                part.temperatureC > 450f && renderMode == ViewportRenderMode.SOLID -> Color(0x55FF5722)
                else -> Color.Transparent
            }

            // Hit bounds projection
            val pc = project(Vec3(part.px, part.py, part.pz), camera, w, h)
            if (pc != null) {
                val fov = min(w, h) * 1.15f
                val approxRad = (max(part.sx, max(part.sy, part.sz)) * 0.55f / pc.third) * fov
                bounds += ProjectedPartBounds(part.id, Offset(pc.first, pc.second), approxRad.coerceIn(22f, 160f), pc.third)
            }

            val faces = buildPartFaces(part, baseCol, emissive, mat.metallic, timeSec)
            faces.forEach { face ->
                val proj = face.verts.mapNotNull { project(it, camera, w, h) }
                if (proj.size != face.verts.size || proj.size < 3) return@forEach

                // Face normal for lighting
                val e1 = face.verts[1] - face.verts[0]
                val e2 = face.verts[2] - face.verts[0]
                val normal = e1.cross(e2).normalized()

                val diff = max(0f, abs(normal.dot(lightDir))) * 0.68f
                val rim = max(0f, abs(normal.dot(rimLightDir))) * 0.25f * face.metallic
                val shade = (0.28f + diff + rim).coerceIn(0.2f, 1.15f)

                val lit = Color(
                    red = (face.color.red * shade + face.emissive.red * face.emissive.alpha).coerceIn(0f, 1f),
                    green = (face.color.green * shade + face.emissive.green * face.emissive.alpha).coerceIn(0f, 1f),
                    blue = (face.color.blue * shade + face.emissive.blue * face.emissive.alpha).coerceIn(0f, 1f),
                    alpha = if (mat.id == "armor_glass" || mat.id == "quartz_fused") 0.65f else 1f,
                )

                val stroke = when {
                    isSelected -> Color(0xFF00E5FF)
                    renderMode == ViewportRenderMode.WIREFRAME -> Color(0xCC00E5FF)
                    else -> Color(0x30FFFFFF)
                }

                val avgDepth = proj.map { it.third }.average().toFloat()
                drawnFaces += DrawnFace(
                    pts = proj.map { Offset(it.first, it.second) },
                    depth = avgDepth,
                    fill = lit,
                    stroke = stroke,
                    wireframe = renderMode == ViewportRenderMode.WIREFRAME,
                )
            }
        }

        // Draw far-to-near
        drawnFaces.sortByDescending { it.depth }
        drawnFaces.forEach { df ->
            val path = Path().apply {
                moveTo(df.pts.first().x, df.pts.first().y)
                for (i in 1 until df.pts.size) lineTo(df.pts[i].x, df.pts[i].y)
                close()
            }
            if (!df.wireframe) {
                drawPath(path, color = df.fill)
            } else {
                drawPath(path, color = df.stroke.copy(alpha = 0.08f))
            }
            drawPath(path, color = df.stroke, style = Stroke(width = if (df.wireframe) 1.6f else 0.9f))
        }

        // Selected part 3D gizmo axes
        selectedPartId?.let { id ->
            byId[id]?.let { sp ->
                val o = project(Vec3(sp.px, sp.py, sp.pz), camera, w, h)
                val ox = project(Vec3(sp.px + 1.05f, sp.py, sp.pz), camera, w, h)
                val oy = project(Vec3(sp.px, sp.py + 1.05f, sp.pz), camera, w, h)
                val oz = project(Vec3(sp.px, sp.py, sp.pz + 1.05f), camera, w, h)
                if (o != null && ox != null) drawLine(Color(0xFFFF5252), Offset(o.first, o.second), Offset(ox.first, ox.second), 4f, cap = StrokeCap.Round)
                if (o != null && oy != null) drawLine(Color(0xFF00E676), Offset(o.first, o.second), Offset(oy.first, oy.second), 4f, cap = StrokeCap.Round)
                if (o != null && oz != null) drawLine(Color(0xFF40C4FF), Offset(o.first, o.second), Offset(oz.first, oz.second), 4f, cap = StrokeCap.Round)
            }
        }

        // Particles (sparks, debris, coolant mist, impact bursts)
        particles.forEach { pt ->
            val p = project(Vec3(pt.x, pt.y, pt.z), camera, w, h) ?: return@forEach
            val r = (pt.size * 42f / p.third).coerceIn(1.5f, 22f)
            drawCircle(pt.color.copy(alpha = pt.alpha.coerceIn(0f, 1f)), radius = r, center = Offset(p.first, p.second))
        }

        // Corner axis triad
        val origin = Offset(48f, h - 48f)
        val triadCam = Camera3D(camera.yawDeg, camera.pitchDeg, 6f, 0f, 0f, 0f)
        val tx = project(Vec3(1f, 0f, 0f), triadCam, 200f, 200f)
        val ty = project(Vec3(0f, 1f, 0f), triadCam, 200f, 200f)
        val tz = project(Vec3(0f, 0f, 1f), triadCam, 200f, 200f)
        val to = project(Vec3(0f, 0f, 0f), triadCam, 200f, 200f)
        if (to != null) {
            fun axisLine(t: Triple<Float, Float, Float>?, col: Color) {
                t ?: return
                val dx = (t.first - to.first) * 0.65f
                val dy = (t.second - to.second) * 0.65f
                drawLine(col, origin, Offset(origin.x + dx, origin.y + dy), 3f, cap = StrokeCap.Round)
            }
            axisLine(tx, Color(0xFFFF5252))
            axisLine(ty, Color(0xFF00E676))
            axisLine(tz, Color(0xFF00E5FF))
        }

        return bounds
    }
}
