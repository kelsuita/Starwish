# Starwish 交接手册（给下一位 Agent）

> 你接手的是一个已经持续开发数月的 Android 项目。先读完本文件，再动代码。
> 基线：2026-12-16，分支 `Miuix_0.9.5`，HEAD `e49cb17`，`versionCode 43` /
> `versionName "Sunday_hotfix 2.7.7.5"`。
> 实际状态一律以 `git status` / `git log` / `git branch -vv` 为准，不要相信本文档里的快照。
> 本文件与代码一起走；大改之后顺手更新对应小节，别让它变成过期传说。

## 1. 项目是什么

Starwish（星愿）是一个 Kotlin + Jetpack Compose 的 Android 攒钱目标应用，界面基于
**Miuix 0.9.5（`0.9.5-rc06`）**，模仿 HyperOS 的大标题、设置页和整页横向分页。用户维护
多个心愿（SavingGoal）和多个账户（BankAccount），心愿进度绑定账户余额；可选读取小星记账
的“人民币余额”。金额统一以整数分存储。

- 包名 / applicationId：`com.kelsuita.starswish`
- 仓库：GitHub https://github.com/kelsuita/Starwish （public，MIT），Gitee 镜像
  https://gitee.com/kelsuita/Starwish
- 单模块 `:app`，根项目名 `StarSavings`
- `minSdk 26` / `targetSdk 37` / `compileSdk 37.2`
- AGP `9.5.3`、Kotlin `2.5.0`、Gradle `9.9.3`、Gradle daemon JVM `25`
- Compose BOM 线：`androidx.compose.* 1.13.x`、`activity-compose 1.13.0`
- 现在：`versionCode 43`，`versionName "Sunday_hotfix 2.7.7.5"`

**两个远端**：`origin`（GitHub）与 `gitee`（Gitee 镜像）。分支、tag、Release 说明和附件
（五个 APK + `update.json`）必须两边一致。日常提交两边都推；只推一边会在下次拉取时打架。

## 2. 第一件事：确认仓库状态

```powershell
git status --short
git log --oneline -8
git branch -vv
git remote -v
```

不要相信本文档里的快照。尤其注意：

- 工作区可能有未提交的 `gradle.properties`（`android.sync.suppressAgpWarnings=…`）和
  未跟踪的 `gradle/gradle-daemon-jvm.properties`，那是正常的本机环境文件。
- **不要在没确认的情况下** `reset --hard`、`clean -fd`、rebase 或丢弃未提交文件。
- 推送 GitHub 走本机代理 `127.0.0.1:7897`（已写入 `git config --global
  http.https://github.com.proxy`）。代理没开时 `git push origin` 会报
  `Failed to connect to github.com:443` / `Recv failure: Connection was reset`；
  先确认代理进程在跑，再重试。Gitee 一般直连。

## 3. 环境（Windows）

| 项目 | 值 |
| --- | --- |
| 工作目录 | `C:\Users\28644\Documents\项目\软件`（路径含中文，别改；`android.overridePathCheck=true` 就是为此） |
| 临时文件 / 证据 | `C:\Users\28644\AppData\Local\Temp\opencode\`（预建、可写） |
| Android SDK | `C:\Users\28644\AppData\Local\Android\Sdk` |
| adb | `C:\Users\28644\AppData\Local\Android\Sdk\platform-tools\adb.exe` |
| 真机 | PLZ110，序列号 `3B162B003J800000`，**无 root** |
| 测试模拟器 | `emulator-5580`，x86_64 API 35 `google_apis_ps16k` 镜像，**可 `adb root`** |
| 启动模拟器 | `powershell -ExecutionPolicy Bypass -File tools\start-test-emulator.ps1` |
| GitHub 代理 | `http://127.0.0.1:7897`（HTTP/HTTPS） |

系统 `java` 是 21 没关系；Gradle wrapper 会按 `gradle/gradle-daemon-jvm.properties`
自动准备 JVM 25。**首次构建需要网络**（下载 Gradle 9.9.3、JVM 25、依赖），缓存热了之后
才可以用 `--offline`。命令用 PowerShell 执行，路径带空格或中文时加引号。

## 4. 代码地图

```
app/src/main/java/com/kelsuita/starswish/
  MainActivity.kt / StarwishApp.kt      入口、Application、边到边与预测返回
  SavingsApp.kt                         导航、页面 Pager、主题、全局状态（改动最频繁）
  HomePage.kt / AccountsPage.kt / VaultPage.kt         首页 / 账户 / 珍藏馆
  GoalDetailPage.kt / AccountDetailPage.kt             心愿、账户详情
  StatisticsPage.kt / CreditsPage.kt                   统计、致谢
  SettingsPage.kt / AboutPage.kt / BackupPage.kt / SortPage.kt
  AppLockPage.kt                        应用锁：锁屏门、解锁方式、PIN、自动锁定
  WebDavBackupPage.kt / WebDavSync.kt                   云端备份页、读取用 WebDAV
  NotificationSettingsPage.kt / BackupImportDialog.kt
  BackInterceptor.kt / PredictiveBack.kt / RootBackCoordinator.kt   返回与预测返回
  ui/                                   共用组件
    Cards、Editors、Dialogs、GlassMenuPreference、FontPreference、FavoriteQuotes、
    MoreMenu、Format、TrendChart、ThemeModePicker、CardImage、SymbolIcons…
  data/                                 无 UI 的状态与业务逻辑
    Models.kt                            SavingGoal / BankAccount（金额都是 Long 分）
    SavingsStore.kt                     单一数据源，SharedPreferences 读写
    AppLock.kt                           解锁方式、PIN 校验/冷却、自动锁定档位
    AppUpdates.kt / UpdateDownloads.kt / UpdateNotifications.kt   更新检查、下载、通知
    BackupData.kt                       备份序列化与校验
    Appearance.kt / AppFonts.kt         主题、字体、可变字体轴
    Quote* / Hitokoto / IcibaDaily      句子服务与文案
    AccountHistory / SavingsStats / BannerAggregate   历史、统计、横幅聚合
  sync/                                 WebDAV、小星记账辅助服务、余额解析
    WebDavClient / WebDavSettings / WebDavBackup{Service,Crypto,Worker}
    XiaoxingAccessibilityService / BalanceParser / SnapshotBalanceReader…
app/src/main/assets/i18n/               zh-CN / zh-TW / en / ja 四份语言包（唯一真源）
app/src/test/java/com/kelsuita/starswish/  32 个测试类、约 241 个 @Test
app/build.gradle.kts                    版本号、签名、ABI 分包、构建时注入的 BUILD_*
tools/                                  build.ps1 / start-test-emulator.ps1 /
                                        smoke-test.ps1 / update-json.ps1
docs/miuix-review.md                    Miuix 0.9.4 审查记录，历史上的坑可参考
```

补充：

- `GenerateI18nSystemResources` 会在构建时从四份 JSON 生成 app 名、无障碍服务标签等
  系统资源。**改文案只改 JSON**，四种语言必须同步，键名沿用既有命名
  （`settings.*`、`goal.*`、`account.*`、`backup.*`、`app_lock.*`、`update.*`）。
- `I18nTest` 只校验字面量 `tr("…")` 的键存在；动态拼接的键（`tr("theme.font_weight_$n")`、
  `tr(error.key)`、`tr(type.labelKey)`、页面标题、`stats.*`、`notify.*`）必须人工核对四语。
- 存储文件：`/data/data/com.kelsuita.starswish/shared_prefs/savings_v1.xml`，
  `goals_json` / `accounts_json` 等键；同目录还有 `goal_milestones_v1` 相关记录。
- 备份导入会校验版本、金额范围、账户关联，然后整体替换数据；
  删除心愿或整体导入后必须清理已不存在心愿的里程碑记录。

## 5. 构建、测试、安装

```powershell
# 单测 + Debug APK（脚本还会跑 lintDebug，加 -SkipLint 可跳过）
powershell -ExecutionPolicy Bypass -File tools\build.ps1

# 或者直接 Gradle（缓存热了再加 --offline）
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease
```

产物：`app\build\outputs\apk\release\` 下有 `app-universal-release.apk`、
`app-armeabi-v7a-release.apk`、`app-arm64-v8a-release.apk`、`app-x86-release.apk`、
`app-x86_64-release.apk`；更新清单在 `app\build\outputs\update.json`。

```powershell
# 模拟器 x86_64，真机 arm64-v8a；真机先 force-stop，再原地覆盖
adb -s emulator-5580 install --no-streaming -r app\build\outputs\apk\release\app-x86_64-release.apk
adb -s 3B162B003J800000 shell am force-stop com.kelsuita.starswish
adb -s 3B162B003J800000 install --no-streaming -r app\build\outputs\apk\release\app-arm64-v8a-release.apk
```

装完真机后核对版本与包完整性（同 versionCode 覆盖安装时尤其重要）：

```powershell
adb -s 3B162B003J800000 shell dumpsys package com.kelsuita.starswish | Select-String 'versionCode|versionName|lastUpdateTime'
$p = (adb -s 3B162B003J800000 shell pm path com.kelsuita.starswish) -replace 'package:',''
adb -s 3B162B003J800000 shell md5sum $p
(Get-FileHash app\build\outputs\apk\release\app-arm64-v8a-release.apk -Algorithm MD5).Hash
```

两个 MD5 一致才算真的换成了新包。

改完 UI 不要只看编译通过：在模拟器上装包、截图、必要时用 `uiautomator dump` 核对。
字重这类肉眼难判断的改动，用可变字体按 400/500/600/700/800/900 逐档截图，
裁同一区域用 PIL 算哈希/像素差确认真的变粗。

## 6. 发布流程（顺序是硬性的）

1. 改 `app/build.gradle.kts` 的 `versionCode` 和 `versionName`。
   **每次发布/替换 release 都必须递增 `versionCode`**（即使沿用同一个 tag/`versionName`，
   应用更新检测以 `update.json` 里的 `versionCode` 为准）。`versionName` 用「角色名 +
   语义版本」，如 `Sunday_hotfix 2.7.7.5`；tag 与 `versionName` 的数字部分对应。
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
   **先构建后提交会让开发者选项里的提交号比发布提交旧一笔，必须避免。**
6. 打 annotated tag 并推送分支和 tag（两个远端都推）：

   ```powershell
   git tag -a v2.7.7.6 -m "Sunday_hotfix 2.7.7.6"
   git push origin Miuix_0.9.5
   git push origin v2.7.7.6
   git push gitee Miuix_0.9.5
   git push gitee v2.7.7.6
   ```

   生成更新清单并随 Release 一起上传（GitHub 与 Gitee 都要上传 `update.json`；
   应用用它的 `versionCode` 判断同 tag 替换后的新构建，并用其中的 SHA-256 校验下载包）：

   ```powershell
   powershell -ExecutionPolicy Bypass -File tools\update-json.ps1 -Tag v2.7.7.6
   gh release upload v2.7.7.6 app\build\outputs\update.json --clobber
   ```

   `update.json` 字段：`format=starswish-update`、`version=1`、`versionCode`、
   `versionName`、`tagName`、`buildCommit`、`apks[]`（name / abi / size / sha256）。

7. 用 `gh release create v2.7.7.6 --latest` 上传五个 APK（外加 `update.json`），
   标题与 `versionName` 相同。Release body 用中英双语总结，并附
   `Commits since <上一版本>` 的分组列表。Gitee 的 tag、Release 说明和附件必须与 GitHub
   保持一致（Gitee 目前靠网页/API 手工上传）。

**替换已发布的同一个 release**（用户要求“用最新提交替换现在发布的这版”时）：

- 走 1–5 步（`versionCode` 必须再 +1），然后 `git tag -fa <tag> -m "<versionName>" <HEAD>`
  并用 `git push -f origin <tag>` / `git push -f gitee <tag>` 移动 tag——这是唯一允许
  改写 tag 的场景，且必须两个远端一起改，避免出现 GitHub 指向旧提交、Gitee 指向新提交。
- 更新 Release body（`gh release edit <tag> --notes-file <文件>`，注意 gh 没有
  `--body-file`，用 `--notes-file`），再 `gh release upload <tag> <五个 APK> update.json
  --clobber`。
- 重新生成并上传 `update.json`，否则同 tag 的旧客户端不会认为有更新。
- 装到真机后核对 `BUILD_COMMIT` 与本地 MD5。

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
- 覆盖安装前可核对签名：

  ```powershell
  & "$env:LOCALAPPDATA\Android\Sdk\build-tools\<最新版本>\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-arm64-v8a-release.apk
  ```

没有签名配置时构建仍会产出 unsigned APK，那种包不能发布。

## 8. 数据、真机与模拟器（高风险区）

- 测试模拟器只用于隔离测试；`tools\smoke-test.ps1` 会 `pm clear` 应用数据。
  **绝对不能对真机运行 smoke-test 或 `pm clear`。**
- 已知问题：`tools\smoke-test.ps1` 里启动 Activity 仍写着旧组件
  `com.kelsuita.starswish/com.starsavings.app.MainActivity`，实际是
  `com.kelsuita.starswish/com.kelsuita.starswish.MainActivity`，运行前先改。
- **真机 PLZ110 没有 root**：不能用 `su` / 直接读写 `/data/data/…`，也不能备份
  应用私有文件。覆盖安装只能靠同签名 `-r`，数据靠系统保留；装完让用户确认心愿和账户都在。
- 模拟器可以 `adb root` 直写 `/data/data/com.kelsuita.starswish/shared_prefs/`；
  debug 包还可以用 `run-as com.kelsuita.starswish` 读写私有文件（`shared_prefs`、
  `no_backup/androidx.work.workdb`）。
- 手写 `savings_v1.xml` 时：
  - 文件是**不带 BOM 的 UTF-8**（不是 UTF-16），写入前先探测编码；
  - `<int>` / `<boolean>` 的值必须写成属性 `value="…"`；写成元素正文会让
    `SharedPreferencesImpl` 抛 `XmlPullParserException: Missing attribute value`，
    随后应用按空数据重写整份文件、把预置键全抹掉；
  - 写完改回应用 uid 属主，`am force-stop` 再 `am start` 才会重新读取；
  - 拉回来用 Python 按 UTF-8 解析校验，别用 `adb shell cat` + PowerShell 重定向。
- `am force-stop` 后应用处于 stopped 状态，WorkManager 不会跑；要验证自动任务先
  `am start`，必要时 `adb shell cmd jobscheduler run -f -n androidx.work.systemjobscheduler
  com.kelsuita.starswish <jobId>`。
- 截图与看图：
  - 全黑通常是屏幕休眠：先 `input keyevent KEYCODE_WAKEUP`，`svc power stayon true`；
  - 用 `adb shell screencap -p /sdcard/x.png` 再 `adb pull`，**不要**在 PowerShell 5.1 里
    `adb exec-out screencap -p > x.png`（`>` 会写成 UTF-16，PNG 直接损坏）；
  - 直接 `read` PNG 查看；要给用户看就复制进工作区 `.temp/evidence/`（浏览器只能打开
    工作区内的文件），`.temp/` 已加进 `.git/info/exclude`。
- 点按命中率低时：`adb shell wm size` 固定分辨率，`uiautomator dump` 拿节点 bounds，
  按坐标 `input tap`；避免盲点。
- 常用调试入口：
  ```powershell
  adb shell am start -n com.kelsuita.starswish/com.kelsuita.starswish.MainActivity
  adb shell am start -a com.kelsuita.starswish.action.OPEN_TAB --ei open_tab 3
  adb shell am start -a com.kelsuita.starswish.action.OPEN_GOAL --es goal_id <id>
  ```
  `open_tab` 取值 0–3（首页 / 账户 / 珍藏馆 / 设置一侧的页序，代码为准）。

## 9. 产品与 UI 约定（必须遵守）

- **风格以 Miuix 0.9.5 官方为准**：官方源码
  `github.com/compose-miuix-ui/miuix`、文档 `compose-miuix-ui.github.io/miuix`、
  wasm demo，以及本机的 `miuix-guidelines` / `miuix-components` skill。
  不要凭感觉发明间距、颜色、动效；改造前先对照官方实现。
- 首页、账户页、珍藏馆统一用 `LazyVerticalGrid`（竖屏 `Fixed(1)`，宽屏 `Fixed(2)`）。
  标题、空态、提示用 `fullWidthItem`；每张卡是独立 lazy item，用 `SectionCardItem`
  或 `StandaloneCardItem`，内部 `animateItem()`；章节卡用 `offset(y = -12.dp)`
  抵消 12dp 列表间距，横幅和汇总卡不偏移。
- 卡片圆角统一 `ui/Cards.kt` 的 `AppCardRadius`（20dp），各页面 `Card` 显式传入。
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
- 横幅百分比**向下截断**，99.9% 不提前显示 100%（`FormattingTest` 有断言）。
- 字体：自定义字体 16 KB–128 MB；TTF/OTF（含可变字体）可用，TTC 只取第一个字面，
  WOFF/WOFF2 未适配。字重是 100–900 的**任意整数（步进 1）**，不是 100 的倍数；
  滑块连续拖动并磁吸到字体命名实例和范围端点；切换字体时把存储值夹到新范围；
  单字重字体回退 400。右侧读数格式如「437 · Medium」。
- 应用锁（`AppLockPage.kt` + `data/AppLock.kt`）：
  - 解锁方式二选一：设备锁屏（device credential）或 Starwish PIN；
  - 自动锁定档位 `0 / 15 / 30 / 60 / 300` 秒（`AppLock.AutoLockChoices`），
    设置页摘要用 `app_lock.auto_short_*`；
  - **关闭应用锁必须先弹确认框**说明后果；设过 PIN 就必须输入当前 PIN；
  - 移除 PIN 也先确认，且只在设备已有锁屏（deviceSecure）时才要求验证；
  - 修改 PIN 必须先验证当前 PIN；锁屏门退场淡出期间忽略输入；
  - 旋转/配置变更不得丢失锁定状态；错误尝试有冷却，锁定后隐藏剩余次数提示。
- 更新检查（`data/AppUpdates.kt`）：简体中文先查 Gitee、失败回退 GitHub，其他语言反之；
  以 `update.json` 的 `versionCode` 判断新旧（同 tag 替换后仍能识别），下载后校验
  SHA-256；支持前台检查与更新通知。
- WebDAV 云端备份：远端目录 `Starswish/`，后缀 `.swenc`（magic
  `STARWISH-WEBDAV-BACKUP-1` + PBKDF2-SHA256 210000 + AES-GCM），最多保留 30 份；
  配置键 `webdav_backup_*`（不进 JSON 备份）；自动备份 WorkManager 每天一次 +
  `MainActivity.onResume` 补跑；读取余额用的 WebDAV 与备份用 WebDAV 相互独立。
- i18n 四种语言：zh-CN / zh-TW / en / ja。新增文案四份一起加。
  **给 JSON 加键要做文本级插入**，不要 `json.dump` 整份重写（会改掉原有排版/转义/换行）。

## 10. 协作习惯

- 用户说中文，用中文回复；需求模糊或涉及设计取舍时**先用提问工具确认**，不要自行假设。
  任何 UI 样式实现前先确认结构与样式。
- 提交信息用英文祈使句、短标题，与现有历史一致（如
  `Confirm turning App lock off instead of toggling it away`）。
  一个提交只做一件事；提交前跑 `:app:testDebugUnitTest`。
- 功能或发布影响 README 时，四份 README 一起改。
- 不要重写已发布的历史，不要 force-push 公共分支；唯一例外是 owner 明确要求替换同一个
  release 时移动该 release 的 tag（两个远端同时改）。
- 改数据层逻辑要补单测；现有测试是按行为命名的，照这个风格加。
- 视觉改动要给模拟器截图证据，别只说“已修复”。
- 联调用的临时 debug source set（`app/src/debug` 下的自签 CA、network security config）
  与本地测试服务器，必须在提交前删除。

## 11. 上手清单

1. 读 `README.md`（以及本文件），了解产品语气和现有功能。
2. `git status` / `git log` / `git branch -vv` / `git remote -v`，确认未提交与未推送内容；
   GitHub 推不动时先检查代理 `127.0.0.1:7897`。
3. 确认 `local.properties`、`keystore.properties`、`starswish-release.keystore` 都在。
   缺失就先问用户，别擅自生成新 key。
4. `.\gradlew.bat :app:testDebugUnitTest` 跑通；首次需要网络。
5. 起模拟器（`tools\start-test-emulator.ps1`），装 `app-x86_64-release.apk`，
   截图确认首页、账户、珍藏馆、设置、应用锁都能打开。
6. `gh auth status` 确认 GitHub CLI 可用；Gitee 账号能推 tag 并能在网页发 Release。
7. 有疑问先问，再动手。
