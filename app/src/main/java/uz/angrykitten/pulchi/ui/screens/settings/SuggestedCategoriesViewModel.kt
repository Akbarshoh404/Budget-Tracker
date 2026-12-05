package uz.angrykitten.pulchi.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.local.DefaultData
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.domain.model.Category
import javax.inject.Inject

/** Settings > "Add suggested categories": offers the local defaults an older install is missing. */
@HiltViewModel
class SuggestedCategoriesViewModel @Inject constructor(
    private val categoryTagRepository: CategoryTagRepository
) : ViewModel() {

    val missing: StateFlow<List<Category>> = categoryTagRepository.getAllCategories()
        .map { DefaultData.missingSuggested(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Inserts every still-missing suggestion; [onAdded] gets how many were added. */
    fun addMissing(onAdded: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val toAdd = DefaultData.missingSuggested(categoryTagRepository.getAllCategories().first())
            toAdd.forEach { categoryTagRepository.insertCategory(it) }
            onAdded(toAdd.size)
        }
    }
}
