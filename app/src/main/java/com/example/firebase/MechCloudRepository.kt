package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.ConnectionType
import com.example.data.FirestoreMaterialDto
import com.example.data.FirestoreProjectDto
import com.example.data.FirestoreProjectileDto
import com.example.data.MaterialCategory
import com.example.data.MaterialSpec
import com.example.data.MaterialsCatalog
import com.example.data.MechConnection
import com.example.data.MechPart
import com.example.data.MechProjectModel
import com.example.data.PartShape
import com.example.data.ProjectCategory
import com.example.data.ProjectileConfig
import com.example.data.ProjectileShape
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MechCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Требуется вход через Google для доступа к облаку.")
    }

    private fun safeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(96)
        return cleaned.ifBlank { "id_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
    }

    private fun mapPart(m: Map<String, Any?>): MechPart? {
        val id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val shapeRaw = (m["shape"] as? String).orEmpty()
        val shape = enumValues<PartShape>().firstOrNull { it.name == shapeRaw } ?: PartShape.BOX
        return MechPart(
            id = id,
            name = (m["name"] as? String)?.take(64) ?: shape.labelRu,
            shape = shape,
            materialId = (m["materialId"] as? String)?.ifBlank { "steel_45" } ?: "steel_45",
            px = (m["px"] as? Number)?.toFloat() ?: 0f,
            py = (m["py"] as? Number)?.toFloat() ?: 0.6f,
            pz = (m["pz"] as? Number)?.toFloat() ?: 0f,
            rx = (m["rx"] as? Number)?.toFloat() ?: 0f,
            ry = (m["ry"] as? Number)?.toFloat() ?: 0f,
            rz = (m["rz"] as? Number)?.toFloat() ?: 0f,
            sx = (m["sx"] as? Number)?.toFloat()?.coerceIn(0.15f, 8f) ?: 1f,
            sy = (m["sy"] as? Number)?.toFloat()?.coerceIn(0.15f, 8f) ?: 1f,
            sz = (m["sz"] as? Number)?.toFloat()?.coerceIn(0.15f, 8f) ?: 1f,
            isStatic = (m["staticFlag"] as? Boolean) ?: false,
            targetRpm = (m["targetRpm"] as? Number)?.toFloat() ?: 0f,
            powerMw = (m["powerMw"] as? Number)?.toFloat() ?: 0f,
            maxTempC = (m["maxTempC"] as? Number)?.toFloat() ?: 1200f,
            pressureBar = (m["pressureBar"] as? Number)?.toFloat() ?: 1f,
        )
    }

    private fun partToMap(p: MechPart): Map<String, Any> = mapOf(
        "id" to p.id,
        "name" to p.name.take(64),
        "shape" to p.shape.name,
        "materialId" to p.materialId,
        "px" to p.px.toDouble(),
        "py" to p.py.toDouble(),
        "pz" to p.pz.toDouble(),
        "rx" to p.rx.toDouble(),
        "ry" to p.ry.toDouble(),
        "rz" to p.rz.toDouble(),
        "sx" to p.sx.toDouble(),
        "sy" to p.sy.toDouble(),
        "sz" to p.sz.toDouble(),
        "staticFlag" to p.isStatic,
        "targetRpm" to p.targetRpm.toDouble(),
        "powerMw" to p.powerMw.toDouble(),
        "maxTempC" to p.maxTempC.toDouble(),
        "pressureBar" to p.pressureBar.toDouble(),
    )

    private fun mapConn(m: Map<String, Any?>): MechConnection? {
        val id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val from = (m["fromId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val to = (m["toId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val typeRaw = (m["type"] as? String).orEmpty()
        val type = enumValues<ConnectionType>().firstOrNull { it.name == typeRaw } ?: ConnectionType.WELD
        return MechConnection(id = id, fromId = from, toId = to, type = type)
    }

    private fun connToMap(c: MechConnection): Map<String, Any> = mapOf(
        "id" to c.id,
        "fromId" to c.fromId,
        "toId" to c.toId,
        "type" to c.type.name,
    )

    fun observeProjects(): Flow<List<MechProjectModel>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FirestoreProjectDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { dto ->
                            val cat = enumValues<ProjectCategory>().firstOrNull { it.name == dto.category } ?: ProjectCategory.CUSTOM
                            MechProjectModel(
                                id = dto.id,
                                name = dto.name.ifBlank { "Проект" },
                                category = cat,
                                description = dto.description,
                                parts = dto.parts.mapNotNull(::mapPart),
                                connections = dto.connections.mapNotNull(::mapConn),
                                isBuiltIn = false,
                                updatedAtMillis = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                            )
                        }
                        .sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProject(project: MechProjectModel, materials: List<MaterialSpec>): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects"
        return try {
            val uid = requireUserId()
            val trimmedName = project.name.trim().ifBlank { "Проект MECHLAB" }.take(100)
            val trimmedDesc = project.description.trim().take(500)
            val limitedParts = project.parts.take(150)
            val limitedConns = project.connections.take(300)
            val massKg = limitedParts.sumOf {
                (it.approxVolumeM3() * MaterialsCatalog.resolve(it.materialId, materials).density).toDouble()
            }.coerceIn(0.0, 1_000_000_000.0)

            val isExistingCloud = !project.isBuiltIn && project.id.isNotBlank() && !project.id.startsWith("local_") && !project.id.startsWith("preset_") && !project.id.startsWith("ai_")
            val docId = if (isExistingCloud) safeId(project.id) else "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid).collection("projects").document(docId)
            docPath = docRef.path

            if (isExistingCloud) {
                docRef.update(
                    mapOf(
                        "name" to trimmedName,
                        "category" to project.category.name,
                        "description" to trimmedDesc,
                        "parts" to limitedParts.map(::partToMap),
                        "connections" to limitedConns.map(::connToMap),
                        "partCount" to limitedParts.size,
                        "totalMassKg" to massKg,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to trimmedName,
                        "category" to project.category.name,
                        "description" to trimmedDesc,
                        "parts" to limitedParts.map(::partToMap),
                        "connections" to limitedConns.map(::connToMap),
                        "partCount" to limitedParts.size,
                        "totalMassKg" to massKg,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("projects").document(safeId(projectId))
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeCustomMaterials(): Flow<List<MaterialSpec>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/customMaterials"
        emitAll(
            db.collection("users").document(uid).collection("customMaterials")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FirestoreMaterialDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { dto ->
                            val cat = enumValues<MaterialCategory>().firstOrNull { it.name == dto.category } ?: MaterialCategory.EXPERIMENTAL
                            MaterialSpec(
                                id = dto.id,
                                name = dto.name.ifBlank { "Материал" },
                                category = cat,
                                density = dto.density.toFloat(),
                                yieldStrength = dto.yieldStrength.toFloat(),
                                elasticity = dto.elasticity.toFloat(),
                                thermalConductivity = dto.thermalConductivity.toFloat(),
                                electricalConductivity = dto.electricalConductivity.toFloat(),
                                meltingPointC = dto.meltingPointC.toFloat(),
                                metallic = dto.metallic.toFloat(),
                                roughness = dto.roughness.toFloat(),
                                colorHex = dto.colorHex.ifBlank { "#00E5FF" },
                                isCustom = true,
                            )
                        }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCustomMaterial(material: MaterialSpec): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/customMaterials"
        return try {
            val uid = requireUserId()
            val docId = "mat_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val ref = db.collection("users").document(uid).collection("customMaterials").document(docId)
            docPath = ref.path
            val safeHex = if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(material.colorHex)) material.colorHex else "#00E5FF"
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to material.name.trim().ifBlank { "Новый сплав" }.take(80),
                    "category" to material.category.name,
                    "density" to material.density.coerceIn(1f, 50000f).toDouble(),
                    "yieldStrength" to material.yieldStrength.coerceIn(0.1f, 100000f).toDouble(),
                    "elasticity" to material.elasticity.coerceIn(0f, 1f).toDouble(),
                    "thermalConductivity" to material.thermalConductivity.coerceIn(0f, 10000f).toDouble(),
                    "electricalConductivity" to material.electricalConductivity.coerceIn(0f, 1e9f).toDouble(),
                    "meltingPointC" to material.meltingPointC.coerceIn(-270f, 50000f).toDouble(),
                    "metallic" to material.metallic.coerceIn(0f, 1f).toDouble(),
                    "roughness" to material.roughness.coerceIn(0f, 1f).toDouble(),
                    "colorHex" to safeHex,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeProjectiles(): Flow<List<ProjectileConfig>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projectiles"
        emitAll(
            db.collection("users").document(uid).collection("projectiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FirestoreProjectileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { dto ->
                            val sh = enumValues<ProjectileShape>().firstOrNull { it.name == dto.shape } ?: ProjectileShape.AP
                            ProjectileConfig(
                                id = dto.id,
                                name = dto.name.ifBlank { "Снаряд" },
                                shape = sh,
                                materialId = dto.materialId.ifBlank { "titanium_ti64" },
                                caliberMm = dto.caliberMm.toFloat(),
                                lengthMm = dto.lengthMm.toFloat(),
                                velocityMs = dto.velocityMs.toFloat(),
                                spinRate = dto.spinRate.toFloat(),
                                trailColorHex = dto.trailColorHex.ifBlank { "#FF9100" },
                            )
                        }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProjectile(proj: ProjectileConfig, material: MaterialSpec): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projectiles"
        return try {
            val uid = requireUserId()
            val docId = "prj_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val ref = db.collection("users").document(uid).collection("projectiles").document(docId)
            docPath = ref.path
            val safeHex = if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(proj.trailColorHex)) proj.trailColorHex else "#FF9100"
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to proj.name.trim().ifBlank { "Снаряд" }.take(80),
                    "shape" to proj.shape.name,
                    "materialId" to proj.materialId.take(80),
                    "caliberMm" to proj.caliberMm.coerceIn(5f, 1000f).toDouble(),
                    "lengthMm" to proj.lengthMm.coerceIn(10f, 3000f).toDouble(),
                    "velocityMs" to proj.velocityMs.coerceIn(50f, 10000f).toDouble(),
                    "spinRate" to proj.spinRate.coerceIn(0f, 50000f).toDouble(),
                    "trailColorHex" to safeHex,
                    "massKg" to proj.massKg(material).coerceIn(0.01f, 50000f).toDouble(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
