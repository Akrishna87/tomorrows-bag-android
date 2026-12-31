package com.akrishna87.tomorrowsbag.ui.kid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akrishna87.tomorrowsbag.ui.TomorrowsBagViewModel
import com.akrishna87.tomorrowsbag.ui.components.SectionCard
import com.akrishna87.tomorrowsbag.ui.components.SubjectTile
import com.akrishna87.tomorrowsbag.util.Dates

private val tileTints = listOf(
    Color(0xFFFFE3EC), Color(0xFFE3F7FF), Color(0xFFFFF4D6), Color(0xFFE8FFE3),
    Color(0xFFEFE3FF), Color(0xFFFFE9E0), Color(0xFFE3FFF6), Color(0xFFFDEAFF)
)

@Composable
fun KidScreen(viewModel: TomorrowsBagViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val profile by viewModel.profile.collectAsState()

    if (!uiState.loaded) return

    val alreadySaved = uiState.tomorrowPackedSubjectIds != null
    val showConfirmation = alreadySaved && !viewModel.isEditingSavedPlan

    if (showConfirmation) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TodayHeader(uiState)
            ConfirmationView(viewModel, uiState)
        }
    } else {
        val selectedIds = viewModel.selectedSubjectIds(uiState)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                // The headings scroll with the tiles, so short screens (landscape,
                // keyboard open) still have room to show the tiles.
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TodayHeader(uiState)
                        val greeting = if (profile.kidName.isNotBlank()) "👋 Hi, ${profile.kidName}!" else "🌟 What are you bringing tomorrow?"
                        Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        val subLine = Dates.formatLong(uiState.tomorrow) + if (profile.kidClass.isNotBlank()) " · 🏫 ${profile.kidClass}" else ""
                        Text(subLine, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(uiState.subjects.size) { index ->
                    val subject = uiState.subjects[index]
                    SubjectTile(
                        subject = subject,
                        selected = subject.id in selectedIds,
                        tint = tileTints[index % tileTints.size],
                        onClick = { viewModel.toggleDraftSubject(uiState, subject.id) }
                    )
                }
            }

            OutlinedTextField(
                value = viewModel.draftNote ?: uiState.tomorrowNote,
                onValueChange = { viewModel.updateDraftNote(it) },
                label = { Text("📝 Anything else to remember?") },
                placeholder = { Text("like PE shoes or a water bottle") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { viewModel.saveTomorrowPlan(uiState) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    if (alreadySaved) "🎒 Save my changes!" else "🎒 All Packed!",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TodayHeader(uiState: com.akrishna87.tomorrowsbag.ui.UiState) {
    Text(
        "Today: ${Dates.formatLong(uiState.today)}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    uiState.holidayTomorrow?.let { holiday ->
        SectionCard {
            Text("🏫 No school tomorrow: ${holiday.name}", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ConfirmationView(viewModel: TomorrowsBagViewModel, uiState: com.akrishna87.tomorrowsbag.ui.UiState) {
    val packedIds = uiState.tomorrowPackedSubjectIds.orEmpty().toSet()
    val packedSubjects = uiState.subjects.filter { it.id in packedIds }

    Text("🎉🎒✨", fontSize = 32.sp)
    Text("All packed for tomorrow!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Text(Dates.formatLong(uiState.tomorrow))

    if (packedSubjects.isEmpty()) {
        Text("Nothing selected", color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        Text(packedSubjects.joinToString("   ") { "${it.emoji} ${it.name}" })
    }

    if (uiState.tomorrowNote.isNotBlank()) {
        Text("📝 ${uiState.tomorrowNote}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    OutlinedButton(
        onClick = { viewModel.startEditingSavedPlan(uiState) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("✏️ Change my answer")
    }
}
