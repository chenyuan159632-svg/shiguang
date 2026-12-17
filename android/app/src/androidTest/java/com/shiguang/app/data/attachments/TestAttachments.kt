package com.shiguang.app.data.attachments

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID

/** 测试用的附件目录：每次一个新的缓存子目录，绝不碰应用正式的附件目录。 */
object TestAttachments {
    fun store(): AttachmentStore {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val root = File(cache, "test-attachments/${UUID.randomUUID()}")
        return AttachmentStore(File(root, "files"), File(root, "staging"))
    }
}
