package org.jellyfin.androidtv.integration

import org.jellyfin.sdk.model.api.BaseItemDto

/** An item at its current state: watching it again makes a new key, and the item may come back to "watch next". */
internal val BaseItemDto.watchNextKey get() = "$id ${userData?.lastPlayedDate}"

/**
 * The items the user does not want to see in "watch next": those hidden before, without the ones watched since,
 * and the ones just [removed] by id.
 */
internal fun Set<String>.keepHidden(removed: Set<String>, items: List<BaseItemDto>): Set<String> {
	val current = items.associate { it.id.toString() to it.watchNextKey }
	return filter { key -> current[key.substringBefore(' ')].let { it == null || it == key } }.toSet() +
		removed.mapNotNull(current::get)
}
