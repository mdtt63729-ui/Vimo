package aos.vimo.innertube.pages

import aos.vimo.innertube.models.ArtistItem
import aos.vimo.innertube.models.MusicCarouselShelfRenderer
import aos.vimo.innertube.models.PlaylistItem
import aos.vimo.innertube.models.SongItem
import aos.vimo.innertube.pages.InnerTubeJson.ARTIST
import aos.vimo.innertube.pages.InnerTubeJson.ATV
import aos.vimo.innertube.pages.InnerTubeJson.PLAYLIST
import aos.vimo.innertube.pages.InnerTubeJson.PODCAST
import aos.vimo.innertube.pages.InnerTubeJson.browseEndpoint
import aos.vimo.innertube.pages.InnerTubeJson.carousel
import aos.vimo.innertube.pages.InnerTubeJson.multiRowEpisode
import aos.vimo.innertube.pages.InnerTubeJson.run
import aos.vimo.innertube.pages.InnerTubeJson.songRow
import aos.vimo.innertube.pages.InnerTubeJson.twoRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePageSectionTest {
    private val michael = run("Michael Jackson", browseEndpoint("UCmichael", ARTIST))

    private fun shelf(
        title: String,
        items: List<String>,
    ): MusicCarouselShelfRenderer =
        InnerTubeJson
            .browse(listOf(carousel(title, items)))
            .contents
            ?.sectionListRenderer
            ?.contents
            ?.single()
            ?.musicCarouselShelfRenderer!!

    private val quickPicks = shelf("Quick picks", listOf(songRow("s1", "Beat It", ATV, listOf(michael))))

    private val episodes =
        shelf(
            "Latest episodes",
            listOf(multiRowEpisode("e1", "Episode one", "Daily Talk"), multiRowEpisode("e2", "Episode two", "Weekly Talk")),
        )

    private val shows =
        shelf(
            "Popular shows",
            listOf(
                twoRow("MPSPPLdaily", PODCAST, "Daily Talk", listOf(run("Host", browseEndpoint("UChost", ARTIST))), playlistId = "PLdaily"),
                twoRow("MPSPPLweekly", PODCAST, "Weekly Talk", listOf(run("Podcast"))),
            ),
        )

    @Test
    fun `a chip's song rows are kept`() {
        val section = HomePage.Section.fromMusicCarouselShelfRenderer(quickPicks, chipPage = true)

        val song = section?.items?.single() as SongItem
        assertEquals("Quick picks", section.title)
        assertEquals("s1", song.id)
        assertEquals("Beat It", song.title)
        assertEquals(listOf("Michael Jackson"), song.artists.map { it.name })
    }

    @Test
    fun `the account's own home keeps song rows and the playlists and artists that come without a shuffle`() {
        val mixed =
            shelf(
                "Your mixes",
                listOf(
                    songRow("s1", "Beat It", ATV, listOf(michael)),
                    twoRow("VLPLmix", PLAYLIST, "My Mix", listOf(run("Playlist"))),
                    twoRow("UCmichael", ARTIST, "Michael Jackson", listOf(run("Artist"))),
                ),
            )

        val items =
            HomePage.Section
                .fromMusicCarouselShelfRenderer(mixed, complete = true)
                ?.items
                .orEmpty()

        assertEquals(listOf("s1", "PLmix", "UCmichael"), items.map { it.id })
        assertTrue(items[2] is ArtistItem)
        assertNull(HomePage.Section.fromMusicCarouselShelfRenderer(mixed))
    }

    @Test
    fun `the normal home leaves song rows out`() {
        assertNull(HomePage.Section.fromMusicCarouselShelfRenderer(quickPicks))
    }

    @Test
    fun `a chip's podcast episodes play like video songs under their show`() {
        val section = HomePage.Section.fromMusicCarouselShelfRenderer(episodes, chipPage = true)

        val songs = section?.items?.map { it as SongItem }.orEmpty()
        assertEquals(listOf("e1", "e2"), songs.map { it.id })
        assertEquals(listOf("Episode one", "Episode two"), songs.map { it.title })
        assertEquals(listOf("Daily Talk"), songs.first().artists.map { it.name })
        assertNull(
            songs
                .first()
                .artists
                .single()
                .id,
        )
        assertEquals("MUSIC_VIDEO_TYPE_PODCAST_EPISODE", songs.first().musicVideoType)
        assertTrue(songs.all { it.isPodcastEpisode && it.isVideoTrack && !it.isVideoSong })
        assertEquals(listOf("PLDaily Talk", "PLWeekly Talk"), songs.map { it.podcastId })
        assertEquals("https://t/e1", songs.first().thumbnail)
    }

    @Test
    fun `a chip's podcast shows open as playlists`() {
        val section = HomePage.Section.fromMusicCarouselShelfRenderer(shows, chipPage = true)

        val playlists = section?.items?.map { it as PlaylistItem }.orEmpty()
        assertEquals(listOf("PLdaily", "PLweekly"), playlists.map { it.id })
        assertEquals("Host", playlists.first().author?.name)
        assertEquals("PLdaily", playlists.first().playEndpoint?.playlistId)
        assertNull(playlists.last().author)
    }

    @Test
    fun `the normal home leaves podcasts out`() {
        assertNull(HomePage.Section.fromMusicCarouselShelfRenderer(episodes))
        assertNull(HomePage.Section.fromMusicCarouselShelfRenderer(shows))
    }
}
