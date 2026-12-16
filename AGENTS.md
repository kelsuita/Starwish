# Starwish Agent 约定

> 本文件只记录写代码时必须遵守的约束与提醒，不维护版本号、HEAD、测试数量等易变快照。
> 实际状态一律以 `git status` / `git log` / `git branch -vv` / `app/build.gradle.kts` 为准。

## 1. 项目速览（稳定事实）

- Starwish（星愿）：Kotlin + Jetpack Compose 的 Android 攒钱目标应用，界面基于 **Miuix 0.9.5（`0.9.5-rc06`）**。
- applicationId `com.kelsuita.starswish`，单模块 `:app`，根项目名 `StarSavings`，`minSdk 26`。
- 用户维护心愿（SavingGoal）和账户（BankAccount），心愿进度绑定账户余额；金额统一以 `Long` 整数分存储。
- **两个远端**：`origin`（GitHub）与 `gitee`（Gitee 镜像）。分支、tag、Release 说明和附件（五个 APK + `update.json`）必须两边一致；日常提交两边都推。
- 四份语言包 `app/src/main/assets/i18n/{zh-CN,zh-TW,en,ja}.json` 是文案唯一真源，构建时生成系统资源（应用名、无障碍服务标签等）。
- 代码分层：页面与共用组件在包根和 `ui/`，无 UI 的状态与业务逻辑在 `data/`，WebDAV 与小星记账解析在 `sync/`；单测在 `app/src/test/java/com/kelsuita/starswish/`。

## 2. 沟通与决策

- 用中文回复。
- 需求模糊、涉及设计取舍、**任何 UI 样式/结构实现前**先提问确认，不要自行假设。
- 风格以 Miuix 0.9.5 官方为准：官方源码 `github.com/compose-miuix-ui/miuix`、文档 `compose-miuix-ui.github.io/miuix`、wasm demo，以及本机的 `miuix-guidelines` / `miuix-components` skill。不要凭感觉发明间距、颜色、动效。

## 3. 不可违反的约束

- 未经确认不得 `reset --hard`、`clean -fd`、rebase 或丢弃未提交/未跟踪文件。工作区可能带有本机环境文件（`gradle.properties` 的本地增量、未跟踪的 `gradle/gradle-daemon-jvm.properties`）以及未跟踪的 `docs/` 草稿，不要当垃圾清理。
- **本机 `gradle.properties` 的增量（如 `android.sync.suppressAgpWarnings=…`）保持本地、不提交**；`gradle/gradle-daemon-jvm.properties` 同理，是否入库由 owner 决定，默认不动。
- 不重写已发布历史，不 force-push 公共分支。唯一例外：owner 明确要求替换同一个 release 时移动该 release 的 tag，且两个远端一起改。
- 签名：`local.properties`、`keystore.properties`、`starswish-release.keystore` 被 gitignore 排除，不在 git 中。不要重新生成或替换签名 key；缺签名配置时产出的 unsigned APK 不能发布；缺失先问用户。发布包必须用同一把 key 签名，否则老用户无法覆盖升级。
  - Release 证书 SHA-256 指纹：`F3:18:14:49:65:BE:F2:89:B7:A2:57:43:82:63:EC:7A:4B:9D:CE:C9:A8:37:D2:BE:A3:04:FF:A5:7A:6F:7A:63`
  - 发布/安装前用 `apksigner.bat verify --print-certs <apk>` 核对指纹；不一致或 unsigned 的包不得发布。
- 真机：没有 root，禁止 `su` / 直接读写 `/data/data/...`；**绝对不能对真机运行 smoke-test 或 `pm clear`**；覆盖安装只能同签名 `adb install -r`。装完核对 versionCode / versionName / lastUpdateTime 与 APK 哈希，并让用户确认数据仍在。
- 模拟器：`tools\start-test-emulator.ps1` 启动隔离模拟器（`emulator-5580`，可 `adb root`）；`tools\smoke-test.ps1` 会清应用数据，仅用于模拟器。已知该脚本启动 Activity 仍写着旧组件 `com.starsavings.app.MainActivity`（实际是 `com.kelsuita.starswish.MainActivity`），运行前先修正。
- 联调用的临时 debug source set（`app/src/debug` 下的自签 CA、network security config）和本地测试服务器，必须在提交前删除。
- 不要把密钥、token、个人设备信息等敏感内容写进仓库文件。

## 4. 提交与改动规范

- 提交信息用英文祈使句短标题，一件事一个提交；提交前跑 `:app:testDebugUnitTest`。
- 改数据层逻辑要补单测，测试按行为命名。
- 改 UI 要在模拟器上截图核对，别只说编译通过。
- 改文案：四份 i18n JSON 同步加键；**给 JSON 加键做文本级插入**，不要 `json.dump` 整份重写（会改掉原有排版/转义/换行）。
- `I18nTest` 只校验：四份语言包键集合一致、占位符数量一致、源码中字面量 `tr("…")` 的键存在。动态拼接的键（如 `tr("theme.font_weight_$n")`、`tr(error.key)`、`tr(type.labelKey)`）和未使用的键它都不管，需人工核对四语。
- 功能或发布影响 README 时，四份 README 一起改。

## 5. 发布与更新流程（顺序是硬性的）

1. 每次发布/**替换现有 release** 都必须递增 `app/build.gradle.kts` 的 `versionCode`，即使沿用同一 tag/`versionName`（更新检测以 `update.json` 的 `versionCode` 为准）。`versionName` 用「角色名 + 语义版本」，如 `RoleName X.Y.Z`；tag 与版本数字对应。
2. 同步更新四份 README 的当前发布版本链接。
3. **先提交版本改动，再构建 release**（`.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease --offline`）。`BuildConfig.BUILD_COMMIT` 取 `git rev-parse --short HEAD`，先构建后提交会让包内提交号落后一提交。
4. 校验 `app/build/generated/source/buildConfig/release/com/kelsuita/starswish/BuildConfig.java` 中的 `BUILD_COMMIT` 等于当前 HEAD。
5. 打 annotated tag 并推送分支和 tag 到两个远端。替换同一 release 时在最终提交上 `git tag -fa <tag> -m "<versionName>" <HEAD>`，两个远端都 `git push -f` 该 tag。
   **移 tag 后必须 `git ls-remote origin <tag>` 和 `git ls-remote gitee <tag>` 核对两边 `^{}` 指向同一个提交**。曾经出现 GitHub 仍指旧提交、Gitee 已指新提交的情况，结果两边 Release 装出不同代码。
6. **tag 指向最终提交之后**再生成更新清单，`update.json` 随 Release 一起上传（GitHub 与 Gitee 都要传）：

   ```powershell
   powershell -ExecutionPolicy Bypass -File tools\update-json.ps1 -Tag <tag>
   ```

   脚本默认用 tag 指向的 commit 填 `buildCommit`，需要覆盖时传 `-Commit`。`update.json` 字段：`format=starswish-update`、`version=1`、`versionCode`、`versionName`、`tagName`、`buildCommit`、`apks[]`（name / abi / size / sha256）。
7. 创建/编辑 Release：标题与 `versionName` 相同；body 用中英双语总结并附 `Commits since <上一版本>` 分组列表；上传五个 APK **和 `update.json`**。
   - 替换时：`gh release edit <tag> --notes-file <文件>`（`gh` 没有 `--body-file`，只有 `--notes-file`），再 `gh release upload <tag> <五个 APK> app\build\outputs\update.json --clobber`。
   - `gh` 的怪癖：`gh release view --json` 的提交字段是 `name` 而不是 `title`；`gh release upload` 成功时**静默无输出**，必须用资产 `size` / 摘要复核是否真的换了包。
   - Gitee 的 tag、Release 标题/说明、附件必须与 GitHub 逐字一致。Gitee latest API 不返回附件大小；列/删/传附件走 `/repos/{owner}/{repo}/releases/{id}/attach_files` API，token 可用 `git credential fill`（host=gitee.com）获取。同步后回下载 `update.json` 校验 SHA-256。
   - **中文用户走 Gitee 检查更新**（`AppUpdates` 简体中文先查 Gitee），只替换 GitHub 附件等于对中文用户没发新版：两个远端的 APK 与 `update.json` 必须一起换。
8. 真机安装前核对本地 APK 与包内 `BUILD_COMMIT`、哈希一致，再 `adb install --no-streaming -r` 覆盖（绝对不跑 smoke-test / `pm clear`）。

网络提醒：GitHub 推送和 `gh` 需要本机代理；git 的 proxy 配置对 `gh` 不生效，调用 `gh` 前先设置 `$env:HTTPS_PROXY` / `$env:HTTP_PROXY`（地址见本机 git config），git push 卡住时可显式加 `-c http.proxy=... -c https.proxy=...`。Gitee 一般直连。

## 6. 编码约定（必须遵守）

### UI / Compose

- 首页、账户页、统计等列表统一 `LazyVerticalGrid`（竖屏 `Fixed(1)`，宽屏 `Fixed(2)`）。标题、空态、提示用 `fullWidthItem`；每张卡是独立 lazy item，用 `SectionCardItem` / `StandaloneCardItem`（内部 `animateItem()`）。
- 卡片留在自己的 item 边界内，**不要给卡片加负 offset**；标题与首张卡之间需要压缩 12dp 时，用 section header 的 `tightenSectionGap()`（见 `ui/Cards.kt`）。
- 卡片圆角统一 `AppCardRadius`（20dp），各页面 `Card` 显式传入。
- 多选 glass 菜单（句子服务、句子类型、署名内容、位置）统一「全部选择」模式：全选显示「全部选择」；未全选时右侧摘要显示具体所选名称（如「作者 · 出处」）；句子类型和位置至少保留一项；署名允许两项都取消回到「不显示」。自定义字体菜单不在此列。
- 横幅百分比**向下截断**，99.9% 不提前显示 100%（`FormattingTest` 有断言）。
- 心愿目标金额可留空（存 0）：无目标时卡片和横幅隐藏金额、百分比、进度条，状态视为已完成、可移入珍藏馆，且不计入横幅「全部目标」合计；无关联账户时显示「未关联账户」。
- 心愿和账户都有 `note` 字段：默认空串、上限 500 字、存 savings JSON 的 `note`、随备份保留；多行 GlassTextField，最少 1 行、不限最大行数，保存时 trim。心愿备注显示在进度条下、按钮上；账户备注显示在「更新于」下、按钮上。
- 字体：自定义字体 16 KB–128 MB；TTF/OTF（含可变字体）可用，TTC 只取第一个字面，WOFF/WOFF2 未适配。字重是 100–900 的**任意整数（步进 1）**，滑块连续拖动并磁吸到命名实例和范围端点；切换字体时把存储值夹到新范围；单字重字体回退 400。

### 应用锁（`AppLockPage.kt` + `data/AppLock.kt`）

- 解锁方式二选一：设备锁屏（device credential）或 Starwish PIN。**方式选择卡片只在 `hasPin && deviceSecure` 时显示**；没有安全锁屏的设备只能用 Starwish PIN。
- 自动锁定档位 `0 / 15 / 30 / 60 / 300` 秒（`AppLock.AutoLockChoices`），设置页摘要用 `app_lock.auto_short_*`。
- 关闭应用锁必须先弹确认框说明后果；设过 PIN（`settings.hasPin`）时必须输入当前 PIN。
- 「移除 PIN」在 `hasPin` 时始终可见（没有系统锁屏也要能移除）：先弹确认框说明会一并关闭应用锁，并**要求输入当前 PIN 验证通过后才执行**，确认后 `clearAppLockPin()` 同步关闭应用锁。
- 设置/修改 PIN：已设 PIN 时必须先验证当前 PIN；锁屏门退场淡出期间忽略输入。
- 旋转/配置变更不得丢失锁定状态（`isChangingConfigurations` 时不要记录暂停时间）；错误尝试有冷却，锁定后隐藏剩余次数提示，冷却结束且失败次数处于警告区间才显示剩余次数。

### 更新检查（`data/AppUpdates.kt`）

- 简体中文先查 Gitee、失败回退 GitHub；其他语言反之。
- 每次进入前台（`RESUMED`）自动检查一次（2 秒去抖），不做后台定时/轮询。
- **Release 指纹**：`releaseKey(release) = "${tagName}|${versionCode ?: 0}|${buildCommit.orEmpty()}"`，三个字段都来自 Release 里的 `update.json`（`buildCommit` 由 `tools/update-json.ps1` 取 tag 指向的提交，`versionCode` / `versionName` 来自 `app/build.gradle.kts`）。
  - 自动弹窗去重：进程内 `lastAutoPresentedKey`，同一指纹只自动弹一次；判定无更新时清空。
  - 通知去重：持久化在 `savings_v1.xml` 的 `update_notified_release_key`；同一指纹只发一次通知，划掉通知或重开应用不会重复提醒；Release 被替换后 versionCode/commit 变化，指纹变化会重新提醒。
- **新版本判定 `isUpdateAvailable`**：优先比较 `versionCode`（远端 > 当前 为有更新，远端 < 当前为无更新）；`versionCode` 相等或清单缺失时回退语义版本比较（当前 `versionName` vs 远端 tag/versionName）。`buildCommit` 只进指纹、不参与新旧比较——所以同 tag 替换时**必须递增 `versionCode`**，只改 `buildCommit` 不会被认作更新。
- 更新通知复用现有通知设置页（`notify_app_updates` / 「应用更新」开关）；判定无更新、或开始下载时取消通知。
- 下载时边下边算 SHA-256，按清单校验 `size` 与 `sha256`；还会校验包名与已安装应用一致，release 包要求签名与已安装证书一致（`signedLikeInstalled`）。点击通知经 `EXTRA_OPEN_UPDATE` 打开更新弹窗（进程被杀后由 `openDialogAfterCheck` 在下次检查成功时补开）。

### 数据 / 备份 / WebDAV

- 存储文件：`/data/data/com.kelsuita.starswish/shared_prefs/savings_v1.xml`（`goals`、`accounts` 等键；同目录还有 `goal_milestones_v1` 里程碑记录）。
- 删除心愿或整体导入后必须清理已不存在心愿的里程碑记录（`GoalMilestones.forget` / `retain`）。
- 备份导入会校验版本、金额范围、账户关联，然后整体替换数据。
- WebDAV 云端备份：远端目录 `Starswish/`，后缀 `.swenc`（magic `STARWISH-WEBDAV-BACKUP-1` + PBKDF2-SHA256 210000 + AES-GCM），最多保留 30 份；配置键 `webdav_backup_*` 不进 JSON 备份；自动备份 WorkManager 每天一次 + `MainActivity.onResume` 补跑；读取余额用的 WebDAV 与备份用 WebDAV 相互独立。
- **WebDAV 同源判断必须比较有效端口**：服务器会返回带显式默认端口的绝对 href（如 `https://host:443/…`），而配置的 base 可能是 `https://host/dav/`（`URL.port == -1`）。直接比 `URL.port` 会把两者误判为不同源并报 `webdav.error_host`；要用 `effectivePort(url) = url.port.takeIf { it != -1 } ?: url.defaultPort`（见 `WebDavClient.kt`）。
- **小星备份数据库条目名不能只认写死的值**：`WebDavClient.kt` 目前固定 `DATABASE_ENTRY_NAME = "v4.0.8_db2"`，小星升级改名后整体读取失败并报 `webdav.error_version`。改动这段逻辑时按条目名后缀/模式匹配，或至少加旧名回退，别继续把版本号写死。

## 7. 环境与调试提醒

- 工作目录路径含中文，`android.overridePathCheck=true` 就是为此，不要改路径。首次构建需要网络（下载 Gradle / JVM / 依赖），缓存热了之后才可用 `--offline`。
- PowerShell 5.1 读 UTF-8 无 BOM 的中文文件用 `Get-Content -Encoding UTF8`，否则可能乱码。
- **不要把中文文本当命令行参数传给 CLI**：PowerShell 5.1 会按 ANSI 编码传参，`gh release edit --notes`、python `-c`、curl `-d` 里的中文都可能变成乱码。正确做法是把内容写进 UTF-8 文件（`io.open(path, 'w', encoding='utf-8', newline='\n')`），再让命令读文件（`--notes-file`、`--body-file` 等）；也不要用 `>` 或 `Out-File -Encoding utf8` 中转。
- 模拟器：`tools\start-test-emulator.ps1`（AVD `StarSavingsTest`，日志在 `%LOCALAPPDATA%\Temp\opencode\star-savings-emulator\`），装 `app-x86_64-release.apk`；真机（序列号用 `adb devices` 查）装 `app-arm64-v8a-release.apk`，先 `am force-stop` 再原地覆盖。
- 截图：全黑通常是屏幕休眠，先 `input keyevent KEYCODE_WAKEUP`、`svc power stayon true`；用 `adb shell screencap -p /sdcard/x.png` 再 `adb pull`，**不要**在 PowerShell 5.1 里 `adb exec-out screencap -p > x.png`（`>` 会写成 UTF-16 损坏 PNG）。要给用户看就复制进工作区 `.temp/evidence/`（`.temp/` 已加入 `.git/info/exclude`）；核对整页可调 `wm density`。
- 点按命中率低时：用 `uiautomator dump` 拿节点 bounds，按坐标 `input tap`；`dump` 偶发 null root，重试即可。
- 手写 `savings_v1.xml`（仅模拟器）：必须是不带 BOM 的 UTF-8；`<int>` / `<boolean>` 的值必须是属性 `value="…"`（写成元素正文会导致 `SharedPreferencesImpl` 抛 `XmlPullParserException`，随后应用按空数据重写整份文件）；写完改回应用 uid 属主与权限，`am force-stop` 再 `am start` 才重新读取；拉回来用 Python 按 UTF-8 解析校验，不要 `adb shell cat` + PowerShell 重定向。
- `am force-stop` 后应用处于 stopped 状态，WorkManager 不会跑；验证自动任务先 `am start`，必要时 `adb shell cmd jobscheduler run -f -n androidx.work.systemjobscheduler com.kelsuita.starswish <jobId>`。
- 常用调试入口：
  - `adb shell am start -n com.kelsuita.starswish/com.kelsuita.starswish.MainActivity`
  - `adb shell am start -a com.kelsuita.starswish.action.OPEN_TAB --ei open_tab <0-3>`：0 首页 / 1 账户 / 2 统计 / 3 设置（珍藏馆是页面 9，不走 open_tab）
  - `adb shell am start -a com.kelsuita.starswish.action.OPEN_GOAL --es goal_id <id>`
- 同 versionCode 覆盖安装后，核对 `dumpsys package com.kelsuita.starswish` 的 versionCode / versionName / lastUpdateTime 以及 APK 哈希一致。

## 8. 上手检查

1. `git status --short` / `git log --oneline -8` / `git branch -vv` / `git remote -v`，确认未提交与未推送内容。
2. 确认 `local.properties`、`keystore.properties`、`starswish-release.keystore` 存在；缺失先问用户，别擅自生成新 key。
3. `.\gradlew.bat :app:testDebugUnitTest` 跑通（首次需要网络）。
4. 有疑问先问，再动手。
