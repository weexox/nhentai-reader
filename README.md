# NH Reader

NH Reader 是一个面向 Android 的 nhentai.net 第三方客户端，使用 **Kotlin + Jetpack Compose** 原生开发。应用提供画廊浏览、搜索与分类筛选、作品详情、同系列作品检索、收藏和漫画阅读功能，安装包可直接侧载到 Android 手机。

[![Latest release](https://img.shields.io/github/v/release/weexox/nhentai-reader)](https://github.com/weexox/nhentai-reader/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF)](https://kotlinlang.org/)

> [!WARNING]
> **仅限 18 岁及以上成年人个人使用。** 本应用不是 nhentai.net 官方产品，也不托管、存储或分发任何漫画内容。全部标题、标签、图片等内容均来自第三方站点，其可用性和合法性由相应站点及用户所在地区法律决定。请遵守当地法律法规；如你未满 18 周岁或所在地区不允许访问此类内容，请勿下载、安装或使用。

## v1.2.0 更新亮点

- **作品详情按类别展示可选标签**：作者、社团、原作、人物、语言、分类、标签分区显示，直接点击任意一项即可按该类型检索。
- **分类筛选入口更新**：搜索页“分类筛选”面板按七类浏览热门条目或模糊搜索，作者、社团等类型使用各自的查询前缀，不会混在一起。
- **自动检索同系列前后篇**：打开作品后按作者与作品基础名自动查找同系列，识别集数、归并同一集的不同版本，并提供“上一本 / 下一本”、单行本列表与合集列表。
- **请求更稳健**：读取列表中的 `tag_ids` 用于系列匹配合并；遇到站点限流（HTTP 429）时自动退避重试。

## 功能一览

### 浏览与搜索

- 首次启动显示 18+ 年龄确认，确认后在本地记住。
- 首页默认显示最新画廊，双列封面卡片展示标题、页数、收藏数。
- 搜索框支持直接输入标题关键词，也兼容 nhentai 查询语法，例如 `artist:saigado Mother-Bation`、`tag:"full color"`、`language:chinese`。
- 排序：最新、最热、今日热门、本周热门、本月热门。
- 结果区显示结果总数，支持点击“加载更多”分页；请求失败时可重试。

### 分类筛选与标签收藏

搜索页 **分类筛选** 打开底部选择面板。原站的七类可选项都可以在这里按类型筛选：

| 面板分类 | 查询类型 | 可筛选的内容示例 |
| --- | --- | --- |
| 标签 | `tag` | full color、multi-work series 等内容标签 |
| 语言 | `language` | chinese、english、japanese 等 |
| 作者 | `artist` | 画师 / 作者，如 saigado |
| 原作 | `parody` | original 或原作名称 |
| 人物 | `character` | 作品中的角色 |
| 社团 | `group` | 同人社团 / 团体 |
| 分类 | `category` | doujinshi、manga 等作品类别 |

- 不输入关键词时，每个分类显示该类型的热门条目；输入关键词后在该类型内模糊搜索。
- 可同时勾选多项，面板外的搜索区以标签形式显示已选项；关键词与多项分类条件按 AND 组合。点击已选标签可移除。
- 点击条目右侧的 ☆ 可收藏常用标签；面板顶部 **我的收藏** 查看已收藏的标签，并支持按名称过滤。
- 从作品详情页点击分类标签时会清空原关键词与旧条件，只按所点的这一项（带准确类型）重新检索。

### 作品详情

- 展示封面、标题（可用时附日文标题）、页数、收藏数、上传日期，以及“开始阅读（N 页）”按钮。
- 右上角 ♥ 收藏 / 取消收藏整部作品；收藏的漫画显示在底栏 **收藏** 页。
- **同系列作品** 区域自动加载，可查看前后篇和所有单行本，详见下一节。
- **作品分类** 区按 `作者 → 社团 → 原作 → 人物 → 语言 → 分类 → 标签` 的顺序分组展示该作品在接口中实际带有的分类；没有的类别不显示空栏。
- 每个分类标题显示中文名称与该类条目数；每个标签显示名称和站点统计计数，例如 `saigado · 782`。标签可点击，并携带自己的类型回到搜索页，因此作者 `saigado` 与同名社团 `saigado` 会分别按 `artist:` 和 `group:` 查询。

### 同系列自动检索

打开任意作品详情后，应用会自动检索同一作者名下的同系列作品，不需要手动逐本搜索。识别结果会直接显示在详情页：

- 顶部给出识别到的系列基础名与作者名，例如 `系列：Mother-Bation · saigado`。
- **← 上一本 / 下一本 →**：显示相邻单行本的集数标签，点击直接打开相邻作品的详情页；当前已是第一本或最后一本时对应按钮禁用并显示“无”。
- **全部单行本（N）**：按集数排序展示每个集数的代表作品，包括缩略图、集数标签、页数、标题、语言及版本数；当前打开的一本标记“当前”并高亮，其他行可点击进入。
- **版本数**：同一集存在多个翻译、扫图或发行版本时只占一个集数位置，并标注“N 个版本”；顶部显示匹配到的发行版本总数。当前作品始终作为当前集展示；其他集有多个版本时，优先选择与当前作品语言一致的版本，其次页数更多、收藏更多的版本作为列表代表。界面只展示代表版本，其余版本计入版本数量。
- **合集 / 总集篇**：单独列出，不参与单行本前后篇排序。当前作品本身是合集时，会提示不参与排序。
- 如果没有找到其他同系列作品，会显示“没有找到其他同系列作品（仅识别到当前这一本）”；如果作品没有作者信息或标题无法识别，会给出对应说明。
- 网络失败、403 或 429 时显示失败原因，并提供“重新检索”。

#### 识别规则

识别完全基于作品的作者标签与标题文本，属于自动推断，不依赖站点的官方系列 ID：

1. 以当前作品的作者类型标签（`artist`）为限定条件，用“作者 slug + 清洗后的基础名”搜索该作者的作品，每个作者最多读取 5 页候选结果。
2. 清洗标题时去掉开头的 `[作者/社团]`、`(Cxx)` 等前缀，截取 `|` 前的主标题，并去除末尾的语言、汉化组、Digital、页数等发行信息及目录号（如 `DLO-16`）；英文、日文、基础标题均会参与匹配。
3. 候选作品须带有相同作者标签（候选含 `tag_ids` 时校验），其基础名规范化后须与当前作品一致；标点、大小写与多余空格不影响匹配。
4. 常见集数写法均可参与排序：

| 标题写法（示例） | 识别结果 |
| --- | --- |
| `Mother-Bation`（无集数） | 未编号，按第一本排在数字集数之前 |
| `Virgin Revenger 4`、`Haramaseya 3.5` | 末尾整数或小数集数 |
| `SAKI 38 Ch. 8`、`Vol. 2`、`Part 3`、`#4`、`第9話`、`第9话` | 显式章节 / 卷数标记（`SAKI 38` 中的 38 不会被误当作集数） |
| `憧れのあの人が…前編`、`中編`、`後編` / `上巻`、`下巻` | 前后篇按 1、2、3 排序 |
| `SAKI 38 Saishuuwa`、`Final Chapter`、`最終話`、`最終回` | 最终话，排在数字集数之后 |
| `Iromachi ... Ch. 1-15`、`Vol. 1-3`、标题含 `Compilation / Omnibus / 総集編 / 总集篇`，或带合集标签 | 合集 / 总集篇，不参与前后篇排序 |

5. 集数键相同（同一种类型和数字）的条目归并为一集的不同版本；排序为 **未编号 → 数字集数升序 → 最终话**，小数按数值比较。语言标签显示为中文、英文、日文、无字或其他语言。

#### 边界与限制

- 这是基于标题的启发式匹配，不是官方作品关系数据。不同语言标题的基础名差异过大、标题完全不含共同作品名、作者改名或没有作者标签时，可能只能识别到当前这一本。
- 反过来，同一作者名下基础名恰好相同但实际不相关的作品也可能被归入同一列表；请以列表中的标题与集数核对。
- 候选范围受站点搜索接口与每个作者 5 页上限限制，接口未返回的作品无法参与匹配。

### 收藏

- **收藏的漫画**：详情页右上角 ♥ 添加 / 取消，底栏“收藏”页以双列卡片查看并重新打开详情。
- **收藏的标签**：在分类筛选面板的标签行点击 ☆，可在“我的收藏”中集中取用。
- 年龄确认、收藏的漫画与收藏的标签保存在设备本地（SharedPreferences），不上传到本项目服务器；卸载应用或清除应用数据会移除这些本地记录。

### 阅读器

- 详情页点击“开始阅读”，以全屏黑色背景逐页阅读；顶部显示“当前页 / 总页数”并可返回。
- 左右滑动翻页；多页作品底部提供进度条，拖动松手后跳转到对应页。
- 双击放大到 2.5×，再次双击还原；双指捏合可在 1×–5× 之间缩放，放大后可拖动画面，放大状态下锁定翻页。切换页面后自动还原缩放。
- 图片地址来自接口下发的 CDN 列表，同一页按索引轮换服务器。

## 下载与安装

请前往 [GitHub Releases](https://github.com/weexox/nhentai-reader/releases/latest) 下载最新版 APK：

- 最新版本：**v1.2.0**（`versionCode = 3`，`versionName = "1.2.0"`）
- 发行附件：[app-release.apk](https://github.com/weexox/nhentai-reader/releases/latest/download/app-release.apk)
- 系统要求：Android 8.0（API 26）及以上；目标与编译 SDK 为 API 35
- 权限：仅需要网络访问（`INTERNET`）；不申请存储、联系人、定位等权限
- 大小：11,694,380 字节；SHA-256：`c6e868dde0714c329788b8ee02f8d01ee6603e6521617d9ff4919e5acfbeb959`

安装方法：下载 APK 到手机，允许浏览器或文件管理器“安装未知来源应用”，然后侧载安装。首次启动需确认已年满 18 周岁且当地允许访问此类内容。

官方发布的 v1.2.0 与 v1.1.0 使用同一发行签名与包名 `com.nhentai.reader`，通常可直接覆盖升级；升级前收藏保存在本地。若自行构建且未配置相同签名，可能因签名不同无法覆盖官方版，需要先卸载旧版（会清空本地数据）。

## 从源码构建

### 环境要求

- JDK 17 或更高（推荐 JDK 21）
- Android SDK：`platforms;android-35`、`build-tools;35.0.0`、`platform-tools`
- Gradle Wrapper 8.11.1、Android Gradle Plugin 8.7.3、Kotlin 2.0.21（由项目配置，无需单独安装 Gradle）
- 构建过程需要访问 Google Maven 与 Maven Central；首次构建需要联网下载依赖

### 获取源码并构建

```bash
git clone https://github.com/weexox/nhentai-reader.git
cd nhentai-reader

# 在项目根目录创建 local.properties，指向本机 Android SDK（已被 .gitignore 忽略）
# sdk.dir=/path/to/Android/Sdk    # Windows 示例：sdk.dir=C:/Users/you/AppData/Local/Android/Sdk

# 将 JAVA_HOME 指向 JDK 21 后执行
./gradlew assembleRelease
# 发行产物：app/build/outputs/apk/release/app-release.apk
```

Windows 命令行使用 `gradlew.bat assembleRelease`；也可直接用 Android Studio 打开项目并选择 Release 构建。调试构建执行 `./gradlew assembleDebug`，产物为 `app/build/outputs/apk/debug/app-debug.apk`。

### Release 签名

在项目根目录放置 `keystore.properties` 与对应密钥文件（两者均被 `.gitignore` 忽略，不会进入版本库）：

```properties
storeFile=keystore/nh-reader-release.jks
storePassword=你的密码
keyAlias=nhreader
keyPassword=你的密码
```

存在 `keystore.properties` 时 Release 使用其中配置的签名；不存在时自动回退为 debug 签名，仅供本地构建测试，正式分发的 APK 不应使用 debug 签名。

如构建环境需要代理，可在 `gradle.properties` 中配置 `systemProp.http.proxyHost`、`systemProp.http.proxyPort`、`systemProp.https.proxyHost`、`systemProp.https.proxyPort`。

## 技术栈

- **语言 / UI**：Kotlin 2.0.21、Jetpack Compose Material 3（Compose BOM 2024.12.01）、Material Icons Extended
- **构建**：Gradle 8.11.1、AGP 8.7.3、JVM target 17、`compileSdk/targetSdk 35`、`minSdk 26`
- **导航与状态**：Navigation Compose 2.8.5、Lifecycle Runtime / ViewModel Compose 2.8.7、Activity Compose 1.9.3、Coroutines 1.9.0
- **网络与图片**：OkHttp 4.12.0、`org.json`、Coil Compose 2.7.0
- **存储**：Android SharedPreferences + StateFlow（收藏与年龄确认）
- **架构**：单模块 `:app`，无第三方 SDK、无统计埋点；按 `api / data / ui` 分包

## 项目结构

```text
nhentai-reader/
├── app/
│   ├── build.gradle.kts                 # 应用版本、SDK、签名与依赖
│   └── src/main/
│       ├── AndroidManifest.xml           # 单 Activity，仅申请 INTERNET
│       ├── res/                          # 主题、字符串、启动图标
│       └── java/com/nhentai/reader/
│           ├── MainActivity.kt           # 年龄确认、主题、底部导航与 NavHost
│           ├── api/
│           │   ├── Api.kt                # OkHttp API 客户端、CDN 地址、429 退避
│           │   ├── Models.kt             # Gallery、Tag、分页结果等数据模型
│           │   └── SeriesFinder.kt       # SeriesMatcher 纯逻辑 + SeriesRepository 检索
│           ├── data/
│           │   └── FavoritesStore.kt     # 本地收藏存储（漫画 / 标签）
│           └── ui/
│               ├── SearchScreen.kt       # 搜索、排序、结果网格、分类筛选面板
│               ├── SearchViewModel.kt    # 查询拼接、分页、从详情跳转筛选
│               ├── DetailScreen.kt       # 详情、同系列区域、作品分类
│               ├── ReaderScreen.kt       # 翻页阅读器、缩放拖动、进度条
│               ├── FavoritesScreen.kt    # 已收藏漫画列表
│               └── Theme.kt              # Material 主题与配色
├── build.gradle.kts                      # AGP / Kotlin 插件版本
├── settings.gradle.kts
├── gradle.properties
└── gradle/wrapper/                       # Gradle 8.11.1 Wrapper
```

导航路由为 `search`、`favorites`、`detail/{id}`、`reader/{id}`。搜索页与详情页共用同一个 Activity 作用域的 `SearchViewModel`，因此从详情页点击分类标签可直接带着对应筛选条件回到搜索页；同系列前后篇则通过新的 `detail/{id}` 页面打开。

## 数据来源与网络行为

应用只直接访问 `https://nhentai.net` 的公开 API v2 及其图片 CDN，不抓取网页 HTML。使用的接口：

| 用途 | 端点 |
| --- | --- |
| 最新画廊 | `GET /api/v2/galleries?page=` |
| 搜索与排序 | `GET /api/v2/search?query=&sort=&page=` |
| 作品详情 / 页图列表 / 作者与标签 | `GET /api/v2/galleries/{id}` |
| CDN 图片与缩略图服务器 | `GET /api/v2/cdn` |
| 某类热门标签 | `GET /api/v2/tags/{tag_type}?sort=popular&page=&per_page=` |
| 分类内关键词联想 | `POST /api/v2/tags/search`（可带 `type` 与 `limit`） |

- 排序值：`date`、`popular`、`popular-today`、`popular-week`、`popular-month`。
- 没有关键词且排序为“最新”时使用 `/galleries`；其余排序使用 `/search`。搜索条件由输入关键词及已选标签的 `类型:slug` 拼接，空格分隔即 AND。
- 所有请求使用 HTTPS（应用禁止明文流量），并附带浏览器 User-Agent 与站点 Referer；图片可直接从 CDN 服务器加载。
- HTTP 429 表示站点限流，`Api.execute` 会按 2.5 秒、5 秒、7.5 秒线性退避，最多重试 3 次；仍失败时在界面显示错误。系列检索在连续请求之间额外间隔约 2 秒，并对同一作品详情缓存结果；“重新检索”会清空缓存后重试。
- 403、404、超时或网络不可达时，界面会显示可读的失败信息并提供重试入口。
- 年龄确认与收藏数据仅保存在本机 `nreader` SharedPreferences 中；搜索列表与系列匹配结果是内存缓存，不写入磁盘。应用本身不收集或上传个人信息，但访问第三方 API 与 CDN 时仍受对应站点的隐私实践约束。

## 已知限制

- **依赖第三方服务**：站点 API、CDN、访问策略或数据结构可能随时变化或限流，导致加载失败、图片不可用或功能失效；本项目不绕过 Cloudflare、地区限制或付费墙。
- **系列自动匹配为启发式**：识别依赖作者标签与标题中的共同基础名，可能漏检标题差异过大的同系列作品，也可能误合并同作者同名基础的无关作品；详见“同系列自动检索 → 边界与限制”。
- **同一集多版本只显示代表版本**：列表中的“N 个版本”与顶部“发行版本”为归并后的计数，不提供独立的版本切换列表。
- **成人内容与法律风险**：内容由第三方提供，应用不保证其准确性、合法性或持续可用；用户须自行确认年龄与所在地区法律规定。

## 版本记录

### v1.2.0 — 2026-12-21

- 作品详情新增按七类分组展示的“作品分类”，每个标签可点击并按准确类型筛选；原站分类中的作者、社团、原作、人物、语言、分类与标签分别显示。
- 搜索页“标签筛选”升级为“分类筛选”，面板可按标签、语言、作者、原作、人物、社团、分类及本地标签收藏筛选，占位提示与分类标题同步更新。
- 新增同系列作品自动检索：按作者与基础标题匹配，识别无编号、整数 / 小数集数、章节标记、前后篇、最终话与合集，提供上一本 / 下一本导航、单行本列表、版本归并与合集分组。
- API 客户端新增 HTTP 429 退避重试，列表解析读取 `tag_ids`；版本号升至 `1.2.0`（`versionCode 3`）。

### v1.1.0 — 2026-12-20

- 新增漫画收藏与标签收藏，底部增加收藏页。
- 修复热门排序；阅读器新增底部进度条跳页，保留左右翻页、双击与捏合缩放。

[查看全部发行版本](https://github.com/weexox/nhentai-reader/releases)
