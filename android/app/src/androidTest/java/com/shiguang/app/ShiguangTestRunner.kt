package com.shiguang.app

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import com.shiguang.app.data.db.ShiguangDatabase
import java.io.File
import java.security.MessageDigest

/**
 * 设备测试的运行器。在跑任何测试之前：
 * 1. 打开保护开关：此后 [ShiguangDatabase.open] 拒绝打开正式数据库文件；
 * 2. 记下正式数据库三个文件（db / wal / shm）的大小与 SHA-256。
 * 全部测试结束后再算一遍：有任何变化，就把这次运行标为失败，并在输出里写明。
 * 每次运行的输出末尾都有一行「正式数据库检查」，说明这道检查确实执行了。
 */
class ShiguangTestRunner : AndroidJUnitRunner() {
    private lateinit var productionFiles: List<File>
    private lateinit var before: Map<String, String>

    override fun onCreate(arguments: Bundle?) {
        System.setProperty(ShiguangDatabase.TEST_GUARD_PROPERTY, "true")
        val db = targetContext.getDatabasePath(ShiguangDatabase.FILE_NAME)
        productionFiles = listOf(db, File(db.path + "-wal"), File(db.path + "-shm"))
        before = fingerprint()
        super.onCreate(arguments)
    }

    override fun finish(resultCode: Int, results: Bundle?) {
        val after = fingerprint()
        val out = results ?: Bundle()
        val stream = out.getString(Instrumentation.REPORT_KEY_STREAMRESULT).orEmpty()
        if (after == before) {
            out.putString(Instrumentation.REPORT_KEY_STREAMRESULT, "$stream\n正式数据库检查：测试前后一致（${before.size} 个文件）\n")
            super.finish(resultCode, out)
        } else {
            val changed = (before.keys + after.keys).filter { before[it] != after[it] }.joinToString()
            out.putString(
                Instrumentation.REPORT_KEY_STREAMRESULT,
                stream.replace("OK (", "NOT OK (") +
                    "\nFAILURES!!!\n正式数据库在测试期间发生了变化：$changed\n请立即停止测试，按 CLAUDE.md 核对并恢复数据。\n",
            )
            super.finish(Activity.RESULT_CANCELED, out)
        }
    }

    /** 存在的文件：文件名 → 大小与 SHA-256；不存在的文件不计入。 */
    private fun fingerprint(): Map<String, String> = productionFiles.filter { it.isFile }.associate { file ->
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        file.name to "${file.length()}:" + digest.digest().joinToString("") { "%02x".format(it) }
    }
}
