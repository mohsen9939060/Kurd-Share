package app.kurdshare.ui.components

/** The four states every data-driven screen must handle. */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Error(val cause: Throwable? = null) : UiState<Nothing>
    data class Content<T>(val data: T) : UiState<T>
}
