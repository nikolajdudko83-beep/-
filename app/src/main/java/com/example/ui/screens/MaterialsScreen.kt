package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LoadState
import com.example.data.MaterialCategory
import com.example.data.MaterialSpec
import com.example.data.MaterialsCatalog
import com.example.engine.Mech3DRenderer
import com.example.ui.theme.MechAmber
import com.example.ui.theme.MechBorder
import com.example.ui.theme.MechCyan
import com.example.ui.theme.MechEmerald
import com.example.ui.theme.MechObsidian
import com.example.ui.theme.MechPanel
import com.example.ui.theme.MechTextPrimary
import com.example.ui.theme.MechTextSecondary
import com.example.ui.theme.MechVoid
import com.example.viewmodel.MechLabViewModel

@Composable
fun MaterialsScreen(vm: MechLabViewModel) {
    val customState by vm.customMaterialsState.collectAsStateWithLifecycle()
    val customMats = (customState as? LoadState.Success)?.data ?: emptyList()
    val allMats = remember(customMats) { MaterialsCatalog.all(customMats) }
    var selectedCategory by remember { mutableStateOf<MaterialCategory?>(null) }
    var showCreator by remember { mutableStateOf(false) }

    val filtered = remember(allMats, selectedCategory) {
        if (selectedCategory == null) allMats else allMats.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MechVoid)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Библиотека материалов", style = MaterialTheme.typography.headlineMedium, color = MechTextPrimary)
                Text("${allMats.size} сплавов, композитов и эксперимент. веществ", style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
            }
            Button(
                onClick = { showCreator = true },
                colors = ButtonDefaults.buttonColors(containerColor = MechCyan, contentColor = MechVoid),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("create_material_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Создать", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Category chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("Все (${allMats.size})") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MechCyan.copy(alpha = 0.2f), selectedLabelColor = MechCyan),
            )
            MaterialCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.labelRu) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MechCyan.copy(alpha = 0.2f), selectedLabelColor = MechCyan),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(filtered, key = { it.id }) { mat ->
                MaterialCard(mat = mat, onApply = { vm.applyMaterialToSelected(mat.id) })
            }
        }
    }

    if (showCreator) {
        CreateMaterialDialog(
            onDismiss = { showCreator = false },
            onSave = { mat ->
                vm.saveCustomMaterial(mat)
                showCreator = false
            },
        )
    }
}

@Composable
private fun MaterialCard(mat: MaterialSpec, onApply: () -> Unit) {
    val swatch = remember(mat.colorHex) { Mech3DRenderer.parseHexColor(mat.colorHex) }
    Surface(
        color = MechObsidian,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (mat.isCustom) MechCyan.copy(alpha = 0.5f) else MechBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(swatch)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(mat.name, style = MaterialTheme.typography.titleMedium, color = MechTextPrimary)
                            if (mat.isCustom) {
                                Icon(Icons.Rounded.CloudDone, contentDescription = "Пользовательский", tint = MechEmerald, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(mat.category.labelRu, style = MaterialTheme.typography.labelSmall, color = MechCyan)
                    }
                }
                Surface(
                    color = MechPanel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MechCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.clickable(onClick = onApply),
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MechCyan, modifier = Modifier.size(14.dp))
                        Text("Применить", style = MaterialTheme.typography.labelSmall, color = MechCyan)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatPill("Плотн.", "${mat.density.toInt()} кг/м³")
                StatPill("Прочн.", "${mat.yieldStrength.toInt()} МПа")
                StatPill("Плавлен.", "${mat.meltingPointC.toInt()} °C")
                StatPill("Теплопр.", "${mat.thermalConductivity.toInt()} Вт/мК")
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MetricBar("Прочность", (mat.yieldStrength / 4000f).coerceIn(0.05f, 1f), MechCyan)
                MetricBar("Упругость", mat.elasticity.coerceIn(0.05f, 1f), MechEmerald)
                MetricBar("Металличность", mat.metallic.coerceIn(0.05f, 1f), MechAmber)
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MechTextSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MechTextPrimary)
    }
}

@Composable
private fun MetricBar(label: String, progress: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MechTextSecondary, modifier = Modifier.width(86.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = MechPanel,
            modifier = Modifier.weight(1f).height(5.dp).clip(CircleShape),
        )
    }
}

@Composable
private fun CreateMaterialDialog(onDismiss: () -> Unit, onSave: (MaterialSpec) -> Unit) {
    var name by remember { mutableStateOf("Гипертитан-М") }
    var density by remember { mutableFloatStateOf(4100f) }
    var strength by remember { mutableFloatStateOf(2400f) }
    var elasticity by remember { mutableFloatStateOf(0.55f) }
    var tempMelt by remember { mutableFloatStateOf(3200f) }
    val palette = listOf("#00E5FF", "#FF9100", "#00E676", "#9C7CFF", "#FF3D57", "#B4C2CF")
    var colorHex by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MechObsidian,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Science, contentDescription = null, tint = MechCyan)
                Text("Новый материал", color = MechTextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Плотность: ${density.toInt()} кг/м³", style = MaterialTheme.typography.labelSmall, color = MechCyan)
                Slider(value = density, onValueChange = { density = it }, valueRange = 150f..25000f)
                Text("Предел прочности: ${strength.toInt()} МПа", style = MaterialTheme.typography.labelSmall, color = MechEmerald)
                Slider(value = strength, onValueChange = { strength = it }, valueRange = 20f..15000f)
                Text("Упругость: ${String.format("%.2f", elasticity)}", style = MaterialTheme.typography.labelSmall, color = MechAmber)
                Slider(value = elasticity, onValueChange = { elasticity = it }, valueRange = 0.05f..0.98f)
                Text("Плавление: ${tempMelt.toInt()} °C", style = MaterialTheme.typography.labelSmall, color = MechTextSecondary)
                Slider(value = tempMelt, onValueChange = { tempMelt = it }, valueRange = 150f..10000f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Mech3DRenderer.parseHexColor(hex))
                                .border(2.dp, if (hex == colorHex) Color.White else Color.Transparent, CircleShape)
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        MaterialSpec(
                            id = "custom_pending",
                            name = name.ifBlank { "Новый сплав" },
                            category = MaterialCategory.EXPERIMENTAL,
                            density = density,
                            yieldStrength = strength,
                            elasticity = elasticity,
                            thermalConductivity = 180f,
                            electricalConductivity = 4.5e6f,
                            meltingPointC = tempMelt,
                            metallic = 0.85f,
                            roughness = 0.2f,
                            colorHex = colorHex,
                            isCustom = true,
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MechCyan, contentColor = MechVoid),
            ) {
                Text("Сохранить в облако")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена", color = MechTextSecondary) }
        },
    )
}
