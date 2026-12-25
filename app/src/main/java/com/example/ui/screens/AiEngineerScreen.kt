package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.viewmodel.MechTab

private val QUICK_PROMPTS = listOf(
    "Создай мощный турбореактивный двигатель",
    "Построй четырёхколёсного робота-разведчика",
    "Построй атомную электростанцию",
    "Создай автоматизированный завод с конвейером",
    "Спроектируй орбитальную космическую станцию",
    "Собери компактный гидронасосный комплекс",
)

@Composable
fun AiEngineerScreen(vm: MechLabViewModel) {
    val state by vm.aiState.collectAsStateWithLifecycle()
    var prompt by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MechVoid)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MechAmber.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MechAmber, modifier = Modifier.size(24.dp))
            }
            Column {
                Text("AI-Инженер", style = MaterialTheme.typography.headlineMedium, color = MechTextPrimary)
                Text("Самостоятельно проектирует, собирает, проверяет и чинит в 3D", style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
            }
        }

        // Prompt input card
        Surface(
            color = MechObsidian,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MechBorder),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Опишите конструкцию для ИИ-инженера") },
                    placeholder = { Text("Например: Создай четырёхколёсного робота с солнечной панелью") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input"),
                )

                // Quick Russian engineering suggestions
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QUICK_PROMPTS.forEach { sample ->
                        Surface(
                            color = MechPanel,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MechCyan.copy(alpha = 0.35f)),
                            modifier = Modifier.clickable { prompt = sample },
                        ) {
                            Text(
                                text = sample,
                                style = MaterialTheme.typography.labelSmall,
                                color = MechCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }

                Button(
                    onClick = { vm.runAiEngineer(prompt, openStudioOnFinish = true) },
                    enabled = !state.isBuilding && prompt.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MechAmber, contentColor = MechVoid),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("ai_build_button"),
                ) {
                    if (state.isBuilding) {
                        CircularProgressIndicator(Modifier.size(20.dp), MechVoid, strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Проектирование (${state.streamedChars} симв.)…", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Спроектировать и построить в 3D", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // Transparent error banner (never fake AI results)
        state.error?.let { err ->
            Surface(
                color = MechCrimson.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MechCrimson.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MechCrimson)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ошибка AI-Инженера", style = MaterialTheme.typography.titleSmall, color = MechCrimson)
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MechTextPrimary)
                    }
                }
            }
        }

        // 11-step engineering pipeline checklist
        Surface(
            color = MechObsidian,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MechBorder),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Инженерный конвейер (11 этапов)", style = MaterialTheme.typography.titleMedium, color = MechTextPrimary)
                state.stages.forEach { stage ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when {
                            stage.done -> Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MechEmerald, modifier = Modifier.size(18.dp))
                            stage.active -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MechAmber)
                            else -> Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(MechPanel)
                            )
                        }
                        Text(
                            text = "${stage.stepNumber}. ${stage.titleRu}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                stage.done -> MechEmerald
                                stage.active -> MechAmber
                                else -> MechTextSecondary
                            },
                        )
                    }
                }
            }
        }

        // Last generated engineering report
        state.lastBlueprint?.let { bp ->
            Surface(
                color = MechObsidian,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MechEmerald.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(bp.project.name, style = MaterialTheme.typography.headlineSmall, color = MechEmerald)
                    Text(bp.analysisRu, style = MaterialTheme.typography.bodyMedium, color = MechTextPrimary)
                    Text("Материалы: ${bp.materialsRationaleRu}", style = MaterialTheme.typography.bodySmall, color = MechCyan)

                    if (bp.inspectionIssuesRu.isNotEmpty()) {
                        Text("Выявлено при проверке:", style = MaterialTheme.typography.titleSmall, color = MechAmber)
                        bp.inspectionIssuesRu.forEach {
                            Text("• $it", style = MaterialTheme.typography.bodySmall, color = MechTextSecondary)
                        }
                    }
                    if (bp.autoFixesRu.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = MechEmerald, modifier = Modifier.size(16.dp))
                            Text("Внесённые исправления:", style = MaterialTheme.typography.titleSmall, color = MechEmerald)
                        }
                        bp.autoFixesRu.forEach {
                            Text("✓ $it", style = MaterialTheme.typography.bodySmall, color = MechTextPrimary)
                        }
                    }

                    OutlinedButton(
                        onClick = { vm.selectTab(MechTab.STUDIO) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Открыть в 3D-студии")
                    }
                }
            }
        }
    }
}
