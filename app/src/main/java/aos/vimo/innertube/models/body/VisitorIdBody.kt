package aos.vimo.innertube.models.body

import aos.vimo.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class VisitorIdBody(
    val context: Context,
)
