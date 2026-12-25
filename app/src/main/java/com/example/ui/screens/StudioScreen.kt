package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ConnectionType
import com.example.data.LoadState
import com.example.data.MaterialsCatalog
import com.example.data.MechPart
import com.example.data.PartShape
import com.example.engine.Mech3DRenderer
import com.example.engine.Mech3DRenderer.drawMechScene
import com.example.engine.ProjectedPartBounds
import com.example.engine.ViewportRenderMode
import com.example.ui.theme.MechAmber
import com.example.ui.theme.MechBorder
import com.example.ui.theme.MechCrimson
import com.example.ui.theme.MechCyan
import com.example.ui.theme.MechEmerald
import com.example.ui.theme.MechObsidian
import com.example.ui.theme.MechPanel
import com.example.ui.theme.MechPanelElevated
import com.example.ui.theme.MechTextPrimary
import com.example.ui.theme.MechTextSecondary
import com.example.ui.theme.MechVoid
import com.example.viewmodel.MechLabViewModel
import kotlin.math.hypot

private enum class StudioSheet { NONE, ADD_PART, INSPECTOR, PROJECTS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(vm: MechLabViewModel) {
    val project by vm.project.collectAsStateWithLifecycle()
    val selectedId by vm.selectedPartId.collectAsStateWithLifecycle()
    val renderMode by vm.renderMode.collectAsStateWithLifecycle()
    val showGrid by vm.showGrid.collectAsStateWithLifecycle()
    val simRunning by vm.simRunning.collectAsStateWithLifecycle()
    val camera by vm.camera.collectAsStateWithLifecycle()
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val cloudState by vm.cloudProjectsState.collectAsStateWithLifecycle()
    val customMatsState by vm.customMaterialsState.collectAsStateWithLifecycle()
    val customMats = (customMatsState as? LoadState.Success)?.data ?: emptyList()
    val allMats = remember(customMats) { MaterialsCatalog.all(customMats) }

    var sheet by remember { mutableStateOf(StudioSheet.NONE) }
    var timeSec by remember { mutableFloatStateOf(0f) }
    var lastBounds by remember { mutableStateOf<List<ProjectedPartBounds>>(emptyList()) }

    // Real-time 60fps simulation loop
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    timeSec += dt
                    vm.tickPhysics(dt)
                }
                lastNs = ns
            }
        }
    }

    val selectedPart = remember(project.parts, selectedId) {
        project.parts.firstOrNull { it.id == selectedId }
    }

    Box(modifier = Modifier.fillMaxSize().background(MechVoid)) {
        // Fullscreen interactive 3D CAD Viewport
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(camera) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextYaw = camera.yawDeg + pan.x * 0.28f
                        val nextPitch = (camera.pitchDeg + pan.y * 0.22f).coerceIn(-12f, 82f)
                        val nextDist = (camera.distance / zoom.coerceIn(0.5f, 2f)).coerceIn(3.2f, 22f)
                        vm.setCamera(camera.copy(yawDeg = nextYaw, pitchDeg = nextPitch, distance = nextDist))
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        val hit = lastBounds
                            .filter { hypot(tap.x - it.center.x, tap.y - it.center.y) <= it.radiusPx }
                            .minByOrNull { it.depth }
                        vm.selectPart(hit?.partId)
                    }
                }
        ) {
            lastBounds = drawMechScene(
                parts = project.parts,
                connections = project.connections,
                materials = allMats,
                camera = camera,
                selectedPartId = selectedId,
                renderMode = renderMode,
                timeSec = timeSec,
                showGrid = showGrid,
            )
        }

        // Top HUD: project title + quick controls
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = MechObsidian.copy(alpha = 0.88f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MechBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MechTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${project.parts.size} дет. · ${project.connections.size} св. · ${String.format("%.0f", telemetry.totalMassKg)} кг",
                            style = MaterialTheme.typography.labelSmall,
                            color = MechCyan,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { vm.toggleSimulation() },
                            modifier = Modifier.testTag("toggle_sim_button"),
                        ) {
                            Icon(
                                imageVector = if (simRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (simRunning) "Пауза симуляции" else "Запуск симуляции",
                                tint = if (simRunning) MechEmerald else MechAmber,
                            )
                        }
                        IconButton(
                            onClick = { vm.cycleRenderMode() },
                            modifier = Modifier.testTag("cycle_render_mode_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = "Режим отображения",
                                tint = when (renderMode) {
                                    ViewportRenderMode.SOLID -> MechCyan
                                    ViewportRenderMode.WIREFRAME -> MechTextPrimary
                                    ViewportRenderMode.THERMAL -> MechAmber
                                },
                            )
                        }
                        IconButton(
                            onClick = { vm.resetCamera() },
                            modifier = Modifier.testTag("reset_camera_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = "Сбросить камеру",
                                tint = MechTextSecondary,
                            )
                        }
                    }
                }
            }

            // Compact telemetry chips row
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TelemetryChip("РЕЖИМ", renderMode.labelRu, MechCyan)
                TelemetryChip("ЭНЕРГИЯ", "${String.format("%.0f", telemetry.powerGeneratedKw - telemetry.powerConsumedKw)} кВт", if (telemetry.powerGeneratedKw >= telemetry.powerConsumedKw) MechEmerald else MechCrimson)
                TelemetryChip("ТЕМП MAX", "${telemetry.maxTempC.toInt()}°C", if (telemetry.maxTempC > 480f) MechCrimson else MechAmber)
                TelemetryChip("ДАВЛЕНИЕ", "${String.format("%.1f", telemetry.avgPressureBar)} бар", Color(0xFF40C4FF))
                TelemetryChip("ПРОЧНОСТЬ", "${telemetry.integrityPct.toInt()}%", MechEmerald)
            }

            // Alerts banner if any
            if (telemetry.alerts.isNotEmpty()) {
                Surface(
                    color = MechCrimson.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MechCrimson.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = MechCrimson, modifier = Modifier.size(16.dp))
                        Text(
                            text = telemetry.alerts.first(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MechCrimson,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Live AI Engineer real-time assembly indicator
            AnimatedVisibility(visible = aiState.isBuilding) {
                val curStage = aiState.stages.firstOrNull { it.active }
                Surface(
                    color = MechPanelElevated.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MechAmber.copy(alpha = 0.7f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI-Инженер строит в реальном времени…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MechAmber,
                            )
                            Text(
                                text = curStage?.let { "Шаг ${it.stepNumber}/11: ${it.titleRu}" } ?: "Инициализация…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MechTextPrimary,
                            )
                        }
                        Text(
                            text = "${project.parts.size} дет.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MechCyan,
                        )
                    }
                }
            }
        }

        // Bottom floating CAD toolbar
        Surface(
            color = MechObsidian.copy(alpha = 0.92f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MechBorder),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioActionBtn(Icons.Rounded.Add, "Деталь", MechCyan, "add_part_button") {
                    sheet = StudioSheet.ADD_PART
                }
                StudioActionBtn(
                    Icons.Rounded.Tune,
                    if (selectedPart != null) "Инспектор" else "Выбрать",
                    if (selectedPart != null) MechAmber else MechTextSecondary,
                    "inspector_button",
                ) {
                    sheet = StudioSheet.INSPECTOR
                }
                StudioActionBtn(Icons.Rounded.FolderOpen, "Проекты", MechTextPrimary, "projects_button") {
                    sheet = StudioSheet.PROJECTS
                }
                StudioActionBtn(Icons.Rounded.AutoFixHigh, "Автофикс", MechEmerald, "autofix_button") {
                    vm.runAutoDiagnostics()
                }
                StudioActionBtn(Icons.Rounded.CloudUpload, "Сохранить", MechCyan, "save_cloud_button") {
                    vm.saveCurrentProjectToCloud()
                }
            }
        }

        // Bottom sheets
        if (sheet == StudioSheet.ADD_PART) {
            ModalBottomSheet(
                onDismissRequest = { sheet = StudioSheet.NONE },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MechObsidian,
            ) {
                AddPartSheetContent(
                    onAddShape = { shape ->
                        vm.addPart(shape)
                        sheet = StudioSheet.NONE
                    }
                )
            }
        }

        if (sheet == StudioSheet.INSPECTOR) {
            ModalBottomSheet(
                onDismissRequest = { sheet = StudioSheet.NONE },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MechObsidian,
            ) {
                InspectorSheetContent(
                    part = selectedPart,
                    allParts = project.parts,
                    materials = allMats,
                    onSelectPart = { vm.selectPart(it) },
                    onUpdatePart = { vm.updateSelectedPart(it) },
                    onConnect = { toId, type ->
                        selectedPart?.let { vm.connectParts(it.id, toId, type) }
                    },
                    onDuplicate = { vm.duplicateSelectedPart() },
                    onDelete = {
                        vm.deleteSelectedPart()
                        sheet = StudioSheet.NONE
                    },
                    onToggleGrid = { vm.toggleGrid() },
                    showGrid = showGrid,
                )
            }
        }

        if (sheet == StudioSheet.PROJECTS) {
            ModalBottomSheet(
                onDismissRequest = { sheet = StudioSheet.NONE },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MechObsidian,
            ) {
                ProjectsSheetContent(
                    currentName = project.name,
                    currentDesc = project.description,
                    builtIns = vm.builtInPresets,
                    cloudState = cloudState,
                    onRename = { n, d -> vm.renameProject(n, d) },
                    onNewBlank = {
                        vm.newBlankProject()
                        sheet = StudioSheet.NONE
                    },
                    onSaveCloud = { vm.saveCurrentProjectToCloud() },
                    onLoad = {
                        vm.loadProject(it)
                        sheet = StudioSheet.NONE
                    },
                    onDeleteCloud = { vm.deleteCloudProject(it) },
                )
            }
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String, accent: Color) {
    Surface(
        color = MechObsidian.copy(alpha = 0.85f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MechTextSecondary)
            Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = accent)
        }
    }
}

@Composable
private fun StudioActionBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(tag),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

@Composable
private fun AddPartSheetContent(onAddShape: (PartShape) -> Unit) {
    val groups = remember { PartShape.entries.map { it.groupRu }.distinct() }
    var activeGroup by remember { mutableStateOf(groups.first()) }
    val filtered = remember(activeGroup) { PartShape.entries.filter { it.groupRu == activeGroup } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Библиотека 3D-деталей", style = MaterialTheme.typography.headlineSmall, color = MechTextPrimary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { g ->
                FilterChip(
                    selected = activeGroup == g,
                    onClick = { activeGroup = g },
                    label = { Text(g) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MechCyan.copy(alpha = 0.2f),
                        selectedLabelColor = MechCyan,
                    ),
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.height(320.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered) { shape ->
                Surface(
                    color = MechPanel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MechBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAddShape(shape) },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MechCyan.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = MechCyan, modifier = Modifier.size(18.dp))
                        }
                        Text(shape.labelRu, style = MaterialTheme.typography.titleSmall, color = MechTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorSheetContent(
    part: MechPart?,
    allParts: List<MechPart>,
    materials: List<com.example.data.MaterialSpec>,
    onSelectPart: (String) -> Unit,
    onUpdatePart: ((MechPart) -> MechPart) -> Unit,
    onConnect: (String, ConnectionType) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onToggleGrid: () -> Unit,
    showGrid: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (part != null) "Инспектор: ${part.name}" else "Дерево деталей",
                style = MaterialTheme.typography.headlineSmall,
                color = MechTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToggleGrid) {
                Icon(Icons.Rounded.GridOn, contentDescription = "Сетка", tint = if (showGrid) MechCyan else MechTextSecondary)
            }
        }

        // Quick part selector strip
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            allParts.forEach { p ->
                FilterChip(
                    selected = p.id == part?.id,
                    onClick = { onSelectPart(p.id) },
                    label = { Text(p.name, maxLines = 1) },
                )
            }
        }

        if (part == null) {
            Text("Нажмите на любую деталь в 3D-сцене или выберите выше.", style = MaterialTheme.typography.bodyMedium, color = MechTextSecondary)
            return@Column
        }

        OutlinedTextField(
            value = part.name,
            onValueChange = { v -> onUpdatePart { it.copy(name = v.take(64)) } },
            label = { Text("Название детали") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        InspectorSlider("Позиция X", part.px, -4f..4f, "м") { v -> onUpdatePart { it.copy(px = v) } }
        InspectorSlider("Позиция Y", part.py, 0.2f..4f, "м") { v -> onUpdatePart { it.copy(py = v) } }
        InspectorSlider("Позиция Z", part.pz, -4f..4f, "м") { v -> onUpdatePart { it.copy(pz = v) } }
        InspectorSlider("Размер (Масштаб)", part.sx, 0.2f..4.5f, "x") { v -> onUpdatePart { it.copy(sx = v, sy = v, sz = v) } }
        InspectorSlider("Поворот Y", part.ry, -180f..180f, "°") { v -> onUpdatePart { it.copy(ry = v) } }
        InspectorSlider("Обороты (RPM)", part.targetRpm, -6000f..18000f, "") { v -> onUpdatePart { it.copy(targetRpm = v) } }
        InspectorSlider("Мощность", part.powerMw, -50f..900f, "МВт") { v -> onUpdatePart { it.copy(powerMw = v) } }

        // Material picker
        Text("Материал", style = MaterialTheme.typography.titleSmall, color = MechCyan)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            materials.forEach { mat ->
                val active = mat.id == part.materialId
                Surface(
                    color = if (active) MechCyan.copy(alpha = 0.2f) else MechPanel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (active) MechCyan else MechBorder),
                    modifier = Modifier.clickable { onUpdatePart { it.copy(materialId = mat.id) } },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Mech3DRenderer.parseHexColor(mat.colorHex))
                        )
                        Text(mat.name, style = MaterialTheme.typography.labelSmall, color = MechTextPrimary)
                    }
                }
            }
        }

        // Connect to another part
        val others = allParts.filter { it.id != part.id }
        if (others.isNotEmpty()) {
            var targetId by remember(part.id) { mutableStateOf(others.first().id) }
            var connType by remember { mutableStateOf(ConnectionType.WIRE) }
            Text("Соединить узел", style = MaterialTheme.typography.titleSmall, color = MechAmber)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ConnectionType.entries.forEach { ct ->
                    FilterChip(
                        selected = connType == ct,
                        onClick = { connType = ct },
                        label = { Text(ct.labelRu) },
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                others.forEach { other ->
                    FilterChip(
                        selected = targetId == other.id,
                        onClick = { targetId = other.id },
                        label = { Text(other.name, maxLines = 1) },
                    )
                }
            }
            OutlinedButton(
                onClick = { onConnect(targetId, connType) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Создать связь (${connType.labelRu})")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDuplicate, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Копировать")
            }
            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(containerColor = MechCrimson, contentColor = MechVoid),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Удалить")
            }
        }
    }
}

@Composable
private fun InspectorSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, unit: String, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
            Text("${String.format("%.1f", value)} $unit", style = MaterialTheme.typography.labelMedium, color = MechCyan)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = MechCyan, activeTrackColor = MechCyan),
        )
    }
}

@Composable
private fun ProjectsSheetContent(
    currentName: String,
    currentDesc: String,
    builtIns: List<com.example.data.MechProjectModel>,
    cloudState: LoadState<List<com.example.data.MechProjectModel>>,
    onRename: (String, String) -> Unit,
    onNewBlank: () -> Unit,
    onSaveCloud: () -> Unit,
    onLoad: (com.example.data.MechProjectModel) -> Unit,
    onDeleteCloud: (String) -> Unit,
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    var desc by remember(currentDesc) { mutableStateOf(currentDesc) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Проекты и комплексы", style = MaterialTheme.typography.headlineSmall, color = MechTextPrimary)

        OutlinedTextField(
            value = name,
            onValueChange = { name = it; onRename(it, desc) },
            label = { Text("Название текущего проекта") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onSaveCloud,
                colors = ButtonDefaults.buttonColors(containerColor = MechCyan, contentColor = MechVoid),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("В облако")
            }
            OutlinedButton(onClick = onNewBlank, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("С нуля")
            }
        }

        LazyColumn(
            modifier = Modifier.height(340.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text("Облачные сохранения", style = MaterialTheme.typography.labelLarge, color = MechCyan)
            }
            when (cloudState) {
                is LoadState.Success -> {
                    if (cloudState.data.isEmpty()) {
                        item {
                            Text("Пока нет сохранённых проектов — нажмите «В облако».", style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
                        }
                    } else {
                        items(cloudState.data, key = { it.id }) { proj ->
                            Surface(
                                color = MechPanel,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MechCyan.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth().clickable { onLoad(proj) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MechEmerald, modifier = Modifier.size(14.dp))
                                            Text(proj.name, style = MaterialTheme.typography.titleSmall, color = MechTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text("${proj.category.labelRu} · ${proj.parts.size} дет.", style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
                                    }
                                    IconButton(onClick = { onDeleteCloud(proj.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Удалить проект", tint = MechCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
                is LoadState.Error -> item {
                    Text(cloudState.message, style = MaterialTheme.typography.bodySmall, color = MechCrimson)
                }
                else -> item {
                    Text("Синхронизация с облаком…", style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Text("Инженерные пресеты", style = MaterialTheme.typography.labelLarge, color = MechAmber)
            }
            items(builtIns, key = { it.id }) { preset ->
                Surface(
                    color = MechPanel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MechBorder),
                    modifier = Modifier.fillMaxWidth().clickable { onLoad(preset) },
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(preset.name, style = MaterialTheme.typography.titleSmall, color = MechTextPrimary)
                        Text(preset.description, style = MaterialTheme.typography.bodySmall, color = MechTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text("${preset.category.labelRu} · ${preset.parts.size} дет. · ${preset.connections.size} связей", style = MaterialTheme.typography.labelSmall, color = MechAmber)
                    }
                }
            }
        }
    }
}
