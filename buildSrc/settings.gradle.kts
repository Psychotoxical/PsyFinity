pluginManagement {
	repositories {
		// Google's copy of Maven Central, see ../settings.gradle.kts.
		maven("https://maven-central.storage-download.googleapis.com/maven2/")
		gradlePluginPortal()
	}
}

dependencyResolutionManagement {
	versionCatalogs {
		create("libs") {
			from(files("../gradle/libs.versions.toml"))
		}
	}
}
