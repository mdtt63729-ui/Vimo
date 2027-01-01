package aos.vimo.data.model

import com.google.common.truth.Truth.assertWithMessage
import aos.vimo.data.comments.SavedCommentTarget
import aos.vimo.data.comments.SavedCommentTargetKind
import aos.vimo.data.local.LikedVideoInfo
import aos.vimo.data.local.VideoHistoryEntry
import aos.vimo.data.music.model.MusicTrack
import aos.vimo.data.music.model.toVideo
import aos.vimo.data.notes.Note
import aos.vimo.data.notes.NoteKind
import aos.vimo.ui.linkedVideo
import aos.vimo.ui.screens.home.toResumeVideo
import aos.vimo.ui.screens.notes.toVideo
import aos.vimo.ui.screens.player.state.blankVideo
import aos.vimo.ui.screens.savedcomments.toVideo
import org.junit.Test

/** What nothing knows the upload date of says so, or saving it stores the moment it was saved, watched or liked. */
class UndatedVideosTest {
    private val watched = VideoHistoryEntry("a", 1L, 2L, timestamp = 1_700_000_000_000L, title = "A", thumbnailUrl = "")

    @Test
    fun `a video without a known upload date carries none`() {
        val videos =
            mapOf(
                "history" to watched.toVideo(),
                "continue watching" to watched.toResumeVideo(),
                "liked" to LikedVideoInfo("a", "A", "", "Channel", likedAt = 1_700_000_000_000L).toVideo(),
                "link" to linkedVideo("a"),
                "player" to blankVideo("a", cached = null),
                "song" to MusicTrack("a", "A", "Artist", "", 10).toVideo(),
                "note" to Note("a", NoteKind.Video, "text", updatedAt = 1_700_000_000_000L).toVideo(),
                "saved comment" to SavedCommentTarget("a", SavedCommentTargetKind.Video).toVideo(),
            )

        videos.forEach { (source, video) -> assertWithMessage(source).that(video.timestamp).isEqualTo(0L) }
    }
}
