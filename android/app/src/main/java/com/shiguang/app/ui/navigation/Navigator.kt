package com.shiguang.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * 极简返回栈：页面少、层级浅，用一个列表即可，不引入 Navigation Compose。
 * 栈底永远是首页；进程被系统回收后通过 [Saver] 恢复。
 */
class Navigator(initial: List<Destination> = listOf(Destination.Home)) {
    private val stack = mutableStateListOf<Destination>().apply {
        addAll(initial.ifEmpty { listOf(Destination.Home) })
        if (first() != Destination.Home) add(0, Destination.Home)
    }

    val current: Destination get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1
    val backStack: List<Destination> get() = stack.toList()

    /** 打开页面；已在该页面时不重复入栈。 */
    fun open(destination: Destination) {
        if (destination == Destination.Home) {
            while (canGoBack) stack.removeAt(stack.lastIndex)
        } else if (current != destination) {
            stack.add(destination)
        }
    }

    /**
     * 切换底部导航的一栏：回到首页之上只留这一栏，再从这一栏返回就回首页。
     * 已在这一栏的根页面时什么也不做。
     */
    fun switchTo(tab: Destination) {
        while (canGoBack) stack.removeAt(stack.lastIndex)
        if (tab != Destination.Home) stack.add(tab)
    }

    /** 返回上一页；已在首页时返回 false，交给系统处理（退出应用）。 */
    fun back(): Boolean {
        if (!canGoBack) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    companion object {
        val Saver: Saver<Navigator, Any> = listSaver(
            save = { navigator -> navigator.backStack.map { it.name } },
            restore = { names -> Navigator(names.mapNotNull { name -> Destination.entries.find { it.name == name } }) },
        )
    }
}

@Composable
fun rememberNavigator(): Navigator = rememberSaveable(saver = Navigator.Saver) { Navigator() }
