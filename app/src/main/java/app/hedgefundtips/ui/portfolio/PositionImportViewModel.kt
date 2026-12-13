package app.hedgefundtips.ui.portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hedgefundtips.data.portfolio.PositionRepository
import app.hedgefundtips.data.system.TextFileReader
import app.hedgefundtips.domain.portfolio.PositionsCsv
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The outcome of the last import, shown under the Portfolio header until the next one. Nothing leaves the phone. */
sealed interface ImportOutcome {
    data class Imported(val count: Int, val skippedLines: List<Int>) : ImportOutcome

    /** The file could not be read, or is not a positions file (missing columns). */
    data object Unreadable : ImportOutcome
}

/** Portfolio → Import file: reads the picked file, merges its positions (same ticker and exchange overwrite). */
@HiltViewModel
class PositionImportViewModel @Inject constructor(
    private val reader: TextFileReader,
    private val positions: PositionRepository,
) : ViewModel() {
    private val outcome = MutableStateFlow<ImportOutcome?>(null)
    val state: StateFlow<ImportOutcome?> = outcome.asStateFlow()

    fun import(uri: String) {
        viewModelScope.launch {
            val parsed = reader.read(uri)?.let(PositionsCsv::parse)
            outcome.value = if (parsed == null || !parsed.headerOk) {
                ImportOutcome.Unreadable
            } else {
                // One position per ticker: a later row wins. A held ticker keeps its exchange (so it is overwritten,
                // not doubled) and its name and type when the file leaves them out.
                val held = positions.observePositions().first().associateBy { it.ticker }
                val incoming = parsed.rows.associateBy { it.position.ticker }.values.map { row ->
                    val old = held[row.position.ticker] ?: return@map row.position
                    row.position.copy(
                        exchange = old.exchange,
                        name = if (row.nameGiven) row.position.name else old.name,
                        type = if (row.typeGiven) row.position.type else old.type,
                    )
                }
                positions.merge(incoming)
                ImportOutcome.Imported(incoming.size, parsed.skippedLines)
            }
        }
    }
}
