package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConnectionType
import com.example.data.EngineTelemetry
import com.example.data.EngineType
import com.example.data.EngineeringPresets
import com.example.data.LoadState
import com.example.data.MaterialCategory
import com.example.data.MaterialSpec
import com.example.data.MaterialsCatalog
import com.example.data.MechConnection
import com.example.data.MechPart
import com.example.data.MechProjectModel
import com.example.data.PartShape
import com.example.data.ProjectCategory
import com.example.data.ProjectileConfig
import com.example.data.SimulationTelemetry
import com.example.data.TestTargetType
import com.example.engine.Camera3D
import com.example.engine.MechPhysicsEngine
import com.example.engine.ViewportRenderMode
import com.example.firebase.AiEngineerBlueprint
import com.example.firebase.AiEngineerService
import com.example.firebase.MechCloudRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "MechLabViewModel"

enum class MechTab(val labelRu: String) {
    STUDIO("3D-Студия"),
    MATERIALS("Материалы"),
    ENGINES("Механизмы"),
    BALLISTICS("Полигон"),
    AI("AI-Инженер"),
}

data class AiBuildStage(
    val stepNumber: Int,
    val titleRu: String,
    val done: Boolean = false,
    val active: Boolean = false,
)

data class AiEngineerState(
    val isBuilding: Boolean = false,
    val streamedChars: Int = 0,
    val stages: List<AiBuildStage> = defaultStages(),
    val lastBlueprint: AiEngineerBlueprint? = null,
    val error: String? = null,
) {
    companion object {
        fun defaultStages(): List<AiBuildStage> = listOf(
            AiBuildStage(1, "Анализ запроса"),
            AiBuildStage(2, "Составление проекта"),
            AiBuildStage(3, "Подбор материалов"),
            AiBuildStage(4, "Генерация деталей"),
            AiBuildStage(5, "Размещение в 3D"),
            AiBuildStage(6, "Соединение узлов"),
            AiBuildStage(7, "Настройка параметров"),
            AiBuildStage(8, "Запуск проверки"),
            AiBuildStage(9, "Поиск неисправностей"),
            AiBuildStage(10, "Исправление ошибок"),
            AiBuildStage(11, "Запуск конструкции"),
        )
    }
}

class MechLabViewModel(
    private val repository: MechCloudRepository,
    private val aiService: AiEngineerService = AiEngineerService(),
) : ViewModel() {

    val activeTab = MutableStateFlow(MechTab.STUDIO)

    // Cloud streams with two-tier CancellationException unwrapping
    val cloudProjectsState: StateFlow<LoadState<List<MechProjectModel>>> = repository.observeProjects()
        .map<List<MechProjectModel>, LoadState<List<MechProjectModel>>> { LoadState.Success(it) }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(LoadState.Error((fe ?: error).message ?: "Ошибка загрузки проектов"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LoadState.Loading)

    val customMaterialsState: StateFlow<LoadState<List<MaterialSpec>>> = repository.observeCustomMaterials()
        .map<List<MaterialSpec>, LoadState<List<MaterialSpec>>> { LoadState.Success(it) }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(LoadState.Error((fe ?: error).message ?: "Ошибка загрузки материалов"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LoadState.Loading)

    val savedProjectilesState: StateFlow<LoadState<List<ProjectileConfig>>> = repository.observeProjectiles()
        .map<List<ProjectileConfig>, LoadState<List<ProjectileConfig>>> { LoadState.Success(it) }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(LoadState.Error((fe ?: error).message ?: "Ошибка загрузки снарядов"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LoadState.Loading)

    // Active 3D workspace
    private val _project = MutableStateFlow(EngineeringPresets.createV8Engine())
    val project: StateFlow<MechProjectModel> = _project.asStateFlow()

    private val _selectedPartId = MutableStateFlow<String?>(null)
    val selectedPartId: StateFlow<String?> = _selectedPartId.asStateFlow()

    private val _renderMode = MutableStateFlow(ViewportRenderMode.SOLID)
    val renderMode: StateFlow<ViewportRenderMode> = _renderMode.asStateFlow()

    private val _showGrid = MutableStateFlow(true)
    val showGrid: StateFlow<Boolean> = _showGrid.asStateFlow()

    private val _simRunning = MutableStateFlow(true)
    val simRunning: StateFlow<Boolean> = _simRunning.asStateFlow()

    private val _gravityMs2 = MutableStateFlow(9.81f)
    val gravityMs2: StateFlow<Float> = _gravityMs2.asStateFlow()

    private val _camera = MutableStateFlow(Camera3D(yawDeg = 38f, pitchDeg = 24f, distance = 8.4f, targetY = 0.85f))
    val camera: StateFlow<Camera3D> = _camera.asStateFlow()

    private val _telemetry = MutableStateFlow(SimulationTelemetry())
    val telemetry: StateFlow<SimulationTelemetry> = _telemetry.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Engine Lab state
    private val _engineTelemetry = MutableStateFlow(EngineTelemetry())
    val engineTelemetry: StateFlow<EngineTelemetry> = _engineTelemetry.asStateFlow()

    // Ballistics Lab state
    private val _projectileConfig = MutableStateFlow(ProjectileConfig())
    val projectileConfig: StateFlow<ProjectileConfig> = _projectileConfig.asStateFlow()

    private val _selectedTarget = MutableStateFlow(TestTargetType.VIRTUAL_TANK)
    val selectedTarget: StateFlow<TestTargetType> = _selectedTarget.asStateFlow()

    // AI Engineer state
    private val _aiState = MutableStateFlow(AiEngineerState())
    val aiState: StateFlow<AiEngineerState> = _aiState.asStateFlow()

    val builtInPresets: List<MechProjectModel> = EngineeringPresets.all()

    private fun currentCustomMaterials(): List<MaterialSpec> =
        (customMaterialsState.value as? LoadState.Success)?.data ?: emptyList()

    fun allMaterials(): List<MaterialSpec> = MaterialsCatalog.all(currentCustomMaterials())

    // Physics tick called from Studio / Engine animation frame loops
    fun tickPhysics(dtSec: Float) {
        if (!_simRunning.value) return
        val cur = _project.value
        val (updatedParts, stats) = MechPhysicsEngine.stepAssembly(
            parts = cur.parts,
            connections = cur.connections,
            materials = allMaterials(),
            dtSec = dtSec,
            gravityMs2 = _gravityMs2.value,
        )
        _project.value = cur.copy(parts = updatedParts)
        _telemetry.value = stats
    }

    fun tickEngine(dtSec: Float) {
        _engineTelemetry.update { MechPhysicsEngine.stepEngine(it, dtSec) }
    }

    fun selectTab(tab: MechTab) {
        activeTab.value = tab
    }

    fun setCamera(cam: Camera3D) {
        _camera.value = cam.copy(
            pitchDeg = cam.pitchDeg.coerceIn(-12f, 82f),
            distance = cam.distance.coerceIn(3.2f, 22f),
        )
    }

    fun resetCamera() {
        _camera.value = Camera3D(yawDeg = 38f, pitchDeg = 24f, distance = 8.4f, targetY = 0.85f)
    }

    fun toggleSimulation() {
        _simRunning.update { !it }
    }

    fun cycleRenderMode() {
        _renderMode.update {
            val entries = ViewportRenderMode.entries
            entries[(it.ordinal + 1) % entries.size]
        }
    }

    fun setRenderMode(mode: ViewportRenderMode) {
        _renderMode.value = mode
    }

    fun toggleGrid() {
        _showGrid.update { !it }
    }

    fun setGravity(g: Float) {
        _gravityMs2.value = g.coerceIn(0f, 25f)
    }

    fun selectPart(partId: String?) {
        _selectedPartId.value = partId
    }

    fun loadProject(proj: MechProjectModel) {
        _project.value = proj.copy(parts = proj.parts.map { it.copy(spawnProgress = 0.1f) })
        _selectedPartId.value = proj.parts.firstOrNull()?.id
        resetCamera()
        postMessage("Загружен проект: ${proj.name}")
    }

    fun newBlankProject() {
        _project.value = MechProjectModel(
            id = "local_${UUID.randomUUID().toString().take(8)}",
            name = "Новый проект",
            category = ProjectCategory.CUSTOM,
            description = "Пустая инженерная сцена",
            parts = listOf(
                MechPart("base_1", "Базовая плита", PartShape.PLATE, "steel_45", 0f, 0.12f, 0f, sx = 3.2f, sy = 0.25f, sz = 3.2f, isStatic = true),
            ),
            connections = emptyList(),
            isBuiltIn = false,
        )
        _selectedPartId.value = "base_1"
        resetCamera()
    }

    fun renameProject(name: String, description: String) {
        _project.update { it.copy(name = name.take(100), description = description.take(500)) }
    }

    fun addPart(shape: PartShape, materialId: String = "titanium_ti64") {
        val count = _project.value.parts.size
        val angle = count * 0.9f
        val radius = if (count == 0) 0f else (1.0f + (count % 4) * 0.35f)
        val px = (kotlin.math.cos(angle) * radius).coerceIn(-3.5f, 3.5f)
        val pz = (kotlin.math.sin(angle) * radius).coerceIn(-3.5f, 3.5f)
        val part = MechPart(
            id = "p_${UUID.randomUUID().toString().take(8)}",
            name = "${shape.labelRu} #${count + 1}",
            shape = shape,
            materialId = materialId,
            px = px,
            py = 0.85f,
            pz = pz,
            targetRpm = when (shape) {
                PartShape.GEAR, PartShape.TURBINE, PartShape.WHEEL, PartShape.ROTOR, PartShape.PISTON, PartShape.SHAFT -> 1800f
                else -> 0f
            },
            powerMw = when (shape) {
                PartShape.REACTOR_CORE -> 450f
                PartShape.GENERATOR -> 120f
                PartShape.SOLAR_PANEL -> 4.5f
                PartShape.BATTERY -> 25f
                PartShape.PUMP -> -8f
                PartShape.ROBOT_ARM -> -2f
                else -> 0f
            },
            pressureBar = when (shape) {
                PartShape.REACTOR_CORE, PartShape.PUMP, PartShape.TURBINE -> 28f
                else -> 1f
            },
            spawnProgress = 0.05f,
        )
        _project.update { it.copy(parts = it.parts + part) }
        _selectedPartId.value = part.id
        postMessage("Добавлена деталь: ${part.name}")
    }

    fun updateSelectedPart(transform: (MechPart) -> MechPart) {
        val sel = _selectedPartId.value ?: return
        _project.update { p ->
            p.copy(parts = p.parts.map { if (it.id == sel) transform(it) else it })
        }
    }

    fun applyMaterialToSelected(materialId: String) {
        val sel = _selectedPartId.value
        val mat = MaterialsCatalog.resolve(materialId, currentCustomMaterials())
        if (sel != null) {
            updateSelectedPart { it.copy(materialId = materialId) }
            postMessage("Материал «${mat.name}» применён к детали")
        } else {
            postMessage("Выберите деталь в 3D-студии, чтобы назначить «${mat.name}»")
        }
    }

    fun duplicateSelectedPart() {
        val sel = _selectedPartId.value ?: return
        val orig = _project.value.parts.firstOrNull { it.id == sel } ?: return
        val copy = orig.copy(
            id = "p_${UUID.randomUUID().toString().take(8)}",
            name = "${orig.name} копия",
            px = (orig.px + 0.8f).coerceIn(-4f, 4f),
            spawnProgress = 0.1f,
        )
        _project.update { it.copy(parts = it.parts + copy) }
        _selectedPartId.value = copy.id
    }

    fun deleteSelectedPart() {
        val sel = _selectedPartId.value ?: return
        _project.update { p ->
            p.copy(
                parts = p.parts.filterNot { it.id == sel },
                connections = p.connections.filterNot { it.fromId == sel || it.toId == sel },
            )
        }
        _selectedPartId.value = _project.value.parts.firstOrNull()?.id
    }

    fun connectParts(fromId: String, toId: String, type: ConnectionType) {
        if (fromId == toId) return
        val exists = _project.value.connections.any {
            (it.fromId == fromId && it.toId == toId) || (it.fromId == toId && it.toId == fromId)
        }
        if (exists) return
        val conn = MechConnection("c_${UUID.randomUUID().toString().take(8)}", fromId, toId, type)
        _project.update { it.copy(connections = it.connections + conn) }
        postMessage("Создана связь: ${type.labelRu}")
    }

    fun runAutoDiagnostics() {
        val cur = _project.value
        val (fp, fc) = MechPhysicsEngine.inspectAndAutoFix(cur.parts, cur.connections)
        _project.value = cur.copy(parts = fp, connections = fc)
        postMessage("Диагностика завершена: узлы проверены и оптимизированы")
    }

    fun saveCurrentProjectToCloud() {
        viewModelScope.launch {
            val result = repository.saveProject(_project.value, currentCustomMaterials())
            result.onSuccess { docId ->
                _project.update { it.copy(id = docId, isBuiltIn = false) }
                postMessage("Проект сохранён в облако ✓")
            }.onFailure { err ->
                postMessage("Ошибка сохранения: ${err.localizedMessage ?: "неизвестная ошибка"}")
            }
        }
    }

    fun deleteCloudProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onSuccess { postMessage("Проект удалён из облака") }
                .onFailure { postMessage("Ошибка удаления: ${it.localizedMessage}") }
        }
    }

    fun saveCustomMaterial(material: MaterialSpec) {
        viewModelScope.launch {
            repository.saveCustomMaterial(material)
                .onSuccess { postMessage("Материал «${material.name}» сохранён в облако ✓") }
                .onFailure { postMessage("Ошибка сохранения материала: ${it.localizedMessage}") }
        }
    }

    // Engine controls
    fun selectEngineType(type: EngineType) {
        _engineTelemetry.update { it.copy(type = type, temperatureC = 42f, overheatWarning = false) }
    }

    fun updateEngineControls(
        throttle: Float? = null,
        loadTorqueNm: Float? = null,
        gearRatio: Float? = null,
        coolingEnabled: Boolean? = null,
        autoGovernor: Boolean? = null,
    ) {
        _engineTelemetry.update { s ->
            s.copy(
                throttle = throttle ?: s.throttle,
                loadTorqueNm = loadTorqueNm ?: s.loadTorqueNm,
                gearRatio = gearRatio ?: s.gearRatio,
                coolingEnabled = coolingEnabled ?: s.coolingEnabled,
                autoGovernor = autoGovernor ?: s.autoGovernor,
            )
        }
    }

    fun openEngineInStudio(type: EngineType) {
        loadProject(EngineeringPresets.byId(type.presetId))
        activeTab.value = MechTab.STUDIO
    }

    // Ballistics controls
    fun updateProjectile(transform: (ProjectileConfig) -> ProjectileConfig) {
        _projectileConfig.update(transform)
    }

    fun setTestTarget(target: TestTargetType) {
        _selectedTarget.value = target
    }

    fun saveCurrentProjectile() {
        val proj = _projectileConfig.value
        val mat = MaterialsCatalog.resolve(proj.materialId, currentCustomMaterials())
        viewModelScope.launch {
            repository.saveProjectile(proj, mat)
                .onSuccess { postMessage("Снаряд «${proj.name}» сохранён в облако ✓") }
                .onFailure { postMessage("Ошибка сохранения снаряда: ${it.localizedMessage}") }
        }
    }

    // AI Engineer 11-step live pipeline
    private fun setStage(activeStep: Int, doneUpTo: Int) {
        _aiState.update { st ->
            st.copy(
                stages = st.stages.map { s ->
                    s.copy(done = s.stepNumber <= doneUpTo, active = s.stepNumber == activeStep)
                }
            )
        }
    }

    fun runAiEngineer(prompt: String, openStudioOnFinish: Boolean = true) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _aiState.value = AiEngineerState(isBuilding = true, stages = AiEngineerState.defaultStages())
            try {
                setStage(activeStep = 1, doneUpTo = 0)
                delay(280)
                setStage(activeStep = 2, doneUpTo = 1)

                val blueprint = aiService.generateBlueprint(
                    userPrompt = trimmed,
                    availableMaterials = allMaterials(),
                    onPartialChars = { chars ->
                        _aiState.update { it.copy(streamedChars = chars) }
                    },
                )

                // Stage 3: Materials selected
                setStage(activeStep = 3, doneUpTo = 2)
                delay(320)

                // Switch to 3D Studio so user watches real-time assembly!
                _project.value = blueprint.project.copy(parts = emptyList(), connections = emptyList())
                _selectedPartId.value = null
                resetCamera()
                if (openStudioOnFinish) {
                    activeTab.value = MechTab.STUDIO
                }

                // Stage 4 & 5: Spawn parts one by one into the 3D scene
                setStage(activeStep = 4, doneUpTo = 3)
                delay(220)
                setStage(activeStep = 5, doneUpTo = 4)
                val spawnedParts = mutableListOf<MechPart>()
                for (part in blueprint.project.parts) {
                    spawnedParts += part.copy(spawnProgress = 0.08f)
                    _project.update { it.copy(parts = spawnedParts.toList()) }
                    _selectedPartId.value = part.id
                    delay(180)
                }

                // Stage 6: Connect nodes one by one
                setStage(activeStep = 6, doneUpTo = 5)
                val spawnedConns = mutableListOf<MechConnection>()
                for (conn in blueprint.project.connections) {
                    spawnedConns += conn
                    _project.update { it.copy(connections = spawnedConns.toList()) }
                    delay(130)
                }

                // Stage 7-10: Tune, inspect, detect & auto-fix
                setStage(activeStep = 7, doneUpTo = 6); delay(240)
                setStage(activeStep = 8, doneUpTo = 7); delay(240)
                setStage(activeStep = 9, doneUpTo = 8); delay(260)
                setStage(activeStep = 10, doneUpTo = 9)
                val (fixedParts, fixedConns) = MechPhysicsEngine.inspectAndAutoFix(spawnedParts, spawnedConns)
                _project.update { it.copy(parts = fixedParts, connections = fixedConns) }
                delay(260)

                // Stage 11: Launch!
                setStage(activeStep = 11, doneUpTo = 11)
                _simRunning.value = true
                _selectedPartId.value = null
                _aiState.update { it.copy(isBuilding = false, lastBlueprint = blueprint, error = null) }
                postMessage("AI-Инженер запустил: ${blueprint.project.name}")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Engineer timed out", e)
                _aiState.update { it.copy(isBuilding = false, error = "Превышено время ожидания Gemini. Попробуйте ещё раз.") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Engineer failed", e)
                _aiState.update {
                    it.copy(
                        isBuilding = false,
                        error = e.localizedMessage ?: "Не удалось сгенерировать конструкцию через Firebase AI Logic.",
                    )
                }
            }
        }
    }

    fun clearAiError() {
        _aiState.update { it.copy(error = null) }
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun clearMessage() {
        _statusMessage.value = null
    }
}
