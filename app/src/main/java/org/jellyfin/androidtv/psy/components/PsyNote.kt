package org.jellyfin.androidtv.psy.components

import android.content.Context
import android.widget.Toast

/** A short message over the current page, for a button that could not do what it says. */
fun showNote(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

fun noAnswer(): String = tr("Der Server antwortet nicht", "The server is not responding")
