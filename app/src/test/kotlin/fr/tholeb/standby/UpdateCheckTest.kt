package fr.tholeb.standby

import fr.tholeb.standby.core.Update
import fr.tholeb.standby.data.checkUpdate
import fr.tholeb.standby.data.parseRelease
import kotlinx.coroutines.runBlocking
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdateCheckTest {
    private val apk = "https://github.com/tholeb/android-stand-by/releases/download/v1.2.0/StandBy-1.2.0.apk"

    private fun release(vararg files: String) =
        """{"tag_name": "v1.2.0", "assets": [${files.joinToString { """{"browser_download_url": "$it"}""" }}]}"""

    private fun check(installed: String, answer: String?) =
        runBlocking { checkUpdate(installed) { answer?.let(::parseRelease) } }

    @Test fun `a newer release can be downloaded`() =
        assertEquals(Update.Available("1.2.0", apk), check("1.1.0", release("https://github.com/x/notes.txt", apk)))

    @Test fun `the same release or an older one is no update`() {
        assertEquals(Update.UpToDate, check("1.2.0", release(apk)))
        assertEquals(Update.UpToDate, check("1.3.0", release(apk)))
    }

    /** Right after publishing, the APK is still being built. */
    @Test fun `a release without its APK is not offered yet`() = assertEquals(Update.UpToDate, check("1.1.0", release()))

    @Test fun `only this project's files are offered`() =
        assertEquals(Update.UpToDate, check("1.1.0", release("https://example.com/StandBy-1.2.0.apk")))

    @Test fun `no answer is not taken for up to date`() = assertEquals(Update.Unreachable, check("1.1.0", null))

    @Test fun `an unexpected answer is an error`() {
        assertThrows(JSONException::class.java) { parseRelease("""{"message": "Not Found"}""") }
    }
}
