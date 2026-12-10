package app.kurdshare.ui.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.Saver

/**
 * Minimal back stack. The app has only a few screens, so this is lighter than a
 * navigation library. The stack always holds at least [Destination.HOME].
 */
@Stable
class Navigator(initial: List<Destination> = listOf(Destination.HOME)) {
    private val stack = mutableStateListOf<Destination>().apply {
        addAll(initial.ifEmpty { listOf(Destination.HOME) })
    }

    /** The screen currently shown. */
    val current: Destination get() = stack.last()

    /** True when there is a previous screen to return to. */
    val canGoBack: Boolean get() = stack.size > 1

    /** Opens [destination] on top of the current screen (ignored if it is already on top). */
    fun navigate(destination: Destination) {
        if (destination != current) stack.add(destination)
    }

    /** Returns to the previous screen. Returns false when already at the root. */
    fun back(): Boolean {
        if (!canGoBack) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    companion object {
        /** Saves the stack as a list of names; unknown names (from an older version) are dropped. */
        val Saver: Saver<Navigator, List<String>> = Saver(
            save = { navigator -> navigator.stack.map { it.name } },
            restore = { names ->
                Navigator(names.mapNotNull { name -> Destination.entries.firstOrNull { it.name == name } })
            },
        )
    }
}
