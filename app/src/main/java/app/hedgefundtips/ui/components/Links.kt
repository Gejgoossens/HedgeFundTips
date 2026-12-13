package app.hedgefundtips.ui.components

import android.content.ActivityNotFoundException
import androidx.compose.ui.platform.UriHandler
import java.net.URI
import java.net.URISyntaxException

/** True for an absolute http(s) link; anything else (other schemes, junk) is never opened. */
fun isWebLink(link: String): Boolean {
    val scheme = try {
        URI(link.trim()).scheme
    } catch (ignored: URISyntaxException) {
        null
    }
    return scheme.equals("https", ignoreCase = true) || scheme.equals("http", ignoreCase = true)
}

/** Opens a web link from outside data (episode page, Yahoo news); a bad link or no browser does nothing. */
fun UriHandler.openWebLink(link: String) {
    if (!isWebLink(link)) return
    try {
        openUri(link.trim())
    } catch (ignored: IllegalArgumentException) {
        // No app can open it: nothing to do.
    } catch (ignored: ActivityNotFoundException) {
        // Same, on Compose versions that pass the platform exception through.
    }
}
