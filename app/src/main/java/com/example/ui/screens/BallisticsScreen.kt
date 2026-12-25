package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LoadState
import com.example.data.MaterialsCatalog
import com.example.data.ProjectileShape
import com.example.data.TestTargetType
import com.example.engine.Mech3DRenderer
import com.example.ui.theme.MechAmber
import com.example.ui.theme.MechBorder
import com.example.ui.theme.MechCrimson
import com.example.ui.theme.MechCyan
import com.example.ui.theme.MechEmerald
import com.example.ui.theme.MechObsidian
import com.example.ui.theme.MechPanel
import com.example.ui.theme.MechTextPrimary
import com.example.ui.theme.MechTextSecondary
import com.example.ui.theme.MechVoid
import com.example.viewmodel.MechLabViewModel
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ImpactParticle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val color: Color, val r: Float)
private data class BallisticsResult(val outcome: String, val penetrationMm: Float, val dentMm: Float, val tempSpikeC: Float, val ricochet: Boolean)

@Composable
fun BallisticsScreen(vm: MechLabViewModel) {
    val proj by vm.projectileConfig.collectAsStateWithLifecycle()
    val target by vm.selectedTarget.collectAsStateWithLifecycle()
    val customState by vm.customMaterialsState.collectAsStateWithLifecycle()
    val savedProjState by vm.savedProjectilesState.collectAsStateWithLifecycle()
    val customMats = (customState as? LoadState.Success)?.data ?: emptyList()
    val allMats = remember(customMats) { MaterialsCatalog.all(customMats) }
    val projMat = remember(proj.materialId, allMats) { MaterialsCatalog.resolve(proj.materialId, allMats) }
    val targetMat = remember(target, allMats) { MaterialsCatalog.resolve(target.materialId, allMats) }

    val massKg = remember(proj, projMat) { proj.massKg(projMat) }
    val energyMj = remember(proj, projMat) { proj.kineticEnergyMj(projMat) }
    val estPenMm = remember(proj, projMat, targetMat) { proj.estimatedPenetrationMm(projMat, targetMat) }

    var firing by remember { mutableStateOf(false) }
    var slowMo by remember { mutableFloatStateOf(1f) }
    var flightT by remember { mutableFloatStateOf(0f) }
    var impactFlash by remember { mutableFloatStateOf(0f) }
    var dentDepth by remember { mutableFloatStateOf(0f) }
    var result by remember { mutableStateOf<BallisticsResult?>(null) }
    val trail = remember { mutableStateListOf<Offset>() }
    val debris = remember { mutableStateListOf<ImpactParticle>() }

    LaunchedEffect(firing) {
        if (!firing) return@LaunchedEffect
        trail.clear()
        debris.clear()
        flightT = 0f
        impactFlash = 0f
        result = null
        var impacted = false
        var lastNs = 0L

        while (firing) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f) * slowMo
                    flightT += dt

                    if (!impacted && flightT >= 0.62f) {
                        impacted = true
                        impactFlash = 1f
                        val ricochet = proj.shape == ProjectileShape.SPHERE && proj.velocityMs < 750f
                        val penetrated = !ricochet && estPenMm >= target.armorThicknessMm
                        dentDepth = (estPenMm / target.armorThicknessMm.coerceAtLeast(1f)).coerceIn(0.08f, 1f)
                        val spike = (energyMj * 85f / (targetMat.thermalConductivity.coerceAtLeast(10f) * 0.2f)).coerceIn(18f, 920f)
                        result = BallisticsResult(
                            outcome = when {
                                ricochet -> "РИКОШЕТ"
                                penetrated -> "ПРОБИТИЕ"
                                else -> "ДЕФОРМАЦИЯ (ЗАДЕРЖАНО)"
                            },
                            penetrationMm = estPenMm,
                            dentMm = (estPenMm * 0.62f).coerceAtMost(target.armorThicknessMm),
                            tempSpikeC = spike,
                            ricochet = ricochet,
                        )
                        // Spawn debris / plasma burst
                        val count = if (proj.shape == ProjectileShape.HE || proj.shape == ProjectileShape.PLASMA) 36 else 22
                        repeat(count) {
                            val ang = Random.nextFloat() * 6.283f
                            val spd = 80f + Random.nextFloat() * 260f
                            val col = if (it % 3 == 0) Color(0xFFFFE082) else Mech3DRenderer.parseHexColor(proj.trailColorHex)
                            debris += ImpactParticle(0.76f, 0.50f, cos(ang) * spd * 0.0016f, sin(ang) * spd * 0.0016f - 0.14f, 1f, col, 3f + Random.nextFloat() * 5f)
                        }
                    }

                    if (impactFlash > 0f) impactFlash = (impactFlash - dt * 2.4f).coerceAtLeast(0f)

                    val iter = debris.listIterator()
                    while (iter.hasNext()) {
                        val p = iter.next()
                        p.x += p.vx * dt * 2.2f
                        p.y += p.vy * dt * 2.2f
                        p.vy += 0.42f * dt
                        p.life -= dt * 0.9f
                        if (p.life <= 0f) iter.remove()
                    }
                    if (impacted && debris.isEmpty() && flightT > 2.2f) {
                        firing = false
                    }
                }
                lastNs = ns
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MechVoid)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column {
            Text("Лаборатория снарядов", style = MaterialTheme.typography.headlineMedium, color = MechTextPrimary)
            Text("Безопасные виртуальные испытания столкновений и деформаций", style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
        }

        // Test range simulation canvas
        Surface(
            color = MechObsidian,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, if (result?.outcome == "ПРОБИТИЕ") MechCrimson else MechBorder),
            modifier = Modifier.fillMaxWidth().height(215.dp),
        ) {
            Box {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val groundY = h * 0.80f
                    val tgtX = w * 0.76f
                    val tgtCol = Mech3DRenderer.parseHexColor(targetMat.colorHex)
                    val trailCol = Mech3DRenderer.parseHexColor(proj.trailColorHex)

                    drawRect(Brush.verticalGradient(listOf(Color(0xFF0A1420), Color(0xFF070B10))))
                    // Ground plane
                    drawLine(MechCyan.copy(alpha = 0.4f), Offset(0f, groundY), Offset(w, groundY), 2f)
                    // Range ticks
                    for (i in 1..6) {
                        val tx = w * (i / 7f)
                        drawLine(Color(0x2891A7BE), Offset(tx, groundY - 6f), Offset(tx, groundY + 6f), 1.5f)
                    }

                    // Launcher barrel silhouette on left
                    drawRoundRect(Color(0xFF3E4E5E), Offset(18f, h * 0.46f), Size(68f, 18f), CornerRadius(6f, 6f))
                    drawRoundRect(Color(0xFF273442), Offset(8f, h * 0.56f), Size(54f, groundY - h * 0.56f), CornerRadius(6f, 6f))

                    // Virtual Target Rendering
                    val d = dentDepth * 26f
                    when (target) {
                        TestTargetType.VIRTUAL_TANK -> {
                            drawRoundRect(tgtCol.copy(alpha = 0.85f), Offset(tgtX - 18f, groundY - 76f), Size(92f, 44f), CornerRadius(8f, 8f))
                            drawRoundRect(tgtCol, Offset(tgtX - 2f, groundY - 108f), Size(64f, 36f), CornerRadius(10f, 10f))
                            drawLine(Color(0xFF232B34), Offset(tgtX - 22f, groundY - 22f), Offset(tgtX + 80f, groundY - 22f), 22f, StrokeCap.Round)
                        }
                        TestTargetType.ARMOR_DUMMY -> {
                            drawCircle(tgtCol, 16f, Offset(tgtX + 18f, groundY - 118f))
                            drawRoundRect(tgtCol, Offset(tgtX - 2f, groundY - 96f), Size(40f, 56f), CornerRadius(12f, 12f))
                            drawLine(tgtCol, Offset(tgtX + 18f, groundY - 40f), Offset(tgtX + 18f, groundY), 14f, StrokeCap.Round)
                        }
                        else -> {
                            val blockPath = Path().apply {
                                moveTo(tgtX, groundY - 116f)
                                lineTo(tgtX + 54f, groundY - 116f)
                                lineTo(tgtX + 54f, groundY)
                                lineTo(tgtX, groundY)
                                lineTo(tgtX + d, groundY - 58f)
                                close()
                            }
                            drawPath(blockPath, color = tgtCol.copy(alpha = 0.85f))
                            drawPath(blockPath, color = Color.White.copy(alpha = 0.35f), style = Stroke(2f))
                        }
                    }

                    // Projectile flight
                    if (firing || flightT > 0f) {
                        val u = (flightT / 0.62f).coerceIn(0f, 1f)
                        val px = 86f + (tgtX - 86f) * u
                        val arcDrop = (u * u) * (1400f / proj.velocityMs.coerceAtLeast(150f)) * 18f
                        val py = h * 0.49f + arcDrop
                        if (u < 1f) {
                            drawLine(trailCol.copy(alpha = 0.85f), Offset(86f, h * 0.49f), Offset(px, py), 4f, StrokeCap.Round)
                            drawCircle(trailCol, 11f, Offset(px, py))
                            drawCircle(Color.White, 5f, Offset(px, py))
                        } else if (result?.ricochet == true) {
                            val ru = (flightT - 0.62f).coerceIn(0f, 1f)
                            drawCircle(trailCol, 8f, Offset(tgtX - ru * 180f, h * 0.49f - ru * 140f))
                        }
                    }

                    // Shockwave & flash
                    if (impactFlash > 0f) {
                        val rad = (1f - impactFlash) * 110f + 16f
                        drawCircle(trailCol.copy(alpha = impactFlash * 0.55f), rad, Offset(tgtX, h * 0.50f), style = Stroke(5f))
                        drawCircle(Color.White.copy(alpha = impactFlash * 0.85f), 28f * impactFlash, Offset(tgtX, h * 0.50f))
                    }

                    // Debris sparks
                    debris.forEach { p ->
                        drawCircle(p.color.copy(alpha = p.life.coerceIn(0f, 1f)), p.r, Offset(p.x * w, p.y * h))
                    }
                }

                Text(
                    text = "ЦЕЛЬ: ${target.labelRu.uppercase()} (${target.armorThicknessMm.toInt()} мм)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MechCyan,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                )
            }
        }

        // Result telemetry banner
        result?.let { r ->
            Surface(
                color = if (r.outcome == "ПРОБИТИЕ") MechCrimson.copy(alpha = 0.16f) else MechEmerald.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (r.outcome == "ПРОБИТИЕ") MechCrimson else MechEmerald),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(r.outcome, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = if (r.outcome == "ПРОБИТИЕ") MechCrimson else MechEmerald)
                        Text("Проникн.: ${r.penetrationMm.toInt()} мм · Нагрев: +${r.tempSpikeC.toInt()}°C", style = MaterialTheme.typography.labelSmall, color = MechTextPrimary)
                    }
                    Text("${String.format("%.2f", energyMj)} МДж", style = MaterialTheme.typography.labelLarge, color = MechAmber)
                }
            }
        }

        // Fire & SlowMo controls
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { firing = false; flightT = 0f; firing = true },
                colors = ButtonDefaults.buttonColors(containerColor = MechAmber, contentColor = MechVoid),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(50.dp).testTag("fire_projectile_button"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("ИСПЫТАТЬ", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            OutlinedButton(
                onClick = { firing = false; flightT = 0f; dentDepth = 0f; result = null; debris.clear() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(50.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Сброс", modifier = Modifier.size(18.dp))
            }
            OutlinedButton(
                onClick = { vm.saveCurrentProjectile() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(50.dp).testTag("save_projectile_button"),
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = "Сохранить снаряд", modifier = Modifier.size(18.dp))
            }
        }

        // Quick target chips
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TestTargetType.entries.forEach { t ->
                FilterChip(
                    selected = target == t,
                    onClick = { vm.setTestTarget(t); dentDepth = 0f; result = null },
                    label = { Text(t.labelRu) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MechAmber.copy(alpha = 0.2f), selectedLabelColor = MechAmber),
                )
            }
        }

        // Projectile Designer Card
        Surface(
            color = MechObsidian,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MechBorder),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Конструктор снаряда", style = MaterialTheme.typography.titleMedium, color = MechTextPrimary)
                OutlinedTextField(
                    value = proj.name,
                    onValueChange = { v -> vm.updateProjectile { it.copy(name = v.take(64)) } },
                    label = { Text("Название образца") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Масса: ${String.format("%.2f", massKg)} кг", style = MaterialTheme.typography.labelMedium, color = MechCyan)
                    Text("Энергия: ${String.format("%.2f", energyMj)} МДж", style = MaterialTheme.typography.labelMedium, color = MechAmber)
                }

                // Shape selector
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectileShape.entries.forEach { s ->
                        FilterChip(
                            selected = proj.shape == s,
                            onClick = { vm.updateProjectile { it.copy(shape = s) } },
                            label = { Text(s.labelRu) },
                        )
                    }
                }

                // Material selector
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allMats.take(16).forEach { mat ->
                        val active = mat.id == proj.materialId
                        Surface(
                            color = if (active) MechCyan.copy(alpha = 0.2f) else MechPanel,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) MechCyan else MechBorder),
                            modifier = Modifier.clickable { vm.updateProjectile { it.copy(materialId = mat.id) } },
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(Mech3DRenderer.parseHexColor(mat.colorHex)))
                                Text(mat.name, style = MaterialTheme.typography.labelSmall, color = MechTextPrimary)
                            }
                        }
                    }
                }

                BalSlider("Калибр", "${proj.caliberMm.toInt()} мм", proj.caliberMm, 20f..400f) { v -> vm.updateProjectile { it.copy(caliberMm = v) } }
                BalSlider("Длина", "${proj.lengthMm.toInt()} мм", proj.lengthMm, 60f..1400f) { v -> vm.updateProjectile { it.copy(lengthMm = v) } }
                BalSlider("Скорость", "${proj.velocityMs.toInt()} м/с", proj.velocityMs, 200f..3800f) { v -> vm.updateProjectile { it.copy(velocityMs = v) } }
                BalSlider("Замедление (Slow-Mo)", "${(slowMo * 100).toInt()}%", slowMo, 0.2f..1f) { slowMo = it }
            }
        }

        // Saved projectiles in cloud
        val saved = (savedProjState as? LoadState.Success)?.data ?: emptyList()
        if (saved.isNotEmpty()) {
            Text("Сохранённые в облаке", style = MaterialTheme.typography.labelLarge, color = MechCyan)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                saved.forEach { sp ->
                    FilterChip(
                        selected = false,
                        onClick = { vm.updateProjectile { sp } },
                        label = { Text(sp.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BalSlider(label: String, valText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
            Text(valText, style = MaterialTheme.typography.labelMedium, color = MechAmber)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = MechAmber, activeTrackColor = MechAmber),
        )
    }
}
