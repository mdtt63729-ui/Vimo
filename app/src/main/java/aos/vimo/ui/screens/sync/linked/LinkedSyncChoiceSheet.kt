package aos.vimo.ui.screens.sync.linked

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import aos.vimo.R
import aos.vimo.ui.components.shared.VimoSheetHeader
import aos.vimo.ui.components.shared.VimoSwitchRow
import aos.vimo.ui.components.shared.quickactions.QuickActionRow
import aos.vimo.ui.components.shared.quickactions.QuickActionsGroup
import aos.vimo.ui.components.shared.quickactions.QuickActionsSheet
import aos.vimo.ui.screens.sync.COLLECTION_KEYS
import aos.vimo.ui.screens.sync.collectionDescription
import aos.vimo.ui.screens.sync.collectionIcon
import aos.vimo.ui.screens.sync.collectionLabel

/** A switch per collection: off leaves it out of what this device sends and takes in. */
@Composable
internal fun LinkedSyncChoiceSheet(
    leftOut: Set<String>,
    onLeftOut: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    QuickActionsSheet(onDismiss = onDismiss, expandFully = true) {
        VimoSheetHeader(
            title = stringResource(R.string.linked_sync_choice),
            subtitle = stringResource(R.string.linked_sync_choice_body),
            onClose = null,
            showDragHandle = false,
            dividerAlpha = null,
        )
        QuickActionsGroup(
            title = null,
            rows =
                COLLECTION_KEYS.map { key ->
                    QuickActionRow(key) { shape ->
                        VimoSwitchRow(
                            title = collectionLabel(key),
                            checked = key !in leftOut,
                            onCheckedChange = { on -> onLeftOut(if (on) leftOut - key else leftOut + key) },
                            supportingText = collectionDescription(key),
                            leadingIcon = collectionIcon(key),
                            shape = shape,
                        )
                    }
                },
        )
    }
}
