# NH Reader

一个用于个人在 Android 上浏览、搜索和阅读 nhentai.net 画廊的客户端（原生 Kotlin + Jetpack Compose）。

> 仅限 18 岁及以上成年人个人使用。内容来自第三方网站，应用不存储、不分发任何内容。

## 功能

- 18+ 年龄确认（首次启动，本地记住）
- 搜索：支持直接输入关键词，也支持通过 `tag:` / `language:` / `artist:` 等前缀查询
- 标签筛选：底部弹出标签选择器，可按 标签/语言/画师/原作/角色/社团/分类 浏览热门标签或模糊搜索，多选为 AND 关系
- 标签收藏：标签选择器中点击 ☆ 收藏常用标签，顶部"我的收藏"可快速筛选（支持按名称过滤）
- 排序：最新 / 最热 / 今日热门 / 本周热门 / 本月热门
- 最新画廊列表（无搜索条件时默认展示；热门排序使用通配查询 `*`）
- 分页加载更多
- 画廊详情：封面、标题、页数、收藏数、上传日期、标签列表
- 漫画收藏：详情页右上角 ♥ 收藏/取消收藏，底栏"收藏"页集中查看已收藏漫画
- 阅读器：左右滑动翻页、双击放大/还原、双指捏合缩放与拖动（放大时锁定翻页）、底部进度条拖动跳页

## 构建

需要 JDK 17+（推荐 21）与 Android SDK（platforms;android-35、build-tools;35.0.0、platform-tools）。

```bash
# 设置 JAVA_HOME 指向 JDK 21
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

调试构建：`./gradlew assembleDebug`（产物 `app/build/outputs/apk/debug/app-debug.apk`）。

Release 签名：在项目根目录放置 `keystore.properties`（已被 .gitignore 忽略）：

```properties
storeFile=keystore/nh-reader-release.jks
storePassword=你的密码
keyAlias=nhreader
keyPassword=你的密码
```

未提供 `keystore.properties` 时，release 会自动回退使用 debug 签名（可直接侧载安装）。

如需通过代理构建，请在 `gradle.properties` 中配置 `systemProp.http(s).proxyHost/Port`。

## 安装

将 `app-debug.apk` 传到手机，允许"安装未知来源应用"后侧载安装。

## 技术栈

- Kotlin 2.0.21 + Jetpack Compose Material3（BOM 2024.12.01）
- Navigation Compose
- OkHttp 4.12 + org.json 解析
- Coil 2.7 图片加载
- 数据来源：https://nhentai.net/api/v2（/api/v2/search、/api/v2/galleries、/api/v2/galleries/{id}、/api/v2/tags/search、/api/v2/tags/{type}、/api/v2/cdn）

## 已知说明

- 网站接口可能变动或触发访问限制（403 等），应用会显示错误并支持重试。
- 图片服务器取自 `/api/v2/cdn`，失败时回退到 i1-i4 / t1-t4。
