# NH Reader

一个用于个人在 Android 上浏览、搜索和阅读 nhentai.net 画廊的客户端（原生 Kotlin + Jetpack Compose）。

> 仅限 18 岁及以上成年人个人使用。内容来自第三方网站，应用不存储、不分发任何内容。

## 功能

- 18+ 年龄确认（首次启动，本地记住）
- 搜索：支持直接输入关键词，也支持通过 `tag:` / `language:` / `artist:` 等前缀查询
- 标签筛选：底部弹出标签选择器，可按 标签/语言/画师/原作/角色/社团/分类 浏览热门标签或模糊搜索，多选为 AND 关系
- 排序：最新 / 最热 / 今日热门 / 本周热门 / 本月热门
- 最新画廊列表（无搜索条件时默认展示）
- 分页加载更多
- 画廊详情：封面、标题、页数、收藏数、上传日期、标签列表
- 阅读器：左右滑动翻页、双击放大/还原、双指捏合缩放与拖动（放大时锁定翻页）

## 构建

需要 JDK 17+（推荐 21）与 Android SDK（platforms;android-35、build-tools;35.0.0、platform-tools）。

```bash
# 设置 JAVA_HOME 指向 JDK 21
gradle assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

项目已附带 gradlew wrapper，也可以直接：

```bash
./gradlew assembleDebug
```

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
