package com.shiguang.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.shiguang.app.R

/** 记录页的操作反馈文案，在组合阶段取出，供回调里使用。「保存成功」的说法各模块不同。 */
class FeedbackTexts(
    val saved: String,
    val saveFailed: String,
    val deleted: String,
    val deleteFailed: String,
    val undo: String,
) {
    companion object {
        @Composable
        fun current(@StringRes saved: Int) = FeedbackTexts(
            saved = stringResource(saved),
            saveFailed = stringResource(R.string.save_failed),
            deleted = stringResource(R.string.deleted),
            deleteFailed = stringResource(R.string.delete_failed),
            undo = stringResource(R.string.action_undo),
        )
    }
}
