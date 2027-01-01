package org.jellyfin.androidtv.ui.settings.compat

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import org.jellyfin.androidtv.preference.store.DisplayPreferencesStore
import org.jellyfin.androidtv.psy.components.tr
import org.jellyfin.preference.Preference
import org.jellyfin.preference.store.AsyncPreferenceStore
import org.jellyfin.preference.store.PreferenceStore

private fun notSavedText() = tr(
	"Nicht gespeichert, der Server antwortet nicht.",
	"Not saved, the server does not answer.",
)

/** Saves the changed values; when the server does not take them, the stored ones apply again. */
internal suspend fun saveOrDiscard(store: AsyncPreferenceStore<*, *>): Boolean {
	val saved = store.commit()
	if (!saved && store is DisplayPreferencesStore) store.discardChanges()
	return saved
}

/**
 * Utility to wrap the [PreferenceStore] getter/setter as [MutableState] to recompose whne the value is changed. Uses a **local** state for
 * the preference, updates to the preference not done via this function won't trigger recomposition or update its value.
 */
@Composable
fun <ME, MV, T : Any> rememberPreference(store: PreferenceStore<ME, MV>, preference: Preference<T>): MutableState<T> {
	val context = LocalContext.current
	val mutableState = remember { mutableStateOf(store[preference]) }
	LaunchedEffect(mutableState.value) {
		if (store[preference] != mutableState.value) {
			store[preference] = mutableState.value
			if (store is AsyncPreferenceStore && !saveOrDiscard(store)) {
				mutableState.value = store[preference]
				Toast.makeText(context, notSavedText(), Toast.LENGTH_LONG).show()
			}
		}
	}
	return mutableState
}

@Composable
@JvmName("rememberEnumPreference")
fun <ME, MV, T : Enum<T>> rememberPreference(
	store: PreferenceStore<ME, MV>,
	preference: Preference<T>
): MutableState<T> {
	val context = LocalContext.current
	val mutableState = remember { mutableStateOf(store[preference]) }
	LaunchedEffect(mutableState.value) {
		if (store[preference] != mutableState.value) {
			store[preference] = mutableState.value
			if (store is AsyncPreferenceStore && !saveOrDiscard(store)) {
				mutableState.value = store[preference]
				Toast.makeText(context, notSavedText(), Toast.LENGTH_LONG).show()
			}
		}
	}
	return mutableState
}
