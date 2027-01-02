package org.jellyfin.androidtv.psy.player

import androidx.activity.ComponentDialog

/** The one dialog open over the player. */
object PsyPlayerDialog {
	private var open: ComponentDialog? = null

	/** Closes an open dialog: the player ended or moved to another item, its content no longer applies. */
	@JvmStatic
	fun dismissOpen() {
		open?.takeIf { it.isShowing }?.dismiss()
		open = null
	}

	/** Shows [dialog] in place of the one that is open; [onDismiss] runs when it closes. */
	fun show(dialog: ComponentDialog, onDismiss: () -> Unit = {}) {
		dialog.setOnDismissListener {
			if (open === dialog) open = null
			onDismiss()
		}
		dismissOpen()
		open = dialog
		dialog.show()
	}
}
