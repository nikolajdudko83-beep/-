package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PartShape(val labelRu: String, val groupRu: String) {
    // Базовые
    BOX("Блок", "Базовые"),
    CYLINDER("Цилиндр", "Базовые"),
    SPHERE("Сфера", "Базовые"),
    CONE("Конус", "Базовые"),
    PLATE("Плита", "Базовые"),
    PIPE("Труба", "Базовые"),
    FRAME("Каркас", "Базовые"),
    HEX_PRISM("Шестигранник", "Базовые"),

    // Механизмы
    GEAR("Шестерня", "Механизмы"),
    SHAFT("Вал", "Механизмы"),
    PISTON("Поршень", "Механизмы"),
    TURBINE("Турбина", "Механизмы"),
    WHEEL("Колесо", "Механизмы"),
    SERVO("Сервопривод", "Механизмы"),
    ROTOR("Ротор", "Механизмы"),
    PUMP("Насос", "Механизмы"),

    // Энергетика и реакторы
    REACTOR_CORE("Ядро реактора", "Энергетика"),
    GENERATOR("Генератор", "Энергетика"),
    BATTERY("Батарея", "Энергетика"),
    RADIATOR("Радиатор", "Энергетика"),
    SOLAR_PANEL("Солн. панель", "Энергетика"),
    TRANSFORMER("Трансформатор", "Энергетика"),
    CAPACITOR("Конденсатор", "Энергетика"),
    COOLING_TOWER("Градирня", "Энергетика"),

    // Заводы, сенсоры, космос
    CONVEYOR("Конвейер", "Промышленность"),
    ROBOT_ARM("Манипулятор", "Промышленность"),
    SENSOR("Датчик", "Промышленность"),
    NOZZLE("Сопло", "Промышленность"),
    ARMOR_PLATE("Бронеплита", "Промышленность"),
    ANTENNA("Антенна", "Промышленность"),
    VALVE("Клапан", "Промышленность"),
    HAB_MODULE("Жилой модуль", "Промышленность"),
}

enum class ConnectionType(val labelRu: String, val colorHex: String) {
    WELD("Сварка", "#8CA5BF"),
    SHAFT("Вал / Привод", "#FFB74D"),
    WIRE("Электросеть", "#00E5FF"),
    PIPE("Трубопровод", "#29B6F6"),
    HINGE("Шарнир", "#9C7CFF"),
    SENSOR_LINK("Автоматизация", "#00E676"),
}

enum class MaterialCategory(val labelRu: String) {
    METAL("Металлы"),
    COMPOSITE("Композиты"),
    CERAMIC("Керамика / Стекло"),
    POLYMER("Полимеры / Резина"),
    EXPERIMENTAL("Эксперимент."),
}

enum class ProjectCategory(val labelRu: String) {
    ENGINE("Двигатель"),
    ROBOT("Робот"),
    FACTORY("Завод"),
    POWER_PLANT("Электростанция"),
    SPACE_STATION("Косм. станция"),
    CUSTOM("Свой проект"),
    AI_GENERATED("AI-проект"),
}

enum class ProjectileShape(val labelRu: String, val dragCoeff: Float, val penFactor: Float) {
    AP("Бронебойный", 0.24f, 1.45f),
    HE("Осколочный", 0.36f, 0.72f),
    SLUG("Болванка", 0.42f, 1.05f),
    WEDGE("Клин", 0.21f, 1.55f),
    SPHERE("Сфера", 0.47f, 0.85f),
    PLASMA("Плазма-заряд", 0.16f, 1.75f),
}

enum class TestTargetType(
    val labelRu: String,
    val armorThicknessMm: Float,
    val materialId: String,
    val layers: Int,
) {
    VIRTUAL_TANK("Виртуальный танк", 140f, "steel_45", 3),
    ARMOR_DUMMY("Бронеманекен", 42f, "kevlar", 2),
    TITANIUM_RIG("Титановый стенд", 85f, "titanium_ti64", 1),
    CERAMIC_BLOCK("Керамический блок", 110f, "sic_ceramic", 2),
    RUBBER_DAMPER("Резиновый демпфер", 220f, "neoprene", 4),
}

data class MaterialSpec(
    val id: String,
    val name: String,
    val category: MaterialCategory,
    val density: Float,             // kg/m^3
    val yieldStrength: Float,       // MPa
    val elasticity: Float,          // 0..1
    val thermalConductivity: Float, // W/(m*K)
    val electricalConductivity: Float, // S/m
    val meltingPointC: Float,       // Celsius
    val metallic: Float,            // 0..1
    val roughness: Float,           // 0..1
    val colorHex: String,
    val isCustom: Boolean = false,
)

data class MechPart(
    val id: String,
    val name: String,
    val shape: PartShape,
    val materialId: String,
    val px: Float = 0f,
    val py: Float = 0.5f,
    val pz: Float = 0f,
    val rx: Float = 0f,
    val ry: Float = 0f,
    val rz: Float = 0f,
    val sx: Float = 1f,
    val sy: Float = 1f,
    val sz: Float = 1f,
    val isStatic: Boolean = false,
    val targetRpm: Float = 0f,
    val powerMw: Float = 0f,
    val maxTempC: Float = 1200f,
    val pressureBar: Float = 1f,
    // Runtime simulation fields
    val animAngle: Float = 0f,
    val temperatureC: Float = 22f,
    val integrity: Float = 1f,
    val currentPowerKw: Float = 0f,
    val spawnProgress: Float = 1f,
) {
    fun approxVolumeM3(): Float {
        val base = sx * sy * sz * 0.25f
        return when (shape) {
            PartShape.SPHERE -> (base * 0.52f).coerceAtLeast(0.02f)
            PartShape.CONE -> (base * 0.33f).coerceAtLeast(0.02f)
            PartShape.CYLINDER, PartShape.SHAFT, PartShape.PISTON, PartShape.WHEEL, PartShape.ROTOR ->
                (base * 0.78f).coerceAtLeast(0.02f)
            PartShape.PIPE, PartShape.FRAME -> (base * 0.42f).coerceAtLeast(0.02f)
            PartShape.PLATE, PartShape.ARMOR_PLATE, PartShape.SOLAR_PANEL ->
                (base * 0.38f).coerceAtLeast(0.02f)
            else -> base.coerceAtLeast(0.02f)
        }
    }
}

data class MechConnection(
    val id: String,
    val fromId: String,
    val toId: String,
    val type: ConnectionType,
    val flowRate: Float = 1f,
)

data class ProjectileConfig(
    val id: String = "local_proj",
    val name: String = "AP-120 Титан",
    val shape: ProjectileShape = ProjectileShape.AP,
    val materialId: String = "titanium_ti64",
    val caliberMm: Float = 120f,
    val lengthMm: Float = 600f,
    val velocityMs: Float = 1520f,
    val spinRate: Float = 12000f,
    val trailColorHex: String = "#FF9100",
) {
    fun massKg(material: MaterialSpec): Float {
        val r = (caliberMm / 2000f)
        val h = (lengthMm / 1000f)
        val shapeFactor = when (shape) {
            ProjectileShape.SPHERE -> (4f / 3f) * r / h.coerceAtLeast(0.01f)
            ProjectileShape.WEDGE, ProjectileShape.AP -> 0.62f
            ProjectileShape.PLASMA -> 0.35f
            ProjectileShape.HE -> 0.78f
            ProjectileShape.SLUG -> 0.92f
        }
        val vol = (Math.PI * r * r * h * shapeFactor).toFloat().coerceAtLeast(0.00001f)
        return (vol * material.density).coerceIn(0.01f, 50000f)
    }

    fun kineticEnergyMj(material: MaterialSpec): Float {
        val m = massKg(material)
        return (0.5f * m * velocityMs * velocityMs) / 1_000_000f
    }

    fun estimatedPenetrationMm(material: MaterialSpec, targetMat: MaterialSpec): Float {
        val ke = kineticEnergyMj(material) * 1_000_000f
        val areaMm2 = (Math.PI * (caliberMm / 2f) * (caliberMm / 2f)).toFloat().coerceAtLeast(10f)
        val strengthRatio = (material.yieldStrength / targetMat.yieldStrength.coerceAtLeast(50f)).coerceIn(0.25f, 3.2f)
        return ((ke / (areaMm2 * 18f)) * shape.penFactor * strengthRatio * 0.48f).coerceIn(1f, 950f)
    }
}

enum class EngineType(val labelRu: String, val presetId: String) {
    ICE_V8("ДВС V8", "preset_v8"),
    ELECTRIC_MOTOR("Электродвигатель", "preset_emotor"),
    GAS_TURBINE("Газовая турбина", "preset_turbine"),
    GENERATOR("Генератор", "preset_generator"),
    HYDRO_PUMP("Гидронасос", "preset_pump"),
    GEARBOX("Редуктор", "preset_gearbox"),
    ROBOTIC_ACTUATOR("Робопривод", "preset_actuator"),
}

data class EngineTelemetry(
    val type: EngineType = EngineType.ICE_V8,
    val throttle: Float = 0.55f,
    val loadTorqueNm: Float = 180f,
    val gearRatio: Float = 3.2f,
    val coolingEnabled: Boolean = true,
    val autoGovernor: Boolean = true,
    val rpm: Float = 3200f,
    val torqueNm: Float = 410f,
    val powerKw: Float = 137f,
    val temperatureC: Float = 94f,
    val pressureBar: Float = 4.2f,
    val efficiencyPct: Float = 39f,
    val stressPct: Float = 46f,
    val electricalOutputKw: Float = 0f,
    val overheatWarning: Boolean = false,
    val phaseRad: Float = 0f,
)

data class SimulationTelemetry(
    val running: Boolean = true,
    val gravityMs2: Float = 9.81f,
    val powerGeneratedKw: Float = 0f,
    val powerConsumedKw: Float = 0f,
    val avgTempC: Float = 22f,
    val maxTempC: Float = 22f,
    val avgPressureBar: Float = 1f,
    val totalMassKg: Float = 0f,
    val integrityPct: Float = 100f,
    val activeSensors: Int = 0,
    val alerts: List<String> = emptyList(),
)

data class MechProjectModel(
    val id: String = "",
    val name: String = "Новый проект",
    val category: ProjectCategory = ProjectCategory.CUSTOM,
    val description: String = "",
    val parts: List<MechPart> = emptyList(),
    val connections: List<MechConnection> = emptyList(),
    val isBuiltIn: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

// Firestore DTOs (@Keep + @IgnoreExtraProperties + default values + @DocumentId)
@Keep
@IgnoreExtraProperties
data class FirestoreProjectDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "CUSTOM",
    val description: String = "",
    val parts: List<Map<String, Any?>> = emptyList(),
    val connections: List<Map<String, Any?>> = emptyList(),
    val partCount: Long = 0L,
    val totalMassKg: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreMaterialDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "EXPERIMENTAL",
    val density: Double = 2700.0,
    val yieldStrength: Double = 300.0,
    val elasticity: Double = 0.3,
    val thermalConductivity: Double = 50.0,
    val electricalConductivity: Double = 100000.0,
    val meltingPointC: Double = 1000.0,
    val metallic: Double = 0.5,
    val roughness: Double = 0.4,
    val colorHex: String = "#00E5FF",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreProjectileDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val shape: String = "AP",
    val materialId: String = "titanium_ti64",
    val caliberMm: Double = 120.0,
    val lengthMm: Double = 600.0,
    val velocityMs: Double = 1500.0,
    val spinRate: Double = 12000.0,
    val trailColorHex: String = "#FF9100",
    val massKg: Double = 15.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface LoadState<out T> {
    data object Idle : LoadState<Nothing>
    data object Loading : LoadState<Nothing>
    data class Success<T>(val data: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}
