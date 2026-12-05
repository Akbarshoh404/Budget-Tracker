package uz.angrykitten.pulchi.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uz.angrykitten.pulchi.data.repository.CategoryTagRepository
import uz.angrykitten.pulchi.data.repository.CategoryUsage
import uz.angrykitten.pulchi.domain.model.Category
import javax.inject.Inject

/** Edit + safe delete for categories (any category, built-in ones included). */
@HiltViewModel
class CategoryManagerViewModel @Inject constructor(
    private val repository: CategoryTagRepository
) : ViewModel() {

    private val _usage = MutableStateFlow<CategoryUsage?>(null)
    val usage: StateFlow<CategoryUsage?> = _usage.asStateFlow()

    private val _defaultTargetId = MutableStateFlow<Long?>(null)
    /** Existing same-type "Other" category for the one being deleted (null = one will be created). */
    val defaultTargetId: StateFlow<Long?> = _defaultTargetId.asStateFlow()

    fun loadUsage(category: Category) = viewModelScope.launch {
        _usage.value = null
        _defaultTargetId.value = repository.findOtherCategory(category.type, category.id)?.id
        _usage.value = repository.getCategoryUsage(category.id)
    }

    fun addCategory(category: Category) = viewModelScope.launch {
        repository.insertCategory(category)
    }

    fun updateCategory(category: Category) = viewModelScope.launch {
        repository.updateCategory(category)
    }

    /** [targetId] null = move to the same-type "Other" category, creating it if needed. */
    fun deleteCategory(category: Category, targetId: Long?) = viewModelScope.launch {
        repository.deleteCategoryReassigning(category, targetId)
    }
}
