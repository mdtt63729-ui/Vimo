package aos.vimo.ui.screens.update

import com.google.common.truth.Truth.assertThat
import aos.vimo.data.update.InstallPhase
import aos.vimo.data.update.UpdateDownload
import aos.vimo.data.update.UpdateFailure
import org.junit.Test

class UpdateStageTest {
    @Test
    fun `nothing downloaded offers the download`() {
        assertThat(updateStage(UpdateDownload.Idle, canInstall = true, install = InstallPhase.Idle))
            .isEqualTo(UpdateStage.Available)
    }

    @Test
    fun `a finished download asks for the install permission before offering install`() {
        assertThat(updateStage(UpdateDownload.Ready, canInstall = false, install = InstallPhase.Idle))
            .isEqualTo(UpdateStage.NeedsPermission)
        assertThat(updateStage(UpdateDownload.Ready, canInstall = true, install = InstallPhase.Idle))
            .isEqualTo(UpdateStage.Ready)
    }

    @Test
    fun `a rejected install keeps its reason and retries the install`() {
        assertThat(updateStage(UpdateDownload.Ready, canInstall = true, install = InstallPhase.Failed(UpdateFailure.CONFLICT)))
            .isEqualTo(UpdateStage.Failed(UpdateFailure.CONFLICT, retriesInstall = true))
    }

    @Test
    fun `a waiting confirmation can be shown again`() {
        assertThat(updateStage(UpdateDownload.Ready, canInstall = true, install = InstallPhase.Confirming))
            .isEqualTo(UpdateStage.Confirming)
    }

    @Test
    fun `an install in progress shows the session progress`() {
        assertThat(updateStage(UpdateDownload.Ready, canInstall = true, install = InstallPhase.Installing(0.9f)))
            .isEqualTo(UpdateStage.Installing(0.9f))
    }

    @Test
    fun `an install in progress stays locked even if the permission check reads false`() {
        assertThat(updateStage(UpdateDownload.Ready, canInstall = false, install = InstallPhase.Installing(null)))
            .isEqualTo(UpdateStage.Installing(null))
    }

    @Test
    fun `a failed download keeps its reason`() {
        assertThat(updateStage(UpdateDownload.Failed(UpdateFailure.CHECKSUM), canInstall = true, install = InstallPhase.Idle))
            .isEqualTo(UpdateStage.Failed(UpdateFailure.CHECKSUM))
    }
}
