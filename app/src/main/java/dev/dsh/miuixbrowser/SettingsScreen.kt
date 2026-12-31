package dev.dsh.miuixbrowser

import android.content.Intent
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.FileProvider
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.webkit.WebViewCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop as kyantLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberKyantBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.icon.basic.Check
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onApplyUserAgent: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenScripts: () -> Unit,
    onOpenAdBlock: () -> Unit,
    onOpenDispatch: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    // fork 的指纹保护页已随上游改名并入 PrivacyEnhanceScreen（含 DNT / WebRTC 开关），不再单设 onOpenFingerprint
    onOpenPrivacyEnhance: () -> Unit,
    onOpenCookies: () -> Unit = {},
    onOpenBookmarks: () -> Unit,
    onOpenAbout: () -> Unit,
    onPageEnhancementsChange: (Boolean) -> Unit = {},
    blurEnabled: Boolean = true,
) {
    val context = LocalContext.current
    var showUa by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showEpubEngine by remember { mutableStateOf(false) }
    var showWallpaper by remember { mutableStateOf(false) }
    var showPermSheet by remember { mutableStateOf(false) }
    var showHomeSheet by remember { mutableStateOf(false) }
    var showHomeUrlDialog by remember { mutableStateOf(false) }
    var showProxyDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var reclaimable by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { reclaimable = withContext(Dispatchers.IO) { CacheCleaner.reclaimableBytes(context) } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            settings.updateWallpaper(uri.toString())
        }
    }

    val backdrop = rememberLayerBackdrop()
    val liquidBackdrop = rememberKyantBackdrop()
    val glass = rememberGlassActive(blurEnabled)
    val popupVisuals = GlassPopupDefaults.visuals()
    val scrollBehavior = MiuixScrollBehavior()
    val settingsScroll = rememberScrollState()
    val groupOffsets = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateListOf<Float>().apply { repeat(7) { add(0f) } }
    }
    val groupLabels = listOf("界面", "布局", "浏览", "隐私", "功能", "AI", "关于")
    val selectedGroup = groupOffsets.indices.lastOrNull { settingsScroll.value >= groupOffsets[it] - 80 } ?: 0
    val topScrolled = rememberTopBarScrolled(scrollBehavior)

    CompositionLocalProvider(LocalLiquidBackdrop provides if (glass) liquidBackdrop else null) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PageGlassTopBar(
                title = "设置",
                backdrop = backdrop,
                glass = glass,
                scrollBehavior = scrollBehavior,
                onBack = onBack,
                backButton = {
                    LiquidGlassBackButton(
                        backdrop = if (glass) liquidBackdrop else null,
                        surfaceVisible = topScrolled,
                        onClick = onBack,
                    )
                },
            )
        },
    ) { innerPadding ->
        val topInset = innerPadding.calculateTopPadding()
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .kyantLayerBackdrop(liquidBackdrop)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .background(MiuixTheme.colorScheme.surface)
                    .verticalScroll(settingsScroll)
                    .padding(top = topInset)
                    // 沉浸：内容可滚到手势小白条下方，仅在末尾留出小白条高度
                    .padding(bottom = 112.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            ) {
                Box(Modifier.onGloballyPositioned { groupOffsets[0] = it.positionInParent().y }) { GroupTitle("界面") }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    AppSwitchPreference(
                        title = "玻璃质感",
                        summary = if (settings.glassEnabled) "已开启" else "已关闭",
                        checked = settings.glassEnabled,
                        onCheckedChange = { settings.updateGlassEnabled(it) },
                    )
                    SettingsRow(
                        title = "主页壁纸",
                        summary = if (settings.wallpaper.isBlank()) "未设置" else "已设置",
                        onClick = { showWallpaper = true },
                    )
                    AppIconPicker(
                        selected = settings.appIcon,
                        onSelect = {
                            if (it != settings.appIcon) {
                                settings.updateAppIcon(it)
                                Toast.makeText(context, "退出应用后桌面图标将更新", Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }

                Box(Modifier.onGloballyPositioned { groupOffsets[1] = it.positionInParent().y }) { GroupTitle("布局", help = "同站链接：网页内同站的新窗口链接（target=_blank）打开方式，关闭则在当前标签页打开。") }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    AppDropdownPreference(
                        backdrop = if (glass) backdrop else null,
                        title = "地址栏显示",
                        items = listOf("网站标题", "主域名", "完整网址"),
                        selectedIndex = settings.addressDisplay.coerceIn(0, 2),
                        onSelectedIndexChange = { settings.updateAddressDisplay(it) },
                    )
                    AppDropdownPreference(
                        backdrop = if (glass) backdrop else null,
                        title = "标签栏样式",
                        items = listOf("文字显示", "卡片显示"),
                        selectedIndex = settings.tabsStyle.coerceIn(0, 1),
                        onSelectedIndexChange = { settings.updateTabsStyle(it) },
                    )
                    SettingsRow(
                        title = "定制主页",
                        summary = homeContentSummary(settings),
                        onClick = { showHomeSheet = true },
                    )
                    AppSwitchPreference(
                        title = "同站链接新标签页打开",
                        summary = if (settings.sameSiteNewTab) "新标签页打开" else "当前标签页打开",
                        checked = settings.sameSiteNewTab,
                        onCheckedChange = { settings.updateSameSiteNewTab(it) },
                    )
                }

                Box(Modifier.onGloballyPositioned { groupOffsets[2] = it.positionInParent().y }) { GroupTitle("浏览") }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    AppDropdownPreference(
                        backdrop = if (glass) backdrop else null,
                        title = "外部链接打开方式",
                        items = listOf("应用内打开", "自定义标签页", "其他浏览器"),
                        selectedIndex = settings.linkOpenMode.coerceIn(0, 2),
                        onSelectedIndexChange = { settings.updateLinkOpenMode(it) },
                    )
                    SettingsRow(
                        title = "书签与历史",
                        summary = "书签分组、浏览记录",
                        onClick = onOpenBookmarks,
                    )
                    SettingsRow(
                        title = "下载",
                        summary = "查看已下载的文件",
                        onClick = onOpenDownloads,
                    )
                    SettingsRow(
                        title = "搜索引擎",
                        summary = SEARCH_ENGINES.getOrNull(settings.searchIndex)?.name ?: "自定义",
                        onClick = { showSearch = true },
                    )
                    SettingsRow(
                        title = "UA 标识管理",
                        summary = uaSummary(settings.userAgent),
                        onClick = { showUa = true },
                    )
                }

                Box(Modifier.onGloballyPositioned { groupOffsets[3] = it.positionInParent().y }) { GroupTitle("隐私与安全", help = "系统自动填充：网页登录框交给系统选定的密码管理器（如 Monica / Keyguard）填充与保存，Marea 本身不保存任何密码；无痕标签不会触发填充。需先在系统设置里把该管理器设为自动填充服务。") }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    SettingsRow(
                        title = "Cookie 管理",
                        summary = COOKIE_MODE_NAMES[settings.cookieMode.coerceIn(0, 3)] +
                            (if (settings.cookieClearOnLaunch > 0) " · 启动时清理" else ""),
                        onClick = onOpenCookies,
                    )
                    SettingsRow(
                        title = "网站权限管理",
                        summary = "摄像头 / 麦克风 / 定位等",
                        onClick = { showPermSheet = true },
                    )
                    SettingsRow(
                        title = "隐私模式",
                        summary = "独立空间，口令进入",
                        onClick = onOpenPrivacy,
                    )
                    AppSwitchPreference(
                        title = "系统自动填充",
                        summary = if (settings.autofillEnabled) "已开启" else "已关闭",
                        checked = settings.autofillEnabled,
                        onCheckedChange = { settings.updateAutofillEnabled(it) },
                    )
                    SettingsRow(
                        title = "隐私增强保护",
                        summary = privacyEnhanceSummary(settings),
                        onClick = onOpenPrivacyEnhance,
                    )
                }

                Box(Modifier.onGloballyPositioned { groupOffsets[4] = it.positionInParent().y }) { GroupTitle("功能", help = "网页增强为总开关：同步启用 / 停用全部油猴脚本和去广告；关闭后也不再检测长按标记广告。清理缓存与系统「清除缓存」同范围，保留未完成的下载。") }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    AppSwitchPreference(
                        title = "网页增强",
                        summary = if (settings.pageEnhancements) "已开启" else "已关闭",
                        checked = settings.pageEnhancements,
                        onCheckedChange = {
                            settings.updatePageEnhancements(it)
                            onPageEnhancementsChange(it)
                            AdBlock.updateEnabled(it)
                        },
                    )
                    SettingsRow(
                        title = "去广告",
                        summary = if (AdBlock.enabled) {
                            "已开启 · " + AdBlock.subs.count { it.enabled } + " 个订阅 · 订阅源导入、自定义规则"
                        } else {
                            "已关闭"
                        },
                        onClick = onOpenAdBlock,
                    )
                    SettingsRow(
                        title = "脚本管理",
                        summary = "用户脚本 / 油猴脚本",
                        onClick = onOpenScripts,
                    )
                    SettingsRow(
                        title = "epub 引擎",
                        summary = if (settings.epubEngine == EPUB_ENGINE_FOLIATE) {
                            "foliate（默认）· MOBI/AZW3/FB2/CBZ 亦可打开"
                        } else {
                            "Legado（兜底）"
                        },
                        onClick = { showEpubEngine = true },
                    )
                    SettingsRow(
                        title = "链接分发",
                        summary = if (LinkDispatch.enabled) {
                            "已开启 · " + LinkDispatch.enabledRuleCount() + " 条规则启用 · 命中链接自动送目标应用"
                        } else {
                            "已关闭"
                        },
                        onClick = onOpenDispatch,
                    )
                    SettingsRow(
                        title = "代理",
                        summary = if (settings.proxyEnabled && settings.proxyHost.isNotBlank()) {
                            val kind = if (settings.proxyType == 1) "SOCKS5" else "HTTP"
                            val auth = if (settings.proxyAuth) " · 认证" else ""
                            "已开启 · $kind ${settings.proxyHost}:${settings.proxyPort}$auth"
                        } else {
                            "关闭 · 支持 HTTP / SOCKS5"
                        },
                        onClick = { showProxyDialog = true },
                    )
                    SettingsRow(
                        title = "清理缓存",
                        summary = "可清理 " +
                            android.text.format.Formatter.formatFileSize(context, reclaimable),
                        onClick = {
                            scope.launch {
                                // WebView 网页缓存要在主线程清；其余文件在 IO 线程删
                                val clearWeb: () -> Unit = {
                                    runCatching { WebView(context.applicationContext).apply { clearCache(true); destroy() } }
                                }
                                val freed = withContext(Dispatchers.IO) {
                                    CacheCleaner.cleanNow(context) { runBlocking(Dispatchers.Main) { clearWeb() } }
                                }
                                reclaimable = withContext(Dispatchers.IO) { CacheCleaner.reclaimableBytes(context) }
                                Toast.makeText(
                                    context,
                                    if (freed > 0) "已清理 " + android.text.format.Formatter.formatFileSize(context, freed) else "没有可清理的缓存",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                    SettingsRow(
                        title = "导出诊断日志",
                        summary = "打包分享诊断文件",
                        onClick = {
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    Diag.buildExportFile(context)
                                }
                                if (file == null) {
                                    Toast.makeText(
                                        context, "导出失败：诊断文件生成出错",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    runCatching {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            context.packageName + ".fileProvider",
                                            file,
                                        )
                                        context.startActivity(
                                            Intent.createChooser(
                                                Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                },
                                                "导出诊断日志",
                                            ),
                                        )
                                    }.onFailure {
                                        Toast.makeText(
                                            context, "已生成诊断文件：${file.absolutePath}",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                }
                            }
                        },
                    )
                }

                Box(Modifier.onGloballyPositioned { groupOffsets[5] = it.positionInParent().y }) {
                    GroupTitle("AI 配置", help = "选择常用服务商后只填 API Key，填完自动获取模型列表供选择；选自定义才手填接口地址。用于阅读器 AI 识别目录规则，未配置时零网络请求；API Key 只存本机，不进日志与诊断导出。")
                }
                AiConfigCard(backdrop = if (glass) backdrop else null)

                Box(Modifier.onGloballyPositioned { groupOffsets[6] = it.positionInParent().y }) { GroupTitle("关于") }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    SettingsRow(
                        title = "关于 Marea",
                        summary = "版本 " + BuildConfig.VERSION_NAME,
                        onClick = onOpenAbout,
                    )
                }
            }

            if (!DialogPresence.active) {
                CapsuleRow(
                    labels = groupLabels,
                    selectedIndex = selectedGroup,
                    glass = glass,
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
                ) { index ->
                    scope.launch { settingsScroll.animateScrollTo(groupOffsets[index].toInt()) }
                }
            }

            // UA 选择放在设置页自己的 Scaffold 里：浏览主界面的覆盖层会被二级页面盖住
            UaDialog(
                show = showUa,
                initial = settings.userAgent,
                // 采样设置页自己的采样层（不采 browserBackdrop，主页可能含壁纸）；关闭模糊时回退不透明色
                backdrop = if (glass) backdrop else null,
                onDismiss = { showUa = false },
                onConfirm = {
                    settings.updateUserAgent(it)
                    onApplyUserAgent(it)
                    showUa = false
                },
            )

            EpubEngineSheet(
                show = showEpubEngine,
                current = settings.epubEngine,
                backdrop = if (glass) backdrop else null,
                onDismiss = { showEpubEngine = false },
                onPick = {
                    settings.updateEpubEngine(it)
                    showEpubEngine = false
                },
            )

            SearchSheet(
                show = showSearch,
                current = settings.searchIndex,
                custom = settings.customSearch,
                backdrop = if (glass) backdrop else null,
                onDismiss = { showSearch = false },
                onPick = {
                    settings.updateSearch(it)
                    showSearch = false
                },
                onCustom = {
                    settings.updateCustomSearch(it)
                    showSearch = false
                },
            )

            AppGlassDialog(
                show = showWallpaper,
                title = "主页壁纸",
                backdrop = if (glass) backdrop else null,
                onDismissRequest = { showWallpaper = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    WallpaperDialogRow(
                        title = "选择壁纸",
                        onClick = {
                            showWallpaper = false
                            picker.launch(arrayOf("image/*"))
                        },
                    )
                    WallpaperDialogRow(
                        title = "清除壁纸",
                        titleColor = MiuixTheme.colorScheme.error,
                        onClick = {
                            showWallpaper = false
                            settings.updateWallpaper("")
                        },
                    )
                    WallpaperDialogRow(
                        title = "模糊壁纸",
                        summary = "主页壁纸做高斯模糊，减少干扰",
                        onClick = { settings.updateWallpaperBlur(!settings.wallpaperBlur) },
                    ) {
                        AppSwitch(
                            checked = settings.wallpaperBlur,
                            onCheckedChange = { settings.updateWallpaperBlur(it) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    AppDialogButton(
                        onClick = { showWallpaper = false },
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        minHeight = 44.dp,
                    ) {
                        Text(text = "关闭", fontSize = 16.sp, style = MiuixTheme.textStyles.button)
                    }
                }
            }

            // 代理：官方 ProxyController，HTTP / SOCKS5
            var proxyOn by remember(showProxyDialog) { mutableStateOf(settings.proxyEnabled) }
            var proxyType by remember(showProxyDialog) { mutableStateOf(settings.proxyType) }
            var proxyHost by remember(showProxyDialog) { mutableStateOf(settings.proxyHost) }
            var proxyPort by remember(showProxyDialog) {
                mutableStateOf(if (settings.proxyPort > 0) settings.proxyPort.toString() else "")
            }
            var proxyAuth by remember(showProxyDialog) { mutableStateOf(settings.proxyAuth) }
            var proxyUser by remember(showProxyDialog) { mutableStateOf(settings.proxyUser) }
            var proxyPass by remember(showProxyDialog) { mutableStateOf(settings.proxyPass) }
            // SOCKS5 官方 API 不支持账密：认证开关置灰；代理关闭时仍可先配好认证
            val authSwitchEnabled = true
            AppGlassDialog(
                show = showProxyDialog,
                title = "代理",
                backdrop = if (glass) backdrop else null,
                onDismissRequest = { showProxyDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    AppSwitchPreference(
                        title = "启用代理",
                        checked = proxyOn,
                        onCheckedChange = { proxyOn = it },
                    )
                    AppDropdownPreference(
                        backdrop = if (glass) backdrop else null,
                        title = "类型",
                        items = listOf("HTTP", "SOCKS5"),
                        selectedIndex = proxyType.coerceIn(0, 1),
                        onSelectedIndexChange = { proxyType = it },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextField(
                            value = proxyHost,
                            onValueChange = { proxyHost = it },
                            modifier = Modifier.weight(2f),
                            label = "主机",
                            singleLine = true,
                        )
                        TextField(
                            value = proxyPort,
                            onValueChange = { proxyPort = it.filter { c -> c.isDigit() }.take(5) },
                            modifier = Modifier.weight(1f),
                            label = "端口",
                            singleLine = true,
                        )
                    }
                    AppSwitchPreference(
                        title = "认证",
                        checked = proxyAuth,
                        onCheckedChange = { proxyAuth = it },
                        enabled = authSwitchEnabled,
                    )
                    if (proxyAuth && authSwitchEnabled) {
                        TextField(
                            value = proxyUser,
                            onValueChange = { proxyUser = it },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            label = "用户名",
                            singleLine = true,
                        )
                        TextField(
                            value = proxyPass,
                            onValueChange = { proxyPass = it },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            label = "密码",
                            singleLine = true,
                        )
                    }
                    if (proxyAuth && proxyType == 1) {
                        Text(
                            text = "SOCKS5 认证由应用内本机中转（127.0.0.1 随机端口）完成，WebView 自身不支持 SOCKS5 认证。",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    WebViewProxy.lastError?.let { err ->
                        Text(
                            text = err,
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppDialogButton(
                            onClick = { showProxyDialog = false },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = "取消", style = MiuixTheme.textStyles.button)
                        }
                        AppDialogButton(
                            onClick = {
                                val port = proxyPort.toIntOrNull() ?: 0
                                settings.updateProxy(
                                    enabled = proxyOn,
                                    type = proxyType,
                                    host = proxyHost,
                                    port = port,
                                    // 关闭代理时也保存认证配置，便于下次直接启用
                                    auth = proxyAuth,
                                    user = proxyUser,
                                    pass = proxyPass,
                                )
                                showProxyDialog = false
                                Toast.makeText(
                                    context,
                                    if (proxyOn && proxyHost.isNotBlank() && port in 1..65535) {
                                        "代理已${if (proxyType == 1) "（SOCKS5）" else "（HTTP）"}生效"
                                    } else {
                                        "代理已关闭${if (proxyAuth) "（认证配置已保存）" else ""}"
                                    },
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            modifier = Modifier.weight(1f),
                            role = top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Primary,
                        ) {
                            Text(text = "保存", style = MiuixTheme.textStyles.button)
                        }
                    }
                }
            }

            AppBottomSheet(
                show = showHomeSheet,
                title = "定制主页",
                backdrop = if (glass) backdrop else null,
                onDismissRequest = { showHomeSheet = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                    AppDropdownPreference(
                        title = "自定义主页",
                        items = listOf("默认主页", "新建标签页", "指定页面"),
                        selectedIndex = settings.homeMode.coerceIn(0, 2),
                        onSelectedIndexChange = {
                            // 指定页面要先填网址，确认后才切换模式；其它两项立即生效
                            if (it == HOME_MODE_CUSTOM) showHomeUrlDialog = true else settings.updateHomeMode(it)
                        },
                        backdrop = if (glass) backdrop else null,
                        visuals = popupVisuals,
                        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    )
                    if (settings.homeMode == HOME_MODE_CUSTOM) {
                        SettingsRow(
                            title = "指定页面地址",
                            summary = settings.homeCustomUrl.ifBlank { "未设置" },
                            onClick = { showHomeUrlDialog = true },
                        )
                    }
                    AppDropdownPreference(
                        title = "LOGO 标识",
                        items = listOf("显示", "隐藏"),
                        selectedIndex = if (settings.homeShowLogo) 0 else 1,
                        onSelectedIndexChange = { settings.updateHomeShowLogo(it == 0) },
                        backdrop = if (glass) backdrop else null,
                        visuals = popupVisuals,
                        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    )
                    AppDropdownPreference(
                        title = "个人收藏",
                        items = (1..HOME_FAV_ROWS_MAX).map { "显示${it}行" } + "不显示",
                        selectedIndex = if (settings.homeFavRows == 0) HOME_FAV_ROWS_MAX else settings.homeFavRows - 1,
                        onSelectedIndexChange = { settings.updateHomeFavRows(if (it >= HOME_FAV_ROWS_MAX) 0 else it + 1) },
                        backdrop = if (glass) backdrop else null,
                        visuals = popupVisuals,
                        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    )
                    listOf(
                        HOME_PRIVACY to "隐私报告",
                        HOME_RECENT to "最近浏览",
                        HOME_DOWNLOADS to "下载项",
                    ).forEach { (kind, label) ->
                        AppDropdownPreference(
                            title = label,
                            items = listOf("显示", "隐藏"),
                            selectedIndex = if (settings.isHomeShown(kind)) 0 else 1,
                            onSelectedIndexChange = { settings.updateHomeShow(kind, it == 0) },
                            backdrop = if (glass) backdrop else null,
                            visuals = popupVisuals,
                            insideMargin = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    Text(
                        text = "在首页长按「隐私报告」「最近浏览」「下载项」卡片可上下拖动排序（个人收藏作为整体，长按「收藏」标题行拖动；收藏超出所选行数时，最后一格显示「更多」，点击进入书签页）；长按后卡片右上角会出现 ×，点击可从首页移除；无痕标签页的首页不显示最近浏览。",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }

            // 自定义主页 → 指定页面：输入网址
            var homeUrlText by remember(showHomeUrlDialog) { mutableStateOf(settings.homeCustomUrl) }
            AppGlassDialog(
                show = showHomeUrlDialog,
                title = "指定页面",
                backdrop = if (glass) backdrop else null,
                onDismissRequest = { showHomeUrlDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "启动应用、点击主页按钮、新建标签页时都会打开这个页面（无痕标签页除外）。请输入完整网址，例如 https://www.baidu.com",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    TextField(
                        value = homeUrlText,
                        onValueChange = { homeUrlText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = "网址",
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppDialogButton(
                            onClick = { showHomeUrlDialog = false },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = "取消", style = MiuixTheme.textStyles.button)
                        }
                        AppDialogButton(
                            onClick = {
                                val text = homeUrlText.trim()
                                if (text.isEmpty() || !looksLikeUrl(text)) {
                                    Toast.makeText(context, "请输入有效的网址", Toast.LENGTH_SHORT).show()
                                } else {
                                    settings.updateHomeCustomUrl(text)
                                    settings.updateHomeMode(HOME_MODE_CUSTOM)
                                    showHomeUrlDialog = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            role = top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Primary,
                        ) {
                            Text(text = "保存", style = MiuixTheme.textStyles.button)
                        }
                    }
                }
            }

            AppBottomSheet(
                show = showPermSheet,
                title = "网站权限管理",
                backdrop = if (glass) backdrop else null,
                onDismissRequest = { showPermSheet = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                    val permOptions = listOf("每次使用时询问", "总是允许", "总是拒绝")
                    listOf(
                        Triple("摄像头", settings.cameraPermission, settings::updateCameraPermission),
                        Triple("麦克风", settings.micPermission, settings::updateMicPermission),
                        Triple("定位", settings.locationPermission, settings::updateLocationPermission),
                        Triple("网站通知", settings.notificationPermission, settings::updateNotificationPermission),
                        Triple("剪贴板读写", settings.clipboardPermission, settings::updateClipboardPermission),
                        Triple("网站媒体发声", settings.mediaAutoplay, settings::updateMediaAutoplay),
                        Triple("网页重定向", settings.redirectPermission, settings::updateRedirectPermission),
                    ).forEach { (label, current, update) ->
                        AppDropdownPreference(
                            title = label,
                            items = permOptions,
                            selectedIndex = current.coerceIn(0, 2),
                            onSelectedIndexChange = { update(it) },
                            backdrop = if (glass) backdrop else null,
                            visuals = popupVisuals,
                            insideMargin = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
    }
}

/** 壁纸弹窗里的一行：标题统一 16sp、说明统一 12sp，右侧可放开关。 */
@Composable
private fun WallpaperDialogRow(
    title: String,
    onClick: () -> Unit,
    titleColor: Color = MiuixTheme.colorScheme.onSurface,
    summary: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 16.sp, color = titleColor)
            if (summary != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** 应用图标选择：四个预览并排，选中项带主题色描边和对勾。 */
@Composable
private fun AppIconPicker(selected: Int, onSelect: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
            text = "应用图标",
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "切换后在退出应用时更新桌面图标",
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            AppIconManager.ICONS.forEachIndexed { index, option ->
                val active = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(index) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .border(
                                width = if (active) 2.dp else 0.dp,
                                color = if (active) MiuixTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(18.dp),
                            )
                            .padding(3.dp)
                            .clip(RoundedCornerShape(15.dp)),
                    ) {
                        Image(
                            painter = painterResource(option.preview),
                            contentDescription = option.label,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (active) {
                            Icon(
                                imageVector = MiuixIcons.Basic.Check,
                                contentDescription = "已选中",
                                tint = MiuixTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = option.label,
                            fontSize = 13.sp,
                            color = if (active) {
                                MiuixTheme.colorScheme.primary
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun privacyEnhanceSummary(settings: AppSettings): String {
    val fp = AdBlock.let { listOf(it.fpCanvas, it.fpWebgl, it.fpAudio, it.fpFonts).count { on -> on } }
    val n = (if (settings.sendDnt) 1 else 0) + (if (settings.webrtcDisabled) 1 else 0) + (if (fp > 0) 1 else 0)
    return if (n == 0) "禁止跟踪请求 · 指纹保护 · 禁用 WebRTC" else "已开启 $n / 3 项 · 禁止跟踪请求 · 指纹保护 · 禁用 WebRTC"
}

/** AI 配置卡：服务商选择（自定义才手填地址）→ 填 Key 自动获取模型 → 模型竖排勾选，失败手填兜底。 */
@Composable
private fun AiConfigCard(backdrop: top.yukonga.miuix.kmp.blur.Backdrop?) {
    val context = LocalContext.current
    var providerId by remember { mutableStateOf(AiConfig.providerId(context)) }
    var customBase by remember { mutableStateOf(AiConfig.customBaseUrl(context)) }
    var aiKey by remember { mutableStateOf(AiConfig.apiKey(context)) }
    var aiModel by remember { mutableStateOf(AiConfig.model(context)) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var fetching by remember { mutableStateOf(false) }
    var fetchFailed by remember { mutableStateOf(false) }
    var manualModel by remember { mutableStateOf(false) }
    var showModels by remember { mutableStateOf(false) }
    var fetchTick by remember { mutableStateOf(0) }
    var fetchDelayMs by remember { mutableStateOf(0L) }

    val provider = AiConfig.PROVIDERS.firstOrNull { it.id == providerId }
    val effectiveBase = provider?.baseUrl ?: customBase.trim()

    fun persist(
        pid: String = providerId,
        custom: String = customBase,
        key: String = aiKey,
        model: String = aiModel,
    ) = AiConfig.save(context, pid, custom, key, model)

    // 旧配置迁移落盘：生效地址同步到 ai_base_url，Legado 侧直接读
    LaunchedEffect(Unit) { persist() }

    fun requestFetch(delayMs: Long) {
        if (effectiveBase.isBlank() || aiKey.isBlank()) return
        fetchDelayMs = delayMs
        fetchTick++
    }

    LaunchedEffect(fetchTick) {
        if (fetchTick == 0) return@LaunchedEffect
        if (fetchDelayMs > 0) delay(fetchDelayMs)
        val base = effectiveBase
        val key = aiKey
        if (base.isBlank() || key.isBlank()) return@LaunchedEffect
        fetching = true
        runCatching { AiConfig.fetchModels(base, key) }
            .onSuccess {
                models = it
                fetchFailed = false
                manualModel = false
            }
            .onFailure {
                models = emptyList()
                fetchFailed = true
                Toast.makeText(
                    context,
                    (it.message ?: "获取模型失败") + "，可手填模型名",
                    Toast.LENGTH_LONG,
                ).show()
            }
        fetching = false
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            AppDropdownPreference(
                backdrop = backdrop,
                title = "服务商",
                summary = provider?.baseUrl ?: "自定义接口地址",
                items = AiConfig.PROVIDERS.map { it.name } + "自定义",
                selectedIndex = AiConfig.PROVIDERS.indexOfFirst { it.id == providerId }
                    .takeIf { it >= 0 } ?: AiConfig.PROVIDERS.size,
                insideMargin = PaddingValues(0.dp),
                onSelectedIndexChange = { index ->
                    providerId = AiConfig.PROVIDERS.getOrNull(index)?.id ?: AiConfig.CUSTOM_ID
                    models = emptyList()
                    fetchFailed = false
                    persist(pid = providerId)
                    // 已填 Key 时选定服务商即自动获取模型
                    val base = AiConfig.PROVIDERS.getOrNull(index)?.baseUrl ?: customBase.trim()
                    if (base.isNotBlank() && aiKey.isNotBlank()) {
                        fetchDelayMs = 0L
                        fetchTick++
                    }
                },
            )
            if (provider == null) {
                Spacer(Modifier.height(10.dp))
                TextField(
                    value = customBase,
                    onValueChange = {
                        customBase = it
                        persist(custom = it)
                        if (it.isNotBlank() && aiKey.isNotBlank()) {
                            fetchDelayMs = 900L
                            fetchTick++
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "接口地址 baseURL（如 https://api.example.com/v1）",
                    singleLine = true,
                )
            }
            Spacer(Modifier.height(10.dp))
            TextField(
                value = aiKey,
                onValueChange = {
                    aiKey = it
                    persist(key = it)
                    // 填完 Key（停顿防抖）自动获取模型列表
                    if (it.isNotBlank() && effectiveBase.isNotBlank()) {
                        fetchDelayMs = 900L
                        fetchTick++
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = "API Key（只存本机）",
                singleLine = true,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            )
            Spacer(Modifier.height(10.dp))
            when {
                fetching -> Text(
                    text = "正在获取模型列表…",
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                models.isNotEmpty() && !manualModel -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showModels = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "模型",
                                fontSize = 16.sp,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = aiModel.ifBlank { "已获取 ${models.size} 个模型，点选一个" },
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Text(
                            text = "›",
                            fontSize = 18.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        AppTextButton(
                            text = "重新获取",
                            onClick = { requestFetch(0L) },
                            inPage = true,
                        )
                        Spacer(Modifier.width(8.dp))
                        AppTextButton(
                            text = "手填模型名",
                            onClick = { manualModel = true },
                            inPage = true,
                        )
                    }
                }
                else -> {
                    TextField(
                        value = aiModel,
                        onValueChange = {
                            aiModel = it
                            persist(model = it)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = if (fetchFailed) {
                            "模型名（获取失败，手填兜底）"
                        } else {
                            "模型名（填 Key 后自动获取可选，也可手填）"
                        },
                        singleLine = true,
                    )
                    if (aiKey.isNotBlank() && effectiveBase.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            AppTextButton(
                                text = if (models.isNotEmpty()) "改回选择模型" else "获取模型列表",
                                onClick = {
                                    if (models.isNotEmpty()) manualModel = false else requestFetch(0L)
                                },
                                inPage = true,
                            )
                        }
                    }
                }
            }
        }
    }

    // 模型竖排勾选弹窗（§4.3）：长列表带搜索、封顶滚动，行尾主色对勾
    var modelQuery by remember(showModels) { mutableStateOf("") }
    AppGlassDialog(
        show = showModels,
        title = "选择模型",
        backdrop = backdrop,
        onDismissRequest = { showModels = false },
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (models.size > 12) {
                TextField(
                    value = modelQuery,
                    onValueChange = { modelQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "搜索模型",
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
            }
            val shown = if (modelQuery.isBlank()) {
                models
            } else {
                models.filter { it.contains(modelQuery.trim(), ignoreCase = true) }
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(shown) { model ->
                    val selected = model == aiModel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clickable {
                                aiModel = model
                                persist(model = model)
                                showModels = false
                            }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = model,
                            fontSize = 16.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            color = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Text(
                                text = "✓",
                                fontSize = 18.sp,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, summary: String, onClick: () -> Unit) {
    ArrowPreference(
        title = title,
        summary = summary,
        onClick = onClick,
    )
}

@Composable
internal fun webViewVersion(): String? {
    val context = LocalContext.current
    return remember(context) {
        runCatching { WebViewCompat.getCurrentWebViewPackage(context)?.versionName }.getOrNull()
    }
}

private fun uaSummary(ua: String): String = when {
    ua.isBlank() -> "跟随系统"
    ua == DESKTOP_UA -> "桌面 Chrome"
    else -> ua.take(48) + if (ua.length > 48) "…" else ""
}

@Composable
private fun EpubEngineSheet(
    show: Boolean,
    current: Int,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    AppBottomSheet(
        show = show,
        title = "epub 引擎",
        backdrop = backdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
            listOf(
                EPUB_ENGINE_FOLIATE to "foliate（默认）",
                EPUB_ENGINE_LEGADO to "Legado（兜底）",
            ).forEach { (engine, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(engine) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        fontSize = 16.sp,
                        color = if (engine == current) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (engine == current) {
                        Icon(
                            imageVector = MiuixIcons.Basic.Check,
                            contentDescription = "已选中",
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            Text(
                text = "foliate 排版与分页更强，打开失败会自动回退 Legado；MOBI/AZW3/FB2/CBZ 恒用 foliate。",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun SearchSheet(
    show: Boolean,
    current: Int,
    custom: String,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
    onCustom: (String) -> Unit,
) {
    var text by remember(show) { mutableStateOf(custom) }
    AppBottomSheet(
        show = show,
        title = "搜索引擎",
        backdrop = backdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
            SEARCH_ENGINES.forEachIndexed { index, engine ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(index) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = rememberSearchIcon(engine.iconUrl)
                    if (icon != null) {
                        Image(
                            bitmap = icon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = engine.name,
                        fontSize = 16.sp,
                        color = if (index == current) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (index == current) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = MiuixIcons.Basic.Check,
                            contentDescription = "已选中",
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = "自定义（用 %s 代表关键词）",
                singleLine = true,
            )
            Spacer(Modifier.height(14.dp))
            AppTextButton(
                text = "使用自定义",
                onClick = { onCustom(text) },
                modifier = Modifier.fillMaxWidth(),
                primary = true,
            )
        }
    }
}

private fun homeContentSummary(settings: AppSettings): String {
    val shown = buildList {
        if (settings.homeShowFavorites) add("收藏${settings.homeFavRows}行")
        if (settings.homeShowPrivacy) add("隐私报告")
        if (settings.homeShowRecent) add("最近浏览")
        if (settings.homeShowDownloads) add("下载项")
    }
    val mode = when (settings.homeMode) {
        HOME_MODE_NEW_TAB -> "主页按钮：新建标签页 · "
        HOME_MODE_CUSTOM -> "指定页面 · "
        else -> ""
    }
    return mode + if (shown.isEmpty()) (if (settings.homeShowLogo) "首页只显示标志" else "首页无内容") else shown.joinToString(" · ")
}
