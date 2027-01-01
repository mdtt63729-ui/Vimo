package aos.vimo.auth.playback

import android.os.SystemClock
import android.util.Log
import aos.vimo.auth.account.AccountSettings
import aos.vimo.auth.account.PremiumPlan
import aos.vimo.auth.account.SignedResult
import aos.vimo.auth.account.YouTubeAccounts
import aos.vimo.auth.account.accountDigest
import aos.vimo.auth.account.accountKey
import aos.vimo.auth.signing.CallPurpose
import aos.vimo.data.account.AccountAnswer
import aos.vimo.data.account.AccountAudio
import aos.vimo.innertube.YouTube
import aos.vimo.innertube.models.YouTubeClient
import aos.vimo.innertube.models.response.PlayerResponse
import aos.vimo.player.stream.AccountStreamLane
import aos.vimo.player.stream.InnerTubeVideoStreamExtractor.VideoExtractionResult
import aos.vimo.player.stream.Solver
import aos.vimo.player.stream.StreamUrlSolver
import aos.vimo.player.stream.TizenDecodePlan
import aos.vimo.utils.cipher.CipherDeobfuscator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A song's 256 kbps streams for an account with Premium, from YouTube Music's web player asked as that account. The urls
 * are solved on this device only: nothing from a signed answer goes to the remote decoder.
 */
@Singleton
class PremiumAudio
    @Inject
    constructor(
        private val accounts: YouTubeAccounts,
        private val plan: PremiumPlan,
        private val settings: AccountSettings,
        private val depthCheck: StreamDepthCheck,
    ) : AccountAudio {
        override fun isReady(): Boolean = plan.isPremium()

        override fun session(): Any? = accounts.current?.accountKey

        override val wantsFreshSongs: Flow<Boolean> get() = plan.wantsFreshSongs

        override suspend fun onSongsRefreshed() = settings.setSongsRefreshed()

        /**
         * Whether the host wants a token goes with the account, not the song, so one check stands for the next songs too. It
         * is kept across restarts, as a first song is waited for and the check can take longer than today's streams.
         */
        private suspend fun hasPassed(account: String): Boolean =
            StreamCheck.decode(settings.streamCheck.first())?.standsFor(account, System.currentTimeMillis()) == true

        override suspend fun streams(
            videoId: String,
            doubted: Boolean,
        ): AccountAnswer {
            val startedAt = SystemClock.elapsedRealtime()
            val timestamp = CipherDeobfuscator.ensureSignatureTimestamp() ?: return AccountAnswer.Failed(refused = false)
            val client = YouTube.currentWebClient(YouTubeClient.WEB_REMIX)
            val body =
                when (
                    val answer =
                        accounts.call(
                            "player",
                            fields(videoId, timestamp),
                            CallPurpose.PREMIUM_AUDIO,
                            client,
                            YouTubeAccounts.MUSIC_HOST,
                        )
                ) {
                    is SignedResult.Ok -> answer.body
                    is SignedResult.Failed -> return AccountAnswer.Failed(refused = false)
                    is SignedResult.Expired, SignedResult.NotSigned -> return AccountAnswer.NothingBetter
                }
            val response = parsePlayer(body) ?: return AccountAnswer.Failed(refused = false)
            if (response.playabilityStatus.status != "OK") return AccountAnswer.NothingBetter
            val offered = response.streamingData?.adaptiveFormats.orEmpty()
            val hasBetter = offered.any { it.itag in AccountStreamLane.ACCOUNT_ITAGS }
            plan.onAnswer(hasBetter)
            if (!hasBetter) return AccountAnswer.NothingBetter
            val answeredAt = SystemClock.elapsedRealtime()

            val playable = StreamUrlSolver.playable(videoId, offered, LOCAL_ONLY, "account")
            val best =
                playable.filter { it.itag in AccountStreamLane.ACCOUNT_ITAGS }.maxByOrNull { it.bitrate }
                    ?: return AccountAnswer.Failed(refused = false)
            val solvedAt = SystemClock.elapsedRealtime()
            val account = accounts.current?.accountKey?.let(::accountDigest) ?: return AccountAnswer.NothingBetter
            val passed = !doubted && hasPassed(account)
            val plays = if (passed) true else depthCheck.plays(best, client.userAgent)
            if (plays == true && !passed) settings.setStreamCheck(StreamCheck(account, System.currentTimeMillis()).encode())
            Log.i(
                TAG,
                "$videoId: ${playable.size}/${offered.size} formats, itags ${playable.filter {
                    it.isAudio
                }.map { it.itag }}, past the first " +
                    "minute: $plays; answer ${answeredAt - startedAt} ms, solve ${solvedAt - answeredAt} ms, " +
                    "check ${SystemClock.elapsedRealtime() - solvedAt} ms",
            )
            if (plays != true) return AccountAnswer.Failed(refused = plays == false)
            return AccountAnswer.Streams(
                VideoExtractionResult(
                    videoFormats = playable.filter { !it.isAudio && it.height != null && it.width != null },
                    audioFormats = playable.filter { it.isAudio },
                    playerResponse = response,
                    usedClient = client,
                    sabrInfo = null,
                ),
            )
        }

        internal companion object {
            private const val TAG = "PremiumAudio"
            private val LOCAL_ONLY = TizenDecodePlan(listOf(Solver.LOCAL), remotePlayerId = null)
            private val PlayerJson =
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                }

            fun parsePlayer(body: JsonObject): PlayerResponse? =
                runCatching { PlayerJson.decodeFromJsonElement(PlayerResponse.serializer(), body) }.getOrNull()

            fun fields(
                videoId: String,
                signatureTimestamp: Int,
            ): JsonObject =
                buildJsonObject {
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    putJsonObject("playbackContext") {
                        putJsonObject("contentPlaybackContext") { put("signatureTimestamp", signatureTimestamp) }
                    }
                }
        }
    }
