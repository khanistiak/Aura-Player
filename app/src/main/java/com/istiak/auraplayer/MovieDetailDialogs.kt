package com.istiak.auraplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.istiak.auraplayer.ui.components.AuraLiquidBufferingRing
import com.istiak.auraplayer.ui.components.LiquidGlassDialogBlurBehind
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import kotlinx.coroutines.launch
import java.util.Locale

private val MdRoyalBlue = Color(0xFF2563EB)
private val MdGoldStar = Color(0xFFF59E0B)

data class TrackChoiceOption(
    val id: String,
    val label: String,
    val detail: String,
    val languageCode: String?
)

@Composable
internal fun EditMovieMetadataDialog(
    video: VideoItem,
    initialTitleQuery: String,
    initialYearQuery: String,
    apiKey: String,
    isIgnored: Boolean,
    repository: TmdbMetadataRepository,
    onRefetchAuto: () -> Unit,
    onSelectCandidate: (TmdbSearchCandidate) -> Unit,
    onToggleIgnore: () -> Unit,
    onOpenTechnicalInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val coroutineScope = rememberCoroutineScope()

    var titleQuery by remember(video.id) { mutableStateOf(initialTitleQuery) }
    var yearQuery by remember(video.id) { mutableStateOf(initialYearQuery) }
    var isSearching by remember(video.id) { mutableStateOf(false) }
    var searchError by remember(video.id) { mutableStateOf<String?>(null) }
    var searchResults by remember(video.id) { mutableStateOf<List<TmdbSearchCandidate>>(emptyList()) }
    var hasSearched by remember(video.id) { mutableStateOf(false) }

    val shape = RoundedCornerShape(24.dp)
    val bg = if (isDark) palette.sheetBackground.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.96f)
    val borderBrush = Brush.verticalGradient(
        if (isDark) listOf(Color.White.copy(alpha = 0.22f), MdRoyalBlue.copy(alpha = 0.24f))
        else listOf(Color.White.copy(alpha = 0.96f), palette.outlineBorder.copy(alpha = 0.85f))
    )
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else palette.outlineBorder.copy(alpha = 0.65f)

    fun performManualSearch() {
        val cleanInput = titleQuery.trim()
        if (cleanInput.isEmpty()) return
        if (apiKey.isBlank()) {
            searchError = "Configure a TMDb API key in AI Studio Secrets or Folders & Library settings first."
            return
        }
        val directTmdbId = MovieDetectionEngine.parseTmdbIdInput(cleanInput)
        isSearching = true
        searchError = null
        hasSearched = true
        coroutineScope.launch {
            if (directTmdbId != null) {
                val result = runCatching { repository.fetchMovieCandidateById(directTmdbId, apiKey) }
                isSearching = false
                result.onSuccess { candidate ->
                    searchResults = listOf(candidate)
                }.onFailure {
                    searchResults = emptyList()
                    searchError = "No movie found for TMDb ID $directTmdbId."
                }
            } else {
                val yearInt = yearQuery.trim().toIntOrNull()?.takeIf { it in 1900..2035 }
                val result = runCatching { repository.searchMovies(cleanInput, yearInt, apiKey) }
                isSearching = false
                result.onSuccess { list ->
                    searchResults = list
                    if (list.isEmpty()) searchError = "No movies found for \"$cleanInput\""
                }.onFailure {
                    searchResults = emptyList()
                    searchError = "Unable to reach TMDb right now. Check your connection or API key."
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassDialogBlurBehind(blurRadius = 22.dp, dimAmount = 0.40f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = 600.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = shape,
                    ambientColor = MdRoyalBlue.copy(alpha = if (isDark) 0.34f else 0.14f),
                    spotColor = MdRoyalBlue.copy(alpha = if (isDark) 0.34f else 0.14f)
                )
                .clip(shape)
                .background(bg)
                .border(1.dp, borderBrush, shape)
                .testTag("edit_movie_metadata_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Movie Metadata",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = video.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.06f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.secondaryText
                    )
                }
            }

            HorizontalDivider(color = dividerColor, thickness = 1.dp)

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Quick Actions Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onRefetchAuto()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), scaleOnFocus = 1.03f)
                            .testTag("movie_meta_refetch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = MdRoyalBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refresh", fontSize = 12.5.sp, color = palette.primaryText, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onToggleIgnore()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), scaleOnFocus = 1.03f)
                            .testTag("movie_meta_ignore_button")
                    ) {
                        Icon(
                            imageVector = if (isIgnored) Icons.Rounded.Movie else Icons.Rounded.Block,
                            contentDescription = null,
                            tint = if (isIgnored) MdRoyalBlue else Color(0xFFDC2626),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isIgnored) "Treat as Movie" else "Ignore",
                            fontSize = 12.5.sp,
                            color = palette.primaryText,
                            maxLines = 1
                        )
                    }
                }

                // Manual TMDb Search Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = titleQuery,
                        onValueChange = { titleQuery = it },
                        label = { Text("Title or TMDb ID", fontSize = 12.sp) },
                        placeholder = { Text("e.g. Hail Mary or 123456", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { performManualSearch() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MdRoyalBlue,
                            unfocusedBorderColor = palette.outlineBorder,
                            focusedTextColor = palette.primaryText,
                            unfocusedTextColor = palette.primaryText
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("movie_meta_search_input")
                    )
                    OutlinedTextField(
                        value = yearQuery,
                        onValueChange = { yearQuery = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Year", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(onSearch = { performManualSearch() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MdRoyalBlue,
                            unfocusedBorderColor = palette.outlineBorder,
                            focusedTextColor = palette.primaryText,
                            unfocusedTextColor = palette.primaryText
                        ),
                        modifier = Modifier.width(84.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { performManualSearch() },
                        enabled = !isSearching && titleQuery.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MdRoyalBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), scaleOnFocus = 1.03f)
                            .testTag("movie_meta_search_button")
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Search TMDb", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenTechnicalInfo()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), scaleOnFocus = 1.03f)
                    ) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = "Technical Info",
                            tint = palette.brandTitleColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (isSearching) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp)
                    ) {
                        AuraLiquidBufferingRing(
                            size = 28.dp,
                            strokeWidth = 2.8.dp,
                            trackColor = MdRoyalBlue.copy(alpha = 0.16f)
                        )
                    }
                } else if (!searchError.isNullOrBlank()) {
                    Text(
                        text = searchError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else if (hasSearched && searchResults.isNotEmpty()) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 250.dp)
                    ) {
                        items(searchResults, key = { it.tmdbId }) { candidate ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.02f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFFF2F6FD))
                                    .border(1.dp, dividerColor, RoundedCornerShape(14.dp))
                                    .clickable {
                                        onDismiss()
                                        onSelectCandidate(candidate)
                                    }
                                    .padding(8.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE3ECFA))
                                ) {
                                    Icon(
                                        Icons.Rounded.Movie,
                                        contentDescription = null,
                                        tint = palette.secondaryText.copy(alpha = 0.5f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (!candidate.posterUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = candidate.posterUrl,
                                            contentDescription = candidate.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = candidate.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.primaryText,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (candidate.releaseYear != null) {
                                            Text(
                                                text = "${candidate.releaseYear}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.secondaryText
                                            )
                                        }
                                        if (candidate.originalLanguage.isNotBlank()) {
                                            Text(
                                                text = candidate.originalLanguage.uppercase(Locale.US),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MdRoyalBlue,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (candidate.rating > 0.0) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = MdGoldStar,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text(
                                                    text = String.format(Locale.US, "%.1f", candidate.rating),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.primaryText,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                        Text(
                                            text = "#${candidate.tmdbId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondaryText.copy(alpha = 0.8f)
                                        )
                                    }
                                    if (candidate.originalTitle.isNotBlank() &&
                                        !candidate.originalTitle.equals(candidate.title, ignoreCase = true)
                                    ) {
                                        Text(
                                            text = candidate.originalTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (candidate.overview.isNotBlank()) {
                                        Text(
                                            text = candidate.overview,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondaryText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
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
internal fun TrackSelectionGlassDialog(
    title: String,
    options: List<TrackChoiceOption>,
    selectedId: String,
    onSelect: (TrackChoiceOption) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val shape = RoundedCornerShape(22.dp)
    val bg = if (isDark) palette.sheetBackground.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.96f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else palette.outlineBorder.copy(alpha = 0.65f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassDialogBlurBehind(blurRadius = 20.dp, dimAmount = 0.36f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .shadow(16.dp, shape)
                .clip(shape)
                .background(bg)
                .border(1.dp, if (isDark) Color.White.copy(alpha = 0.18f) else palette.outlineBorder, shape)
                .padding(vertical = 12.dp)
                .testTag("movie_track_selection_dialog")
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            HorizontalDivider(color = dividerColor, thickness = 1.dp)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .padding(vertical = 4.dp)
            ) {
                items(options, key = { it.id }) { option ->
                    val isSelected = option.id == selectedId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), scaleOnFocus = 1.02f)
                            .clickable {
                                onSelect(option)
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) MdRoyalBlue else palette.primaryText,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (option.detail.isNotBlank()) {
                                Text(
                                    text = option.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = MdRoyalBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MovieMoreActionsDialog(
    isIgnored: Boolean,
    isVaultItem: Boolean,
    onOpenTechnicalInfo: () -> Unit,
    onShare: () -> Unit,
    onMoveToVault: () -> Unit,
    onToggleIgnore: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val shape = RoundedCornerShape(22.dp)
    val bg = if (isDark) palette.sheetBackground.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.96f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else palette.outlineBorder.copy(alpha = 0.65f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassDialogBlurBehind(blurRadius = 20.dp, dimAmount = 0.36f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 380.dp)
                .shadow(16.dp, shape)
                .clip(shape)
                .background(bg)
                .border(1.dp, if (isDark) Color.White.copy(alpha = 0.18f) else palette.outlineBorder, shape)
                .padding(vertical = 8.dp)
        ) {
            MovieActionSheetRow(
                icon = Icons.Rounded.Info,
                label = "Technical Media Info",
                subtitle = "Full streams, bitrate, resolution & decoder specs",
                onClick = { onDismiss(); onOpenTechnicalInfo() }
            )
            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))
            MovieActionSheetRow(
                icon = Icons.Rounded.Share,
                label = "Share Video",
                subtitle = "Send file via Android Share Sheet",
                onClick = { onDismiss(); onShare() }
            )
            if (!isVaultItem) {
                HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                MovieActionSheetRow(
                    icon = Icons.Rounded.Lock,
                    label = "Move to Private Vault",
                    subtitle = "Hide inside Keystore-protected vault",
                    onClick = { onDismiss(); onMoveToVault() }
                )
            }
            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))
            MovieActionSheetRow(
                icon = if (isIgnored) Icons.Rounded.Movie else Icons.Rounded.Block,
                label = if (isIgnored) "Treat as Movie" else "Ignore Metadata",
                subtitle = if (isIgnored) "Allow automatic TMDb matching for this file" else "Keep local thumbnail & media info only",
                onClick = { onDismiss(); onToggleIgnore() }
            )
        }
    }
}

@Composable
private fun MovieActionSheetRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), scaleOnFocus = 1.02f)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MdRoyalBlue, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
