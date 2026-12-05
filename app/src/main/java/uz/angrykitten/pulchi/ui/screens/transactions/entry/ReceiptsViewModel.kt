package uz.angrykitten.pulchi.ui.screens.transactions.entry

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.attachments.ReceiptImageCodec
import uz.angrykitten.pulchi.data.attachments.ReceiptStore
import uz.angrykitten.pulchi.data.repository.TransactionRepository
import java.io.File
import java.util.UUID
import javax.inject.Inject

/** Where receipt photos go: a saved transaction, or a pending session for one being entered. */
sealed interface ReceiptTarget {
    data class Saved(val transactionId: Long) : ReceiptTarget
    data class Pending(val session: String) : ReceiptTarget
}

/**
 * Receipt photos of one transaction (detail screen) or of the one being entered (add sheet).
 * All file work runs one-at-a-time on IO, in call order, so a commit always lands before the
 * sheet's dispose-time discard.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReceiptsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: ReceiptStore,
    private val transactions: TransactionRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val io = Dispatchers.IO.limitedParallelism(1)
    @Volatile private var target: ReceiptTarget? = null
    /**
     * The file the camera app is writing into. Mirrored in [savedState]: opening the camera often
     * gets Pulchi killed in the background, and the photo must not be lost when it comes back.
     */
    @Volatile private var captureFile: File? = savedState.get<String>(KEY_CAPTURE)?.let(::File)
        set(value) { field = value; savedState[KEY_CAPTURE] = value?.absolutePath }
    /** A successful capture that came back before the (recreated) sheet re-bound its target. */
    @Volatile private var orphanCapture: File? = null

    private val _photos = MutableStateFlow<List<File>>(emptyList())
    val photos: StateFlow<List<File>> = _photos.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    init {
        viewModelScope.launch(io) { runCatching { transactions.maintainReceipts() } }
    }

    fun bind(next: ReceiptTarget) {
        if (next == target) return
        target = next
        orphanCapture?.let { file ->
            orphanCapture = null
            storeCapture(next, file)
            return
        }
        reload()
    }

    /** Compresses and stores picked images (photo picker: no storage permission). */
    fun addFromUris(uris: List<Uri>) {
        val t = target ?: return
        if (uris.isEmpty()) return
        _busy.value = true
        viewModelScope.launch(io) {
            uris.forEach { uri -> save(t) { out -> ReceiptImageCodec.compress({ context.contentResolver.openInputStream(uri) }, out) } }
            _busy.value = false
            reloadNow(t)
        }
    }

    /** A content:// Uri (FileProvider) for the camera app to write into; see [onCaptured]. */
    fun newCaptureUri(): Uri {
        val dir = File(context.cacheDir, CAPTURE_DIR).apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        captureFile = file
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun onCaptured(success: Boolean) {
        val file = captureFile ?: return
        captureFile = null
        val t = target
        if (!success) {
            viewModelScope.launch(io) { file.delete() }
            return
        }
        // After process death the result can arrive before the sheet binds again: keep it.
        if (t == null) { orphanCapture = file; return }
        storeCapture(t, file)
    }

    private fun storeCapture(t: ReceiptTarget, file: File) {
        _busy.value = true
        viewModelScope.launch(io) {
            save(t) { out -> ReceiptImageCodec.compress({ file.takeIf { it.exists() }?.inputStream() }, out) }
            file.delete()
            _busy.value = false
            reloadNow(t)
        }
    }

    fun delete(file: File) {
        val t = target ?: return
        viewModelScope.launch(io) {
            store.delete(file)
            reloadNow(t)
        }
    }

    /** Add sheet saved: the pending photos now belong to [transactionId]. */
    fun commitPending(session: String, transactionId: Long) {
        viewModelScope.launch(io) {
            store.commitPending(session, transactionId)
            if (target == ReceiptTarget.Pending(session)) _photos.value = emptyList()
        }
    }

    /** Add sheet closed without saving (no-op after [commitPending]). */
    fun discardPending(session: String) {
        viewModelScope.launch(io) { store.discardPending(session) }
    }

    fun reload() {
        val t = target ?: return
        viewModelScope.launch(io) { reloadNow(t) }
    }

    private fun reloadNow(t: ReceiptTarget) {
        if (t != target) return
        _photos.value = when (t) {
            is ReceiptTarget.Saved -> store.list(t.transactionId)
            is ReceiptTarget.Pending -> store.listPending(t.session)
        }
    }

    private fun save(t: ReceiptTarget, write: (File) -> Boolean) {
        val dir = when (t) {
            is ReceiptTarget.Saved -> store.dirFor(t.transactionId)
            is ReceiptTarget.Pending -> store.pendingDir(t.session)
        }
        val out = store.newFileIn(dir)
        val ok = runCatching { write(out) }.getOrDefault(false)
        if (!ok) out.delete()
        store.refreshIndex()
    }

    private companion object {
        const val CAPTURE_DIR = "receipt_capture"
        const val KEY_CAPTURE = "receipt_capture_path"
    }
}
