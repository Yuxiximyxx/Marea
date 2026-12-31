# Marea epub 强化方案评估（foliate-js）

日期：2026-12-31。结论：**并行接入，不替换 Legado**。epub 默认走 foliate-js 新阅读页，Legado 路径保留兜底（设置可切回），txt/网文阅读完全不动。

## 现状
- epub 入口：文件选择器（text/plain + application/epub+zip）→ Legado 本地书解析（legado/.../localBook/EpubFile.kt）→ Legado 阅读器。Legado 对 epub 的 CSS/排版支持弱：样式被拍平、分页与字体控制粗糙。
- 阅读器交互形态定版冻结：新 epub 页须复用现有交互骨架（顶栏/底栏/目录抽屉/进度），只换渲染内核。

## foliate-js 评估（johnfactotum/foliate-js，MIT，★1.2k，Foliate 桌面版同源）
优点：
- 纯 JS ES modules、无硬依赖、模块化：epub.js 解析 + paginator.js 分页 + view.js 入口；支持 EPUB/MOBI/AZW3/FB2/CBZ。
- 真 CSS 排版：保留书内样式、嵌入字体（含 IDPF 字体反混淆）、脚注、固定版式（pre-paginated）、CFI 定位、目录/页表、全文搜索、选词高亮（overlayer）。
- 不整本载入内存（zip 随机访问，view.js 用 zip.js）；分页器支持分栏、滚动/翻页两种模式。
风险：
- 无正式 release，API 明言不稳定 → 以 git submodule / vendored 固定 commit 引入，不跟随上游自动更新。
- 安全：epub 内嵌脚本必须靠 CSP 封死（script-src 'self'），WebView 侧再关 JS 桥、禁文件访问越界；书籍文件经 content:// 读入 Blob，不落明文目录。
- 字体反混淆需 Web Crypto（secure context）：用 https://localhost 式 WebViewAssetLoader 域或注入 SHA-1 实现，二选一，施工时定。
- 包体积：核心模块 + zip.js 约数百 KB，进 assets 可接受。

## 接入设计（下一版 v1.13.0）
1. assets/foliate/ 放 vendored foliate-js（固定 commit，保留 LICENSE）+ reader.html 壳页（CSP 封脚本）。
2. 新 EpubReaderActivity（MIUIX 骨架同现有阅读器）：WebView 加载壳页，JS 桥只传：打开文件（分片传 Blob 或 AssetLoader 映射本地文件）、翻页、目录、进度 CFI、字号/字体/行距/主题设置；选词菜单走现有 AI 问答入口。
3. 进度与书架：CFI 存现有书架记录的进度字段（加列或复用），目录由 foliate toc 渲染进现有抽屉样式。
4. 设置「阅读 → epub 引擎」：foliate（默认）/ Legado（兜底）；打开失败自动回退 Legado 并提示。
5. 顺带红利：MOBI/AZW3/FB2/CBZ 可同引擎打开（文件选择器加类型），是否开放等小乐拍板，不默认扩大范围。

## 验收
- 真机：大 epub 打开速度、翻页跟手、目录跳转、字号字体切换、深色、进度恢复、嵌入字体书、固定版式书（漫画类）。
- 迭代上限按新功能 10 次口径计。
