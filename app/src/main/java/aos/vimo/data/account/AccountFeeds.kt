package aos.vimo.data.account

import androidx.annotation.StringRes
import aos.vimo.innertube.pages.HomePage
import aos.vimo.innertube.pages.WebGridPage
import aos.vimo.innertube.pages.reel.ReelSequencePage
import kotlinx.coroutines.flow.Flow

/** Where Home or Music home takes its content from: Vimo's own, or the signed-in account's. */
enum class HomeSource {
    VIMO,
    ACCOUNT,
}

/**
 * The signed-in account's own Home and Music home, offered by a build with sign-in. Every other build binds none, so
 * the source choice never shows and both homes stay Vimo's.
 */
interface AccountFeeds {
    @get:StringRes val homeLabel: Int

    @get:StringRes val musicHomeLabel: Int

    /**
     * The account the feeds belong to, null while nobody is signed in. It first emits once the stored sign-in has been
     * read, so a change after that is a real one.
     */
    val accountKey: Flow<String?>

    /** The account now, after the stored sign-in has been read. */
    suspend fun currentAccountKey(): String?

    suspend fun homePage(continuation: String?): Result<WebGridPage>

    /** One page of the account's own Shorts feed, the first for a null [sequenceParams]. */
    suspend fun shortsPage(sequenceParams: String?): Result<ReelSequencePage>

    /** The first page with [params] as a chip's filter, or with [continuation] the next one. */
    suspend fun musicHome(
        continuation: String?,
        params: String? = null,
    ): Result<HomePage>

    /** A YouTube Music page a home shelf links to as its "More", read as the account. */
    suspend fun musicBrowse(
        browseId: String,
        params: String?,
    ): Result<HomePage> = Result.failure(UnsupportedOperationException())

    /** The account's music home as Vimo last showed it here, null when none was kept for this account. */
    suspend fun savedMusicHome(): String? = null

    /** Keeps [snapshot] as the account's music home, in place of any other account's; signing out forgets it. */
    suspend fun saveMusicHome(snapshot: String) = Unit
}

/** Why an account feed could not be shown, as the message the fallback to Vimo's own feed carries. */
class AccountFeedUnavailable(
    @param:StringRes val messageRes: Int,
) : Exception()
