package aos.vimo.ui.components.donation

import androidx.annotation.StringRes
import aos.vimo.R

internal const val OPEN_COLLECTIVE_URL = "https://github.com/mdtt63729-ui/Vimo"
internal const val PATREON_URL = "https://github.com/mdtt63729-ui/Vimo/issues"

internal class CryptoWallet(
    @StringRes val name: Int,
    val ticker: String,
    val address: String,
)

/** No wallet addresses are shipped: the page links to the repository instead. */
internal val DonationWallets: List<CryptoWallet> = emptyList()
