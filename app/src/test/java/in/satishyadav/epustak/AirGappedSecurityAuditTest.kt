package `in`.satishyadav.epustak

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AirGappedSecurityAuditTest {

    @Test
    fun `manifest has zero internet permissions and disables backup and cleartext`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse(
            "Forbidden INTERNET permission found in merged manifest: $permissions",
            "android.permission.INTERNET" in permissions
        )
        assertFalse(
            "Forbidden ACCESS_NETWORK_STATE permission found in merged manifest: $permissions",
            "android.permission.ACCESS_NETWORK_STATE" in permissions
        )

        val appFlags = context.applicationInfo.flags
        assertTrue(
            "allowBackup must be false",
            (appFlags and ApplicationInfo.FLAG_ALLOW_BACKUP) == 0
        )

        // Inspect merged manifest XML (or source manifest) for security hardening attributes
        val candidateManifests = listOf(
            File("build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"),
            File("app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"),
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        )
        val existingManifest = candidateManifests.firstOrNull { it.exists() }
        assertTrue("Manifest file must exist for security audit", existingManifest != null)
        val xml = existingManifest!!.readText(StandardCharsets.UTF_8)
        assertFalse(xml.contains("android.permission.INTERNET"))
        assertFalse(xml.contains("android.permission.ACCESS_NETWORK_STATE"))
        assertTrue(xml.contains("android:usesCleartextTraffic=\"false\""))
        assertTrue(xml.contains("android:allowBackup=\"false\""))
    }

    @Test
    fun `compiled app classes and classpath contain zero HTTP or socket networking libraries`() {
        val forbiddenLibraries = listOf(
            "okhttp3/OkHttpClient",
            "retrofit2/Retrofit",
            "com/android/volley/",
            "io/ktor/client/"
        )

        val forbiddenAppReferences = listOf(
            "java/net/HttpURLConnection",
            "javax/net/ssl/HttpsURLConnection",
            "java/net/Socket",
            "java/net/ServerSocket",
            "java/net/DatagramSocket",
            "okhttp3/",
            "retrofit2/"
        )

        val classpathEntries = System.getProperty("java.class.path")
            .orEmpty()
            .split(File.pathSeparator)
            .map(::File)
            .filter { it.exists() }

        var scannedAppClasses = 0
        for (entry in classpathEntries) {
            if (entry.isDirectory) {
                entry.walkTopDown()
                    .filter { it.isFile && it.name.endsWith(".class") }
                    .forEach { classFile ->
                        val rel = classFile.relativeTo(entry).invariantSeparatorsPath
                        assertFalse(
                            "Forbidden networking library class found: $rel",
                            forbiddenLibraries.any { rel.startsWith(it) }
                        )
                        if (rel.startsWith("in/satishyadav/epustak/") &&
                            !rel.endsWith("Test.class") &&
                            !rel.contains("Test$")
                        ) {
                            scannedAppClasses++
                            val bytesStr = String(classFile.readBytes(), StandardCharsets.ISO_8859_1)
                            for (forbidden in forbiddenAppReferences) {
                                assertFalse(
                                    "Class $rel references forbidden network API $forbidden",
                                    bytesStr.contains(forbidden)
                                )
                            }
                        }
                    }
            } else if (entry.isFile && entry.name.endsWith(".jar")) {
                val jarName = entry.name.lowercase()
                assertFalse("Forbidden okhttp jar found: $jarName", jarName.contains("okhttp"))
                assertFalse("Forbidden retrofit jar found: $jarName", jarName.contains("retrofit"))
                assertFalse("Forbidden volley jar found: $jarName", jarName.contains("volley"))
                runCatching {
                    java.util.zip.ZipFile(entry).use { zip ->
                        val entries = zip.entries()
                        while (entries.hasMoreElements()) {
                            val ze = entries.nextElement()
                            val rel = ze.name
                            if (!ze.isDirectory && rel.endsWith(".class") &&
                                rel.startsWith("in/satishyadav/epustak/") &&
                                !rel.endsWith("Test.class") &&
                                !rel.contains("Test$")
                            ) {
                                scannedAppClasses++
                                val bytesStr = String(zip.getInputStream(ze).readBytes(), StandardCharsets.ISO_8859_1)
                                for (forbidden in forbiddenAppReferences) {
                                    assertFalse(
                                        "Class $rel in ${entry.name} references forbidden network API $forbidden",
                                        bytesStr.contains(forbidden)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        assertTrue("Expected compiled app classes to be audited", scannedAppClasses > 0)
    }
}
