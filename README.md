# NewReader

面向中文小说的 Compose Multiplatform 阅读器模块：内置分页排版引擎与一套可直接嵌入的阅读界面，宿主只需要提供章节目录、章节加载器和持久化实现。

当前版本优先保证 **Android + Desktop JVM** 双端可用，`reader/` 是单个 KMP 库模块，`sample/` 是双端最小示例。

<p>
  <img src="docs/images/home.png" alt="示例书架首页" width="300" />
  <img src="docs/images/reader-light.png" alt="浅色阅读界面" width="370" />
  <img src="docs/images/reader-dark.png" alt="深色阅读界面" width="370" />
</p>

## 特性

- **自研分页排版引擎**：按视口分页、断行、两端对齐、中文自动首行缩进（`　　`），处理 emoji / 代理对字符；纯函数 `layoutPages(...)` 可脱离 UI 单测。
- **双端平台层**：Android 使用 `StaticLayout` / `TextPaint`，Desktop 使用 Compose `TextMeasurer`；公共代码不依赖 `android.graphics`。
- **两种阅读模式**：竖滑（连续滚动，跨章自动衔接）与横滑（分页翻页，带吸附）。
- **阅读设置**：4 套主题（浅色 / 深色 / 绿色 / 黄色）、字体（默认 / 宋体 / 黑体 / 等宽）、字号与边距档位、行距（紧凑 / 标准 / 宽松）、亮度遮罩、夜间模式开关、长按按段落 / 按句子、点击屏幕左右翻页开关。
- **点击翻页与动画**：开启“点击左右翻页”后，隐藏菜单时点屏幕左侧 32% 上一页、右侧 32% 下一页，中间切换菜单；章内翻页带动画，跨章自动切换，连续点击可打断上一次翻页动画。
- **目录、书签与进度**：顶栏 / 底栏、目录跳转、章节进度滑块、页码与全书百分比进度条；右上角书签按钮一键添加 / 取消当前页书签，书签面板支持跳转与删除；阅读进度按 `bookId` 独立保存，设置与书签全局 / 按书籍持久化。
- **批注能力（可选）**：段评气泡（显示总数、点击回调）、句评波浪线（点击回调）、长按选区回调；不提供数据时就是普通纯文本阅读器。
- **按章懒加载与预取**：仅加载当前章及相邻章节，边界页和占位页均支持加载失败重试；切换字体 / 字号 / 行距时会缓存已加载章节内容，不重复调用宿主加载器。
- **桌面交互**：方向键 / `PageUp` / `PageDown` / 空格翻页，横滑模式下鼠标滚轮翻页。
- **可插拔持久化**：内置 `JsonFileReaderStateStore`（跨平台文件实现，写入使用临时文件 + 原子替换）和 `InMemoryReaderStateStore`，宿主可以实现 `ReaderStateStore` 接入数据库或云端。

### 当前版本暂未包含

以下能力在当前版本中尚未实现，后续按需补充：

- 自动滚动、繁体切换、自定义背景色（只保留真实生效的能力，不放置无效开关）。
- 章内搜索、划词笔记面板（目前仅提供选择 / 批注点击事件回调；示例中通过 `ModalBottomSheet` 演示段评 / 句评弹层）。
- iOS / Web 目标（公共代码与 expect/actual 边界已按多端设计预留，但尚未配置目标与 CI）。
- Maven 发布（当前以源码模块形式集成）。

## 仓库结构

```text
NewReader/
├── reader/                 # 唯一的 KMP 库模块（Android + Desktop JVM）
│   └── src/
│       ├── commonMain/     # 排版引擎、状态、Compose UI（ReaderScreen 等）
│       ├── commonTest/     # 排版引擎单测
│       ├── androidMain/    # Android 平台实现（StaticLayout 测量、文件 IO）
│       ├── jvmMain/        # Desktop 平台实现（Compose TextMeasurer、文件 IO）
│       └── jvmTest/        # 持久化测试
├── sample/
│   ├── shared/             # 双端共用的示例页面与公版样章
│   ├── android/            # Android 壳工程
│   └── desktop/            # Desktop JVM 壳工程
├── docs/images/            # README 截图
└── gradle/libs.versions.toml
```

## 快速开始

环境要求：JDK 21（模块字节码目标为 JVM 11）、Android SDK（`compileSdk 36`，`minSdk 29`）。`gradle/wrapper` 会自动下载 Gradle 9.6.1。

```powershell
# 运行 Desktop 示例（状态保存在 ~/.newreader-sample）
./gradlew :sample:desktop:run

# 运行阅读引擎与持久化单测
./gradlew :reader:jvmTest

# 构建 Android 示例 APK（sample/android/build/outputs/apk/debug/android-debug.apk）
./gradlew :sample:android:assembleDebug
```

> `gradle/wrapper/gradle-wrapper.properties` 默认使用腾讯云镜像下载 Gradle；海外网络可自行将 `distributionUrl` 改为 `https://services.gradle.org/distributions/gradle-9.6.1-bin.zip`（sha256 校验值不变）。CI 使用 `gradle/actions/setup-gradle` 安装官方 Gradle 9.6.1。

示例应用包含一个书架首页（展示上次阅读进度）和一个阅读页：正文为 6 篇公版古文（《桃花源记》《岳阳楼记》《醉翁亭记》《陋室铭》《爱莲说》《滕王阁序》），内置了少量示例段评与句评数据，用来演示气泡、波浪线、事件回调和 `ModalBottomSheet` 批注弹层。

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
    onBack: () -> Unit,
) {
    ReaderScreen(
        bookId = bookId,
        chapters = chapters,
        chapterLoader = loader,
        stateStore = stateStore,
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
)
```

- `chapters` 与 `chapterLoader` 在同一个 `bookId` 的阅读会话内应保持稳定（不要随重组变化）；切换书籍时用不同的 `bookId` 重建。
- `stateStore` 为 `null` 时设置和进度只保存在内存中，宿主退出即丢失。
- `onBack` 非空时顶部栏显示返回按钮，点击时回调宿主；阅读器不处理系统返回键。
- 界面会自行处理状态栏 / 导航栏安全区（`safeDrawingPadding`）与主题配色。

### 2. 章节与批注数据契约

```kotlin
data class Chapter(val id: String, val title: String, val index: Int = 0)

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

> Android 目标使用 AGP 9 的 `com.android.kotlin.multiplatform.library` 插件（`kotlin { android { ... } }` 配置块）。如果你的宿主仍停留在 AGP 8 / Gradle 8，需要先升级构建工具链，或等待后续提供独立发布构件。

## 开发与贡献

```powershell
./gradlew :reader:jvmTest :sample:desktop:compileKotlin :sample:android:assembleDebug
```

- 代码风格：Kotlin 官方风格（`kotlin.code.style=official`），公共依赖尽量放在 `commonMain`，平台差异通过 `internal expect` / `actual` 隔离。
- 提交前请至少跑通上面的命令；改动 UI 行为时建议运行 `:sample:desktop:run` 手动验证横滑 / 竖滑 / 设置 / 目录 / 恢复进度等路径。
- 更详细的说明见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 路线图

- [ ] iOS 目标（需要 macOS 构建环境与 CI）与 Web 目标。
- [ ] Maven 发布（`com.zcy.reader` 坐标），降低宿主接入成本。
- [ ] 章内搜索、划词笔记与批注面板 UI。
- [ ] 自动滚动、繁体切换、自定义背景色等可选阅读增强。
- [ ] 内置字体资源（目前字体切换使用系统字体族，中文在部分桌面系统上可能回退到同一字体）。

## 许可证

[Apache-2.0](LICENSE)
