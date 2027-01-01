package aos.vimo.data.backup

/** A song an import listed that Vimo couldn't find, for the viewer to look for by hand. */
data class ImportMiss(
    val title: String,
    val artist: String,
    val playlist: String,
)

/** What the last playlist import left behind; it stays until the next one starts. */
data class ImportReport(
    val misses: List<ImportMiss>,
)
