/* ============================================================
   赛拉 SYRA 宝藏工具箱 · 工具数据配置中心
   以后每上新一款工具，只需在下方 TOOLS 数组里复制一段对象即可！
   ============================================================ */

window.SYRA_CONFIG = {
  brandName: "赛拉 SYRA",
  siteTitle: "赛拉 SYRA 宝藏工具箱",
  tagline: "精选自制好玩、轻量、免费的桌面效率工具与开源狠货",
  douyinName: "赛拉 SYRA",
  douyinTip: "抖音搜【赛拉 SYRA】看每期工具实操演示 & 评论区许愿下期狠货",
  githubRepoUrl: "https://github.com/qqarashi1220/syra-toolbox", // GitHub 公开仓库地址
  updateBadge: "持续上新 · 全部绿色免费"
};

window.SYRA_CATEGORIES = [
  { id: "all", label: "全部工具" },
  { id: "desktop", label: "桌面美化" },
  { id: "efficiency", label: "效率神器" },
  { id: "ai", label: "AI 玩法" },
  { id: "opensource", label: "开源精选" }
];

window.SYRA_TOOLS = [
  {
    id: "catcursor",
    number: "#01",
    featured: true,
    status: "live",
    name: "3D 胖猫桌面鼠标 · CatCursor",
    shortName: "3D 胖猫桌面鼠标",
    subtitle: "把系统丑箭头变成一只实时 3D 胖乎乎小猫！会慢走、狂奔、三键拍球、滚轮翻滚、呼噜打盹，还自带 6 款毛色含全黄绿眼金渐层。",
    category: "desktop",
    categoryLabel: "桌面美化",
    platform: "Windows 10 / 11",
    version: "v1.0.0",
    updatedAt: "2026-12-26",
    zipSize: "267 KB",
    exeSize: "374 KB",
    zipSha256: "C2821AA24B16E5CBCF9B1EE0EFFDF651A9F3462E79840C4C7DFCCDBDE7AD57BE",
    exeSha256: "28A281FA00BD488AEDD1BA355D29BA956F14812B61EDADAB1CAC44A565D2E41C",
    detailUrl: "catcursor.html",
    downloadUrl: "downloads/CatCursor_Windows_v1.0.zip",
    backupDownloadUrl: "", // 可选：如果以后挂了网盘或 GitHub Release 备用链接，填在这里即可自动显示备用按钮
    coverImage: "assets/images/catcursor_cover.jpg",
    previewVideo: "assets/videos/clip1_hook.mp4",
    stickers: [
      { src: "assets/images/hero_black.png", label: "经典黑猫" },
      { src: "assets/images/hero_golden.png", label: "绿眼金渐层" },
      { src: "assets/images/hero_sweetie.png", label: "粉腮甜心猫" },
      { src: "assets/images/hero_bones.png", label: "3D 彩色骨骼" }
    ],
    tags: ["374KB 单文件", "6款毛色+特大号", "真实软萌猫叫", "自动藏箭头秒恢复"],
    highlights: [
      "实时 3D SDF 引擎，360° 立体转身丝滑不穿帮",
      "运行自动隐藏系统白箭头，暂停或关闭 1ms 还原",
      "内置 8 条 CC0 真实幼猫叫/呼噜声，零联网免安装"
    ]
  }

  /* ===== 以后上新第 2 款工具时，复制下面模板取消注释即可 =====
  ,{
    id: "tool-02",
    number: "#02",
    featured: false,
    status: "live",
    name: "你的第 2 款工具名称",
    shortName: "工具简称",
    subtitle: "一句话讲清这个工具能帮你解决什么痛点，为什么好用。",
    category: "efficiency",
    categoryLabel: "效率神器",
    platform: "Windows / Web",
    version: "v1.0.0",
    updatedAt: "2026-12-30",
    zipSize: "1.2 MB",
    exeSize: "2.4 MB",
    detailUrl: "tool02.html",
    downloadUrl: "downloads/Tool02_v1.0.zip",
    backupDownloadUrl: "",
    coverImage: "assets/images/syra_avatar.jpg",
    stickers: [],
    tags: ["绿色免安装", "免费开源"],
    highlights: [
      "核心亮点 1",
      "核心亮点 2"
    ]
  }
  */
];
