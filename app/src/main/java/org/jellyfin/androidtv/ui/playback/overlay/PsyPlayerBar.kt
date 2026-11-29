@file:JvmName("PsyPlayerBarKt")

package org.jellyfin.androidtv.ui.playback.overlay

import android.view.View
import org.jellyfin.androidtv.psy.player.actionLabel

/** Name of the focused button for the label above the player bar; empty outside the bar. */
fun actionLabelFor(row: View?, focus: View?): String {
	if (row == null || focus == null) return ""
	var parent: View? = focus
	while (parent != null && parent !== row) parent = parent.parent as? View
	return actionLabel(focus.contentDescription, insideBar = parent === row)
}
