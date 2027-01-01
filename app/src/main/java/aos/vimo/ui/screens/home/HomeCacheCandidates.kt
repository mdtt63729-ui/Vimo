package aos.vimo.ui.screens.home

import aos.vimo.data.local.CachedHomeVideo
import aos.vimo.data.model.Video

internal fun cacheCandidates(
    source: FeedSource,
    videos: List<Video>,
    excludedIds: Set<String> = emptySet(),
): List<CachedHomeVideo> =
    videos
        .asSequence()
        .filterNot { it.id in excludedIds }
        .distinctBy { it.id }
        .map { CachedHomeVideo(it, source.name) }
        .toList()

internal fun cacheRelatedCandidates(
    videos: List<Video>,
    metadata: Map<String, GraphCandidate>,
    excludedIds: Set<String> = emptySet(),
): List<CachedHomeVideo> =
    videos
        .asSequence()
        .filterNot { it.id in excludedIds }
        .distinctBy { it.id }
        .map { video ->
            CachedHomeVideo(
                video = video,
                source = FeedSource.RELATED.name,
                relatedSeedId = metadata[video.id]?.seedId,
            )
        }.toList()
