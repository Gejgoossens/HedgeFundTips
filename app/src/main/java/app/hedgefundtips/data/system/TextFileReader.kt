package app.hedgefundtips.data.system

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads a small text file the owner picked in the system file picker. Behind an interface for tests. */
interface TextFileReader {
    /** The file's text, or null when it can't be read or is too big to be a positions file. */
    suspend fun read(uri: String): String?
}

class ContentResolverTextFileReader @Inject constructor(
    @ApplicationContext private val context: Context,
) : TextFileReader {
    override suspend fun read(uri: String): String? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(Uri.parse(uri))?.use { stream ->
                val bytes = stream.readNBytes(MAX_BYTES + 1)
                if (bytes.size > MAX_BYTES) null else bytes.toString(Charsets.UTF_8)
            }
        } catch (ignored: IOException) {
            null
        } catch (ignored: SecurityException) {
            null
        }
    }

    private companion object {
        /** A positions file is a few kB; anything over 1 MB is the wrong file. */
        const val MAX_BYTES = 1_000_000
    }
}
