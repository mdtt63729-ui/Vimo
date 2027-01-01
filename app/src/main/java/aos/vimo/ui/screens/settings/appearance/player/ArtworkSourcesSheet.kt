package aos.vimo.ui.screens.settings.appearance.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import aos.vimo.R
import aos.vimo.data.music.artwork.RankedArtworkSource
import aos.vimo.ui.components.shared.VimoReorderButtons
import aos.vimo.ui.components.shared.VimoSheetHeader
import aos.vimo.ui.components.shared.VimoSwitch
import aos.vimo.ui.components.shared.LocalDpadNavigation
import aos.vimo.ui.components.shared.ReorderHandle
import aos.vimo.ui.components.shared.artworkSourceDescription
import aos.vimo.ui.components.shared.artworkSourceLabel
import aos.vimo.ui.components.shared.rememberVimoSheetState
import sh.calvin.reorderable.ReorderableColumn

private val RowPadding = 24.dp
private val RowVerticalPadding = 8.dp
private val SheetBottomSpacing = 16.dp

/**
 * The animated artwork sources in the order they are asked, the first with a loop winning. Rows drag by their
 * handle, TalkBack users get Move up and Move down instead, and each can be switched off.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArtworkSourcesSheet(
    sources: List<RankedArtworkSource>,
    onChange: (List<RankedArtworkSource>) -> Unit,
    onDismiss: () -> Unit,
) {
    var ranked by remember(sources) { mutableStateOf(sources) }
    val haptic = LocalHapticFeedback.current
    val moveUp = stringResource(R.string.move_up)
    val moveDown = stringResource(R.string.move_down)

    fun update(next: List<RankedArtworkSource>) {
        ranked = next
        onChange(next)
    }

    fun move(
        from: Int,
        to: Int,
    ) {
        if (from == to || to !in ranked.indices) return
        update(ranked.toMutableList().apply { add(to, removeAt(from)) })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberVimoSheetState(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        VimoSheetHeader(
            title = stringResource(R.string.player_appearance_animated_artwork_sources_title),
            subtitle = stringResource(R.string.player_appearance_animated_artwork_sources_subtitle),
            onClose = onDismiss,
            showDragHandle = false,
        )
        ReorderableColumn(
            list = ranked,
            onSettle = ::move,
            onMove = { haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(
                        PaddingValues(
                            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + SheetBottomSpacing,
                        ),
                    ),
        ) { index, item, isDragging ->
            key(item.source) {
                ReorderableItem {
                    Surface(color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RowPadding)
                                    .semantics {
                                        customActions =
                                            buildList {
                                                if (index > 0) {
                                                    add(
                                                        CustomAccessibilityAction(moveUp) {
                                                            move(index, index - 1)
                                                            true
                                                        },
                                                    )
                                                }
                                                if (index < ranked.lastIndex) {
                                                    add(
                                                        CustomAccessibilityAction(moveDown) {
                                                            move(index, index + 1)
                                                            true
                                                        },
                                                    )
                                                }
                                            }
                                    },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (LocalDpadNavigation.current) {
                                VimoReorderButtons(
                                    onMoveUp = if (index > 0) ({ move(index, index - 1) }) else null,
                                    onMoveDown = if (index < ranked.lastIndex) ({ move(index, index + 1) }) else null,
                                )
                            } else {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(LocalMinimumInteractiveComponentSize.current)
                                            .draggableHandle(),
                                    contentAlignment = Alignment.Center,
                                ) { ReorderHandle() }
                            }
                            Column(modifier = Modifier.weight(1f).padding(vertical = RowVerticalPadding)) {
                                Text(
                                    text = stringResource(artworkSourceLabel(item.source)),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = stringResource(artworkSourceDescription(item.source)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            VimoSwitch(
                                checked = item.enabled,
                                onCheckedChange = { on ->
                                    update(
                                        ranked.map {
                                            if (it.source ==
                                                item.source
                                            ) {
                                                it.copy(enabled = on)
                                            } else {
                                                it
                                            }
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
