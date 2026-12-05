package uz.angrykitten.pulchi.ui.screens.split

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.repository.LoanRepository
import uz.angrykitten.pulchi.domain.model.Transaction
import javax.inject.Inject

/** People for the friend picker + the save / undo calls of "Split with friends". */
@HiltViewModel
class SplitWithFriendsViewModel @Inject constructor(
    loanRepository: LoanRepository,
    private val splitter: FriendSplitter
) : ViewModel() {

    /** Names from the loans book, A→Z. */
    val contactNames: StateFlow<List<String>> = loanRepository.observeContacts()
        .map { list -> list.map { it.name }.sortedBy { it.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveNew(
        tx: Transaction,
        tagIds: List<Long>,
        split: FriendSplitResult,
        currency: String,
        label: String,
        loanNote: String,
        onDone: (FriendSplitOutcome?) -> Unit
    ) {
        viewModelScope.launch { onDone(runCatching { splitter.saveNew(tx, tagIds, split, currency, label, loanNote) }.getOrNull()) }
    }

    fun splitExisting(
        transactionId: Long,
        split: FriendSplitResult,
        currency: String,
        label: String,
        loanNote: String,
        onDone: (FriendSplitOutcome?) -> Unit
    ) {
        viewModelScope.launch { onDone(runCatching { splitter.splitExisting(transactionId, split, currency, label, loanNote) }.getOrNull()) }
    }

    fun undo(outcome: FriendSplitOutcome, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            splitter.undo(outcome)
            onDone()
        }
    }
}
