package io.github.murtazanasir.speakr

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import io.github.murtazanasir.speakr.ui.shell.copyUriToLocalFile
import io.github.murtazanasir.speakr.ui.shell.unreadableFilesMessage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/** A shared or imported file that cannot be read is reported and leaves nothing behind. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class UnreadableFileTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val uri = Uri.parse("content://media/external/audio/media/7")

    private fun copyOf(stream: InputStream): File? {
        shadowOf(context.contentResolver).registerInputStream(uri, stream)
        return runBlocking { copyUriToLocalFile(context, uri) }
    }

    private fun leftovers() = File(context.filesDir, "recordings").listFiles().orEmpty().toList()

    @Test
    fun readableFileIsCopied() {
        val bytes = ByteArray(20_000) { it.toByte() }
        assertArrayEquals(bytes, copyOf(ByteArrayInputStream(bytes))!!.readBytes())
    }

    @Test
    fun fileWithoutPermissionIsNotCopied() {
        assertNull(copyOf(object : InputStream() {
            override fun read(): Int = throw SecurityException("no access")
        }))
        assertEquals(emptyList<File>(), leftovers())
    }

    @Test
    fun fileThatFailsPartwayLeavesNoPartialCopy() {
        var sent = 0
        assertNull(copyOf(object : InputStream() {
            override fun read(): Int = if (sent++ < 10_000) 1 else throw IOException("gone")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (sent >= 10_000) throw IOException("gone")
                sent += len
                return len
            }
        }))
        assertEquals(emptyList<File>(), leftovers())
    }

    @Test
    fun messageStatesHowManyFilesWereNotAdded() {
        assertEquals("The file could not be read and was not added", unreadableFilesMessage(1))
        assertEquals("3 files could not be read and were not added", unreadableFilesMessage(3))
    }
}
