package com.shiguang.app.domain.record

import java.util.UUID

/**
 * 随笔的附件（照片，以后还有录音）：文件放在应用私有目录，记录里只存文件名。
 * 文件名是「随机 UUID + 扩展名」，不含路径，也不带原文件名，导入导出时据此拒绝可疑的名字。
 * 不限张数、不压缩：照片按原样保存在用户自己的手机上。
 */
object Attachments {
    private val NAME = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.[a-z0-9]{1,5}")
    private val EXTENSION = Regex("[a-z0-9]{1,5}")
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "avif")

    fun isValidName(name: String): Boolean = NAME.matches(name)

    /** 新附件的文件名；认不出的扩展名一律按 jpg（照片最常见的格式）。 */
    fun newName(extension: String?): String {
        val ext = extension?.lowercase()?.takeIf { EXTENSION.matches(it) } ?: "jpg"
        return "${UUID.randomUUID()}.$ext"
    }

    fun isImage(name: String): Boolean = name.substringAfterLast('.') in IMAGE_EXTENSIONS
}
