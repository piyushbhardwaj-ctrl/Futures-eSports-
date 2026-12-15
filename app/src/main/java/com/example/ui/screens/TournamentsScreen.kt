package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Game
import com.example.data.model.PlayerRegistration
import com.example.data.model.Registration
import com.example.data.model.Tournament
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.ui.components.EmptyArenaState
import com.example.ui.components.TournamentCard
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun TournamentsScreen(
    tournamentsState: UiState<List<Tournament>>,
    gamesState: UiState<List<Game>>,
    myRegistrations: List<Registration>,
    myPlayerRegistrations: List<PlayerRegistration> = emptyList(),
    onOpenTournament: (Tournament) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(HomeFilter.ALL) }
    var selectedGame by remember { mutableStateOf("All Games") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val joinedIds = remember(myRegistrations, myPlayerRegistrations) {
        (myRegistrations.filter { it.status != "CANCELLED" && it.status != "REJECTED" }.map { it.tournamentId } +
            myPlayerRegistrations.filter { it.status != "CANCELLED" && it.status != "REJECTED" }.map { it.tournamentId }).toSet()
    }
    val games = (gamesState as? UiState.Success)?.data ?: emptyList()
    val allTournaments = (tournamentsState as? UiState.Success)?.data ?: emptyList()

    val filtered = remember(allTournaments, searchQuery, selectedFilter, selectedGame) {
        allTournaments.filter { t ->
            val matchesQuery = searchQuery.isBlank() ||
                t.title.contains(searchQuery, ignoreCase = true) ||
                t.tournamentCode.contains(searchQuery, ignoreCase = true) ||
                t.gameName.contains(searchQuery, ignoreCase = true) ||
                t.mapName.contains(searchQuery, ignoreCase = true)
            val matchesGame = selectedGame == "All Games" || t.gameName.equals(selectedGame, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                HomeFilter.ALL -> true
                HomeFilter.SOLO -> t.tournamentType.equals("SOLO", true)
                HomeFilter.DUO -> t.tournamentType.equals("DUO", true)
                HomeFilter.SQUAD -> t.tournamentType.equals("SQUAD", true)
                HomeFilter.FREE_ENTRY -> t.entryFeePoints == 0L
                HomeFilter.UPCOMING -> t.parsedStatus in listOf(TournamentStatus.OPEN, TournamentStatus.ALMOST_FULL)
                HomeFilter.LIVE -> t.parsedStatus == TournamentStatus.LIVE
                HomeFilter.COMPLETED -> t.parsedStatus == TournamentStatus.COMPLETED
            }
            matchesQuery && matchesGame && matchesFilter
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "TOURNAMENTS",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Browse live & upcoming events across all competitive titles",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = ElectricBlue)
                },
                placeholder = { Text("Search tournament, code, game or map...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tournaments_search_input")
            )
        }

        // Game Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val gameOptions = listOf("All Games") + games.map { it.name }.distinct()
            items(gameOptions) { gameName ->
                val selected = selectedGame == gameName
                FilterChip(
                    selected = selected,
                    onClick = { selectedGame = gameName },
                    label = { Text(gameName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                        containerColor = ObsidianCard,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ObsidianBorder,
                        selectedBorderColor = MaterialTheme.colorScheme.secondary
                    )
                )
            }
        }

        // Category Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(HomeFilter.entries) { filter ->
                val selected = selectedFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { selectedFilter = filter },
                    label = {
                        Text(filter.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue,
                        selectedLabelColor = ObsidianBlack,
                        containerColor = ObsidianCard,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        when (tournamentsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricBlue)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyArenaState(
                        icon = Icons.Default.EmojiEvents,
                        title = "Error loading tournaments",
                        subtitle = tournamentsState.message
                    )
                }
            }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyArenaState(
                            icon = Icons.Default.EmojiEvents,
                            title = "No matching tournaments",
                            subtitle = "Adjust your search or category filter to view available brackets."
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filtered, key = { it.id }) { tour ->
                            TournamentCard(
                                tournament = tour,
                                isJoined = tour.id in joinedIds,
                                nowMillis = nowMillis,
                                onCardClick = { onOpenTournament(tour) },
                                onJoinClick = { onOpenTournament(tour) }
                            )
                        }
                    }
                }
            }
        }
    }
}
