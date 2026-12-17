package com.shiguang.app.data.attachments

import com.shiguang.app.domain.record.Attachments
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

class AttachmentStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val store by lazy { AttachmentStore(File(temp.root, "files"), File(temp.root, "staging")) }

    @Test
    fun write_keepsBytesExactly_withASafeName() {
        val bytes = ByteArray(300_000) { (it % 251).toByte() }
        val name = store.write("HEIC", ByteArrayInputStream(bytes))
        assertTrue(Attachments.isValidName(name))
        assertTrue(name.endsWith(".heic"))
        assertArrayEquals(bytes, store.file(name).readBytes())
        assertTrue(store.write(null, ByteArrayInputStream(bytes)).endsWith(".jpg"))
    }

    @Test
    fun failedWrite_leavesNothingBehind() {
        val broken = object : InputStream() {
            var n = 0
            override fun read(): Int = if (n++ < 10) 1 else throw IOException("读到一半断了")
        }
        runCatching { store.write("jpg", broken) }
        assertEquals(0, store.dir.listFiles()?.size ?: 0)
    }

    @Test
    fun sweep_removesOnlyOldUnreferencedFiles() {
        val kept = store.write("jpg", ByteArrayInputStream(byteArrayOf(1)))
        val orphan = store.write("jpg", ByteArrayInputStream(byteArrayOf(2)))
        val fresh = store.write("jpg", ByteArrayInputStream(byteArrayOf(3)))
        val old = System.currentTimeMillis() - 48L * 3600 * 1000
        store.file(kept).setLastModified(old)
        store.file(orphan).setLastModified(old)
        File(store.dir, "别的文件.txt").writeText("不是附件")

        val removed = store.sweep(referenced = setOf(kept), olderThanMillis = System.currentTimeMillis() - 24L * 3600 * 1000)

        assertEquals(1, removed)
        assertTrue(store.file(kept).exists())
        assertFalse(store.file(orphan).exists())
        assertTrue(store.file(fresh).exists()) // 刚加的照片可能还没来得及保存进随笔
        assertTrue(File(store.dir, "别的文件.txt").exists())
    }

    @Test
    fun staged_isAdoptedOnlyWhenNotAlreadyThere() {
        val mine = store.write("jpg", ByteArrayInputStream(byteArrayOf(9)))
        val incoming = Attachments.newName("png")
        store.stage(incoming, ByteArrayInputStream(byteArrayOf(4, 5)))
        store.stage(mine, ByteArrayInputStream(byteArrayOf(7)))

        store.adopt(incoming)
        store.adopt(mine)
        store.adopt(Attachments.newName("jpg")) // 备份里没有的：什么也不做

        assertArrayEquals(byteArrayOf(4, 5), store.file(incoming).readBytes())
        assertArrayEquals(byteArrayOf(9), store.file(mine).readBytes()) // 保留手机上的
    }

    @Test(expected = IllegalArgumentException::class)
    fun unsafeNames_areRefused() {
        store.file("../shiguang.db")
    }
}
