package aos.vimo.ui.components.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import aos.vimo.ui.components.shared.VimoConnectedToggleGroup
import aos.vimo.ui.components.shared.VimoSearchField
import aos.vimo.ui.components.shared.VimoToggleOption
import aos.vimo.ui.utils.LocalWindowSizeClass
import aos.vimo.ui.utils.isMediumWidth

private val KindSwitchWidth = 320.dp

/** Whether [LibraryKindHeader] lays out as one row, so the screen can move its sort chip into it. */
@Composable
internal fun libraryHeaderIsOneRow(): Boolean = LocalWindowSizeClass.current.isMediumWidth

/**
 * Search and the switch between [options] at the top of Downloads and Local media. A phone stacks them;
 * from medium width up they share one row with [trailing] at its end, on the same edges as the list.
 */
@Composable
internal fun <T> LibraryKindHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    options: List<VimoToggleOption<T>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    showKinds: Boolean = true,
) {
    val focusManager = LocalFocusManager.current
    val search: @Composable (Modifier) -> Unit = { fieldModifier ->
        VimoSearchField(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = placeholder,
            onClear = { onQueryChange("") },
            modifier = fieldModifier,
            onSearch = { focusManager.clearFocus() },
            releaseFocusWithKeyboard = true,
        )
    }
    if (libraryHeaderIsOneRow()) {
        Row(
            modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            search(Modifier.weight(1f))
            if (showKinds) VimoConnectedToggleGroup(options, selected, onSelected, Modifier.width(KindSwitchWidth))
            trailing?.invoke()
        }
    } else {
        Column(modifier) {
            search(Modifier.padding(horizontal = 16.dp).fillMaxWidth())
            if (showKinds) {
                VimoConnectedToggleGroup(options, selected, onSelected, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            } else {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
