# 简洁浏览器（SimpleBrowser）

一个单 Activity 的极简 Android 浏览器。无广告 SDK、无后台服务、无第三方依赖（除 `androidx.webkit` 一包），安装包约 111 KB。

下载安装包：见 Releases 页。

## 系统要求

- Android 8.0（API 26）及以上，targetSdk 34
- 需要系统 WebView；应用内代理依赖 WebView 61+ 的 `PROXY_OVERRIDE` 特性

## 功能

### 浏览

- 顶部胶囊地址栏：输入网址直接打开；输入普通文字走当前搜索引擎
- 输入自动识别：`https://xxx`、`www.baidu.com`、`192.168.1.1:8080` 都按网址处理，其余当关键词
- 底栏五个按钮：后退 / 前进 / 刷新 / 标签 / 主页，不可用时自动置灰
- 多标签：最多 8 个，每个标签独立返回栈，列表中标 `●` 的是当前标签
- 顶部加载进度条；加载失败显示错误码与中文提示，轻触重试
- 返回键优先网页后退，全屏视频时优先退出全屏，根页面连按两次退出
- 左滑返回（屏幕左侧 22% 区域右滑）、页面顶部下拉刷新
- 非 http(s) 链接（`tel:`、`mailto:`、`intent:` 等）交给系统应用

### 主页（壁纸风格）

- 全屏壁纸 + 深色渐变遮罩，白色 Explore 标题
- 顶部独立地址栏，只用于输入网址
- 胶囊搜索框，**长按左侧放大镜可切换搜索引擎**（立即生效，不用进设置）
- 站点快捷方式 4 列网格：彩色渐变圆形底 + 名称首字；点「+」添加，长按删除
- 壁纸自定义（相册选图，按屏幕尺寸降采样后存应用私有目录），可恢复默认渐变

### 代理

- 应用内设置 HTTP / SOCKS5 代理，作用于 WebView 的全部请求
- **支持用户名密码认证**。实现方式：App 在 `127.0.0.1` 起一个本地 SOCKS5 服务，WebView 连本地端口，认证与转发由 `LocalProxy` 完成（Chromium 不会把代理凭据带进 SOCKS5 握手，所以必须自带一层）
- 设置里有分段自检：① TCP 连接 ② HTTP 转发 / SOCKS5 握手 ③④ CONNECT 隧道，结果用弹窗逐条列出，便于定位是网络、ACL 还是认证问题
- 代理变更后重建 WebView，避免旧连接继续直连

### 其他

- 下载：接入 `DownloadManager`，带 UA 与 Cookie（防盗链场景可用），落系统下载目录
- 上传：`onShowFileChooser` 接系统文件选择器，支持多选
- 全屏视频：`onShowCustomView` 独立黑底容器，覆盖包括底栏在内的全部界面
- 网页权限：摄像头 / 麦克风 / 受保护媒体放行，地理定位自动同意
- 历史记录：最近 200 条，同地址去重，可查看 / 重开 / 清空
- 设置里「加到主页」：把当前页存为快捷方式
- 深色模式：跟随系统，顶栏 / 底栏 / 图标与网页（WebView 强制暗色，Android 10+）一起切换
- 一键清缓存：WebView 缓存、Cookie、LocalStorage、历史一起清
- 极简广告拦截：按域名表拦截常见广告与统计域名（约 50 个）

## 构建

仓库里没有 Gradle 工程文件，走的是手工构建脚本 `build.sh`：`aapt2 → javac → d8 → zipalign → apksigner`。

需要准备：

- Android SDK：`build-tools;34.0.0`、`platforms;android-34`
- JDK 11（脚本会用到 `javac` 与 `keytool`）
- `libs/androidx-webkit-1.8.0.jar`（仓库已附带）

修改 `build.sh` 顶部的 `SDK`、`JDK` 路径，然后：

```bash
export JAVA_HOME=/path/to/jdk-11
export PATH="$JAVA_HOME/bin:$PATH"
./build.sh
```

产物为 `SimpleBrowser.apk`，使用仓库内的 `debug.keystore`（alias `simple`，口令 `android`）签名，可直接安装。

## 项目结构

```
app/src/main/
├── AndroidManifest.xml
├── java/com/simple/browser/
│   ├── MainActivity.java     主页、多标签、下载、全屏、深色、手势
│   ├── SettingsDialog.java   搜索引擎、代理（含认证与分段自检）
│   ├── LocalProxy.java       本地 SOCKS5 转发，负责远端认证
│   ├── GestureWebView.java   左滑返回 / 下拉刷新
│   ├── AdBlock.java          广告域名拦截
│   ├── History.java          浏览历史
│   ├── Shortcuts.java        主页快捷方式数据与配色
│   ├── ShortcutDialog.java   添加快捷方式
│   └── Prefs.java            设置存取
└── res/                      布局、图标（全 vector）、颜色、样式
```

## 已知限制

- 代理规则依赖系统 WebView 的 `PROXY_OVERRIDE`；个别定制 ROM 的旧版 WebView 不支持，设置页会红字提示
- 广告拦截是域名表匹配，不做元素级规则，对同域广告无效
- 网页 JS 弹窗（`alert` / `confirm`）沿用 WebView 默认行为
- `blob:` / `data:` 链接的下载未实现
- 标签会话会随进程保存：全部标签（含空白标签）、顺序、当前标签、无痕标记写入本地文件，冷启动按原样还原（页面内容重新加载，不回放历史栈）

## 更新日志

- **2.0** — 多标签、下载、上传、全屏视频、网页权限、历史记录、加到主页、深色模式、手势、清缓存、广告拦截
- **1.9** — 修复主页地址栏被 `ScrollView` 遮挡导致点不动、与右上角设置按钮重叠
- **1.8** — 主页地址栏、长按放大镜切换搜索引擎、重画搜索图标、修复 IPv4 识别
- **1.7** — 本地 SOCKS5 转发，代理认证可用
- **1.6** — HTTP / SOCKS5 代理支持用户名密码
- **1.5 / 1.4** — 代理分段自检（TCP → 转发 → 隧道）
- **1.3** — 代理保存后重建 WebView、错误页中文提示、重画刷新图标
- **1.2** — 壁纸主页、快捷方式网格、沉浸式悬浮底栏
- **1.1** — 自定义搜索引擎、应用内 HTTP / SOCKS5 代理
- **1.0** — 极简 WebView 浏览器

## License

MIT
