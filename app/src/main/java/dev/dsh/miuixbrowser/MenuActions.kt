package dev.dsh.miuixbrowser

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.WorldClock
import top.yukonga.miuix.kmp.icon.glass.Translate
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.glass.Share
import top.yukonga.miuix.kmp.icon.glass.Settings
import top.yukonga.miuix.kmp.icon.glass.Search
import top.yukonga.miuix.kmp.icon.glass.Refresh
import top.yukonga.miuix.kmp.icon.glass.Link
import top.yukonga.miuix.kmp.icon.glass.Hide
import top.yukonga.miuix.kmp.icon.glass.GridView
import top.yukonga.miuix.kmp.icon.glass.Favorites
import top.yukonga.miuix.kmp.icon.glass.Folder
import top.yukonga.miuix.kmp.icon.glass.File
import top.yukonga.miuix.kmp.icon.glass.Book

import top.yukonga.miuix.kmp.icon.glass.Download
import top.yukonga.miuix.kmp.icon.glass.Copy
import top.yukonga.miuix.kmp.icon.glass.Close
import top.yukonga.miuix.kmp.icon.glass.Add

enum class MenuAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
) {
    NewTab("new_tab", "新建标签", MiuixIcons.Glass.Add),
    Incognito("incognito", "无痕浏览", MiuixIcons.Glass.Hide),
    Desktop("desktop", "桌面版", MiuixIcons.Glass.GridView),
    Fullscreen("fullscreen", "全屏模式", AppIcons.Fullscreen),
    Find("find", "页内查找", MiuixIcons.Glass.Search),
    Translate("translate", "翻译", MiuixIcons.Glass.Translate),
    Favorite("favorite", "收藏", MiuixIcons.Glass.Favorites),
    FavoritesFolder("favorites_folder", "收藏夹", MiuixIcons.Glass.Folder),
    Share("share", "分享", MiuixIcons.Glass.Share),
    Refresh("refresh", "刷新", MiuixIcons.Glass.Refresh),
    CopyLink("copy", "复制链接", MiuixIcons.Glass.Copy),
    External("external", "外部打开", MiuixIcons.Glass.Link),
    AddToDesktop("send_to_desktop", "添加到桌面", AppIcons.AddToDesktop),
    Settings("settings", "设置", MiuixIcons.Glass.Settings),
    Home("home", "主页", MiuixIcons.Home),
    Downloads("downloads", "下载", MiuixIcons.Glass.Download),
    OpenFile("open_file", "打开文件", MiuixIcons.Glass.File),
    Bookshelf("bookshelf", "书架", MiuixIcons.Glass.Book),
    ScriptMenu("script_menu", "脚本", AppIcons.Script),
    History("history", "历史", MiuixIcons.Glass.WorldClock),
    CloseTab("close", "关闭标签", MiuixIcons.Glass.Close),
}

/** 更多面板的图标顺序与隐藏项，可拖动排序 / 拖到下方隐藏并持久化 */
class MenuOrderStore(context: Context) {

    private val prefs = context.getSharedPreferences("mafari_menu", Context.MODE_PRIVATE)

    /** 菜单里显示的功能（有序） */
    val order = mutableStateListOf<MenuAction>()

    /** 已隐藏的功能 */
    val hidden = mutableStateListOf<MenuAction>()

    init {
        fun read(key: String): List<MenuAction> =
            prefs.getString(key, null)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                .mapNotNull { id -> MenuAction.entries.firstOrNull { it.id == id } }
        hidden.addAll(read(KEY_HIDDEN).filter { it != MenuAction.Settings }.distinct())
        order.addAll(read(KEY).filter { it !in hidden }.distinct())
        MenuAction.entries.filter { it !in order && it !in hidden }.forEach { action ->
            if (action == MenuAction.Fullscreen) {
                // 「全屏模式」是后加的开关项：紧挨「桌面版」插入（同为显示模式开关），
                // 老用户升级后落在桌面版旁边而非队尾；用户自己拖动排序并持久化后不再走这个分支
                val desktopIndex = order.indexOf(MenuAction.Desktop)
                if (desktopIndex >= 0) order.add(desktopIndex + 1, action) else order.add(action)
            } else if (action == MenuAction.FavoritesFolder) {
                // 「收藏夹」是后加的入口：紧挨「收藏」插入，老用户升级后也落在收藏旁边而非队尾；
                // 一旦用户自己拖动排序并持久化，存量顺序里已有它，不再走这个分支
                val favIndex = order.indexOf(MenuAction.Favorite)
                if (favIndex >= 0) order.add(favIndex + 1, action) else order.add(action)
            } else {
                order.add(action)
            }

        }
    }

    /** 把 [action] 放到显示区 / 隐藏区的第 [toIndex] 位；「设置」不允许隐藏，避免找不到入口 */
    fun place(action: MenuAction, toHidden: Boolean, toIndex: Int) {
        if (toHidden && action == MenuAction.Settings) return
        val target = if (toHidden) hidden else order
        order.remove(action)
        hidden.remove(action)
        target.add(toIndex.coerceIn(0, target.size), action)
        persist()
    }

    private fun persist() {
        prefs.edit()
            .putString(KEY, order.joinToString(",") { it.id })
            .putString(KEY_HIDDEN, hidden.joinToString(",") { it.id })
            .apply()
    }

    private companion object {
        const val KEY = "order"
        const val KEY_HIDDEN = "hidden"
    }
}
