package uz.angrykitten.pulchi.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import uz.angrykitten.pulchi.data.datastore.UserPreferences
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    prefs: UserPreferences
) : ViewModel() {
    val hasCompletedOnboarding = prefs.hasCompletedOnboarding.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        false
    )
    val accentColorHex = prefs.accentColorHex.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        "#00E5A0"
    )
}
