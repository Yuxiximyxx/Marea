# Marea

MIUIX 液态玻璃风格的 Android 浏览器。用系统 WebView 渲染，不内嵌浏览器内核；界面是悬浮玻璃底栏 + 沉浸浏览。内置去广告引擎、指纹保护、油猴脚本、多线程下载器、Legado 阅读器和链接分发。

## 下载

到 [Releases](https://github.com/Yuxiximyxx/Marea/releases) 下载最新版 APK 安装。需要 Android 13（API 33）及以上。

应用内「设置 → 关于」可以检查更新，直连本仓库的 GitHub Releases。

## 功能

**界面与浏览**

- 单条悬浮底栏（液态玻璃），随滚动自动隐藏 / 恢复，左右滑动可缩成圆形搜索钮
- 多标签（文字列表 / 卡片两种样式）、前进后退刷新、加载进度
- 定制主页：收藏、最近浏览、下载项等模块可显示 / 隐藏并拖动排序；也可指定主页按钮、启动和新建标签时打开的页面
- 下拉刷新、页内查找、翻译、分享、长按链接菜单；搜索引擎、自定义 UA、壁纸、代理（HTTP / SOCKS5）可调
- 收藏 / 历史 / 下载 / 脚本集中管理

**去广告**（设置 → 高级 → 去广告）

- 自研规则引擎：网络层按规则拦截子资源请求，页面层做元素隐藏，document-start 注入
- 订阅源：URL / 本地文件导入，兼容 Adblock Plus、uBlock、AdGuard 与 hosts 格式，可自动更新
- 自定义规则与站点白名单；长按网页元素「标记为广告」直接生成一条自定义规则

**指纹保护**（设置 → 隐私与安全 → 指纹保护）

- Canvas、WebGL、Audio、Fonts 四项可单独开关：不在源头禁用 API，只在指纹被读出时加扰动
- 「保护豁免站点」可按站点放行；安全边界见 [docs/FINGERPRINT.md](docs/FINGERPRINT.md)

**脚本（油猴）**

- 内置油猴运行时，支持 `GM_*` API 与脚本菜单命令
- 从 URL / 文件导入，自动识别 `.user.js` 链接并弹导入确认，支持一键更新与定期更新

**下载**

- 内置下载器，不走系统下载器：多线程分段下载（服务器支持 Range 时）、断点续传、暂停 / 继续、失败重试
- 文件落到 `/sdcard/Download/Marea`；隐私模式的下载隔离存放
- 浏览器承接外部下载链接时，先弹本应用自己的悬浮确认面板，再由本应用下载

**Legado 阅读器**

- 本地 TXT 阅读：书架、阅读器、目录规则（可按书单独选）、全文搜索
- 普通 / 隐私双空间，各自独立书架与 WebDAV 配置
- WebDAV 同步书架与阅读进度

**链接分发**（设置 → 高级 → 链接分发）

- 按规则把指定链接送到指定应用打开（例如阅读类链接直达对应 App），规则可从文件导入

**隐私模式**

- 独立的标签、历史与下载空间，与普通模式隔离；退出隐私模式时一并收口阅读器等关联页面，不留残影

## 本地构建

需要 JDK 21 与 Android SDK（platforms;android-37.0、build-tools;36.0.0）：

```bash
./gradlew :app:assembleDebug
```

正式版由 GitHub Actions 在打 tag 时构建并发布到 Releases。

## 许可

本项目以 [Apache License 2.0](LICENSE) 发布。内置的 Legado 阅读器代码为 GPL-3.0，见 [NOTICE](NOTICE) 与 `legado/LICENSE`；`miuix/` 子工程同为 Apache-2.0，见 `miuix/LICENSE`。
