package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GeoPoint
import com.example.data.model.PlaceSearchResult
import com.example.data.model.SavedPlace
import com.example.data.routing.RouteEngine
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlaceAutocompleteField(
    query: String,
    onQueryChange: (String) -> Unit,
    origin: GeoPoint,
    useMetric: Boolean,
    savedPlaces: List<SavedPlace>,
    onSearchPlaces: suspend (String) -> List<PlaceSearchResult>,
    onResolvePlace: suspend (PlaceSearchResult) -> PlaceSearchResult,
    onPlaceSelected: (PlaceSearchResult) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = "Search address or place",
    placeholder: String = "Search places, streets, or landmarks",
    testTagPrefix: String = "place_search",
    clearOnSelect: Boolean = false
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var isFocused by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var isResolving by remember { mutableStateOf(false) }
    var liveResults by remember { mutableStateOf<List<PlaceSearchResult>>(emptyList()) }
    var hasCompletedSearch by remember { mutableStateOf(false) }
    var suppressNextSearch by remember { mutableStateOf(false) }
    var showDropdown by remember { mutableStateOf(false) }

    val matchingSaved = remember(query, savedPlaces) {
        val q = query.trim()
        val list = if (q.isEmpty()) {
            savedPlaces.take(3)
        } else {
            savedPlaces.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.address.contains(q, ignoreCase = true)
            }.take(3)
        }
        list.map { place ->
            PlaceSearchResult(
                id = "saved_${place.id}",
                primaryName = place.name,
                secondaryAddress = place.address,
                fullAddress = place.address,
                latitude = place.latitude,
                longitude = place.longitude,
                typeLabel = place.category.label,
                isSavedPlace = true
            )
        }
    }

    LaunchedEffect(query, isFocused) {
        if (suppressNextSearch) {
            suppressNextSearch = false
            return@LaunchedEffect
        }
        val clean = query.trim()
        if (!isFocused) {
            showDropdown = false
            return@LaunchedEffect
        }
        if (clean.length < 2) {
            liveResults = emptyList()
            hasCompletedSearch = false
            isSearching = false
            showDropdown = matchingSaved.isNotEmpty()
            return@LaunchedEffect
        }

        showDropdown = true
        isSearching = true
        hasCompletedSearch = false
        delay(350)
        val fetched = try {
            onSearchPlaces(clean)
        } catch (_: Exception) {
            emptyList()
        }
        liveResults = fetched
        isSearching = false
        hasCompletedSearch = true
    }

    val combinedResults = remember(matchingSaved, liveResults) {
        val seenNames = HashSet<String>()
        buildList {
            matchingSaved.forEach {
                seenNames.add("${it.primaryName.lowercase()}|${it.fullAddress.lowercase()}")
                add(it)
            }
            liveResults.forEach {
                val key = "${it.primaryName.lowercase()}|${it.fullAddress.lowercase()}"
                if (seenNames.add(key)) add(it)
            }
        }.take(6)
    }

    val handleSelect: (PlaceSearchResult) -> Unit = { candidate ->
        scope.launch {
            isResolving = candidate.needsDetailsResolution
            val resolved = if (candidate.needsDetailsResolution) {
                onResolvePlace(candidate)
            } else {
                candidate
            }
            isResolving = false
            suppressNextSearch = true
            showDropdown = false
            liveResults = emptyList()
            hasCompletedSearch = false
            if (clearOnSelect) {
                onQueryChange("")
            }
            focusManager.clearFocus()
            onPlaceSelected(resolved)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = { updated ->
                onQueryChange(updated)
                if (!isFocused) isFocused = true
                showDropdown = updated.trim().length >= 2 || matchingSaved.isNotEmpty()
            },
            label = label?.let { { Text(it) } },
            placeholder = {
                Text(
                    text = placeholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = if (isFocused) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                when {
                    isSearching || isResolving -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(48.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    query.isNotEmpty() -> {
                        IconButton(
                            onClick = {
                                suppressNextSearch = false
                                liveResults = emptyList()
                                hasCompletedSearch = false
                                onQueryChange("")
                            },
                            modifier = Modifier.testTag("${testTagPrefix}_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    val first = combinedResults.firstOrNull()
                    if (first != null) {
                        handleSelect(first)
                    } else {
                        focusManager.clearFocus()
                    }
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    isFocused = focusState.isFocused
                    if (focusState.isFocused && (query.trim().length >= 2 || matchingSaved.isNotEmpty())) {
                        showDropdown = true
                    }
                }
                .testTag("${testTagPrefix}_input")
        )

        AnimatedVisibility(
            visible = showDropdown && (combinedResults.isNotEmpty() || isSearching || (hasCompletedSearch && query.trim().length >= 2)),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag("${testTagPrefix}_dropdown")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (combinedResults.isEmpty() && isSearching) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Finding places…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (combinedResults.isEmpty() && hasCompletedSearch) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "No matching places found — try a nearby street or city.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        combinedResults.forEachIndexed { index, result ->
                            PlaceSuggestionRow(
                                result = result,
                                origin = origin,
                                useMetric = useMetric,
                                onClick = { handleSelect(result) },
                                testTag = "${testTagPrefix}_result_$index"
                            )
                            if (index < combinedResults.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(start = 58.dp, end = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceSuggestionRow(
    result: PlaceSearchResult,
    origin: GeoPoint,
    useMetric: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val distanceLabel = remember(result, origin, useMetric) {
        if (result.needsDetailsResolution) {
            ""
        } else {
            val meters = RouteEngine.haversineMeters(
                origin,
                GeoPoint(result.latitude, result.longitude)
            )
            FormatUtils.formatDistance(meters, useMetric)
        }
    }

    val badgeColor = if (result.isSavedPlace) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = if (result.isSavedPlace) Icons.Rounded.Bookmark else Icons.Rounded.Place,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = result.primaryName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (result.secondaryAddress.isNotBlank()) {
                Text(
                    text = result.secondaryAddress,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (result.isSavedPlace || distanceLabel.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = badgeColor.copy(alpha = 0.12f)
            ) {
                Text(
                    text = if (result.isSavedPlace) "Saved" else distanceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
