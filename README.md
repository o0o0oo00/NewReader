# NewReader

面向中文小说的 Compose Multiplatform 阅读器模块：内置分页排版引擎与一套可直接嵌入的阅读界面，宿主只需要提供章节目录、章节加载器和持久化实现。

`reader/` 是阅读器 KMP 库模块（Android + Desktop JVM），`source/` 是简版 Legado 书源规则引擎，`sample/` 是双端最小示例（本地示例书 + 在线书源阅读）。

<p>
  <img src="docs/images/home.png" alt="示例书架首页" width="300" />
  <img src="docs/images/reader-light.png" alt="浅色阅读界面" width="370" />
  <img src="docs/images/reader-dark.png" alt="深色阅读界面" width="370" />
</p>

> 第一次使用？从下面的 [使用指南](#使用指南) 开始，几分钟就能跑通示例、导入书源并阅读。API 与实现细节在后半部分 [特性](#特性) 与 [宿主接入](#宿主接入)。

## 使用指南

### 1. 运行示例

环境要求：JDK 21（模块字节码目标为 JVM 11）、Android SDK（`compileSdk 36`，`minSdk 29`）。`gradle/wrapper` 会自动下载 Gradle 9.6.1。

```powershell
# 运行 Desktop 示例（数据保存在 ~/.newreader-sample）
./gradlew :sample:desktop:run

# 构建 Android 示例 APK（输出 sample/android/build/outputs/apk/debug/android-debug.apk）
./gradlew :sample:android:assembleDebug
adb install -r sample/android/build/outputs/apk/debug/android-debug.apk
```

> `gradle/wrapper/gradle-wrapper.properties` 默认使用腾讯云镜像下载 Gradle；海外网络可自行将 `distributionUrl` 改为 `https://services.gradle.org/distributions/gradle-9.6.1-bin.zip`（sha256 校验值不变）。CI 使用 `gradle/actions/setup-gradle` 安装官方 Gradle 9.6.1。

### 2. 示例应用怎么用

示例包含四个页面：书架首页、搜索、书源管理、阅读页。本地书和在线书共用同一套阅读界面、设置、书签和进度。

**① 本地示例书**：首页点「继续阅读」打开《古文观止》选读（6 篇公版古文，带段评 / 句评示例）。阅读页点屏幕中间显示菜单与底栏（目录、书签、设置、夜间模式）；开启「点击屏幕左右翻页」后，点屏幕左侧 32% 上一页、右侧 32% 下一页，章末自动进入下一章；长按正文选中段落，点段评气泡查看评论弹层。

<p>
  <img src="docs/images/reader-light.png" alt="浅色阅读界面" width="420" />
  <img src="docs/images/settings.png" alt="阅读设置面板" width="420" />
  <br />
  <img src="docs/images/comments.png" alt="段评弹层" width="420" />
  <img src="docs/images/reader-dark.png" alt="深色阅读界面" width="420" />
</p>

**② 导入书源**：首页点「书源」→ 把书源内容粘进输入框 → 点「导入书源」。支持三种输入：

- **书源 JSON 文本**：从「阅读」(Legado) 导出的书源文件内容，`[...]` 数组或 `{"bookSource":[...]}` 包裹对象都可以，一次可导入多个书源；
- **书源列表链接**：例如 `https://legado.aoaostar.com/sources/71e56d4f.json`（XIU2 合集，22 个书源）；
- **Legado 导入链接**：`legado://import/bookSource?src=https://...json`。

导入后会出现在列表里，可随时开关启用或删除；重复导入同一个 `bookSourceUrl` 会覆盖更新。

<p><img src="docs/images/sources.png" alt="书源管理" width="420" /></p>

**③ 搜索**：首页点「搜索」→ 输入书名或作者（如 `斗罗大陆`）→ 点「搜索」。会并发请求所有已启用书源，结果显示书名、作者、来源书源、分类与简介；也可以直接点「试试搜索」里的词条。搜过的关键词会记在「最近搜索」里（保留最近 8 条，可点「清空」）；还没导入书源或全部禁用时，空状态会直接引导到书源管理。点「加入书架」收藏，或直接点「阅读」（会自动加入书架）。

<p><img src="docs/images/search.png" alt="搜索结果" width="420" /></p>

> 公网书源多数依赖 JS 规则（起点、番茄等），简版会跳过或只取非 JS 部分，所以一次搜索常常只有部分书源出结果（界面会提示「N 个书源出错」）。实测 XIU2 合集里的「酷我小说」（`http://appi.kuwo.cn`，纯 JSON API）可以搜索、拉取 700+ 章目录并完整阅读。

**④ 书架与阅读**：返回首页，「在线书架」列出已收藏的在线书，卡片上会显示上次读到的章节与页码，点卡片继续阅读（恢复上次进度），点「移除」从书架删除并清掉该书的章节缓存。在线阅读与本地书完全一致：目录 / 书签 / 设置 / 点击翻页 / 进度保存。阅读页内按系统返回（桌面按 `Esc`）会先关面板、再收菜单栏，再按一次才返回首页；打开在线书加载目录时按返回可取消。

**离线试用（不用公网书源）**：

```powershell
# 1. 启动本地假书站（监听 8765 端口）
python sample/mock/server.py
# 2. 另一个终端运行 Desktop 示例
./gradlew :sample:desktop:run
# 3. 应用内：书源 → 粘贴 sample/mock/sources.json 的内容 → 导入书源 → 搜索任意关键词 → 阅读
```

> Android 模拟器访问宿主机时，把 `sample/mock/sources.json` 里的 `127.0.0.1` 改成 `10.0.2.2`。示例 APK 已声明 `INTERNET` 权限并允许明文 HTTP（`usesCleartextTraffic`），正式接入请按需收紧。

**数据存在哪**：Desktop 在 `~/.newreader-sample/`，Android 在应用私有目录 `files/newreader-sample/`：

| 文件 / 目录 | 内容 | 说明 |
| --- | --- | --- |
| `sources.json` | 已导入书源 | 示例 `SampleRepository` 管理 |
| `shelf.json` | 在线书架 | 示例 `SampleRepository` 管理 |
| `search_history.json` | 最近搜索关键词 | 示例 `SampleRepository` 管理，最多保留 8 条 |
| `chapters/` | 章节正文缓存 | `JsonFileChapterCache`；首页底部「清除缓存」一键清空 |
| `settings.json` / `progress.json` / `bookmarks.json` | 阅读设置 / 进度 / 书签 | `JsonFileReaderStateStore` |

### 3. 在自己的 App 里用阅读器（`:reader`）

最小调用见 [宿主接入 · 最小调用](#1-最小调用)。预取无需配置，自动生效；要开启本地章节缓存，只需多传一个 `chapterCache`：

```kotlin
val dataDir = filesDir.absolutePath + "/newreader"           // 自己选一个可写目录
val chapterCache = JsonFileChapterCache("$dataDir/chapters") // 或自行实现 ChapterCache

ReaderScreen(
    bookId = book.id,
    chapters = book.chapters,
    chapterLoader = ChapterContentLoader { chapterId -> fetchChapter(chapterId) },
    stateStore = JsonFileReaderStateStore(dataDir),          // 可选
    chapterCache = chapterCache,                             // 可选，推荐
    onBack = { finish() },
)
```

- **预取自动生效**：当前章加载并排版完成后自动预取前后章节——先上后下、每侧最多 3 章、两侧累计约 3 万字（每侧至少保底 1 章）。预取与当前章共享同一份在途请求，同一章不会被重复请求；切到正在预取的章会直接接上等待。
- **内存 LRU**：最近 16 章的分页结果留在内存，超出后淘汰最久未读的分页但保留正文（回来时直接重排，不再请求）。
- **本地缓存流程**：内存 → `ChapterCache` → `chapterLoader`。命中且未过期时**不调用 loader**（断网也能看）；未命中才请求并写回缓存。
- **过期判断**：缓存条目与当前 `Chapter.updatedAt`（毫秒）都有值且缓存更旧才算过期；任一为 `null` 视为永不过期。过期时先展示旧内容，后台调用 loader 刷新，刷新失败继续用旧缓存兜底；内容变化才重排与更新缓存。只有无缓存且 loader 失败才显示加载失败。
- **更新时间从哪来**：目录数据里能拿到章节更新时间就填进 `Chapter.updatedAt`（`:source` 模块已把 Legado 目录规则的 `updateTime`（数值时间戳）映射到 `SourceChapter.updatedAt`）；拿不到就留 `null`。
- **缓存清理**：`chapterCache.clearBook(bookId)` 按书删除，`chapterCache.clearAll()` 清空。缓存不设容量上限，由宿主决定何时清理。
- **可调参数**：预取与 LRU 的默认值在 `ReaderState` 的私有伴生对象里（`PREFETCH_MAX_CHAPTERS_PER_SIDE = 3`、`PREFETCH_MAX_CHARS = 30_000`、`MAX_CACHED_CHAPTERS = 16`）。
- **返回与退出**：阅读器内置 `ui-backhandler`（`reader/build.gradle.kts` 已声明该依赖，宿主无需额外配置），按系统返回 / 桌面 `Esc` 时先关闭设置 / 目录 / 书签面板，没有面板时收起菜单栏，都没有时不再消费、交还宿主处理；宿主也可以继续用 `onBack` 只控制顶部返回按钮。
- 批注（段评 / 句评）、书签、设置、目录、点击翻页都不用宿主实现，数据由 `ChapterContent` 携带。

### 4. 在自己的 App 里用书源模块（`:source`）

`:source` 不依赖 `:reader`，Android / Desktop JVM 通用，可以单独使用：

```kotlin
val sources = LegadoSourceParser.parse(jsonText)             // 解析 Legado 书源 JSON（数组 / 包裹对象 / 单个对象）
val engine = SourceEngine()                                  // 默认 HttpURLConnection 抓取；可传自定义 HttpFetcher

val results = engine.search(sources.first(), "斗罗大陆")      // List<SearchResult>：name/author/bookUrl/intro/coverUrl/kind...
val chapters = engine.toc(source, results.first().bookUrl)   // List<SourceChapter>：title/url/updatedAt
val text = engine.content(source, chapters.first().url)      // 纯文本，段落以 \n 分隔
```

- 三个方法都是 `suspend`；抓取内部已切 `Dispatchers.IO`，解析在调用线程执行，建议在 `Dispatchers.Default` 上调用（示例 app 即如此）。
- 接入阅读器：把 `SourceChapter` 映射为 `Chapter(id = url, title = title, index = i, updatedAt = updatedAt)`，`chapterLoader` 里调用 `engine.content(source, chapterId)` 返回 `ChapterContent(content = text)`。完整示例见 `sample/shared/src/commonMain/.../SampleReaderApp.kt`。
- 规则支持范围与不支持项见下文 [特性](#特性) / [当前版本暂未包含](#当前版本暂未包含)：纯 JS 规则字段返回空，`前缀@js:...` 保留前缀；`searchUrl` 为纯 JS 的书源搜索时直接跳过。

### 5. 常见问题

- **搜不到书 / 提示书源出错**：确认书源处于启用状态；公网书源大量依赖 JS，简版会跳过，换 JSON API 或普通 HTML 规则的书源（如酷我小说、自建测试源）试试。
- **缓存一直不更新**：章节没有 `updatedAt` 时缓存永不过期；需要更新就清缓存（首页「清除缓存」或 `clearBook`）。
- **离线能看什么**：已经读过 / 预取过且缓存未过期的章节可以直接打开；目录本身不缓存，重进在线书需要联网拉目录（进度、书签、设置不受影响）。
- **Android 上加载在线书源**：示例 APK 允许明文 HTTP；正式 App 若只走 HTTPS 可去掉 `usesCleartextTraffic`。
- **运行测试**：`./gradlew :reader:jvmTest :source:jvmTest`

## 特性

- **自研分页排版引擎**：按视口分页、断行、两端对齐、中文自动首行缩进（`　　`），处理 emoji / 代理对字符；纯函数 `layoutPages(...)` 可脱离 UI 单测。
- **双端平台层**：Android 使用 `StaticLayout` / `TextPaint`，Desktop 使用 Compose `TextMeasurer`；公共代码不依赖 `android.graphics`。
- **两种阅读模式**：竖滑（连续滚动，跨章自动衔接）与横滑（分页翻页，带吸附）。
- **阅读设置**：4 套主题（浅色 / 深色 / 护眼 / 暖阳）、字体（默认 / 宋体 / 黑体 / 等宽）、字号与边距档位、行距（紧凑 / 标准 / 宽松）、亮度遮罩、夜间模式开关、长按按段落 / 按句子、点击屏幕左右翻页开关。
- **点击翻页与动画**：开启“点击左右翻页”后，隐藏菜单时点屏幕左侧 32% 上一页、右侧 32% 下一页，中间切换菜单；章内翻页带动画，跨章自动切换，连续点击可打断上一次翻页动画。
- **目录、书签与进度**：顶栏 / 底栏、目录跳转、章节进度滑块、页码与全书百分比进度条；右上角书签按钮一键添加 / 取消当前页书签，书签面板支持跳转与删除；阅读进度按 `bookId` 独立保存，设置与书签全局 / 按书籍持久化。
- **批注能力（可选）**：段评气泡（显示总数、点击回调）、句评波浪线（点击回调）、长按选区回调；不提供数据时就是普通纯文本阅读器。
- **预取与章节缓存**：
  - 预取：当前章优先加载并排版，成功后再预取周边。**先上后下**（往上回翻最容易看到加载中）；**章数 + 字数双上限**（每侧最多 3 章、两侧累计约 3 万字，每侧至少保底 1 章）；同一章只发一次请求，切到正在预取的章会复用进行中的加载。
  - 内存：分页排版结果按 LRU 保留最近 16 章，淘汰分页但保留正文（回来时直接重排，不再请求）；切换字体 / 字号 / 行距时已加载的正文不重复请求。
  - 本地缓存（可选）：传入 `ChapterCache` 后先查缓存，命中且未过期直接使用、不再调用 loader；缓存的章节带 `updatedAt`（来自书源更新时间，如 Legado 目录规则的 `updateTime`），与当前 `Chapter.updatedAt` 比较变旧才算过期，任一为 null 时**永不过期**；过期先展示旧内容再后台刷新，刷新失败仍用旧缓存兜底；只有无缓存且 loader 失败才报加载失败。内置 `JsonFileChapterCache(directory)`（每章一个 JSON 文件、原子写入、不设容量上限，提供 `clearBook` / `clearAll` 手动清理）。
- **桌面交互**：方向键 / `PageUp` / `PageDown` / 空格翻页，横滑模式下鼠标滚轮翻页，`Esc` 逐级关闭面板与菜单。Android 返回键同效（见 [交互一览](#4-交互一览)）。
- **可插拔持久化**：内置 `JsonFileReaderStateStore`（跨平台文件实现，写入使用临时文件 + 原子替换）和 `InMemoryReaderStateStore`，宿主可以实现 `ReaderStateStore` 接入数据库或云端。
- **书源阅读简版（`source/` 模块）**：导入 Legado 书源 JSON（粘贴文本、书源列表链接或 `legado://import/bookSource?src=...` 链接）→ 多书源并发搜索 → 加入在线书架 → 按书源规则抓取目录与正文并交给 `ReaderScreen` 阅读，阅读进度按书独立保存。规则引擎参考了 [MoRead-Windows](https://github.com/RoutineMiku/MoRead-Windows)。
  - 规则子集：CSS 选择器与 `@text/@href/@src/@html/@owntext/@textNodes`、旧版 `class.x@tag.a@text` 语法、`.N` 下标、`!N` / `!N:M` 跳过、`text.文字@attr`、`||` 备选、`&&` 合并、`##正则##替换` / `###`、JSONPath（`$.a.b[*].c`、`..desc`，`@json:` 前缀）与 JSON 字段直读、`{{$.字段}}` JSON 模板（如 `bookUrl: /api/book/{{$.book_id}}`）、单属性规则；`searchUrl` 支持 `{{key}}` / `{key}` / `%s` 与 `{{page}}` 占位，`,{...}` 选项支持 POST、body、headers、charset（单引号写法也兼容）。
  - JSON 书源：`ruleBookInfo.init`（如 `$.data`）与 `ruleBookInfo.tocUrl`（可再套 `{{$.字段}}` 模板）会先取书籍详情再拉目录，`ruleToc` / `ruleContent` 用 JSONPath 逐项求值。
  - JS 规则（`@js:`、`<js>`）不支持：纯 JS 字段返回空；`前缀@js:...` 保留 JS 之前的前缀（如 `{{$.category_name}}@js:...` 仍能取到分类）；`searchUrl` 是纯 JS 的书源搜索时直接跳过。
  - 分页规则：`nextTocUrl`（目录分页）与 `nextContentUrl`（正文分页）会逐页抓取并合并结果，自动去重、跳过回链并限制最大页数（目录 50 页 / 正文 30 页），防止分页规则写错时死循环；正文分页按段落顺序拼接。
  - 编码：书源 `charset` 字段对搜索、目录与正文抓取都生效，未填时按响应头 / 页面 meta 自动探测（UTF-8 / GBK）。
  - 目录 / 正文规则缺失或匹配为空时，使用常见站点结构的兜底选择器；抓取层内置 gzip、常见字符集探测（UTF-8 / GBK）和 JSON 源 headers。

### 当前版本暂未包含

以下能力在当前版本中尚未实现，后续按需补充：

- 书源简版：JS 规则（`@js:`、`<js>`、`{{}}` 表达式）、XPath 规则、发现页、换源、登录与 WebView 验证、漫画。公网书源里相当一部分依赖 JS 规则，简版只能加载非 JS 规则的书源（示例实测：XIU2 书源合集里的「酷我小说」JSON API 全书可搜、可读、目录 712 章）。
- 自动滚动、繁体切换、自定义背景色（只保留真实生效的能力，不放置无效开关）。
- 章内搜索、划词笔记面板（目前仅提供选择 / 批注点击事件回调；示例中通过 `ModalBottomSheet` 演示段评 / 句评弹层）。
- iOS / Web 目标（公共代码与 expect/actual 边界已按多端设计预留，但尚未配置目标与 CI）。
- Maven 发布（当前以源码模块形式集成）。

## 宿主接入

### 1. 最小调用

宿主只需要一个可组合函数入口：

```kotlin
@Composable
fun HostReader(
    bookId: String,
    chapters: List<Chapter>,
    loader: ChapterContentLoader,
    stateStore: ReaderStateStore,
    chapterCache: ChapterCache,
    onBack: () -> Unit,
) {
    ReaderScreen(
        bookId = bookId,
        chapters = chapters,
        chapterLoader = loader,
        stateStore = stateStore,
        chapterCache = chapterCache, // 可选；内置实现：JsonFileChapterCache("$dataDir/chapters")
        onBack = onBack,
        onEvent = { event ->
            when (event) {
                is ReaderEvent.ParagraphCommentClick -> { /* 打开段评面板 */ }
                is ReaderEvent.SentenceCommentClick -> { /* 打开句评面板 */ }
                is ReaderEvent.SelectionChanged -> { /* 长按选区变化 */ }
                is ReaderEvent.ChapterChanged -> { /* 章节切换 */ }
                ReaderEvent.EmptyAreaTap -> { /* 点击空白处 */ }
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}
```

`ReaderScreen` 完整参数：

```kotlin
@Composable
fun ReaderScreen(
    bookId: String,
    chapters: List<Chapter>,
    chapterLoader: ChapterContentLoader,
    modifier: Modifier = Modifier,
    stateStore: ReaderStateStore? = null,
    initialConfig: ReaderConfig = ReaderConfig(),
    onBack: (() -> Unit)? = null,
    onEvent: ((ReaderEvent) -> Unit)? = null,
    chapterCache: ChapterCache? = null,
)
```

- `chapters` 与 `chapterLoader` 在同一个 `bookId` 的阅读会话内应保持稳定（不要随重组变化）；切换书籍时用不同的 `bookId` 重建。
- `stateStore` 为 `null` 时设置和进度只保存在内存中，宿主退出即丢失。
- `chapterCache` 为 `null` 时不落盘；传入 `JsonFileChapterCache(directory)` 后正文先读本地缓存，命中且未过期不再调用 `chapterLoader`。
- `onBack` 非空时顶部栏显示返回按钮，点击时回调宿主；系统返回 / 桌面 `Esc` 由阅读器先处理面板与菜单栏，没有可关闭的遮罩时交还宿主。
- 界面会自行处理状态栏 / 导航栏安全区（`safeDrawingPadding`）与主题配色。

### 2. 章节与批注数据契约

```kotlin
data class Chapter(val id: String, val title: String, val index: Int = 0, val updatedAt: Long? = null)

data class ParagraphComment(
    val paragraphIndex: Int = 0,
    val myCount: Int = 0,
    val totalCount: Int = 0,
    val authorCommented: Boolean = false,
)

data class ChapterContent(
    val content: String,
    val paragraphComments: List<ParagraphComment> = emptyList(),
    val commentedSentenceIndices: Set<Int> = emptySet(),
)

fun interface ChapterContentLoader {
    suspend fun load(chapterId: String): ChapterContent
}
```

- **正文分段**：`content` 按 `\n` 分段；排版时会去掉每段首尾空白（含全角空格）并自动补 `　　` 缩进。空行不计入显示，但保留其在 `split('\n')` 中的下标，`paragraphIndex` 始终对应原始分段下标。
- **段评**：`paragraphComments` 按 `paragraphIndex` 匹配，渲染在该段最后一行的末尾气泡中，气泡文字为 `totalCount`；点击气泡触发 `ParagraphCommentClick(comment)`。
- **句评**：`commentedSentenceIndices` 是**全章连续**的句子序号集合，序号从 0 开始，遇到 `。`、`！`、`？`、`…` 后递增。命中序号的字符会绘制波浪线，点击触发 `SentenceCommentClick(paragraphIndex, sentenceIndex, text)`，其中 `text` 为被点击的单个字符，宿主可自行用段落与句序号定位整句。
- **长按选区**：长按某行触发 `SelectionChanged(SelectionInfo(paragraphIndex, sentenceIndex))`；`SelectionInfo` 中的 `sentenceIndex` 为所按字符的句序号（未命中为 -1）。
- **线程**：`ChapterContentLoader.load` 在 Compose 主作用域中被调用，宿主实现内部请自行 `withContext(Dispatchers.IO)` 或使用支持挂起的网络 / 数据库接口。
- **错误**：加载失败或内容为空时展示错误信息与“重试”按钮；跨章边界页同样支持失败重试。

### 3. 持久化

```kotlin
interface ReaderStateStore {
    suspend fun loadSettings(): ReaderConfig?
    suspend fun saveSettings(config: ReaderConfig)
    suspend fun loadProgress(bookId: String): ReaderProgress?
    suspend fun saveProgress(bookId: String, progress: ReaderProgress)
    suspend fun loadBookmarks(bookId: String): List<ReaderBookmark> = emptyList()
    suspend fun saveBookmarks(bookId: String, bookmarks: List<ReaderBookmark>) {}
}
```

- 设置全局共享，进度与书签按 `bookId` 隔离。
- 内置 `JsonFileReaderStateStore(directory)`：在目录下写入 `settings.json`、`progress.json` 与 `bookmarks.json`（文件损坏或字段缺失会回退默认值，所有读写通过 `Mutex` 串行化，写入使用临时文件 + 原子移动）。Android 示例写入 `filesDir/newreader-sample`，Desktop 示例写入 `~/.newreader-sample`。
- 书签方法带默认实现，已有的自定义 `ReaderStateStore` 实现无需修改即可编译，不接书签时退化为仅内存保存。
- 实现 `ReaderStateStore` 即可接入 DataStore、SQLite、Room 或云端同步。
- `ReaderConfig` 字段：`theme`、`brightness`、`textConfig`（`fontSizeIndex`、`paddingIndex`、`fontFamily`、`lineSpacingLevel`）、`readingMode`、`longPressAction`、`tapToTurnPages`、`showProgress`、`topFixedPaddingDp`、`bottomAdPaddingDp`。
- `ReaderBookmark` 字段：`chapterIndex`、`chapterTitle`、`paragraphIndex`、`excerpt`；跳转书签时会定位到包含该段落的页面。
- 章节缓存与状态存储分离：`ChapterCache` 只管正文（`get` / `put` / `clearBook` / `clearAll`），`JsonFileChapterCache(directory)` 每章一个 JSON 文件按 `bookId`、`chapterId` 哈希分目录存放；`Chapter.updatedAt`（毫秒，可空）用于过期判断，缺失时永不过期。

### 4. 交互一览

| 区域 / 输入 | 行为 |
| --- | --- |
| 点击屏幕中间（或点击空白处） | 切换顶栏 / 底栏显示（`EmptyAreaTap`） |
| 点击屏幕左侧 32% / 右侧 32% | 开启“点击屏幕左右翻页”且菜单隐藏时：上一页 / 下一页；章末与章首自动跨章 |
| 顶栏 | 章节标题、返回按钮（`onBack != null` 时）、书签按钮（已加书签为实心图标） |
| 底栏 | 目录、书签、设置、夜间模式切换 |
| 设置面板 | 章节进度滑块、主题、字体、字号、行距、亮度、阅读模式、长按方式、点击屏幕左右翻页开关 |
| 目录面板 | 跳转到任意章节 |
| 书签面板 | 列出已加书签（章节标题 + 摘要），点击跳转，右侧按钮删除 |
| 点击段评气泡 / 句评波浪线 | 触发对应批注事件 |
| 长按正文 | 更新选区并触发 `SelectionChanged` |
| 横滑模式 | 左右滑动翻页；章末 / 章首边界页自动切换章节；鼠标滚轮上下翻页 |
| 竖滑模式 | 连续滚动，滚过章首 / 章尾边界页自动加载相邻章节 |
| 键盘（桌面） | `←` `→` `↑` `↓`、`PageUp`、`PageDown`、空格翻页（含小键盘方向键） |
| 系统返回（Android）/ `Esc`（桌面） | 先关设置 / 目录 / 书签面板；没有面板时收起菜单栏；都没有时不消费、交还宿主 |

### 5. 以源码模块引入宿主工程

v1 不发布 Maven 构件，推荐将 `reader/` 目录以子模块或直接复制的方式放进宿主工程（`reader/build.gradle.kts` 自带依赖版本，不依赖仓库根目录的版本目录）。

1. 宿主 `settings.gradle.kts`（仓库与插件仓库需包含 `google()`、`mavenCentral()`）：

   ```kotlin
   include(":reader")
   project(":reader").projectDir = file("third_party/NewReader/reader")
   ```

2. 宿主根 `build.gradle.kts` 需要让以下插件在 classpath 上（版本可按宿主已有版本调整，但需与模块要求兼容）：

   ```kotlin
   plugins {
       id("org.jetbrains.kotlin.multiplatform") version "2.4.10" apply false
       id("com.android.kotlin.multiplatform.library") version "9.1.1" apply false
       id("org.jetbrains.compose") version "1.11.1" apply false
       id("org.jetbrains.kotlin.plugin.compose") version "2.4.10" apply false
       id("org.jetbrains.kotlin.plugin.serialization") version "2.4.10" apply false
   }
   ```

3. 宿主模块依赖 `implementation(project(":reader"))`，并确保 `minSdk >= 29`、Compose Multiplatform 版本与模块使用的 1.11.1 兼容。
4. 若宿主自己编写 Compose 代码，宿主模块同样需要应用 Compose Compiler 插件（参考 `sample/android` 与 `sample/desktop`）。
5. 需要书源能力时以同样方式加入 `source/` 模块（`include(":source")`，`implementation(project(":source"))`）；它不依赖 Compose，只额外需要 `kotlinx-serialization-json` 与 `ksoup`（版本已写在 `source/build.gradle.kts`）。

> Android 目标使用 AGP 9 的 `com.android.kotlin.multiplatform.library` 插件（`kotlin { android { ... } }` 配置块）。如果你的宿主仍停留在 AGP 8 / Gradle 8，需要先升级构建工具链，或等待后续提供独立发布构件。

## 仓库结构

```text
NewReader/
├── reader/                 # 阅读器 KMP 库模块（Android + Desktop JVM）
│   └── src/
│       ├── commonMain/     # 排版引擎、状态、Compose UI（ReaderScreen 等）
│       ├── commonTest/     # 排版引擎单测
│       ├── androidMain/    # Android 平台实现（StaticLayout 测量、文件 IO）
│       ├── jvmMain/        # Desktop 平台实现（Compose TextMeasurer、文件 IO）
│       └── jvmTest/        # 持久化与预取测试
├── source/                 # 简版书源模块（Android + Desktop JVM）
│   └── src/
│       ├── commonMain/     # Legado 书源解析、规则引擎、SourceEngine、书源模型
│       ├── jvmCommonMain/  # Android / JVM 共用：HttpURLConnection 抓取、URL 处理
│       ├── commonTest/     # 规则引擎单测
│       └── jvmTest/        # SourceEngine 端到端单测（本地 HttpServer）
├── sample/
│   ├── shared/             # 双端共用的示例应用（书架 / 搜索 / 书源管理 / 阅读）与公版样章
│   ├── android/            # Android 壳工程
│   ├── desktop/            # Desktop JVM 壳工程
│   └── mock/               # 本地演示用假书站（server.py）与配套测试书源
├── docs/images/            # README 截图
└── gradle/libs.versions.toml
```

## 开发与贡献

```powershell
./gradlew :reader:jvmTest :source:jvmTest :sample:desktop:compileKotlin :sample:android:assembleDebug
```

- 代码风格：Kotlin 官方风格（`kotlin.code.style=official`），公共依赖尽量放在 `commonMain`，平台差异通过 `internal expect` / `actual` 隔离。
- 提交前请至少跑通上面的命令；改动 UI 行为时建议运行 `:sample:desktop:run` 手动验证横滑 / 竖滑 / 设置 / 目录 / 恢复进度等路径。
- 更详细的说明见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 路线图

- [ ] iOS 目标（需要 macOS 构建环境与 CI）与 Web 目标。
- [ ] Maven 发布（`com.zcy.reader` 坐标），降低宿主接入成本。
- [ ] 章内搜索、划词笔记与批注面板 UI。
- [ ] 自动滚动、繁体切换、自定义背景色等可选阅读增强。
- [ ] 书源模块：JS 规则支持（或接入 QuickJS）、发现页、换源、书源导出与在线书源订阅。
- [ ] 内置字体资源（目前字体切换使用系统字体族，中文在部分桌面系统上可能回退到同一字体）。

## 许可证

[Apache-2.0](LICENSE)
