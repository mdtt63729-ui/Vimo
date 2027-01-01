package aos.vimo.ui.screens.settings.diagnostics

import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import aos.vimo.R
import aos.vimo.data.profile.Profile
import aos.vimo.data.profile.ProfileRegistry
import aos.vimo.data.profile.ProfileRegistryState
import aos.vimo.data.profile.displayName
import aos.vimo.ui.components.profiles.ProfileAvatar
import aos.vimo.ui.components.settings.SettingsListScope
import aos.vimo.ui.components.shared.VimoNavRow
import aos.vimo.ui.utils.rememberPickerLauncher

/** Debug builds only, until the Profiles screens arrive: add, switch to and delete profiles. Kept out of settings search. */
internal fun SettingsListScope.debugProfiles(
    state: ProfileRegistryState?,
    runningId: String,
    onAdd: () -> Unit,
    onAddCopy: () -> Unit,
    onPhoto: (Uri) -> Unit,
    onSwitch: (String) -> Unit,
    onDelete: (Profile) -> Unit,
) {
    if (state == null) return
    group(key = "diagnostics.profiles", header = R.string.diagnostics_profiles_section, footer = R.string.diagnostics_profiles_footer) {
        state.profiles.forEach { profile ->
            val running = profile.id == runningId
            row("diagnostics.profiles.${profile.id}") { shape ->
                VimoNavRow(
                    title = profile.displayName(LocalContext.current),
                    supportingText =
                        stringResource(
                            if (running) R.string.diagnostics_profile_running else R.string.diagnostics_profile_switch,
                        ),
                    onClick = { onSwitch(profile.id) },
                    enabled = !running,
                    showChevron = false,
                    shape = shape,
                    leadingContent = { ProfileAvatar(profile) },
                    trailingContent =
                        if (running || profile.id == state.defaultId) {
                            null
                        } else {
                            {
                                IconButton(onClick = { onDelete(profile) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.diagnostics_profile_delete))
                                }
                            }
                        },
                )
            }
        }
        if (state.profiles.size < ProfileRegistry.MAX_PROFILES) {
            row("diagnostics.profiles.add") { shape ->
                VimoNavRow(
                    title = stringResource(R.string.diagnostics_profile_add),
                    onClick = onAdd,
                    leadingIcon = Icons.Outlined.PersonAdd,
                    showChevron = false,
                    shape = shape,
                )
            }
            row("diagnostics.profiles.photo") { shape ->
                val picker = rememberPickerLauncher(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(onPhoto) }
                VimoNavRow(
                    title = stringResource(R.string.diagnostics_profile_photo),
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    leadingIcon = Icons.Outlined.AddAPhoto,
                    showChevron = false,
                    shape = shape,
                )
            }
            row("diagnostics.profiles.add_copy") { shape ->
                VimoNavRow(
                    title = stringResource(R.string.diagnostics_profile_add_copy),
                    supportingText = stringResource(R.string.diagnostics_profile_add_copy_summary),
                    onClick = onAddCopy,
                    leadingIcon = Icons.Outlined.ContentCopy,
                    showChevron = false,
                    shape = shape,
                )
            }
        }
    }
}
