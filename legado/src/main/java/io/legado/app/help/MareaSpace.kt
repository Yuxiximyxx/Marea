package io.legado.app.help

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.putPrefInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import splitties.init.appCtx
import java.util.Collections
import java.util.WeakHashMap

/**
 * exp.10：Marea 空间在 Legado 侧的当前状态。
 *
 * Marea 有普通 / 隐私两个空间，Legado 书架按空间分开（books.space 列过滤），
 * Legado 自身的 WebDAV 配置也按空间各存一份。空间由 Marea 入口经 Intent extra
 * 传入（MainActivity 的 EXTRA_MAREA_SPACE、阅读宿主的 EXTRA_SPACE），无 extra 的
 * 入口（外部 VIEW 直达、进程内其它拉起）回落到这里持久化的上次空间，默认普通。
 *
 * 与 Legado 自身的私密书概念（books.isPrivate / 私密分组 + PrivateReadGate）是两套
 * 语义，互不借用：space 只表达「这本书归哪个 Marea 空间」，不参与 Legado 私密判定。
 */
object MareaSpace {

    const val NORMAL = 0
    const val PRIVATE = 1

    private const val PREF_KEY = "marea_legado_space"

    private val _spaceFlow = MutableStateFlow(loadPersisted())
    val spaceFlow: StateFlow<Int> = _spaceFlow.asStateFlow()

    /** 当前空间（0 普通 / 1 隐私），同步取值，供 DAO 参数与配置映射等非协程场景用 */
    val currentSpace: Int get() = _spaceFlow.value

    val isPrivate: Boolean get() = _spaceFlow.value == PRIVATE

    private fun loadPersisted(): Int = runCatching {
        if (appCtx.getPrefInt(PREF_KEY, NORMAL) == PRIVATE) PRIVATE else NORMAL
    }.getOrDefault(NORMAL)

    /**
     * 入口应用空间。值没变时不做任何事（避免 MainActivity.onResume 反复触发
     * WebDAV 配置失效）；变了才落盘、发流，并让 AppWebDav 丢弃旧空间的授权状态，
     * 下次 ensureConfigured 会按新空间的配置重新初始化。
     */
    fun applySpace(space: Int) {
        val normalized = if (space == PRIVATE) PRIVATE else NORMAL
        if (_spaceFlow.value == normalized) return
        _spaceFlow.value = normalized
        runCatching { appCtx.putPrefInt(PREF_KEY, normalized) }
        AppWebDav.invalidateConfig()
    }

    // ------------------------------------------------------------------
    // exp.19：隐私会话登记与退出收口。
    //
    // 背景：Marea 侧 PrivacyMode.exit() 只翻浏览器自己的标志位，Legado 侧的
    // 书架 / 阅读 Activity（MainActivity、LegadoReaderHostActivity）不观察它，
    // 退出隐私后仍留在任务栈里、从多任务点回去还能继续看隐私书（隐私泄漏）。
    //
    // 机制：以隐私空间展示内容的 Activity 创建时登记并领一个「世代号」；
    // PrivacyMode.exit() 调 closePrivateSessions()——世代号 +1 作废全部旧
    // 登记，并逐个 finish 在册 Activity（自身成任务根的用
    // finishAndRemoveTask 连任务一起摘掉，保证多任务里不再出现）。
    // 兜底守卫：Activity 在 onStart/onResume 时若发现自己的世代号已被
    // 作废（isPrivateSessionStale），立即 finish、绝不渲染隐私内容——堵住
    // 登记遗漏 / 收口竞态等其他复活路径。
    // 世代号只在进程内有效：进程冷启时 PrivacyMode 本就未激活、无在册
    // 会话，外部入口按持久化空间回落的既有口径（exp.10）不受影响。
    // ------------------------------------------------------------------

    @Volatile
    private var privacyGeneration = 0

    private val livePrivateSessions: MutableSet<Activity> =
        Collections.newSetFromMap(WeakHashMap())

    /** 登记一个正展示隐私空间内容的 Activity，返回其世代号。 */
    @Synchronized
    fun registerPrivateSession(activity: Activity): Int {
        livePrivateSessions.add(activity)
        return privacyGeneration
    }

    @Synchronized
    fun unregisterPrivateSession(activity: Activity) {
        livePrivateSessions.remove(activity)
    }

    /** 该世代号是否已被退出作废。 */
    fun isPrivateSessionStale(generation: Int): Boolean = generation != privacyGeneration

    /**
     * 隐私模式退出时由 Marea 侧 PrivacyMode.exit() 调用：作废全部隐私
     * 会话并结束在册 Activity。finish 一律切到主线程执行。
     */
    fun closePrivateSessions() {
        val targets: List<Activity>
        synchronized(this) {
            privacyGeneration++
            targets = livePrivateSessions.toList()
            livePrivateSessions.clear()
        }
        if (targets.isEmpty()) return
        Log.i("MareaSpace", "closePrivateSessions: finishing ${targets.size} private session(s)")
        val mainHandler = Handler(Looper.getMainLooper())
        for (activity in targets) {
            val action = Runnable {
                runCatching {
                    if (activity.isTaskRoot) {
                        activity.finishAndRemoveTask()
                    } else {
                        activity.finish()
                    }
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                action.run()
            } else {
                mainHandler.post(action)
            }
        }
    }
}
