# 贡献指南

感谢愿意改进 NewReader！无论是问题反馈、文档修正还是代码提交，都请先阅读以下约定。

## 开发环境

- JDK 21（Gradle 工具链要求；模块字节码目标为 JVM 11）。
- Android SDK：`compileSdk 36`、`minSdk 29`（仅构建 Android 目标时需要）。
- 无需手动安装 Gradle，仓库自带 Wrapper（Gradle 9.6.1）。

```powershell
# 编译并运行全部 JVM 测试
./gradlew :reader:jvmTest :source:jvmTest

# 编译 Desktop / Android 目标
./gradlew :sample:desktop:compileKotlin :sample:android:assembleDebug

# 启动 Desktop 示例进行人工验证
./gradlew :sample:desktop:run
```

也可以直接使用 Android Studio 打开仓库根目录；桌面示例的运行配置对应主类 `com.zcy.reader.sample.desktop.MainKt`。

## 代码结构

- `reader/`：阅读器库模块（KMP：`android` + `jvm`）。
  - `commonMain`：排版引擎（`engine/`）、数据模型（`model/`）、配置与事件（`config/`、`event/`）、状态与持久化（`state/`）、Compose UI（`ui/`）。
  - `androidMain` / `jvmMain`：平台测量实现与文件 IO 的 `actual`。
- `source/`：简版 Legado 书源规则引擎（KMP：`android` + `jvm`，不依赖 Compose），包含书源解析、`RuleEngine`、`SourceEngine` 与 HTTP 抓取。
- `sample/`：仅用于演示与手动验证，`sample/shared` 放双端共用代码，`sample/mock` 是离线演示用的本地假书站与书源。
- 排版相关逻辑保持为纯函数（`layoutPages` 不读写全局状态），便于单测与后续扩展到 iOS / Web。

## 编码约定

- 使用 Kotlin 官方代码风格；提交前可执行 `./gradlew :reader:jvmTest :source:jvmTest` 检查。
- 公共 API 放在 `com.zcy.reader` 下的公开包中，平台差异通过 `internal expect` / `actual` 隔离；不要在公共代码里直接引用 `android.*` 或 `java.*`（放到对应 source set）。
- 修改依赖版本时，请同时更新 `gradle/libs.versions.toml` 与 `reader/build.gradle.kts` 中的版本常量（模块脚本保持自包含，方便宿主直接复制）。
- 改动排版引擎时请补充或更新 `reader/src/commonTest` 中的测试；改动持久化或阅读状态逻辑时更新 `reader/src/jvmTest` 的测试；改动书源解析 / 规则引擎时更新 `source/` 下的测试（规则用 `commonTest`，抓取与分页用 `jvmTest`）。
- 涉及 UI / 交互的改动，请在 PR 描述中说明验证过的平台（Desktop / Android）与路径（例如“横滑跨章”“深色主题设置持久化”“书签添加 / 跳转 / 删除”“点击左右区域翻页”）；没有条件验证的场景请如实注明。
- 避免引入与当前任务无关的重构或格式化改动，保持 diff 聚焦。

## 提交与 Pull Request

1. 从 `master` 拉出分支，分支名建议使用 `feat/...`、`fix/...`、`docs/...`。
2. 提交信息说明“为什么改”而不只是“改了什么”，一次提交聚焦一个主题。
3. PR 描述请包含：变更摘要、影响的公开 API（如有）、验证方式与结果、未覆盖的边界情况。
4. 涉及行为变更时同步更新 README 或相关注释。

## 报告问题

提交 Issue 时请尽量附上：

- 复现步骤与期望行为 / 实际行为。
- 平台与版本（Android / Desktop、系统版本、JDK 版本）。
- 是否使用了自定义 `ChapterContentLoader` / `ReaderStateStore`。
- 相关日志、截图或一段最小复现代码（请勿包含真实书籍正文或个人信息）。

## 许可证

向本仓库提交贡献即表示你同意以 [Apache-2.0](LICENSE) 许可证发布你的贡献。
