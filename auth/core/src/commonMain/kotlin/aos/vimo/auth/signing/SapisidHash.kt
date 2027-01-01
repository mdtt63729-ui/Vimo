package aos.vimo.auth.signing

import aos.vimo.auth.cookies.CookieJar

/**
 * The web client's `Authorization` value: `SAPISIDHASH <ts>_<sha1("<ts> <SAPISID> <origin>")>`, with `ts` in epoch
 * seconds. Null when the jar holds no SAPISID variant, which means the jar cannot sign anything.
 */
fun sapisidHash(
    cookies: CookieJar,
    origin: String,
    epochSeconds: Long,
): String? {
    val sapisid = cookies.sapisid() ?: return null
    return "SAPISIDHASH ${epochSeconds}_${sha1Hex("$epochSeconds $sapisid $origin")}"
}
