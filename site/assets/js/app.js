/* ============================================================
   赛拉 SYRA 宝藏工具箱 · 交互逻辑（首页 + 详情页共用）
   ============================================================ */

(() => {
  const isMobile = /Android|iPhone|iPad|iPod|Mobile|MicroMessenger|BytedanceWebview|aweme/i.test(navigator.userAgent)
    || window.innerWidth <= 768;

  if (isMobile) {
    document.body.classList.add("is-mobile");
  }

  // Toast helper
  let toastTimer = null;
  function showToast(msg) {
    let t = document.getElementById("toast");
    if (!t) {
      t = document.createElement("div");
      t.id = "toast";
      document.body.appendChild(t);
    }
    t.textContent = msg;
    t.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => t.classList.remove("show"), 2800);
  }

  // Robust clipboard copy (works in Douyin/WeChat built-in browsers too)
  async function copyText(text, successMsg) {
    try {
      if (navigator.clipboard && window.isSecureContext) {
        await navigator.clipboard.writeText(text);
        showToast(successMsg || "已复制链接！");
        return true;
      }
    } catch (_) {}
    const ta = document.createElement("textarea");
    ta.value = text;
    ta.style.position = "fixed";
    ta.style.opacity = "0";
    document.body.appendChild(ta);
    ta.focus();
    ta.select();
    let ok = false;
    try { ok = document.execCommand("copy"); } catch (_) {}
    document.body.removeChild(ta);
    showToast(ok ? (successMsg || "已复制链接！") : "请长按浏览器地址栏复制链接");
    return ok;
  }

  // Wire global copy-url buttons & GitHub link visibility
  document.addEventListener("DOMContentLoaded", () => {
    const cfg = window.SYRA_CONFIG || {};
    const ghLinks = document.querySelectorAll("[data-github-link]");
    ghLinks.forEach((a) => {
      if (cfg.githubRepoUrl) {
        a.href = cfg.githubRepoUrl;
        a.style.display = "";
      } else {
        a.style.display = "none";
      }
    });

    document.querySelectorAll("[data-copy-url]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const target = btn.getAttribute("data-copy-url") === "self"
          ? window.location.href
          : new URL(btn.getAttribute("data-copy-url"), window.location.href).href;
        copyText(target, "✅ 网址已复制！发到微信「文件传输助手」，电脑打开即可秒下");
      });
    });

    document.querySelectorAll("[data-copy-text]").forEach((btn) => {
      btn.addEventListener("click", () => {
        copyText(btn.getAttribute("data-copy-text"), "✅ 已复制到剪贴板");
      });
    });

    // Home page dynamic rendering
    const gridEl = document.getElementById("tools-grid");
    if (gridEl && Array.isArray(window.SYRA_TOOLS)) {
      initToolboxHome(gridEl);
    }

    // Detail page clip switcher & real kitten sound audition
    initDetailInteractions();
  });

  function initToolboxHome(gridEl) {
    const tabsEl = document.getElementById("cat-tabs");
    const searchEl = document.getElementById("tool-search");
    const countEl = document.getElementById("tool-count");
    let activeCat = "all";
    let keyword = "";

    if (countEl) {
      countEl.textContent = String(window.SYRA_TOOLS.length);
    }

    if (tabsEl && Array.isArray(window.SYRA_CATEGORIES)) {
      tabsEl.innerHTML = window.SYRA_CATEGORIES.map((c) => `
        <button class="cat-tab ${c.id === "all" ? "active" : ""}" data-cat="${c.id}">${c.label}</button>
      `).join("");

      tabsEl.addEventListener("click", (e) => {
        const btn = e.target.closest(".cat-tab");
        if (!btn) return;
        activeCat = btn.getAttribute("data-cat");
        tabsEl.querySelectorAll(".cat-tab").forEach((b) => b.classList.toggle("active", b === btn));
        renderGrid();
      });
    }

    if (searchEl) {
      searchEl.addEventListener("input", () => {
        keyword = searchEl.value.trim().toLowerCase();
        renderGrid();
      });
    }

    function renderGrid() {
      const items = window.SYRA_TOOLS.filter((t) => {
        const catOk = activeCat === "all" || t.category === activeCat;
        if (!catOk) return false;
        if (!keyword) return true;
        const hay = `${t.name} ${t.subtitle} ${t.categoryLabel} ${(t.tags || []).join(" ")}`.toLowerCase();
        return hay.includes(keyword);
      });

      const cardsHtml = items.map((t) => {
        const thumbs = (t.stickers && t.stickers.length)
          ? t.stickers.slice(0, 3).map((s) => `<img src="${s.src}" alt="${s.label}" loading="lazy">`).join("")
          : `<img src="${t.coverImage}" alt="${t.name}" loading="lazy">`;

        return `
          <article class="tool-card">
            <div class="tool-card-top">
              <span class="tool-num">${t.number} · ${t.categoryLabel}</span>
              <span class="tool-plat">${t.platform} · ${t.zipSize}</span>
            </div>
            <a href="${t.detailUrl}" class="tool-thumb" aria-label="查看 ${t.name} 详情">
              ${thumbs}
            </a>
            <h3><a href="${t.detailUrl}">${t.name}</a></h3>
            <p>${t.subtitle}</p>
            <div class="tool-tags">
              ${(t.tags || []).map((tag) => `<span class="tool-tag">${tag}</span>`).join("")}
            </div>
            <div class="tool-card-foot">
              <a class="btn btn-primary" href="${t.downloadUrl}" download>⬇ 立即下载</a>
              <a class="btn btn-cyan" href="${t.detailUrl}">详情教程 →</a>
            </div>
          </article>
        `;
      }).join("");

      const upcomingHtml = `
        <article class="tool-card upcoming">
          <div class="upcoming-ic">✨</div>
          <h3>#${String(window.SYRA_TOOLS.length + 1).padStart(2, "0")} 下期狠货筹备中…</h3>
          <p>收藏本页面不迷路！下一期你想看什么好玩的小工具、AI 效率神器或开源玩法，欢迎去抖音评论区告诉我～</p>
          <button class="btn btn-ghost" id="btn-copy-home">🔗 收藏 / 复制工具箱网址</button>
        </article>
      `;

      gridEl.innerHTML = (cardsHtml || `<div class="panel-box" style="grid-column:1/-1;text-align:center;color:var(--ink-soft);">暂时没有匹配「${keyword}」的工具，试试切换分类或清空搜索词～</div>`) + upcomingHtml;

      const copyHome = document.getElementById("btn-copy-home");
      if (copyHome) {
        copyHome.addEventListener("click", () => {
          copyText(window.location.href, "✅ 工具箱网址已复制，快收藏到浏览器书签吧！");
        });
      }
    }

    renderGrid();
  }

  function initDetailInteractions() {
    // Video clip tab switcher
    const videoEl = document.getElementById("demo-video");
    const barLabelEl = document.getElementById("demo-bar-label");
    const clipTabs = document.querySelectorAll(".clip-tab");
    if (videoEl && clipTabs.length) {
      clipTabs.forEach((tab) => {
        tab.addEventListener("click", () => {
          clipTabs.forEach((t) => t.classList.remove("active"));
          tab.classList.add("active");
          const src = tab.getAttribute("data-src");
          const lbl = tab.getAttribute("data-label");
          if (barLabelEl && lbl) barLabelEl.textContent = lbl;
          if (src && videoEl.getAttribute("src") !== src) {
            videoEl.setAttribute("src", src);
            videoEl.play().catch(() => {});
          }
        });
      });
    }

    // Real kitten sound preview buttons
    let activeAudio = null;
    let activeBtn = null;
    document.querySelectorAll(".sound-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        const src = btn.getAttribute("data-audio");
        if (!src) return;
        if (activeAudio) {
          activeAudio.pause();
          activeAudio.currentTime = 0;
        }
        if (activeBtn) activeBtn.classList.remove("playing");

        const audio = new Audio(src);
        audio.volume = 0.85;
        activeAudio = audio;
        activeBtn = btn;
        btn.classList.add("playing");
        audio.play().catch(() => showToast("点击允许声音播放即可试听 🐱"));
        audio.addEventListener("ended", () => btn.classList.remove("playing"));
      });
    });

    // Optional backup download button on detail page
    const catTool = (window.SYRA_TOOLS || []).find((t) => t.id === "catcursor");
    const backupBtn = document.getElementById("btn-backup-dl");
    if (backupBtn && catTool && catTool.backupDownloadUrl) {
      backupBtn.href = catTool.backupDownloadUrl;
      backupBtn.style.display = "inline-flex";
    }
  }
})();
