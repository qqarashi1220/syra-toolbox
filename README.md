# 赛拉 SYRA 宝藏工具箱（GitHub + Netlify 静态分发站）

专为抖音科技/工具博主打造的**可持续上新、零成本、免网盘限速**个人工具导航站与高速直链下载站。

- **当前首发工具**：`#01 3D 胖猫桌面鼠标 · CatCursor v1.0.0`（Windows 10/11 绿色单文件，ZIP 仅 `267 KB`）
- **核心亮点**：
  - 电脑端打开：一键全球 CDN 直链秒下（Netlify 免费 100GB/月流量可承受 35 万+ 次下载）
  - 手机端打开（抖音/微信内置浏览器）：自动弹出顶部提示，一键复制网址发到微信「文件传输助手」到电脑秒下
  - 详情页自带 **4 段实机 3D 演示切换 + 3 条真实幼猫叫/呼噜声在线试听 + Windows SmartScreen 图文放行教程 + SHA-256 校验码**

---

## 一、3 分钟上线到 GitHub + Netlify

### 第 1 步：推送到 GitHub（公开或私有仓库均可！）
> 💡 **提示**：Netlify 完全支持绑定 **GitHub Private（私有仓库）**。如果你想开源涨 Star 选 Public；不想公开仓库内容选 Private，网页和下载链接照样可以公开访问。

1. 在 GitHub 新建一个仓库，例如命名为 `syra-toolbox`。
2. 在本目录（`d:\good_tool\syra-toolbox`）打开终端执行：
   ```powershell
   git init
   git add .
   git commit -m "feat: launch Syra Toolbox with #01 CatCursor v1.0"
   git branch -M main
   git remote add origin https://github.com/qqarashi1220/syra-toolbox.git
   git push -u origin main
   ```

### 第 2 步：导入 Netlify 一键部署
1. 登录 [app.netlify.com](https://app.netlify.com/) → 点击 **Add new site** → **Import an existing project** → 选择 **GitHub**。
2. 选中刚建好的 `syra-toolbox` 仓库。
3. 由于根目录已经写好 `netlify.toml`，Netlify 会自动识别：
   - **Publish directory**：`site`
   - **Build command**：留空即可（纯静态零构建，10 秒上线！）
4. 点击 **Deploy site**！
5. 建议在 Netlify → **Site configuration → Change site name** 把默认随机域名改成好记的短名字，例如 `syra-toolbox.netlify.app`（以后也可以绑定你自己的域名）。

> 顺手支持短链跳转：`你的网址/cat` 会自动跳转到 3D 胖猫详情页！

---

## 二、以后上新第 2 款、第 3 款工具怎么加？（只要 1 分钟）

1. 把新工具的 `.zip` 放进 `site/downloads/` 目录。
2. 打开 `site/assets/js/tools-data.js`，照着文件里的注释模板，在 `window.SYRA_TOOLS` 数组里追加一个对象。
3. （可选）如果需要展示详情页，复制一份 `site/catcursor.html` 改成新工具名即可。
4. 执行 `git add . && git commit -m "add tool #02" && git push` —— Netlify 会在 10 秒内自动更新全站！

---

## 三、抖音引流防限流小贴士
- 不要直接在抖音评论区贴 `.netlify.app` 裸网址（容易被折叠）。
- 把上线后的短网址置顶在 **抖音粉丝群公告**，或在 **抖音创作者后台 → 私信自动回复** 设置关键词 `小猫` / `工具箱` 自动发送网址。
- 如果你想把 GitHub 仓库按钮显示在网页顶栏/页脚，只需把仓库地址填入 `site/assets/js/tools-data.js` 的 `githubRepoUrl` 即可自动生效。
