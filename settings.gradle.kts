pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Robolectric 檔案很大，Maven Central 會限流，改用 Google 的公開鏡像
        exclusiveContent {
            forRepository { maven("https://maven-central.storage-download.googleapis.com/maven2") }
            filter { includeGroup("org.robolectric") }
        }
        mavenCentral()
    }
}
rootProject.name = "AdbApkInstaller"
include(":app")
