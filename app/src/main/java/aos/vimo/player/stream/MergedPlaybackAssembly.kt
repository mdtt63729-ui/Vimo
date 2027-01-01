package aos.vimo.player.stream

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import aos.vimo.data.local.VideoQuality
import aos.vimo.innertube.models.response.PlayerResponse
import aos.vimo.player.quality.VideoDecoderSupport
import aos.vimo.player.stream.model.AudioStream
import aos.vimo.player.stream.model.VideoStream

object MergedPlaybackAssembly {
    /**
     * Re-picks the streams for [quality] from a result that is already on screen, over the InnerTube
     * formats the screen kept from the load.
     */
    @OptIn(UnstableApi::class)
    fun selectQualityStreams(
        innerTubeVideoFormats: List<PlayerResponse.StreamingData.Format>,
        innerTubeAudioFormats: List<PlayerResponse.StreamingData.Format>,
        quality: VideoQuality,
        preferredAudioLanguage: String,
        preferredCodecKey: String,
    ): Pair<VideoStream?, AudioStream?> {
        val innerTubeVideoStreams = InnerTubeStreamBridge.convertVideoFormats(innerTubeVideoFormats)
        val innerTubeAudioStreams = InnerTubeStreamBridge.convertAudioFormats(innerTubeAudioFormats)
        return ServicePlaybackStreamSelector.selectStreams(
            videoCandidates = innerTubeVideoStreams,
            audioCandidatesAll = innerTubeAudioStreams,
            preferredQuality = quality,
            preferredAudioLanguage = preferredAudioLanguage,
            preferredCodecKey = preferredCodecKey,
            offered = VideoDecoderSupport::offers,
        )
    }
}
