package com.example.engine

import com.example.data.ConnectionType
import com.example.data.EngineTelemetry
import com.example.data.EngineType
import com.example.data.MaterialSpec
import com.example.data.MaterialsCatalog
import com.example.data.MechConnection
import com.example.data.MechPart
import com.example.data.PartShape
import com.example.data.SimulationTelemetry
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.PI

object MechPhysicsEngine {

    /**
     * Advances multi-system physics simulation by dt seconds:
     * - rotational kinematics & animations
     * - heat generation & thermal conduction across connected parts
     * - cooling tower / radiator dissipation
     * - electrical generation vs demand
     * - pressure propagation
     * - sensor diagnostics & alerts
     */
    fun stepAssembly(
        parts: List<MechPart>,
        connections: List<MechConnection>,
        materials: List<MaterialSpec>,
        dtSec: Float,
        gravityMs2: Float = 9.81f,
    ): Pair<List<MechPart>, SimulationTelemetry> {
        val dt = dtSec.coerceIn(0.001f, 0.1f)
        val byId = parts.associateBy { it.id }
        var totalMass = 0f
        var powerGen = 0f
        var powerUse = 0f
        var pressureSum = 0f
        var pressureCount = 0
        var sensorCount = 0

        val tempMap = parts.associate { it.id to it.temperatureC }.toMutableMap()

        // Step 1: intrinsic heat, power, cooling, kinematics
        val updated = parts.map { part ->
            val mat = MaterialsCatalog.resolve(part.materialId, materials)
            val vol = part.approxVolumeM3()
            totalMass += vol * mat.density

            // Animation angle update
            val angularSpeedRad = (part.targetRpm / 60f) * 2f * PI.toFloat()
            val visualRate = (angularSpeedRad * 0.08f).coerceIn(-12f, 12f)
            val nextAngle = (part.animAngle + visualRate * dt) % (2f * PI.toFloat())
            val nextSpawn = (part.spawnProgress + dt * 2.8f).coerceAtMost(1f)

            // Power balance
            if (part.powerMw > 0f) powerGen += part.powerMw * 1000f
            if (part.powerMw < 0f) powerUse += abs(part.powerMw) * 1000f

            // Intrinsic heating based on shape & RPM
            val heatSource = when (part.shape) {
                PartShape.REACTOR_CORE -> 24f * (0.4f + (part.powerMw / 900f).coerceIn(0f, 1f))
                PartShape.PISTON -> abs(part.targetRpm) * 0.0045f
                PartShape.TURBINE -> abs(part.targetRpm) * 0.0022f
                PartShape.GENERATOR -> abs(part.powerMw) * 0.08f + abs(part.targetRpm) * 0.001f
                PartShape.CYLINDER -> if (part.maxTempC > 1300f) 14f else 0f
                PartShape.RADIATOR, PartShape.COOLING_TOWER -> -22f
                else -> 0f
            }

            // Ambient cooling proportional to thermal conductivity
            val ambient = 22f
            val curT = tempMap[part.id] ?: ambient
            val coolingK = (0.04f + (mat.thermalConductivity / 400f) * 0.09f).coerceIn(0.03f, 0.25f)
            val nextT = (curT + heatSource * dt - (curT - ambient) * coolingK * dt)
                .coerceIn(-20f, mat.meltingPointC * 1.15f)
            tempMap[part.id] = nextT

            if (part.pressureBar > 1.05f) {
                pressureSum += part.pressureBar
                pressureCount++
            }
            if (part.shape == PartShape.SENSOR || part.shape == PartShape.ANTENNA) sensorCount++

            // Integrity degradation if near melting point
            val overheatRatio = (nextT / mat.meltingPointC.coerceAtLeast(100f))
            val nextIntegrity = if (overheatRatio > 0.92f) {
                (part.integrity - dt * 0.05f).coerceIn(0.25f, 1f)
            } else {
                part.integrity
            }

            part.copy(
                animAngle = nextAngle,
                temperatureC = nextT,
                integrity = nextIntegrity,
                currentPowerKw = part.powerMw * 1000f,
                spawnProgress = nextSpawn,
            )
        }

        // Step 2: thermal conduction across PIPE / WELD / SHAFT links
        val deltaTemp = mutableMapOf<String, Float>()
        connections.forEach { conn ->
            val a = byId[conn.fromId] ?: return@forEach
            val b = byId[conn.toId] ?: return@forEach
            val tA = tempMap[a.id] ?: 22f
            val tB = tempMap[b.id] ?: 22f
            val k = when (conn.type) {
                ConnectionType.PIPE -> 0.28f
                ConnectionType.WELD -> 0.16f
                ConnectionType.SHAFT -> 0.12f
                ConnectionType.WIRE -> 0.04f
                else -> 0.02f
            }
            val transfer = (tA - tB) * k * dt
            deltaTemp[a.id] = (deltaTemp[a.id] ?: 0f) - transfer
            deltaTemp[b.id] = (deltaTemp[b.id] ?: 0f) + transfer
        }

        val finalParts = updated.map { part ->
            val d = deltaTemp[part.id] ?: 0f
            part.copy(temperatureC = (part.temperatureC + d).coerceIn(-20f, 3500f))
        }

        val maxT = finalParts.maxOfOrNull { it.temperatureC } ?: 22f
        val avgT = if (finalParts.isNotEmpty()) finalParts.map { it.temperatureC }.average().toFloat() else 22f
        val avgIntegrity = if (finalParts.isNotEmpty()) (finalParts.map { it.integrity }.average() * 100f).toFloat() else 100f

        val alerts = mutableListOf<String>()
        if (powerUse > powerGen && powerUse > 10f) {
            alerts += "Дефицит питания: ${(powerUse - powerGen).toInt()} кВт"
        }
        val hottest = finalParts.maxByOrNull { it.temperatureC }
        if (hottest != null && hottest.temperatureC > 480f) {
            alerts += "Высокая темп.: ${hottest.name} (${hottest.temperatureC.toInt()}°C)"
        }
        if (connections.isEmpty() && finalParts.size >= 2) {
            alerts += "Узлы не соединены"
        }

        val telemetry = SimulationTelemetry(
            running = true,
            gravityMs2 = gravityMs2,
            powerGeneratedKw = powerGen,
            powerConsumedKw = powerUse,
            avgTempC = avgT,
            maxTempC = maxT,
            avgPressureBar = if (pressureCount > 0) pressureSum / pressureCount else 1f,
            totalMassKg = totalMass,
            integrityPct = avgIntegrity,
            activeSensors = sensorCount,
            alerts = alerts,
        )
        return finalParts to telemetry
    }

    fun stepEngine(state: EngineTelemetry, dtSec: Float): EngineTelemetry {
        val dt = dtSec.coerceIn(0.005f, 0.1f)
        val effThrottle = if (state.autoGovernor && state.temperatureC > 145f) {
            (state.throttle * 0.68f).coerceAtLeast(0.15f)
        } else state.throttle

        val maxRpm = when (state.type) {
            EngineType.ICE_V8 -> 7200f
            EngineType.ELECTRIC_MOTOR -> 14000f
            EngineType.GAS_TURBINE -> 28000f
            EngineType.GENERATOR -> 3600f
            EngineType.HYDRO_PUMP -> 3200f
            EngineType.GEARBOX -> 6000f
            EngineType.ROBOTIC_ACTUATOR -> 180f
        }

        val loadDrag = (state.loadTorqueNm / 600f).coerceIn(0f, 0.45f)
        val targetRpm = maxRpm * effThrottle * (1f - loadDrag * 0.4f)
        val rpm = state.rpm + (targetRpm - state.rpm) * (dt * 4.5f).coerceAtMost(1f)

        val baseTorque = when (state.type) {
            EngineType.ICE_V8 -> 540f * (0.45f + effThrottle * 0.7f)
            EngineType.ELECTRIC_MOTOR -> 420f * effThrottle * (1.15f - (rpm / maxRpm) * 0.35f)
            EngineType.GAS_TURBINE -> 780f * (rpm / maxRpm)
            EngineType.GENERATOR -> 650f * effThrottle
            EngineType.HYDRO_PUMP -> 240f * effThrottle
            EngineType.GEARBOX -> 310f * state.gearRatio * effThrottle
            EngineType.ROBOTIC_ACTUATOR -> 620f * effThrottle * (state.gearRatio / 3f)
        }
        val torque = baseTorque.coerceAtLeast(0f)
        val powerKw = (torque * rpm) / 9549f
        val elecOut = when (state.type) {
            EngineType.GENERATOR -> powerKw * 0.91f
            EngineType.ELECTRIC_MOTOR -> -powerKw * 1.07f
            else -> 0f
        }

        val heatRate = when (state.type) {
            EngineType.ICE_V8 -> (rpm / 7000f) * 28f
            EngineType.GAS_TURBINE -> (rpm / 24000f) * 42f
            EngineType.ELECTRIC_MOTOR -> (torque / 400f) * 14f
            EngineType.GENERATOR -> (abs(elecOut) / 250f) * 18f
            EngineType.HYDRO_PUMP -> (rpm / 3000f) * 12f
            else -> (rpm / 5000f) * 8f
        }
        val coolRate = if (state.coolingEnabled) 0.24f else 0.035f
        val targetTemp = 24f + heatRate / coolRate
        val temp = (state.temperatureC + (targetTemp - state.temperatureC) * dt * 0.45f).coerceIn(20f, 340f)

        val pressure = when (state.type) {
            EngineType.HYDRO_PUMP -> (1f + (rpm / 3000f) * 48f).coerceAtLeast(1f)
            EngineType.GAS_TURBINE -> (1f + (rpm / 26000f) * 24f).coerceAtLeast(1f)
            EngineType.ICE_V8 -> (1.0f + effThrottle * 2.2f).coerceAtLeast(1f)
            else -> 1f
        }

        val eff = when (state.type) {
            EngineType.ICE_V8 -> 38f - abs(rpm - 3800f) / 600f
            EngineType.ELECTRIC_MOTOR -> 93f - (temp - 40f).coerceAtLeast(0f) * 0.06f
            EngineType.GAS_TURBINE -> 44f + effThrottle * 8f - (temp - 150f).coerceAtLeast(0f) * 0.08f
            EngineType.GENERATOR -> 91f
            EngineType.HYDRO_PUMP -> 82f
            EngineType.GEARBOX -> 96f - state.gearRatio * 0.6f
            EngineType.ROBOTIC_ACTUATOR -> 86f
        }.coerceIn(18f, 97f)

        val stress = ((rpm / maxRpm) * 58f + (state.loadTorqueNm / 600f) * 28f + if (temp > 140f) 24f else 0f)
            .coerceIn(2f, 100f)

        val nextPhase = (state.phaseRad + (rpm / 60f) * 2f * PI.toFloat() * dt * 0.08f) % (2f * PI.toFloat())
        return state.copy(
            rpm = rpm,
            torqueNm = torque,
            powerKw = powerKw,
            temperatureC = temp,
            pressureBar = pressure,
            efficiencyPct = eff,
            stressPct = stress,
            electricalOutputKw = elecOut,
            overheatWarning = temp > 135f,
            phaseRad = nextPhase,
        )
    }

    fun inspectAndAutoFix(
        parts: List<MechPart>,
        connections: List<MechConnection>,
    ): Pair<List<MechPart>, List<MechConnection>> {
        val fixedParts = parts.map { p ->
            p.copy(
                temperatureC = min(p.temperatureC, 260f),
                integrity = 1f,
                py = max(0.25f, p.py),
                sx = p.sx.coerceIn(0.2f, 6f),
                sy = p.sy.coerceIn(0.2f, 6f),
                sz = p.sz.coerceIn(0.2f, 6f),
            )
        }
        val validIds = fixedParts.map { it.id }.toSet()
        val fixedConns = connections.filter { it.fromId in validIds && it.toId in validIds && it.fromId != it.toId }.toMutableList()

        // Ensure isolated parts get structural/power links to nearest neighbor
        val connectedIds = fixedConns.flatMap { listOf(it.fromId, it.toId) }.toSet()
        val isolated = fixedParts.filter { it.id !in connectedIds }
        if (isolated.isNotEmpty() && fixedParts.size >= 2) {
            isolated.forEachIndexed { idx, p ->
                val target = fixedParts.firstOrNull { it.id != p.id } ?: return@forEachIndexed
                val linkType = when {
                    p.powerMw != 0f -> ConnectionType.WIRE
                    p.targetRpm != 0f -> ConnectionType.SHAFT
                    p.pressureBar > 2f -> ConnectionType.PIPE
                    else -> ConnectionType.WELD
                }
                fixedConns += MechConnection("auto_fix_$idx", p.id, target.id, linkType)
            }
        }
        return fixedParts to fixedConns
    }
}
