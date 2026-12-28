package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GalleryFilters
import com.example.data.model.MediaFilter
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.data.model.MemberSummary
import com.example.data.model.SortOrder
import com.example.ui.components.tvFocusRing

@Composable
fun SearchScreen(
    filters: GalleryFilters,
    results: List<MediaItem>,
    mediaFlags: Map<String, MediaFlags>,
    members: List<MemberSummary>,
    availableYears: List<String>,
    selectedIds: Set<String>,
    isSelectionMode: Boolean,
    columnCount: Int,
    onQueryChange: (String) -> Unit,
    onMediaFilterChange: (MediaFilter) -> Unit,
    onMemberChange: (String) -> Unit,
    onYearChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onResetFilters: () -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var memberMenuOpen by remember { mutableStateOf(false) }
    var yearMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val hasActiveFilter = filters.query.isNotBlank() ||
        filters.member != "all" ||
        filters.year != "all" ||
        filters.mediaType != MediaFilter.ALL

    Column(modifier = modifier.fillMaxSize()) {
        // Google Photos pill search bar
        OutlinedTextField(
            value = filters.query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search photos, videos, camera, or member") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (filters.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }, modifier = Modifier.tvFocusRing()) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                    }
                }
            },
            shape = RoundedCornerShape(50),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("search_input"),
        )

        // Media type filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MediaFilter.entries.forEach { mf ->
                FilterChip(
                    selected = filters.mediaType == mf,
                    onClick = { onMediaFilterChange(mf) },
                    label = { Text(mf.label) },
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("filter_chip_${mf.name.lowercase()}"),
                )
            }
        }

        // Member / Year / Sort dropdown row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                FilterChip(
                    selected = filters.member != "all",
                    onClick = { memberMenuOpen = true },
                    label = { Text(if (filters.member == "all") "Member" else filters.member) },
                    trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("filter_member_dropdown"),
                )
                DropdownMenu(expanded = memberMenuOpen, onDismissRequest = { memberMenuOpen = false }) {
                    DropdownMenuItem(text = { Text("All members") }, onClick = { memberMenuOpen = false; onMemberChange("all") })
                    members.forEach { m ->
                        DropdownMenuItem(
                            text = { Text("${m.name} (${m.count})") },
                            onClick = { memberMenuOpen = false; onMemberChange(m.name) },
                        )
                    }
                }
            }

            Box {
                FilterChip(
                    selected = filters.year != "all",
                    onClick = { yearMenuOpen = true },
                    label = { Text(if (filters.year == "all") "Year" else filters.year) },
                    trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("filter_year_dropdown"),
                )
                DropdownMenu(expanded = yearMenuOpen, onDismissRequest = { yearMenuOpen = false }) {
                    DropdownMenuItem(text = { Text("All years") }, onClick = { yearMenuOpen = false; onYearChange("all") })
                    availableYears.forEach { yr ->
                        DropdownMenuItem(text = { Text(yr) }, onClick = { yearMenuOpen = false; onYearChange(yr) })
                    }
                }
            }

            Box {
                FilterChip(
                    selected = false,
                    onClick = { sortMenuOpen = true },
                    leadingIcon = { Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(filters.sortBy.label) },
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("filter_sort_dropdown"),
                )
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    SortOrder.entries.forEach { s ->
                        DropdownMenuItem(text = { Text(s.label) }, onClick = { sortMenuOpen = false; onSortChange(s) })
                    }
                }
            }

            if (hasActiveFilter) {
                TextButton(onClick = onResetFilters, modifier = Modifier.tvFocusRing().testTag("reset_filters_button")) {
                    Text("Reset")
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount.coerceIn(2, 6)),
            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize().testTag("search_results_grid"),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "count_hdr") {
                Text(
                    text = "${results.size} result${if (results.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            if (results.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_search") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("No matching items", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Try a different keyword or reset your filters.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hasActiveFilter) {
                                Spacer(Modifier.height(10.dp))
                                TextButton(
                                    onClick = onResetFilters,
                                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
                                ) {
                                    Text("Clear filters")
                                }
                            }
                        }
                    }
                }
            } else {
                items(results, key = { it.id }) { item ->
                    MediaGridTile(
                        item = item,
                        isFavorite = mediaFlags[item.id]?.favorite == true,
                        isSelected = item.id in selectedIds,
                        isSelectionMode = isSelectionMode,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                    )
                }
            }
        }
    }
}
