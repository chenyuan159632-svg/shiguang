package com.shiguang.app.data.attachments

import com.shiguang.app.domain.record.Attachments
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * 附件文件：放在应用私有目录 [dir] 下，文件名见 [Attachments]。只用 java.io，便于在电脑上测试。
 * 记录与文件分开保存：删掉随笔或从随笔里移除照片时不立即删文件（删除可以撤销），
 * 没有任何记录再引用、且放了一段时间的文件由 [sweep] 清理。
 * [stagingDir] 是导入备份时暂放附件的地方，确认导入后才移进 [dir]。
 */
class AttachmentStore(val dir: File, private val stagingDir: File) {

    fun file(name: String): File {
        require(Attachments.isValidName(name)) { "附件文件名不合规：$name" }
        return File(dir, name)
    }

    /** 预留一个新的空文件（拍照时交给相机写入），返回文件名与文件。 */
    fun create(extension: String?): Pair<String, File> {
        ensure(dir)
        val name = Attachments.newName(extension)
        val file = File(dir, name)
        if (!file.createNewFile()) throw IOException("无法创建 $name")
        return name to file
    }

    /** 把 [input] 原样存成一个新附件（不压缩、不改动），返回文件名。写到一半失败不会留下半个文件。 */
    fun write(extension: String?, input: InputStream): String {
        ensure(dir)
        val name = Attachments.newName(extension)
        copyInto(File(dir, name), input)
        return name
    }

    /** 删掉一个刚创建、还没有记录引用的附件（例如拍照时取消了）。 */
    fun discard(name: String) {
        file(name).delete()
    }

    /** 清理：删除不在 [referenced] 里、且最后修改早于 [olderThanMillis] 的附件；返回删除的个数。 */
    fun sweep(referenced: Set<String>, olderThanMillis: Long): Int {
        val files = dir.listFiles() ?: return 0
        return files.count { f ->
            f.isFile && Attachments.isValidName(f.name) && f.name !in referenced &&
                f.lastModified() < olderThanMillis && f.delete()
        }
    }

    // ---- 导入备份时暂放 ----

    fun clearStaging() {
        stagingDir.listFiles()?.forEach { it.delete() }
    }

    fun stage(name: String, input: InputStream) {
        require(Attachments.isValidName(name)) { "附件文件名不合规：$name" }
        ensure(stagingDir)
        copyInto(File(stagingDir, name), input)
    }

    /**
     * 把暂放的附件移进正式目录。手机上已经有同名文件时保留手机上的（名字是随机 UUID，同名即同一张）。
     * 备份里没有这个文件时什么也不做。
     */
    fun adopt(name: String) {
        val staged = File(stagingDir, name)
        val target = file(name)
        if (!staged.isFile || target.exists()) return
        ensure(dir)
        if (!staged.renameTo(target)) {
            staged.inputStream().use { copyInto(target, it) }
            staged.delete()
        }
    }

    private fun copyInto(target: File, input: InputStream) {
        val part = File(target.parentFile, target.name + ".part")
        try {
            part.outputStream().use { input.copyTo(it) }
            if (!part.renameTo(target)) throw IOException("无法保存 ${target.name}")
        } finally {
            part.delete()
        }
    }

    private fun ensure(d: File) {
        if (!d.isDirectory && !d.mkdirs()) throw IOException("无法创建目录 ${d.name}")
    }
}
