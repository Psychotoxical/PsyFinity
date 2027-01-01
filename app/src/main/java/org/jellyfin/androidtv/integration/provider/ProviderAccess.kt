package org.jellyfin.androidtv.integration.provider

import android.content.ContentResolver
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Process
import java.net.URI
import java.net.URISyntaxException

/** Whether the caller of a content provider is this app or belongs to the system, like the search of the TV. */
fun Context.isSystemCaller(): Boolean {
	val uid = Binder.getCallingUid()
	val flags = packageManager.getPackagesForUid(uid).orEmpty().mapNotNull { name ->
		try {
			packageManager.getApplicationInfo(name, 0).flags
		} catch (_: PackageManager.NameNotFoundException) {
			null
		}
	}
	return isSystemCaller(uid, Process.myUid(), flags)
}

fun isSystemCaller(uid: Int, ownUid: Int, flags: List<Int>): Boolean =
	uid == ownUid || uid < Process.FIRST_APPLICATION_UID || flags.any { it and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0 }

private val defaultPorts = mapOf("http" to 80, "https" to 443)

private fun URI.origin() = Triple(scheme?.lowercase(), host?.lowercase(), port.takeIf { it >= 0 } ?: defaultPorts[scheme?.lowercase()])

/** Only item images of the [servers] known to the app and the artwork of the app itself ([packageName]). */
fun isOwnImage(source: String, servers: Collection<String>, packageName: String): Boolean = try {
	val uri = URI(source)
	if (uri.scheme.equals(ContentResolver.SCHEME_ANDROID_RESOURCE, ignoreCase = true)) {
		uri.authority == packageName
	} else {
		val path = uri.rawPath.orEmpty()
		uri.normalize().rawPath == path && !path.contains('%') && servers.any { address ->
			val server = URI(address)
			uri.host != null && uri.origin() == server.origin() &&
				path.removePrefix(server.rawPath.orEmpty().trimEnd('/')).matches(Regex("/Items/[^/]+/Images/.+")) &&
				path.startsWith(server.rawPath.orEmpty().trimEnd('/') + "/")
		}
	}
} catch (_: URISyntaxException) {
	false
}
