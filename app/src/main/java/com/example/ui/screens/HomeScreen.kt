package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TazkiyahRepository
import com.example.model.DailyHikmah
import com.example.model.MuhasabahEntry
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.MuhasabahHistoryCard
import com.example.ui.components.QalbTrendChart

@Composable
fun HomeScreen(
    displayName: String,
    profileState: UiState<UserProfile?>,
    entriesState: UiState<List<MuhasabahEntry>>,
    todayHikmah: DailyHikmah,
    onStartMuhasabah: () -> Unit,
    onOpenTherapy: () -> Unit,
    onEntryClick: (MuhasabahEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = TazkiyahRepository.todayDateKey()
    val firstName = displayName.trim().substringBefore(" ").ifBlank { "Sahabat" }
    val profile = (profileState as? UiState.Success)?.data
    val streak = profile?.currentStreak ?: 0L

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HeroSanctuaryBanner(
                    firstName = firstName,
                    streak = streak
                )
            }

            item {
                val entries = (entriesState as? UiState.Success)?.data.orEmpty()
                val checkedInToday = entries.any { it.dateKey == todayKey }
                DailyActionCard(
                    checkedInToday = checkedInToday,
                    dailyGoal = profile?.dailyGoalCount ?: 5L,
                    todayHabitsDone = entries.firstOrNull { it.dateKey == todayKey }?.completedHabits?.size ?: 0,
                    onStartMuhasabah = onStartMuhasabah,
                    onOpenTherapy = onOpenTherapy
                )
            }

            item {
                HikmahBridgeCard(hikmah = todayHikmah)
            }

            when (entriesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = entriesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val entries = entriesState.data
                    item {
                        QalbTrendChart(entries = entries)
                    }

                    item {
                        Text(
                            text = "Riwayat Muhasabah Terbaru",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (entries.isEmpty()) {
                        item {
                            EmptyMuhasabahCard(onStartMuhasabah = onStartMuhasabah)
                        }
                    } else {
                        items(entries.take(10), key = { it.id }) { entry ->
                            MuhasabahHistoryCard(
                                entry = entry,
                                onClick = { onEntryClick(entry) }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun HeroSanctuaryBanner(
    firstName: String,
    streak: Long
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_qalb_hero),
            contentDescription = stringResource(R.string.cd_hero_banner),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x33071E17),
                            Color(0xCC071E17)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = Color(0xCC104034),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = Color(0xFFE6C77A),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$streak Hari Istiqomah",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFAF6EE)
                    )
                }
            }

            Column {
                Text(
                    text = "Assalamu'alaikum, $firstName",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFFAF6EE)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Jaga kejernihan hati dengan evaluasi sadar setiap hari.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE5EAE5)
                )
            }
        }
    }
}

@Composable
private fun DailyActionCard(
    checkedInToday: Boolean,
    dailyGoal: Long,
    todayHabitsDone: Int,
    onStartMuhasabah: () -> Unit,
    onOpenTherapy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (checkedInToday) "Muhasabah Hari Ini Terjaga" else "Waktunya Evaluasi Hati",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (checkedInToday) {
                            "Anda telah mencatat $todayHabitsDone dari target $dailyGoal amalan hari ini. Tetap jaga muraqabah."
                        } else {
                            "Luangkan 3 menit untuk meninjau kondisi qalbu, pemicu emosi, dan syukur hari ini."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartMuhasabah,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_start_muhasabah_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (checkedInToday) "Catat Lagi" else "Mulai Muhasabah",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenTherapy,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("home_sakinah_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Air,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Napas Sakinah")
                }
            }
        }
    }
}

@Composable
private fun HikmahBridgeCard(hikmah: DailyHikmah) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Hikmah Syariat & Neuroscience",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = hikmah.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "“${hikmah.ayahOrHadith}”",
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "— ${hikmah.source}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = hikmah.neuroBridge,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyMuhasabahCard(onStartMuhasabah: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.SelfImprovement,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Belum Ada Catatan Muhasabah",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Mulai evaluasi diri pertama Anda untuk memantau kejernihan hati dan membentuk jalur kebiasaan baru di otak.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onStartMuhasabah,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Tulis Muhasabah Pertama")
            }
        }
    }
}
