package org.jellyfin.androidtv.ui.playback

import org.jellyfin.sdk.model.api.BaseItemDto
import java.util.UUID

class VideoQueueManager {
	private var _currentVideoQueue: List<BaseItemDto> = emptyList()
	private var _currentMediaPosition = -1
	private var _languageScope: UUID? = null
	private var _lastPlayedAudioLanguageIsoCode: String? = null
	private var _lastPlayedSubtitleLanguageIsoCode: String? = null

	fun setCurrentVideoQueue(items: List<BaseItemDto>?) {
		if (items.isNullOrEmpty()) return clearVideoQueue()

		_currentVideoQueue = items.toMutableList()
		_currentMediaPosition = 0
	}

	fun getCurrentVideoQueue(): List<BaseItemDto> = _currentVideoQueue

	fun setCurrentMediaPosition(currentMediaPosition: Int) {
		if (currentMediaPosition !in 0.._currentVideoQueue.size) return

		_currentMediaPosition = currentMediaPosition
	}

	fun getCurrentMediaPosition() = _currentMediaPosition

	/** What a pick of the user applies to: the film, or the whole series of an episode. */
	private fun currentScope(): UUID? = _currentVideoQueue.getOrNull(_currentMediaPosition)?.let { it.seriesId ?: it.id }

	private fun isForCurrent() = _languageScope != null && _languageScope == currentScope()

	private fun startPick() {
		if (isForCurrent()) return

		_languageScope = currentScope()
		_lastPlayedAudioLanguageIsoCode = null
		_lastPlayedSubtitleLanguageIsoCode = null
	}

	/** The audio language picked by hand for this film or series, or null to play what the profile on the server asks for. */
	fun getLastPlayedAudioLanguageIsoCode(): String? = _lastPlayedAudioLanguageIsoCode.takeIf { isForCurrent() }

	fun setLastPlayedAudioLanguageIsoCode(isoCode: String) {
		startPick()
		_lastPlayedAudioLanguageIsoCode = isoCode
	}

	/** Like the audio language; empty when the subtitles were turned off. */
	fun getLastPlayedSubtitleLanguageIsoCode(): String? = _lastPlayedSubtitleLanguageIsoCode.takeIf { isForCurrent() }

	fun setLastPlayedSubtitleLanguageIsoCode(isoCode: String?) {
		startPick()
		_lastPlayedSubtitleLanguageIsoCode = isoCode
	}

	fun clearVideoQueue() {
		_currentVideoQueue = emptyList()
		_currentMediaPosition = -1
		_languageScope = null
		_lastPlayedAudioLanguageIsoCode = null
		_lastPlayedSubtitleLanguageIsoCode = null
	}
}
