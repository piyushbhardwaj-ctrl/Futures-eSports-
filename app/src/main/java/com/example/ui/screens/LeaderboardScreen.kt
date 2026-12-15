package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Game
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PublishedResult
import com.example.data.model.Team
import com.example.data.model.UiState
import com.example.ui.components.EmptyArenaState
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.TextSecondary

@Composable
fun LeaderboardScreen(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    teamsState: UiState<List<Team>>,
    gamesState: UiState<List<Game>>,
    publishedResultsState: UiState<List<PublishedResult>> = UiState.Success(emptyList()),
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedPeriod by remember { mutableStateOf("All-Time") }
    var selectedGame by remember { mutableStateOf("All Games") }
    var selectedTournamentFilter by remember { mutableStateOf("All Tournaments") }

    val periods = listOf("All-Time", "Monthly", "Weekly", "Daily")
    val games = (gamesState as? UiState.Success)?.data ?: emptyList()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("LEADERBOARD", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = "Verified competitive rankings & official published tournament standings",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianCard,
            contentColor = ElectricBlue
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Players") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Match Standings", maxLines = 1) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Teams") })
        }

        if (selectedTab != 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(periods) { p ->
                    val selected = selectedPeriod == p
                    FilterChip(
                        selected = selected,
                        onClick = { selectedPeriod = p },
                        label = { Text(p) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = ObsidianBlack,
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        if (selectedTab == 0) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val gameOptions = listOf("All Games") + games.map { it.name }.distinct()
                items(gameOptions) { g ->
                    val selected = selectedGame == g
                    FilterChip(
                        selected = selected,
                        onClick = { selectedGame = g },
                        label = { Text(g) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonPurple,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                when (leaderboardState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricBlue)
                    }
                    is UiState.Error -> Box(Modifier.padding(16.dp)) {
                        EmptyArenaState(Icons.Default.Leaderboard, "Error loading rankings", leaderboardState.message)
                    }
                    is UiState.Success -> {
                        val now = System.currentTimeMillis()
                        val periodCutoff = when (selectedPeriod) {
                            "Daily" -> now - 86_400_000L
                            "Weekly" -> now - 86_400_000L * 7L
                            "Monthly" -> now - 86_400_000L * 30L
                            else -> 0L
                        }
                        val entries = leaderboardState.data.filter { entry ->
                            val gameOk = selectedGame == "All Games" || entry.primaryGame.equals(selectedGame, true)
                            val periodOk = periodCutoff == 0L || (entry.updatedAt?.toDate()?.time ?: now) >= periodCutoff
                            gameOk && periodOk
                        }

                        if (entries.isEmpty()) {
                            Box(Modifier.padding(16.dp)) {
                                EmptyArenaState(
                                    icon = Icons.Default.EmojiEvents,
                                    title = "No ranked players for this filter",
                                    subtitle = "Verified tournament results will populate player rankings here."
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(entries, key = { _, e -> e.id }) { index, entry ->
                                    LeaderboardPlayerRow(rank = index + 1, entry = entry)
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                when (publishedResultsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricBlue)
                    }
                    is UiState.Error -> Box(Modifier.padding(16.dp)) {
                        EmptyArenaState(Icons.Default.Leaderboard, "Error loading match standings", publishedResultsState.message)
                    }
                    is UiState.Success -> {
                        val allPublished = publishedResultsState.data
                        val tournamentNames = remember(allPublished) {
                            listOf("All Tournaments") + allPublished.map { it.tournamentTitle }.filter { it.isNotBlank() }.distinct()
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(tournamentNames) { tName ->
                                val selected = selectedTournamentFilter == tName
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedTournamentFilter = tName },
                                    label = { Text(tName, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricBlue,
                                        selectedLabelColor = ObsidianBlack,
                                        containerColor = ObsidianCard,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                        val filteredPublished = remember(allPublished, selectedTournamentFilter) {
                            allPublished
                                .filter { selectedTournamentFilter == "All Tournaments" || it.tournamentTitle == selectedTournamentFilter }
                                .sortedWith(compareBy<PublishedResult> { it.rank }.thenByDescending { it.totalPoints })
                        }
                        if (filteredPublished.isEmpty()) {
                            Box(Modifier.padding(16.dp)) {
                                EmptyArenaState(
                                    icon = Icons.Default.EmojiEvents,
                                    title = "No published match standings yet",
                                    subtitle = "Official Solo, Duo, and Squad tournament results published by admins appear here."
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filteredPublished, key = { it.id }) { pub ->
                                    LeaderboardPublishedMatchRow(pub = pub)
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                when (teamsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricBlue)
                    }
                    is UiState.Error -> Box(Modifier.padding(16.dp)) {
                        EmptyArenaState(Icons.Default.Leaderboard, "Error loading teams", teamsState.message)
                    }
                    is UiState.Success -> {
                        val sortedTeams = teamsState.data.sortedWith(
                            compareByDescending<Team> { it.tournamentPoints }
                                .thenByDescending { it.wins }
                                .thenByDescending { it.totalKills }
                        )
                        if (sortedTeams.isEmpty()) {
                            Box(Modifier.padding(16.dp)) {
                                EmptyArenaState(
                                    icon = Icons.Default.EmojiEvents,
                                    title = "No teams ranked yet",
                                    subtitle = "Create an optional clan roster in Profile -> Team Management to climb the team leaderboard."
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(sortedTeams, key = { _, t -> t.id }) { index, team ->
                                    LeaderboardTeamRow(rank = index + 1, team = team)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardPublishedMatchRow(pub: PublishedResult) {
    val rankColor = when (pub.rank.toInt()) {
        1 -> ChampionshipGold
        2 -> Color(0xFFE2E8F0)
        3 -> Color(0xFFCD7F32)
        else -> ElectricBlue
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = if (pub.rank <= 3L) ObsidianCardElevated else ObsidianCard),
        border = BorderStroke(1.dp, if (pub.rank == 1L) ChampionshipGold.copy(alpha = 0.65f) else ObsidianBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = rankColor.copy(alpha = 0.18f),
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp),
                    border = BorderStroke(1.dp, rankColor)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#${pub.rank}",
                            style = MaterialTheme.typography.labelLarge,
                            color = rankColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (pub.teamName.isNotBlank()) "${pub.teamName} (${pub.playerName})" else pub.playerName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pub.tournamentTitle} • M${pub.matchNumber} (${pub.category}) • ${pub.kills}K • Place ${pub.placementPoints} + Kill ${pub.killPoints}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${pub.totalPoints} PTS",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampionshipGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = pub.mapName,
                    style = MaterialTheme.typography.labelSmall,
                    color = LiveEmerald
                )
            }
        }
    }
}

@Composable
private fun LeaderboardPlayerRow(rank: Int, entry: LeaderboardEntry) {
    val rankColor = when (rank) {
        1 -> ChampionshipGold
        2 -> Color(0xFFE2E8F0)
        3 -> Color(0xFFCD7F32)
        else -> ElectricBlue
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = if (rank <= 3) ObsidianCardElevated else ObsidianCard),
        border = BorderStroke(1.dp, if (rank == 1) ChampionshipGold.copy(alpha = 0.65f) else ObsidianBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = rankColor.copy(alpha = 0.18f),
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp),
                    border = BorderStroke(1.dp, rankColor)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelLarge,
                            color = rankColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = entry.username,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.primaryGame} • ${entry.wins}W • ${entry.totalKills}K • ${entry.recentForm}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.tournamentPoints} PTS",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampionshipGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${entry.matchesPlayed} matches",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun LeaderboardTeamRow(rank: Int, team: Team) {
    val rankColor = if (rank == 1) ChampionshipGold else ElectricBlue
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, if (rank == 1) ChampionshipGold.copy(alpha = 0.6f) else ObsidianBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = rankColor.copy(alpha = 0.18f),
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("#$rank", style = MaterialTheme.typography.labelLarge, color = rankColor, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Capt: ${team.captainName} • ${team.memberUids.size} players • ${team.wins}W • ${team.totalKills}K",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            Text(
                text = "${team.tournamentPoints} PTS",
                style = MaterialTheme.typography.titleMedium,
                color = ChampionshipGold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
