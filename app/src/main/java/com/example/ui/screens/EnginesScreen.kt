package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EngineTelemetry
import com.example.data.EngineType
import com.example.ui.theme.MechAmber
import com.example.ui.theme.MechBorder
import com.example.ui.theme.MechCrimson
import com.example.ui.theme.MechCyan
import com.example.ui.theme.MechEmerald
import com.example.ui.theme.MechObsidian
import com.example.ui.theme.MechPanel
import com.example.ui.theme.MechTextPrimary
import com.example.ui.theme.MechTextSecondary
import com.example.ui.theme.MechViolet
import com.example.ui.theme.MechVoid
import com.example.viewmodel.MechLabViewModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun EnginesScreen(vm: MechLabViewModel) {
    val state by vm.engineTelemetry.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    vm.tickEngine(dt)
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text("Двигатели и механизмы", style = MaterialTheme.typography.headlineMedium, color = MechTextPrimary)
            Text("Анимированный разрез и работающая физика привода", style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
        }

        // Engine type selector
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EngineType.entries.forEach { t ->
                FilterChip(
                    selected = state.type == t,
                    onClick = { vm.selectEngineType(t) },
                    label = { Text(t.labelRu) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MechAmber.copy(alpha = 0.22f),
                        selectedLabelColor = MechAmber,
                    ),
                )
            }
        }

        // Live animated cutaway viewport
        Surface(
            color = MechObsidian,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, if (state.overheatWarning) MechCrimson else MechBorder),
            modifier = Modifier.fillMaxWidth().height(230.dp),
        ) {
            Box {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawEngineCutaway(state)
                }
                if (state.overheatWarning) {
                    Surface(
                        color = MechCrimson.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MechCrimson),
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = MechCrimson, modifier = Modifier.size(14.dp))
                            Text("ПЕРЕГРЕВ", style = MaterialTheme.typography.labelSmall, color = MechCrimson)
                        }
                    }
                }
                Text(
                    text = state.type.labelRu.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MechCyan,
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                )
            }
        }

        // Telemetry grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GaugeTile("ОБОРОТЫ", "${state.rpm.toInt()}", "RPM", MechCyan, Modifier.weight(1f))
            GaugeTile("МОЩНОСТЬ", String.format("%.1f", state.powerKw), "кВт", MechEmerald, Modifier.weight(1f))
            GaugeTile("МОМЕНТ", "${state.torqueNm.toInt()}", "Н·м", MechAmber, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GaugeTile("ТЕМП.", "${state.temperatureC.toInt()}", "°C", if (state.overheatWarning) MechCrimson else MechAmber, Modifier.weight(1f))
            GaugeTile("КПД", String.format("%.0f", state.efficiencyPct), "%", MechEmerald, Modifier.weight(1f))
            GaugeTile("НАГРУЗКА", "${state.stressPct.toInt()}", "%", if (state.stressPct > 82f) MechCrimson else MechViolet, Modifier.weight(1f))
        }

        // Controls card
        Surface(
            color = MechObsidian,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MechBorder),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Управление агрегатом", style = MaterialTheme.typography.titleMedium, color = MechTextPrimary)

                ControlSlider("Дроссель / Подача", "${(state.throttle * 100).toInt()}%", state.throttle, 0.05f..1f, MechCyan) {
                    vm.updateEngineControls(throttle = it)
                }
                ControlSlider("Внешняя нагрузка", "${state.loadTorqueNm.toInt()} Н·м", state.loadTorqueNm, 0f..500f, MechAmber) {
                    vm.updateEngineControls(loadTorqueNm = it)
                }
                ControlSlider("Передаточное число", String.format("%.1f : 1", state.gearRatio), state.gearRatio, 1f..6f, MechEmerald) {
                    vm.updateEngineControls(gearRatio = it)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = MechCyan, modifier = Modifier.size(18.dp))
                        Text("Насос охлаждения", style = MaterialTheme.typography.bodyMedium, color = MechTextPrimary)
                    }
                    Switch(
                        checked = state.coolingEnabled,
                        onCheckedChange = { vm.updateEngineControls(coolingEnabled = it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = MechVoid, checkedTrackColor = MechCyan),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MechEmerald, modifier = Modifier.size(18.dp))
                        Text("Авто-ограничитель перегрева", style = MaterialTheme.typography.bodyMedium, color = MechTextPrimary)
                    }
                    Switch(
                        checked = state.autoGovernor,
                        onCheckedChange = { vm.updateEngineControls(autoGovernor = it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = MechVoid, checkedTrackColor = MechEmerald),
                    )
                }
            }
        }

        Button(
            onClick = { vm.openEngineInStudio(state.type) },
            colors = ButtonDefaults.buttonColors(containerColor = MechCyan, contentColor = MechVoid),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("open_engine_in_studio_button"),
        ) {
            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Открыть в 3D-редакторе", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun GaugeTile(label: String, value: String, unit: String, accent: Color, modifier: Modifier) {
    Surface(
        color = MechPanel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MechTextSecondary)
            Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = accent)
            Text(unit, style = MaterialTheme.typography.labelSmall, color = MechTextSecondary)
        }
    }
}

@Composable
private fun ControlSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, accent: Color, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
        )
    }
}

private fun DrawScope.drawEngineCutaway(state: EngineTelemetry) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.54f
    val phase = state.phaseRad

    // Background grid
    drawRect(Brush.radialGradient(listOf(Color(0xFF142131), Color(0xFF070C12)), Offset(cx, cy), w * 0.65f))
    val step = 34f
    var x = 0f
    while (x < w) { drawLine(Color(0x144D6B8A), Offset(x, 0f), Offset(x, h), 1f); x += step }
    var y = 0f
    while (y < h) { drawLine(Color(0x144D6B8A), Offset(0f, y), Offset(w, y), 1f); y += step }

    when (state.type) {
        EngineType.ICE_V8 -> {
            // 4 inline visual cylinders with alternating pistons & combustion glow
            val spacing = w * 0.16f
            val startX = cx - spacing * 1.5f
            for (i in 0 until 4) {
                val px = startX + i * spacing
                val pAngle = phase + i * (PI.toFloat() * 0.5f)
                val stroke = sin(pAngle)
                val topY = cy - 75f
                val pistonY = cy - 28f - stroke * 28f

                // Cylinder wall
                drawRoundRect(Color(0xFF28394B), Offset(px - 26f, topY), Size(52f, 108f), CornerRadius(8f, 8f), Stroke(3f))
                // Combustion spark flash at top dead center
                if (stroke > 0.72f) {
                    val flash = (stroke - 0.72f) / 0.28f
                    drawRect(
                        Brush.verticalGradient(listOf(Color(0xFFFF9100).copy(alpha = flash * 0.9f), Color.Transparent)),
                        Offset(px - 22f, topY + 3f),
                        Size(44f, 44f),
                    )
                }
                // Piston head
                drawRoundRect(Color(0xFFCFD8DC), Offset(px - 21f, pistonY), Size(42f, 26f), CornerRadius(4f, 4f))
                // Connecting rod
                val crankX = px + cos(pAngle) * 14f
                val crankY = cy + 48f + sin(pAngle) * 14f
                drawLine(Color(0xFFFFB74D), Offset(px, pistonY + 22f), Offset(crankX, crankY), 6f, StrokeCap.Round)
                drawCircle(Color(0xFF8D99AE), 11f, Offset(crankX, crankY))
            }
            // Crankshaft
            drawLine(Color(0xFF7F93A4), Offset(startX - 42f, cy + 48f), Offset(startX + spacing * 3f + 42f, cy + 48f), 10f, StrokeCap.Round)
        }
        EngineType.GEARBOX -> {
            drawGear(Offset(cx - 88f, cy), 56f, 12, phase * 180f / PI.toFloat(), MechCyan)
            drawGear(Offset(cx + 12f, cy), 72f, 16, -phase * 0.75f * 180f / PI.toFloat(), MechAmber)
            drawGear(Offset(cx + 112f, cy), 38f, 8, phase * 1.5f * 180f / PI.toFloat(), MechEmerald)
        }
        EngineType.GAS_TURBINE -> {
            val deg = phase * 220f / PI.toFloat()
            // Housing duct
            drawRoundRect(Color(0xFF3A4D61), Offset(cx - 150f, cy - 58f), Size(300f, 116f), CornerRadius(24f, 24f), Stroke(4f))
            // Exhaust flame proportional to throttle
            val flameLen = 50f + state.throttle * 110f
            drawPath(
                Path().apply {
                    moveTo(cx + 150f, cy - 28f)
                    lineTo(cx + 150f + flameLen, cy + sin(phase * 9f) * 6f)
                    lineTo(cx + 150f, cy + 28f)
                    close()
                },
                brush = Brush.horizontalGradient(listOf(MechAmber, Color(0xFFFF3D57).copy(alpha = 0.6f), Color.Transparent)),
            )
            // Compressor & turbine blade stages
            listOf(-90f, -45f, 30f, 80f).forEachIndexed { idx, ox ->
                val bladeCol = if (idx < 2) MechCyan else MechAmber
                for (b in 0 until 6) {
                    val by = sin(phase * 4f + b + idx) * 42f
                    drawLine(bladeCol, Offset(cx + ox, cy), Offset(cx + ox + 10f, cy + by), 7f, StrokeCap.Round)
                }
            }
            drawLine(Color(0xFFCFD8DC), Offset(cx - 140f, cy), Offset(cx + 140f, cy), 10f, StrokeCap.Round)
            rotate(deg, Offset(cx + 80f, cy)) {
                drawCircle(MechAmber.copy(alpha = 0.35f), 26f, Offset(cx + 80f, cy), style = Stroke(3f))
            }
        }
        EngineType.ELECTRIC_MOTOR, EngineType.GENERATOR -> {
            val r = min(w, h) * 0.34f
            // Stator coil ring
            drawCircle(Color(0xFF28394B), r, Offset(cx, cy), style = Stroke(24f))
            val pulseColor = if (state.type == EngineType.GENERATOR) MechEmerald else MechCyan
            for (i in 0 until 8) {
                val a = (i * PI / 4.0).toFloat()
                val glow = (0.3f + 0.7f * abs(sin(phase * 2f + i * 0.7f)))
                val sx = cx + cos(a) * r
                val sy = cy + sin(a) * r
                drawCircle(pulseColor.copy(alpha = glow), 12f, Offset(sx, sy))
            }
            // Spinning rotor
            rotate(phase * 180f / PI.toFloat(), Offset(cx, cy)) {
                drawRoundRect(MechAmber, Offset(cx - r * 0.58f, cy - 16f), Size(r * 1.16f, 32f), CornerRadius(10f, 10f))
                drawCircle(Color(0xFFEAF3FA), 14f, Offset(cx, cy))
            }
        }
        EngineType.HYDRO_PUMP -> {
            val r = min(w, h) * 0.32f
            drawCircle(Color(0xFF1F384C), r, Offset(cx, cy))
            drawCircle(Color(0xFF40C4FF), r, Offset(cx, cy), style = Stroke(6f))
            drawLine(Color(0xFF40C4FF), Offset(cx - r - 90f, cy), Offset(cx - r, cy), 20f)
            drawLine(Color(0xFF00E5FF), Offset(cx, cy - r), Offset(cx, cy - r - 60f), 18f)
            rotate(phase * 200f / PI.toFloat(), Offset(cx, cy)) {
                for (i in 0 until 6) {
                    rotate(i * 60f, Offset(cx, cy)) {
                        drawRoundRect(MechCyan, Offset(cx - 5f, cy - r * 0.85f), Size(10f, r * 0.85f), CornerRadius(5f, 5f))
                    }
                }
            }
        }
        EngineType.ROBOTIC_ACTUATOR -> {
            val a1 = sin(phase * 0.9f) * 32f - 28f
            val a2 = cos(phase * 1.3f) * 45f + 20f
            val base = Offset(cx - 40f, cy + 68f)
            drawRoundRect(Color(0xFF526273), Offset(base.x - 40f, base.y - 12f), Size(80f, 24f), CornerRadius(6f, 6f))
            val j1x = base.x + cos((a1 - 90f) * PI / 180f).toFloat() * 92f
            val j1y = base.y + sin((a1 - 90f) * PI / 180f).toFloat() * 92f
            drawLine(MechCyan, base, Offset(j1x, j1y), 18f, StrokeCap.Round)
            val j2x = j1x + cos((a1 + a2) * PI / 180f).toFloat() * 88f
            val j2y = j1y + sin((a1 + a2) * PI / 180f).toFloat() * 88f
            drawLine(MechAmber, Offset(j1x, j1y), Offset(j2x, j2y), 14f, StrokeCap.Round)
            drawCircle(MechTextPrimary, 14f, base)
            drawCircle(MechTextPrimary, 12f, Offset(j1x, j1y))
            drawCircle(MechEmerald, 10f, Offset(j2x, j2y))
        }
    }
}

private fun DrawScope.drawGear(center: Offset, radius: Float, teeth: Int, angleDeg: Float, color: Color) {
    rotate(angleDeg, center) {
        drawCircle(color.copy(alpha = 0.25f), radius, center)
        drawCircle(color, radius, center, style = Stroke(5f))
        for (i in 0 until teeth) {
            rotate(i * (360f / teeth), center) {
                drawRoundRect(
                    color,
                    Offset(center.x - 6f, center.y - radius - 11f),
                    Size(12f, 16f),
                    CornerRadius(3f, 3f),
                )
            }
        }
        drawCircle(MechObsidian, radius * 0.34f, center)
        drawCircle(color, radius * 0.34f, center, style = Stroke(3f))
    }
}
