package aos.vimo.browser

import android.content.Context
import android.net.Uri
import org.mlm.adblock.AdblockEngine as BraveAdblockEngine
import org.mlm.adblock.CosmeticResources
import org.mlm.adblock.RequestTypeMapper

/**
 * Ad blocking for the in-app browser, powered by Brave's own engine (adblock-rust through the
 * `io.github.mlm-games:adblock` JNI wrapper) over the lists Brave ships: EasyList, EasyPrivacy
 * and their allowlists, plus Brave's scriptlet/redirect resources.
 *
 * The engine is created once, on a background thread, and shared; the Rust side is mutex-guarded
 * so WebView's request interception can call it from any thread.
 */
class AdBlockEngine private constructor(
    private val engine: BraveAdblockEngine,
) {
    /** True when [url] must not be fetched while [pageUrl] is the page being viewed. */
    fun shouldBlock(
        url: String,
        pageUrl: String,
        accept: String?,
    ): Boolean {
        val type = RequestTypeMapper.from(Uri.parse(url), accept)
        return engine.checkNetworkRequest(url, pageUrl, type).matched
    }

    /** CSS selectors to hide and the scriptlet JS to inject for [pageUrl]. */
    fun cosmetic(pageUrl: String): CosmeticResources? = engine.cosmeticResources(pageUrl)

    companion object {
        private const val ASSET_DIR = "adblock"
        private const val RESOURCES = "resources.json"

        @Volatile
        private var instance: AdBlockEngine? = null

        fun get(context: Context): AdBlockEngine =
            instance ?: synchronized(this) {
                instance ?: create(context.applicationContext).also { instance = it }
            }

        private fun create(context: Context): AdBlockEngine {
            val engine = BraveAdblockEngine.create()
            val lists = StringBuilder()
            val names = context.assets.list(ASSET_DIR)?.filter { it.endsWith(".txt") }.orEmpty()
            for (name in names) {
                context.assets.open("$ASSET_DIR/$name").bufferedReader().use { reader ->
                    lists.append(reader.readText()).append('\n')
                }
            }
            engine.loadFilterList(lists.toString())
            runCatching {
                val resources =
                    context.assets.open("$ASSET_DIR/$RESOURCES").bufferedReader().use { it.readText() }
                engine.loadResources(resources)
            }
            return AdBlockEngine(engine)
        }
    }
}
