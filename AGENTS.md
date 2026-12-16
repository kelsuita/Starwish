# Starwish 交接手册（给下一位 Agent）

> 你接手的是一个已经持续开发数月的 Android 项目。先读完本文件，再动代码。
> 基线：2026-12-09，分支 `Miuix_0.9.5`，HEAD `85af96c`。
> 实际状态一律以 `git status` / `git log` / `git branch -vv` 为准，不要相信本文档里的快照。

## 1. 项目是什么

Starwish（星愿）是一个 Kotlin + Jetpack Compose 的 Android 攒钱目标应用，界面基于
**Miuix 0.9.5**，模仿 HyperOS 的大标题、设置页和整页横向分页。用户维护多个心愿
（SavingGoal）和多个账户（BankAccount），心愿进度绑定账户余额；可选读取小星记账的
“人民币余额”。金额统一以整数分存储。

- 包名 / applicationId：`com.kelsuita.starswish`
- 仓库：https://github.com/kelsuita/Starwish （public，MIT）
- 单模块 `:app`，根项目名 `StarSavings`
- `minSdk 26` / `targetSdk 37` / `compileSdk 37.2`
- AGP `9.5.3`、Kotlin `2.5.0`、Gradle `9.9.3`、Gradle daemon JVM `25`
- 当前 `versionCode 39`，`versionName "Rappa 2.6.5"`

## 2. 第一件事：确认仓库状态

```powershell
git status --short
git log --oneline -8
git branch -vv
```

交接时（2026-12-09）的状态：

- 分支 `Miuix_0.9.5`，**领先 `origin/Miuix_0.9.5` 约 10 个提交，尚未推送**。
- 工作区有未提交内容：
  - `gradle.properties` 新增 `android.sync.suppressAgpWarnings=UNSUPPORTED_PROJECT_OPTION_USE`
  - `gradle/gradle-daemon-jvm.properties` 未跟踪（Gradle 25 工具链声明）
- 最近在做的功能：收藏句子页、复制范围的 glass 下拉、移除句子卡片菜单、
  用 Dream Han Serif VF 替换 Noto Serif CJK。
- 不要在没确认的情况下 `reset --hard`、`clean -fd`、rebase 或丢弃未提交文件。

## 3. 环境（Windows）

| 项目 | 值 |
| --- | --- |
| 工作目录 | `C:\Users\28644\Documents\项目\软件`（路径含中文，别改；`android.overridePathCheck=true` 就是为此） |
| Android SDK | `C:\Users\28644\AppData\Local\Android\Sdk` |
| adb | `C:\Users\28644\AppData\Local\Android\Sdk\platform-tools\adb.exe` |
| 真机 | PLZ110，序列号 `3B162B003J800000` |
| 测试模拟器 | `emulator-5580`，x86_64 API 35 `google_apis_ps16k` 镜像 |
| 启动模拟器 | `powershell -ExecutionPolicy Bypass -File tools\start-test-emulator.ps1` |

系统 `java` 是 21 没关系；Gradle wrapper 会按 `gradle/gradle-daemon-jvm.properties`
自动准备 JVM 25。**首次构建需要网络**（下载 Gradle 9.9.3、JVM 25、依赖），缓存热了之后
才可以用 `--offline`。命令用 PowerShell 执行，路径带空格或中文时加引号。

## 4. 代码地图

```
app/src/main/java/com/kelsuita/starswish/
  MainActivity.kt / StarwishApp.kt      入口、Application、边到边与预测返回
  SavingsApp.kt                         导航、页面 Pager、主题、全局状态（改动最频繁）
  HomePage.kt / AccountsPage.kt / VaultPage.kt     首页 / 账户 / 珍藏馆
  SettingsPage.kt / AboutPage.kt / BackupPage.kt / SortPage.kt
  ui/                                   共用组件：Cards、Editors、Dialogs、GlassMenuPreference、
                                        FontPreference、FavoriteQuotes、MoreMenu、Format…
  data/                                 模型、存储、备份、汇率、句子、字体、外观
    Models.kt                            SavingGoal / BankAccount（金额都是 Long 分）
    SavingsStore.kt                     单一数据源，SharedPreferences 读写
    Appearance.kt                       主题、强调色、字体、字重
    AppFonts.kt                         自定义字体解析、可变字体轴、命名实例
  sync/                                 WebDAV、小星记账辅助服务、余额解析
app/src/main/assets/i18n/               zh-CN / zh-TW / en / ja 四份语言包（唯一真源）
app/src/test/java/com/kelsuita/starswish/  19 个 JVM 单测
app/build.gradle.kts                    版本号、签名、ABI 分包、构建时注入的 BUILD_*
tools/                                  build.ps1 / start-test-emulator.ps1 / smoke-test.ps1
docs/miuix-review.md                    一次 Miuix 0.9.4 审查记录，可参考历史上的坑
```

补充：

- `GenerateI18nSystemResources` 会在构建时从四份 JSON 生成 app 名、无障碍服务标签等
  系统资源。**改文案只改 JSON**，四种语言必须同步，键名沿用既有命名。
- 存储文件：`/data/data/com.kelsuita.starswish/shared_prefs/savings_v1.xml`，
  `goals_json` / `accounts_json` 两个键。
- 备份导入会校验版本、金额范围、账户关联，然后整体替换数据。

## 5. 构建、测试、安装

```powershell
# 单测 + Debug APK（脚本还会跑 lintDebug）
powershell -ExecutionPolicy Bypass -File tools\build.ps1

# 或者直接 Gradle（缓存热了再加 --offline）
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease

# 装模拟器用 x86_64，装真机用 arm64-v8a
adb -s emulator-5580 install --no-streaming -r app\build\outputs\apk\release\app-x86_64-release.apk
adb -s 3B162B003J800000 install --no-streaming -r app\build\outputs\apk\release\app-arm64-v8a-release.apk
```

产物：`app\build\outputs\apk\release\` 下有 `app-universal-release.apk`、
`app-armeabi-v7a-release.apk`、`app-arm64-v8a-release.apk`、`app-x86-release.apk`、
`app-x86_64-release.apk`。

改完 UI 不要只看编译通过：在模拟器上装包、截图、必要时用 `uiautomator dump` 核对。
字重这类肉眼难判断的改动，用可变字体按 400/500/600/700/800/900 逐档截图，
裁同一区域用 PIL 算哈希/像素差确认真的变粗。

## 6. 发布流程（顺序是硬性的）

1. 改 `app/build.gradle.kts` 的 `versionCode` 和 `versionName`。
   **每次发布/替换 release 都必须递增 `versionCode`**（即使沿用同一个 tag/`versionName`，
   应用更新检测以 `update.json` 里的 `versionCode` 为准）。`versionName` 用「角色名 + 语义版本」，
   如 `Rappa 2.6.5`；tag 用 `v2.6.5`。
2. 同步更新四份 README 的 “Current release” 链接。
3. **先提交版本改动**。
4. 再构建 release：
   `.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease --offline`
5. 校验 APK 里记录的提交号等于当前 HEAD：

   ```powershell
   Select-String -Path app\build\generated\source\buildConfig\release\com\kelsuita\starswish\BuildConfig.java -Pattern 'BUILD_COMMIT'
   git rev-parse --short HEAD
   ```

   `BuildConfig.BUILD_COMMIT` 在构建时从 `git rev-parse --short HEAD` 取值。
   **先构建后提交会让开发者选项里的提交号比 GitHub 发布提交旧一笔，必须避免。**
6. 打 annotated tag 并推送分支和 tag：

   ```powershell
   git tag -a v2.6.6 -m "Starwish 2.6.6"
   git push origin Miuix_0.9.5
   git push origin v2.6.6
   ```

   再生成更新清单并随 Release 一起上传（GitHub 与 Gitee 都要上传 `update.json` 附件；
   应用用它的 `versionCode` 判断同 tag 替换后的新构建，并用其中的 SHA-256 校验下载包）：

   ```powershell
   powershell -ExecutionPolicy Bypass -File tools\update-json.ps1 -Tag v2.6.6
   gh release upload v2.6.6 app\build\outputs\update.json --clobber
   ```

7. 用 `gh release create v2.6.6 --latest` 上传五个 APK，标题与 `versionName` 相同。
   Release body 用中英双语总结，并附 `Commits since <上一版本>` 的分组列表。
   Gitee 的 tag、Release 说明和附件（五个 APK + `update.json`）须与 GitHub 保持一致。

## 7. 签名与密钥（别弄丢）

`local.properties`、`keystore.properties`、`starswish-release.keystore` 都被 `.gitignore`
排除，**不在 git 里**。如果只是 `git clone`，签名和 release 构建会缺失。

- 工作副本里的 `keystore.properties` 指向根目录的 `starswish-release.keystore`
- key alias：`starswish`
- 备份位置：`C:\Users\28644\Downloads\starswish-signing` 与
  `C:\Users\28644\.android\starswish-signing`
- 证书 SHA-256：
  `F3:18:14:49:65:BE:F2:89:B7:A2:57:43:82:63:EC:7A:4B:9D:CE:C9:A8:37:D2:BE:A3:04:FF:A5:7A:6F:7A:63`
- 发布包必须用同一把 key 签名，否则老用户无法覆盖升级。不要重新生成或替换。

没有签名配置时构建仍会产出 unsigned APK，那种包不能发布。

## 8. 数据、真机与模拟器（高风险区）

- 测试模拟器只用于隔离测试；`tools\smoke-test.ps1` 会 `pm clear` 应用数据。
  **绝对不能对真机运行 smoke-test 或 `pm clear`。**
- 已知问题：`tools\smoke-test.ps1` 里启动 Activity 仍写着旧组件
  `com.kelsuita.starswish/com.starsavings.app.MainActivity`，实际是
  `com.kelsuita.starswish/com.kelsuita.starswish.MainActivity`，运行前先改。
- 覆盖安装真机前备份真实数据：

  ```powershell
  adb -s 3B162B003J800000 shell su -c "cp /data/data/com.kelsuita.starswish/shared_prefs/savings_v1.xml /sdcard/savings_backup.xml"
  adb -s 3B162B003J800000 pull /sdcard/savings_backup.xml "$env:LOCALAPPDATA\Temp\opencode\"
  ```

  装完再 pull 一次比对，确认数据没丢。

- 给模拟器造测试数据：`adb root` 后改写 `savings_v1.xml`，把文件属主改回应用 uid，
  再 `am force-stop` 重启 App。
- **改写 XML 前先用 Python 以 UTF-8 解析校验**，并保持设备端原编码。
  曾经用 `adb shell cat` 经 PowerShell 重定向拿到 UTF-16 常量按 UTF-8 处理，
  导致 App 解析失败并重置测试数据。不要重犯。

## 9. 产品与 UI 约定（必须遵守）

- **风格以 Miuix 0.9.5 官方为准**：官方源码
  `github.com/compose-miuix-ui/miuix`、文档 `compose-miuix-ui.github.io/miuix`、
  wasm demo，以及本机的 `miuix-guidelines` / `miuix-components` skill。
  不要凭感觉发明间距、颜色、动效；改造前先对照官方实现。
- 首页、账户页、珍藏馆统一用 `LazyVerticalGrid`（竖屏 `Fixed(1)`，宽屏 `Fixed(2)`）。
  标题、空态、提示用 `fullWidthItem`；每张卡是独立 lazy item，用 `SectionCardItem`
  或 `StandaloneCardItem`，内部 `animateItem()`；章节卡用 `offset(y = -12.dp)`
  抵消 12dp 列表间距，横幅和汇总卡不偏移。
- 多选 glass 菜单（句子服务、句子类型、署名内容、位置）统一「全部选择」模式：
  全选显示「全部选择」；未全选时右侧摘要显示具体所选名称（如「作者 · 出处」）；
  句子类型和位置至少保留一项；署名允许两项都取消回到「不显示」。
  自定义字体菜单不在此列。
- 心愿和账户都有 `note` 字段：默认空串，上限 500 字，存于 savings JSON 的 `note`，
  随备份保留；多行 GlassTextField，最少 1 行、不限最大行数，保存时 trim。
  心愿备注显示在进度条下、按钮上；账户备注显示在「更新于」下、按钮上。
- 心愿目标金额可留空（存 0）：无目标时卡片和横幅隐藏金额、百分比、进度条，
  状态视为已完成、可移入珍藏馆，且不计入横幅「全部目标」合计；无关联账户时显示
  「未关联账户」。
- 字体：自定义字体 16 KB–128 MB；TTF/OTF（含可变字体）可用，TTC 只取第一个字面，
  WOFF/WOFF2 未适配。字重是 100–900 的**任意整数（步进 1）**，不是 100 的倍数；
  滑块连续拖动并磁吸到字体命名实例和范围端点；切换字体时把存储值夹到新范围；
  单字重字体回退 400。右侧读数格式如「437 · Medium」。
- i18n 四种语言：zh-CN / zh-TW / en / ja。新增文案四份一起加，键名保持
  `settings.*`、`goal.*`、`account.*` 等既有风格。

## 10. 协作习惯

- 用户说中文，用中文回复；需求模糊或涉及设计取舍时**先用提问工具确认**，不要自行假设。
- 提交信息用英文祈使句、短标题，与现有历史一致（如 `Make the font weight slider continuous`）。
  一个提交只做一件事；提交前跑 `:app:testDebugUnitTest`。
- 功能或发布影响 README 时，四份 README 一起改。
- 不要重写已发布的历史，不要 force-push 公共分支。
- 改数据层逻辑要补单测；现有测试是按行为命名的，照这个风格加。
- 视觉改动要给模拟器截图证据，别只说“已修复”。

## 11. 上手清单

1. 读 `README.md`（以及本文件），了解产品语气和现有功能。
2. `git status` / `git log` / `git branch -vv`，确认未提交与未推送内容。
3. 确认 `local.properties`、`keystore.properties`、`starswish-release.keystore` 都在。
   缺失就先问用户，别擅自生成新 key。
4. `.\gradlew.bat :app:testDebugUnitTest` 跑通；首次需要网络。
5. 起模拟器（`tools\start-test-emulator.ps1`），装 `app-x86_64-release.apk`，
   截图确认首页、账户、珍藏馆、设置都能打开。
6. `gh auth status` 确认 GitHub CLI 可用；仓库 topics 已设置，issue 标签仍是默认 10 个。
7. 有疑问先问，再动手。