(() => {
  const PLATFORM_LABELS = {
    youtube: "YouTube",
    instagram: "Instagram",
    facebook: "Facebook",
    twitter: "X / Twitter",
    spotify: "Spotify",
    snapchat: "Snapchat",
    tiktok: "TikTok",
  };

  const state = {
    video: null,
    mode: "video",
    videoFormat: "mp4",
    videoQuality: "1080",
    audioFormat: "mp3",
    audioBitrate: "192",
    photoFormat: "original",
    photoQuality: 92,
    selectedPhotos: new Set(),
    selectedStories: new Set(),
    activePhotoIdx: 0,
    lightboxOpen: false,
    rawFilter: "all",
    rawFormatId: "",
    duration: 0,
    startSec: 0,
    endSec: 0,
    activeJobId: null,
    eventSource: null,
    ytPlayer: null,
    ytReady: false,
    usingHtml5Preview: false,
    previewQualities: [],
    activePreviewQualityLabel: "",
    activePreviewAudioUrl: null,
    cookieMode: "none",
    lastFetchedUrl: "",
    autoDownloadedJobs: new Set(),
    // PC v2.0 parity state
    queue: [],
    isQueueRunning: false,
    historyFiles: [],
    historySelectMode: false,
    selectedHistoryIds: new Set(),
    selectedChapterIdx: -1,
    tpTarget: "start",
    autoLoadEnabled: localStorage.getItem("clipfetch_auto_load") !== "0",
    desktopNotifEnabled: localStorage.getItem("clipfetch_desktop_notif") !== "0",
    baseTitle: document.title,
  };

  const $ = (id) => document.getElementById(id);

  function formatTime(sec) {
    if (sec === null || sec === undefined || Number.isNaN(sec)) return "0:00";
    const s = Math.max(0, Math.floor(sec));
    const h = Math.floor(s / 3600);
    const m = Math.floor((s % 3600) / 60);
    const r = s % 60;
    if (h > 0) return `${h}:${String(m).padStart(2, "0")}:${String(r).padStart(2, "0")}`;
    return `${m}:${String(r).padStart(2, "0")}`;
  }

  function parseTime(str) {
    const t = String(str || "").trim();
    if (!t) return null;
    if (!/^\d+(?::\d{1,2}){0,2}(?:\.\d{1,3})?$/.test(t)) return NaN;
    const parts = t.split(":").map(Number);
    if (parts.length === 1) return parts[0];
    if (parts.length === 2) return parts[1] >= 60 ? NaN : parts[0] * 60 + parts[1];
    return (parts[1] >= 60 || parts[2] >= 60) ? NaN : parts[0] * 3600 + parts[1] * 60 + parts[2];
  }

  function formatBytes(bytes) {
    if (!bytes && bytes !== 0) return "";
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    if (bytes < 1024 * 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
    return `${(bytes / (1024 * 1024 * 1024)).toFixed(2)} GB`;
  }

  function formatViews(n) {
    if (!n && n !== 0) return "";
    if (n >= 1e9) return `${(n / 1e9).toFixed(1)}B views`;
    if (n >= 1e6) return `${(n / 1e6).toFixed(1)}M views`;
    if (n >= 1e3) return `${(n / 1e3).toFixed(1)}K views`;
    return `${n} views`;
  }

  function formatUploadDate(d) {
    if (!d || d.length !== 8) return "";
    return `${d.slice(0, 4)}-${d.slice(4, 6)}-${d.slice(6, 8)}`;
  }

  let toastTimer;
  function showToast(msg) {
    const el = $("toast");
    el.textContent = msg;
    el.classList.remove("hidden");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add("hidden"), 2600);
  }

  function showError(msg) {
    const el = $("globalError");
    if (!msg) {
      el.classList.add("hidden");
      el.textContent = "";
      return;
    }
    el.textContent = msg;
    el.classList.remove("hidden");
  }

  function applyTheme(theme) {
    const isDark = theme !== "light";
    document.documentElement.setAttribute("data-theme", isDark ? "dark" : "light");
    localStorage.setItem("clipfetch_theme", isDark ? "dark" : "light");
    const tTitle = $("settingsThemeTitle");
    const tSub = $("settingsThemeSub");
    const bLight = $("setThemeLight");
    const bDark = $("setThemeDark");
    if (tTitle) tTitle.textContent = isDark ? "Dark theme" : "Light theme";
    if (tSub) tSub.textContent = isDark ? "Sleek obsidian dark mode is active." : "Clean classic light mode is active.";
    if (bLight) bLight.classList.toggle("active", !isDark);
    if (bDark) bDark.classList.toggle("active", isDark);
  }

  function initTheme() {
    const saved = localStorage.getItem("clipfetch_theme") || "dark";
    applyTheme(saved);
    const savedH264 = localStorage.getItem("clipfetch_default_h264") === "1";
    const h264Toggle = $("compatibleMp4Toggle");
    if (h264Toggle) h264Toggle.checked = savedH264;
  }

  function maybeNotifyDone(title, body) {
    if (!state.desktopNotifEnabled || !("Notification" in window)) return;
    try {
      if (Notification.permission === "granted") {
        new Notification(title, { body, icon: "/static/icon-192.png" });
      }
    } catch {}
  }

  function shouldAutoReencodeTrim() {
    if (!state.video || state.mode !== "video" || state.videoFormat !== "mp4" || !isTrimmed()) return false;
    const clipDur = Math.max(0, (state.endSec || state.duration) - (state.startSec || 0));
    if (clipDur <= 0 || clipDur > 45) return false;
    const qNum = state.videoQuality === "best" ? 1080 : (Number(state.videoQuality) || 1080);
    if (qNum > 1080) return false;
    const v = pickBestVideoStream(state.video.formats || [], state.videoQuality, state.videoFormat);
    const vc = (v && v.vcodec ? v.vcodec : "").toLowerCase();
    return !vc || vc.startsWith("avc") || vc.includes("h264");
  }

  function renderQueueUI() {
    const list = $("queueList");
    const hdr = $("queueHeaderLabel");
    const clearBtn = $("clearQueueDoneBtn");
    if (!list || !hdr) return;
    const active = state.queue.filter((q) => q.status === "downloading").length;
    const pending = state.queue.filter((q) => q.status === "queued").length;
    const doneCount = state.queue.filter((q) => ["done", "error", "cancelled"].includes(q.status)).length;
    if (active && pending) hdr.textContent = `Downloads (${pending} queued)`;
    else if (active) hdr.textContent = "Downloading…";
    else if (pending) hdr.textContent = `Downloads (${pending} queued)`;
    else if (doneCount) hdr.textContent = `Downloads (${doneCount} done)`;
    else hdr.textContent = "Downloads";
    if (clearBtn) clearBtn.classList.toggle("hidden", doneCount === 0);
    if (state.queue.length === 0) {
      list.classList.add("hidden");
      list.innerHTML = "";
      return;
    }
    list.classList.remove("hidden");
    list.innerHTML = "";
    state.queue.forEach((item, idx) => {
      const div = document.createElement("div");
      div.className = "queue-item";
      const lbl = item.status === "done" ? "SAVED" : item.status.toUpperCase();
      div.innerHTML = `
        <div style="min-width:0;flex:1">
          <div class="queue-item-title">${idx + 1}. ${item.title}</div>
          <div class="queue-item-sub mono">${item.summary}${item.detail ? ` · ${item.detail}` : ""}</div>
        </div>
        <span class="queue-badge ${item.status}">${lbl}</span>
      `;
      list.appendChild(div);
    });
  }

  async function checkHealth() {
    try {
      const res = await fetch("/api/health");
      const h = await res.json();
      const setPill = (id, ok, text, title) => {
        const el = $(id);
        el.classList.toggle("ok", ok);
        el.classList.toggle("bad", !ok);
        el.innerHTML = `<span class="dot"></span>${text}`;
        if (title) el.title = title;
      };
      setPill("pillYtdlp", true, "yt-dlp", `yt-dlp ${h.yt_dlp_version}${h.gallery_dl ? " + gallery-dl" : ""}`);
      setPill("pillFfmpeg", h.ffmpeg, "FFmpeg", h.ffmpeg_version || "FFmpeg not found — click to install");
      setPill("pillJs", Boolean(h.js_runtime), h.js_runtime || "No JS", h.js_runtime_version || "Deno not found — click to install");
      updateCookieButton(h.cookie_mode || "none");
      updateVpnTopIndicator(h.active_proxy || "");
      state.lastHealth = h;
      const missingFfmpeg = !h.ffmpeg || !h.ffprobe;
      const missingDeno = !h.js_runtime;
      if (h.is_windows && (missingFfmpeg || missingDeno) && !state.toolsPromptShown) {
        state.toolsPromptShown = true;
        openMissingToolsModal(h);
      }
    } catch {}
  }

  function updateVpnTopIndicator(activeProxy) {
    const btn = $("vpnBtn");
    const lbl = $("vpnBtnLabel");
    if (!btn || !lbl) return;
    if (activeProxy) {
      btn.classList.add("active");
      lbl.textContent = "PROXY";
    } else {
      btn.classList.remove("active");
      lbl.textContent = "VPN";
    }
  }

  function updateCookieButton(mode) {
    state.cookieMode = mode;
    const btn = $("cookiesBtn");
    const lbl = $("cookiesBtnLabel");
    if (mode && mode !== "none") {
      btn.classList.add("active-cookie");
      lbl.textContent = mode === "file" ? "Cookies: File" : `Cookies: ${mode}`;
    } else {
      btn.classList.remove("active-cookie");
      lbl.textContent = "Cookies";
    }
    document.querySelectorAll("#cookieModeChips .chip").forEach((c) => {
      c.classList.toggle("active", c.dataset.cmode === mode);
    });
    $("cookieFileSection").classList.toggle("hidden", mode !== "file");
  }

  function extractSupportedUrl(text) {
    const match = String(text || "").match(
      /(?:https?:\/\/)?(?:www\.|m\.|music\.|mobile\.|web\.|open\.)?(?:youtube\.com|youtu\.be|instagram\.com|facebook\.com|fb\.watch|twitter\.com|x\.com|fxtwitter\.com|vxtwitter\.com|spotify\.com|spotify\.link)\/\S+/i
    );
    if (!match) return null;
    return match[0].replace(/[),.;!?]+$/, "");
  }

  function isSupportedUrl(val) {
    return Boolean(extractSupportedUrl(val));
  }

  async function fetchMediaInfo(urlOverride) {
    const raw = (urlOverride ?? $("urlInput").value).trim();
    const extracted = extractSupportedUrl(raw) || raw;
    if (!extracted) {
      showError("Paste a YouTube, Instagram, Facebook, or X link first.");
      return;
    }
    if (extracted !== raw) $("urlInput").value = extracted;
    state.lastFetchedUrl = extracted;
    showError("");
    $("fetchBtn").disabled = true;
    $("fetchSpinner").classList.remove("hidden");
    $("fetchBtn").querySelector(".btn-text").textContent = "Loading…";

    try {
      const res = await fetch("/api/info", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ url: extracted }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.detail || "Could not load media.");
      renderMedia(data);
    } catch (err) {
      // Clear previous media & preview so stale files can never download after an error!
      state.video = null;
      state.selectedPhotos.clear();
      state.selectedStories.clear();
      state.rawFormatId = "";
      $("workspace").classList.add("hidden");
      const vEl = $("html5PreviewVideo");
      if (vEl) { vEl.pause(); vEl.removeAttribute("src"); }
      if (state.ytPlayer && typeof state.ytPlayer.destroy === "function") {
        try { state.ytPlayer.destroy(); } catch {}
        state.ytPlayer = null;
      }
      showError(err.message || "Failed to fetch media info.");
    } finally {
      $("fetchBtn").disabled = false;
      $("fetchSpinner").classList.add("hidden");
      $("fetchBtn").querySelector(".btn-text").textContent = "Load Media";
    }
  }

  function setActiveMode(mode) {
    const hasPhotos = getPhotoItems().length > 0;
    const hasVideos = Boolean(state.video && state.video.has_videos);
    const isAudioOnly = Boolean(state.video && state.video.is_audio_only);

    // Spotify track: show Audio Only cleanly + hide Video/Photos/Raw tabs
    $("photoTabBtn").classList.toggle("hidden", !hasPhotos || isAudioOnly);
    $("videoTabBtn").classList.toggle("hidden", isAudioOnly || (!hasVideos && hasPhotos));
    $("audioTabBtn").classList.toggle("hidden", !hasVideos && hasPhotos && !isAudioOnly);
    $("rawTabBtn").classList.toggle("hidden", isAudioOnly || (!hasVideos && hasPhotos));

    const tabCount = isAudioOnly ? 1 : ((!hasVideos && hasPhotos) ? 1 : (hasPhotos ? 4 : 3));
    const tabsEl = $("modeTabs");
    tabsEl.classList.toggle("four", tabCount === 4);
    tabsEl.classList.toggle("hidden", tabCount === 1);

    if (isAudioOnly) mode = "audio";
    if (mode === "photo" && !hasPhotos) mode = "video";
    if (mode !== "photo" && !hasVideos && hasPhotos && !isAudioOnly) mode = "photo";

    state.mode = mode;
    document.querySelectorAll("#modeTabs .tab").forEach((t) => {
      const active = t.dataset.mode === mode;
      t.classList.toggle("active", active);
      t.setAttribute("aria-selected", String(active));
    });
    $("panelVideo").classList.toggle("hidden", mode !== "video");
    $("panelAudio").classList.toggle("hidden", mode !== "audio");
    $("panelPhoto").classList.toggle("hidden", mode !== "photo");
    $("panelRaw").classList.toggle("hidden", mode !== "raw");

    $("trimCard").classList.toggle("hidden", mode === "photo" || (!hasVideos && !isAudioOnly));
    updateSummary();
  }

  function renderMedia(data) {
    state.video = data;
    state.duration = data.duration || 0;
    state.startSec = 0;
    state.endSec = state.duration;
    state.rawFormatId = "";
    state.selectedPhotos = new Set();
    state.selectedStories = new Set();
    renderStorySelector(data.story_items || []);

    // Reset players
    if (state.ytPlayer && typeof state.ytPlayer.destroy === "function") {
      try { state.ytPlayer.destroy(); } catch {}
    }
    state.ytPlayer = null;
    state.ytReady = false;
    state.usingHtml5Preview = false;
    $("ytPlayerMount").classList.add("hidden");
    $("ytPlayerMount").innerHTML = "";
    const h5 = $("html5Preview");
    h5.pause();
    h5.removeAttribute("src");
    h5.load();
    h5.classList.add("hidden");
    $("playerCapture").classList.add("hidden");

    // Reset Spotify mini-player
    const spAudio = $("spAudio");
    spAudio.pause();
    spAudio.removeAttribute("src");
    spAudio.load();
    $("spPlayBtn").querySelector(".sp-icon-play").classList.remove("hidden");
    $("spPlayBtn").querySelector(".sp-icon-pause").classList.add("hidden");
    $("spSeek").value = "0";
    $("spCurrentTime").textContent = "0:00";
    $("spDurationTime").textContent = "0:30";
    $("spEmbedFallback").innerHTML = "";
    $("spEmbedFallback").classList.add("hidden");

    const isSpotify = data.platform === "spotify";
    $("spotifyPlayer").classList.toggle("hidden", !isSpotify);
    $("mediaFrame").classList.toggle("hidden", isSpotify);
    document.querySelector(".meta-body").classList.toggle("hidden", isSpotify);

    if (isSpotify) {
      const sp = data.spotify_meta || {};
      const cover = sp.cover_url || data.thumbnail || "";
      $("spCover").src = cover;
      $("spBg").style.backgroundImage = cover ? `url("${cover}")` : "none";
      $("spTitle").textContent = sp.title || data.title;
      $("spArtist").textContent = sp.artist || data.channel || "Spotify";
      const metaParts = [];
      if (data.upload_date && data.upload_date.length === 8) metaParts.push(data.upload_date.slice(0, 4));
      if (state.duration > 0) metaParts.push(`Full length ${formatTime(state.duration)}`);
      $("spMeta").textContent = metaParts.join(" · ");
      const matchedEl = $("spMatchedSource");
      if (matchedEl) {
        if (sp.matched_title) {
          matchedEl.textContent = `Source match: ${sp.matched_title}${sp.matched_channel ? ` (${sp.matched_channel})` : ""}`;
          matchedEl.classList.remove("hidden");
        } else {
          matchedEl.classList.add("hidden");
        }
      }

      if (sp.audio_preview_url) {
        $("spAudioControls").classList.remove("hidden");
        $("spPreviewTag").classList.remove("hidden");
        $("spEmbedFallback").classList.add("hidden");
        spAudio.src = sp.audio_preview_url;
      } else if (sp.embed_url) {
        $("spAudioControls").classList.add("hidden");
        $("spPreviewTag").classList.add("hidden");
        $("spEmbedFallback").classList.remove("hidden");
        $("spEmbedFallback").innerHTML = `<iframe src="${sp.embed_url}" allow="autoplay; clipboard-write; encrypted-media; fullscreen; picture-in-picture" loading="lazy"></iframe>`;
      }
    }

    const isPhotoOnly = data.media_type === "photo" || (data.has_photos && !data.has_videos);
    $("mediaFrame").classList.toggle("photo-mode", isPhotoOnly);
    state.activePhotoIdx = 0;

    const thumb = $("videoThumb");
    thumb.src = data.thumbnail || "";
    thumb.classList.remove("hidden");
    thumb.classList.toggle("contain", isPhotoOnly || data.platform === "spotify");
    updatePhotoPreviewControls();

    // Reset preview player & quality menu cleanly
    const pAudio = $("html5PreviewAudio");
    if (pAudio) { pAudio.pause(); pAudio.removeAttribute("src"); }
    $("previewQualityWrap").classList.add("hidden");
    $("previewQualityMenu").classList.add("hidden");
    state.previewQualities = Array.isArray(data.preview_qualities) ? data.preview_qualities : [];
    state.activePreviewQualityLabel = "";
    state.activePreviewAudioUrl = null;
    if (!state.previewQualities.length && data.preview_video_url) {
      state.previewQualities = [{ label: "Auto", url: data.preview_video_url, audio_url: null, muxed: true }];
    }

    // Platform badge
    const pBadge = $("platformBadge");
    const plat = data.platform || "youtube";
    pBadge.className = `platform-badge ${plat}`;
    pBadge.textContent = PLATFORM_LABELS[plat] || plat;
    pBadge.classList.remove("hidden");

    // Preview button availability
    const canPreview =
      (plat === "youtube" && data.id && data.has_videos) ||
      Boolean(data.preview_video_url);
    $("loadPreviewBtn").classList.toggle("hidden", !canPreview);

    // Duration badge
    const durBadge = $("videoDurationBadge");
    if (data.media_type === "photo") {
      durBadge.textContent = "PHOTO";
      durBadge.classList.remove("hidden");
    } else if (data.is_live) {
      durBadge.textContent = "LIVE";
      durBadge.classList.remove("hidden");
    } else if (state.duration > 0) {
      durBadge.textContent = formatTime(state.duration);
      durBadge.classList.remove("hidden");
    } else {
      durBadge.classList.add("hidden");
    }

    $("videoTitle").textContent = data.title;
    $("videoChannel").textContent = data.channel;
    const views = formatViews(data.view_count);
    const dateStr = formatUploadDate(data.upload_date);
    $("videoViews").textContent = views;
    $("viewsSep").classList.toggle("hidden", !views);
    $("videoDate").textContent = dateStr;
    $("dateSep").classList.toggle("hidden", !dateStr);

    // Setup trim slider
    const maxVal = state.duration > 0 ? state.duration : 100;
    $("rangeStart").max = String(maxVal);
    $("rangeEnd").max = String(maxVal);
    $("rangeStart").value = "0";
    $("rangeEnd").value = String(maxVal);
    $("startTimeInput").value = "0:00";
    $("endTimeInput").value = state.duration > 0 ? formatTime(state.duration) : "";
    $("rangeWrap").classList.toggle("hidden", state.duration <= 0);

    // Chapters (PC-style pills with active highlight + seek preview!)
    const chWrap = $("chaptersWrap");
    const chList = $("chaptersList");
    chList.innerHTML = "";
    state.selectedChapterIdx = -1;
    if (data.chapters && data.chapters.length > 0) {
      chWrap.classList.remove("hidden");
      data.chapters.forEach((ch, idx) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "chapter-chip";
        btn.innerHTML = `<span class="ch-time">${formatTime(ch.start_time)}</span><span>${ch.title}</span>`;
        btn.addEventListener("click", () => {
          state.selectedChapterIdx = idx;
          chList.querySelectorAll(".chapter-chip").forEach((c, ci) => c.classList.toggle("active", ci === idx));
          state.startSec = ch.start_time;
          state.endSec = ch.end_time;
          syncTrimUI();
          if (state.usingHtml5Preview) $("html5Preview").currentTime = ch.start_time;
          else if (state.ytReady && state.ytPlayer) state.ytPlayer.seekTo(ch.start_time, true);
          showToast(`Selected chapter: ${ch.title}`);
        });
        chList.appendChild(btn);
      });
    } else {
      chWrap.classList.add("hidden");
    }

    renderQualityChips(data.available_qualities || []);
    $("rawCustomId").value = "";
    renderRawTable();
    renderPhotoGrid();

    // Smart default tab
    const photoItems = getPhotoItems();
    if (data.is_audio_only) {
      setActiveMode("audio");
    } else if (photoItems.length > 0 && !data.has_videos) {
      setActiveMode("photo");
    } else if (data.has_videos) {
      setActiveMode(state.mode === "photo" ? "video" : state.mode);
    } else {
      setActiveMode("photo");
    }

    syncTrimUI();
    $("workspace").classList.remove("hidden");
    $("workspace").scrollIntoView({ behavior: "smooth", block: "nearest" });
  }

  function getPhotoItems() {
    if (!state.video || !Array.isArray(state.video.items)) return [];
    return state.video.items.filter((it) => it.type === "photo" && it.url);
  }

  function showPhotoAt(index) {
    const photos = getPhotoItems();
    if (!photos.length) return;
    const len = photos.length;
    state.activePhotoIdx = ((index % len) + len) % len;
    const current = photos[state.activePhotoIdx];
    const src = current.thumbnail || current.url;

    if ($("mediaFrame").classList.contains("photo-mode")) {
      $("videoThumb").src = src;
    }

    // Highlight currently viewed tile in the grid
    document.querySelectorAll("#photoGrid .photo-tile").forEach((t, i) => {
      t.classList.toggle("viewing", i === state.activePhotoIdx);
    });

    updatePhotoPreviewControls();
    if (state.lightboxOpen) updateLightboxView();
  }

  function updatePhotoPreviewControls() {
    const photos = getPhotoItems();
    const isPhotoMode = $("mediaFrame").classList.contains("photo-mode") && photos.length > 0;
    const isMulti = isPhotoMode && photos.length > 1;

    $("photoFsBtn").classList.toggle("hidden", !isPhotoMode);
    $("photoPrevBtn").classList.toggle("hidden", !isMulti);
    $("photoNextBtn").classList.toggle("hidden", !isMulti);
    $("photoCounter").classList.toggle("hidden", !isMulti);
    $("photoDots").classList.toggle("hidden", !isMulti);

    if (isPhotoMode && photos.length > 0) {
      $("videoDurationBadge").classList.toggle("hidden", isMulti);
      $("photoCounter").textContent = `${state.activePhotoIdx + 1} / ${photos.length}`;
      const dots = $("photoDots");
      dots.innerHTML = "";
      if (isMulti) {
        photos.forEach((_, idx) => {
          const d = document.createElement("button");
          d.type = "button";
          d.className = "photo-dot" + (idx === state.activePhotoIdx ? " active" : "");
          d.setAttribute("aria-label", `Go to photo ${idx + 1}`);
          d.addEventListener("click", (e) => { e.stopPropagation(); showPhotoAt(idx); });
          dots.appendChild(d);
        });
      }
    }
  }

  function updateLightboxView() {
    const photos = getPhotoItems();
    if (!photos.length) return;
    const p = photos[state.activePhotoIdx] || photos[0];
    const lbImg = $("lbImage");
    // Use thumbnail proxy first (fast, reliable CDN headers) with fallback to full URL
    lbImg.src = p.thumbnail || p.url;
    lbImg.onerror = () => { if (lbImg.src !== p.url) lbImg.src = p.url; };

    $("lbCounter").textContent = `${state.activePhotoIdx + 1} / ${photos.length}`;
    const details = [];
    if (p.width && p.height) details.push(`${p.width}×${p.height}`);
    if (p.filesize) details.push(formatBytes(p.filesize));
    $("lbDetails").textContent = details.join(" · ");

    const sel = state.selectedPhotos.has(state.activePhotoIdx);
    const selBtn = $("lbToggleSelectBtn");
    selBtn.textContent = sel ? "Selected ✓" : "Select";
    selBtn.className = sel ? "btn btn-primary btn-sm" : "btn btn-secondary btn-sm";

    const isMulti = photos.length > 1;
    $("lbPrevBtn").classList.toggle("hidden", !isMulti);
    $("lbNextBtn").classList.toggle("hidden", !isMulti);
    const lbDots = $("lbDots");
    lbDots.classList.toggle("hidden", !isMulti);
    lbDots.innerHTML = "";
    if (isMulti) {
      photos.forEach((_, idx) => {
        const d = document.createElement("button");
        d.type = "button";
        d.className = "photo-dot" + (idx === state.activePhotoIdx ? " active" : "");
        d.addEventListener("click", () => showPhotoAt(idx));
        lbDots.appendChild(d);
      });
    }
  }

  function openPhotoLightbox() {
    if (!getPhotoItems().length) return;
    state.lightboxOpen = true;
    $("photoLightbox").classList.remove("hidden");
    document.body.style.overflow = "hidden";
    updateLightboxView();
  }

  function closePhotoLightbox() {
    state.lightboxOpen = false;
    $("photoLightbox").classList.add("hidden");
    document.body.style.overflow = "";
  }

  function bindSwipe(el, onPrev, onNext) {
    let startX = 0;
    let startY = 0;
    el.addEventListener("touchstart", (e) => {
      if (e.touches.length !== 1) return;
      startX = e.touches[0].clientX;
      startY = e.touches[0].clientY;
    }, { passive: true });
    el.addEventListener("touchend", (e) => {
      if (!startX || e.changedTouches.length !== 1) return;
      const dx = e.changedTouches[0].clientX - startX;
      const dy = e.changedTouches[0].clientY - startY;
      startX = 0;
      if (Math.abs(dx) > 42 && Math.abs(dx) > Math.abs(dy) * 1.2) {
        if (dx < 0) onNext();
        else onPrev();
      }
    }, { passive: true });
  }

  function renderPhotoGrid() {
    const photos = getPhotoItems();
    const grid = $("photoGrid");
    grid.innerHTML = "";
    $("noPhotosState").classList.toggle("hidden", photos.length > 0);
    $("zipPhotosRow").classList.toggle("hidden", photos.length < 2);

    // Default: select all photos when loaded
    state.selectedPhotos = new Set(photos.map((_, idx) => idx));
    state.activePhotoIdx = 0;
    $("selectedPhotoCount").textContent = String(state.selectedPhotos.size);

    photos.forEach((p, idx) => {
      const tile = document.createElement("div");
      tile.className = "photo-tile" + (state.selectedPhotos.has(idx) ? " selected" : "") + (idx === 0 ? " viewing" : "");
      const dim = p.width && p.height ? `${p.width}×${p.height}` : (p.ext || "img").toUpperCase();
      tile.innerHTML = `
        <img src="${p.thumbnail || p.url}" alt="Photo ${idx + 1}" loading="lazy" />
        <span class="photo-check">${state.selectedPhotos.has(idx) ? "✓" : ""}</span>
        <span class="photo-dim">${dim}</span>
      `;
      tile.addEventListener("click", () => {
        if (state.selectedPhotos.has(idx)) {
          state.selectedPhotos.delete(idx);
          tile.classList.remove("selected");
          tile.querySelector(".photo-check").textContent = "";
        } else {
          state.selectedPhotos.add(idx);
          tile.classList.add("selected");
          tile.querySelector(".photo-check").textContent = "✓";
        }
        showPhotoAt(idx);
        $("selectedPhotoCount").textContent = String(state.selectedPhotos.size);
        updateSummary();
      });
      grid.appendChild(tile);
    });
    updatePhotoPreviewControls();
  }

  function renderQualityChips(qualities) {
    const container = $("videoQualityChips");
    container.innerHTML = "";
    const options = [{ val: "best", label: "Best" }];
    [2160, 1440, 1080, 720, 480, 360, 240, 144].forEach((q) => {
      if (qualities.includes(q)) {
        options.push({ val: String(q), label: q === 2160 ? "4K (2160p)" : `${q}p` });
      }
    });

    if (!options.some((o) => o.val === state.videoQuality)) {
      const preferred = ["1080", "720", "best"].find((p) => options.some((o) => o.val === p));
      state.videoQuality = preferred || "best";
    }

    options.forEach((opt) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "chip" + (state.videoQuality === opt.val ? " active" : "");
      btn.dataset.quality = opt.val;
      btn.textContent = opt.label;
      btn.addEventListener("click", () => {
        state.videoQuality = opt.val;
        container.querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c === btn));
        updateSummary();
      });
      container.appendChild(btn);
    });
  }

  function renderRawTable() {
    const tbody = $("rawTableBody");
    tbody.innerHTML = "";
    const formats = (state.video && state.video.formats) || [];
    const filtered = formats.filter((f) => state.rawFilter === "all" || f.kind === state.rawFilter);

    filtered.forEach((f) => {
      const tr = document.createElement("tr");
      if (state.rawFormatId === f.format_id) tr.classList.add("selected");
      const codecs = [f.vcodec, f.acodec].filter(Boolean).join(" / ") || "—";
      const qual = f.kind === "audio" ? "audio" : `${f.resolution}${f.fps ? ` @${f.fps}` : ""}`;
      tr.innerHTML = `
        <td class="mono"><strong>${f.format_id}</strong></td>
        <td><span class="kind-tag ${f.kind === "photo" ? "photo" : ""}">${f.kind}</span></td>
        <td class="mono">${f.ext}</td>
        <td class="mono">${qual}${f.note ? ` <small style="opacity:.65">(${f.note})</small>` : ""}</td>
        <td class="mono">${codecs}</td>
        <td class="mono">${f.tbr ? `${f.tbr}k` : "—"}</td>
        <td class="mono">${f.filesize ? formatBytes(f.filesize) : "—"}</td>
      `;
      tr.addEventListener("click", () => {
        state.rawFormatId = f.format_id;
        $("rawCustomId").value = f.format_id;
        tbody.querySelectorAll("tr").forEach((r) => r.classList.remove("selected"));
        tr.classList.add("selected");
        updateSummary();
      });
      tbody.appendChild(tr);
    });
  }

  function isTrimmed() {
    if (state.mode === "photo") return false;
    if (state.duration <= 0) {
      const s = parseTime($("startTimeInput").value);
      const e = parseTime($("endTimeInput").value);
      return (s !== null && s > 0) || (e !== null && e > 0);
    }
    return state.startSec > 0.4 || state.endSec < state.duration - 0.4;
  }

  function syncTrimUI() {
    if (state.duration > 0) {
      state.startSec = Math.max(0, Math.min(state.startSec, state.duration - 0.5));
      state.endSec = Math.max(state.startSec + 0.5, Math.min(state.endSec, state.duration));
      $("rangeStart").value = String(state.startSec);
      $("rangeEnd").value = String(state.endSec);
      const leftPct = (state.startSec / state.duration) * 100;
      const rightPct = 100 - (state.endSec / state.duration) * 100;
      $("rangeFill").style.left = `${leftPct}%`;
      $("rangeFill").style.right = `${rightPct}%`;
      $("startTimeInput").value = formatTime(state.startSec);
      $("endTimeInput").value = formatTime(state.endSec);
      const len = state.endSec - state.startSec;
      const fullLabel = state.video && state.video.platform === "spotify" ? "Full song" : "Full video";
      $("clipLengthBadge").textContent = isTrimmed()
        ? `Clip: ${formatTime(len)}`
        : `${fullLabel} (${formatTime(state.duration)})`;
    } else {
      const fullLabel = state.video && state.video.platform === "spotify" ? "Full song" : "Full video";
      $("clipLengthBadge").textContent = isTrimmed() ? "Custom range" : fullLabel;
    }
    updateSummary();
  }

  function estimateStreamBytes(f, dur) {
    if (!f) return null;
    if (f.filesize && f.filesize > 0) return { bytes: f.filesize, exact: Boolean(f.exact_size) };
    if (f.tbr && dur > 0) return { bytes: (f.tbr * 1000 * dur) / 8, exact: false };
    return null;
  }

  function pickBestAudioStream(formats, preferExt) {
    const audioOnly = formats.filter((f) => f.kind === "audio");
    if (!audioOnly.length) return null;
    let pool = audioOnly;
    if (preferExt === "m4a") {
      const m4a = audioOnly.filter((f) => f.ext === "m4a" || (f.acodec || "").startsWith("mp4a"));
      if (m4a.length) pool = m4a;
    } else if (preferExt === "webm" || preferExt === "opus") {
      const opus = audioOnly.filter((f) => f.acodec === "opus" || f.ext === "webm");
      if (opus.length) pool = opus;
    }
    return [...pool].sort((a, b) => (b.tbr || 0) - (a.tbr || 0))[0];
  }

  function pickBestVideoStream(formats, quality, preferFmt) {
    const videoOnly = formats.filter((f) => f.kind === "video");
    const maxH = quality === "best" ? Infinity : Number(quality);
    const compatMp4 = preferFmt === "mp4" && $("compatibleMp4Toggle").checked;
    const filterByHeight = (list) => list.filter((f) => (f.height || 0) <= maxH);

    let candidates = filterByHeight(videoOnly);
    if (preferFmt === "mp4") {
      if (compatMp4) {
        const avc = candidates.filter((f) => (f.vcodec || "").startsWith("avc"));
        if (avc.length) candidates = avc;
      } else {
        const mp4 = candidates.filter((f) => f.ext === "mp4");
        if (mp4.length) candidates = mp4;
      }
    } else if (preferFmt === "webm") {
      const webm = candidates.filter((f) => f.ext === "webm");
      if (webm.length) candidates = webm;
    }

    if (!candidates.length) candidates = filterByHeight(videoOnly);
    if (!candidates.length) candidates = videoOnly;
    if (!candidates.length) {
      let muxed = filterByHeight(formats.filter((f) => f.kind === "video+audio"));
      if (!muxed.length) muxed = formats.filter((f) => f.kind === "video+audio");
      return [...muxed].sort((a, b) => (b.height || 0) - (a.height || 0) || (b.tbr || 0) - (a.tbr || 0))[0] || null;
    }
    return [...candidates].sort((a, b) => (b.height || 0) - (a.height || 0) || (b.tbr || 0) - (a.tbr || 0))[0];
  }

  function getResolvedPreset() {
    if (!state.video || !state.video.resolved_sizes) return null;
    const map = state.video.resolved_sizes;
    if (state.mode === "video" && state.videoFormat !== "gif") {
      const compat = state.videoFormat === "mp4" && $("compatibleMp4Toggle").checked ? 1 : 0;
      return map[`${state.videoFormat}:${state.videoQuality}:${compat}`] || null;
    }
    if (state.mode === "audio" && state.audioBitrate === "source" && (state.audioFormat === "m4a" || state.audioFormat === "opus")) {
      return map[`${state.audioFormat}:source`] || null;
    }
    return null;
  }

  function computeSelectedSize() {
    if (!state.video) return null;
    const formats = state.video.formats || [];
    const totalDur = state.duration || 0;
    const clipDur = isTrimmed() && totalDur > 0 ? Math.max(0.5, state.endSec - state.startSec) : totalDur;
    const scale = totalDur > 0 ? clipDur / totalDur : 1;
    const trimmed = isTrimmed();

    // 1. Exact backend-resolved yt-dlp format size (mathematically matches what will be downloaded!)
    const preset = getResolvedPreset();
    if (preset && preset.bytes > 0) {
      const approx = !preset.exact || trimmed;
      return { text: `${approx ? "~" : ""}${formatBytes(preset.bytes * scale)}` };
    }

    if (state.mode === "photo") {
      const allPhotos = getPhotoItems();
      const selected = [...state.selectedPhotos].map((idx) => allPhotos[idx]).filter(Boolean);
      if (!selected.length) return null;
      let sum = 0;
      let allKnown = true;
      let allExact = true;
      for (const p of selected) {
        if (p.filesize && p.filesize > 0) {
          sum += p.filesize;
          if (!p.exact_size) allExact = false;
        } else {
          allKnown = false;
        }
      }
      if (sum > 0 && allKnown) {
        // Adjust rough size multiplier if converting away from original JPEG/WebP
        let mult = 1;
        let approx = !allExact;
        if (state.photoFormat === "png") { mult = 2.6; approx = true; }
        else if (state.photoFormat === "bmp") { mult = 6.0; approx = true; }
        else if (state.photoFormat === "tiff") { mult = 3.2; approx = true; }
        else if (state.photoFormat === "webp") { mult = 0.72 * (state.photoQuality / 90); approx = true; }
        else if (state.photoFormat === "jpg") { mult = state.photoQuality / 92; approx = true; }
        const label = selected.length > 1 ? `${selected.length} photos · ` : "";
        return { text: `${label}${approx ? "~" : ""}${formatBytes(sum * mult)}` };
      }
      return { text: `${selected.length} photo${selected.length > 1 ? "s" : ""}` };
    }

    if (state.mode === "raw") {
      const rawId = $("rawCustomId").value.trim() || state.rawFormatId || "";
      if (!rawId) return null;
      const ids = rawId.split("+").map((s) => s.trim()).filter(Boolean);
      let sum = 0;
      let allExact = true;
      let foundAny = false;
      for (const id of ids) {
        const f = formats.find((item) => item.format_id === id);
        if (!f) continue;
        const est = estimateStreamBytes(f, totalDur);
        if (est) {
          sum += est.bytes;
          if (!est.exact) allExact = false;
          foundAny = true;
        }
      }
      return foundAny ? { text: `${(!allExact || trimmed) ? "~" : ""}${formatBytes(sum * scale)}` } : null;
    }

    if (state.mode === "audio") {
      const fmt = state.audioFormat;
      if (state.audioBitrate === "source" && (fmt === "m4a" || fmt === "opus")) {
        const a = pickBestAudioStream(formats, fmt);
        const est = estimateStreamBytes(a, totalDur);
        if (est) return { text: `${(!est.exact || trimmed) ? "~" : ""}${formatBytes(est.bytes * scale)}` };
        if (clipDur > 0) return { text: `~${formatBytes((128 * 1000 * clipDur) / 8)}` };
        return null;
      }
      if (clipDur <= 0) return null;
      if (fmt === "wav") return { text: `~${formatBytes(176400 * clipDur)}` };
      if (fmt === "flac") return { text: `~${formatBytes((900 * 1000 * clipDur) / 8)}` };
      const kbps = Number(state.audioBitrate) || 192;
      return { text: `~${formatBytes((kbps * 1000 * clipDur) / 8)}` };
    }

    if (state.videoFormat === "gif") {
      if (clipDur <= 0) return null;
      const w = Number($("gifWidth").value) || 640;
      const fps = Number($("gifFps").value) || 12;
      return { text: `~${formatBytes(w * w * 0.095 * fps * clipDur)}` };
    }

    const v = pickBestVideoStream(formats, state.videoQuality, state.videoFormat);
    const vEst = v ? estimateStreamBytes(v, totalDur) : null;
    if (vEst) {
      let totalBytes = vEst.bytes;
      let exact = vEst.exact;
      if (v.kind === "video") {
        const a = pickBestAudioStream(formats, state.videoFormat === "mp4" ? "m4a" : "webm");
        const aEst = estimateStreamBytes(a, totalDur);
        if (aEst) {
          totalBytes += aEst.bytes;
          if (!aEst.exact) exact = false;
        }
      }
      const reencoded = ["avi", "mov"].includes(state.videoFormat) || (state.videoFormat === "mp4" && $("compatibleMp4Toggle").checked);
      return { text: `${(!exact || trimmed || reencoded) ? "~" : ""}${formatBytes(totalBytes * scale)}` };
    }

    // Fallback resolution-based estimate when a platform omits both filesize and bitrate
    if (clipDur > 0) {
      const targetH = state.videoQuality === "best"
        ? ((v && v.height) || (state.video.available_qualities && state.video.available_qualities[0]) || 720)
        : Number(state.videoQuality) || 720;
      const estKbps =
        targetH >= 2160 ? 12000 :
        targetH >= 1440 ? 6000 :
        targetH >= 1080 ? 3200 :
        targetH >= 720 ? 1800 :
        targetH >= 480 ? 900 : 500;
      return { text: `~${formatBytes((estKbps * 1000 * clipDur) / 8)}` };
    }
    return null;
  }

  function updateSummary() {
    const parts = [];
    if (state.mode === "photo") {
      parts.push(`PHOTO · ${state.photoFormat.toUpperCase()}`);
      if (state.photoFormat === "jpg" || state.photoFormat === "webp") parts.push(`Q${state.photoQuality}`);
      const count = state.selectedPhotos.size;
      if (count > 1 && $("zipPhotosToggle").checked) parts.push("ZIP");
    } else if (state.mode === "video") {
      parts.push(state.videoFormat.toUpperCase());
      if (state.videoFormat === "gif") parts.push(`${$("gifWidth").value}px · ${$("gifFps").value}fps`);
      else parts.push(state.videoQuality === "best" ? "Best Quality" : `${state.videoQuality}p`);
    } else if (state.mode === "audio") {
      parts.push(state.audioFormat.toUpperCase());
      if (state.audioFormat === "wav" || state.audioFormat === "flac") parts.push("Lossless");
      else if (state.audioBitrate === "source") parts.push("Direct");
      else parts.push(`${state.audioBitrate} kbps`);
    } else {
      parts.push(`RAW ID: ${$("rawCustomId").value.trim() || state.rawFormatId || "none"}`);
    }

    if (state.mode !== "photo") {
      if (isTrimmed()) {
        const s = state.duration > 0 ? formatTime(state.startSec) : ($("startTimeInput").value.trim() || "0:00");
        const e = state.duration > 0 ? formatTime(state.endSec) : ($("endTimeInput").value.trim() || "End");
        parts.push(`${s} → ${e}`);
      } else {
        parts.push(state.video && state.video.platform === "spotify" ? "Full song" : "Full video");
      }
    }

    $("selectionSummary").textContent = parts.join(" · ");
    const sizeEl = $("selectionSize");
    const sizeInfo = computeSelectedSize();
    if (sizeInfo && sizeInfo.text) {
      sizeEl.textContent = sizeInfo.text;
      sizeEl.classList.remove("hidden");
    } else {
      sizeEl.classList.add("hidden");
    }
    // Keep hidden accurateCutToggle synchronized with smart Auto Cut rule!
    const autoCut = shouldAutoReencodeTrim();
    const accEl = $("accurateCutToggle");
    if (accEl) accEl.checked = autoCut;
    const descEl = $("autoCutDesc");
    if (descEl && state.mode === "video" && isTrimmed()) {
      descEl.textContent = autoCut
        ? "Frame-accurate re-encode selected automatically (short H.264 clip)"
        : "Instant stream-copy (-c copy) selected automatically (long / 4K / AV1)";
    } else if (descEl) {
      descEl.textContent = "Frame-accurate on short H.264 clips · instant copy on long/4K";
    }
  }

  function loadYouTubeIframeAPI() {
    return new Promise((resolve) => {
      if (window.YT && window.YT.Player) return resolve();
      const prev = window.onYouTubeIframeAPIReady;
      window.onYouTubeIframeAPIReady = () => { if (prev) prev(); resolve(); };
      if (!document.querySelector('script[src="https://www.youtube.com/iframe_api"]')) {
        const s = document.createElement("script");
        s.src = "https://www.youtube.com/iframe_api";
        document.head.appendChild(s);
      }
    });
  }

  function renderPreviewQualityMenu() {
    const wrap = $("previewQualityWrap");
    const btn = $("previewQualityBtn");
    const menu = $("previewQualityMenu");
    if (!wrap || !btn || !menu) return;
    const opts = state.previewQualities || [];
    if (!state.usingHtml5Preview || opts.length === 0) {
      wrap.classList.add("hidden");
      menu.classList.add("hidden");
      return;
    }
    btn.textContent = `${state.activePreviewQualityLabel || opts[0].label}${opts.length > 1 ? " ▾" : ""}`;
    menu.innerHTML = "";
    opts.forEach((opt) => {
      const b = document.createElement("button");
      b.type = "button";
      const isActive = opt.label === state.activePreviewQualityLabel;
      b.className = "preview-quality-opt" + (isActive ? " active" : "");
      b.innerHTML = `<span>${opt.label}</span><span>${isActive ? "✓" : ""}</span>`;
      b.addEventListener("click", (e) => {
        e.stopPropagation();
        menu.classList.add("hidden");
        btn.setAttribute("aria-expanded", "false");
        switchPreviewQuality(opt);
      });
      menu.appendChild(b);
    });
    wrap.classList.remove("hidden");
  }

  function applyPreviewOption(opt, resumeTime = 0, keepPlaying = false) {
    const h5 = $("html5Preview");
    const h5a = $("html5PreviewAudio");
    state.activePreviewQualityLabel = opt.label;
    state.activePreviewAudioUrl = opt.audio_url || null;

    if (h5a) {
      h5a.pause();
      if (opt.audio_url) {
        h5a.src = opt.audio_url;
        h5a.volume = h5.volume;
        h5a.muted = h5.muted;
        h5a.playbackRate = h5.playbackRate || 1;
      } else {
        h5a.removeAttribute("src");
      }
    }

    h5.muted = opt.audio_url ? true : false;
    h5.src = opt.url;
    const onReady = () => {
      h5.removeEventListener("loadedmetadata", onReady);
      if ((!state.duration || state.duration <= 0) && Number.isFinite(h5.duration) && h5.duration > 0) {
        state.duration = h5.duration;
        state.startSec = 0;
        state.endSec = state.duration;
        $("rangeStart").max = String(state.duration);
        $("rangeEnd").max = String(state.duration);
        $("rangeWrap").classList.remove("hidden");
        syncTrimUI();
      }
      if (resumeTime > 0) {
        try { h5.currentTime = resumeTime; } catch {}
        if (h5a && opt.audio_url) {
          try { h5a.currentTime = resumeTime; } catch {}
        }
      }
      if (keepPlaying) {
        h5.play().catch(() => {});
        if (h5a && opt.audio_url) h5a.play().catch(() => {});
      }
    };
    h5.addEventListener("loadedmetadata", onReady);
    renderPreviewQualityMenu();
  }

  function switchPreviewQuality(opt) {
    if (!opt || opt.label === state.activePreviewQualityLabel) return;
    const h5 = $("html5Preview");
    const curTime = h5.currentTime || 0;
    const wasPlaying = !h5.paused && !h5.ended;
    applyPreviewOption(opt, curTime, wasPlaying);
    showToast(`Preview quality: ${opt.label}`);
  }

  function bindPreviewAudioSync() {
    const h5 = $("html5Preview");
    const h5a = $("html5PreviewAudio");
    if (!h5 || !h5a || h5.dataset.audioSynced) return;
    h5.dataset.audioSynced = "1";
    const hasSplit = () => Boolean(state.activePreviewAudioUrl && h5a.src);
    h5.addEventListener("play", () => {
      if (!hasSplit()) return;
      if (Math.abs(h5a.currentTime - h5.currentTime) > 0.25) {
        try { h5a.currentTime = h5.currentTime; } catch {}
      }
      h5a.play().catch(() => {});
    });
    h5.addEventListener("pause", () => { if (hasSplit()) h5a.pause(); });
    h5.addEventListener("seeking", () => {
      if (hasSplit()) { try { h5a.currentTime = h5.currentTime; } catch {} }
    });
    h5.addEventListener("seeked", () => {
      if (hasSplit()) {
        try { h5a.currentTime = h5.currentTime; } catch {}
        if (!h5.paused) h5a.play().catch(() => {});
      }
    });
    h5.addEventListener("ratechange", () => { if (hasSplit()) h5a.playbackRate = h5.playbackRate || 1; });
    h5.addEventListener("volumechange", () => {
      if (!hasSplit()) return;
      // Keep video track muted during split playback; route user mute/volume to separate audio track
      h5a.volume = h5.volume;
    });
    h5.addEventListener("waiting", () => { if (hasSplit()) h5a.pause(); });
    h5.addEventListener("playing", () => {
      if (!hasSplit()) return;
      if (Math.abs(h5a.currentTime - h5.currentTime) > 0.25) {
        try { h5a.currentTime = h5.currentTime; } catch {}
      }
      h5a.play().catch(() => {});
    });
    h5.addEventListener("ended", () => { if (hasSplit()) h5a.pause(); });
  }

  function startHtml5Preview() {
    if (!state.video) return false;
    const opts = state.previewQualities || [];
    if (!opts.length && !state.video.preview_video_url) return false;
    if (!opts.length) {
      state.previewQualities = [{ label: "Auto", url: state.video.preview_video_url, audio_url: null, muxed: true }];
    }
    state.usingHtml5Preview = true;
    $("ytPlayerMount").classList.add("hidden");
    $("ytPlayerMount").innerHTML = "";
    const h5 = $("html5Preview");
    bindPreviewAudioSync();
    h5.onerror = () => {
      showToast("Preview stream unavailable — downloading still works.");
      h5.classList.add("hidden");
      $("html5PreviewAudio").pause();
      $("previewQualityWrap").classList.add("hidden");
      $("videoThumb").classList.remove("hidden");
      $("loadPreviewBtn").classList.remove("hidden");
      $("playerCapture").classList.add("hidden");
      state.usingHtml5Preview = false;
    };
    // Prefer balanced muxed 720p/480p/360p for instant smooth startup, user can switch up to 1080p!
    const preferred = state.previewQualities.find((o) => ["720p", "480p", "360p"].includes(o.label) && o.muxed)
      || state.previewQualities.find((o) => ["720p", "480p", "360p"].includes(o.label))
      || state.previewQualities[0];
    applyPreviewOption(preferred, 0, true);
    h5.classList.remove("hidden");
    $("playerCapture").classList.remove("hidden");
    return true;
  }

  async function enablePreviewPlayer() {
    if (!state.video) return;
    $("loadPreviewBtn").classList.add("hidden");
    $("videoThumb").classList.add("hidden");
    $("videoDurationBadge").classList.add("hidden");

    // ALWAYS prefer our proxied muxed video+audio HTML5 <video> player when available!
    // Works for 100% of YouTube (even embed-disabled!), Instagram, Facebook, and X videos.
    if (state.video.preview_video_url) {
      startHtml5Preview();
      return;
    }

    if (state.video.platform === "youtube" && state.video.id) {
      state.usingHtml5Preview = false;
      const mount = $("ytPlayerMount");
      mount.classList.remove("hidden");
      mount.innerHTML = `<div id="ytInnerPlayer"></div>`;
      await loadYouTubeIframeAPI();
      state.ytPlayer = new window.YT.Player("ytInnerPlayer", {
        videoId: state.video.id,
        playerVars: { autoplay: 0, modestbranding: 1, rel: 0 },
        events: {
          onReady: () => {
            state.ytReady = true;
            $("playerCapture").classList.remove("hidden");
          },
          onError: () => {
            if (!startHtml5Preview()) {
              showToast("YouTube blocked embedding for this video.");
            }
          },
        },
      });
    }
  }

  function getCurrentPreviewTime() {
    if (state.usingHtml5Preview) return $("html5Preview").currentTime || 0;
    if (state.ytReady && state.ytPlayer) return state.ytPlayer.getCurrentTime() || 0;
    return null;
  }

  async function startDownload() {
    if (!state.video) return;
    showError("");

    let startStr = null;
    let endStr = null;
    let photoItems = [];

    if (state.mode === "photo") {
      const allPhotos = getPhotoItems();
      photoItems = [...state.selectedPhotos].sort((a, b) => a - b).map((idx) => ({
        url: allPhotos[idx].url,
        index: idx + 1,
        ext: allPhotos[idx].ext || "jpg",
      }));
      if (!photoItems.length) {
        showError("Select at least one photo to download.");
        return;
      }
    } else if (isTrimmed()) {
      const sRaw = $("startTimeInput").value.trim();
      const eRaw = $("endTimeInput").value.trim();
      const sParsed = parseTime(sRaw);
      const eParsed = parseTime(eRaw);
      if (Number.isNaN(sParsed) || Number.isNaN(eParsed)) {
        showError("Enter valid timestamps like 1:23, 00:45, or 01:02:03.");
        return;
      }
      if (sRaw && sParsed > 0) startStr = sRaw;
      if (eRaw && (state.duration <= 0 || eParsed < state.duration - 0.4)) endStr = eRaw;
    }

    const rawId = $("rawCustomId").value.trim() || state.rawFormatId;
    if (state.mode === "raw" && !rawId) {
      showError("Select a raw format row or type a format ID (e.g. 137+140).");
      return;
    }

    // Direct clean download for raw story-N, item-N-fid, Snapchat .1034/.1023, or TikTok direct stream
    let directUrl = null;
    let directAudioUrl = null;
    let directExt = null;
    if (state.mode === "raw" && state.video && Array.isArray(state.video.formats)) {
      const rf = state.video.formats.find((x) => x.format_id === rawId);
      if (rf && rf.url && (rf.format_id.startsWith("story-") || rf.format_id.startsWith("item-") || rf.format_id.startsWith("tt-"))) {
        directUrl = rf.url;
        directAudioUrl = rf.audio_url || null;
        directExt = rf.ext;
      }
    } else if (state.mode === "video" && state.video && (state.video.platform === "snapchat" || state.video.platform === "tiktok")) {
      const storyItems = state.video.story_items || [];
      if (storyItems.length === 1 && storyItems[0].url) {
        directUrl = storyItems[0].url;
        directAudioUrl = storyItems[0].audio_url || null;
        directExt = storyItems[0].ext || "mp4";
      } else if (state.video.platform === "tiktok" && Array.isArray(state.video.formats)) {
        const pref = state.video.formats.find((x) => x.kind === "video+audio" && x.url);
        if (pref) {
          directUrl = pref.url;
          directExt = pref.ext || "mp4";
        }
      }
    }

    const outputFormat = directExt || (
      state.mode === "audio" ? state.audioFormat :
      state.mode === "photo" ? state.photoFormat :
      state.videoFormat
    );

    const matchedPreset = getResolvedPreset();
    const payload = {
      url: state.video.url,
      mode: state.mode === "raw" && directExt === "jpg" ? "raw" : state.mode,
      output_format: outputFormat,
      quality: state.videoQuality,
      audio_bitrate: state.audioBitrate,
      raw_format_id: state.mode === "raw" ? rawId : null,
      selected_format_id: state.mode !== "raw" && matchedPreset ? matchedPreset.format_id : null,
      direct_url: directUrl,
      audio_url: directAudioUrl,
      start_time: startStr,
      end_time: endStr,
      accurate_cut: shouldAutoReencodeTrim(),
      compatible_mp4: $("compatibleMp4Toggle").checked,
      gif_fps: Number($("gifFps").value),
      gif_width: Number($("gifWidth").value),
      title_hint: state.video.title,
      duration_hint: state.duration > 0 ? state.duration : null,
      matched_url: state.video.matched_url || null,
      spotify_meta: state.video.spotify_meta || null,
      photo_items: photoItems,
      photo_quality: state.photoQuality,
      zip_photos: $("zipPhotosToggle").checked,
    };

    const qItem = {
      id: `q_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
      title: state.video.title || "Media",
      summary: $("selectionSummary").textContent || outputFormat.toUpperCase(),
      payload,
      status: "queued",
      detail: "",
      jobId: null,
    };
    state.queue.push(qItem);
    $("progressCard").classList.remove("hidden");
    renderQueueUI();
    if (state.isQueueRunning) {
      showToast(`Added to queue (#${state.queue.filter((x) => x.status === "queued").length})`);
      return;
    }
    processNextQueueItem();
  }

  async function processNextQueueItem() {
    const next = state.queue.find((q) => q.status === "queued");
    if (!next) {
      state.isQueueRunning = false;
      document.title = state.baseTitle;
      renderQueueUI();
      return;
    }
    state.isQueueRunning = true;
    next.status = "downloading";
    renderQueueUI();
    try {
      const res = await fetch("/api/download", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(next.payload),
      });
      const job = await res.json();
      if (!res.ok) throw new Error(job.detail || "Could not start download.");
      next.jobId = job.id;
      subscribeJob(job.id, next);
    } catch (err) {
      next.status = "error";
      next.detail = err.message;
      showError(err.message);
      renderQueueUI();
      processNextQueueItem();
    }
  }

  function subscribeJob(jobId, qItem) {
    if (state.eventSource) { state.eventSource.close(); state.eventSource = null; }
    state.activeJobId = jobId;
    const card = $("progressCard");
    card.classList.remove("hidden");
    $("jobError").classList.add("hidden");
    $("saveFileBtn").classList.add("hidden");
    $("cancelJobBtn").classList.remove("hidden");
    card.scrollIntoView({ behavior: "smooth", block: "nearest" });

    const es = new EventSource(`/api/jobs/${jobId}/events`);
    state.eventSource = es;
    es.onmessage = (evt) => {
      try {
        const snap = JSON.parse(evt.data);
        renderJob(snap);
        if (snap.percent > 0 && !["done", "error", "cancelled"].includes(snap.status)) {
          document.title = `[${Math.round(snap.percent)}%] ClipFetch`;
        }
        if (["done", "error", "cancelled"].includes(snap.status)) {
          es.close();
          state.eventSource = null;
          if (qItem) {
            qItem.status = snap.status;
            qItem.detail = snap.filename || snap.error || "";
          }
          renderQueueUI();
          if (snap.status === "done") {
            loadHistory();
            maybeNotifyDone("ClipFetch · Saved!", snap.filename || qItem?.title || "Download complete");
          }
          processNextQueueItem();
        }
      } catch {}
    };
    es.onerror = () => {
      if (es.readyState === EventSource.CLOSED) {
        if (qItem && qItem.status === "downloading") qItem.status = "error";
        renderQueueUI();
        processNextQueueItem();
      }
    };
  }

  function triggerAutoDownload(url, filename) {
    if (!url) return;
    const a = document.createElement("a");
    a.href = url;
    a.download = filename || "";
    a.style.display = "none";
    document.body.appendChild(a);
    a.click();
    setTimeout(() => a.remove(), 1200);
  }

  const STREAM_BLOB_LIMIT_BYTES = 150 * 1024 * 1024; // 150 MB safe for mobile RAM

  function isMobileOrRemote() {
    const host = window.location.hostname;
    const isLocal = host === "127.0.0.1" || host === "localhost" || host === "::1";
    const isTouchMobile = /Android|iPhone|iPad|iPod|Mobile/i.test(navigator.userAgent) || window.innerWidth <= 768;
    return isTouchMobile || !isLocal;
  }

  async function transferFileToDevice(snap) {
    const badge = $("jobStatusBadge");
    const fill = $("progressBarFill");
    const stageEl = $("jobStageLabel");
    const pctEl = $("jobPercent");
    const speedEl = $("jobSpeed");
    const etaEl = $("jobEta");
    const bytesEl = $("jobBytes");

    const url = snap.download_url;
    const filename = snap.filename || "download";
    const expectedTotal = snap.file_size || 0;

    // On mobile, remote/Tailscale, or large files (>150 MB), ALWAYS use native browser download manager:
    // - Runs in C++ background thread (much faster than JS fetch->Blob on phones!)
    // - Zero RAM buffering overhead
    // - Supports HTTP Range (206) resume & parallel connections
    if (isMobileOrRemote() || !window.ReadableStream || !expectedTotal || expectedTotal > STREAM_BLOB_LIMIT_BYTES) {
      // Stop the animated bar cleanly instead of looping forever once handed off to the browser!
      badge.className = "status-badge done";
      badge.textContent = "Sent";
      stageEl.textContent = "Download started in your browser — check your Downloads notification";
      fill.className = "progress-bar-fill done";
      fill.style.width = "100%";
      pctEl.textContent = "100%";
      speedEl.textContent = "";
      etaEl.textContent = "";
      bytesEl.textContent = expectedTotal ? formatBytes(expectedTotal) : "";
      triggerAutoDownload(url, filename);
      showToast("Download started in browser!");
      return;
    }

    // Track real byte-by-byte transfer to the device so "Saved" only appears when 100% done!
    badge.className = "status-badge";
    badge.textContent = "Sending";
    stageEl.textContent = "Sending to your device…";
    fill.className = "progress-bar-fill active";
    fill.style.width = "1%";

    try {
      const resp = await fetch(url, { cache: "no-store" });
      if (!resp.ok || !resp.body) throw new Error(`HTTP ${resp.status}`);
      const contentLen = Number(resp.headers.get("Content-Length")) || expectedTotal;
      const contentType = resp.headers.get("Content-Type") || "application/octet-stream";

      const reader = resp.body.getReader();
      const chunks = [];
      let received = 0;
      const tStart = performance.now();
      let lastUi = 0;

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        chunks.push(value);
        received += value.byteLength;
        const now = performance.now();
        if (now - lastUi >= 100) {
          lastUi = now;
          const elapsed = Math.max(0.1, (now - tStart) / 1000);
          const bps = received / elapsed;
          const pct = contentLen > 0 ? Math.min(99, (received / contentLen) * 100) : 0;
          fill.style.width = `${Math.max(2, pct)}%`;
          pctEl.textContent = `${Math.round(pct)}%`;
          speedEl.textContent = `${formatBytes(bps)}/s`;
          if (contentLen > 0 && bps > 0) {
            const rem = Math.max(0, (contentLen - received) / bps);
            etaEl.textContent = `ETA ${formatTime(rem)}`;
          }
          bytesEl.textContent = `${formatBytes(received)} / ${formatBytes(contentLen)}`;
        }
      }

      const blob = new Blob(chunks, { type: contentType });
      const blobUrl = URL.createObjectURL(blob);
      triggerAutoDownload(blobUrl, filename);
      setTimeout(() => URL.revokeObjectURL(blobUrl), 60000);

      badge.className = "status-badge done";
      badge.textContent = "Saved";
      fill.className = "progress-bar-fill done";
      fill.style.width = "100%";
      stageEl.textContent = "Saved to your device!";
      pctEl.textContent = "100%";
      speedEl.textContent = "";
      etaEl.textContent = "";
      bytesEl.textContent = `${formatBytes(received)}`;
      showToast(`Saved: ${filename}`);
    } catch {
      // Fallback to native browser download if stream read fails (stop bar animation cleanly)
      badge.className = "status-badge done";
      badge.textContent = "Sent";
      fill.className = "progress-bar-fill done";
      fill.style.width = "100%";
      stageEl.textContent = "Sent to browser — check your Downloads bar";
      pctEl.textContent = "100%";
      speedEl.textContent = "";
      etaEl.textContent = "";
      triggerAutoDownload(url, filename);
    }
  }

  function renderJob(snap) {
    const badge = $("jobStatusBadge");
    const fill = $("progressBarFill");
    badge.className = "status-badge";
    fill.className = "progress-bar-fill";

    if (snap.status === "done") {
      $("cancelJobBtn").classList.add("hidden");
      const saveBtn = $("saveFileBtn");
      saveBtn.href = snap.download_url;
      saveBtn.setAttribute("download", snap.filename || "");
      saveBtn.classList.remove("hidden");
      $("jobFilename").textContent = snap.filename
        ? `${snap.filename}${snap.file_size ? ` (${formatBytes(snap.file_size)})` : ""}`
        : (snap.title || "");
      if (!state.autoDownloadedJobs.has(snap.id)) {
        state.autoDownloadedJobs.add(snap.id);
        transferFileToDevice(snap);
      }
      return;
    } else if (snap.status === "error") {
      badge.classList.add("error");
      badge.textContent = "Error";
      fill.className = "progress-bar-fill error";
      $("cancelJobBtn").classList.add("hidden");
      const errEl = $("jobError");
      errEl.textContent = snap.error || "Download failed.";
      errEl.classList.remove("hidden");
    } else if (snap.status === "cancelled") {
      badge.textContent = "Cancelled";
      fill.className = "progress-bar-fill error";
      $("cancelJobBtn").classList.add("hidden");
    } else {
      badge.textContent = snap.status;
      if (snap.status === "fetching") {
        fill.className = "progress-bar-fill indeterminate";
      } else if (snap.status === "processing" && (!snap.percent || snap.percent < 1)) {
        fill.className = "progress-bar-fill indeterminate";
      } else {
        fill.className = "progress-bar-fill active";
        fill.style.width = `${Math.max(2, snap.percent || 0)}%`;
      }
    }

    if (snap.status !== "done") $("jobStageLabel").textContent = snap.stage_label || snap.status;
    $("jobFilename").textContent = snap.filename
      ? `${snap.filename}${snap.file_size ? ` (${formatBytes(snap.file_size)})` : ""}`
      : (snap.title || "");
    $("jobPercent").textContent = (snap.status !== "fetching" && snap.percent > 0) ? `${Math.round(snap.percent)}%` : "";
    $("jobSpeed").textContent = snap.speed || "";
    $("jobEta").textContent = snap.eta ? `ETA ${snap.eta}` : "";
    $("jobBytes").textContent = snap.downloaded_bytes
      ? `${formatBytes(snap.downloaded_bytes)}${snap.total_bytes ? ` / ${formatBytes(snap.total_bytes)}` : ""}`
      : "";
  }

  async function loadHistory() {
    try {
      const res = await fetch("/api/history");
      const data = await res.json();
      state.historyFiles = data.files || [];
      const validIds = new Set(state.historyFiles.map((f) => f.id));
      [...state.selectedHistoryIds].forEach((id) => { if (!validIds.has(id)) state.selectedHistoryIds.delete(id); });
      renderHistoryUI();
    } catch {}
  }

  function renderHistoryUI() {
    const list = $("historyList");
    const files = state.historyFiles || [];
    const selBtn = $("selectHistoryBtn");
    const delAllBtn = $("deleteAllHistoryBtn");
    const selBar = $("historySelectBar");
    if (selBtn) {
      selBtn.classList.toggle("hidden", files.length === 0);
      selBtn.textContent = state.historySelectMode ? "Cancel" : "Select";
    }
    if (delAllBtn) delAllBtn.classList.toggle("hidden", files.length === 0 || state.historySelectMode);
    if (selBar) selBar.classList.toggle("hidden", !state.historySelectMode || files.length === 0);
    if ($("historySelCount")) $("historySelCount").textContent = `${state.selectedHistoryIds.size} selected`;
    if ($("historySelAllBtn")) $("historySelAllBtn").textContent = (state.selectedHistoryIds.size === files.length && files.length > 0) ? "None" : "All";
    if ($("historyDeleteSelBtn")) $("historyDeleteSelBtn").disabled = state.selectedHistoryIds.size === 0;

    if (!files.length) {
      state.historySelectMode = false;
      state.selectedHistoryIds.clear();
      list.innerHTML = `<div class="empty-state">No downloads yet this session. Paste a link from YouTube, Instagram, Facebook, X, or Spotify above.</div>`;
      return;
    }
    list.innerHTML = "";
    files.forEach((f) => {
      const isSel = state.selectedHistoryIds.has(f.id);
      const row = document.createElement("div");
      row.className = "history-item history-row" + (isSel ? " selected" : "");
      const dateStr = new Date((f.created_at || Date.now() / 1000) * 1000).toLocaleTimeString();
      const ext = (f.ext || (f.filename || "").split(".").pop() || "file").toLowerCase();
      row.innerHTML = `
        <div class="history-info">
          ${state.historySelectMode ? `<span class="history-check">${isSel ? "✓" : ""}</span>` : ""}
          <span class="ext-badge">${ext}</span>
          <div style="min-width:0">
            <div class="history-name" title="${f.filename}">${f.filename}</div>
            <div class="history-meta mono">${formatBytes(f.file_size || f.size_bytes)} · ${dateStr} · Sent to device</div>
          </div>
        </div>
        <div class="history-actions">
          <span class="status-badge done">Done</span>
        </div>
      `;
      row.addEventListener("click", () => {
        if (!state.historySelectMode) return;
        if (state.selectedHistoryIds.has(f.id)) state.selectedHistoryIds.delete(f.id);
        else state.selectedHistoryIds.add(f.id);
        renderHistoryUI();
      });
      list.appendChild(row);
    });
  }

  function initEvents() {
    let autoFetchTimer;
    const scheduleAutoFetch = (delayMs) => {
      clearTimeout(autoFetchTimer);
      autoFetchTimer = setTimeout(() => {
        const raw = $("urlInput").value.trim();
        const url = extractSupportedUrl(raw);
        if (url && url !== state.lastFetchedUrl) {
          fetchMediaInfo(url);
        }
      }, delayMs);
    };

    $("urlForm").addEventListener("submit", (e) => { e.preventDefault(); clearTimeout(autoFetchTimer); fetchMediaInfo(); });
    $("urlInput").addEventListener("input", () => {
      const val = $("urlInput").value;
      $("clearUrlBtn").classList.toggle("hidden", !val);
      if (!val.trim()) { state.lastFetchedUrl = ""; return; }
      if (!state.autoLoadEnabled) return;
      scheduleAutoFetch(260);
    });
    $("urlInput").addEventListener("paste", () => {
      if (state.autoLoadEnabled) scheduleAutoFetch(40);
    });
    $("urlInput").addEventListener("change", () => {
      if (state.autoLoadEnabled) scheduleAutoFetch(60);
    });
    $("clearUrlBtn").addEventListener("click", () => {
      clearTimeout(autoFetchTimer);
      state.lastFetchedUrl = "";
      $("urlInput").value = "";
      $("clearUrlBtn").classList.add("hidden");
      $("urlInput").focus();
    });
    $("pasteBtn").addEventListener("click", async () => {
      if (!navigator.clipboard || !navigator.clipboard.readText) {
        showToast("Tap the box and paste (clipboard button needs HTTPS).");
        $("urlInput").focus();
        return;
      }
      try {
        const text = await navigator.clipboard.readText();
        if (text) {
          const clean = extractSupportedUrl(text) || text.trim();
          $("urlInput").value = clean;
          $("clearUrlBtn").classList.remove("hidden");
          fetchMediaInfo(clean);
        }
      } catch {
        showToast("Tap the box and paste your link.");
        $("urlInput").focus();
      }
    });

    $("loadPreviewBtn").addEventListener("click", enablePreviewPlayer);
    $("previewQualityBtn").addEventListener("click", (e) => {
      e.stopPropagation();
      const menu = $("previewQualityMenu");
      if (state.previewQualities.length <= 1) return;
      const open = menu.classList.toggle("hidden");
      $("previewQualityBtn").setAttribute("aria-expanded", String(!open));
    });
    document.addEventListener("click", () => {
      const m = $("previewQualityMenu");
      if (m && !m.classList.contains("hidden")) {
        m.classList.add("hidden");
        $("previewQualityBtn").setAttribute("aria-expanded", "false");
      }
    });

    // Custom Spotify mini-player controls
    const spAudioEl = $("spAudio");
    const setSpPlayingUI = (playing) => {
      $("spPlayBtn").querySelector(".sp-icon-play").classList.toggle("hidden", playing);
      $("spPlayBtn").querySelector(".sp-icon-pause").classList.toggle("hidden", !playing);
    };
    $("spPlayBtn").addEventListener("click", async () => {
      if (!spAudioEl.src) return;
      if (spAudioEl.paused) {
        try {
          await spAudioEl.play();
          setSpPlayingUI(true);
        } catch {
          showToast("Tap play again or check audio output.");
        }
      } else {
        spAudioEl.pause();
        setSpPlayingUI(false);
      }
    });
    spAudioEl.addEventListener("loadedmetadata", () => {
      if (Number.isFinite(spAudioEl.duration) && spAudioEl.duration > 0) {
        $("spSeek").max = String(spAudioEl.duration);
        $("spDurationTime").textContent = formatTime(spAudioEl.duration);
      }
    });
    spAudioEl.addEventListener("timeupdate", () => {
      $("spSeek").value = String(spAudioEl.currentTime || 0);
      $("spCurrentTime").textContent = formatTime(spAudioEl.currentTime || 0);
    });
    spAudioEl.addEventListener("ended", () => {
      setSpPlayingUI(false);
      $("spSeek").value = "0";
      $("spCurrentTime").textContent = "0:00";
    });
    $("spSeek").addEventListener("input", () => {
      if (Number.isFinite(spAudioEl.duration)) {
        spAudioEl.currentTime = parseFloat($("spSeek").value);
      }
    });
    $("setStartFromPlayer").addEventListener("click", () => {
      const t = getCurrentPreviewTime();
      if (t === null) return;
      state.startSec = t;
      if (state.endSec <= state.startSec) state.endSec = state.duration;
      syncTrimUI();
      showToast(`Start set to ${formatTime(state.startSec)}`);
    });
    $("setEndFromPlayer").addEventListener("click", () => {
      const t = getCurrentPreviewTime();
      if (t === null) return;
      state.endSec = t;
      if (state.startSec >= state.endSec) state.startSec = 0;
      syncTrimUI();
      showToast(`End set to ${formatTime(state.endSec)}`);
    });

    $("rangeStart").addEventListener("input", () => {
      state.startSec = Math.min(parseFloat($("rangeStart").value), state.endSec - 0.5);
      syncTrimUI();
    });
    $("rangeEnd").addEventListener("input", () => {
      state.endSec = Math.max(parseFloat($("rangeEnd").value), state.startSec + 0.5);
      syncTrimUI();
    });
    $("startTimeInput").addEventListener("change", () => {
      const parsed = parseTime($("startTimeInput").value);
      if (Number.isNaN(parsed)) { showToast("Invalid start time format"); syncTrimUI(); return; }
      state.startSec = parsed ?? 0;
      syncTrimUI();
    });
    $("endTimeInput").addEventListener("change", () => {
      const parsed = parseTime($("endTimeInput").value);
      if (Number.isNaN(parsed)) { showToast("Invalid end time format"); syncTrimUI(); return; }
      state.endSec = parsed ?? state.duration;
      syncTrimUI();
    });
    document.querySelectorAll(".nudge-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        const delta = Number(btn.dataset.delta);
        if (btn.dataset.target === "start") state.startSec = Math.max(0, state.startSec + delta);
        else state.endSec = Math.min(state.duration || 999999, state.endSec + delta);
        syncTrimUI();
      });
    });
    $("resetTrimBtn").addEventListener("click", () => {
      state.startSec = 0;
      state.endSec = state.duration;
      syncTrimUI();
    });

    // Mode Tabs
    document.querySelectorAll("#modeTabs .tab").forEach((tab) => {
      tab.addEventListener("click", () => setActiveMode(tab.dataset.mode));
    });

    // Video formats
    $("videoFormatChips").addEventListener("click", (e) => {
      const chip = e.target.closest(".chip");
      if (!chip) return;
      state.videoFormat = chip.dataset.format;
      $("videoFormatChips").querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c === chip));
      const isGif = state.videoFormat === "gif";
      $("videoQualityGroup").classList.toggle("hidden", isGif);
      $("gifOptions").classList.toggle("hidden", !isGif);
      $("mp4CompatRow").classList.toggle("hidden", state.videoFormat !== "mp4");
      updateSummary();
    });
    $("compatibleMp4Toggle").addEventListener("change", updateSummary);
    $("gifFps").addEventListener("input", () => { $("gifFpsVal").textContent = $("gifFps").value; updateSummary(); });
    $("gifWidth").addEventListener("input", () => { $("gifWidthVal").textContent = `${$("gifWidth").value}px`; updateSummary(); });

    // Audio formats
    $("audioFormatChips").addEventListener("click", (e) => {
      const chip = e.target.closest(".chip");
      if (!chip) return;
      state.audioFormat = chip.dataset.format;
      $("audioFormatChips").querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c === chip));
      const isLossless = state.audioFormat === "wav" || state.audioFormat === "flac";
      const isNativeDirect = state.audioFormat === "m4a" || state.audioFormat === "opus";
      $("sourceBitrateChip").classList.toggle("hidden", !isNativeDirect);
      if (isNativeDirect) state.audioBitrate = "source";
      else if (state.audioBitrate === "source") state.audioBitrate = "192";
      $("audioBitrateChips").querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c.dataset.bitrate === state.audioBitrate));
      $("audioBitrateChips").classList.toggle("hidden", isLossless);
      $("losslessNote").classList.toggle("hidden", !isLossless);
      $("audioNativeNote").classList.toggle("hidden", isLossless);
      updateSummary();
    });
    $("audioBitrateChips").addEventListener("click", (e) => {
      const chip = e.target.closest(".chip");
      if (!chip) return;
      state.audioBitrate = chip.dataset.bitrate;
      $("audioBitrateChips").querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c === chip));
      updateSummary();
    });

    // Photo formats
    $("photoFormatChips").addEventListener("click", (e) => {
      const chip = e.target.closest(".chip");
      if (!chip) return;
      state.photoFormat = chip.dataset.format;
      $("photoFormatChips").querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c === chip));
      $("photoQualityRow").classList.toggle("hidden", !(state.photoFormat === "jpg" || state.photoFormat === "webp"));
      updateSummary();
    });
    $("photoQuality").addEventListener("input", () => {
      state.photoQuality = Number($("photoQuality").value);
      $("photoQualityVal").textContent = `${state.photoQuality}%`;
      updateSummary();
    });
    $("zipPhotosToggle").addEventListener("change", updateSummary);
    $("selectAllPhotosBtn").addEventListener("click", () => {
      const photos = getPhotoItems();
      state.selectedPhotos = new Set(photos.map((_, i) => i));
      document.querySelectorAll("#photoGrid .photo-tile").forEach((t) => {
        t.classList.add("selected");
        t.querySelector(".photo-check").textContent = "✓";
      });
      $("selectedPhotoCount").textContent = String(state.selectedPhotos.size);
      updateSummary();
    });
    $("clearPhotosBtn").addEventListener("click", () => {
      state.selectedPhotos.clear();
      document.querySelectorAll("#photoGrid .photo-tile").forEach((t) => {
        t.classList.remove("selected");
        t.querySelector(".photo-check").textContent = "";
      });
      $("selectedPhotoCount").textContent = "0";
      updateSummary();
    });

    // Photo carousel & fullscreen lightbox controls
    $("photoFsBtn").addEventListener("click", (e) => { e.stopPropagation(); openPhotoLightbox(); });
    $("videoThumb").addEventListener("click", () => {
      if ($("mediaFrame").classList.contains("photo-mode")) openPhotoLightbox();
    });
    $("photoPrevBtn").addEventListener("click", (e) => { e.stopPropagation(); showPhotoAt(state.activePhotoIdx - 1); });
    $("photoNextBtn").addEventListener("click", (e) => { e.stopPropagation(); showPhotoAt(state.activePhotoIdx + 1); });
    $("lbPrevBtn").addEventListener("click", (e) => { e.stopPropagation(); showPhotoAt(state.activePhotoIdx - 1); });
    $("lbNextBtn").addEventListener("click", (e) => { e.stopPropagation(); showPhotoAt(state.activePhotoIdx + 1); });
    $("lbCloseBtn").addEventListener("click", closePhotoLightbox);
    $("photoLightbox").addEventListener("click", (e) => {
      if (e.target === $("photoLightbox") || e.target === $("lbStage")) closePhotoLightbox();
    });
    $("lbToggleSelectBtn").addEventListener("click", () => {
      const idx = state.activePhotoIdx;
      const tiles = document.querySelectorAll("#photoGrid .photo-tile");
      const tile = tiles[idx];
      if (state.selectedPhotos.has(idx)) {
        state.selectedPhotos.delete(idx);
        if (tile) { tile.classList.remove("selected"); tile.querySelector(".photo-check").textContent = ""; }
      } else {
        state.selectedPhotos.add(idx);
        if (tile) { tile.classList.add("selected"); tile.querySelector(".photo-check").textContent = "✓"; }
      }
      $("selectedPhotoCount").textContent = String(state.selectedPhotos.size);
      updateSummary();
      updateLightboxView();
    });

    // Touch swipe on preview card & fullscreen lightbox
    bindSwipe($("mediaFrame"), () => showPhotoAt(state.activePhotoIdx - 1), () => showPhotoAt(state.activePhotoIdx + 1));
    bindSwipe($("lbStage"), () => showPhotoAt(state.activePhotoIdx - 1), () => showPhotoAt(state.activePhotoIdx + 1));

    // Keyboard navigation (ArrowLeft / ArrowRight / Escape)
    document.addEventListener("keydown", (e) => {
      if (e.target.tagName === "INPUT" || e.target.tagName === "TEXTAREA") return;
      const photos = getPhotoItems();
      if (!photos.length) return;
      if (e.key === "Escape" && state.lightboxOpen) closePhotoLightbox();
      else if (e.key === "ArrowLeft" && (state.lightboxOpen || state.mode === "photo")) showPhotoAt(state.activePhotoIdx - 1);
      else if (e.key === "ArrowRight" && (state.lightboxOpen || state.mode === "photo")) showPhotoAt(state.activePhotoIdx + 1);
    });

    // Raw format filters
    $("rawFilterChips").addEventListener("click", (e) => {
      const chip = e.target.closest(".chip");
      if (!chip) return;
      state.rawFilter = chip.dataset.filter;
      $("rawFilterChips").querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c === chip));
      renderRawTable();
    });
    $("rawCustomId").addEventListener("input", updateSummary);

    $("downloadBtn").addEventListener("click", startDownload);
    $("cancelJobBtn").addEventListener("click", async () => {
      if (state.activeJobId) await fetch(`/api/jobs/${state.activeJobId}/cancel`, { method: "POST" });
    });
    $("clearQueueDoneBtn").addEventListener("click", () => {
      state.queue = state.queue.filter((q) => !["done", "error", "cancelled"].includes(q.status));
      renderQueueUI();
      if (state.queue.length === 0) $("progressCard").classList.add("hidden");
    });
    $("pageRefreshBtn").addEventListener("click", () => { window.location.reload(); });

    // Recent Downloads multi-select & Delete All
    $("selectHistoryBtn").addEventListener("click", () => {
      state.historySelectMode = !state.historySelectMode;
      if (!state.historySelectMode) state.selectedHistoryIds.clear();
      renderHistoryUI();
    });
    $("historySelAllBtn").addEventListener("click", () => {
      if (state.selectedHistoryIds.size === state.historyFiles.length) state.selectedHistoryIds.clear();
      else state.selectedHistoryIds = new Set(state.historyFiles.map((f) => f.id));
      renderHistoryUI();
    });
    $("historySelDoneBtn").addEventListener("click", () => {
      state.historySelectMode = false;
      state.selectedHistoryIds.clear();
      renderHistoryUI();
    });
    $("historyDeleteSelBtn").addEventListener("click", async () => {
      const ids = [...state.selectedHistoryIds];
      if (!ids.length) return;
      await fetch("/api/history", { method: "DELETE", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ ids }) });
      state.selectedHistoryIds.clear();
      state.historySelectMode = false;
      loadHistory();
      showToast(`Removed ${ids.length} item(s).`);
    });
    $("deleteAllHistoryBtn").addEventListener("click", async () => {
      if (!state.historyFiles.length) return;
      await fetch("/api/history", { method: "DELETE" });
      state.selectedHistoryIds.clear();
      state.historySelectMode = false;
      loadHistory();
      showToast("Cleared recent downloads.");
    });

    // Exact H:M:S Timestamp Picker Modal
    const openTimePicker = (target) => {
      if (!state.video) return;
      state.tpTarget = target;
      const cur = target === "start" ? (state.startSec || 0) : (state.endSec || state.duration || 0);
      $("tpModalTitle").textContent = target === "start" ? "Pick Start Time" : "Pick End Time";
      $("tpModalSub").textContent = state.duration > 0 ? `Range: 0:00 – ${formatTime(state.duration)}` : "Enter exact timestamp";
      $("tpHour").value = String(Math.floor(cur / 3600));
      $("tpMin").value = String(Math.floor((cur % 3600) / 60));
      $("tpSec").value = String(Math.floor(cur % 60));
      $("timePickerModal").classList.remove("hidden");
    };
    const setTpWheels = (sec) => {
      const s = Math.max(0, state.duration > 0 ? Math.min(state.duration, sec) : sec);
      $("tpHour").value = String(Math.floor(s / 3600));
      $("tpMin").value = String(Math.floor((s % 3600) / 60));
      $("tpSec").value = String(Math.floor(s % 60));
    };
    $("pickStartBtn").addEventListener("click", () => openTimePicker("start"));
    $("pickEndBtn").addEventListener("click", () => openTimePicker("end"));
    $("tpZeroBtn").addEventListener("click", () => setTpWheels(0));
    $("tpCurrentBtn").addEventListener("click", () => {
      const t = getCurrentPreviewTime();
      if (t !== null) setTpWheels(t);
    });
    $("tpEndBtn").addEventListener("click", () => setTpWheels(state.duration || 0));
    $("tpCancelBtn").addEventListener("click", () => $("timePickerModal").classList.add("hidden"));
    $("timePickerModal").addEventListener("click", (e) => {
      if (e.target === $("timePickerModal")) $("timePickerModal").classList.add("hidden");
    });
    $("tpApplyBtn").addEventListener("click", () => {
      const sec = (Number($("tpHour").value) || 0) * 3600 + (Number($("tpMin").value) || 0) * 60 + (Number($("tpSec").value) || 0);
      const clamped = state.duration > 0 ? Math.max(0, Math.min(state.duration, sec)) : Math.max(0, sec);
      if (state.tpTarget === "start") {
        state.startSec = clamped;
        if (state.duration > 0 && state.endSec <= state.startSec) state.endSec = state.duration;
      } else {
        state.endSec = Math.max(state.startSec + 1, clamped);
      }
      syncTrimUI();
      if (state.usingHtml5Preview) $("html5Preview").currentTime = clamped;
      else if (state.ytReady && state.ytPlayer) state.ytPlayer.seekTo(clamped, true);
      $("timePickerModal").classList.add("hidden");
    });

    // Settings & Logs Modals
    $("settingsBtn").addEventListener("click", () => {
      applyTheme(document.documentElement.getAttribute("data-theme") || "dark");
      $("setDefaultH264").checked = localStorage.getItem("clipfetch_default_h264") === "1";
      $("setAutoLoad").checked = state.autoLoadEnabled;
      $("setDesktopNotif").checked = state.desktopNotifEnabled;
      $("settingsModal").classList.remove("hidden");
    });
    $("closeSettingsModal").addEventListener("click", () => $("settingsModal").classList.add("hidden"));
    $("settingsModal").addEventListener("click", (e) => {
      if (e.target === $("settingsModal")) $("settingsModal").classList.add("hidden");
    });
    $("setThemeLight").addEventListener("click", () => applyTheme("light"));
    $("setThemeDark").addEventListener("click", () => applyTheme("dark"));
    $("setDefaultH264").addEventListener("change", (e) => {
      localStorage.setItem("clipfetch_default_h264", e.target.checked ? "1" : "0");
      $("compatibleMp4Toggle").checked = e.target.checked;
      updateSummary();
    });
    $("setAutoLoad").addEventListener("change", (e) => {
      state.autoLoadEnabled = e.target.checked;
      localStorage.setItem("clipfetch_auto_load", e.target.checked ? "1" : "0");
    });
    $("setDesktopNotif").addEventListener("change", async (e) => {
      state.desktopNotifEnabled = e.target.checked;
      localStorage.setItem("clipfetch_desktop_notif", e.target.checked ? "1" : "0");
      if (e.target.checked && "Notification" in window && Notification.permission === "default") {
        try { await Notification.requestPermission(); } catch {}
      }
    });
    $("setUpdateEngineBtn").addEventListener("click", async () => {
      showToast("Updating yt-dlp engine…");
      try {
        const res = await fetch("/api/update-engine", { method: "POST" });
        const d = await res.json();
        showToast(d.message || (d.ok ? "Updated!" : "Update unavailable"));
      } catch { showToast("Could not update engine."); }
    });
    $("setOpenCookiesBtn").addEventListener("click", () => {
      $("settingsModal").classList.add("hidden");
      $("cookiesBtn").click();
    });
    $("setOpenVpnBtn").addEventListener("click", () => {
      $("settingsModal").classList.add("hidden");
      openVpnModal();
    });
    $("setCheckUpdateBtn").addEventListener("click", () => checkForAppUpdate(false));

    // VPN & Network Control Modal
    $("vpnBtn").addEventListener("click", openVpnModal);
    $("closeVpnModal").addEventListener("click", () => $("vpnModal").classList.add("hidden"));
    $("vpnModal").addEventListener("click", (e) => {
      if (e.target === $("vpnModal")) $("vpnModal").classList.add("hidden");
    });
    $("vpnRefreshIpBtn").addEventListener("click", loadVpnIpStatus);
    $("vpnTestSitesBtn").addEventListener("click", testAllSites);
    $("vpnAddProxyBtn").addEventListener("click", async () => {
      const label = $("vpnProxyLabel").value.trim();
      const url = $("vpnProxyUrl").value.trim();
      if (!label || !url) { showToast("Enter both a label and proxy URL."); return; }
      try {
        const res = await fetch("/api/network/proxies", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ label, url }),
        });
        const data = await res.json();
        if (!res.ok) throw new Error(data.detail || "Could not save proxy.");
        $("vpnProxyLabel").value = "";
        $("vpnProxyUrl").value = "";
        updateVpnTopIndicator(data.active_proxy || "");
        renderProxyProfiles(data.active_proxy || "", data.profiles || []);
        loadVpnIpStatus();
        showToast(`Saved & activated ${label}`);
      } catch (err) { showToast(err.message); }
    });

    // Multi-story carousel actions
    $("storySelectAllBtn").addEventListener("click", () => {
      const items = (state.video && state.video.story_items) || [];
      items.forEach((_, idx) => state.selectedStories.add(idx));
      renderStorySelector(items);
    });
    $("storySelectNoneBtn").addEventListener("click", () => {
      state.selectedStories.clear();
      renderStorySelector((state.video && state.video.story_items) || []);
    });
    $("storyRawToggleBtn").addEventListener("click", () => {
      setActiveMode(state.mode === "raw" ? "video" : "raw");
      if (state.mode === "raw") renderRawTable();
      $("storyRawToggleBtn").textContent = state.mode === "raw" ? "Hide Raw" : "Raw Formats";
    });
    $("storyDownloadBtn").addEventListener("click", queueSelectedStories);

    // App Update Modal
    $("closeAppUpdateModal").addEventListener("click", () => $("appUpdateModal").classList.add("hidden"));
    $("appUpdateLaterBtn").addEventListener("click", () => $("appUpdateModal").classList.add("hidden"));
    $("appUpdateModal").addEventListener("click", (e) => {
      if (e.target === $("appUpdateModal")) $("appUpdateModal").classList.add("hidden");
    });

    // Missing Media Tools Modal (FFmpeg + Deno)
    $("pillFfmpeg").style.cursor = "pointer";
    $("pillJs").style.cursor = "pointer";
    $("pillFfmpeg").addEventListener("click", () => openMissingToolsModal(state.lastHealth));
    $("pillJs").addEventListener("click", () => openMissingToolsModal(state.lastHealth));
    $("setInstallToolsBtn").addEventListener("click", async () => {
      $("settingsModal").classList.add("hidden");
      await checkHealth();
      openMissingToolsModal(state.lastHealth);
    });
    $("closeMissingToolsModal").addEventListener("click", () => $("missingToolsModal").classList.add("hidden"));
    $("toolsLaterBtn").addEventListener("click", () => $("missingToolsModal").classList.add("hidden"));
    $("missingToolsModal").addEventListener("click", (e) => {
      if (e.target === $("missingToolsModal") && !$("toolsInstallBtn").disabled) {
        $("missingToolsModal").classList.add("hidden");
      }
    });
    $("toolsInstallBtn").addEventListener("click", startToolsInstall);
    $("setViewLogsBtn").addEventListener("click", async () => {
      $("logsModal").classList.remove("hidden");
      $("logsBody").textContent = "Loading logs…";
      try {
        const res = await fetch("/api/logs");
        const d = await res.json();
        $("logsBody").textContent = d.logs || "No logs recorded yet.";
      } catch { $("logsBody").textContent = "Could not load logs."; }
    });
    $("closeLogsModal").addEventListener("click", () => $("logsModal").classList.add("hidden"));
    $("logsModal").addEventListener("click", (e) => {
      if (e.target === $("logsModal")) $("logsModal").classList.add("hidden");
    });
    $("copyLogsBtn").addEventListener("click", async () => {
      try { await navigator.clipboard.writeText($("logsBody").textContent); showToast("Logs copied."); }
      catch { showToast("Select and copy manually."); }
    });
    $("clearLogsBtn").addEventListener("click", async () => {
      await fetch("/api/logs", { method: "DELETE" });
      $("logsBody").textContent = "No logs recorded yet.";
      showToast("Logs cleared.");
    });

    // Cookies modal
    $("cookiesBtn").addEventListener("click", async () => {
      $("cookiesModal").classList.remove("hidden");
      try {
        const res = await fetch("/api/cookies/status");
        const st = await res.json();
        updateCookieButton(st.mode || "none");
        const pl = st.platforms || {};
        const badgeEl = $("cookiePlatformsStatus");
        if (badgeEl) {
          badgeEl.textContent = `IG: ${pl.ig ? "✓" : "Off"} · FB: ${pl.fb ? "✓" : "Off"} · YT: ${pl.yt ? "✓" : "Off"} · Snap: ${pl.snap ? "✓" : "Off"}`;
        }
      } catch {}
    });
    $("closeCookiesModal").addEventListener("click", () => $("cookiesModal").classList.add("hidden"));
    $("cookiesModal").addEventListener("click", (e) => {
      if (e.target === $("cookiesModal")) $("cookiesModal").classList.add("hidden");
    });
    $("cookieModeChips").addEventListener("click", (e) => {
      const chip = e.target.closest(".chip");
      if (!chip) return;
      updateCookieButton(chip.dataset.cmode);
    });
    $("cookieFileInput").addEventListener("change", async (e) => {
      const file = e.target.files[0];
      if (!file) return;
      $("cookieTextInput").value = await file.text();
    });
    $("saveCookiesBtn").addEventListener("click", async () => {
      try {
        const res = await fetch("/api/cookies", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            mode: state.cookieMode,
            content: state.cookieMode === "file" ? $("cookieTextInput").value : null,
          }),
        });
        const data = await res.json();
        if (!res.ok) throw new Error(data.detail || "Could not save cookies.");
        updateCookieButton(data.mode);
        $("cookiesModal").classList.add("hidden");
        showToast("Cookie settings saved.");
      } catch (err) {
        showToast(err.message);
      }
    });
    $("clearCookiesBtn").addEventListener("click", async () => {
      await fetch("/api/cookies", { method: "DELETE" });
      $("cookieTextInput").value = "";
      updateCookieButton("none");
      showToast("Cookies cleared.");
    });
  }

  function renderStorySelector(items) {
    const sec = $("storySelectorSection");
    const strip = $("storyStrip");
    if (!sec || !strip) return;
    if (!items || items.length <= 1) {
      sec.classList.add("hidden");
      strip.innerHTML = "";
      return;
    }
    sec.classList.remove("hidden");
    strip.innerHTML = "";
    const selCount = state.selectedStories.size;
    const vidCnt = items.filter((x) => x.is_video).length;
    const phoCnt = items.length - vidCnt;
    const hasTs = items.some((x) => (x.timestamp_sec || 0) > 0);
    const plat = state.video && state.video.platform;
    $("storyCountLabel").textContent = selCount > 0
      ? `${selCount} OF ${items.length} SELECTED`
      : (plat === "snapchat" && hasTs
        ? `SNAPCHAT 24H STORIES (${items.length} · OLDEST → NEWEST)`
        : (vidCnt && phoCnt
          ? `CAROUSEL (${vidCnt} VID · ${phoCnt} PHOTO)`
          : `STORY (${vidCnt} VID · ${phoCnt} PHOTO)`));
    $("storyDownloadBtn").textContent = selCount > 0
      ? `Download Selected (${selCount})`
      : `Download All (${items.length})`;
    $("storyRawToggleBtn").textContent = state.mode === "raw" ? "Hide Raw" : "Raw Formats";

    const nowSec = Math.floor(Date.now() / 1000);
    items.forEach((si, idx) => {
      const ts = si.timestamp_sec || 0;
      let ageTxt = "";
      if (ts > 0) {
        const diffMin = Math.max(0, Math.floor((nowSec - ts) / 60));
        ageTxt = diffMin < 1 ? " · now" : (diffMin < 60 ? ` · ${diffMin}m` : ` · ${Math.floor(diffMin / 60)}h`);
      }
      const card = document.createElement("div");
      card.className = `story-card${state.selectedStories.has(idx) ? " selected" : ""}`;
      card.innerHTML = `
        <img src="${si.thumbnail || ""}" alt="Story ${idx + 1}" />
        <span class="st-check">${state.selectedStories.has(idx) ? "✓" : ""}</span>
        <span class="st-badge">${idx + 1} · ${si.is_video ? "▶ MP4" : "PHOTO"}</span>
        <div class="st-size mono">${si.filesize ? formatBytes(si.filesize) : (si.is_video ? "MP4" : "JPG")}${ageTxt}</div>
      `;
      card.addEventListener("click", () => {
        if (state.selectedStories.has(idx)) state.selectedStories.delete(idx);
        else state.selectedStories.add(idx);
        renderStorySelector(items);
      });
      strip.appendChild(card);
    });
  }

  function queueSelectedStories() {
    if (!state.video) return;
    const items = state.video.story_items || [];
    if (!items.length) return;
    const chosen = state.selectedStories.size > 0
      ? Array.from(state.selectedStories).sort((a, b) => a - b)
      : items.map((_, i) => i);
    const stemBase = (state.video.title || "Story").replace(/\s*\(\d+\s+items\)$/, "");
    chosen.forEach((idx) => {
      const si = items[idx];
      if (!si || !si.url) return;
      const isMutedVid = si.is_video && si.has_audio === false;
      state.queue.push({
        id: `q_${Date.now()}_${idx}_${Math.random().toString(36).slice(2, 5)}`,
        title: `${stemBase} ${idx + 1}`,
        summary: `Item ${idx + 1}/${items.length} · ${isMutedVid ? "MP4 (No audio)" : (si.is_video ? "Video+Audio MP4" : "Original Photo")}`,
        payload: {
          url: state.video.url,
          mode: "raw",
          output_format: si.ext || (si.is_video ? "mp4" : "jpg"),
          raw_format_id: `story-${idx + 1}`,
          direct_url: si.url,
          audio_url: si.is_video ? (si.audio_url || null) : null,
          item_index: idx + 1,
          title_hint: `${stemBase} ${idx + 1}`,
        },
        status: "queued",
        detail: "",
        jobId: null,
      });
    });
    $("progressCard").classList.remove("hidden");
    renderQueueUI();
    showToast(`Queued ${chosen.length} story item(s)!`);
    if (!state.isQueueRunning) processNextQueueItem();
  }

  async function openVpnModal() {
    $("vpnModal").classList.remove("hidden");
    loadVpnIpStatus();
    try {
      const res = await fetch("/api/network/proxies");
      const data = await res.json();
      updateVpnTopIndicator(data.active_proxy || "");
      renderProxyProfiles(data.active_proxy || "", data.profiles || []);
    } catch {}
  }

  async function loadVpnIpStatus() {
    $("vpnCountryText").textContent = "Checking IP & country…";
    $("vpnIpDetails").textContent = "Contacting ipwho.is…";
    try {
      const res = await fetch("/api/network/status");
      const d = await res.json();
      const badge = $("vpnStatusBadge");
      if (d.active_proxy) {
        badge.textContent = "● PROXY ACTIVE";
        badge.style.color = "#f59e0b";
      } else {
        badge.textContent = "DIRECT";
        badge.style.color = "";
      }
      if (d.ok) {
        $("vpnCountryText").textContent = `${d.flag || "🌐"}  ${d.country || "Unknown"}`;
        $("vpnIpDetails").textContent = `IP: ${d.ip}${d.city ? ` · ${d.city}` : ""}${d.isp ? ` · ${d.isp}` : ""}`;
      } else {
        $("vpnCountryText").textContent = "Could not detect IP";
        $("vpnIpDetails").textContent = "Check your internet or proxy URL.";
      }
    } catch {
      $("vpnCountryText").textContent = "Network check failed";
      $("vpnIpDetails").textContent = "Try again.";
    }
  }

  function renderProxyProfiles(activeProxy, profiles) {
    const list = $("vpnProxyList");
    list.innerHTML = "";
    const direct = document.createElement("div");
    direct.className = `vpn-proxy-row${!activeProxy ? " active" : ""}`;
    direct.innerHTML = `<div><strong>${!activeProxy ? "✓ " : ""}Direct (Normal Internet / PC VPN)</strong></div>`;
    direct.addEventListener("click", async () => {
      await fetch("/api/network/proxy-active", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ url: "" }),
      });
      updateVpnTopIndicator("");
      renderProxyProfiles("", profiles);
      loadVpnIpStatus();
    });
    list.appendChild(direct);

    profiles.forEach((pf, idx) => {
      const isAct = activeProxy === pf.url;
      const row = document.createElement("div");
      row.className = `vpn-proxy-row${isAct ? " active" : ""}`;
      row.innerHTML = `<div><strong>${isAct ? "✓ " : ""}${pf.label}</strong><small class="mono">${pf.url}</small></div>`;
      const del = document.createElement("button");
      del.type = "button";
      del.className = "btn btn-ghost btn-sm danger-link";
      del.textContent = "✕";
      del.addEventListener("click", async (ev) => {
        ev.stopPropagation();
        const r = await fetch(`/api/network/proxies?index=${idx}`, { method: "DELETE" });
        const d = await r.json();
        updateVpnTopIndicator(d.active_proxy || "");
        renderProxyProfiles(d.active_proxy || "", d.profiles || []);
        loadVpnIpStatus();
      });
      row.addEventListener("click", async () => {
        await fetch("/api/network/proxy-active", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ url: pf.url }),
        });
        updateVpnTopIndicator(pf.url);
        renderProxyProfiles(pf.url, profiles);
        loadVpnIpStatus();
      });
      row.appendChild(del);
      list.appendChild(row);
    });
  }

  async function testAllSites() {
    const btn = $("vpnTestSitesBtn");
    const box = $("vpnSitesList");
    btn.disabled = true;
    btn.textContent = "Testing…";
    box.classList.remove("hidden");
    box.innerHTML = `<div class="vpn-site-row"><span>Checking all 7 platforms…</span></div>`;
    try {
      const res = await fetch("/api/network/test-sites");
      const data = await res.json();
      box.innerHTML = "";
      (data.results || []).forEach((it) => {
        const cls = it.ok ? "vpn-site-ok" : (it.blocked ? "vpn-site-warn" : "vpn-site-err");
        const label = it.ok ? `✓ HTTP ${it.status} · ${it.ms}ms` : (it.blocked ? `⚠ Blocked (${it.status})` : "✕ Unreachable");
        const row = document.createElement("div");
        row.className = "vpn-site-row";
        row.innerHTML = `<strong>${it.name}</strong><span class="${cls} mono">${label}</span>`;
        box.appendChild(row);
      });
    } catch {
      box.innerHTML = `<div class="vpn-site-row"><span class="vpn-site-err">Failed to run site checks.</span></div>`;
    } finally {
      btn.disabled = false;
      btn.textContent = "Test All Sites";
    }
  }

  function openMissingToolsModal(health) {
    const h = health || state.lastHealth || {};
    const hasFf = Boolean(h.ffmpeg && h.ffprobe);
    const hasJs = Boolean(h.js_runtime);
    const ffBadge = $("toolBadgeFfmpeg");
    const dnBadge = $("toolBadgeDeno");
    ffBadge.className = `status-badge ${hasFf ? "done" : "error"}`;
    ffBadge.textContent = hasFf ? "Installed" : "Missing";
    dnBadge.className = `status-badge ${hasJs ? "done" : "error"}`;
    dnBadge.textContent = hasJs ? `Installed (${h.js_runtime})` : "Missing";
    $("toolsErrorText").classList.add("hidden");
    $("toolsErrorText").textContent = "";
    if (!_toolsPollTimer) {
      $("toolsProgressBox").classList.add("hidden");
    }
    const btn = $("toolsInstallBtn");
    if (hasFf && hasJs) {
      btn.classList.add("hidden");
      $("toolsLaterBtn").textContent = "Close";
      $("missingToolsTitle").textContent = "Media Tools Ready";
    } else if (h.is_windows === false) {
      btn.classList.add("hidden");
      $("toolsLaterBtn").textContent = "Close";
      $("missingToolsTitle").textContent = "Required Media Tools Missing";
      $("toolsErrorText").textContent = "Install ffmpeg and deno using your OS package manager (brew / apt).";
      $("toolsErrorText").classList.remove("hidden");
    } else {
      btn.classList.remove("hidden");
      btn.disabled = false;
      const missingLabels = [];
      if (!hasFf) missingLabels.push("FFmpeg");
      if (!hasJs) missingLabels.push("Deno");
      btn.textContent = `Download & Install ${missingLabels.join(" + ")}`;
      $("toolsLaterBtn").textContent = "Later";
      $("missingToolsTitle").textContent = "Required Media Tools Missing";
    }
    $("missingToolsModal").classList.remove("hidden");
  }

  let _toolsPollTimer = null;
  async function startToolsInstall() {
    const h = state.lastHealth || {};
    const wantFf = !(h.ffmpeg && h.ffprobe);
    const wantDeno = !h.js_runtime;
    const btn = $("toolsInstallBtn");
    const errEl = $("toolsErrorText");
    errEl.classList.add("hidden");
    btn.disabled = true;
    btn.textContent = "Installing…";
    $("toolsProgressBox").classList.remove("hidden");
    $("toolsStageText").textContent = "Starting fast parallel GitHub CDN download…";
    $("toolsProgressFill").style.width = "2%";
    $("toolsProgressDetail").textContent = "";

    try {
      const resp = await fetch("/api/tools/install", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ffmpeg: wantFf, deno: wantDeno }),
      });
      const data = await resp.json();
      if (!data.ok) {
        throw new Error(data.error || "Could not start installer.");
      }
      if (data.already_installed) {
        await checkHealth();
        openMissingToolsModal(state.lastHealth);
        return;
      }
      if (_toolsPollTimer) clearInterval(_toolsPollTimer);
      _toolsPollTimer = setInterval(async () => {
        try {
          const sResp = await fetch("/api/tools/install/status");
          const st = await sResp.json();
          $("toolsStageText").textContent = st.stage || "Working…";
          $("toolsProgressFill").style.width = `${Math.max(0, Math.min(100, st.percent || 0))}%`;
          $("toolsProgressDetail").textContent = st.detail || "";
          if (!st.running && st.done) {
            clearInterval(_toolsPollTimer);
            _toolsPollTimer = null;
            await checkHealth();
            if (st.error) {
              errEl.textContent = st.error;
              errEl.classList.remove("hidden");
              btn.disabled = false;
              btn.textContent = "Retry Install";
            } else {
              showToast("FFmpeg & Deno installed! Ready to download.");
              setTimeout(() => {
                $("missingToolsModal").classList.add("hidden");
              }, 800);
            }
          }
        } catch {}
      }, 300);
    } catch (exc) {
      errEl.textContent = exc.message || "Download failed.";
      errEl.classList.remove("hidden");
      btn.disabled = false;
      btn.textContent = "Retry Install";
    }
  }

  async function checkForAppUpdate(silent = false) {
    if (!silent) showToast("Checking GitHub for updates…");
    try {
      const res = await fetch("/api/app-update");
      const d = await res.json();
      if (!d.ok) {
        if (!silent) showToast(d.error || "Could not reach GitHub Releases.");
        return;
      }
      if (!d.has_update) {
        if (!silent) showToast(`You're up to date (v${d.current_version})!`);
        return;
      }
      $("appUpdateVerText").textContent = `v${d.current_version} → v${d.latest_version}${d.asset_size ? ` · ${formatBytes(d.asset_size)}` : ""}`;
      $("appUpdateNotes").textContent = d.release_notes || "Bug fixes and improvements.";
      $("appUpdateDlBtn").href = d.asset_url || d.html_url;
      $("appUpdateDlBtn").textContent = d.asset_name ? `Download ${d.asset_name}` : "Open GitHub Releases";
      $("appUpdateModal").classList.remove("hidden");
    } catch {
      if (!silent) showToast("Could not check for updates.");
    }
  }

  initTheme();
  initEvents();
  checkHealth();
  loadHistory();
  setTimeout(() => checkForAppUpdate(true), 4000);
})();
