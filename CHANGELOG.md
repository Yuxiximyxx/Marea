# Changelog

发版时在对应版本下追加条目；GitHub Release 正文读取本文件该版本小节。

## [1.14.0] - 2027-01-02

### doc/docx 查看器

- 新增 Word 文档查看：.docx 用 docx-preview（Apache-2.0）离线渲染，旧版 .doc 文本提取兜底。
- 入口统一：书架「添加本地」可导入 doc/docx 并落架，点开进文档阅读页；浏览器打开文件、下载列表、系统文件管理器「打开方式」同样可达。
- 界面与 epub 阅读页统一：沉浸全屏、菜单默认隐藏、点按正文切换玻璃顶栏/底栏、页脚标题与百分比、进度滑块跳转、进度回写书架；深浅跟随系统。
- 文档字节经 AssetLoader 流入 WebView，外网请求拦截断网；私密书仍走 Legado 私密闸门（纯文本兜底），不绕过本地密码。

## [1.13.7] - 2026-12-31

### foliate 阅读页六项补齐

- 翻页动画补仿真卷页与覆盖（点击与手势跟手），与滑动/滚动/渐变/无动画并列。
- 滚动翻页沉浸：正文背景延伸至状态栏与导航栏，系统栏图标明暗跟随阅读主题。
- 选词生成替换规则：长按选中文字点「替换」，直接写入 Legado 同一规则库并即时净化当前章节。
- 图片间距可调（0–48px）；字体支持自定义本地字体（ttf/otf/woff2，与 Legado 共用字体目录）。
- 字体默认跟随系统。

## [1.13.6] - 2026-12-31

### foliate 阅读页整改（对齐 Legado）

- 菜单按钮去重：底部主面板统一搜索/目录/书签/朗读/设置，顶栏不再重复目录与设置。
- 设置面板对齐 Legado 三页签：字号、背景预设、翻页动画、行距段距、左右/上下边距、字体、屏幕亮度、替换净化。
- 补充 epub 阅读器功能：书签、笔记、朗读、历史回退、双栏分栏等；全部组件玻璃材质与 Legado 阅读页一致。

## [1.13.5] - 2026-12-31

### foliate 正文空白第二轮修复

- 无头 Chromium 截图复现定位：章节 iframe 初始 about:blank 的 load 事件抢先触发，分页器拿空文档布局；现忽略初始空文档 load，等 srcdoc 真正提交后再布局，固定版式同改。
- epub 解析层同步展开 XHTML 自闭合非空标签，畸形 XHTML 回退 HTML 解析时不再吞正文。
- 深色下正文被书内硬编码颜色/系统强制反色盖成黑底黑字：剥离内联颜色、提高注入样式优先级、禁用 WebView 算法深色。
- 拦截回调放行 about:/blob:/data: 伪协议交 WebView 原生处理，外网仍断网；分页器嵌套 CSS 改平铺选择器兼容旧 WebView。

## [1.13.4] - 2026-12-31

### foliate 正文不显示修复与菜单默认隐藏

- 修复 epub 正文仍空白：epub 章节是 XHTML，XML 序列化出的自闭合标签（`<title/>`、`<div/>` 等）经 srcdoc 按 HTML5 解析时会吞掉后续正文。章节注入前先把 XHTML 转成标准 HTML（显式闭合标签 + doctype），固定版式书同改；书内脚本继续被 CSP 与 sandbox 双封。
- 阅读菜单默认隐藏，点按屏幕中间唤出，点空白或返回键收起，对齐 Legado txt 阅读页。
- 界面继续对齐 Legado：背景/文字色取当前阅读样式，行距按 Legado 设置换算，页边距单位修正（无单位曾让分页高度塌陷），上一章/下一章改为按章跳转，进度条支持拖动，点按翻页分区在多页章节下也准确。

## [1.13.3] - 2026-12-31

### foliate 白屏修复与阅读页风格对齐

- 修复书架打开 epub 进 foliate 后白屏：部分 Android WebView 会拦截 iframe 导航到宿主创建的 blob: 章节地址，load 事件永不触发。章节改为在壳页取文本后经 srcdoc 注入，图片/样式/字体等 blob 子资源仍可解析，书内脚本继续被 CSP 与 sandbox 双封；首章 15 秒未加载会自动回退 Legado，不再停在白屏。
- foliate 阅读页对齐 Legado txt 阅读页：直接读取 Legado 当前阅读配置的夜间判定、背景/文字色、字号与行距；顶栏改为玻璃圆钮 + 标题胶囊，底部改为玻璃面板（进度条 + 搜索/目录/设置），左下章节、右下百分比角标常驻。
- 阅读设置收进底部面板：字号、净化开关、替换规则入口；搜索可定位首个匹配。

## [1.13.2] - 2026-12-31

### 书架 epub 走 foliate 引擎

- 书架「添加本地」导入的 epub 打开时按设置「epub 引擎」路由：foliate 默认走新引擎（带净化开关与规则入口），切到 Legado 则走原阅读器；MOBI / AZW3 / FB2 / CBZ 同样从书架直达 foliate。txt 与网文不变，私密书仍先过 Legado 私密闸门。
- 进度互通：foliate 阅读进度回写书架（最近阅读排序、章节位置近似映射），书架已有 Legado 进度而 foliate 无记录时按比例定位。
- 系统文件管理器「打开方式」新增 Marea：epub / MOBI / AZW3 / FB2 / CBZ 可直接用 Marea 打开，epub 同样按引擎设置路由。

## [1.13.1] - 2026-12-31

### epub 净化规则

- foliate epub 引擎接入替换净化：复用 Legado 阅读器同一份规则库，已启用的正文规则在章节渲染前作用于文本节点，不破坏排版结构与阅读进度定位。
- 阅读页顶栏新增「净化」开关（默认开、记住选择）与「规则」入口，直达现有规则管理页；改完规则返回即刷新生效。@js: 类规则暂不支持，会自动跳过。

## [1.13.0] - 2026-12-31

### epub 引擎强化

- 新增 foliate-js 渲染引擎（默认），epub 排版分页字体目录全面提升；设置「功能 → epub 引擎」可切回 Legado 兜底，打开失败自动回退。
- MOBI / AZW3 / FB2 / CBZ 一并开放。

## [1.12.0] - 2026-12-31

### 系统自动填充

- 网页登录框接入系统 Autofill：由系统选定的密码管理器（如 Monica / Keyguard）填充与保存，Marea 本身不保存任何密码。设置「隐私与安全 → 系统自动填充」可开关，默认开启；无痕标签不会触发填充。
- WebView 附着时切换为 Activity 上下文并标注 importantForAutofill；页面加载后给登录表单补 autocomplete 标注（用户名 / 邮箱 / 当前密码 / 新密码），站点没写或写了 autocomplete=off 也能被管理器识别。

## [1.11.0] - 2026-12-30

### AI 配置新增腾讯 TokenHub

- 设置「AI 配置」服务商列表新增「腾讯 TokenHub」（OpenAI 兼容，https://tokenhub.tencentmaas.com/v1），排在首位。选它后填入 TokenHub API Key（控制台「平台管理 → API Key 管理」创建），自动拉 /models 模型列表点选。
- 推荐模型：kimi-k3.1-pro、glm-5.4（长上下文适合阅读问答/摘要）；新人免费包每个模型 100 万 Tokens，后付费未开，免费额度用完自动停、不会扣费。

## [1.10.0] - 2026-12-16

### AI 配置改选择式

- 设置「AI 配置」接口地址不再手填：常用服务商竖排勾选（DeepSeek、OpenAI、通义千问、Kimi、智谱、硅基流动、OpenRouter），选「自定义」才出现手填 baseURL。
- 选定服务商后只填 API Key，填完自动调该服务商 /models 获取模型列表，模型改竖排勾选选择（长列表带搜索）；获取失败玻璃 Toast 提示并可手填模型名兜底，也可重新获取。
- 旧配置迁移：旧 baseURL 匹配已知服务商自动选中对应项，否则落自定义并保留原值；Key 仍只存本机、不进日志。

## [1.8.37] - 2026-12-08

### 底栏菜单新增「全屏模式」开关

- 落位：不进设置页，加在底栏「更多」菜单面板的网格里（新装时紧挨「桌面版」；已装用户升级后自动插到「桌面版」之后，自定义排序数据不丢）。与「桌面版」一样是带开关态的菜单项：开启时图标变主色，一眼可见。
- 行为：打开 → 菜单收起、底部悬浮栏隐藏，浏览区全幅（顶栏留白同步收起）；关闭 → 悬浮栏立即恢复常显。状态落盘，重启 App 保持；全屏只对浏览页生效，首页底栏保持常显。
- 召回（全屏开着、栏隐藏时进菜单关掉它的通道，共三条）：① 向上滚动约 120px，底栏临时唤出；② 曾向下滚过的页面回到顶部时自动唤出；③ 在页面顶部继续下拉（约 1/3 的下拉刷新距离）即唤出——不可滚动的短页没有滚动手势，靠这条召回，不会被锁在全屏里。唤出的底栏再向下滚动或在栏上下滑即重新收起。
- 底栏原有的随滚动自动隐藏 / 手势收起行为不变；1.8.36 恢复的网页全幅形态未动（没有再给 WebView 加底部让位）。

## [1.8.36] - 2026-12-08

### 撤除网页视口底部让位，悬浮栏恢复浮在网页之上

- 1.8.34 给 WebView 视口加的底部让位（扣导航条 inset + 74dp、网页整体顶到悬浮栏上方）整套撤除：网页恢复全幅延伸到悬浮底栏之下，栏重新浮在网页之上，栏后不再露出一条根表面色实带（该实带就是本版要修的「底栏后面一层实色背景」）。
- 已知取舍：滚到底时最后的内容会落在半透明栏体之下、隐约可见，需要点按时靠底栏随滚动自动隐藏或下滑手势收起够着；不再用视口让位换全可见。
- 顶栏侧的状态栏留白弹簧、首页布局、底栏的悬浮呈现与自动隐藏均未改动；采样链（底栏取样源与网页态不采集 WebView 的口径）本版未动。

## [1.8.35] - 2026-12-07

### Legado 阅读器并入正式线

- 实验线（exp/legado-reader，止于 exp.19）的 Legado 本地 TXT 阅读栈自本版起并入正式线，成为正式阅读器：书架、阅读器、目录规则、全文搜索、WebDAV 同步、普通 / 隐私双空间分架与 exp 线完全一致，四处 txt 入口（书架点书、下载列表、浏览器菜单「打开文件」、外部 VIEW text/plain）照 exp 线接法进 Legado；自研 TxtReader 保留代码作回退，不再接入口。
- **数据原样沿用**：并入后仍用同一套存储——Room 数据库 `legado.db`（version 134，含 space 空间列）与 DataStore `settings`（web_dav_* 普通 / 隐私双份配置键、空间键 marea_legado_space）。从 exp.19 覆盖升级上来的书架、阅读进度与 WebDAV 配置直接读回，不做迁移、不另起炉灶；自研阅读器的旧偏好数据原地保留、不删（回退通道要用）。versionCode 294 大于 exp.19 的 293，实验线用户可直接覆盖安装。
- exp.19 的隐私模式退出修复（MareaSpace 隐私会话登记 + 世代守卫，退出即收口全部 Legado 隐私会话）随代码一并入线，正式线同病就此解决。
- 浏览器侧定版未动：下载呈现全链、1.8.34 的网页视口底部留白与下载面板悬浮玻璃卡、隐私隔离、链接分发均保持正式线现状；隐私设置页保持 exp.18 的无玻璃采样结构。
- 许可：本版包含 Legado 的 GPL-3.0 代码（移植文件保留其原许可证头，全文见 legado/LICENSE 与仓库 NOTICE）。
- 关于页清理：删掉「交流与反馈」整节（上游 rosenii 的 Telegram 频道 / 交流群，不是本项目的渠道），相关常量与跳转辅助一并清除；关于页其余内容未动。

## [1.8.34] - 2026-12-07

### 网页底部不再被悬浮底栏遮挡

- 悬浮底栏显示时，WebView 视口底部让出「导航条 inset + 距底 16dp + 栏高 58dp」的高度（与顶部状态栏留白同一套弹簧动画、布局阶段读取）：可滚动页面滑到最底也能看见、点到最后的内容；不可滚动的短页面内容整体顶到栏上方，不再被盖住一截。
- 底栏随滚动收起时留白同步回零，网页恢复全幅；底栏的悬浮呈现、自动隐藏与首页布局均未改动。

### 外部下载面板改悬浮玻璃卡

- 下载确认面板本体由贴底通栏实色面改为四周留距的悬浮卡片（左右 16dp、底部导航条 inset + 16dp、四角全圆角）。
- 质感按规范 §9.6 走非采样玻璃：背景是别家应用画面、本窗采不到样，用磨砂渐变填充 + 高光描边 + 阴影拉开反差（配色与底栏无采样回退同一套），不冒充折射玻璃；近不透明保证文字清晰。
- 呈现链路（ExternalLinkActivity 半透明入口 + 本 Activity 覆盖呈现）、探测与直接下载兜底、按钮口径零改动。

## [1.8.33] - 2026-12-07

### 布局规范对齐（《软件标准布局规范》逐项核查）

- 悬浮底栏：距屏幕两侧、距底（导航条 inset 之上）由 8dp 改为 16dp；栏内图标按钮触控区由 44dp 补到 48dp（图标本体尺寸不变）。
- 设置类页面（设置 / 广告拦截 / Cookie / 链接分发 / 脚本扩展 / 隐私模式 / 隐私增强 / 关于 / 下载）：分组卡片左右边距 12dp → 16dp，分组标题左缩进与卡内文字对齐（32dp）、与上方间距 16dp / 与下方卡片 8dp；列表项卡片内边距 14dp → 16dp。
- 核查达标未动：主界面与阅读页沉浸（系统栏透明、内容按 insets 让位）、各子页底部留白（导航 inset + 24dp 起）、下载确认面板双按钮等宽 + 12dp 间距、玻璃只用于悬浮层且采样源不含玻璃层本身。
- 版本号口径：自本版起弃用 fork 后缀，改用语义版本号（1.8.33），versionCode 照旧递增（281），可直接覆盖安装。

## [1.8.28-fork.32] - 2026-11-12

### 链接分发：送出意图补 BROWSABLE + 失败留痕

- 分发规则送出的 VIEW 意图补上 `CATEGORY_BROWSABLE`，与浏览器点外链时的意图构造一致：此前起点读书（QDReader）收到 Marea 送出的意图后只落到自带浏览器网页、同链接在其他浏览器里点却能直达书籍详情页，差别即在此标记；补齐后待真机验证规则能否直达详情页。
- 分发失败不再静默：LinkDispatch 送出异常时在诊断日志记规则名、最终地址与异常信息，LinkRouter 的 CLICK 送出失败也留一行（此前只有 DOWNLOAD 失败有日志）。
## [1.8.28-exp.19] - 2026-12-03

Legado 阅读器整体移植实验线第十九版：修隐私模式退出不彻底——退出后隐私阅读器残留在多任务里、点回去还能继续看隐私书（隐私泄漏级）。真机现象：隐私模式下在阅读器里切后台，自动退出触发、回浏览器见「已退出隐私模式」提示；但多任务界面里仍是隐私模式的阅读器，从多任务进去仍停在隐私阅读页，只有从桌面图标进才是普通模式首页。

- 根因：PrivacyMode.exit() 只翻浏览器侧的进程级标志，BrowserScreen 观察到后切标签空间 + 弹 toast，仅此而已；Legado 侧的书架 / 阅读 Activity（ui.main.MainActivity、LegadoReaderHostActivity）只认 Legado 侧的 MareaSpace、完全不观察该标志，退出时没有任何人结束它们。桌面图标进是普通首页，是因为浏览器 MainActivity 为 singleTask、被桌面拉起时系统顺带清掉了压在它上面的 Legado Activity；多任务进只是把原任务原样带回前台，阅读器还活着。
- 第一道（退出即收口）：MareaSpace 新增隐私会话登记表——以隐私空间展示内容的 Activity 创建时登记并领世代号；PrivacyMode.exit() 在翻标志后调用 MareaSpace.closePrivateSessions()：世代号 +1 作废全部旧登记，并逐个结束在册 Activity（自身成任务根的用 finishAndRemoveTask 连任务一起摘掉，保证多任务里不再出现隐私阅读器；任务内的普通压栈用 finish，落回已切回普通空间的浏览器首页）。Legado MainActivity 在空间应用点（applyMareaSpaceFrom，覆盖 onCreate/onNewIntent/onResume）同步登记状态，切回普通空间的实例自动注销；LegadoReaderHostActivity 按会话空间（extra 优先、无 extra 回落当前空间）在 onCreate 登记、onDestroy 注销。
- 第二道（兜底守卫）：两个宿主 Activity 各加世代守卫——LegadoReaderHostActivity 在 onStart/onResume 及导入完成上屏前校验世代号，已作废立即 finish、绝不渲染隐私内容；Legado MainActivity 在 onResume 最前面校验（排在空间重申之前，防止按旧 intent 把隐私空间重新申回），已作废立即 finish。堵住登记遗漏、收口竞态等其他复活路径。
- 红线未动：普通模式阅读与书架行为、空间分架与 WebDAV、数据库、浏览器侧标签空间切换与 toast 口径均未动；无 extra 外部入口按持久化空间回落的既有口径（exp.10）不受影响（世代号仅进程内有效）。
- 包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.18] - 2026-11-13

Legado 阅读器整体移植实验线第十八版：隐私设置页原生崩溃的二分修复 + 墓碑取证补强。exp.17 真机打开「隐私模式」设置页（设置 → 隐私与安全 → 隐私模式），页面三块内容全部组合完成、无任何点击，约 0.7~1.1 秒后进程 CRASH_NATIVE——墓碑实锤 SIGSEGV / SEGV_ACCERR、crash_detail 标注「stack pointer is close to top of stack; likely stack overflow」，原生深递归把栈打爆，3 次复现 100% 必崩；Java 层无涉（last_crash 为空、页面自 fork.9 起零 WebView/Profile 原生接触、页面代码自 fork.12 未变）。本版按二分法隔离嫌疑最大的本页自引用 backdrop 采样链，并补上墓碑取证短板，红线（隐私进入/退出/空间逻辑、Legado 侧、数据库）未动。

- 隐私设置页去玻璃化（只动 PrivacySettingsScreen 一页）：撤掉双 backdrop 采样链——不再创建 miuix rememberLayerBackdrop 与 Kyant rememberKyantBackdrop，内容层 Column 摘除 .layerBackdrop / .kyantLayerBackdrop 两个录制修饰，整页移除 CompositionLocalProvider(LocalLiquidBackdrop provides ...) 注入（子组件回落默认 null、走实色材质）；顶栏由 PageGlassTopBar 换普通 Miuix TopAppBar（同为大标题折叠栏、沿用原 scrollBehavior），返回键 LiquidGlassBackButton 传 null backdrop；清除口令确认弹窗 AppGlassDialog 传 null backdrop。页面功能与文案一字未动（状态卡、口令设置/修改/清除、隔离范围说明、弹窗文案全保留）；blurEnabled 入参保留签名兼容、页内不再据此启用采样。其他页面、glasskit、浏览器玻璃一律未动——若真机打开本页不再崩，后续再逐项回加定位真凶。
- 存活探针加密：本页原有 +2.5s 探针之外补 +0.5s / +1.5s 两条同款纯日志探针（LaunchedEffect + delay + Diag），把既往死亡时间窗（0.7~1.1 秒）夹得更准，便于下一轮取证对时。
- 墓碑取证补强（Diag 原文转存）：dumpLatestNativeTombstone 的截断上限由 64KB 提到 2MB，注释与 diag 指针行文案同步。exp.17 那次的墓碑恰被 64KB 截在崩溃线程递归帧之前、拿不到确切函数名；2MB 足以整段容纳墓碑（含全部线程回溯），下次再现可直接定点。

## [1.8.28-exp.17] - 2026-11-13

Legado 阅读器整体移植实验线第十七版：拆 Legado 初次进入引导 + 拆 Legado 自带的更新弹窗与更新检测（查的是 Legado 上游、与 Marea 无关）。Marea 自己的更新检查（app 模块 UpdateChecker、设置 → 关于 → 检查更新，查 Yuxiximyxx/Marea 自仓）原样保留、未动。

- 拆引导：删除 WelcomeActivity 及其承载的 feature/onboarding 引导流（4 文件：RouteScreen / Screen / ViewModel / Contract）与两处 AndroidManifest 登记；Legado MainActivity 删 checkStartupRoute 首启路由，进书架不再被引导页拦截、首进直达书架。引导流只读写既有设置项（WebDAV / 口令 / 书夹目录 / 主题）与 LocalConfig.privacyPolicyOk 标志位，不负责任何默认数据初始化——DefaultData 默认数据初始化在 App 启动路径上（DefaultData.upVersion()），未动、照常。LocalConfig.isFirstOpenApp（仅服务于该路由的自清标志）一并摘除；其 Koin 注册 viewModelOf(::OnboardingViewModel) 同步摘除（唯一消费方就是引导流）。
- 同类首启引导全量盘点结论：书架页 / 阅读页无其他「初次进入才显示」的引导覆盖层（书架、书籍详情里的「引导」字样均是私密密码未设时的跳转文案，属功能流程不是引导）；LocalConfig 的 needUp*Help 系列标志无任何消费方（既存死标志，未动）；主题设置页的「重构提示」卡是设置页内可关的常驻提示、非首启引导，未动；书架无书时的空态文案属正常空态，未动。
- 拆更新：删除 help/update 的 AppUpdate / AppUpdateGitHub / AppReleaseInfo 本体与 ui/about/UpdateDialog（及 dialog_update 布局）；删除 MainActivity 的启动自动检测（checkUpdateOnStart + ProcessStartupUpdateCheckGate 门）与版本更新日志弹窗路径——upVersion() 只保留 LocalConfig.versionCode 版本戳维护（DefaultData 靠它判断按版本导入默认数据），不再联网取日志、不再弹窗。About 页（Material 与 Miuix 两套）摘除检查更新入口、CheckingUpdate 弹窗与 UpdateSheet 结果页，AboutViewModel / AboutContract 同步摘除 CheckUpdate / StartDownload 意图与副作用、Update sheet/dialog 状态；MainNavGraph 的 About 副作用分发同步摘除下载分支。
- 更新专属设置项摘除：OtherSettings 的 updateToVariant / autoCheckUpdateOnStart 两字段与 PreferKey 两键、FeatureSettingsRepositories 读写映射、AppConfig / OtherConfig 委托 getter、OtherConfig 页的「更新渠道」下拉与「启动时自动检查更新」开关（Contract / ViewModel / Screen 三件套）一并摘除；设置存储为键值映射，摘键不影响其余设置与旧数据兼容。AppVariant 枚举因 AppConst.appInfo 仍在用（构建变体标识、与更新检查无关），从 AppReleaseInfo.kt 迁出至 constant 包独立保留。
- DI 自查（exp.15 审计法）：与 exp.16 的 Koin 定义集合差集恰为 {OnboardingViewModel} 一条，其唯一消费链已同批删除；全仓 41 个 koinViewModel 调用点类型逐个比对定义集合、缺失为零；123 个已注册类型的构造参数逐项可解析（3 处脚本疑点经手核均为解析器假象：手动 lambda 传 Clock.System、factory { } 裸块注册、路由参数注入）。
- 红线未动：阅读主链、空间分架、WebDAV、glasskit / 沉浸、数据库与迁移、app 模块代码（仅按任务书摘除 app 清单里已删 WelcomeActivity 的主题登记一行）。

## [1.8.28-exp.16] - 2026-11-13

Legado 阅读器整体移植实验线第十六版：修隐私模式被应用内跳转误退。隐私模式下从下载列表打开 txt（或从浏览器进 Legado 书架）会直接退出隐私模式、返回浏览器后标签 / 下载 / 书签全被切回普通空间——书本身是按隐私空间正确导入落架的，坏的是浏览器侧隐私会话被误杀。

- 根因：浏览器 MainActivity 的 onStop 无条件调用 PrivacyMode.exit()（原口径「切后台 / 锁屏自动退回普通模式」），但应用内任何不透明 Activity 被拉到前台时 MainActivity 同样走 onStop——打开 LegadoReaderHostActivity 读 txt、进 Legado 书架都会中招。
- 修法：自动退出触发点从 MainActivity.onStop 挪到进程级后台判定——MainActivity.onCreate 以 companion 标志守护只注册一次 ProcessLifecycleOwner 的 DefaultLifecycleObserver，ON_STOP（全应用无 started 状态的 Activity 时才派发）时才 PrivacyMode.exit() 并落一条 Diag（process background）。应用内跳转时新页先 start、旧页后 stop，started 计数不归零、不会误触；真切后台 / 锁屏全部 Activity stop，照样退出，符合原口径。为此给 app 模块新增 androidx.lifecycle:lifecycle-process 依赖（版本与仓内 lifecycle 对齐）。
- MainActivity.onStop 只移除 PrivacyMode.exit() 一句，同方法内的图标切换延迟生效（AppIconManager）原样未动；其余 exit() 调用点（隐私设置页手动退出 / 清除口令、地址栏口令回调、浏览器菜单「退出隐私模式」）都是用户主动操作，未动；Legado 侧空间逻辑（MareaSpace / applySpace / 各入口 extra）未动。

## [1.8.28-exp.15] - 2026-11-13

Legado 阅读器整体移植实验线第十五版：紧急热修——exp.11 砍功能时在 legado 的 di/appModule.kt 里误删了仍被活代码依赖的 Koin 注册，Koin 是运行时反射解析、编译查不出，exp.11–14 一直带着；exp.13 真机开书即崩 NoDefinitionFoundException。本版把误删的注册全部恢复，只加注册行、不动任何其他代码：

- singleOf(::AiCastAssignUseCase)、singleOf(::AiSceneAssignUseCase)：ReadBookViewModel 构造函数仍声明这两个参数，其依赖 AiProfileGateway / AiTextGateway 在 appModule 里都有定义，恢复后可完整解析。
- viewModelOf(::ReaderSessionViewModel)：MainNavGraph 与 LegadoReaderHost 的阅读入口仍在 koinViewModel<ReaderSessionViewModel>()。
- ReadBookViewModel 注册：exp.11 同批删掉的还有它的显式 viewModel { } 注册块（该块当年传的多个参数对应的用例已在 exp.11–14 删除、无法原样恢复）；现行构造函数经逐项核对、30 个参数全部有现存定义（Application 由 androidContext 提供），以显式 viewModel { } 块按现行参数表恢复（viewModelOf 的构造引用上限 15 个参数、装不下它，这也是 exp.10 当年用显式块的原因）。它正是开书入口第一个被解析的 VM，是本次崩溃的第一缺失点。
- viewModelOf(::BookInfoEditViewModel)：同批误删，书籍信息编辑页（MainRouteBookInfoEdit，MainNavGraph 与 LegadoReaderHost 两处入口）仍在 koinViewModel 解析它，构造函数只有 Application + BookRepository；不修则打开书籍信息编辑同样崩，本版一并恢复。

- 自查（发版前已做）：exp.10 与本版 appModule 的定义集合差集共 66 个类型，逐个核对——类文件已随功能删除的 60 个不可能被解析；类还在的里面，IdentifyBookCharactersUseCase 只剩文档注释引用、AiChatGenerationUseCase 类已删除且 AiToolAwareGenerationUseCase 构造函数并不依赖它、MultiRoleRuleViewModel 类已删除，均属死簇不恢复；全仓 koinViewModel<T> 调用点逐个比对定义集合，缺失已清零；现行全部已注册类型的构造函数参数逐项比对定义集合，无其他未解析项。
- 数据库、空间分架、WebDAV、glasskit/沉浸、阅读主链均未动。发版前照例过 materialkolor 全引用闭合门禁并做关键类抽查。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.14] - 2026-11-13

Legado 阅读器整体移植实验线第十四版：去 MD3 长尾片收尾 + 清 exp.11 遗留死代码，行为与回调不变。

- 全仓终盘点（legado 模块及 app 侧 Legado 相关面，口径：真实组件符号，排除 @OptIn 注解与主题层类型）：含 material3 组件 import 的文件由 exp.13 结束时的 81 个 / 组件 import 233 行，降至 14 个文件 / 41 行，且全部为本条逐项点名的保留项（见「点名保留」）。
- A 类清扫（长尾组件换 Miuix 或已收敛 App* 组件）：共享组件层双引擎分支全删只留 Miuix——进度指示三件、AppSearchBar、AppFloatingActionButton 与其菜单、SelectionBottomBar、AppNavigationBar、ListScaffold/RuleListScaffold（Snackbar 换 Miuix 同名实现、FAB 显形动画改 AnimatedVisibility、ScreenOffset/ScaffoldDefaults 换等值常量）；页面层——书籍详情（顶栏与「开始阅读」FAB 只留 Miuix 分支）、书籍信息编辑与替换规则编辑的下拉框（ExposedDropdownMenuBox 摘除，改 Box+RoundDropdownMenu+尾部旋转箭头，字段点按展开靠覆盖层转发）、目录页、阅读记录、搜索内容（历史行改手工 Row、结果卡换 NormalCard）、导入本地/远程、关于/崩溃报告、ShelDelete/GroupManage 等的 Icon/Text/Button/Card/Divider/Checkbox 与 Snackbar 类型统一迁移；MainScreen 宽屏导航轨只留 Miuix 分支；MainNavGraph 其余 18 个入口（目录/详情/编辑/替换/导入/记录/搜索/规则/书签/关于/主页等）补齐 MiuixSurface 呈现环境；dialog 家族的 AssistChip 换 NormalCard 芯片、CustomTipDialog 输入框换 Miuix TextField（占位符光标插入与校验逻辑不变）；SeriesIconButton 的 MD3 令牌（触控尺寸/图标尺寸/圆角/ripple）换等值实现（48dp、24dp、全圆角、LocalIndication）。
- C 类死代码（exp.11 遗留、入口已断）：主页模块 ui/main/homepage 整模块删除（书源已砍后内容无从供给、主页 tab 现只剩本地仪表盘卡片这一活功能，仪表盘本体与阅读目标/记录卡保留）；AI 领域层删除聊天网关与仓库、文本工厂/净化/章节摘要用例、翻译设置页整链（失效的「AI 章节翻译」设置行摘除）；漫画 ui/book/manga 整删（书源已砍后仅有的两个入口都要求非本地书籍、已无活入口；数据层 repository/gateway 与封面管线纠缠部分保留未动）；tools/__pycache__ 的 .pyc 移除并补 .gitignore。
- C 类保留点名：书架「AI 自动分组」是唯一活着的 AI 消费点，其依赖最小集合保留——AiProfile/AiText 网关与 data/repository/ai 协议层、AiModels、AiArtifact 网关、AiTaskManager、IdentifyBookCharactersUseCase 及其 AiToolAware 工具链、TranslateChapterUseCase、RefineSpeechWithAiUseCase 与朗读 cast 残层用例（cast 残层不在本片范围）；readAloud* 字段保留——MainRouteReadBook.readAloud 在 MainNavGraph 有真实读点，ReadBookUiState 的 readAloud* 字段仍由 ReadBookViewModel 在状态构建时从 ReadBookConfig 写入，清除需动阅读状态构建、零收益有风险；词典保留（阅读页选词查词 DictSheet 在用，仅做组件清扫）；漫画数据层与 MangaPreviewCache/MangaImageFileOwner（被活封面管线引用）保留。
- 点名保留 MD3（B 类，宁留勿伤，逐个说明）：①脚手架 AppScaffold 的 material 分支——与 Miuix 分支逐行同构、与 exp.9/10 沉浸收口（alwaysDrawBehindBars 的 padding 交接）强耦合，收敛它等于把双引擎脚手架统一成单一引擎，属结构工程而非组件替换，本片不动；②底部弹层 AppModalBottomSheet 容器本体——exp.7 独立窗口材质定版面，容器不动（内部普通控件已随各片换完）；③玻璃顶栏家族 GlassTopAppBar/GlassMediumFlexibleTopAppBar 与 TopBarButton、MiuixScrollBehavior 的 TopAppBarScrollBehavior 类型桥——玻璃/独立窗口定版面，其 material 分支是双引擎回退路径；④主题设置页 ThemeConfigScreen 的连接式 ToggleButton 组与主题预览 Card——exp.12/13 已两度复核，Miuix 树无连接式切换组、预览卡依赖边框与 shapes.large，本片复核结论不变（该页其余叶子控件已清扫）；⑤SimulatedReadingSheet 的 DatePicker 与 TimePickerDialog 的 TimePicker——Miuix 树无日历/时钟选择器（只有 NumberPicker），不自造；⑥SwipeActionContainer 的 SwipeToDismissBox 家族——Miuix 无滑动删除容器对应物，自造手势容器风险高；⑦MarkdownBlock 的 LocalTextStyle/ProvideTextStyle——排版级联环境（与逐段 style 计算一体），非界面组件，其 Text/Icon/Divider 叶子已换完；⑧MainAdaptiveLayout 的 material3.adaptive 窗口自适应信息 API（HingeInfo/currentWindowAdaptiveInfoV2）——布局基础设施而非组件；⑨主题层 ThemeComponents、LegadoTheme 的 ColorScheme/Typography 载体、materialkolor 桥与 ThemeColorSchemeOverride、HazeStyle/HazeLegado 的双引擎回退取色——数据与映射层，不动。
- 修复：本片施工中发现并修复 exp.14 前段 C 类手术遗留的五处结构损坏（MainNavGraph 的 onFinish 缺闭合括号、MainNavigator 与 HomeViewModel 各一处孤儿括号、HomeScreen 一处多余右括号及两处被误删的状态声明、MainNavKey 一处重复 @Serializable 注解）——此前分支构建因此中断，本版恢复全绿。
- 数据库、空间分架、WebDAV、glasskit/沉浸、阅读主链（正文/翻页/进度）均未动。
- 发版前照例过 materialkolor 全引用闭合门禁（tools/check_materialkolor_closure.py）并做关键类抽查。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.13] - 2026-11-13

Legado 阅读器整体移植实验线第十三版：去 MD3 第二片——阅读菜单与阅读弹层、通用设置行核心、书架管理页整页，行为与回调不变。

- 呈现环境：阅读主界面（ReadBookRouteScreen）在主题覆写层内整体包一层 MiuixSurface，菜单栏、阅读弹层、选词/标注选单、搜索浮条在非 Miuix 引擎下也补齐 Miuix 主题环境（覆写后的菜单配色照常跟随）；底部 Snackbar 单独包裹。菜单顶/底栏的玻璃材质（glasskit 档位桥与 mareaMaterialOverride 参数、模糊/采样逻辑）一律未动，只换栏内控件。
- 阅读菜单：顶/底栏的容器 Surface、搜索结果底栏的图标/文本/竖分割线、搜索浮条图标、翻译中胶囊换 Miuix 对应物（Surface 参数同名直换，胶囊去掉 MD3 的 tonalElevation）；菜单与选单内的横/竖分割线换 Miuix Divider。
- 阅读弹层：各 sheet 内的图标/文本/图标按钮换 Miuix（自动翻页的速度按钮由 MD3 FilledTonalIconButton 换 Miuix IconButton 并显式给 tonal 底色）；离线缓存（DownloadSheet）与自定义翻页键（PageKeyConfigSheet）两个弹窗由 MD3 AlertDialog+OutlinedTextField+TextButton 换成项目已收敛的 AppAlertDialog（Miuix WindowDialog）+AppTextField，确认/重置/取消语义逐项不变（解析失败不关弹窗、重置只清输入不关闭、按键码录入逻辑原样）；主题页的长按提示 Tooltip 家族（TooltipBox/PlainTooltip/位置提供器）换 Miuix 同名实现；弹层容器 AppModalBottomSheet 本体不动（exp.7 既定限制：Miuix 引擎下独立窗口无法跨窗采样，维持同色半透明）。
- 通用行核心收敛：SettingItem 去除 MD3 ListItem，行本体改 foundation Row+Miuix Icon+AppText，语义（role/状态描述/开关状态/disabled）、点击/长按/下拉菜单/展开区的行为逐项保留；SettingCard 去除 material 分支的 GlassCard，只保留 Miuix BasicComponent（原双引擎中的 miuix 分支），卡片底色/圆角参数与 exp.12 设置行家族同口径不再生效。阅读弹层与设置页共用同一行核心，自此都走 Miuix。
- 竖向滑杆 AppVerticalSlider（阅读菜单亮度竖条唯一在用）：Miuix 有等价横向 Slider 且原双引擎的 miuix 分支本就用它，MD3 分支删除、只留 Miuix 实现（旋转竖向化做法不变），不属自造。
- 书架管理页：整页纳入 MiuixSurface 包裹（MainNavGraph 的 MainRouteCache 入口，exp.12 时只随组件层跟随）；页内删除确认的复选框、导出范围的单选按钮、操作行竖分割线换项目已收敛的 AppCheckbox/AppRadioButton 与 Miuix 分割线。
- 盘点（范围：ui/book/read + BookshelfManageScreen + SettingItem/SettingCard）：替换前 23 个文件 import material3、组件符号 30 项（Icon×11 文件、Text×8、Surface×3、Snackbar 家族、AlertDialog/OutlinedTextField/TextButton 各 2 文件、Tooltip 家族、Divider 家族、DatePicker 家族、Checkbox/RadioButton/ListItem 等）；替换后只剩 2 个文件的 2 类保留项（见下）。
- 点名保留 MD3（逐个说明，不悄悄留）：①拟真阅读的日期选择 DatePicker——本地 Miuix 源码树没有日历型日期选择器（只有 NumberPicker 数字滚轮），用滚轮拼年月日要自造月份天数/闰年联动与交互、属重写行为，按口径不自造，保留 MD3 实现（其宿主弹窗已是 Miuix 的 AppAlertDialog）。②ReadBookColorTheme 的 ColorScheme 类型——那是主题层配色数据类（LegadoTheme 配色的载体类型，与 ThemeComponents 同层），不是界面组件，主题映射本身不在去 MD3 范围。③主题设置页 ThemeConfigScreen 的连接式切换组与预览卡、脚手架 AppScaffold、玻璃顶栏家族仍按 exp.12 点名留待后续分片。
- 数据库、空间分架、WebDAV、阅读正文/翻页/进度锚点与菜单呼出动画均未动。
- 发版前照例过 materialkolor 全引用闭合门禁（tools/check_materialkolor_closure.py）并做关键类抽查。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.12] - 2026-11-13

Legado 阅读器整体移植实验线第十二版：去 MD3 第一片——书架页与设置主界面的组件换 Miuix，行为与回调不变。

- 呈现环境：新增 MiuixSurface，书架页、「我的」页与全部设置入口在非 Miuix 引擎下也补齐 Miuix 主题环境（原先默认引擎下 Miuix 组件会读到浅色默认配色，这两块界面此前实际仍是 MD3 呈现）。
- 组件层收敛（各设置页与书架自动跟随）：设置行家族（开关/箭头/下拉/输入/滑杆/紧凑行）、按钮（主/次按钮、图标按钮、确认-关闭行、开关 Chip）、复选框/三态复选框、单选按钮、滑杆、文本输入框（含搜索形态）、开关、标签页、下拉刷新、警告弹窗、下拉菜单、选择卡片、分组卡容器、药丸分割线——双引擎分支一律删除，只保留 Miuix 实现；原 Miuix 分支曾丢失的行图标、附加说明、下拉当前值、尾部内容借 Miuix 组件自带槽位（startAction/endActions）补回。
- 界面直改：书架页与备份页的 Snackbar、书目行分割线、分组管理与 AI 分组 sheet 的图标/文本/进度圈、书架搜索栏换 Miuix 对应物；备份页 WebDAV 密码可见性按钮、封面相册删除按钮适配新组件参数；书架与各配置页原先直读 MaterialTheme 的取色改走 LegadoTheme。
- 点名保留 MD3（逐个说明，不悄悄留）：①主题设置页 ThemeConfigScreen 的主题模式连接式切换组与主题预览卡——Miuix 无连接式切换按钮组对应物，预览卡依赖边框描边与零内边距、Miuix Card 无边框参数且自带内边距，强换会走样；该页是主题层自身的配置面，引擎选择与预览逻辑原样保留（其设置行已随组件层收敛）。②通用设置行 SettingItem 与其行卡片——与阅读弹层共用同一行核心，属阅读/弹层片范围，本片不动。③全应用脚手架 AppScaffold、底部弹层 AppModalBottomSheet/OptionSheet、玻璃顶栏家族——分别为全应用共用（含阅读页）、exp.7 材质红线、沉浸定版部件，留待后续分片。④阅读菜单专属的竖向滑杆（唯一调用方在阅读菜单）随阅读片处理。主题字阶上的实验注解标记属主题层，不在本片范围。
- 相邻面说明：书架管理页（BookshelfManageScreen）不在本片包裹范围，仅随共享组件层收敛跟随，整页收尾留下片。数据库、空间分架、WebDAV、glasskit 材质桥与阅读链路均未动。
- 发版前照例过 materialkolor 全引用闭合门禁（tools/check_materialkolor_closure.py）并做关键类抽查。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.11] - 2026-11-13

Legado 阅读器整体移植实验线第十一版：按小乐口径把 Legado 砍成纯粹的本地阅读器——只删不加，减体积。

- 砍在线/书源：书源管理/编辑/调试、书源登录、在线搜索与搜索内容之外的全网搜索页、发现页与主页发现流入口、书源校验服务、应用内 WebView 页、二维码扫码导入、在线导入（legado:// 一键导入）与验证码/跳转确认；阅读菜单与详情页的换源（整书/章节换源、自动换源、详情页换源与冲突迁移）、书源自定义按钮/登录/变量等回调入口一并摘除。
- 砍 RSS：RSS 源管理/编辑/调试、文章列表、阅读页、收藏与 RSS 订阅规则，及底部导航的发现/RSS 目标与 RSS 相关菜单。
- 砍朗读：TTS 朗读本体（系统/HTTP 朗读服务、朗读播放器与全局胶囊、角色分配/多人朗读、背景音乐场景、声音池、音效、投屏、TTS 缓存、听书（有声书）播放页与音频下载、朗读设置子页全套），及阅读菜单的朗读页、媒体键朗读、选段朗读。
- 砍 AI：AI 对话、AI 配置（服务商/模型/摘要/提示词）、章节摘要、AI 正文净化/改写/预设、AI 角色/知识/事件（书籍详情页对应分区与独立页面）、AI 分配角色/场景。
- 砍 Web 服务与统计：内置 Web 服务（Ktor 服务器与快捷磁贴）及 OtherConfig/My 页对应开关，Firebase（analytics/perf）与 ktor-server 依赖一并移除。
- 留：本地书架（含 exp.10 空间分架）、本地书导入与阅读（正文/目录/翻页/阅读菜单与阅读设置）、TXT 目录规则、书内搜索、替换净化规则、高亮/标记/词典、阅读记录、缓存与导出、WebDAV 同步（含空间双份）、本地设置、备份/恢复、Marea 四处 txt 入口与宿主链路、glasskit 材质与 exp.7–exp.10 全部成果（材质桥/沉浸/空间分架）。数据库不降版、不删表：书源/RSS/规则订阅等表保留不用，用户书与进度零影响。
- 发版前照例过 materialkolor 全引用闭合门禁（tools/check_materialkolor_closure.py）并做关键类抽查。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.10] - 2026-11-13

Legado 阅读器整体移植实验线第十版：exp.9 两项真机未过的返工 + Legado 书架按 Marea 空间分架。

- 返工一·导航条沉浸：exp.9 改绑页面背景角色后，书架/我的主页底部黑带仍在。逐层定位确认犯病仅限带悬浮底栏的两个一级页（二级页、阅读页无此结构、均正常）：MainScreen 的 AppScaffold 依 contentWindowInsets 底部算出的 bottomPadding 把内容根整体抬离窗口底沿，露出的那条带只剩 scaffold Surface 一层兜底——exp.7、exp.9 改的窗口背景、组合根底色层、容器色都不是实际呈现层。修法落在容器层：AppScaffold 传 alwaysDrawBehindBars 把 padding 交回 MainScreen，悬浮模式下内容根不再让出底部，改由本层以页面底色（Miuix 引擎绑 background、MD3 绑 Legado background，与内层页 scaffold 容器同色）全幅铺到窗口底沿，悬浮底栏位置与旧结构一致；经典底栏/侧栏模式保持原 padding 不变。另加 MainImmersion Diag（引擎、页面底色 ARGB、scaffold bottomPadding，落 marea_glass_diag.log）供复验取证。
- 返工二·悬浮底栏材质：真机上磨砂/液态两档肉眼无区别。实查 exp.9 只切了 isBlurEnabled/isLiquidGlass 开关，模糊半径、tint、透镜仍走 Legado 自家弱参数（blur 8dp / tint 40% / lens 24），两档共用一套；采样源经查已注册（pager 内容挂 layerBackdrop、底栏 drawBackdrop 消费同一 backdrop），不是空采样。本版按 glasskit glassBar 的分档口径接管参数：磨砂 blur 24dp + tint 0.40，液态 blur 3dp + tint 0.12 + lens(18dp, 40dp，含深度效果与色差，与 glassBar 液态分支同参），关档仍实色。取证：glasskit 新增 GlassDiag（Logcat MareaGlass + filesDir/marea_glass_diag.log，随诊断日志导出打包），BlurBridge 记档位初值与变化、MainBottomBar 记档位与所走分支、FloatingBottomBar 记实际生效参数，切档是否生效可从日志直接判读。
- 空间分架：books 表加 space 列（0=普通空间、1=隐私空间），数据库 133→134 迁移，存量书一律默认归普通空间，不丢书、不串架。书架、分组计数、书架内搜索、本地导入、缓存管理等书架面查询一律按当前空间过滤（BookDao 空间谓词 + MareaSpace.spaceFlow 注入，切换空间自动重查，单本读写与后台更新检查不过滤）；新书导入按到达时的当前空间落架，已有书重新导入不搬家。空间由 Marea 入口传入：浏览器菜单进书架带当前空间（MainActivity 的 EXTRA_MAREA_SPACE，onCreate/onNewIntent/onResume 均重申），阅读宿主按既有 EXTRA_SPACE 在导入前应用空间；无 extra 的入口回落到持久化的上次空间、默认普通。空间与 Legado 自身的 isPrivate 私密书（PrivateReadGate）是两套语义，互不借用。
- WebDAV 按空间双份：隐私空间的 WebDAV 五项（地址、账号、密码、目录、设备名）改存 _private 后缀键，普通空间沿用原键、存量配置不迁移；设置页读写（toBackupSettings/toPrefMap）与同步取配置（WebDavManager.readConfig）都按当前空间选键，隐私空间未配置时回空、绝不回落普通空间账号；空间切换时丢弃旧空间的授权状态（AppWebDav.invalidateConfig），进度同步也只作用于当前空间的书。备份里隐私空间密码与普通空间同等对待：导出 AES 加密、恢复解密，隐私设备名同列不进备份。备份与同步设置页的 WebDAV 分组标题带当前空间字样（普通空间 / 隐私空间），防配错账号。
- 发版前照例过 materialkolor 全引用闭合门禁（tools/check_materialkolor_closure.py）并做关键类抽查。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.8] - 2026-11-13

Legado 阅读器整体移植实验线第八版：瘦身（小乐拍板不等转正、现在就做）。

- 构建开启 R8 混淆/收缩（isMinifyEnabled）+ 资源压缩（isShrinkResources），optimization 一并打开——即 exp.1 为保真关掉的那套，本版在保留规则齐备的前提下恢复；debug 构建不受影响。原生库只保留 arm64-v8a（abiFilters，仍出单个通用 APK，不用 splits）。基线 exp.7 包 154.8MB，其中 dex 约 131MB 为大头、原生库四架构约 8.5MB。
- 保留规则先行：legado 模块根目录的两份原工程规则（proguard-rules.pro、cronet-proguard-rules.pro）自移植以来从未被消费——库模块不会自动应用 proguard-rules.pro——本版在 legado 的 defaultConfig 里接回为 consumerProguardFiles，随 app 的 R8 一起生效（其中 -verbose、-flattenpackagehierarchy 两条全局处理指令不适合 consumer 位置，已移除）。
- app 侧补充规则（app/proguard-rules.pro 的 exp.8 小节）：material-kolor 家族整体保名保留（exp.1–exp.6 缺类教训 + 闭合门禁需按原始描述符核对）；kotlinx.serialization 的 @Serializable Companion/serializer/$$serializer 官方保留式；Room 数据库与其生成实现（**_Impl）保名保留；书源 JS 反射调用的规则解析面（model.analyzeRule）整体保留；Koin 整体保留；@JavascriptInterface、Parcelable、Serializable 兜底。
- 发版前照例过 materialkolor 全引用闭合门禁（tools/check_materialkolor_closure.py），并对最终包做关键类存在性自检（阅读入口、Legado MainActivity、AppDatabase 及其生成实现、Rhino Context、Room 生成实现抽样、io.legado.app.App）。
- 本版为构建配置变更，真机需走一轮阅读全流程回归（开书/阅读菜单/目录/阅读设置/书架/WebDAV 页）确认 R8 无误杀，再作数。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.7] - 2026-11-13

Legado 阅读器整体移植实验线第七版：Legado 界面接入 Marea 材质切换 + Legado 全界面导航条沉浸。

- 材质总控：新增共享小模块 glasskit（app 与 legado 同依赖一份）——Marea 材质档位（mafari_settings/blur_mode：0 MIUIX 磨砂 / 1 液态 / 2 关）经落盘桥注入 Legado 各宿主组合根（BaseComposeActivity、LegadoReaderHostActivity），切档实时跟随；浏览器原有的 Modifier.glassBar 一并下沉到该模块（app 侧改为引用同一份，行为不变）。档位语义为总开关：关档 Legado 主要浮层一律回实色，Legado 自身的同名模糊设置在这批表面上让位。
- 阅读菜单（ReadMenu）：顶栏、底栏、浮动图标的模糊模式按档位一一映射（关→无、磨砂→Haze、液态→液态玻璃，液态档同时点亮顶/底栏与浮动图标的液态玻璃按钮）；正文 Haze 采样源随覆写后的模式开关。
- 主界面栏面：AppScaffold 的顶栏 Haze/液态采样改为档位总控（关档不提供 LocalHazeState/LocalTopBarBackdrop、磨砂档内容改画到顶栏之后以供采样）；书架悬浮底栏与听书胶囊的采样与模糊同理由档位点亮/关闭。
- 弹层：AppModalBottomSheet（阅读内目录/设置类弹层的共用组件）关档为原实色 surfaceContainer，开档转 0.88 半透明玻璃色。限制：该弹层在 Miuix 引擎下是独立窗口，无法跨窗口采样背景，只能到半透明色层为止，不做假模糊。
- 导航条沉浸：BaseComposeActivity 组合根补全幅页面底色层（与窗口背景同步同口径：Miuix 引擎取 surface、否则取 Legado background；透明跳板宿主除外），Scaffold 按 inset 让位时导航条下方露页面底色而非窗口背景；LegadoReaderHostActivity 同步补全幅底色层并关 navigationBarContrastEnforced（此前该宿主无窗口背景同步，露出的是主题动态色，与页面底色异色成带）。阅读页正文背景为阅读底色自绘全幅，不受影响。
- 发版前照例过 materialkolor 全引用闭合门禁（tools/check_materialkolor_closure.py）。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.6] - 2026-11-12

Legado 阅读器整体移植实验线第六版：了结开书崩溃的最后一层——miuix 源码与 MaterialKolor 的配色库布局错位。

- exp.5 真机复验：书架、设置均正常，开书仍崩，但堆栈换了一处——NoClassDefFoundError: com/materialkolor/dynamiccolor/DynamicScheme$Platform，崩在 miuix 的 ThemeController.colorsFromSeed（经 Legado 的 ThemeColorSchemeOverride 以 MiuixTheme 包裹阅读页时触发）。exp.5 小节中「miuix 动态配色生成路径在 Marea 里没有被接线」的判断错误：它经 Legado 主题层接着线，本版更正（app 侧 exp.5 钉版注释已同步补记）。
- 总根因（同一枚硬币的两面）：本仓 includeBuild 的 miuix 源码按 material-color-utilities 6.0.0 编写（DynamicScheme 在 dynamiccolor 包，另用 SPEC_2026 与 SchemeCmf）；material-kolor 5.0.1 按 utilities 5.0.1 编写（DynamicScheme 在 scheme 包）。运行时只能有一份 utilities：钉 6.0.0 时 kolor 缺 scheme 版（exp.4 崩），钉 5.0.1 时 miuix 缺 dynamiccolor 版（exp.5 崩），不存在能同时满足两边的单一版本。
- 本版处理：全应用对齐 Legado 原工程的自洽组合（miuix + material-kolor 5.0.1 + utilities 5.0.1）。miuix 源码侧两处：其版本目录的 utilities 由 6.0.0 改 5.0.1；ThemeController 改用 5.0.1 的 scheme 包 DynamicScheme 与九个 Scheme 类的同形构造签名（签名已逐一按 Maven 构件实测核对，九个 Scheme 在 5.0.1 均为 (Hct, boolean, double, SpecVersion, Platform)）。5.0.1 没有的 SchemeCmf 与 SPEC_2026 不再引用：ThemePaletteStyle.Cmf 枚举项保留，呈现以 SchemeTonalSpot 兜底。material-kolor 维持 5.0.1，app 侧 5.0.1 钉版护栏保留。浏览器侧除上述主题生成一处外无其他改动。
- 发版门禁升级为全引用闭合检查：新增 tools/check_materialkolor_closure.py，逐 dex 区分「被引用」与「已定义」的 com/materialkolor 描述符并求差集，差集为空才发版（先以 exp.4 的包做负对照验证过：差集恰含当时的崩溃类）。本版构建产物已过此检查（引用与定义计数见发版记录）。
- 其余同 exp.5：Legado 书架与设置、AppCompat 主题定版、应用名 Marea、崩溃落盘与诊断日志导出均保留。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.5] - 2026-11-12

### 实验版修复：开书仍崩同一处——utilities 整包没进 APK（待真机复验）

- exp.4 真机复验分化：书架与设置已修好（AppCompat 主题定版生效）；开书仍崩，堆栈与 exp.1 起完全同一处——NoClassDefFoundError: com/materialkolor/scheme/DynamicScheme$Platform（经 Legado 自家 MainNavGraph 进入阅读页，组合阅读主题时调 MaterialKolor 动态配色）。
- 二次取证（下载 exp.4 的 Release APK 实测，12 个 dex 全包扫描）：DynamicScheme$Platform 只出现 1 次——即调用方那一处引用本身，类定义不在包内；SchemeTonalSpot 与 materialkolor/hct/Hct 均为 0 次。结论：material-color-utilities 的类根本没进 APK（kolor 本体在，所以能执行到调动态配色的那行才炸）。exp.4 小节里「已在发版 APK 内验过该类存在」的说法不成立，那次检查把引用误当成定义，本版更正。
- 根因（两层）：其一，Maven 元数据实查，com.materialkolor:material-kolor-android:5.0.1 的传递依赖声明的是 utilities 的无后缀根坐标 com.materialkolor:material-color-utilities:5.0.1；exp.4 只把 kolor 本体改成 -android 坐标，传递这一跳在本仓解析环境下落不到 android 变体、被丢弃（与 miuix 根坐标同病；Legado 原工程是纯 Android app 模块、变体自动匹配所以没事）。其二，本版首发只补直达依赖仍被门禁拦截：utilities 这次进了包（SchemeTonalSpot、Hct 已有定义），但 DynamicScheme$Platform 仍缺——includeBuild 的 miuix-ui 按其 catalog 引入 utilities 6.0.0，冲突仲裁取高版把 utilities 升到 6.0.0；而 6.0.0 起 com/materialkolor/scheme/DynamicScheme 已被删除（只剩 dynamiccolor/DynamicScheme），kolor 5.0.1 的字节码引用的正是 scheme 包那个（5.0.1 是过渡布局：dynamiccolor 下有 ColorSpec、scheme 下的 DynamicScheme 仍保留，kolor 5.0.1 两处引用在 5.0.1 里都有定义。另需知：miuix-ui 的 ThemeController 按 6.0.0 布局引用 dynamiccolor.DynamicScheme，该类不在 5.0.1 中——但其动态配色生成路径在 Marea 里没有被接线，exp.1–exp.4 在 utilities 整包缺失时浏览器一直正常使用可证，属存量休眠不一致、不构成本版回归；将来若接线 miuix 动态配色需先处理此冲突）。
- 本版修法：legado 模块显式直达 com.materialkolor:material-color-utilities-android:5.0.1（绕开失效的传递跳），并在 app 模块以 resolutionStrategy.force 把 utilities 根与 -android 两坐标钉死 5.0.1，禁止仲裁升级。发版前加硬门禁：对发版 APK 逐 dex 查类定义，Lcom/materialkolor/scheme/DynamicScheme$Platform;、Lcom/materialkolor/scheme/SchemeTonalSpot;、Lcom/materialkolor/hct/Hct; 三者作为定义（而非引用）存在才发版；本版首发即被该门禁拦下一次、补钉版后复验三者齐全才正式发出。
- 其余同 exp.4：Legado 书架与设置、AppCompat 主题定版、应用名 Marea、崩溃落盘与诊断日志导出均保留。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.4] - 2026-11-12

### 实验版修复：按真机堆栈修两处崩溃（待真机复验）

- 取证闭环：exp.3 的「导出诊断日志」拿回了真机崩溃堆栈，两处崩溃均已实锤定位，本版逐个对症修复（不再猜测）。
- 开书黑屏闪退（exp.1 起的老问题）：堆栈为 NoClassDefFoundError: com/materialkolor/scheme/DynamicScheme$Platform——阅读页组合阅读主题时调用 MaterialKolor 动态配色，运行时缺 android 平台类。根因是 legado 库模块里 material-kolor 用的是无后缀 KMP 根坐标，在本仓环境下落不到 android 变体（与此前 miuix-core 同病）。本版改用 com.materialkolor:material-kolor-android:5.0.1 显式坐标，并已在发版 APK 内验过该类存在于 dex 中。
- 进不去 Legado 书架（exp.3 新问题）：堆栈为 IllegalStateException: You need to use a Theme.AppCompat theme——Legado 的 BaseComposeActivity 系 Activity 要求 AppCompat 后代主题，而合并清单里它们继承到的 Marea 应用主题（Theme.MiuixBrowser）不是。原工程里它们继承 Legado 自家 application 主题 Base.AppTheme（Material3→AppCompat 桥）。本版在 app 清单给全部无显式主题的 Legado Activity（MainActivity、8 个启动器子类、Welcome、QrCode、CrashReport、Dict、FileManage，共 13 个）逐个定版 @style/Base.AppTheme；已有显式主题的（Permission、Transparent 系）经审计父链合规、未动。
- 其余同 exp.3：Legado 书架与设置界面、应用名 Marea、崩溃落盘与诊断日志导出均保留。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.3] - 2026-11-12

### 实验版扩展：Legado 书架与设置界面接入

- 浏览器菜单「书架」入口改接 Legado 自家主界面（io.legado.app.ui.main.MainActivity，含其书架/分组/书架管理与「我的」页设置入口，全部按 legado-with-MD3 @ bba5c64 原样，不做 MIUIX 化）。Legado 主界面与阅读宿主共用同一套 Legado 数据库：此前经宿主导入建档的书会直接出现在 Legado 书架里，不产生两份记录；在 Legado 书架里点书走它自家导航进阅读页（与 exp.2 修好的阅读链同一套）。
- Marea 自研 TxtBookshelf 保留代码、不再接入口（同 TxtReader 的回退保留口径）；其普通/隐私空间划分不带入 Legado 书架（Legado 本无此概念，沿 exp.1 不套私密闸门口径）。
- 设置界面随 Legado 主界面到达：在位的有设置总页及阅读设置、外观/主题、封面、备份、隐私、实验室、翻译、下载缓存等子页（均为 Legado 原页）。探索/RSS/书源类页面与 AI/TTS 相关设置页代码同在主界面图内、可以打开，但不属于本实验范围：书源联网、TTS 引擎等后端未做移植验证，相关子页沿 exp.1 口径只留到达、不保证功能。
- 已知首启行为：第一次进入 Legado 主界面会先过它自家的 Welcome 首启页（其 LocalConfig 首开标记），过一次后不再出现；Legado 的启动自动检查更新默认关，不会打扰。
- 应用名修复：exp.1/exp.2 装上后桌面名被 Legado 的本地化资源盖成「阅读」（legado 库在 values-zh-rCN/HK/TW 里定义了 app_name，中文设备按语言匹配优先于 app 的默认目录值）。exp.3 在 app 模块以相同本地化限定符各定一份 app_name=Marea 夺回，装回后桌面名应为 Marea。
- 崩溃取证（本版重点）：exp.2 的主题环境修复经真机验证**无改善**（开书仍黑屏闪退），说明根因不在那一层、继续猜下去没有依据。本版起加取证通道：全局未捕获异常会把完整堆栈同步写进应用私有目录 last_crash.txt（写完仍走原崩溃处理，表现不变）；设置 → 关于 →「导出诊断日志」可把 Diag 运行日志 + 最近崩溃堆栈打包成文本文件分享发回。拿到真实堆栈后在 exp.4 精准修，本版不宣称已修复黑屏。
- 包含 GPL-3.0 代码（见 NOTICE），仅供个人实验；正式线不受影响。

## [1.8.28-exp.2] - 2026-11-12

### 实验版修复：打开书籍黑屏 / 闪退

- exp.1 真机反馈：从书架打开书籍黑屏、按返回无正常响应并闪退。根因在宿主接线：LegadoReaderHostActivity 裸 setContent 挂阅读页，没套 Legado 自家宿主 BaseComposeActivity 的主题环境 AppTheme——阅读页组合期多处读 LegadoTheme.colorScheme，而 LocalLegadoColorScheme 的默认工厂是 error("No ColorScheme provided")，一读即抛、页面永不渲染（只剩窗口黑底）并把进程拖垮。exp.2 按 BaseComposeActivity 原样补齐：经 AppUiConfigurationGateway 收集全局 UI 配置驱动 AppTheme，并补 edge-to-edge 与系统日夜同步。
- 顺带把宿主的失败从静默改可见：导入书籍失败不再无声关页，改为提示「打开失败」并把完整堆栈写进 Diag 诊断日志（diag.txt，外部 media 目录）；宿主启动/导入/内容就绪各节点均在 Diag 留痕，后续若仍异常可据此取证。
- 其余同 exp.1：Legado 本地阅读栈整体移植、四处 TXT 入口改接、自研阅读器保留不接入口；TTS、书源编辑、AI 对话等子页仍不在实验范围。包含 GPL-3.0 代码（见 NOTICE），仅供个人实验。

## [1.8.28-exp.1] - 2026-11-12

### 实验版：内置 Legado 阅读器

- 本版为实验构建（分支 exp/legado-reader，不合入正式线）：TXT 阅读入口整体改接 Legado 阅读器本体——HapeLee/legado-with-MD3（@ bba5c64）的本地阅读栈整树并入（解析切章与目录规则引擎、分页与翻页引擎、阅读菜单与阅读配置、书内搜索、按书进度），界面与设置组织保持 Legado 原样，不做 MIUIX 化改造。
- 入口：书架点书、下载列表点 txt、浏览器菜单「打开文件」、外部应用 VIEW text/plain，四处都进 Legado 阅读器；文件先经 Legado 自己的本地书导入建档。自研 TxtReader 代码保留但不再接入口，可回退。
- 宿主差异：不套 Legado 的私密闸门；AI 对话、配音选角、TTS 引擎/缓存、书源编辑等子页不在本实验范围（菜单回调留空）；无封面共享元素转场；实验构建关闭 R8 与资源压缩以保行为保真。
- 许可：本实验版包含 Legado 的 GPL-3.0 代码（移植文件保留其原许可证头，全文见 legado/LICENSE 与仓库 NOTICE），仅供个人实验使用。

## [1.8.28-fork.30] - 2026-11-12

### TXT 阅读器五期：Legado 功能批（亲选 11 项）

- 简繁转换：设置 → 文字处理，可选关 / 繁转简 / 简转繁（系统 ICU 转换表）；在解码后、切章前作用于全文，目录、搜索与进度锚点都基于转换后文本。
- 自定义字体：设置 → 字体，可导入 ttf/otf（存应用私有目录、可删除）、选择字体与字重；正文渲染与翻页分页使用同一字体与字重，分页不错位。
- 文本重排：设置 → 文字处理开关；智能合并被硬换行拆断的段落、清理多余空行，治排版乱的 txt。
- 页眉页脚自定义：设置 → 页眉页脚，底部信息行的章节名 / 本章页码 / 全书百分比 / 当前时间 / 电量逐个可开关，关掉不占位。
- 对齐与首行缩进：设置 → 排版，首行缩进关 / 1 字 / 2 字与两端对齐开关，滚动与翻页都生效；缩进只在渲染层处理，不改原文、不污染进度锚点。
- 更多翻页动画：设置 → 翻页与显示，翻页动画扩为平移 / 覆盖 / 上下 / 仿真（简化卷页）/ 无动画五种，点按分区随模式适配。
- 长按选词：两种阅读模式长按正文段落呼出选词层（系统选词手柄），可复制、按选中词搜全书、分享选中文本；玻璃弹层与阅读器其他浮层同款。
- 目录搜索 + 倒序：章节目录顶部加搜索框（按标题过滤）与倒序开关，倒序只改显示顺序、跳转目标不变，偏好会记住。
- 阅读统计：按书累计阅读时长（只计阅读器在前台的时间），书架卡片显示「读过 X 小时 X 分」。
- 书架增强：可搜书名，三档排序（最近阅读 / 书名 / 添加时间），长按进入多选可批量移除与置顶（置顶恒在前）；旧书架数据自动兼容。
- WebDAV 同步：设置 → 同步，配置服务器 / 账号 / 密码（密码只存本机）后可手动同步，打开书籍或书架时也会静默同步；同步书架、各书进度与每本书的目录规则选择（按规则名跨设备对应），合并按记录时间戳取新者，同步文件为服务器上 marea-reader/sync.json；书架删除暂不向远端传播。

## [1.8.28-fork.29] - 2026-11-12

### TXT 阅读器四期：设置分层重做 / 目录规则页瘦身 / 真沉浸

- 设置去重（Legado 式分层）：阅读器只保留一套设置内容、一处数据源——统一的阅读设置组件，书架「阅读设置」页以整页承载、书内「设置」以底部弹层承载同一组件、写同一份存储；fork.28 书内那个大而全的设置覆盖层已删除，「章节目录」也从设置里移除（控制面板已有目录入口）。一级只放亮度、字号两条高频滑杆与入口行；本书目录规则、编码、目录规则、翻页与显示、排版、背景全部收进二级页。
- 新增排版设置：行距倍数、段间距、左右边距，对滚动与左右翻页两种模式同时生效（分页按新口径重排，位置锚点保持）。
- 新增背景预设：跟随主题 / 米白 / 护眼绿 / 深夜灰，仅作用于阅读页底色与字色，不动全应用主题。
- 目录规则页瘦身：规则卡只留规则名、正则摘要与启用开关，编辑 / 上移 / 下移 / 删除收进每卡「更多」菜单；底部五个大按钮收成「新增规则」与「导入 / 导出」两个入口，导入导出四项收进二级弹层。
- 控制面板瘦身：改为悬浮圆角卡，三行（亮度 / 章节 / 目录·全文搜索·设置）紧凑排布，入口行改轻量文字入口。
- 阅读器接入同款玻璃：正文录入与浏览器相同的双采样层（MIUIX 玻璃 / Kyant 液态玻璃），控制面板、呼出顶栏、底部信息行、设置弹层（含规则编辑等二级弹层）改为同款 glassBar 玻璃浮层，材质模式跟随应用全局模糊设置（关 / MIUIX / 液态）同步切换；正文区本身不加玻璃，保证可读性。
- 真沉浸：阅读器窗口 edge-to-edge——状态栏与导航栏全透明且保持显示，阅读页背景（含背景预设色）延伸铺满到两条系统栏之下，并关掉系统的对比度蒙层；正文、底部信息行、顶/底栏与呼出面板按 insets 让位；系统栏图标明暗跟随阅读页底色；非全屏的应用顶/底栏也刷成阅读页底色，浮在延伸背景上。

## [1.8.28-fork.28] - 2026-11-12

### TXT 阅读器三期：阅读设置页 / 每本书目录规则 / 全屏口径纠正

- 阅读设置页：书架页新增齿轮入口，打开独立的「阅读设置」页，汇总字号、翻页模式、全屏开关、阅读亮度与目录规则入口，作为阅读器设置的统一落点；数据与阅读器内快速设置同源。目录规则管理抽成共用组件，阅读设置下的「目录规则」页与阅读器内覆盖层共用同一份实现与数据。
- 每本书目录规则：每本书可单独指定一条目录规则或选「自动」（沿用全局规则列表顺序）；选择按文件标识 + 空间持久化，隐私空间的书不落普通空间。指定后本书只用该规则切章，改选立即重切，阅读位置按字符偏移锚点保持。
- 规则预览：为本书挑规则时，每条规则都在本书文本上实时试切，显示命中章节数与前 3 条章节标题示例，方便对比；「自动」项显示全局口径的切章结果。
- 全屏口径纠正：全屏不再隐藏系统状态栏与导航条——全屏只隐藏应用顶/底栏、正文全幅铺满，系统栏透明常显、正文按 insets 让位。
- 底部信息行（Legado 式）：全屏常驻、普通模式并入底栏——左侧当前章节名，右侧本章页码与全书百分比（滚动模式显示章节名 + 百分比）。
- 控制面板（Legado 式）：点按正文呼出，含亮度滑杆（窗口亮度、持久化，可恢复跟随系统）、上一章/下一章夹章节进度滑杆（拖动在本章内定位）、目录 / 全文搜索 / 设置三入口；全屏呼出时顶栏只显示返回与当前章节标题。
- 全文搜索：全书段落搜索（不区分大小写），结果带上下文片段与所属章节，点结果跳到对应段落/页。

## [1.8.28-fork.27] - 2026-11-12

### TXT 阅读器二期：目录规则 / 左右翻页 / 书架 / 全屏

- 目录规则：切章改为规则列表驱动（名称 + 正则，列表顺序即优先级），v1 内置口径拆为默认两条保留在列表中。阅读器设置新增「目录规则」管理：新增 / 编辑 / 删除 / 启停 / 上下排序，正则不合法明确报错不保存，改规则后当前书目录立即重算。
- 规则导入导出：兼容 Legado 目录规则 JSON（name / chapterRule / volumeRule / enable 字段映射，volumeRule 并入备选分支）与纯文本（一行一条「名称|正则」），文件导入与粘贴导入均可，导入逐条校验并给出成功 / 失败条数；导出同字段 JSON，可复制到剪贴板或存为文件，也能被 Legado 反向导入。
- 左右翻页：阅读方式新增「左右翻页」，与上下滚动可切换且持久化。按当前字号与可视区域实时分页（字号 / 窗口变化重排不丢位置），点按左 / 右区域或左右拖动翻页，整页横滑平移动画；点按中间呼出 / 收起菜单。进度以段落 + 段内字符偏移为统一基准，两种模式互切、退出重进都回到同一位置。
- 书架：浏览器菜单新增「书架」。打开过的 txt 自动入架，卡片显示书名、阅读进度百分比与上次阅读时间，点击继续读；长按可移除（只删书架记录，不删源文件）；书架页可多选添加书籍。书架与进度同口径分空间，隐私空间的书只在隐私书架可见。
- 全屏阅读：设置新增「全屏阅读」开关（默认开、持久化）。全屏时沉浸式隐藏状态栏与导航栏，点按正文呼出顶 / 底栏，再点收起。

## [1.8.28-fork.26] - 2026-11-12

### 新增：TXT 阅读器

- 内置 TXT 阅读器：编码自动识别（UTF-8 / GBK / UTF-16，含 BOM 与内容启发式，GBK 小说不再乱码），设置面板里可手动切换编码、滑杆调字号。
- 按「第X章 / 第X回 / 第X节」等标题行自动切章，生成章节目录，点选跳转；阅读进度按文件记忆，下次打开同一文件回到原处。
- 三个入口：下载列表里点已下载的 .txt 直接进阅读器；浏览器菜单新增「打开文件」，走系统文件选择器选 txt 打开；其他应用以「打开方式」送来的本地文本文件（text/plain）也进阅读器。http(s) 链接链路不变，仍走原外部链接流程。
- 隐私空间隔离同下载口径：隐私空间文件的阅读进度与编码选择只存隐私空间一侧，普通空间不可见。

## [1.8.28-fork.25] - 2026-11-12

### 外部下载：覆盖式入口，消灭任务切换闪帧

- 修复（真机录屏逐帧对比）：fork.24 后外部点下载链接时面板本身已正确，但点按后
  约 0.3 秒内仍有 1~2 帧闪屏——来源应用以圆角卡片形式滑走、其余画面纯黑。根因是
  系统 VIEW 意图落在不透明全屏的主界面上，系统先跑一遍「切换到另一个应用」的
  任务切换动画（进场窗口尚无内容、底下是黑的），透明的下载弹窗随后才落定。
- 变更：新增外部链接覆盖式入口（半透明主题、独立任务、不进最近任务、冷启动
  透明 starting window），系统 http(s) 链接意图改落此入口同步分诊：命中下载
  形态直接在该独立任务内拉起 Marea 自有下载面板——来源应用全程钉在原地、面板
  直接浮出，无任何切换帧；未命中仍转交主界面走原有规则与打开流程。分诊口径、
  面板行为与 fork.24 完全一致，只改呈现方式。
- 默认浏览器解析保持完整：包内 http(s) + BROWSABLE 过滤器随入口迁移，默认
  浏览器候选资格不变。


## [1.8.28-fork.24] - 2026-11-12

### 外部下载：先出自有面板，不再黑屏等待、不再被规则抢跑

- 修复（真机录屏对比）：在外部应用（如 GitHub App）里点下载链接、Marea 为默认
  浏览器时，先全屏黑屏约 2~3 秒才出现外部下载器（ABDM）的面板。根因是外部链接
  到达 MainActivity 后先过分发规则判定：带短链预解析的规则会先发网络请求跟随
  重定向、再把解析后的直链送去外部应用，等待期间主界面以不透明主题底色盖屏。
- 变更：外部链接先做下载形态同步分诊（纯 URL 形态判定、不发网络请求）——命中
  下载形态直接转交 Marea 自己的悬浮下载确认面板，面板立刻浮在来源应用之上，
  文件名/大小探测在面板内进行，确认后由 Marea 自己下载；「发送到其他应用」类
  分发规则不再在这条路径上抢先触发（规则数据与启停状态不变；站内导航、长按
  菜单等其它分发路径不变）。非下载形态的外部链接行为与上一版完全一致。
- 面板入口保持全程透明：下载弹窗为半透明主题、窗口无不透明底色，来源应用全程
  在屏；主界面在转交后不组合、按既有口径收尾。


## [1.8.28-fork.23] - 2026-11-11

### 合并上游 2.0.0（rosenii/mafari main 的 4 个提交，上游版本 v2.0.0-stable）

- 新增：Cookie 管理页与 Cookie 高级设置；书签分组（支持编辑、重组、去重）；油猴通知。
- 变更：「首页内容显示」更名为「定制主页」——个人收藏可显示 1~5 行，超出时最后一格
  显示「更多」进书签页，不再限制首页最多 12 个收藏；可隐藏首页顶部 LOGO 标识；
  可指定任意网站作为主页。
- 调整：浏览器界面结构拆分（底栏、菜单面板、主页各自成文件），功能布局按操作逻辑调整。
- 下载：下载页新增「多线程下载」开关（默认开启，关闭后一律单线程，线程数与阈值随之
  收起）；多线程阈值默认由 10 MB 改为 200 MB（已手动设置过的保持原值）；各下载入口
  统一带 Referer 与登录态 Cookie（防盗链 / 需登录站点）。
- 本地定制全部保持：改名 Marea 与包名；外部直链悬浮下载弹窗形态（MainActivity 纯跳板
  + DownloadDialogActivity 内联面板 + probeShared 探测与直接下载兜底）；隐私空间下载
  隔离（按空间取 Cookie、按空间落盘 Download/Marea/Private、列表与主页卡按空间过滤）；
  分发引擎与预置规则只留「网盘→云析」；隐私模式（口令进出、书签/历史双库隔离、
  Cookie 备份恢复）；更新检查指向自仓且只有关于页手动检查；日夜图标。
- 下载引擎说明：未整体换成上游 2.0.0 的重写版——fork 引擎（并发队列、速度/ETA 显示、
  自动重试、分段分裂续传、按空间隔离、DownloadStore 持久化）是其超集，整体更换会丢
  存量任务列表与空间隔离。上游的 init 入口、多线程总开关、start 完成回调与
  withCookies 现取 Cookie 接口已移植到 fork 引擎；上游恢复的「启动自动检查更新
  弹窗」按 fork 口径（自动更新已删除）未合入；Diag 保持 fork 的常开取证版。


## [2.0.0-stable]
**无内核版**
- 变更：设置 → 布局 →「首页内容显示」更名为「定制主页」；其中「个人收藏」改为 显示1行 ~ 显示5行  （每行 3 个，默认 4 行）；收藏数量超出所选行数时，最后一格显示「更多」，点击进入书签页；不再限制首页最多 12 个收藏

- 新增：cookie管理，更多cookie高级管理设置

- 调整：调整功能布局，更符合操作逻辑

- 新增：书签分组，支持编辑，重组，去重


- 新增：设置 → 布局 →定制主页：「LOGO 标识」：可显示 / 隐藏首页顶部的 Mafari 标志；全部内容和标志都隐藏时，摘要显示「首页无内容」
- 新增：设置 → 布局 →定制主页：「主页自定义」：可指定特定网站作为主页

- 调整：下载：带上来源页（Referer）和登录态 Cookie 请求，防盗链、需要登录的站点也能正常下载；网页下载、长按保存图片、油猴 GM_download、独立网页应用（WebApp）下载均适用。无痕标签页不带 Cookie，避免串号
- 调整：下载：任务列表保存到磁盘，应用被系统杀掉后重新打开会恢复为「已暂停」，可直接继续；只点通知栏的暂停 / 继续按钮拉起进程时也能正常操作

- 新增：下载页加「多线程下载」开关，默认开启；关闭后一律单线程（线程数、阈值随之收起）；多线程阈值默认由 10 MB 改为 200 MB（已手动设置过的保持原值）
- bugs反馈：https://t.me/Mafari_discuss
- 更新频道：https://t.me/mafari_a


## [1.8.28-fork.22] - 2026-11-11

### 合并上游（rosenii/mafari 默认分支 main 的 9 个提交）

- 书签重构（收藏重构、主页收藏拖拽排序修复、书签文件导入支持 UTF-16/BOM 解码）。
- 移动端卡片逻辑错误修复、若干页面修复与 README 同步。
- 本地全部定制保持不变：改名 Marea 与包名、下载器与悬浮弹窗、分发引擎、隐私模式
  空间隔离（fork.21）、更新指向自仓、预置规则与日夜图标。
- 说明：上游另有一条 gecko 实验分支（换 GeckoView 引擎、重构下载器与整体架构，
  64 个提交），与本 fork 的系统 WebView 路线冲突，本版未合入，留待单独评估。

## [1.8.28-fork.21] - 2026-11-11

### 修复：隐私模式的下载混进了正常模式

- **问题在哪**：在隐私标签里点下载链接，弹出的下载确认框（DownloadDialogActivity）
  压根不知道当前是隐私空间——它建任务时一律按普通空间落账，还用普通空间的
  Cookie。结果隐私下载出现在普通模式的下载列表里，文件也下到普通目录
  （Download/Marea 而不是 Download/Marea/Private），隐私空间形同虚设。
  另外主页「下载项」卡片也没按空间过滤，两个空间最近的下载全混在一张卡上。
- **本版改法**：①两个站内拉起下载框的入口（网页下载监听、直链拦截）把当前
  标签的空间一并带给下载框；下载框按空间取 Cookie、按空间建任务。外部 App
  拉起的下载不带空间，仍属普通空间，不受影响。②主页「下载项」卡片先按当前
  空间过滤再取最近 3 条，与下载页口径一致。
- **不动的**：下载任务本身的数据与落盘分目录本来就是好的，没动；此前已经
  被记错空间的旧任务无法追溯来源，保持原样。

## [1.8.28-fork.16] - 2026-11-09

### 修复：探测明明成功了，弹窗却说「探测超时」

- **真机证据**：fork.15 的日志抓了个现行——探测在后台线程已经成功返回
  （HTTP 206、大小 5.7 MB、文件名 Marea-release-signed.apk 都拿到了），
  弹窗却在 2 毫秒后按「探测超时」落定，只剩兜底的「直接下载」，文件名还
  被拼成一长串垃圾（把链接里后面几个参数也吞了进来）。
- **问题在哪**：①弹窗等待探测的那一层把「超时」和「等待被取消」混成了
  同一种失败——探测完成回主界面的那一刻等待被取消，成功结果就被当失败
  扔掉；②从链接参数推导文件名的解析是先把整个链接参数解码再抓，抓取
  不懂得在参数边界停下。
- **本版改法**：①探测改到下载器自己的作用域里跑，与弹窗的开合 / 重组
  脱钩，弹窗只负责等结果——等被取消了，重新打开还能直接拿到那份已完成
  的真实结果；全链只保留一处 20 秒封顶，超时才算超时。②文件名推导改成
  先按参数切开、逐个解码再提取，并在参数边界处截断——对出问题那条真实
  链接自检过，输出恰好是 `Marea-release-signed.apk`。③弹窗落定后多打一
  行「最终展示态」日志（文件名 / 大小文案 / 主按钮文案），下次真机一看
  日志就知道弹窗里实际显示的是什么。

## [1.8.28-fork.15] - 2026-11-09

### 修复：点下载链接还是不弹框（fork.14 没堵住的那条路）

- **问题在哪**：fork.14 只在「从别的 App 点链接进 Marea」这条外部入口加了
  判定；但在 **Marea 里面浏览网页时点下载链接**（比如在 GitHub 网页里点
  APK 资产），走的是另一条路——链接被当成普通网页打开，变成一个下不动、
  什么也做不了的死页，下载框根本没机会出现。
- **本版改法**：把文件形态判定补到**所有进网页的路口**——网页内点击、
  地址栏 / 书签 / 历史打开、新窗口链接，三处都会先看一眼目标是不是直链
  下载（下载域名、路径扩展名、链接参数里藏的文件名，三类特征与 fork.14
  一致），是就取消打开、直接拉起原有的下载确认框。**分发规则仍排在
  判定之前**，规则命中照样先按规则送出，优先级没变；服务器跳转后的
  附件响应仍有原下载回调兜底。各路口都留了诊断日志，下次真机再有问题，
  能直接从日志里读出链接走了哪条路、在哪一环出的岔子。

### 修复：下载框弹出来了，却卡在探测那一步

- **真机证据**：外部链接的分诊其实是通的——弹窗能被拉起、能画出来；坏在
  弹窗打开后的**探测**：对 GitHub 签名直链这类地址，探测迟迟不完成 / 失败，
  弹窗就一直停在「探测中」，最后只剩「在浏览器打开」一条路，点出去又把
  直链当网页打开成死页。
- **本版改法**：①已知下载主机（GitHub 的 release-assets 等）**跳过 HEAD、
  直接用 Range 请求**拿大小和文件名，服务器不理 Range 回全文也认；
  ②探测加了 **20 秒封顶**，超时 / 失败明示「探测失败」，绝不无限转圈；
  ③**兜底铁律**：探测失败时主按钮变成「**直接下载**」——文件名直接从
  链接参数里推导（签名链接把真名藏在参数里），拿链接就能下，不依赖探测
  结果；「在浏览器打开」只是附加选项，永远不是唯一出口，按钮也不会
  因为探不到大小被锁死。探测全程留了诊断日志（每次尝试的方法、响应码、
  最终结果与失败原因、按钮点击），下次有问题能直接定位。

### 修复：启动页还是有图标（fork.14 的空图没生效）

- fork.14 把启动图换成了一个「空矢量图」，真机上厂商的启动屏绘制不认
  这种空矢量、又回退显示了应用图标。本版换成一张**真正的全透明图片**
  （位图）作为启动图，日间 / 夜间两套主题都已指向它，并核对了打包后
  生效的主题属性确实指向这张透明图。桌面日夜图标照旧没动。

## [1.8.28-fork.14] - 2026-11-09

### 启动页去掉图标

- **启动屏不再显示图标**：打开 App 的系统启动画面只剩与底色一致的纯色，
  不再出现图标。只是启动画面这一处——**桌面上的日夜图标完全没动**。

### 外部链接点开能弹下载框了（默认浏览器场景）

- **以前的问题**：Marea 设为默认浏览器后，从 GitHub 等 App 点 APK 直链，
  链接被系统直接塞给主界面当网页打开，下载确认框出不来（fork.7/8 就查实
  了：这类签名直链没有文件扩展名、没有 MIME，弹窗的系统入口轮不上）。
- **本版改法**：主界面接住外部链接后，先过分发规则（规则优先不变），
  规则没接的再按形态判定——命中既有下载域名（GitHub 的 release-assets 等
  三家）或带文件扩展名特征（含藏在链接参数里的文件名，如
  response-content-disposition 里的 filename=xxx.apk）的，**由主界面在
  应用内直接拉起原来的下载确认框**（探测大小、改文件名、「添加 / 下载」
  都不变）；探测发现其实是网页的，照旧有「在浏览器打开」回主界面。
  普通网页链接一律不拦，不用担心误劫持。

### 下载队列

- **同时进行的任务数可设**：下载页配置里新增「同时下载数」（1~5，默认 3）。
  超过上限的新任务进**排队等待**状态（列表显示「等待下载」，通知也有），
  前面的任务完成 / 失败 / 被暂停后自动递补，不用守着手动点。
- 排队状态会落盘：进程被杀后重启，排队中的任务按「已暂停」恢复，点继续
  重新入队；在设置里把同时数调大，等待中的任务会立刻开跑。

### 动态分片 + 自动重试

- **分片会自己变多**：初始分段数按文件大小分档（小文件少段、大文件多段，
  仍受设置里的线程数上限约束）；下载过程中如果有分段早早下完、空闲下来，
  它会去把**剩余量最大的那段从中劈开**接手一半，慢段不再拖住整单。
  分段表格式没变，以前下了一半的任务照样按老进度续传。
- **自动重试分级**：网络错误、服务器 5xx / 429 这类先在分段级重试，再到
  任务级按 2 秒 / 5 秒 / 15 秒退避自动重试（最多 3 轮），期间列表与通知
  显示「重试中」；403 / 404 这类重试也没用的，直接标失败并写明原因。
  服务器半路断流（长度对不上）也会被识别成可重试，靠续传补齐，不会把
  残缺文件当下完。

### 下载速度与剩余时间

- 下载列表和实况通知的进度文案都带上**实时速度和预计剩余时间**了，
  形如「45% · 120.5 MB · 3.2 MB/s · 剩余 约 2 分钟」；刚开始没速度样本
  时只显示百分比，剩余不足 1 分钟会直说。实况通知的分段进度条不变。

- 真机验证点：①冷启动 App，启动画面应只有纯色、无图标（桌面图标不变）；
  ②保持 Marea 为默认浏览器，在 GitHub App / 网页点一个 Release 的 APK
  直链，应弹出下载确认框（而不是当网页打开）；③连下 4 个以上文件，
  第 4 个起应显示「等待下载」，前面的完成一个它自动开跑；④下载中途
  断网再恢复，应能看到「重试中」并自动续上；⑤下载列表与通知里应能
  看到速度和剩余时间。

## [1.8.28-fork.13] - 2026-11-09

### 工具菜单：新增「收藏夹」入口 + 「收藏」按钮状态化

- **新增「收藏夹」入口**：底部工具菜单里在「收藏」旁边多了一项「收藏夹」
  （文件夹图标，与菜单其余项同为 Glass 风格），点开直接进已有的书签页
  （与设置里的书签入口同一页：分组、搜索、点开、删除、导入导出都在）。
  老用户升级后它也会落在「收藏」旁边，不会跑到菜单队尾；之后仍可按
  原有方式长按拖动排序或隐藏。
- **「收藏」按钮状态化**：打开菜单时按当前网页在收藏夹里有没有来显示——
  没收藏过是空心爱心 +「收藏」；已收藏则换成**实心爱心** +「已收藏」，
  并用主题色点亮。miuix 图标集的心形只有描边粗细变体、没有实心版，
  实心爱心是按同尺寸自绘的填充图标。
- **已收藏时点击 = 取消收藏**：以前点「收藏」只会重复添加；现在已收藏的
  网页再点一下即从收藏夹移除，重新打开菜单会回落为「收藏」状态。
- **隐私空间不串**：收藏状态的判定、收藏夹列表、添加/移除全部走当前
  空间的书签存储——隐私模式里只看隐私空间的书签，普通空间同理。
- 真机验证点：①打开一个没收藏过的网页，菜单应显示「收藏」+ 空心爱心，
  旁边有「收藏夹」；点「收藏」后重新打开菜单，应显示「已收藏」+ 实心爱心；
  ②点「收藏夹」能打开书签页且能看到刚收藏的网页；③在「已收藏」状态下
  再点一次，网页应从收藏夹消失；④隐私模式里重复以上步骤，只动隐私
  空间的书签。

## [1.8.28-fork.12] - 2026-11-09

### 收口：恢复口令掩码 + 地址栏口令改开关式

- **隐私闪退已收口**：fork.11 的整页克隆经真机确认——隐私设置页不再闪退、
  可以正常打开和设置口令。本版是收口版，只做下面两件事，其余零改动。
- **恢复口令掩码**：fork.11 为结构对齐曾临时把口令输入改成明文，本版给三个
  口令框加回掩码显示（PasswordVisualTransformation）与密码键盘
  （KeyboardType.Password）。当年与掩码一起被摘掉的还有一个焦点监听修饰符，
  本版**不带回**——它当年只用来挂诊断日志、本无功能必要；闪退真凶当初没有
  逐个隔离，这样恢复最稳妥：掩码回来，嫌疑最大的那件不回来。
- **地址栏口令改开关式（新需求）**：以前在地址栏输口令只能「进入」隐私模式，
  退出要去设置页点按钮，或等切后台 / 锁屏自动退出。本版起：**已在隐私模式时，
  在地址栏再次输入同一口令即退出隐私模式、切回普通空间**。进与退走同一个
  口令判定，命中口令的输入照旧不当搜索词、不进历史；输错仍当普通搜索词，
  不给任何提示。设置页里的进入 / 退出按钮保留作备用入口，切后台 / 锁屏
  自动退出不变。
- 真机验证点：①隐私设置页打开不闪退，输口令时是掩码显示；②地址栏输口令
  进入隐私模式后，再在地址栏输一次同一口令，应退出回普通空间（有「已退出
  隐私模式」提示）。

## [1.8.28-fork.11] - 2026-11-09

### 隐私设置页闪退：fork.10 结论被真机推翻，本版改走结构克隆整体排除

- **先认错**：fork.10 按 fork.8 墓碑把闪退定为「自动更新拉取的后台线程原生崩溃」，
  但 fork.10 已把自动更新拉取删光、真机点开隐私设置页**仍然闪退**（组成完成后约
  0.4 秒 CRASH_NATIVE）。fork.10 的新墓碑也复核过：28 条线程全在空闲等待、没有
  深递归栈，「stack overflow」只是调试器的启发式提示。真凶仍未定位，本版不再做
  单点猜测。
- **本版打法——整页克隆**：把隐私设置页按**链接分发设置页**（真机大量用过、确认
  不崩）逐件同构重写，一次性消除全部结构差异：骨架（Scaffold + 内容 Box）、
  玻璃顶栏、背景双 backdrop 的用法、卡片（统一为分发页的外距与 14dp 内距）、
  输入框组件与调用形态、确认弹窗的位置（移进内容 Box，与分发页的弹窗同位置），
  全部与分发页同款同用法；只保留隐私页的业务内容——口令设置 / 修改 / 清除、
  状态与隔离范围文案、进入 / 退出按钮，及全部既有 Diag 步进日志。
- **为结构对齐做的诊断取舍（如实说明）**：输入框改为分发页编辑器的确切用法后，
  本版口令输入**明文显示**、不弹密码键盘，字段的获焦日志也随之去掉。这是临时
  取舍，定位收口后恢复口令掩码。另外新增一条存活探针日志：页面打开满 2.5 秒
  会在 diag 里打一行 `Privacy: page alive +2.5s`。
- **没动的东西**：更新链路（fork.10 的手动直连检查保留）、下载、规则、图标
  全部零改动；fork.9 的 Profile 检测启动预热、墓碑原文转存保留。
- 真机验证点：打开设置 → 隐私与安全 → 隐私模式，页面能停住、可正常设置口令，
  且 diag 里出现 `page alive +2.5s`，即为本版过关信号；若仍闪退，差异只剩导航
  目的地注册本身，下一版从那里收口。

## [1.8.28-fork.10] - 2026-11-09

### 闪退真因（已实证）：自动更新拉取在后台线程原生崩溃，与隐私模式无关

- **真凶**：fork.8 崩溃的原始墓碑这次解析出来了——崩溃线程是后台线程 pool-7-thread-1，
  死在给 GitHub 做 TLS 握手的地方（conscrypt 段错误）；Java 侧入口只有一个函数：
  更新检查的拉取（`AboutScreenKt.fetchReleaseFrom`，直连 + 5 个公共镜像在共享线程池
  并行竞速）。App 自有代码帧只有这一个，没有隐私、没有玻璃、没有 WebView 的任何帧。
- **为什么一直被误判成「隐私模式闪退」**：这条拉取被做成了**自动触发**——App 启动约
  1.5 秒后就自动查一次更新（BrowserScreen 的启动协程）。它的线程约 1~2 秒后崩溃、
  整个进程陪葬，而那段时间用户正好打开设置、点进隐私模式页面，于是每次都像是
  「一进隐私页就闪退」。隐私页本身没有问题，fork.9 对隐私页的审计结论（Profile 检测）
  已被本版证据排除：启动预热跑了两次都正常返回。
- **本版修法**：
  - **取消一切自动更新拉取**：启动、进设置、进关于页都不再自动发请求。更新检查只剩
    一个入口——设置 → 关于 → 点「检查更新」按钮时才查。自动检查的启动协程与「发现
    新版本」底部弹窗一并删除。
  - **砍掉镜像竞速**：检查与下载安装包都只直连自己仓库（`api.github.com/repos/
    Yuxiximyxx/Marea` 与 GitHub 官方下载域），不再经过任何公共加速镜像，也不再多线程
    并行探测挑线路。
  - **拉取隔离**：手动检查的请求改走专用单线程（2MB 栈）执行，连接与读取超时各 8 秒；
    失败只提示「检查失败」，不存在拖死进程的路径。
- **没动的东西**：油猴脚本图标拉取对 GitHub 图源的镜像加速保留原样（与本崩溃无关的
  另一条功能线；本次崩溃出在更新链路）；fork.5~9 的隐私模式、Diag 日志、墓碑原文
  转存全部保留。
- 真机验证点：装上后打开设置 → 隐私与安全 → 隐私模式，应不再闪退、可正常设置口令；
  设置 → 关于 → 点「检查更新」，应能直连查到（或提示已是最新）；App 启动与日常使用
  不应再出现约 1~2 秒后的无故闪退。

## [1.8.28-fork.9] - 2026-11-09

### 隐私模式设置页闪退：定向审计 + 按构造修复（本版只修这一处）

- **三次真机 diag 的一致模式**：设置页入口点击 → pushPage → 三个区块全部组成完成，之后
  1.4~2.0 秒进程死亡（ApplicationExitInfo = CRASH_NATIVE / SIGSEGV），其间零交互日志
  （输入框焦点、按钮点击、onDispose 都没触发），JVM 无异常、无 crash.txt。
- **定向审计结论**：把本页能摸到的调用逐个列全并与不崩的兄弟页（指纹保护页 / 分发规则页 /
  设置主页——三者与本页共用同一套 Scaffold、玻璃顶栏、双 backdrop、miuix TextField）
  对照后，共享组件全部排除；本页**独有**的调用只剩：口令保险库的 SharedPreferences 读
  （纯 Java）、`PrivacyMode.active` 状态读（纯 Compose），以及一个原生接触点——
  `WebViewFeature.isFeatureSupported(MULTI_PROFILE)` 多 Profile 检测。且本进程里这个
  检测的**首次调用恰好发生在本页组合阶段**（其余调用方都要等隐私空间真正切换后才走到，
  而用户从未成功进入过）。该机型 WebView 供应商回 reported true。死亡延迟与组成时刻
  挂钩、与会话年龄无关——**该检测列为头号根因嫌疑**（机制未完全实证，按构造消除）。
- **按构造修复**：隐私设置页改为零原生接触的哑页面——
  - 多 Profile 检测移到 `MainActivity.onCreate` 启动时、主线程上预热一次并缓存
    （前后各留一行 Diag 便于复测对时）；设置页改为由调用方传入只读缓存的 Boolean 显示，
    页面内不再调用任何 WebView / Profile API；
  - 页面内本就没有 delay 型副作用与自动聚焦，本版亦未新增；口令的设置 / 校验 / 清除
    保持纯 Java 实现（PrivacyVault）不动；空间切换时 applyPrivacySpace 的真实判定不变。
- **墓碑兜底改原文转存**：fork.8 的正则摘录在该机型墓碑格式上两次没摘到段。本版改为把
  `getTraceInputStream()` 内容**原文**（截断约 64KB）整段写到同目录 `tombstone.txt`，
  diag 只留一行指针——万一再现，原文件直接可读。
- fork.6~8 的全部加固与步进日志保留不回退；下载侧本版不动。
- 真机验证点：装上后点设置 → 隐私与安全 → 隐私模式，页面应能停住并可设置口令、地址栏
  输入口令可进入隐私模式；若仍崩，把 diag.txt 与同目录 tombstone.txt 一起回传。

## [1.8.28-fork.8] - 2026-11-09

### 下载：新增按域名接的过滤组（实修，依据 fork.7 真机 diag）
- fork.7 真机证据：GitHub 点 APK 后链接以 VIEW 意图直达浏览器主界面，实际 URL 是
  `release-assets.githubusercontent.com/github-production-release-asset/...` 的签名直链——
  **文件名只在查询参数里（rscd=attachment; filename=…），路径里没有 .apk 扩展名，意图也不带 MIME**，
  所以 fork.7 的 pathPattern 组与 MIME 组都匹配不到，只剩主界面一个候选，没有选择器、直接进浏览器。
- 给 DownloadDialogActivity 新增第四组 intent-filter：VIEW + DEFAULT + BROWSABLE + http/https +
  按主机接收（`release-assets.githubusercontent.com`、`objects.githubusercontent.com`、
  `codeload.github.com`），不带 pathPattern。这三个域名只分发下载文件，全路径接收安全。
  GitHub 类签名直链今后靠这组域名规则命中；原三组（SEND / MIME / 扩展名）保留不动。
- 真机验证点：在 GitHub 点 release 资产，应出现系统选择器（两个 Marea 入口选「下载」并设总是）
  或直达下载弹窗。

### 隐私闪退：提取原生崩溃墓碑（本版只取证 + 埋点，不猜修）
- fork.7 步进日志实证：隐私设置页入口点击 → pushPage → 页面组合完成全部正常，约 1.6 秒后进程死亡；
  ApplicationExitInfo 回溯为 **CRASH_NATIVE + status 11 (SIGSEGV)**、前台进程。也就是说不是
  JVM 异常（这同时解释了为什么一直没有 crash.txt），是原生层段错误，死点在页面组成之后。
- **墓碑转存**：启动时若系统记录里有 CRASH_NATIVE，除原有退出原因回溯外，再用
  `ApplicationExitInfo.getTraceInputStream()` 读系统留的 tombstone，把 Build fingerprint、
  进程行、signal/fault addr 行、Abort message 与 backtrace 前 24 帧转存进 diag.txt
  （扫描与转存都限量；读不到/流为空也会在 diag 里留一行原因）。
- **交互步进日志加密**：隐私设置页三个区块（状态卡 / 口令输入区 / 隔离范围）各有组合完成一行；
  口令输入框获得焦点、每个按钮（进入 / 退出 / 保存 / 清除入口 / 取消 / 确认清除 / 返回）点击、
  页面 onDispose 各一行——下次复测就能把死点夹在最后两个动作之间。
- fork.6/7 的全部防御加固（PrivacyVault 读写兜底、profileSupported 进程级缓存、
  applyPrivacySpace 去重、Diag 追加 + 同步落盘 + 退出回溯）保留不回退。
- 下一步：等本版真机复测回传新 diag（里面应有墓碑关键段），再定点修 fork.9。

## [1.8.28-fork.7] - 2026-11-09

诊断加固版：fork.6 后真机复测，隐私设置页一点仍闪退、外部下载弹窗仍不出现，且回传的 diag.txt
只有一次冷启动的 5 行、同目录没有 crash.txt。两轮盲修已失败，本版不猜修，先把取证做扎实，
等下一份 diag 回来再定点修。

### 诊断日志（Diag）取证改造
- **改追加模式**：此前每次冷启动都把 diag.txt 清空重写——在外部 App 点下载那次会话的日志，
  被之后一次普通冷启动直接覆盖销毁，回传文件里自然一条分诊日志都看不到。现在跨会话保留，
  仅当文件超过 1MB 才在启动时清掉重开。
- **每行同步落盘**（flush + sync），进程猝死也尽量不丢最后一步。
- **退出原因回溯**：启动时用 ApplicationExitInfo 把系统记录的上一次进程退出原因
  （原生崩溃 / ANR / 被杀 / 正常退出，含时间与描述）写进 diag，配合「没有 crash.txt」
  一起判断隐私页闪退到底是原生崩溃、进程被杀，还是页面根本没走到组合。
- **步进日志**：隐私路径——设置页入口点击、导航调用前后、隐私页组合开始、首帧完成各一行；
  下载路径——外部链接进入主界面时先把 action 与完整 URL 原样落盘（在任何过滤之前），
  分诊判定结果各一行；下载弹窗作为独立接收口（见下面重构小节），其 onCreate 与首帧组合各一行。
- **顺手修复**：DownloadDialogActivity 此前从不初始化诊断日志，进程被直接拉进弹窗时
  它内部的日志会被静默丢弃，已补初始化。

### 下载入口按 ABDM 结构重做（替代 fork.5/6 的「主界面分诊转弹窗」）
- 研究结论（对 ABDM 官方 v1.11.4 发布包 aapt 实证）：它根本没有「主界面分诊转拉弹窗」
  这一步——透明弹窗 Activity 由系统按 intent-filter **直接**唤起。fork.5/6 两轮真机
  都死在这条转手链上，本版照 ABDM 的结构整体重做：
- **DownloadDialogActivity 改为「接收口 + 弹窗」二合一**：exported=true、透明主题
  （半透明 / 透明背景 / 无标题 / 关 dim / 无动画）、standard 启动模式；删掉 fork.5 设的
  taskAffinity="" + singleInstance + excludeFromRecents——恰是 ABDM 完全没用的那套。
- **三组 intent-filter**：① SEND 分享 + */*（正文里抽出第一个 http(s) 链接）；
  ② VIEW + DEFAULT + BROWSABLE + http/https + MIME */*；
  ③ VIEW + DEFAULT + BROWSABLE + http/https + host * + **pathPattern 家族**——
  42 个扩展名（沿用现有文件判定集）每个 5 个变体（裸扩展名 / 带查询串 / 文件名含 1~3 级点号），
  与 ABDM 同法。
- **MainActivity 外部链的「分诊转弹窗」整条删除**：入口层不再预判是否文件；分发规则
  对外部链接的处理仍走 MainActivity 原路径不动。两个入口靠 filter 形态共存——普通链接
  只进主界面，扩展名 / MIME 链接在系统选择器里与主界面并列。
- **预期说明（首次使用）**：装上本版后，第一次在其它 App 点这类下载链接会出现系统
  选择器，里面有两个 Marea 入口（浏览器主界面与「下载」）——选「下载」并设为「总是」，
  之后同类链接直达弹窗。若之前给浏览器设过默认打开，可能需要按系统提示重新选一次。
- **弹窗内逃生口**：探测发现下到的其实是网页（Content-Type 为 text/html）时，
  弹窗多出「在浏览器打开」，把链接交回主界面；探测同时回填重定向后的最终 URL，
  文件名与实际下载都以最终地址为准。站内 WebView 下载拦截维持现状不变。

### 保留 fork.6 的全部加固
- 隐私路径的异常兜底、多 Profile 检测进程级缓存、setProfile 防重复调用、下载弹窗改
  onResume 延迟启动带失败回退、启动屏与应用级图标换新——一项未动、未回退。

## [1.8.28-fork.6] - 2026-11-09

修 fork.5 真机反馈的三处问题：隐私设置页入口闪退、外部下载悬浮弹窗不出现、启动屏仍是旧图标。

### 隐私模式：入口路径全段防御加固
- 设置 → 隐私与安全 → 隐私模式 在「还没设口令」的初始状态下打开即闪退。静态审计把进入路径逐段核过：
  导航注册、页面骨架组件与其它设置页共用且正常，口令保险库与多 Profile 检测本身也有防护，
  没有定位到单一必崩点；本版把这条路径全段加固后发版复测——
  口令保险库（PrivacyVault）的全部存储读写改走异常兜底（异常按「未设置 / 校验不通过」处理，绝不冒泡）；
  多 Profile 支持检测（WebViewFeature）改为进程级缓存、只算一次，设置页组合阶段不再反复裸调厂商 WebView 的检测 API；
  隐私标签绑定 Profile 前先判状态未变才调用（setProfile 对同一 WebView 重复调用必抛异常，不再只靠 catch 兜底），
  绑定失败写诊断日志并降级为共享 Cookie，不许把进程带崩；设置页初始状态读取全部消毒，并留了进入日志便于复测定位。

### 新建下载悬浮弹窗：修「点了没反应」
- 根因在启动时序：fork.5 在 MainActivity.onCreate 里判定直链后当场拉起弹窗、紧接着 finish()（冷启动），
  或在 onNewIntent 里拉起后立即 moveTaskToBack（已运行），两种时序都会把弹窗的启动吞掉 / 一起退到后台，
  且整条链没有任何兜底出口，链接就这么无声消失。已确认判定层没有问题（GitHub releases/download 直链
  与 release-assets 主机都实测命中），与分发规则无关（用户那条 GitHub 规则未启用）。
- 改法：LinkRouter 只做判定、把结果交回 MainActivity；弹窗改到 onResume（Activity 真正到前台）再启动；
  启动失败自动回退为进浏览器打开该链接——分诊的每个出口（弹窗 / 规则送出 / 进浏览器）都有可见结果。
- 附带修冷启动初始化顺序：Downloader.restore 与 LinkDispatch.init 提到分诊之前（此前在分诊之后，
  冷启动下 match() 因未初始化恒不命中，规则链在冷启动全程静默失效）；DownloadDialogActivity 自身的
  恢复 / 初始化改走异常兜底；分诊各出口补诊断日志。

### 启动屏图标换新
- fork.5 只把桌面别名（IconDefault / IconNight）换了新图标，**应用级图标仍指向上游旧自适应图标**
  （M 字标），系统启动窗口等按应用级图标取图的地方就还是旧图。本版应用级 icon / roundIcon 改指日间新稿；
  同时系统启动屏主题的 windowSplashScreenAnimatedIcon 原先被上游设为空图，本版日间主题改指新图标日间稿、
  夜间主题改指夜间稿，与桌面图标同一套。

## [1.8.28-fork.5] - 2026-11-09

五件事打包：链接分发规则整理、新建下载悬浮弹窗、更新指向自家仓库、隐私模式、日夜图标接入。

### 链接分发「整理规则」
- 规则页新增「整理规则」入口（底部弹窗，形态对齐 LinkGo 的一键整理）：
  - **排序方式（多选维度 + 「应用排序」）**：按目标应用归类（相同目标包名的规则聚成一组、目标为空自成一组，组序由组内最靠前规则的名次决定）、已启用的排在前面、按规则名称 A–Z（中文按拼音序）。组合为稳定排序叠加：归类最外层，组内依次为启用优先 → 名称序 → 匹配精度兜底（精度启发式：正则整行 > 域名 > 包含子串为基线，带锚点加分、模式串越长越优先、通配越多越靠后）。应用后真正重排并落盘；面板明确提示「规则顺序即分发优先级」
  - **失效规则清理（未安装应用检测）**：本地用 PackageManager 逐条检测规则目标包名是否已安装（目标为空＝系统选择的规则豁免），以红色文案展示「检测到 N 条规则的目标应用在本机未安装」；「一键停用」把这批规则全部停用，「移到末尾」把它们整体移到列表末尾并保持相对顺序；操作后即时刷新计数与列表并落盘
  - 检测需按任意用户自填包名查安装状态，Manifest 为此新增 **QUERY_ALL_PACKAGES** 声明（Android 11+ 包可见性的硬性要求，`<queries>` 覆盖不了自填包名）；查询只在本地进行、结果只显示计数，不出设备。分发引擎判定逻辑、导入与预置规则本次未动

### 新建下载悬浮弹窗（外部下载不再跳进浏览器）
- MainActivity 收到外部 VIEW 链接先过 LinkRouter 分诊：分发规则（非确认型）命中直接送出；
  DOWNLOAD 规则送出失败则带改写地址打开弹窗；URL 形态是直链下载（常见文件扩展名 / 已知下载主机）直接弹窗；
  其余普通链接照常进浏览器。被分诊处理时 MainActivity 不进主界面、不建标签页，处理完回原 App。
- 新增透明 Activity（DownloadDialogActivity，独立任务、不进最近任务）承载 NewDownloadSheet：
  标题「新建下载」、完整 URL + 复制、可编辑文件名、文件大小异步探测（HEAD 优先、Range GET 兜底，
  未知可重探；探测带回的 Content-Disposition 文件名只在用户未手改时覆盖）、
  底部「添加」（只建 PAUSED 任务落盘）/「下载」（立即开始，走原前台服务与 Live Updates 通知）两键。
  弹窗用 App 自己的 MIUIX Glass BottomSheet 组件，与浏览器内弹层同一套视觉。
- 站内点击下载维持原有确认框，不弹窗打扰。

### 更新指向自己的仓库
- 关于页的项目地址与 Releases API 改为 Yuxiximyxx/Marea；更新包落盘文件名改 Marea- 前缀。
- 版本比较核对过：isNewerVersion 按数字段比较，v1.8.28-fork.N 解析为 [1,8,28,N]，fork 序号参与比较，无误报 / 漏报。
- 注意：更新检查仍经 GitHub 加速公共镜像竞速（含 API 与 APK 下载），本期按约定未改动该逻辑。

### 隐私模式
- 设置 → 隐私与安全 → 隐私模式 里设置口令（只存随机盐 + SHA-256(盐‖口令)，无明文）；
  之后在地址栏输入口令并确认即进入，输错按普通搜索词处理、无特殊提示。
- 隔离：书签 / 历史 / 下载各有独立的一套（独立存储键、任务带 space 标记），普通模式不可见；
  隐私下载文件落在 Download/Marea/Private。标签按空间隔离：标签列表只显示当前空间的标签，
  关掉当前空间最后一张不会落到另一个空间。
- Cookie：设备 WebView 支持多 Profile（androidx.webkit MULTI_PROFILE）时，隐私标签在首次加载前绑定
  独立 Profile（marea_private），Cookie / 网站存储隔离，下载 Cookie 也从该 Profile 取；
  不支持时回退共享 Cookie（设置页会明示当前设备属于哪种）。
- 退出：菜单里有「退出隐私模式」、设置页有进 / 退按钮；切后台 / 锁屏自动退出；
  正在进行的隐私下载不中断，记录留在隐私空间。地址栏内有「隐私」小药丸标记当前空间。
- 地址栏左侧有「隐私」小药丸标记，标签数与下载角标也按空间统计，不会串。

### 图标：日夜一对接入（定版稿）
- 「默认」图标换成 Marea 日间稿，并新增夜间别名 IconNight（夜间稿，底板纯 #171717）：
  图标选「默认」时按系统日夜自动启停别名（启动 / 日夜变化 / 离开应用时同步，带状态去重）；
  手动选了其他图标时自动机制不干预，且会确保夜间别名关闭。各密度 mipmap 按定版稿原样生成，未重绘未改色。

## [1.8.28-fork.3]

fork 第三期（基于 fork.2）：

- **链接分发新增「从文件导入」**（设置 → 高级 → 链接分发 → 从文件导入）：系统文件选择器选 JSON，自动识别 **LinkGo 导出格式**与 **Marea 自有格式**（落盘同构），导入条目按文件顺序追加到现有列表末尾，既有规则与预置规则不动；导入完弹出报告（成功/降级条数 + 降级逐条原因）
- LinkGo 转换语义：CONTAINS 直映射包含模式；REGEX 是部分匹配、Marea 引擎是整行匹配，导入时自动包成整行等价式（`.*(?:…).*`，捕获组编号不变）；带 extractPattern 的规则以 extractPattern 作为匹配正则承载（模板分组来源），与 LinkGo「pattern 仅作入口门槛」有差异、报告注明；`targetPackage` 的「包名/类名」合写自动拆分；模板 `{url}`→`$0`、`{n}`→`$n`
- 降级项（报告逐条列明）：模板变换占位符（`{1_url_dec}`、`{url_b64_enc}`、`{1_url_dec_b64_dec}` 等）引擎暂不支持，退化为对应分组原文；短链预解析（resolveShortLink/resolveStrategy）暂未支持，只导入规则主体；预热/启动模式/最近任务排除等 LinkGo 专有字段整批丢弃、只汇总计数。停用的规则导入后保持停用；LinkGo 规则统一给「链接点击」作用域

## [1.8.28-fork.2]

fork 第二期（基于 fork.1）：

- **修复：地址栏打开网盘链接不跳云析**。根因不在规则：预置正则对链接是命中的，断点在拦截路径——一期 CLICK 分发只挂在 `shouldOverrideUrlLoading` 的「主框架 + 有手势」闸门上，而地址栏粘贴回车、外部应用拉起、主页快捷方式打开走的都是 App 自己调的 `WebView.loadUrl`，根本不经过那个回调。现把判定收进浏览器统一的顶层加载入口 `BrowserTab.load()`：凡用户主动发起的顶层加载（地址栏输入/粘贴、外部 Intent、剪贴板/快捷方式/书签/历史打开、长按「打开链接」）先过分发引擎 CLICK 作用域，命中才送出；页面内部无手势跳转与重定向链仍走原闸门，不劫持站内跳转。引擎总开关与「命中先确认」语义不变
- 预置「网盘 → 云析」正则补漏（蓝奏裸主域 lanzou.com、www.lanzn.com、www.lanrar.com、粘贴来的大写链接），并给已装机用户加了内置规则模式串自动刷新（只刷模式，用户改过的启停/作用域保留）
- **下载通知改走 Android Live Updates（原生实况通知）**：API 36+ 用 ProgressStyle 进度样式 + promoted ongoing 申请实况窗，状态栏胶囊显示百分比；分段下载把分段进度映射成 ProgressStyle 的分段（segments）与已完成段边界点（points）；API 36 以下自动落回普通进度通知
- 下载通知改成**每个任务一条**（此前所有任务共用一条互相覆盖）：各自更新进度、各自收尾完成/失败；暂停/继续/取消按钮按任务隔离（顺手修了多任务下按钮 PendingIntent 串扰的隐患）；前台服务只保留一条聚合摘要，全部任务结束后自动停；继续/重试时若服务已停会重新拉起
- Manifest 补 POST_PROMOTED_NOTIFICATIONS（Android 16 实况通知所需声明）

## [1.8.28-fork.1]

fork 第一期（基于上游 v1.8.27-dev）：

- **改名 Marea + 换包名**：应用显示名由 Mafari 改为 **Marea**（意大利语「潮汐」）；applicationId 由 dev.dsh.miuixbrowser 改为 **io.github.yuxiximyxx.marea**（源码包名不变）。本 fork 首次发布、此前从未装机，无数据迁移问题；今后请认准新包名

- 下载器 P0：任务与分段进度落盘持久化——杀进程/重启后任务列表恢复，未完成任务可从分段进度真续传；暂停/失败不再删除分段临时文件（只有手动删除任务才清）；临时文件迁出 cacheDir，冷启动清缓存不再毁续传进度；远端文件指纹（ETag/Last-Modified）变化时自动整单重下
- 下载器：透传 WebView 的 Cookie 与来源页 Referer（连同 UA），登录态/防盗链站点可正常下载
- 新增「链接分发」引擎（设置 → 高级 → 链接分发）：点击链接与下载触发两个拦截点按规则把链接送到指定应用；支持正则整行/域名/包含三种匹配、模板改写（$1 / ${name} / $0）、目标包名+类名（可空走系统路由）、作用域多选、优先级首中即停、总开关、命中先确认、送出失败回退站内打开/内置下载；规则可增删改、启停、排序，带测试链接实时预览；轻应用（WebApp）共用下载分发
- 预置规则包：「网盘 → 云析」一条（夸克/UC/迅雷/百度/139/123/115/光鸭/蓝奏云分享链接 → com.yunx.app），可删可改。GitHub 等下载链接由内置下载器接管，不再预置外跳规则
- fork 自有签名证书发布（与上游包不可互相覆盖安装）


## [1.8.19-dev]

- 调整：liquid glass 下弹窗 / sheet 底部按钮去掉按压放大、拖拽形变与跟指高光（只保留按下变淡）；拖拽形变改用于对话框、sheet、弹出菜单和下拉菜单的大面板（面板无跟指高光）。`GlassDragDeform` 改为公开，下拉菜单在自定义 surface 时开启形变
- 修复：弹窗 / sheet 内容在 popup host 里组合，读不到 `LocalLiquidBackdrop`，导致「首页内容显示」sheet 里的下拉菜单与弹窗内按钮退回 miuix；门面现在把两个 local 重新注入内容
- 调整：liquid glass + 壁纸模糊时，首页卡片的取样层改为模糊后的壁纸（真实下层背景），不再取未模糊原图
## [1.8.18-dev]

- 重构：新增 `AppMaterial.kt` 材质抽象层。三种材质（`MiuixGlassMaterial` / `LiquidGlassMaterial` / `FlatMaterial`）各自实现开关、按钮、弹窗、sheet、菜单、下拉；`AppGlassDialog` / `AppDialogButton` 等门面按「模糊效果」设置转发，调用处无需判断模式
- 调整：弹窗 / 下拉菜单 / sheet 边缘折射与色散加强（lens 高度与强度提高，边缘高光加宽），背景模糊度降低

## [1.8.15-dev]
- 测试液态玻璃组件
- 修复：liquid glass 模式下，所有独立开关（模糊壁纸、已安装脚本 / 订阅源 / 新建脚本弹窗、脚本菜单）改用绿色轨道的 `LiquidSwitch`（新增 `AppSwitch`）
- 修复：所有弹窗 / sheet 底部按钮（`AppDialogButton`）与文字按钮（`AppTextButton`：订阅、添加、安装、保存自定义、完成等）应用液态玻璃底；彩色（主色 / 危险色）按钮叠色不透明度 0.75 → 0.92，降低通透度
- 修改：搜索引擎 sheet「保存自定义」→「使用自定义」；UA sheet 底部「保存」→「使用」，并补上液态玻璃背景；关于页更新弹窗、书签编辑弹窗改走 `AppGlassDialog`
- 调整：弹窗 / 下拉菜单 / sheet 边缘折射与色散加强（lens 高度与强度提高，边缘高光加宽），背景模糊度降低

## [1.8.14-dev]
- 调整：顶栏按钮（返回 / 更多 / 添加）、FAB、对话框底部胶囊按钮在 miuix-glass 与关闭模糊下还原为 miuix-glass 原生组件，只有选「liquid glass」才使用 Kyant 液态玻璃（`LocalBlurMode`）
- 新增：liquid glass 模式的应用范围扩展到下拉菜单（`GlassDropdownPreference` / `GlassPopup`）、底部 sheet、对话框、开关（`LiquidSwitch`：静止为白色滑块，按下 / 拖动变为折射轨道的透明玻璃）；各页面通过 `LocalLiquidBackdrop` 提供采样层，网页态与不支持时自动回退 miuix。miuix-glass 子工程只新增了可选的 `surface` 参数（默认 null，行为不变）

## [1.8.12-dev]

- 新增：设置 → 外观 →「模糊效果」由开关改为菜单：miuix-glass / liquid glass / 关闭模糊（旧开关自动迁移）。liquid glass 模式下，首页卡片（收藏 / 隐私报告 / 最近浏览 / 下载项）与底栏改用 Kyant0/AndroidLiquidGlass 的液态玻璃（折射 + 模糊 + 提亮），取样源仍是未模糊的壁纸；其余页面暂沿用 miuix-glass

## [1.8.11-dev]

- 修复：首页顶部渐进模糊失效——它要模糊的是滚到状态栏下方的首页内容（含卡片），上一版误改成只采样壁纸，现恢复采样整页采集层
- 新增：去广告页顶部加入与指纹保护页同款的「隐私报告」矩形框（累计拦截次数、规则数、保护状态）
- 调整：首页「收藏」标题与其他卡片标题统一为 14sp；收藏磁贴内文字 16sp → 14sp

## [1.8.10-dev]

- 调整：首页所有玻璃（卡片 / 底栏 / 弹层）的取样源统一为未模糊的壁纸原图，不再受「壁纸模糊」开关影响；「壁纸模糊」只作为显示层盖在取样层上；有壁纸时底栏与弹层不再采样含卡片的整页内容，避免重复模糊采样

## [1.8.8-dev]

- 调整：设置 → 隐私与安全 → 指纹保护由底部 sheet 改为独立二级页面（`FingerprintScreen`，新增路由 `AppRoute.FingerprintPage`），与脚本 / 去广告 / 下载页同一套布局，隐私报告、保护项、高级与确认弹窗全部移入页面
- 修复：设置 → 布局 →「首页内容显示」sheet 里的菜单列表多出白底卡片、内边距过大，改为与「网站权限管理」sheet 一致的无底板紧凑列表

## [1.8.7-dev]

- 新增：根目录 `LICENSE`（Apache License 2.0）
- 修复：首页卡片（收藏 / 隐私报告 / 最近浏览 / 下载项）在无壁纸时高光描边不明显——无壁纸下补一圈对角渐变描边（浅色深线、深色亮线）
- 调整：首页「隐私报告 / 最近浏览 / 下载项」取消长按隐藏，改为长按后上下拖动排序（个人收藏按整体大矩形参与排序，长按「收藏」标题行拖动），顺序持久化；拖到屏幕边缘自动滚动
- 新增：上述三张卡片右上角加 ×，点击从首页移除（可在 设置 → 布局 → 首页内容显示 恢复）

## [1.8.5-dev]

- 新增：关于页「依赖版本」——位于「版本」与「本机 UA」之间，按「界面 / AndroidX / 构建工具链」分组，两列紧凑显示各依赖版本（miuix-glass、Backdrop、Compose Multiplatform、Activity Compose、Core KTX、WebKit、Credentials、Browser、NavigationEvent、Kotlin、AGP、Gradle）；版本号由 `app/build.gradle.kts` 统一声明并写入 `BuildConfig.DEP_VERSIONS`，不再在界面里硬编码；「版本」卡中原来手写的 miuix 一行并入此处
- 新增：关于页底部加入 Copyright 信息
- 依赖：androidx.core:core-ktx 1.17.0 → 1.19.1
- 依赖：androidx.credentials:credentials / credentials-play-services-auth 1.5.0 → 1.6.0
- 依赖：androidx.browser:browser 1.8.0 → 1.10.0
- 依赖：Android Gradle Plugin 9.4.1 → 9.5.0（app 与 miuix 子工程同步）
- 依赖：Gradle 9.8.2 → 9.9.0
- 依赖：GitHub Actions——checkout v4 → v7、setup-java v4 → v5、setup-gradle v4 → v6（缓存使用开源的 basic 实现）、cache v4 → v5、upload-artifact v4 → v7、action-gh-release v2 → v3
- 依赖：已是最新、无需变动——androidx.webkit 1.18.0、androidx.activity:activity-compose 1.13.0、androidx.navigationevent:navigationevent-compose 1.2.0、Kotlin 2.4.21、Compose Multiplatform 1.12.2、Backdrop 2.0.1

## [1.8.2-dev]

- 重构：指纹保护改为「origin-scoped document-start 注入 + 原生内联配置」——每个 origin 单独生成脚本并按 origin 注册，配置只存在于脚本闭包，页面无法再询问或枚举其他站点的配置；移除页面可调用的 `MafariAdblock.fp(host, topHost)`（去广告的 `css()` 桥不变）
- 调整：指纹保护只作用于主框架与同源 iframe，跨源 iframe 默认不保护；导航前先注册（loadUrl / 刷新 / 前进后退 / shouldOverrideUrlLoading），重定向与无回调的导航为尽力而为
- 新增：「保护豁免站点」——指纹保护有了独立的豁免列表，不再复用去广告「站点白名单」（升级时一次性复制现有白名单，之后互相独立）
- 调整：WebView 不支持 DOCUMENT_START_SCRIPT 时降级为无参 `MafariFp.fp()`，由原生维护顶层 origin；安全边界弱于主路径，见 docs/FINGERPRINT.md
- 依赖：androidx.webkit 1.14.0 → 1.18.0
- 新增：轻应用接入指纹保护（同一套按 origin 注册；loadUrl / 刷新 / 后退 / 主框架导航前先注册）
- 新增：低频可信通道 MafariTrusted（WebMessageListener）——来源由 WebView 校验，只收主框架、固定 op：指纹读取统计上报、页面请求豁免（必须用户确认，只豁免它自己）；与指纹配置下发完全解耦，不返回任何数据
- 新增：设置 → 指纹保护里显示本次启动以来被处理的读取次数
- 新增：指纹保护 sheet 重排——顶部「隐私报告」卡（自上次开启保护以来处理的指纹读取次数，持久化），「指纹保护」总开关点击展开 Canvas / WebGL / Audio / Fonts 四项（关闭时记住选择，再开启恢复），兜底策略与豁免站点收进「高级」
- 新增：首页「隐私报告」卡（玻璃 blur）：已拦截广告数、已处理指纹读取数、近 24 小时频繁请求摄像头 / 麦克风 / 定位的网站提醒（次数 ≥ 3，只记主机名与时间，无痕不记）；长按可隐藏
- 新增：设置 → 布局 →「首页内容显示」——个人收藏 / 隐私报告 / 最近浏览 / 下载项逐项显示或隐藏；最近浏览、下载项复用隐私报告同一套卡片布局（默认隐藏，无痕首页不显示最近浏览）
- 新增：指纹保护的重定向 / 跨源 iframe 缺口收窄（预注册 + 落地检测 + 明确边界）——按「站点」分组注册（裸域 + `*.站点` 同一份脚本、同一个 seed，覆盖 www ↔ m ↔ login 站内跳转；站点下有豁免条目时不使用通配）；`assets/mafari_fp_prereg.json` 预注册清单（redirects：站点 → 重定向落点；embeds：嵌入方 → 被嵌入的跨源框架，首次导航前批量注册并固定）；脚本按「规则集合 + 允许的嵌入方」校验 self.origin 与祖先链，清单外的跨源 iframe 仍不保护；onPageStarted / doUpdateVisitedHistory 检测「落在未注册 origin」，设置 → 指纹保护 →「未预注册页面的兜底」可选仅记录 / 停止并在保护下重载（默认，带一次性凭证的登录回调除外）/ 停止加载

## [1.8.1-dev]

- 修复：长按广告图片 / 链接只有保存图片、链接菜单，无法标记广告——图片菜单与链接菜单新增「标记为广告」：按长按位置取页面元素，向上找到广告位容器（浮层 / 广告类名 / iframe / ins / 紧贴的包装层），生成唯一选择器后进入「标记为广告并移除 / 仅移除」
- 新增：「脚本」「去广告」页各增加「启用范围」——「在无痕浏览中启用」「在轻应用 / 桌面快捷方式中启用」两个开关（默认开启，行为与之前一致）；去广告的范围同时作用于请求拦截与元素隐藏，不影响指纹保护
- 新增：轻应用支持去广告的元素隐藏——装上 MafariAdblock 桥并以 document-start 注入隐藏脚本（含 iframe，不支持时页面开始 / 加载完后兜底），规则、总开关、「元素隐藏」开关与站点白名单与浏览器共用
- 修复：油猴脚本在轻应用中不生效——轻应用没有安装 GM 桥与脚本注入；现在与浏览器一致：启用的脚本以 document-start 注入（含 iframe），不支持时页面加载后兜底补注入；GM_setValue / GM_xmlhttpRequest / GM_openInTab / GM_download 可用，@require / @resource 自动预取；脚本列表与浏览器共用，受「网页增强」「脚本」总开关控制（脚本改动需重新打开轻应用生效）
- 调整：主浏览器的下拉刷新指示直接复用轻应用的 RefreshSpinnerView（随下拉进度旋转 / 缩放 / 渐显，同一触发距离与触感）；移除顶部重复的拖动刷新区

## [1.8.0-stable]
- 新增：高级->代理 支持HTTP/Socks5
- 新增：高级->缓存清理
- 新增：脚本定时更新功能
- 新增：视频悬浮播放器，智能识别页面媒体流
- 新增：指纹保护，仅用于极限反追踪，不建议开启
- 新增：页面重定向权限管理
- 新增：更多菜单「添加到桌面」从桌面图标打开时进入「轻应用」模式
- 新增：脚本命令快捷菜单，快捷执行脚本指令
- 调整：主浏览器的下拉刷新指示器优化
- 调整：标签列表打开关闭回退前进跳转逻辑
- 调整：脚本页UI
- 修复：地址栏输入 ip:端口被失败为搜索内容的bug
- 修复：轻应用/发送到桌面的快捷方式 浏览不沉浸的bug
- 修复：代理选 SOCKS5 后所有网页打不开的bug
- 修复：重定向判断逻辑，同站判断错误的bug

## [1.7.17-dev]

- 调整：主浏览器的下拉刷新指示直接复用轻应用的 RefreshSpinnerView（随下拉进度旋转 / 缩放 / 渐显，同一触发距离与触感）；移除顶部重复的拖动刷新区
- 调整：更多菜单「发送到桌面」改名为「添加到桌面」，图标改为 [+]
- 修复：地址栏输入 ip:端口（如 192.168.1.1:8080）、域名:端口、localhost:端口、[IPv6]:端口、nas:5000 被当成搜索词；无协议的 IP / localhost / 局域网主机名默认走 http，其余走 https；同时修复以 http 开头的域名（如 httpbin.org）漏补协议

## [1.7.16-dev]
- 修复：轻应用/发送到桌面的快捷方式 沉浸浏览，小白条沉浸，滑动状态栏沉浸

## [1.7.15-dev]

- 新增：更多菜单「发送到桌面」——把当前网页做成桌面图标，图标取网站自己的 icon（优先页面声明的 icon / apple-touch-icon，其次 favicon 服务，全部失败则用站点首字母生成），按自适应图标安全区绘制，不会被桌面裁切
- 新增：从桌面图标打开时进入「轻应用」模式（WebAppActivity）：全屏网页，没有地址栏 / 底栏 / 标签页，在最近任务里作为独立任务显示网站标题与图标；与 Mafari 共用 Cookie 与登录态，沿用代理、去广告网络拦截与深浅色设置，状态栏底色跟随网页 theme-color / 背景色
- 轻应用行为：同站跳转留在应用内；用户亲手点击的跨站链接交给 Mafari 浏览器打开，登录 / 支付等无手势的跨站跳转原地放行；返回键先回退网页历史，到头后退出；支持文件选择、相机 / 麦克风 / 定位（仅限本站）、全屏视频、下载（交给 Mafari 下载器）；不含油猴脚本与元素隐藏
- 首次点击先申请权限：小米 / 红米 / POCO 在首次点击（或权限被拒时）先跳到应用权限页开启「桌面快捷方式」，回来再点才添加；其它系统没有这项运行时权限，由系统的「添加到桌面」确认框确认。桌面不支持固定快捷方式时只提示，不会误加
- 轻应用补齐浏览器的体验：下拉刷新（页面在顶部下拉约 4cm 松手刷新，带触感与顶部旋转指示）、沉浸浏览（状态栏初始留白，向下滚动网页顶满，回顶回落）、手势小白条沉浸（网页铺到小白条下方，仅软键盘弹出时让出底部）
- 清单：新增 INSTALL_SHORTCUT 普通权限与 WebAppActivity（documentLaunchMode=intoExisting，同一网址再点图标回到已打开的页面）

## [1.7.14-dev]

- 修复：代理选 SOCKS5 后所有网页打不开——WebView 的 SOCKS5 不支持认证，上游代理需要账号密码时握手必然失败；现在「认证」对 SOCKS5 也可用，应用在本机 127.0.0.1 随机端口起免认证 SOCKS5 中转（仅 CONNECT，域名交由代理端解析），再向上游做用户名 / 密码认证
- 修复：代理主机里误填 socks5:// 协议头、路径、账号、「:端口」或 IPv6 方括号会生成无效规则；现在自动规范化，IPv6 地址自动加方括号
- 修复：应用代理失败被静默吞掉；现在检查 WebView 是否支持代理覆盖，失败原因显示在代理对话框并写入 diag 日志；相同规则不再重复下发（避免重复重置网络栈中断加载）；HTTP 认证挑战只对 HTTP 代理自动提交账号
- 调整：指纹保护四项（Canvas / WebGL / Audio / Fonts）默认全部关闭；开启任一项时弹出确认框，说明可能引起的问题（细微像素差异、风控 / 验证码异常、检测站点提示被篡改等），确认后才生效
- 调整：WebGL 不再伪装显卡型号（固定型号与真实参数不一致，反而更独特、更易被风控标记），只保留 readPixels / 画布导出加噪
- 调整：Fonts 不再改动 DOM 的 offsetWidth / offsetHeight / getBoundingClientRect，避免影响页面布局；保留 Canvas 文字测量扰动、本机字体加载限制与 queryLocalFonts 拒绝
- 修复：开启指纹保护后，浏览器检测提示「Canvas exception（Canvas 不稳定）」——原先每次读取 Canvas 都叠加新的随机噪声，同一画布连续读两次结果不同；现改为确定性噪声（只取决于站点种子 + 像素在画布中的坐标），同一站点同一会话内重复读取、getImageData / toDataURL / toBlob 之间结果完全一致，换站点或重启应用后仍会变化
- 修复：提示「Canvas Tampering（Canvas 被篡改）」——被拦截的函数改用 Proxy 包装，name / length / 无 prototype / 不可 new 等属性与原生函数一致，Function.prototype.toString 同样改为 Proxy 并按窗口（含同源 iframe）安装，toString() 仍返回原生源码
- 优化：Canvas 加噪更克制——纯色 / 空白画布不加噪（纯色填充读回校验不再失真）；约 1/64 像素的单个颜色通道 ±1，不动 alpha；导出（toDataURL / toBlob / convertToBlob）只改写被扰动的像素，其余由 drawImage 原样拷贝，避免整幅 get/putImageData 往返造成半透明像素误差；WebGL readPixels 同样使用确定性噪声

## [1.7.11-dev]

- 新增：设置 → 隐私与安全 → 指纹保护，点开弹出 glass sheet，内含 Canvas / WebGL / Audio / Fonts 四个开关，拦截对应的浏览器指纹（独立于去广告总开关，去广告站点白名单内不处理）
- 修复：从标签页里点击链接（含长按「在新标签页打开」、target=_blank）打开的新标签，在第一页返回时会先落到该标签的主页，要再返回一次才回到来源标签；现在第一次返回就直接关闭新标签并回到来源标签

## [1.7.9-dev]

- 修复：长按链接 / 图片「在新标签页打开」立即新建并切到新标签页；以前遇到同站链接会复用已有同站标签（常常就是当前标签），表现为没开新标签或直接在当前页跳转

## [1.7.8-dev]

- 修复：同站判定改为按站点（可注册域名）而不是整个 host，m. / login. / www. 等子网站之间的跳转与新窗口不再被当成跨站拦截或弹窗
- 修复：用户亲手点击的跨站 target=_blank 链接直接新标签打开（不再受「同站链接新标签页打开」开关误伤）；开关只管同站新窗口链接
- 调整：网页重定向「总是允许」与「询问后允许」行为一致——跨站跳转在新标签页打开，原页面不动
- 修复：后台标签触发的重定向 / 唤起应用不再被悄悄拒绝并弹 Toast，改为挂起，切到该标签时再询问（超过 1 分钟自动按拒绝处理）
- 修复：网页自动唤起其他应用 / 自动跳转被拒绝（或被拦截）后，不再回退历史把页面「关掉」，始终停留在当前网页；允许跳转到新标签时原页面同样原地不动
- 修复：隐藏 iframe 里的 weixin:// 等应用协议、服务器 302 到应用协议，现在同样受「网页重定向」权限控制；intent:// 正确解析（支持 browser_fallback_url，未安装应用时提示）
- 修复：新建标签页——当前已是同模式空白标签时不再叠出空白卡片；无痕下长按「在新标签页打开」不再落到普通标签；GM_openInTab 补齐接线
- 修复：标签页层级回退——新标签记录 opener，关闭后优先回到打开它的标签，其次最近用过的标签，再其次相邻标签（优先同无痕模式）；关闭后台标签不再改变当前标签；关闭无痕标签回到最近的普通标签
- 修复：回退主页——从主页打开的页面返回到第一页后再返回即回主页，不再翻出进入主页之前的旧历史；主页上再点「主页」不再丢失被盖住的页面；主页状态下页面侧回调不再把页面「顶」出来或写入空历史
- 修复：系统重建 Activity 时不再重复打开当初的外部链接
- 脚本列表：自动识别脚本头的 @version，紧跟在脚本名后加粗显示（名字过长时只截断名字）；副标题与图标信息改为按脚本内容缓存解析
- 优化脚本图标加载：支持 @icon64 / @icon64URL、data: 图标、协议相对与相对路径地址、GitHub 网页地址转 raw；http 先试 https、手动跟随重定向、防盗链 Referer 重试、GitHub 走加速镜像并发；大图降采样；失败 10 分钟内不重复请求；最终回退到脚本所属站点的 favicon（脚本快捷菜单同步生效）
- 新增：支持网页 showSaveFilePicker（File System Access API，需 WebView 132+），弹出系统「另存为」并以页面给定的原文件名边下边存，大文件不再经 blob 占内存
- 修复：blob 下载保持页面指定的原文件名（<a download> / File.name），不再用 UUID 命名，也不再自动补扩展名或改写字符
- 新增：设置 → 网页权限 → 网页重定向（每次使用时询问 / 总是允许 / 总是拒绝），控制网页无用户操作时自动跳转到其他站点或自动唤起其他应用
- 「网页权限」更名为「网站权限管理」，说明文字加入网页重定向；设置页内容沉浸到手势小白条下方
- 网页权限各项选项文案统一为「每次使用时询问 / 总是允许 / 总是拒绝」

## [1.5.17-dev]

- 同站复用标签：已有相同 host 的标签则切换并加载，不再重复开卡
- 更多菜单：仅长按并拖动才展开「隐藏的功能」，长按不拖不进入编辑
- 更多 / 标签 sheet：关闭页面取样模糊与窗口遮罩采样，减轻卡顿（miuix 组件未改）

## [1.5.16-dev]

- 代理弹窗：文案字号统一；代理关闭时仍可配置认证；SOCKS5 时认证开关置灰
- 外部打开链接、关于页/更新页等应用内链接：自动切回浏览主界面并加载

## [1.5.15-dev]

- 修复：`GitHubAccelerate.raceFirst` 中 `ExecutorCompletionService.submit` 类型参数导致的编译失败

## [1.5.14-dev]

- 检查更新与 APK 下载：直连 + 公共 GitHub 加速镜像并发探测，连通者优先

## [1.5.13-dev]

- 修复：`onReceivedHttpAuthRequest` 参数顺序与 `HttpAuthHandler.proceed/cancel` 方法名，消除 1.5.12 编译失败

## [1.5.12-dev]

- 代理弹窗：去掉副标题说明；主机/端口同行；新增认证开关（展开用户名/密码，HTTP 挑战自动提交）

## [1.5.11-dev]

- 新增：设置 → 高级 → 代理（HTTP / SOCKS5，官方 ProxyController）
- 精简本更新日志

## [1.5.10-dev]

- 移除：DNS 管理（WebView 无法单独改写 DNS）
- 修复：`PermissionRequest` 不存在的常量导致 1.5.8+ 编译失败

## [1.5.9-dev]

- 新增：DNS 管理说明与系统私人 DNS 跳转（后于 1.5.10 移除）

## [1.5.8-dev]

- 建议安装脚本精简；标签面板定位并高亮当前页；网页权限补全（含网站通知）
- 脚本卡片副标题显示 `@description`

## [1.5.5-dev] ~ [1.5.7-dev]

- 建议安装脚本、分区改名、副标题 `@description`

## [1.5.1-dev] ~ [1.5.4-dev]

- 补齐 1.5：文件上传、拍照/录像、视频全屏、blob 下载、权限询问
- blob 分片与 createObjectURL 缓存；深浅色同步；全屏横屏

## [1.5.0-stable]

- 主线基线
