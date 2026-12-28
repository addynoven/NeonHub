package mihon.core.archive

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hippo.unifile.UniFile
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class EncryptedArchiveTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val content = "page contents ".repeat(2000).toByteArray()

    @After
    fun reset() {
        ArchivePassphrases.provider = { emptyList() }
    }

    private fun zip(name: String, passphrase: String?): UniFile {
        val page = File(context.cacheDir, "001.jpg").apply { writeBytes(content) }
        val zip = File(context.cacheDir, name).apply {
            delete()
            createNewFile()
        }
        val uniZip = UniFile.fromFile(zip)!!
        ZipWriter(context, uniZip, passphrase?.toByteArray()).use { it.write(UniFile.fromFile(page)!!) }
        return uniZip
    }

    private fun read(zip: UniFile): ByteArray? = runCatching {
        zip.archiveReader(context).use { it.getInputStream("001.jpg")!!.readBytes() }
    }.getOrNull()

    @Test
    fun encryptedArchiveNeedsItsPassword() {
        val zip = zip("locked.cbz", "secret")
        assertFalse(content.contentEquals(read(zip)))
        ArchivePassphrases.provider = { listOf("wrong".toByteArray()) }
        assertFalse(content.contentEquals(read(zip)))
        // An older password kept in the list still opens it
        ArchivePassphrases.provider = { listOf("newer".toByteArray(), "secret".toByteArray()) }
        assertArrayEquals(content, read(zip))
    }

    @Test
    fun plainArchiveStillOpensWithPasswordsSet() {
        ArchivePassphrases.provider = { listOf("secret".toByteArray()) }
        assertArrayEquals(content, read(zip("plain.cbz", null)))
    }
}
