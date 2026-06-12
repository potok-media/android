package potok.media.andoid.network

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(private val apiClient: ApiClient) : ViewModel() {
    private val _state = MutableStateFlow<HomeState>(HomeState.Loading)
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<SearchState>(SearchState.Idle)
    val searchResults: StateFlow<SearchState> = _searchResults.asStateFlow()

    init {
        loadHome()
    }

    fun loadHome() {
        if (apiClient.baseUrl.isBlank()) {
            _state.value = HomeState.Error("Шлюз BFF не настроен")
            return
        }
        viewModelScope.launch {
            _state.value = HomeState.Loading
            try {
                val response = apiClient.getHome()
                _state.value = HomeState.Success(response)
            } catch (e: Exception) {
                _state.value = HomeState.Error(e.message ?: "Неизвестная ошибка")
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            _searchResults.value = SearchState.Idle
        } else {
            performSearch(query)
        }
    }

    private fun performSearch(query: String) {
        viewModelScope.launch {
            _searchResults.value = SearchState.Loading
            try {
                val results = apiClient.search(query)
                _searchResults.value = SearchState.Success(results)
            } catch (e: Exception) {
                _searchResults.value = SearchState.Error(e.message ?: "Ошибка поиска")
            }
        }
    }
}

sealed class HomeState {
    object Loading : HomeState()
    data class Success(val response: HomeResponse) : HomeState()
    data class Error(val message: String) : HomeState()
}

sealed class SearchState {
    object Idle : SearchState()
    object Loading : SearchState()
    data class Success(val results: List<MediaCard>) : SearchState()
    data class Error(val message: String) : SearchState()
}
