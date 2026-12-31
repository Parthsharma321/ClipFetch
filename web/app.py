from __future__ import annotations

import asyncio
import json
import mimetypes
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import uuid
import zipfile
from collections import deque
from dataclasses import dataclass, field
from io import BytesIO
from pathlib import Path
from typing import Any, Literal, Optional
from urllib.parse import parse_qs, quote, urlparse

import requests
from fastapi import BackgroundTasks, FastAPI, HTTPException, Query, Request
from fastapi.responses import FileResponse, HTMLResponse, Response, StreamingResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

if getattr(sys, "frozen", False):
    RESOURCE_DIR = Path(getattr(sys, "_MEIPASS", Path(sys.executable).resolve().parent))
    EXE_DIR = Path(sys.executable).resolve().parent
    if os.name == "nt":
        DATA_DIR = Path(os.environ.get("LOCALAPPDATA") or Path.home()) / "ClipFetch"
    else:
        DATA_DIR = Path(os.environ.get("XDG_DATA_HOME") or (Path.home() / ".local" / "share")) / "ClipFetch"
else:
    RESOURCE_DIR = Path(__file__).resolve().parent
    EXE_DIR = RESOURCE_DIR
    if RESOURCE_DIR.name == "web" and (RESOURCE_DIR.parent / "README.md").exists():
        DATA_DIR = RESOURCE_DIR.parent
    else:
        DATA_DIR = RESOURCE_DIR

BASE_DIR = RESOURCE_DIR
STATIC_DIR = RESOURCE_DIR / "static"
TEMP_DIR = DATA_DIR / ".tmp"
READY_DIR = TEMP_DIR / "ready"
AUTH_DIR = DATA_DIR / ".auth"
COOKIES_FILE = AUTH_DIR / "cookies.txt"
SETTINGS_FILE = AUTH_DIR / "settings.json"

TEMP_DIR.mkdir(parents=True, exist_ok=True)
READY_DIR.mkdir(parents=True, exist_ok=True)
AUTH_DIR.mkdir(parents=True, exist_ok=True)

READY_FILE_TTL_SECONDS = 300  # auto-clean temp files after 5 minutes if never fetched

APP_VERSION = "3.1.1"

PLATFORM_HOSTS: dict[str, set[str]] = {
    "youtube": {
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com",
        "youtu.be",
    },
    "instagram": {
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com",
    },
    "facebook": {
        "facebook.com",
        "www.facebook.com",
        "m.facebook.com",
        "web.facebook.com",
        "fb.watch",
        "www.fb.watch",
    },
    "twitter": {
        "twitter.com",
        "www.twitter.com",
        "mobile.twitter.com",
        "x.com",
        "www.x.com",
        "mobile.x.com",
        "fxtwitter.com",
        "www.fxtwitter.com",
        "vxtwitter.com",
        "www.vxtwitter.com",
    },
    "spotify": {
        "open.spotify.com",
        "spotify.com",
        "www.spotify.com",
        "spotify.link",
    },
    "snapchat": {
        "snapchat.com",
        "www.snapchat.com",
        "story.snapchat.com",
        "web.snapchat.com",
    },
    "tiktok": {
        "tiktok.com",
        "www.tiktok.com",
        "m.tiktok.com",
        "vm.tiktok.com",
        "vt.tiktok.com",
    },
}

ALL_ALLOWED_HOSTS: set[str] = set().union(*PLATFORM_HOSTS.values())

MEDIA_CDN_SUFFIXES = (
    "ytimg.com",
    "googlevideo.com",
    "ggpht.com",
    "googleusercontent.com",
    "cdninstagram.com",
    "instagram.com",
    "fbcdn.net",
    "fbsbx.com",
    "twimg.com",
    "twitter.com",
    "x.com",
    "spotifycdn.com",
    "scdn.co",
    "sc-cdn.net",
    "snapchat.com",
    "tiktokcdn.com",
    "tiktokcdn-us.com",
    "tikwm.com",
    "byteoversea.com",
    "ibytedtos.com",
    "tiktokv.com",
)

VIDEO_FORMATS = {"mp4", "mkv", "webm", "mov", "avi", "gif"}
AUDIO_FORMATS = {"mp3", "m4a", "wav", "flac", "ogg", "opus", "aac"}
IMAGE_FORMATS = {"original", "jpg", "png", "webp", "bmp", "tiff"}

VALID_VIDEO_QUALITIES = {"best", "2160", "1440", "1080", "720", "480", "360", "240", "144"}
VALID_AUDIO_BITRATES = {"source", "320", "256", "192", "128", "96", "48"}
VALID_COOKIE_MODES = {"none", "file", "firefox", "chrome", "edge", "brave"}

BROWSER_UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
)

MIME_TYPES = {
    ".mp4": "video/mp4",
    ".mkv": "video/x-matroska",
    ".webm": "video/webm",
    ".mov": "video/quicktime",
    ".avi": "video/x-msvideo",
    ".gif": "image/gif",
    ".mp3": "audio/mpeg",
    ".m4a": "audio/mp4",
    ".wav": "audio/wav",
    ".flac": "audio/flac",
    ".ogg": "audio/ogg",
    ".opus": "audio/opus",
    ".aac": "audio/aac",
    ".jpg": "image/jpeg",
    ".jpeg": "image/jpeg",
    ".png": "image/png",
    ".webp": "image/webp",
    ".bmp": "image/bmp",
    ".tiff": "image/tiff",
    ".tif": "image/tiff",
    ".zip": "application/zip",
}


def _discover_extra_bin_dirs() -> list[Path]:
    dirs: list[Path] = []
    # Check portable bin/ folder right beside ClipFetch.exe / app.py first
    portable_bin = EXE_DIR / "bin"
    if portable_bin.is_dir():
        dirs.append(portable_bin)
    # Fallback user-writable bin/ (e.g. if installed in Program Files without admin rights)
    data_bin = DATA_DIR / "bin"
    if data_bin != portable_bin and data_bin.is_dir():
        dirs.append(data_bin)
    if EXE_DIR not in dirs and getattr(sys, "frozen", False):
        dirs.append(EXE_DIR)
    local_app_data = os.environ.get("LOCALAPPDATA")
    if local_app_data:
        winget_links = Path(local_app_data) / "Microsoft" / "WinGet" / "Links"
        if winget_links.is_dir():
            dirs.append(winget_links)
        winget_pkgs = Path(local_app_data) / "Microsoft" / "WinGet" / "Packages"
        if winget_pkgs.is_dir():
            for exe_name in ("ffmpeg.exe", "ffprobe.exe", "deno.exe"):
                for match in winget_pkgs.rglob(exe_name):
                    if match.parent not in dirs:
                        dirs.append(match.parent)
    user_profile = os.environ.get("USERPROFILE")
    if user_profile:
        deno_bin = Path(user_profile) / ".deno" / "bin"
        if deno_bin.is_dir() and deno_bin not in dirs:
            dirs.append(deno_bin)
    shutter_lib = Path(os.environ.get("ProgramFiles", r"C:\Program Files")) / "Shutter Encoder" / "app" / "Library"
    if shutter_lib.is_dir() and shutter_lib not in dirs:
        dirs.append(shutter_lib)
    return dirs


def _bootstrap_path() -> None:
    extra_dirs = _discover_extra_bin_dirs()
    current_path = os.environ.get("PATH", "")
    parts = [p for p in current_path.split(os.pathsep) if p]
    existing = {os.path.normcase(os.path.normpath(p)) for p in parts}
    prepended: list[str] = []
    for d in extra_dirs:
        norm = os.path.normcase(os.path.normpath(str(d)))
        if norm not in existing:
            prepended.append(str(d))
            existing.add(norm)
    if prepended:
        os.environ["PATH"] = os.pathsep.join(prepended + parts)


def _install_no_window_patch() -> None:
    """Ensure child processes (ffmpeg, ffprobe, deno, yt-dlp) never flash console windows on Windows."""
    if os.name != "nt":
        return
    create_no_window = getattr(subprocess, "CREATE_NO_WINDOW", 0x08000000)
    create_new_console = getattr(subprocess, "CREATE_NEW_CONSOLE", 0x00000010)
    if getattr(subprocess.Popen, "_clipfetch_patched", False):
        return
    orig_init = subprocess.Popen.__init__

    def _patched_init(self, *args, **kwargs):
        flags = kwargs.get("creationflags", 0) or 0
        if not (flags & create_new_console):
            kwargs["creationflags"] = flags | create_no_window
            if kwargs.get("startupinfo") is None:
                si = subprocess.STARTUPINFO()
                si.dwFlags |= subprocess.STARTF_USESHOWWINDOW
                si.wShowWindow = 0  # SW_HIDE
                kwargs["startupinfo"] = si
        return orig_init(self, *args, **kwargs)

    subprocess.Popen.__init__ = _patched_init  # type: ignore[method-assign]
    subprocess.Popen._clipfetch_patched = True  # type: ignore[attr-defined]


_install_no_window_patch()
_bootstrap_path()


def _find_binary(name: str) -> Optional[str]:
    found = shutil.which(name)
    if found:
        return found
    for d in _discover_extra_bin_dirs():
        candidate = d / (f"{name}.exe" if os.name == "nt" else name)
        if candidate.is_file():
            return str(candidate)
    return None


def _get_version(binary_path: Optional[str], args: list[str]) -> Optional[str]:
    if not binary_path:
        return None
    try:
        res = subprocess.run(
            [binary_path, *args],
            capture_output=True,
            text=True,
            timeout=5,
            check=False,
        )
        out = (res.stdout or res.stderr or "").strip()
        return out.splitlines()[0][:120] if out else None
    except Exception:
        return None


def _load_settings() -> dict[str, Any]:
    try:
        if SETTINGS_FILE.is_file():
            data = json.loads(SETTINGS_FILE.read_text(encoding="utf-8"))
            if isinstance(data, dict):
                return data
    except Exception:
        pass
    return {}


def _save_settings(data: dict[str, Any]) -> None:
    SETTINGS_FILE.write_text(json.dumps(data, indent=2), encoding="utf-8")


def _load_cookie_mode() -> str:
    mode = str(_load_settings().get("cookie_mode", "none")).lower()
    return mode if mode in VALID_COOKIE_MODES else "none"


def _save_cookie_mode(mode: str) -> None:
    data = _load_settings()
    data["cookie_mode"] = mode
    _save_settings(data)


def _get_active_proxy() -> str:
    return str(_load_settings().get("proxy", "") or "").strip()


def _set_active_proxy(proxy_url: str) -> None:
    data = _load_settings()
    data["proxy"] = proxy_url.strip()
    _save_settings(data)


def _load_proxy_profiles() -> list[dict[str, str]]:
    raw = _load_settings().get("proxy_profiles", [])
    out: list[dict[str, str]] = []
    if isinstance(raw, list):
        for item in raw:
            if isinstance(item, dict):
                lbl = str(item.get("label", "")).strip()
                url = str(item.get("url", "")).strip()
                if lbl and url:
                    out.append({"label": lbl, "url": url})
    return out


def _save_proxy_profiles(profiles: list[dict[str, str]]) -> None:
    data = _load_settings()
    data["proxy_profiles"] = profiles
    _save_settings(data)


def _build_requests_proxies(for_url: str = "", force: bool = False) -> Optional[dict[str, str]]:
    p = _get_active_proxy()
    if not p:
        return None
    low = for_url.lower()
    if force or any(k in low for k in ("snapchat.com", "sc-cdn.net", "tiktok.com", "tikwm.com", "tiktokcdn", "tiktokv.com", "ipwho.is")):
        return {"http": p, "https": p}
    return None


def _cookie_platforms_status() -> dict[str, bool]:
    out = {"ig": False, "fb": False, "yt": False, "snap": False}
    if not COOKIES_FILE.is_file():
        return out
    try:
        txt = COOKIES_FILE.read_text(encoding="utf-8", errors="ignore")
        for line in txt.splitlines():
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            parts = line.split("\t")
            if len(parts) < 7:
                continue
            dom, name, val = parts[0].lower(), parts[5], parts[6]
            if not val:
                continue
            if "instagram.com" in dom and name == "sessionid":
                out["ig"] = True
            elif "facebook.com" in dom and name in {"c_user", "xs"}:
                out["fb"] = True
            elif ("youtube.com" in dom or "google.com" in dom) and name in {"LOGIN_INFO", "SAPISID", "__Secure-3PSID"}:
                out["yt"] = True
            elif "snapchat.com" in dom and name in {"__Host-sc-a-session", "sc-a-session", "sc-a-nonce", "sc_at", "session"}:
                out["snap"] = True
    except Exception:
        pass
    return out


def _get_cookie_header_for(domain_suffix: str) -> str:
    if not COOKIES_FILE.is_file():
        return ""
    key = domain_suffix.lstrip(".").lower()
    pairs: list[str] = []
    try:
        for line in COOKIES_FILE.read_text(encoding="utf-8", errors="ignore").splitlines():
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            parts = line.split("\t")
            if len(parts) < 7:
                continue
            d = parts[0].lstrip(".").lower()
            if d == key or d.endswith("." + key):
                pairs.append(f"{parts[5]}={parts[6]}")
    except Exception:
        pass
    return "; ".join(pairs)


def _country_flag(cc: str) -> str:
    code = (cc or "").strip().upper()
    if len(code) != 2 or not code.isalpha():
        return "🌐"
    return chr(0x1F1E6 + ord(code[0]) - ord("A")) + chr(0x1F1E6 + ord(code[1]) - ord("A"))


def _detect_platform(url: str) -> Optional[str]:
    host = (urlparse(url).hostname or "").lower()
    for platform, hosts in PLATFORM_HOSTS.items():
        if host in hosts:
            return platform
    return None


def _validate_media_url(raw_url: str) -> tuple[str, str]:
    url = raw_url.strip()
    if not url:
        raise HTTPException(status_code=400, detail="Please enter a URL.")
    if not re.match(r"^https?://", url, re.IGNORECASE):
        url = "https://" + url
    parsed = urlparse(url)
    if parsed.scheme not in {"http", "https"}:
        raise HTTPException(status_code=400, detail="Only http/https URLs are allowed.")
    host = (parsed.hostname or "").lower()
    if host not in ALL_ALLOWED_HOSTS:
        raise HTTPException(
            status_code=400,
            detail="Supported links: YouTube, Instagram, Facebook, X (Twitter), Spotify, Snapchat, and TikTok.",
        )
    platform = _detect_platform(url) or "youtube"
    # Normalize fxtwitter/vxtwitter to x.com for yt-dlp
    if platform == "twitter" and host in {"fxtwitter.com", "www.fxtwitter.com", "vxtwitter.com", "www.vxtwitter.com"}:
        url = url.replace(parsed.netloc, "x.com", 1)
    return url, platform


def _is_allowed_media_cdn(url: str) -> bool:
    try:
        parsed = urlparse(url)
        if parsed.scheme not in {"http", "https"}:
            return False
        host = (parsed.hostname or "").lower()
        return any(host == suffix or host.endswith("." + suffix) for suffix in MEDIA_CDN_SUFFIXES)
    except Exception:
        return False


def _extract_video_id(url: str) -> Optional[str]:
    parsed = urlparse(url)
    host = (parsed.hostname or "").lower()
    if host == "youtu.be":
        vid = parsed.path.strip("/").split("/")[0]
        return vid or None
    if parsed.path.startswith("/shorts/") or parsed.path.startswith("/embed/") or parsed.path.startswith("/live/"):
        parts = [p for p in parsed.path.split("/") if p]
        if len(parts) >= 2:
            return parts[1]
    qs = parse_qs(parsed.query)
    if "v" in qs and qs["v"]:
        return qs["v"][0]
    return None


def _extract_tweet_id(url: str) -> Optional[str]:
    m = re.search(r"/status(?:es)?/(\d+)", url)
    return m.group(1) if m else None


def _parse_timestamp(value: Optional[str | float | int]) -> Optional[float]:
    if value is None:
        return None
    if isinstance(value, (int, float)):
        if value < 0 or value != value:
            raise HTTPException(status_code=400, detail="Timestamps must be non-negative numbers.")
        return float(value)
    text = value.strip()
    if not text:
        return None
    if not re.fullmatch(r"\d+(?::\d{1,2}){0,2}(?:\.\d{1,3})?", text):
        raise HTTPException(
            status_code=400,
            detail=f"Invalid timestamp '{text}'. Use SS, MM:SS, or HH:MM:SS (optional .ms).",
        )
    parts = text.split(":")
    try:
        if len(parts) == 1:
            return float(parts[0])
        if len(parts) == 2:
            mins = int(parts[0])
            secs = float(parts[1])
            if secs >= 60:
                raise HTTPException(status_code=400, detail=f"Seconds must be < 60 in '{text}'.")
            return mins * 60 + secs
        if len(parts) == 3:
            hours = int(parts[0])
            mins = int(parts[1])
            secs = float(parts[2])
            if mins >= 60 or secs >= 60:
                raise HTTPException(status_code=400, detail=f"Minutes and seconds must be < 60 in '{text}'.")
            return hours * 3600 + mins * 60 + secs
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=f"Invalid timestamp '{text}'.") from exc
    return None


def _format_ts_file(seconds: float) -> str:
    total = int(round(seconds))
    h, rem = divmod(total, 3600)
    m, s = divmod(rem, 60)
    if h > 0:
        return f"{h:02d}-{m:02d}-{s:02d}"
    return f"{m:02d}-{s:02d}"


def _format_ts_human(seconds: float) -> str:
    total = int(seconds)
    h, rem = divmod(total, 3600)
    m, s = divmod(rem, 60)
    if h > 0:
        return f"{h:d}:{m:02d}:{s:02d}"
    return f"{m:d}:{s:02d}"


def _sanitize_filename(name: str, max_len: int = 110) -> str:
    cleaned = re.sub(r'[<>:"/\\|?*\x00-\x1f]', "_", name)
    cleaned = re.sub(r"\s+", " ", cleaned).strip(" .")
    if not cleaned:
        cleaned = "media_download"
    return cleaned[:max_len].rstrip(" .")


def _unique_path(directory: Path, stem: str, ext: str) -> Path:
    ext = ext if ext.startswith(".") else f".{ext}"
    candidate = directory / f"{stem}{ext}"
    counter = 2
    while candidate.exists():
        candidate = directory / f"{stem} ({counter}){ext}"
        counter += 1
    return candidate


def _clean_media_title(raw_title: Optional[str], platform: str = "", channel: str = "") -> str:
    title = (raw_title or "").strip()
    # Remove Instagram/Facebook/X prefixes like "Video by username - ", "Video by username: ", "Video by username"
    cleaned = re.sub(
        r"^(?:video|reel|photo|post|clip)\s+by\s+[^:\-|\n]{1,60}(?:\s*[:\-|]\s*|\s*$)",
        "",
        title,
        flags=re.IGNORECASE,
    ).strip()
    # If removing prefix leaves nothing, use title without just "Video by ", else fallback
    if not cleaned:
        cleaned = re.sub(r"^(?:video|reel|photo|post|clip)\s+by\s+", "", title, flags=re.IGNORECASE).strip()
    if not cleaned:
        cleaned = (channel or f"{platform or 'media'}_download").strip()
    return _sanitize_filename(cleaned, max_len=95)


def _with_brand_suffix(stem: str) -> str:
    suffix = " By ClipFetch"
    cleaned = stem.strip(" .")
    if cleaned.lower().endswith(suffix.lower()):
        return cleaned
    return f"{cleaned}{suffix}"


def _cleanup_old_ready_files() -> None:
    now = time.time()
    try:
        for p in READY_DIR.iterdir():
            if p.is_file() and (now - p.stat().st_mtime) > READY_FILE_TTL_SECONDS:
                p.unlink(missing_ok=True)
    except Exception:
        pass


def _pick_preview_video_url(formats_raw: list[dict[str, Any]], info: dict[str, Any]) -> Optional[str]:
    """Pick the best preview URL that contains BOTH video AND audio."""
    def _is_dash_video_only(f: dict[str, Any]) -> bool:
        fid = str(f.get("format_id") or "").lower()
        note = str(f.get("format_note") or "").lower()
        return ("dash" in fid and "v" in fid) or "video only" in note

    # 1. Best muxed MP4 with explicit video + audio codecs (prefer <=1080p for fast smooth preview)
    muxed_mp4 = [
        f for f in formats_raw
        if f.get("url")
        and (f.get("ext") or "").lower() == "mp4"
        and f.get("vcodec") not in (None, "none")
        and f.get("acodec") not in (None, "none")
    ]
    if muxed_mp4:
        capped = [f for f in muxed_mp4 if (f.get("height") or 0) <= 1080]
        pool = capped or muxed_mp4
        best = max(pool, key=lambda x: (x.get("height") or 0, x.get("tbr") or 0))
        return _proxy_media(best["url"])

    # 2. Any other container with explicit video + audio codecs (webm/mov)
    muxed_any = [
        f for f in formats_raw
        if f.get("url")
        and (f.get("ext") or "").lower() in {"mp4", "webm", "mov", "m4v"}
        and f.get("vcodec") not in (None, "none")
        and f.get("acodec") not in (None, "none")
    ]
    if muxed_any:
        best = max(muxed_any, key=lambda x: (x.get("height") or 0, x.get("tbr") or 0))
        return _proxy_media(best["url"])

    # 3. Progressive MP4 (skip DASH video-only streams where acodec might be omitted)
    progressive = [
        f for f in formats_raw
        if f.get("url")
        and (f.get("ext") or "").lower() == "mp4"
        and f.get("acodec") != "none"
        and not _is_dash_video_only(f)
    ]
    if progressive:
        best = max(progressive, key=lambda x: (x.get("height") or 0, x.get("tbr") or 0))
        return _proxy_media(best["url"])

    # 4. Top-level direct URL if safe CDN
    top_url = info.get("url")
    if top_url and _is_allowed_media_cdn(top_url):
        return _proxy_media(top_url)

    return None


def _resolve_safe_ready_file(filepath: Path) -> Path:
    target = filepath.resolve()
    if target.parent != READY_DIR.resolve():
        raise HTTPException(status_code=400, detail="Invalid file path.")
    if not target.is_file():
        raise HTTPException(status_code=404, detail="File has already been downloaded or expired.")
    return target


def _apply_cookies_ydl(opts: dict[str, Any], platform: str = "youtube") -> None:
    mode = _load_cookie_mode()
    if mode == "file" and COOKIES_FILE.is_file():
        opts["cookiefile"] = str(COOKIES_FILE)
    elif mode in {"firefox", "chrome", "edge", "brave"}:
        # On Windows, Chrome/Edge/Brave lock their cookie DB while running, which breaks public YouTube/Spotify downloads.
        # Only attach browser DB cookies for Instagram/Facebook/X (where login is actually needed).
        if platform in {"instagram", "facebook", "twitter"}:
            opts["cookiesfrombrowser"] = (mode,)


def _base_ydl_opts(platform: str = "youtube") -> dict[str, Any]:
    opts: dict[str, Any] = {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True if platform == "youtube" else False,
        "nocheckcertificate": False,
        "socket_timeout": 20,
        "retries": 10,
        "fragment_retries": 10,
        "file_access_retries": 5,
        # Speed optimizations: parallel HLS/DASH fragments + 10MB HTTP chunks (reduces YouTube throttling)
        "concurrent_fragment_downloads": 12,
        "http_chunk_size": 10 * 1024 * 1024,
        "buffersize": 1024 * 1024,
        "http_headers": {"User-Agent": BROWSER_UA},
    }
    ffmpeg_path = _find_binary("ffmpeg")
    if ffmpeg_path:
        opts["ffmpeg_location"] = str(Path(ffmpeg_path).parent)
    deno_path = _find_binary("deno")
    if deno_path:
        opts["js_runtimes"] = {"deno": {"path": deno_path}}
    else:
        node_path = _find_binary("node")
        if node_path:
            opts["js_runtimes"] = {"node": {"path": node_path}}
    if platform in {"snapchat", "tiktok"}:
        px = _get_active_proxy()
        if px:
            opts["proxy"] = px
    _apply_cookies_ydl(opts, platform)
    return opts


def _looks_like_auth_error(msg: str) -> bool:
    low = msg.lower()
    return any(
        k in low
        for k in (
            "login required",
            "sign in",
            "cookies",
            "rate-limit",
            "empty media response",
            "not available",
            "private",
            "confirm your age",
            "consent",
        )
    )


def _proxy_media(url: Optional[str]) -> Optional[str]:
    if not url:
        return None
    if _is_allowed_media_cdn(url):
        return f"/api/media-proxy?url={quote(url, safe='')}"
    return url


def _build_preview_qualities(formats_raw: list[dict[str, Any]], info: dict[str, Any]) -> list[dict[str, Any]]:
    """Build deduplicated quality options (with audio!) for the in-player preview selector on ALL platforms."""
    def _is_dash_video_only(f: dict[str, Any]) -> bool:
        fid = str(f.get("format_id") or "").lower()
        note = str(f.get("format_note") or "").lower()
        return ("dash" in fid and "v" in fid) or "video only" in note

    def _quality_label(w: int, h: int) -> str:
        if w > 0 and h > 0:
            short = min(w, h)
        else:
            short = max(w, h)
        for tier in (2160, 1440, 1080, 720, 540, 480, 360, 240, 144):
            if short >= tier - 40:
                return "4K" if tier == 2160 else f"{tier}p"
        return f"{short}p" if short > 0 else "Auto"

    options: list[dict[str, Any]] = []
    seen_labels: set[str] = set()

    # 1. Muxed video+audio streams (MP4 preferred, then WebM/MOV)
    muxed = [
        f for f in formats_raw
        if f.get("url")
        and (f.get("protocol") or "").lower() in {"", "https", "http"}
        and "m3u8" not in (f.get("protocol") or "").lower()
        and (f.get("ext") or "").lower() in {"mp4", "webm", "mov", "m4v"}
        and f.get("vcodec") not in (None, "none")
        and f.get("acodec") not in (None, "none")
        and not _is_dash_video_only(f)
    ]

    # 2. Adaptive H.264 MP4 + best M4A audio (gives 1080p/720p/480p preview selector on YouTube & IG DASH!)
    adap_audio_pool = [
        f for f in formats_raw
        if f.get("url")
        and "m3u8" not in (f.get("protocol") or "").lower()
        and f.get("vcodec") in (None, "none")
        and (f.get("ext") or "").lower() == "m4a"
        and f.get("acodec") not in (None, "none")
    ]
    def _audio_rank(a: dict[str, Any]) -> tuple[int, float]:
        note = str(a.get("format_note") or "").lower()
        orig = 2 if ("original" in note or "default" in note) else (-1 if "dubbed" in note else 0)
        return (orig, float(a.get("tbr") or 0))
    best_adap_audio = max(adap_audio_pool, key=_audio_rank) if adap_audio_pool else None

    adap_videos = []
    if best_adap_audio:
        adap_videos = [
            f for f in formats_raw
            if f.get("url")
            and "m3u8" not in (f.get("protocol") or "").lower()
            and (f.get("ext") or "").lower() == "mp4"
            and str(f.get("vcodec") or "").lower().startswith("avc")
            and f.get("acodec") in (None, "none")
            and (f.get("height") or 0) <= 1080
        ]

    combined: list[tuple[dict[str, Any], Optional[str]]] = (
        [(f, None) for f in muxed]
        + [(f, best_adap_audio["url"]) for f in adap_videos]
    )
    combined.sort(
        key=lambda item: (
            min(item[0].get("width") or 0, item[0].get("height") or 0) if (item[0].get("width") and item[0].get("height")) else (item[0].get("height") or 0),
            1 if item[1] is None else 0,  # Prefer native muxed over split at same resolution
            1 if (item[0].get("ext") or "").lower() == "mp4" else 0,
            float(item[0].get("tbr") or 0),
        ),
        reverse=True,
    )

    for vf, a_url in combined:
        w = int(vf.get("width") or 0)
        h = int(vf.get("height") or 0)
        lbl = _quality_label(w, h)
        if lbl in seen_labels:
            continue
        seen_labels.add(lbl)
        options.append(
            {
                "label": lbl,
                "url": _proxy_media(vf["url"]),
                "audio_url": _proxy_media(a_url) if a_url else None,
                "width": w,
                "height": h,
                "muxed": a_url is None,
            }
        )

    if not options:
        fallback = _pick_preview_video_url(formats_raw, info)
        if fallback:
            options.append({"label": "Auto", "url": fallback, "audio_url": None, "width": 0, "height": 0, "muxed": True})

    return options


def _head_content_length(url: str, referer: str = "") -> Optional[int]:
    if not url or not url.startswith(("http://", "https://")):
        return None
    headers = {"User-Agent": BROWSER_UA}
    if referer:
        headers["Referer"] = referer
    try:
        r = requests.head(url, headers=headers, timeout=4, allow_redirects=True)
        cl = r.headers.get("Content-Length")
        if cl and cl.isdigit():
            val = int(cl)
            if val > 0:
                return val
    except Exception:
        pass
    # Fallback: 1-byte Range GET returns exact total bytes in Content-Range on CDNs that block HEAD!
    try:
        rh = dict(headers)
        rh["Range"] = "bytes=0-0"
        with requests.get(url, headers=rh, timeout=5, allow_redirects=True, stream=True) as r2:
            cr = r2.headers.get("Content-Range") or ""
            m = re.search(r"/(\d+)$", cr.strip())
            if m:
                val = int(m.group(1))
                if val > 0:
                    return val
            cl2 = r2.headers.get("Content-Length")
            if r2.status_code == 200 and cl2 and cl2.isdigit():
                val = int(cl2)
                if val > 0:
                    return val
    except Exception:
        pass
    return None


def _probe_remote_duration(url: str, referer: str = "") -> Optional[float]:
    ffprobe_path = _find_binary("ffprobe")
    if not ffprobe_path or not url:
        return None
    cmd = [
        ffprobe_path,
        "-v",
        "error",
        "-user_agent",
        BROWSER_UA,
    ]
    if referer:
        cmd += ["-headers", f"Referer: {referer}\r\n"]
    cmd += [
        "-show_entries",
        "format=duration",
        "-of",
        "default=noprint_wrappers=1:nokey=1",
        url,
    ]
    try:
        res = subprocess.run(cmd, capture_output=True, text=True, timeout=8, check=False)
        out = (res.stdout or "").strip()
        if out and out != "N/A":
            val = float(out)
            return val if val > 0 else None
    except Exception:
        pass
    return None


def _enrich_sizes_and_duration(
    formats_raw: list[dict[str, Any]],
    raw_formats: list[dict[str, Any]],
    duration: Optional[float],
    platform: str,
) -> tuple[Optional[float], list[dict[str, Any]]]:
    referer = {
        "instagram": "https://www.instagram.com/",
        "facebook": "https://www.facebook.com/",
        "twitter": "https://x.com/",
    }.get(platform, "")

    # Map format_id -> direct URL
    url_map = {str(f.get("format_id")): f.get("url") for f in formats_raw if f.get("format_id") and f.get("url")}

    # Fill exact byte sizes via parallel HEAD/Range requests on ALL non-YouTube HTTPS streams
    # (even when yt-dlp supplied a rough approximate bitrate estimate — fixes IG/FB/X size mismatch!)
    if platform != "youtube":
        from concurrent.futures import ThreadPoolExecutor

        proto_map = {str(f.get("format_id")): (f.get("protocol") or "").lower() for f in formats_raw if f.get("format_id")}
        to_probe = [
            rf for rf in raw_formats
            if not rf.get("exact_size")
            and rf.get("format_id") in url_map
            and "m3u8" not in proto_map.get(rf["format_id"], "")
            and "dash" not in proto_map.get(rf["format_id"], "")
            and str(url_map[rf["format_id"]]).startswith(("http://", "https://"))
        ]
        to_probe.sort(
            key=lambda x: (
                2 if x.get("kind") == "video+audio" else (1 if x.get("kind") == "video" else 0),
                int(x.get("height") or 0),
                float(x.get("tbr") or 0),
            ),
            reverse=True,
        )
        missing = to_probe[:16]
        if missing:
            def _fetch_one(rf: dict[str, Any]) -> tuple[str, Optional[int]]:
                return rf["format_id"], _head_content_length(url_map[rf["format_id"]], referer)

            with ThreadPoolExecutor(max_workers=6) as pool:
                for fid, size in pool.map(_fetch_one, missing):
                    if size and size > 0:
                        for rf in raw_formats:
                            if rf["format_id"] == fid:
                                rf["filesize"] = size
                                rf["exact_size"] = True
                                break
                        # ALSO mirror exact probed size back into formats_raw so yt-dlp selectors & resolved_sizes use it!
                        for f_raw in formats_raw:
                            if str(f_raw.get("format_id")) == fid:
                                f_raw["filesize"] = size
                                f_raw["filesize_approx"] = size
                                break

    # If duration missing on non-YouTube video, probe first direct mp4/video URL via ffprobe
    if (not duration or duration <= 0) and platform != "youtube":
        probe_url = None
        for f in reversed(formats_raw):
            if f.get("url") and (f.get("ext") in {"mp4", "webm", "mov"} or f.get("vcodec") not in (None, "none")):
                probe_url = f["url"]
                break
        if probe_url:
            probed = _probe_remote_duration(probe_url, referer)
            if probed:
                duration = probed

    # If filesize still missing but tbr and duration exist, compute approximate filesize.
    # For HLS (m3u8) streams, manifest BANDWIDTH/tbr is PEAK bitrate (~2x real average).
    if duration and duration > 0:
        proto_map = {str(f.get("format_id")): (f.get("protocol") or "").lower() for f in formats_raw if f.get("format_id")}
        for rf in raw_formats:
            if not rf.get("filesize") and rf.get("tbr"):
                proto = proto_map.get(rf["format_id"], "")
                factor = 0.48 if "m3u8" in proto else 1.0
                rf["filesize"] = int((rf["tbr"] * factor * 1000 * duration) / 8)
                rf["exact_size"] = False

    return duration, raw_formats


def _compute_resolved_sizes(
    ydl: Any,
    formats_raw: list[dict[str, Any]],
    available_qualities: list[int],
    duration: Optional[float],
    platform: str,
    raw_formats: Optional[list[dict[str, Any]]] = None,
) -> dict[str, dict[str, Any]]:
    """Run yt-dlp's own format selector for every preset so displayed sizes match actual downloads."""
    resolved: dict[str, dict[str, Any]] = {}
    if not formats_raw:
        return resolved

    proto_map = {str(f.get("format_id")): (f.get("protocol") or "").lower() for f in formats_raw if f.get("format_id")}
    # Prefer HEAD/Range-probed exact sizes from raw_formats over stale yt-dlp estimates!
    probed_map: dict[str, tuple[int, bool]] = {
        str(rf["format_id"]): (int(rf["filesize"]), bool(rf.get("exact_size")))
        for rf in (raw_formats or [])
        if rf.get("format_id") and rf.get("filesize") and rf["filesize"] > 0
    }

    def _entry_for_selector(selector: str, reencoded: bool = False) -> Optional[dict[str, Any]]:
        try:
            fn = ydl.build_format_selector(selector)
            picked = next(fn({"formats": formats_raw, "incomplete_formats": False}), None)
            if not picked:
                return None
            parts = picked.get("requested_formats") or [picked]
            total = 0
            all_exact = True
            fids: list[str] = []
            for p in parts:
                fid = str(p.get("format_id") or "")
                if fid:
                    fids.append(fid)
                if fid in probed_map:
                    p_sz, p_ex = probed_map[fid]
                    total += p_sz
                    if not p_ex:
                        all_exact = False
                    continue
                exact_sz = p.get("filesize")
                approx_sz = p.get("filesize_approx")
                if exact_sz and exact_sz > 0:
                    total += int(exact_sz)
                elif approx_sz and approx_sz > 0:
                    total += int(approx_sz)
                    all_exact = False
                elif p.get("tbr") and duration and duration > 0:
                    proto = proto_map.get(fid, (p.get("protocol") or "").lower())
                    factor = 0.48 if "m3u8" in proto else 1.0
                    total += int((p["tbr"] * factor * 1000 * duration) / 8)
                    all_exact = False
                else:
                    return None
            if total <= 0 or not fids:
                return None
            return {
                "bytes": total,
                "exact": all_exact and not reencoded,
                "format_id": "+".join(fids),
            }
        except Exception:
            return None

    qualities = ["best"] + [str(q) for q in available_qualities]
    for fmt in ("mp4", "mkv", "webm", "mov", "avi"):
        for q in qualities:
            comp_modes = (False, True) if fmt == "mp4" else (False,)
            for compat in comp_modes:
                req = DownloadRequest(url="https://youtube.com/watch?v=x", mode="video", output_format=fmt, quality=q, compatible_mp4=compat)
                sel = _build_format_selector(req, platform)
                reencoded = fmt in {"avi", "mov"} or (fmt == "mp4" and compat)
                item = _entry_for_selector(sel, reencoded=reencoded)
                if item:
                    key = f"{fmt}:{q}:{1 if compat else 0}"
                    resolved[key] = item

    # Direct native audio formats
    for afmt in ("m4a", "opus"):
        req = DownloadRequest(url="https://youtube.com/watch?v=x", mode="audio", output_format=afmt, audio_bitrate="source")
        sel = _build_format_selector(req, platform)
        item = _entry_for_selector(sel, reencoded=False)
        if item:
            resolved[f"{afmt}:source"] = item

    return resolved


def _enrich_photo_sizes(items: list[dict[str, Any]], platform: str) -> list[dict[str, Any]]:
    from concurrent.futures import ThreadPoolExecutor

    referer = {
        "instagram": "https://www.instagram.com/",
        "facebook": "https://www.facebook.com/",
        "twitter": "https://x.com/",
    }.get(platform, "")
    missing = [it for it in items if it.get("type") == "photo" and it.get("url") and not it.get("filesize")]
    if not missing:
        return items

    def _fetch(it: dict[str, Any]) -> Optional[int]:
        return _head_content_length(it["url"], referer)

    with ThreadPoolExecutor(max_workers=4) as pool:
        for it, size in zip(missing, pool.map(_fetch, missing)):
            if size:
                it["filesize"] = size
                it["exact_size"] = True
    return items


def _proxy_thumb(url: Optional[str]) -> Optional[str]:
    if not url:
        return None
    if _is_allowed_media_cdn(url) and not any(h in url.lower() for h in ("ytimg.com", "ggpht.com")):
        return f"/api/thumb?url={quote(url, safe='')}"
    return url


def _file_info(path: Path) -> dict[str, Any]:
    stat = path.stat()
    ext = path.suffix.lower().lstrip(".")
    return {
        "filename": path.name,
        "ext": ext,
        "size_bytes": stat.st_size,
        "created_at": stat.st_mtime,
        "download_url": f"/api/history/{quote(path.name)}",
    }


def _build_formats_list(formats_raw: list[dict[str, Any]]) -> tuple[list[int], list[dict[str, Any]]]:
    heights: set[int] = set()
    raw_formats: list[dict[str, Any]] = []

    for f in formats_raw:
        fid = f.get("format_id")
        if not fid:
            continue
        vcodec = f.get("vcodec") or "none"
        acodec = f.get("acodec") or "none"
        height = f.get("height")
        width = f.get("width")
        ext = (f.get("ext") or "").lower()
        tbr = f.get("tbr")
        fps = f.get("fps")
        filesize = f.get("filesize") or f.get("filesize_approx")
        note = f.get("format_note") or ""

        if ext in {"mhtml", "jpg", "jpeg", "png", "webp"}:
            continue
        if vcodec == "none" and acodec == "none":
            # Some direct MP4 links from IG/FB/X omit codec fields
            if ext not in {"mp4", "webm", "mov", "m4a", "mp3", "aac", "opus"}:
                continue
            vcodec = "unknown" if ext in {"mp4", "webm", "mov"} else "none"
            acodec = "unknown"

        if vcodec != "none" and isinstance(height, int) and height >= 144:
            heights.add(height)

        kind = "video+audio" if (vcodec != "none" and acodec != "none") else ("video" if vcodec != "none" else "audio")
        raw_formats.append(
            {
                "format_id": str(fid),
                "ext": ext,
                "kind": kind,
                "resolution": f"{width}x{height}" if width and height else (f"{height}p" if height else ("audio" if kind == "audio" else "video")),
                "height": height or 0,
                "fps": round(fps, 1) if isinstance(fps, (int, float)) else None,
                "vcodec": vcodec if vcodec not in {"none", "unknown"} else None,
                "acodec": acodec if acodec not in {"none", "unknown"} else None,
                "tbr": round(tbr, 1) if isinstance(tbr, (int, float)) else None,
                "filesize": filesize,
                "exact_size": bool(f.get("filesize")),
                "url": f.get("url"),
                "note": note,
            }
        )

    raw_formats.sort(
        key=lambda x: (
            0 if x["kind"] == "video+audio" else (1 if x["kind"] == "video" else 2),
            -(x["height"] or 0),
            -(x["tbr"] or 0),
        )
    )

    standard_heights = [2160, 1440, 1080, 720, 480, 360, 240, 144]
    available_qualities = [h for h in standard_heights if any(ah >= h - 40 for ah in heights)]
    if not available_qualities and heights:
        available_qualities = sorted(heights, reverse=True)
    return available_qualities, raw_formats


def _fetch_fxtwitter(url: str) -> Optional[dict[str, Any]]:
    tid = _extract_tweet_id(url)
    if not tid:
        return None
    try:
        resp = requests.get(
            f"https://api.fxtwitter.com/status/{tid}",
            headers={"User-Agent": "ClipFetch/1.0"},
            timeout=12,
        )
        if resp.status_code != 200:
            return None
        data = resp.json()
        tweet = data.get("tweet")
        if not tweet:
            return None
    except Exception:
        return None

    media = tweet.get("media") or {}
    all_media = media.get("all") or []
    photos = media.get("photos") or []
    videos = media.get("videos") or []

    items: list[dict[str, Any]] = []
    if all_media:
        for i, m in enumerate(all_media, start=1):
            mtype = m.get("type")
            if mtype == "photo":
                orig_url = m.get("url") or ""
                if orig_url and "pbs.twimg.com" in orig_url and "name=" not in orig_url:
                    sep = "&" if "?" in orig_url else "?"
                    orig_url = f"{orig_url}{sep}name=orig"
                items.append(
                    {
                        "index": i,
                        "type": "photo",
                        "url": orig_url,
                        "thumbnail": _proxy_thumb(m.get("url") or orig_url),
                        "width": m.get("width"),
                        "height": m.get("height"),
                        "ext": "jpg",
                        "duration": None,
                        "filesize": None,
                    }
                )
            elif mtype in {"video", "gif"}:
                items.append(
                    {
                        "index": i,
                        "type": "video",
                        "url": m.get("url") or "",
                        "thumbnail": _proxy_thumb(m.get("thumbnail_url")),
                        "width": m.get("width"),
                        "height": m.get("height"),
                        "ext": "mp4",
                        "duration": m.get("duration"),
                        "filesize": None,
                    }
                )
    else:
        idx = 1
        for p in photos:
            orig_url = p.get("url") or ""
            if orig_url and "pbs.twimg.com" in orig_url and "name=" not in orig_url:
                sep = "&" if "?" in orig_url else "?"
                orig_url = f"{orig_url}{sep}name=orig"
            items.append(
                {
                    "index": idx,
                    "type": "photo",
                    "url": orig_url,
                    "thumbnail": _proxy_thumb(p.get("url") or orig_url),
                    "width": p.get("width"),
                    "height": p.get("height"),
                    "ext": "jpg",
                    "duration": None,
                    "filesize": None,
                }
            )
            idx += 1
        for v in videos:
            items.append(
                {
                    "index": idx,
                    "type": "video",
                    "url": v.get("url") or "",
                    "thumbnail": _proxy_thumb(v.get("thumbnail_url")),
                    "width": v.get("width"),
                    "height": v.get("height"),
                    "ext": "mp4",
                    "duration": v.get("duration"),
                    "filesize": None,
                }
            )
            idx += 1

    if not items:
        return None

    author = tweet.get("author") or {}
    text = (tweet.get("text") or "").strip()
    clean_title = re.sub(r"\s+", " ", text)[:90] or f"Post by @{author.get('screen_name', 'user')}"
    has_photos = any(it["type"] == "photo" for it in items)
    has_videos = any(it["type"] == "video" for it in items)
    if len(items) > 1:
        media_type = "carousel"
    elif has_photos:
        media_type = "photo"
    else:
        media_type = "video"

    first_vid = next((it for it in items if it["type"] == "video"), None)
    thumb = items[0]["thumbnail"] if items else None

    return {
        "id": tid,
        "platform": "twitter",
        "media_type": media_type,
        "url": url,
        "title": clean_title,
        "channel": f"{author.get('name', '')} (@{author.get('screen_name', 'user')})".strip(),
        "duration": float(first_vid["duration"]) if (first_vid and first_vid.get("duration")) else None,
        "is_live": False,
        "thumbnail": thumb,
        "view_count": tweet.get("views"),
        "upload_date": None,
        "available_qualities": [],
        "chapters": [],
        "formats": [],
        "items": items,
        "has_photos": has_photos,
        "has_videos": has_videos,
        "preview_video_url": first_vid["url"] if first_vid else None,
    }


def _fetch_gallery_dl(url: str, platform: str) -> Optional[dict[str, Any]]:
    # When frozen as ClipFetch.exe, sys.executable is NOT python.exe — skip subprocess -m gallery_dl safely
    if getattr(sys, "frozen", False):
        return None
    args = [sys.executable, "-m", "gallery_dl", "--dump-json"]
    mode = _load_cookie_mode()
    if mode == "file" and COOKIES_FILE.is_file():
        args += ["--cookies", str(COOKIES_FILE)]
    elif mode == "firefox":
        args += ["--cookies-from-browser", mode]
    # Note: skip chrome/edge/brave DB for gallery-dl on Windows when locked (they fail while open)
    args.append(url)

    try:
        res = subprocess.run(
            args,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            timeout=25,
            check=False,
        )
    except Exception:
        return None

    if res.returncode != 0 or not res.stdout.strip():
        return None

    try:
        payload = json.loads(res.stdout)
    except json.JSONDecodeError:
        return None

    if not isinstance(payload, list):
        return None

    items: list[dict[str, Any]] = []
    meta: dict[str, Any] = {}
    for entry in payload:
        if not isinstance(entry, list) or len(entry) < 2:
            continue
        code = entry[0]
        if code == 2 and isinstance(entry[1], dict):
            meta = entry[1]
        elif code == 3 and isinstance(entry[1], str):
            media_url = entry[1]
            info = entry[2] if len(entry) >= 3 and isinstance(entry[2], dict) else {}
            if not meta and info:
                meta = info
            ext = (info.get("extension") or Path(urlparse(media_url).path).suffix.lstrip(".") or "jpg").lower()
            is_video = ext in {"mp4", "webm", "mov", "m4v"}
            items.append(
                {
                    "index": len(items) + 1,
                    "type": "video" if is_video else "photo",
                    "url": media_url,
                    "thumbnail": _proxy_thumb(info.get("display_url") or (media_url if not is_video else None)),
                    "width": info.get("width"),
                    "height": info.get("height"),
                    "ext": ext,
                    "duration": info.get("video_duration") or info.get("duration"),
                    "filesize": None,
                }
            )

    if not items:
        return None

    desc = (meta.get("description") or meta.get("content") or meta.get("caption") or "").strip()
    author = meta.get("username") or meta.get("fullname") or meta.get("author") or platform.capitalize()
    if isinstance(author, dict):
        author = author.get("name") or author.get("nick") or platform.capitalize()
    title = re.sub(r"\s+", " ", desc)[:90] or f"{platform.capitalize()} post by {author}"

    has_photos = any(it["type"] == "photo" for it in items)
    has_videos = any(it["type"] == "video" for it in items)
    media_type = "carousel" if len(items) > 1 else ("photo" if has_photos else "video")
    first_vid = next((it for it in items if it["type"] == "video"), None)

    return {
        "id": str(meta.get("post_id") or meta.get("tweet_id") or meta.get("id") or ""),
        "platform": platform,
        "media_type": media_type,
        "url": url,
        "title": title,
        "channel": str(author),
        "duration": float(first_vid["duration"]) if (first_vid and first_vid.get("duration")) else None,
        "is_live": False,
        "thumbnail": items[0]["thumbnail"] if items else None,
        "view_count": meta.get("view_count") or meta.get("like_count"),
        "upload_date": None,
        "available_qualities": [],
        "chapters": [],
        "formats": [],
        "items": items,
        "has_photos": has_photos,
        "has_videos": has_videos,
        "preview_video_url": first_vid["url"] if first_vid else None,
    }


def _resolve_spotify_track_id(url: str) -> str:
    target = url
    host = (urlparse(url).hostname or "").lower()
    if host == "spotify.link":
        try:
            r = requests.head(url, allow_redirects=True, headers={"User-Agent": BROWSER_UA}, timeout=10)
            target = r.url
        except Exception:
            pass
    m = re.search(r"open\.spotify\.com/(?:intl-[a-z]{2}/)?track/([A-Za-z0-9]+)", target)
    if m:
        return m.group(1)
    if re.search(r"open\.spotify\.com/(?:intl-[a-z]{2}/)?(?:album|playlist|episode|show)/", target):
        raise HTTPException(
            status_code=422,
            detail="Single Spotify track links are supported right now — please paste a /track/ link.",
        )
    raise HTTPException(status_code=400, detail="Could not find a Spotify track ID in that link.")


_SPOTIFY_CACHE: dict[str, tuple[float, dict[str, Any]]] = {}
_SPOTIFY_CACHE_TTL = 1800.0  # 30 minutes


APPS_LOGS_LOCK = threading.Lock()
APP_LOGS: deque[str] = deque(maxlen=300)


def _append_log(tag: str, message: str) -> None:
    ts = time.strftime("%H:%M:%S")
    line = f"[{ts}] [{tag}] {str(message).strip()[:300]}"
    with APPS_LOGS_LOCK:
        APP_LOGS.append(line)


_append_log("App", "ClipFetch PC engine initialized (Parth Sharma · MIT License)")


def _norm_tokens(text: str) -> list[str]:
    cleaned = re.sub(r"\([^)]*(?:feat|ft|with|official|audio|video|lyric|hd|4k|hq|mv|remaster)[^)]*\)", " ", (text or "").lower())
    cleaned = re.sub(r"\[[^\]]*(?:feat|ft|with|official|audio|video|lyric|hd|4k|hq|mv|remaster)[^\]]*\]", " ", cleaned)
    cleaned = re.sub(r"[^a-z0-9\s]", " ", cleaned)
    stop = {"the", "and", "of", "a", "an", "to", "in", "for", "on", "at", "by", "with", "feat", "ft", "official", "audio", "video", "lyrics", "lyric", "mv", "hd"}
    return [t for t in cleaned.split() if len(t) >= 2 and t not in stop]


def _parse_chapters_from_description(description: str, total_dur: Optional[float]) -> list[dict[str, Any]]:
    if not description:
        return []
    line_re = re.compile(r"^\s*(?:[-•*]\s*)?(?:(\d{1,2}):)?([0-5]?\d):([0-5]\d)\s*(?:[-–—•:|]\s*|\s+)(.{2,90}?)\s*$")
    raw: list[tuple[float, str]] = []
    for line in description.splitlines():
        m = line_re.match(line)
        if not m:
            continue
        hh = int(m.group(1) or 0)
        mm = int(m.group(2))
        ss = int(m.group(3))
        sec = float(hh * 3600 + mm * 60 + ss)
        title = m.group(4).strip().rstrip("-–—|:").strip()
        if not title:
            continue
        if total_dur and sec >= total_dur:
            continue
        if not raw or sec > raw[-1][0]:
            raw.append((sec, title))
    if len(raw) < 2:
        return []
    out: list[dict[str, Any]] = []
    for i, (start, title) in enumerate(raw):
        end = raw[i + 1][0] if i + 1 < len(raw) else (total_dur if total_dur and total_dur > start else start + 60.0)
        if end > start:
            out.append({"title": title, "start_time": start, "end_time": end})
    return out


def _fetch_spotify_track(url: str) -> dict[str, Any]:
    import yt_dlp

    track_id = _resolve_spotify_track_id(url)
    cached = _SPOTIFY_CACHE.get(track_id)
    if cached and (time.time() - cached[0]) < _SPOTIFY_CACHE_TTL:
        return cached[1]

    canonical_url = f"https://open.spotify.com/track/{track_id}"
    title = ""
    artist = ""
    duration: Optional[float] = None
    upload_date: Optional[str] = None
    cover_url: Optional[str] = None
    audio_preview_url: Optional[str] = None

    # 1. Fetch public embed page JSON (gives title, artist, exact duration, release date, HD cover, 30s audio preview)
    try:
        emb = requests.get(
            f"https://open.spotify.com/embed/track/{track_id}",
            headers={"User-Agent": BROWSER_UA},
            timeout=10,
        )
        if emb.status_code == 200:
            m = re.search(r'__NEXT_DATA__[^>]*>(.*?)</script>', emb.text, re.S)
            if m:
                data = json.loads(m.group(1))
                entity = (
                    data.get("props", {})
                    .get("pageProps", {})
                    .get("state", {})
                    .get("data", {})
                    .get("entity", {})
                )
                title = (entity.get("name") or entity.get("title") or "").strip()
                artists_raw = entity.get("artists") or []
                if isinstance(artists_raw, list) and artists_raw:
                    artist = ", ".join(a.get("name", "") for a in artists_raw if a.get("name")).strip()
                elif entity.get("subtitle"):
                    artist = str(entity["subtitle"]).strip()
                dur_ms = entity.get("duration")
                if isinstance(dur_ms, (int, float)) and dur_ms > 0:
                    duration = float(dur_ms) / 1000.0
                iso = (entity.get("releaseDate") or {}).get("isoString") or ""
                if len(iso) >= 10 and iso[:4].isdigit():
                    upload_date = iso[:10].replace("-", "")
                imgs = (entity.get("visualIdentity") or {}).get("image") or []
                if imgs:
                    best_img = max(imgs, key=lambda x: (x.get("maxWidth") or x.get("width") or 0))
                    cover_url = best_img.get("url")
                ap = entity.get("audioPreview") or {}
                if isinstance(ap, dict) and ap.get("url"):
                    audio_preview_url = ap["url"]
    except Exception:
        pass

    # 2. Fallback to Spotify oEmbed if needed (also extracts title cleanly)
    if not title or not cover_url:
        try:
            oe = requests.get("https://open.spotify.com/oembed", params={"url": canonical_url}, timeout=8).json()
            title = title or (oe.get("title") or "").strip()
            cover_url = cover_url or oe.get("thumbnail_url")
        except Exception:
            pass

    if not title:
        raise HTTPException(status_code=422, detail="Could not load metadata for that Spotify track.")

    primary_artist = re.split(r"[,&/]|feat\.?|ft\.?", artist, flags=re.I)[0].strip() if artist else ""
    sp_title_clean = re.sub(r"\s*[\(\[](?:feat|ft|with)[^\)\]]*[\)\]]", "", title, flags=re.I).strip()
    sp_title_tokens = _norm_tokens(sp_title_clean)
    sp_artist_tokens = _norm_tokens(primary_artist)
    sp_title_low = re.sub(r"[^a-z0-9\s]", " ", sp_title_clean.lower()).strip()
    sp_title_low = re.sub(r"\s+", " ", sp_title_low)
    orig_low = title.lower()

    matched_url: Optional[str] = None
    matched_title: str = ""
    matched_channel: str = ""
    matched_duration: Optional[float] = duration

    # Strict relevance + duration scoring so ClipFetch NEVER downloads the wrong song!
    def _score(e: dict[str, Any]) -> tuple[float, float]:
        cand_title_raw = str(e.get("title") or "")
        cand_ch_raw = str(e.get("uploader") or e.get("channel") or "")
        t_low = cand_title_raw.lower()
        ch_low = cand_ch_raw.lower()
        t_norm = re.sub(r"\s+", " ", re.sub(r"[^a-z0-9\s]", " ", t_low)).strip()
        cand_tokens = set(_norm_tokens(cand_title_raw))
        cand_all_tokens = cand_tokens | set(_norm_tokens(cand_ch_raw))
        e_dur = float(e["duration"]) if e.get("duration") else None

        score = 0.0

        # 1. Exact title token overlap (CRITICAL — stops wrong song with similar duration!)
        if sp_title_tokens:
            hits = sum(1 for tok in sp_title_tokens if tok in cand_tokens)
            ratio = hits / len(sp_title_tokens)
            score += ratio * 10.0
            if ratio == 1.0:
                score += 3.0
            elif ratio < 0.5:
                score -= 14.0
        if sp_title_low and len(sp_title_low) >= 3 and sp_title_low in t_norm:
            score += 4.5

        # 2. Artist verification (must match title OR channel!)
        if sp_artist_tokens:
            a_hits = sum(1 for tok in sp_artist_tokens if tok in cand_all_tokens)
            if a_hits == len(sp_artist_tokens):
                score += 6.0
            elif a_hits > 0:
                score += 2.5
            else:
                score -= 8.0

        # 3. Official source bonus
        if ch_low.endswith(" - topic") or ch_low == "topic" or "topic" in ch_low:
            score += 3.5
        if "vevo" in ch_low or (primary_artist and primary_artist.lower() in ch_low):
            score += 2.5
        if "official audio" in t_low:
            score += 2.5
        elif "lyrics" in t_low or "lyric video" in t_low:
            score += 1.0

        # 4. Wrong-version / non-song penalties (unless Spotify title itself asks for it!)
        bad_terms = ("remix", "cover", "karaoke", "instrumental", "sped up", "slowed", "reverb", "8d", "mashup", "nightcore", "loop", "1 hour", "reaction", "tutorial", "piano", "guitar", "lofi", "parody", "edit", "status", "shorts")
        live_terms = ("live", "concert", "acoustic", "unplugged", "festival")
        for bad in bad_terms:
            if bad in t_low and bad not in orig_low:
                score -= 8.0
        for lv in live_terms:
            if lv in t_low and lv not in orig_low:
                score -= 6.0

        # 5. Duration accuracy
        dur_diff = abs(e_dur - duration) if (e_dur and duration) else 20.0
        if e_dur and duration:
            if dur_diff <= 4:
                score += 5.0
            elif dur_diff <= 10:
                score += 3.0
            elif dur_diff <= 25:
                score += 1.0
            elif dur_diff > 120:
                score -= 12.0
            elif dur_diff > 45:
                score -= 5.0

        return (score, -dur_diff)

    search_opts: dict[str, Any] = {
        "quiet": True,
        "no_warnings": True,
        "extract_flat": "in_playlist",
        "skip_download": True,
        "noplaylist": True,
        "socket_timeout": 10,
        "http_headers": {"User-Agent": BROWSER_UA},
    }
    queries = []
    if primary_artist:
        queries.append(f'{primary_artist} "{sp_title_clean}" official audio')
        queries.append(f"{artist} - {title} audio")
        queries.append(f"{primary_artist} {sp_title_clean} lyrics")
    else:
        queries.append(f'"{sp_title_clean}" official audio')
        queries.append(f"{sp_title_clean} song")

    best_entry: Optional[dict[str, Any]] = None
    best_score = -999.0
    try:
        with yt_dlp.YoutubeDL(search_opts) as ydl:
            for q in queries:
                try:
                    res = ydl.extract_info(f"ytsearch8:{q}", download=False)
                except Exception:
                    continue
                entries = [
                    e for e in (res.get("entries") or [])
                    if e and e.get("id") and len(str(e.get("id"))) == 11
                ]
                if not entries:
                    continue
                cand = max(entries, key=_score)
                sc = _score(cand)[0]
                if sc > best_score:
                    best_score = sc
                    best_entry = cand
                # High-confidence exact match — stop searching immediately!
                if best_score >= 16.0:
                    break
    except Exception:
        pass

    if best_entry and best_entry.get("id"):
        matched_url = f"https://www.youtube.com/watch?v={best_entry['id']}"
        matched_title = str(best_entry.get("title") or "").strip()
        matched_channel = str(best_entry.get("uploader") or best_entry.get("channel") or "").strip()
        if not matched_duration and best_entry.get("duration"):
            matched_duration = float(best_entry["duration"])
        _append_log("Spotify", f"Matched '{artist} - {title}' -> '{matched_title}' ({matched_channel}, score={best_score:.1f})")

    if not matched_url:
        raise HTTPException(
            status_code=422,
            detail=f"Could not find a matching audio stream for '{artist} - {title}'.",
        )

    # Probe matched YouTube audio stream so Spotify M4A/OPUS source sizes are exact too
    sp_formats: list[dict[str, Any]] = []
    sp_resolved: dict[str, dict[str, Any]] = {}
    try:
        audio_info_opts = _base_ydl_opts("youtube")
        audio_info_opts["socket_timeout"] = 8
        with yt_dlp.YoutubeDL(audio_info_opts) as ydl_sp:
            sp_yt_info = ydl_sp.extract_info(matched_url, download=False)
            if sp_yt_info and sp_yt_info.get("formats"):
                _, all_rf = _build_formats_list(sp_yt_info["formats"])
                sp_dur, all_rf = _enrich_sizes_and_duration(
                    sp_yt_info["formats"], all_rf, matched_duration, "youtube"
                )
                if sp_dur and not matched_duration:
                    matched_duration = sp_dur
                sp_formats = [f for f in all_rf if f.get("kind") == "audio"]
                all_res = _compute_resolved_sizes(
                    ydl_sp, sp_yt_info["formats"], [], matched_duration, "youtube", all_rf
                )
                sp_resolved = {k: v for k, v in all_res.items() if k in {"m4a:source", "opus:source"}}
    except Exception:
        pass

    display_title = f"{artist} - {title}" if artist else title
    result = {
        "id": track_id,
        "platform": "spotify",
        "media_type": "audio",
        "url": canonical_url,
        "matched_url": matched_url,
        "title": display_title,
        "channel": artist or "Spotify",
        "duration": matched_duration,
        "is_live": False,
        "thumbnail": cover_url,
        "view_count": None,
        "upload_date": upload_date,
        "available_qualities": [],
        "chapters": [],
        "formats": sp_formats,
        "resolved_sizes": sp_resolved,
        "items": [],
        "has_photos": False,
        "has_videos": False,
        "is_audio_only": True,
        "preview_video_url": None,
        "preview_qualities": [],
        "spotify_meta": {
            "track_id": track_id,
            "title": title,
            "artist": artist,
            "cover_url": cover_url,
            "audio_preview_url": audio_preview_url,
            "embed_url": f"https://open.spotify.com/embed/track/{track_id}?utm_source=generator",
            "date": upload_date,
            "matched_title": matched_title,
            "matched_channel": matched_channel,
        },
    }
    _SPOTIFY_CACHE[track_id] = (time.time(), result)
    return result


def _embed_audio_tags(file_path: Path, meta: dict[str, Any], prefetched_cover: Optional[tuple[bytes, str]] = None) -> None:
    """Best-effort ID3/MP4/Vorbis/Opus metadata + album cover embedding via mutagen."""
    title = (meta.get("title") or "").strip()
    artist = (meta.get("artist") or "").strip()
    date_str = (meta.get("date") or "").strip()
    year = date_str[:4] if len(date_str) >= 4 and date_str[:4].isdigit() else ""
    cover_bytes: Optional[bytes] = None
    cover_mime = "image/jpeg"

    if prefetched_cover:
        cover_bytes, cover_mime = prefetched_cover
    else:
        cover_url = meta.get("cover_url")
        if cover_url and _is_allowed_media_cdn(cover_url):
            try:
                r = requests.get(cover_url, headers={"User-Agent": BROWSER_UA}, timeout=8)
                if r.status_code == 200 and r.content:
                    cover_bytes = r.content
                    cover_mime = (r.headers.get("Content-Type") or "image/jpeg").split(";")[0]
            except Exception:
                pass

    ext = file_path.suffix.lower()
    try:
        if ext == ".mp3":
            from mutagen.id3 import APIC, ID3, TALB, TDRC, TIT2, TPE1, ID3NoHeaderError
            try:
                tags = ID3(str(file_path))
            except ID3NoHeaderError:
                tags = ID3()
            if title:
                tags["TIT2"] = TIT2(encoding=3, text=title)
            if artist:
                tags["TPE1"] = TPE1(encoding=3, text=artist)
            if year:
                tags["TDRC"] = TDRC(encoding=3, text=year)
            if cover_bytes:
                tags["APIC"] = APIC(encoding=3, mime=cover_mime, type=3, desc="Cover", data=cover_bytes)
            tags.save(str(file_path))
        elif ext == ".m4a":
            from mutagen.mp4 import MP4, MP4Cover
            audio = MP4(str(file_path))
            if title:
                audio["\xa9nam"] = [title]
            if artist:
                audio["\xa9ART"] = [artist]
            if year:
                audio["\xa9day"] = [year]
            if cover_bytes:
                img_fmt = MP4Cover.FORMAT_PNG if "png" in cover_mime else MP4Cover.FORMAT_JPEG
                audio["covr"] = [MP4Cover(cover_bytes, imageformat=img_fmt)]
            audio.save()
        elif ext == ".flac":
            import base64
            from mutagen.flac import FLAC, Picture
            audio = FLAC(str(file_path))
            if title:
                audio["title"] = title
            if artist:
                audio["artist"] = artist
            if year:
                audio["date"] = year
            if cover_bytes:
                pic = Picture()
                pic.type = 3
                pic.mime = cover_mime
                pic.data = cover_bytes
                audio.clear_pictures()
                audio.add_picture(pic)
            audio.save()
        elif ext in {".ogg", ".opus"}:
            import base64
            from mutagen.flac import Picture
            from mutagen.oggopus import OggOpus
            from mutagen.oggvorbis import OggVorbis
            audio = OggOpus(str(file_path)) if ext == ".opus" else OggVorbis(str(file_path))
            if title:
                audio["title"] = [title]
            if artist:
                audio["artist"] = [artist]
            if year:
                audio["date"] = [year]
            if cover_bytes:
                pic = Picture()
                pic.type = 3
                pic.mime = cover_mime
                pic.data = cover_bytes
                audio["metadata_block_picture"] = [base64.b64encode(pic.write()).decode("ascii")]
            audio.save()
    except Exception:
        pass


def _is_cookie_lock_error(msg: str) -> bool:
    low = msg.lower()
    return "could not copy" in low and "cookie" in low


def _resolve_instagram_share(url: str) -> str:
    """Resolve instagram.com/share/<id> links using Googlebot UA (avoids login redirect wall!)."""
    if "/share/" not in url.lower():
        return url
    try:
        r = requests.get(
            url,
            headers={"User-Agent": "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)"},
            allow_redirects=True,
            timeout=8,
            stream=True,
        )
        final = r.url
        r.close()
        if final and "instagram.com" in final.lower() and "/share/" not in final.lower():
            return final
    except Exception:
        pass
    return url


def _best_photo_url_from_entry(entry: dict[str, Any]) -> Optional[str]:
    """Extract the highest-resolution photo URL from a yt-dlp entry (handles Instagram/FB photo & carousel posts)."""
    thumbs = entry.get("thumbnails") or []
    best_url: Optional[str] = None
    best_score = -1
    for t in thumbs:
        u = t.get("url")
        if not u:
            continue
        w = t.get("width") or 0
        h = t.get("height") or 0
        score = (w * h) if (w and h) else 0
        # Prefer larger dimensions or later entries when dimensions are unknown
        if score > best_score or (score == 0 and best_score <= 0):
            best_score = max(best_score, score)
            best_url = u
    return best_url or entry.get("thumbnail") or entry.get("url")


def _is_youtube_post_url(url: str) -> bool:
    parsed = urlparse(url)
    path = parsed.path.lower()
    if "/post/" in path:
        return True
    qs = parse_qs(parsed.query)
    if "lb" in qs and qs["lb"]:
        return True
    return False


def _upgrade_yt_image_url(url: str) -> str:
    """Upgrade yt3.ggpht.com / googleusercontent cropped thumbnail URLs to uncropped original (=s0)."""
    if ("ggpht.com" in url or "googleusercontent.com" in url) and "=" in url:
        # Use split("=", 1) because cropped URLs contain two '=' (e.g. =s736-c-fcrop64=1,...-rw-nd-v1)
        base = url.split("=", 1)[0]
        return f"{base}=s0"
    return url


def _find_json_key(obj: Any, target: str) -> list[Any]:
    results: list[Any] = []
    if isinstance(obj, dict):
        if target in obj:
            results.append(obj[target])
        for v in obj.values():
            results.extend(_find_json_key(v, target))
    elif isinstance(obj, list):
        for v in obj:
            results.extend(_find_json_key(v, target))
    return results


def _fetch_youtube_post(url: str) -> dict[str, Any]:
    """Extract images (single or multi-image carousel) or shared video from a YouTube Community Post."""
    headers = {
        "User-Agent": BROWSER_UA,
        "Accept-Language": "en-US,en;q=0.9",
    }
    try:
        r = requests.get(url, headers=headers, timeout=15)
        r.raise_for_status()
    except Exception as exc:
        raise HTTPException(status_code=422, detail=f"Could not fetch YouTube post: {exc}") from exc

    m = re.search(r"var ytInitialData = (\{.*?\});</script>", r.text, re.S)
    if not m:
        raise HTTPException(status_code=422, detail="Could not parse YouTube post data.")

    try:
        data = json.loads(m.group(1))
    except json.JSONDecodeError as exc:
        raise HTTPException(status_code=422, detail="Invalid YouTube post metadata.") from exc

    posts = _find_json_key(data, "backstagePostRenderer")
    if not posts:
        raise HTTPException(status_code=422, detail="Could not find the community post (it may be deleted or members-only).")

    post = posts[0]
    author = "".join(run.get("text", "") for run in post.get("authorText", {}).get("runs", [])).strip() or "YouTube"
    text = "".join(run.get("text", "") for run in post.get("contentText", {}).get("runs", [])).strip()
    title = re.sub(r"\s+", " ", text)[:90] or f"Post by {author}"
    title = _clean_media_title(title, "youtube", author)
    post_id = str(post.get("postId") or "")
    att = post.get("backstageAttachment") or {}

    # If the post shares a YouTube video, delegate to normal video extraction!
    if "videoRenderer" in att and att["videoRenderer"].get("videoId"):
        vid_id = att["videoRenderer"]["videoId"]
        return _extract_info_sync(f"https://www.youtube.com/watch?v={vid_id}", "youtube")

    items: list[dict[str, Any]] = []
    if "postMultiImageRenderer" in att:
        for im in att["postMultiImageRenderer"].get("images") or []:
            thumbs = im.get("backstageImageRenderer", {}).get("image", {}).get("thumbnails") or []
            if thumbs:
                raw_url = thumbs[-1].get("url") or ""
                if raw_url:
                    full_url = _upgrade_yt_image_url(raw_url)
                    items.append(
                        {
                            "index": len(items) + 1,
                            "type": "photo",
                            "url": full_url,
                            "thumbnail": _proxy_thumb(full_url),
                            "width": None,
                            "height": None,
                            "ext": "jpg",
                            "duration": None,
                            "filesize": None,
                        }
                    )
    elif "backstageImageRenderer" in att:
        thumbs = att["backstageImageRenderer"].get("image", {}).get("thumbnails") or []
        if thumbs:
            raw_url = thumbs[-1].get("url") or ""
            if raw_url:
                full_url = _upgrade_yt_image_url(raw_url)
                items.append(
                    {
                        "index": 1,
                        "type": "photo",
                        "url": full_url,
                        "thumbnail": _proxy_thumb(full_url),
                        "width": None,
                        "height": None,
                        "ext": "jpg",
                        "duration": None,
                        "filesize": None,
                    }
                )

    if not items:
        raise HTTPException(
            status_code=422,
            detail="This YouTube post doesn't contain downloadable photos or video (it may be a text-only post or poll).",
        )

    items = _enrich_photo_sizes(items, "youtube")
    return {
        "id": post_id,
        "platform": "youtube",
        "media_type": "carousel" if len(items) > 1 else "photo",
        "url": url,
        "title": title,
        "channel": author,
        "duration": None,
        "is_live": False,
        "thumbnail": items[0]["thumbnail"],
        "view_count": None,
        "upload_date": None,
        "available_qualities": [],
        "chapters": [],
        "formats": [],
        "resolved_sizes": {},
        "items": items,
        "has_photos": True,
        "has_videos": False,
        "preview_video_url": None,
    }


def _resolve_facebook_share(url: str) -> str:
    """Resolve facebook.com/share/... links to their canonical post/reel/video URL."""
    if "/share/" not in url.lower():
        return url
    try:
        r = requests.get(url, headers={"User-Agent": BROWSER_UA}, allow_redirects=True, timeout=10, stream=True)
        final = r.url
        r.close()
        if final and "facebook.com" in final.lower() and "/share/" not in final.lower():
            return final
    except Exception:
        pass
    return url


def _fetch_facebook_post_html(url: str) -> Optional[dict[str, Any]]:
    """Fallback HTML extractor for public Facebook photo posts."""
    import html as html_lib

    headers = {
        "User-Agent": BROWSER_UA,
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "en-US,en;q=0.9",
    }
    try:
        r = requests.get(url, headers=headers, timeout=12, allow_redirects=True)
        if r.status_code != 200:
            return None
        text = r.text
    except Exception:
        return None

    og_img = re.search(r'<meta[^>]+property="og:image"[^>]+content="([^"]+)"', text)
    og_title = re.search(r'<meta[^>]+property="og:title"[^>]+content="([^"]+)"', text)
    if not og_img:
        return None
    img_url = html_lib.unescape(og_img.group(1))
    if not _is_allowed_media_cdn(img_url):
        return None
    # Skip generic Facebook logo fallback images
    if "static.xx.fbcdn.net" in img_url or "facebook_logo" in img_url.lower():
        return None

    title = html_lib.unescape(og_title.group(1)).strip() if og_title else "Facebook Post"
    title = _clean_media_title(title, "facebook", "Facebook")
    items = _enrich_photo_sizes(
        [
            {
                "index": 1,
                "type": "photo",
                "url": img_url,
                "thumbnail": _proxy_thumb(img_url),
                "width": None,
                "height": None,
                "ext": "jpg",
                "duration": None,
                "filesize": None,
            }
        ],
        "facebook",
    )
    return {
        "id": "",
        "platform": "facebook",
        "media_type": "photo",
        "url": url,
        "title": title,
        "channel": "Facebook",
        "duration": None,
        "is_live": False,
        "thumbnail": _proxy_thumb(img_url),
        "view_count": None,
        "upload_date": None,
        "available_qualities": [],
        "chapters": [],
        "formats": [],
        "resolved_sizes": {},
        "items": items,
        "has_photos": True,
        "has_videos": False,
        "preview_video_url": None,
    }


def _probe_head_size(url: str, headers: dict[str, str], timeout: float = 6.0) -> int:
    proxies = _build_requests_proxies(url)
    try:
        r = requests.head(url, headers=headers, proxies=proxies, allow_redirects=True, timeout=timeout)
        cl = int(r.headers.get("Content-Length") or 0)
        if r.status_code < 400 and cl > 0:
            return cl
    except Exception:
        pass
    try:
        rh = dict(headers)
        rh["Range"] = "bytes=0-0"
        with requests.get(url, headers=rh, proxies=proxies, stream=True, allow_redirects=True, timeout=timeout) as r:
            cr = r.headers.get("Content-Range", "")
            if "/" in cr:
                tot = cr.rsplit("/", 1)[-1].strip()
                if tot.isdigit():
                    return int(tot)
            cl = int(r.headers.get("Content-Length") or 0)
            if r.status_code in (200, 206) and cl > 0:
                return cl
    except Exception:
        pass
    return 0


def _unwrap_snap_cdn(raw: str) -> str:
    import base64
    m = re.search(r"/aps/bolt_web/([A-Za-z0-9+/=_-]{16,})", raw)
    if not m:
        return raw
    b64 = m.group(1).replace("-", "+").replace("_", "/")
    b64 += "=" * ((4 - len(b64) % 4) % 4)
    try:
        decoded = base64.b64decode(b64).decode("utf-8", errors="ignore")
        if decoded.startswith("http"):
            return decoded
    except Exception:
        pass
    return raw


def _snap_id_from_url(u: str) -> Optional[str]:
    m = re.search(r"sc-cdn\.net/[^/]+/([A-Za-z0-9_-]{12,})\.(?:27|256|1023|1034)\.", u)
    return m.group(1) if m else None


def _extract_snapchat(raw_url: str) -> dict[str, Any]:
    clean_url = raw_url.strip().split("#", 1)[0]
    sc_headers = {
        "User-Agent": (
            "Mozilla/5.0 (Linux; Android 13; SM-A127F) AppleWebKit/537.36 "
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "en-US,en;q=0.9",
        "Sec-Fetch-Mode": "navigate",
        "Sec-Fetch-Site": "none",
    }
    ck = _get_cookie_header_for("snapchat.com")
    if ck:
        sc_headers["Cookie"] = ck
    proxies = _build_requests_proxies(clean_url, force=True)

    def _fetch_html(target: str) -> tuple[int, str, str]:
        try:
            r = requests.get(target, headers=sc_headers, proxies=proxies, allow_redirects=True, timeout=14)
            return r.status_code, r.url, r.text or ""
        except Exception as exc:
            _append_log("Snapchat", f"Fetch error: {exc}")
            return 0, target, ""

    status, final_url, html = _fetch_html(clean_url)
    spot_m = re.search(r"snapchat\.com/(?:@[^/]+/)?spotlight/([A-Za-z0-9_-]{12,})", clean_url, re.IGNORECASE)
    if spot_m and (status in (0, 404) or "sc-cdn.net" not in html):
        sid = spot_m.group(1)
        es, eu, eh = _fetch_html(f"https://www.snapchat.com/spotlight/{sid}/embed")
        if es == 200 and "sc-cdn.net" in eh:
            status, final_url, html = es, eu, eh
        elif "sorry, this content is not available" in eh.lower():
            raise RuntimeError(
                "Snapchat does not expose this Spotlight on the web (\"This content is not available\"). "
                "Some Spotlights are app-only or deleted."
            )

    if status in (0, 400, 403, 429):
        reason = f"HTTP {status}" if status > 0 else "blocked / timed out"
        raise RuntimeError(
            f"Snapchat could not be reached on this network ({reason}). "
            "Connect a VPN (click the VPN button beside Settings) or add a proxy in Custom Proxy Profiles, then retry."
        )
    if status == 404:
        raise RuntimeError(
            "This Snapchat link returned HTTP 404 — it has expired, was deleted, or is restricted to the official Snapchat app."
        )

    unesc = (
        html.replace("\\/", "/")
        .replace("\\u002F", "/")
        .replace("\\u002f", "/")
        .replace("\\u0026", "&")
        .replace("&amp;", "&")
    )

    def _snap_val(obj: Any, key: str) -> str:
        if not isinstance(obj, dict):
            return ""
        v = obj.get(key)
        if isinstance(v, str):
            return v
        if isinstance(v, dict):
            return str(v.get("value") or v.get("url") or "")
        return ""

    def _snap_ts(obj: dict[str, Any]) -> int:
        raw = obj.get("timestampInSec") or obj.get("timestampMs") or obj.get("uploadTime")
        if isinstance(raw, dict):
            raw = raw.get("value")
        try:
            v = int(str(raw).strip())
            return v // 1000 if v > 10_000_000_000 else v
        except Exception:
            return 0

    def _walk_snap_lists(node: Any, out: list[dict[str, Any]]) -> None:
        if isinstance(node, dict):
            sl = node.get("snapList")
            if isinstance(sl, list) and sl:
                for so in sl:
                    if not isinstance(so, dict):
                        continue
                    su = so.get("snapUrls")
                    if not isinstance(su, dict):
                        continue
                    mu = _unwrap_snap_cdn(_snap_val(su, "mediaUrl"))
                    if not mu.startswith("http"):
                        continue
                    pv = _unwrap_snap_cdn(_snap_val(su, "mediaPreviewUrl"))
                    ml = mu.lower()
                    is_photo = (
                        ".1023.irzxsoy" in ml
                        or "popularimagestory" in ml
                        or (so.get("snapMediaType") == 0 and ".mp4" not in ml and ".1034." not in ml and ".27." not in ml)
                    )
                    sid = _snap_id_from_url(mu) or _snap_id_from_url(pv) or mu.split("?", 1)[0].rsplit("/", 1)[-1]
                    dur_ms = int(so.get("durationMs") or 0)
                    out.append({
                        "sid": sid,
                        "is_video": not is_photo,
                        "media_url": mu,
                        "thumb_url": pv,
                        "duration": dur_ms // 1000 if dur_ms > 0 else 0,
                        "timestamp_sec": _snap_ts(so),
                    })
            for val in node.values():
                _walk_snap_lists(val, out)
        elif isinstance(node, list):
            for el in node:
                _walk_snap_lists(el, out)

    # Map .256 thumbnail base prefixes -> universal zero-watermark rule (.1034 lives on exact same host+bucket as .256!)
    all_cdn = re.findall(r"https?://(?:bolt-gcdn|cf-st)\.sc-cdn\.net/[^\s\"'<>\\]+", unesc)
    thumb_bases: dict[str, str] = {}
    for raw_u in all_cdn:
        u = _unwrap_snap_cdn(raw_u)
        if ".256.irzxsoy" in u.lower():
            sid = _snap_id_from_url(u)
            if sid:
                thumb_bases[sid] = u.split(".256.", 1)[0]

    # Step 1: Parse structured `snapList` (preserves EXACT 24-hour serial order oldest -> newest!)
    structured_entries: list[dict[str, Any]] = []
    nd_m = re.search(r'<script[^>]*id="__NEXT_DATA__"[^>]*>(.*?)</script>', html, re.IGNORECASE | re.DOTALL)
    if nd_m:
        try:
            _walk_snap_lists(json.loads(nd_m.group(1)), structured_entries)
        except Exception:
            pass

    ordered_entries: list[dict[str, Any]] = []
    if structured_entries:
        seen_sids: set[str] = set()
        deduped = []
        for e in structured_entries:
            if e["sid"] not in seen_sids:
                seen_sids.add(e["sid"])
                deduped.append(e)
        now_s = int(time.time())
        active_24h = [e for e in deduped if e["timestamp_sec"] > 0 and -3600 <= (now_s - e["timestamp_sec"]) <= 90000]
        chosen = active_24h if active_24h else deduped
        if any(e["timestamp_sec"] > 0 for e in chosen):
            chosen.sort(key=lambda x: x["timestamp_sec"] if x["timestamp_sec"] > 0 else 10**18)
        ordered_entries = chosen[:40]

    # Step 2 (fallback): single document-order scan keeping photos & videos interleaved in EXACT appearance order!
    if not ordered_entries:
        seen_doc: dict[str, dict[str, Any]] = {}
        for raw_u in all_cdn:
            u = _unwrap_snap_cdn(raw_u)
            lu = u.lower()
            sid = _snap_id_from_url(u)
            if not sid or ".256.irzxsoy" in lu:
                continue
            if ".1023.irzxsoy" in lu:
                seen_doc.setdefault(sid, {"sid": sid, "is_video": False, "media_url": u.split("?", 1)[0], "thumb_url": u.split("?", 1)[0], "duration": 0, "timestamp_sec": 0})
            elif ".1034.irzxsoy" in lu:
                if sid in seen_doc:
                    seen_doc[sid]["media_url"] = u
                else:
                    seen_doc[sid] = {"sid": sid, "is_video": True, "media_url": u, "thumb_url": "", "duration": 0, "timestamp_sec": 0}
            elif ".27.irzxsoy" in lu:
                seen_doc.setdefault(sid, {"sid": sid, "is_video": True, "media_url": u, "thumb_url": "", "duration": 0, "timestamp_sec": 0})
        ordered_entries = list(seen_doc.values())[:40]

    # Apply universal clean URL upgrade rule while preserving EXACT serial order!
    story_items: list[dict[str, Any]] = []
    title_m = re.search(r"<title[^>]*>(.*?)</title>", html, re.IGNORECASE | re.DOTALL)
    raw_title = re.sub(r"\s*\|\s*Snapchat.*$", "", (title_m.group(1) if title_m else "Snapchat Snap"), flags=re.IGNORECASE).strip()
    raw_title = _clean_media_title(raw_title or "Snapchat Snap", "snapchat")

    dl_headers = {"User-Agent": BROWSER_UA, "Referer": "https://www.snapchat.com/"}
    for e in ordered_entries:
        sid = e["sid"]
        if e["is_video"]:
            best_url = e["media_url"]
            best_size = 0
            if ".27." in best_url.lower():
                candidates: list[str] = []
                tb = thumb_bases.get(sid)
                if tb:
                    candidates.append(f"{tb}.1034.IRZXSOY")
                candidates.append(f"https://cf-st.sc-cdn.net/d/{sid}.1034.IRZXSOY")
                for cand in candidates:
                    csz = _probe_head_size(cand, dl_headers)
                    if csz > 10_000:
                        best_url = cand
                        best_size = csz
                        break
            if best_size <= 0:
                best_size = _probe_head_size(best_url, dl_headers)
            thumb_u = f"{thumb_bases[sid]}.256.IRZXSOY" if sid in thumb_bases else (e["thumb_url"] or f"https://cf-st.sc-cdn.net/d/{sid}.256.IRZXSOY")
            story_items.append({
                "index": len(story_items) + 1,
                "is_video": True,
                "url": best_url,
                "preview_url": _proxy_media(best_url),
                "thumbnail": _proxy_thumb(thumb_u),
                "width": 0,
                "height": 0,
                "duration": e.get("duration") or 0,
                "filesize": best_size,
                "exact_size": best_size > 0,
                "ext": "mp4",
                "vcodec": "avc1",
                "acodec": "mp4a",
                "timestamp_sec": e.get("timestamp_sec") or 0,
            })
        else:
            purl = e["media_url"].split("?", 1)[0]
            psz = _probe_head_size(purl, dl_headers)
            story_items.append({
                "index": len(story_items) + 1,
                "is_video": False,
                "url": purl,
                "preview_url": None,
                "thumbnail": _proxy_thumb(purl),
                "width": 0,
                "height": 0,
                "duration": 0,
                "filesize": psz,
                "exact_size": psz > 0,
                "ext": "jpg",
                "vcodec": "none",
                "acodec": "none",
                "timestamp_sec": e.get("timestamp_sec") or 0,
            })

    if not story_items:
        # Fallback to yt-dlp (with proxy) before giving up
        import yt_dlp
        opts = _base_ydl_opts("snapchat")
        opts["skip_download"] = True
        try:
            with yt_dlp.YoutubeDL(opts) as ydl:
                info = ydl.extract_info(clean_url, download=False)
            if info and info.get("formats"):
                aq, rf = _build_formats_list(info["formats"])
                dur, rf = _enrich_sizes_and_duration(info["formats"], rf, info.get("duration"), "snapchat")
                return {
                    "url": raw_url,
                    "platform": "snapchat",
                    "media_type": "video",
                    "title": _clean_media_title(info.get("title"), "snapchat"),
                    "channel": info.get("uploader") or "Snapchat",
                    "duration": dur,
                    "thumbnail": _proxy_thumb(info.get("thumbnail")),
                    "has_videos": True,
                    "has_photos": False,
                    "available_qualities": aq,
                    "formats": rf,
                    "items": [],
                    "story_items": [],
                    "preview_video_url": _proxy_media(info["formats"][-1].get("url")),
                    "preview_qualities": _build_preview_qualities(info["formats"], info),
                    "chapters": [],
                    "resolved_sizes": {},
                }
        except Exception:
            pass
        raise RuntimeError(
            "Snapchat could not return media for this link. Connect a VPN (click VPN beside Settings) "
            "or add a proxy in Custom Proxy Profiles. Note: expired/app-only snaps cannot be fetched via web."
        )

    first = story_items[0]
    formats = [
        {
            "format_id": f"story-{si['index']}",
            "ext": si["ext"],
            "kind": "video+audio" if si["is_video"] else "photo",
            "width": si["width"],
            "height": si["height"],
            "fps": 0,
            "vcodec": si["vcodec"],
            "acodec": si["acodec"],
            "protocol": "https",
            "tbr": 0,
            "filesize": si["filesize"],
            "exact_size": si["exact_size"],
            "url": si["url"],
            "note": f"Story {si['index']}/{len(story_items)} · {'Clean MP4' if si['is_video'] else 'Original Photo'}",
        }
        for si in story_items
    ]
    photos = [
        {"index": i + 1, "url": si["url"], "thumbnail": si["thumbnail"], "ext": "jpg", "filesize": si["filesize"], "exact_size": si["exact_size"], "width": 0, "height": 0}
        for i, si in enumerate(s for s in story_items if not s["is_video"])
    ]
    return {
        "url": raw_url,
        "platform": "snapchat",
        "media_type": "carousel" if len(story_items) > 1 else ("video" if first["is_video"] else "photo"),
        "title": f"{raw_title} ({len(story_items)} items)" if len(story_items) > 1 else raw_title,
        "channel": "Snapchat",
        "duration": first["duration"],
        "thumbnail": first["thumbnail"],
        "has_videos": any(s["is_video"] for s in story_items),
        "has_photos": any(not s["is_video"] for s in story_items),
        "available_qualities": [],
        "formats": formats,
        "items": photos,
        "story_items": story_items,
        "preview_video_url": first["preview_url"] if first["is_video"] else None,
        "preview_qualities": [],
        "chapters": [],
        "resolved_sizes": {},
    }


def _extract_tiktok(raw_url: str) -> dict[str, Any]:
    target = raw_url.strip()
    proxies = _build_requests_proxies(target, force=True)
    headers = {"User-Agent": BROWSER_UA, "Referer": "https://www.tiktok.com/"}

    if any(k in target.lower() for k in ("vm.tiktok.com", "vt.tiktok.com", "/t/")):
        try:
            rr = requests.get(target, headers=headers, proxies=proxies, allow_redirects=True, timeout=8)
            target = rr.url.split("?", 1)[0]
        except Exception:
            pass

    data = None
    try:
        api = f"https://www.tikwm.com/api/?url={quote(target, safe='')}&hd=1"
        r = requests.get(api, headers=headers, proxies=proxies, timeout=12)
        if r.status_code == 200 and r.text.lstrip().startswith("{"):
            js = r.json()
            if js.get("code") == 0 and isinstance(js.get("data"), dict):
                data = js["data"]
    except Exception as exc:
        _append_log("TikTok", f"tikwm API error: {exc}")

    if data:
        def _abs(u: str) -> str:
            u = str(u or "").strip()
            if not u:
                return ""
            if u.startswith("http"):
                return u
            if u.startswith("//"):
                return "https:" + u
            if u.startswith("/"):
                return "https://www.tikwm.com" + u
            return u

        author_obj = data.get("author") or {}
        author = str(author_obj.get("nickname") or author_obj.get("unique_id") or "TikTok").strip()
        title = _clean_media_title(str(data.get("title") or f"TikTok by {author}"), "tiktok")
        dur = float(data.get("duration") or 0)
        cover = _abs(data.get("origin_cover") or data.get("cover"))
        images = [_abs(x) for x in (data.get("images") or []) if _abs(x).startswith("http")]
        hd_url = _abs(data.get("hdplay"))
        sd_url = _abs(data.get("play"))
        hd_size = int(data.get("hd_size") or 0)
        sd_size = int(data.get("size") or 0)
        music_url = _abs(data.get("music"))

        formats: list[dict[str, Any]] = []
        if not images:
            if hd_url:
                formats.append({
                    "format_id": "tt-hd", "ext": "mp4", "kind": "video+audio",
                    "width": 1080, "height": 1920, "fps": 30, "vcodec": "avc1", "acodec": "mp4a",
                    "protocol": "https", "tbr": round((hd_size * 8) / (dur * 1000), 1) if hd_size and dur else 0,
                    "filesize": hd_size, "exact_size": hd_size > 0, "url": hd_url, "note": "HD · No Watermark",
                })
            if sd_url and sd_url != hd_url:
                formats.append({
                    "format_id": "tt-sd", "ext": "mp4", "kind": "video+audio",
                    "width": 720, "height": 1280, "fps": 30, "vcodec": "avc1", "acodec": "mp4a",
                    "protocol": "https", "tbr": round((sd_size * 8) / (dur * 1000), 1) if sd_size and dur else 0,
                    "filesize": sd_size, "exact_size": sd_size > 0, "url": sd_url, "note": "SD · No Watermark",
                })
        if music_url:
            msz = _probe_head_size(music_url, headers)
            formats.append({
                "format_id": "tt-audio", "ext": "mp3", "kind": "audio",
                "width": 0, "height": 0, "fps": 0, "vcodec": "none", "acodec": "mp3",
                "protocol": "https", "tbr": 128, "filesize": msz, "exact_size": msz > 0, "url": music_url, "note": "Original Audio",
            })

        photos = []
        for idx, iu in enumerate(images[:35], 1):
            isz = _probe_head_size(iu, headers)
            photos.append({
                "index": idx, "url": iu, "thumbnail": _proxy_thumb(iu),
                "ext": "jpg", "filesize": isz, "exact_size": isz > 0, "width": 0, "height": 0,
            })

        best_vid = next((f["url"] for f in formats if f["kind"] == "video+audio"), None)
        return {
            "url": raw_url,
            "platform": "tiktok",
            "media_type": "carousel" if len(photos) > 1 else ("photo" if photos else "video"),
            "title": title,
            "channel": author,
            "duration": dur,
            "thumbnail": _proxy_thumb(cover or (photos[0]["url"] if photos else None)),
            "has_videos": bool(best_vid),
            "has_photos": bool(photos),
            "available_qualities": [1080] if hd_url and not images else ([720] if sd_url and not images else []),
            "formats": formats,
            "items": photos,
            "story_items": [],
            "preview_video_url": _proxy_media(best_vid) if best_vid else None,
            "preview_qualities": [],
            "chapters": [],
            "resolved_sizes": {},
        }

    # Fallback to yt-dlp (with proxy) before surfacing clear VPN guidance
    import yt_dlp
    opts = _base_ydl_opts("tiktok")
    opts["skip_download"] = True
    try:
        with yt_dlp.YoutubeDL(opts) as ydl:
            info = ydl.extract_info(target, download=False)
        if info and info.get("formats"):
            aq, rf = _build_formats_list(info["formats"])
            dur, rf = _enrich_sizes_and_duration(info["formats"], rf, info.get("duration"), "tiktok")
            return {
                "url": raw_url,
                "platform": "tiktok",
                "media_type": "video",
                "title": _clean_media_title(info.get("title"), "tiktok"),
                "channel": info.get("uploader") or "TikTok",
                "duration": dur,
                "thumbnail": _proxy_thumb(info.get("thumbnail")),
                "has_videos": True,
                "has_photos": False,
                "available_qualities": aq,
                "formats": rf,
                "items": [],
                "story_items": [],
                "preview_video_url": _proxy_media(info["formats"][-1].get("url")),
                "preview_qualities": _build_preview_qualities(info["formats"], info),
                "chapters": [],
                "resolved_sizes": {},
            }
    except Exception as exc:
        _append_log("TikTok", f"yt-dlp fallback error: {exc}")

    raise RuntimeError(
        "TikTok is blocked or unreachable on this network. Connect a VPN to a TikTok-allowed country "
        "(click the VPN button beside Settings) or add a proxy in Custom Proxy Profiles, then retry."
    )


def _extract_facebook_stories(raw_url: str) -> dict[str, Any]:
    target = raw_url.strip().split("#", 1)[0]
    fb_headers = {
        "User-Agent": (
            "Mozilla/5.0 (Linux; Android 13; SM-A127F) AppleWebKit/537.36 "
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "en-US,en;q=0.9",
        "Referer": "https://www.facebook.com/",
    }
    ck = _get_cookie_header_for("facebook.com")
    if ck:
        fb_headers["Cookie"] = ck
    logged_in = _cookie_platforms_status().get("fb", False)

    try:
        r = requests.get(target, headers=fb_headers, allow_redirects=True, timeout=14)
        html = r.text or ""
        target = r.url or target
    except Exception:
        html = ""

    def _clean_u(s: str) -> str:
        return s.replace("\\/", "/").replace("\\u0026", "&").replace("&amp;", "&").replace("\\u0025", "%").strip()

    vids: dict[str, str] = {}
    for m in re.finditer(r'"(?:browser_native_hd_url|playable_url_quality_hd|hd_src(?:_no_ratelimit)?)"\s*:\s*"(https?:[^"]+)"', html):
        u = _clean_u(m.group(1))
        key = u.split("?", 1)[0].rsplit("/", 1)[-1][:64]
        vids[key] = u
    for m in re.finditer(r'"(?:browser_native_sd_url|playable_url|sd_src(?:_no_ratelimit)?)"\s*:\s*"(https?:[^"]+)"', html):
        u = _clean_u(m.group(1))
        key = u.split("?", 1)[0].rsplit("/", 1)[-1][:64]
        vids.setdefault(key, u)

    photos: list[str] = []
    seen_pk: set[str] = set()
    for m in re.finditer(r'"(?:uri|url)"\s*:\s*"(https?:\\?/\\?/scontent[^"]+)"', html):
        u = _clean_u(m.group(1))
        lu = u.lower()
        if any(x in lu for x in (".mp4", "emoji", "/rsrc.php", "static.xx.fbcdn")):
            continue
        if re.search(r"[sp](?:32|36|40|48|50|60|64|72|80|96|100|120)x(?:32|36|40|48|50|60|64|72|80|96|100|120)", lu):
            continue
        pk = u.split("?", 1)[0].rsplit("/", 1)[-1][:64]
        if pk not in seen_pk:
            seen_pk.add(pk)
            photos.append(u)

    story_items: list[dict[str, Any]] = []
    for u in list(vids.values())[:25]:
        sz = _probe_head_size(u, fb_headers)
        story_items.append({
            "index": len(story_items) + 1, "is_video": True, "url": u,
            "preview_url": _proxy_media(u), "thumbnail": _proxy_thumb(photos[0]) if photos else None,
            "width": 0, "height": 0, "duration": 0, "filesize": sz, "exact_size": sz > 0,
            "ext": "mp4", "vcodec": "avc1", "acodec": "mp4a",
        })
    for u in photos[:20]:
        sz = _probe_head_size(u, fb_headers)
        if not vids or sz >= 40_000:
            story_items.append({
                "index": len(story_items) + 1, "is_video": False, "url": u,
                "preview_url": None, "thumbnail": _proxy_thumb(u),
                "width": 0, "height": 0, "duration": 0, "filesize": sz, "exact_size": sz > 0,
                "ext": "jpg", "vcodec": "none", "acodec": "none",
            })

    if not story_items:
        if not logged_in:
            raise RuntimeError(
                "Facebook Stories require login. Open Cookies / Settings → upload a cookies.txt exported from Facebook, then retry."
            )
        raise RuntimeError(
            "No active Facebook Stories found for this link. The story may have expired (24h limit) or isn't visible to this account."
        )

    first = story_items[0]
    formats = [
        {
            "format_id": f"story-{si['index']}", "ext": si["ext"],
            "kind": "video+audio" if si["is_video"] else "photo",
            "width": 0, "height": 0, "fps": 0, "vcodec": si["vcodec"], "acodec": si["acodec"],
            "protocol": "https", "tbr": 0, "filesize": si["filesize"], "exact_size": si["exact_size"],
            "url": si["url"], "note": f"Story {si['index']}/{len(story_items)} · {'Original MP4' if si['is_video'] else 'Original Photo'}",
        }
        for si in story_items
    ]
    photo_list = [
        {"index": i + 1, "url": si["url"], "thumbnail": si["thumbnail"], "ext": "jpg", "filesize": si["filesize"], "exact_size": si["exact_size"], "width": 0, "height": 0}
        for i, si in enumerate(s for s in story_items if not s["is_video"])
    ]
    return {
        "url": raw_url,
        "platform": "facebook",
        "media_type": "carousel" if len(story_items) > 1 else ("video" if first["is_video"] else "photo"),
        "title": f"Facebook Story ({len(story_items)} items)" if len(story_items) > 1 else "Facebook Story",
        "channel": "Facebook",
        "duration": 0,
        "thumbnail": first["thumbnail"],
        "has_videos": any(s["is_video"] for s in story_items),
        "has_photos": any(not s["is_video"] for s in story_items),
        "available_qualities": [],
        "formats": formats,
        "items": photo_list,
        "story_items": story_items,
        "preview_video_url": first["preview_url"] if first["is_video"] else None,
        "preview_qualities": [],
        "chapters": [],
        "resolved_sizes": {},
    }


def _extract_info_sync(url: str, platform: str) -> dict[str, Any]:
    import yt_dlp

    if platform == "spotify":
        return _fetch_spotify_track(url)

    if platform == "snapchat":
        return _extract_snapchat(url)

    if platform == "tiktok":
        return _extract_tiktok(url)

    if platform == "facebook" and ("/stories/" in url.lower() or "/share/s/" in url.lower()):
        return _extract_facebook_stories(url)

    if platform == "youtube" and _is_youtube_post_url(url):
        return _fetch_youtube_post(url)

    if platform == "instagram":
        url = _resolve_instagram_share(url)
    elif platform == "facebook":
        url = _resolve_facebook_share(url)

    ydl_error: Optional[str] = None
    cookie_db_locked = False
    info: Optional[dict[str, Any]] = None

    opts = _base_ydl_opts(platform)
    opts["skip_download"] = True
    # Essential for Instagram/Facebook photo-only posts & carousels (yt-dlp returns all photo URLs in thumbnails!)
    if platform in {"instagram", "facebook", "twitter"}:
        opts["ignore_no_formats_error"] = True

    try:
        with yt_dlp.YoutubeDL(opts) as ydl:
            info = ydl.extract_info(url, download=False)
    except Exception as exc:
        ydl_error = re.sub(r"\x1b\[[0-9;]*m", "", str(exc))
        # Auto-retry WITHOUT browser DB cookies if Chrome/Edge/Brave locked its cookie DB on Windows!
        if "cookiesfrombrowser" in opts and _is_cookie_lock_error(ydl_error):
            cookie_db_locked = True
            retry_opts = dict(opts)
            retry_opts.pop("cookiesfrombrowser", None)
            try:
                with yt_dlp.YoutubeDL(retry_opts) as ydl:
                    info = ydl.extract_info(url, download=False)
                ydl_error = None
            except Exception as retry_exc:
                ydl_error = re.sub(r"\x1b\[[0-9;]*m", "", str(retry_exc))

    # For Twitter/X, augment or fall back to FxTwitter (handles 1–4 photos & mixed carousels without login!)
    fx_info = _fetch_fxtwitter(url) if platform == "twitter" else None
    if fx_info and (not info or fx_info.get("has_photos")):
        # If yt-dlp also succeeded with video formats, keep its video formats, exact sizes & preview qualities attached
        if info and info.get("formats"):
            aq, rf = _build_formats_list(info["formats"])
            dur, rf = _enrich_sizes_and_duration(info["formats"], rf, fx_info.get("duration"), platform)
            fx_info["duration"] = dur
            fx_info["available_qualities"] = aq
            fx_info["formats"] = rf
            fx_info["has_videos"] = True
            fx_info["preview_qualities"] = _build_preview_qualities(info["formats"], info)
            try:
                with yt_dlp.YoutubeDL(_base_ydl_opts(platform)) as ydl_sel:
                    fx_info["resolved_sizes"] = _compute_resolved_sizes(ydl_sel, info["formats"], aq, dur, platform, rf)
            except Exception:
                fx_info["resolved_sizes"] = {}
        if fx_info.get("items"):
            fx_info["items"] = _enrich_photo_sizes(fx_info["items"], platform)
        if fx_info.get("preview_video_url"):
            fx_info["preview_video_url"] = _proxy_media(fx_info["preview_video_url"])
        return fx_info

    # For non-YouTube URLs, clean "Video by ..." prefix from title
    clean_raw_title = (
        re.sub(r"^(?:video|reel|photo|post|clip)\s+by\s+[^:\-|\n]{1,60}(?:\s*[:\-|]\s*|\s*$)", "", str(info.get("title") or ""), flags=re.IGNORECASE).strip()
        if info else ""
    )
    if info:
        entries = info.get("entries")
        if entries:
            valid_entries = [e for e in entries if e]
            if not valid_entries:
                info = None
            elif len(valid_entries) > 1 and platform != "youtube":
                # Mixed Photo + Video Carousel post (Instagram / Facebook multi-item):
                # Preserve ALL photos AND ALL videos in exact serial order, guarantee video+audio on every video,
                # and list ALL proper raw formats across every item!
                items: list[dict[str, Any]] = []
                story_items: list[dict[str, Any]] = []
                all_raw_formats: list[dict[str, Any]] = []
                first_video_entry = None
                for i, e in enumerate(valid_entries, start=1):
                    fmts = [f for f in (e.get("formats") or []) if f.get("url") or f.get("format_id")]
                    is_vid = bool(fmts) or bool(e.get("duration")) or ((e.get("ext") or "").lower() in {"mp4", "webm", "mov"})
                    if is_vid and not first_video_entry:
                        first_video_entry = e
                    item_num = len(story_items) + 1
                    if is_vid:
                        e_aq, e_rf = _build_formats_list(fmts)
                        e_dur = float(e["duration"]) if e.get("duration") else None
                        e_dur, e_rf = _enrich_sizes_and_duration(fmts, e_rf, e_dur, platform)
                        # Guarantee video+audio: prefer muxed MP4; otherwise pair best video-only + best audio!
                        muxed = [f for f in e_rf if f.get("kind") == "video+audio" and f.get("url")]
                        vid_only = [f for f in e_rf if f.get("kind") == "video" and f.get("url")]
                        aud_only = sorted([f for f in e_rf if f.get("kind") == "audio" and f.get("url")], key=lambda x: x.get("tbr") or 0, reverse=True)
                        picked_v = (
                            sorted(muxed, key=lambda x: (x.get("height") or 0, x.get("filesize") or 0, x.get("tbr") or 0), reverse=True)[0]
                            if muxed else (
                                sorted(vid_only, key=lambda x: (1 if str(x.get("vcodec") or "").startswith("avc") else 0, x.get("height") or 0, x.get("filesize") or 0), reverse=True)[0]
                                if vid_only else None
                            )
                        )
                        direct_url = (picked_v or {}).get("url") or e.get("url") or ""
                        pair_audio_url = aud_only[0]["url"] if (picked_v and picked_v.get("kind") == "video" and aud_only) else None
                        thumb_url = _proxy_thumb(e.get("thumbnail") or _best_photo_url_from_entry(e))
                        if not direct_url:
                            continue
                        tot_sz = int((picked_v or {}).get("filesize") or 0) + (int(aud_only[0].get("filesize") or 0) if pair_audio_url else 0)
                        for ef in e_rf:
                            ef_copy = dict(ef)
                            ef_copy["format_id"] = f"item-{item_num}-{ef['format_id']}"
                            ef_copy["note"] = f"Item {item_num}/{len(valid_entries)}"
                            if ef.get("kind") == "video" and aud_only:
                                ef_copy["audio_url"] = aud_only[0]["url"]
                            all_raw_formats.append(ef_copy)
                        items.append({
                            "index": item_num,
                            "type": "video",
                            "url": direct_url,
                            "audio_url": pair_audio_url,
                            "thumbnail": thumb_url,
                            "width": (picked_v or {}).get("width") or e.get("width"),
                            "height": (picked_v or {}).get("height") or e.get("height"),
                            "ext": ((picked_v or {}).get("ext") or "mp4").lower(),
                            "duration": e_dur,
                            "filesize": tot_sz or None,
                        })
                        story_items.append({
                            "index": item_num,
                            "is_video": True,
                            "url": direct_url,
                            "audio_url": pair_audio_url,
                            "preview_url": _proxy_media(direct_url),
                            "thumbnail": thumb_url,
                            "width": (picked_v or {}).get("width") or e.get("width") or 0,
                            "height": (picked_v or {}).get("height") or e.get("height") or 0,
                            "duration": e_dur or 0,
                            "filesize": tot_sz,
                            "exact_size": tot_sz > 0,
                            "ext": "mp4",
                            "vcodec": (picked_v or {}).get("vcodec") or "avc1",
                            "acodec": (aud_only[0].get("acodec") if pair_audio_url else (picked_v or {}).get("acodec")) or "none",
                            "has_audio": bool(pair_audio_url or (picked_v or {}).get("kind") == "video+audio" or aud_only),
                            "timestamp_sec": 0,
                        })
                    else:
                        direct_url = _best_photo_url_from_entry(e) or ""
                        if not direct_url:
                            continue
                        thumb_url = _proxy_thumb(direct_url)
                        items.append({
                            "index": item_num,
                            "type": "photo",
                            "url": direct_url,
                            "thumbnail": thumb_url,
                            "width": e.get("width"),
                            "height": e.get("height"),
                            "ext": (e.get("ext") or "jpg").lower(),
                            "duration": None,
                            "filesize": e.get("filesize") or e.get("filesize_approx"),
                        })
                        all_raw_formats.append({
                            "format_id": f"story-{item_num}",
                            "ext": "jpg",
                            "kind": "photo",
                            "width": e.get("width") or 0,
                            "height": e.get("height") or 0,
                            "fps": 0,
                            "vcodec": "none",
                            "acodec": "none",
                            "protocol": "https",
                            "tbr": 0,
                            "filesize": e.get("filesize") or e.get("filesize_approx") or 0,
                            "exact_size": False,
                            "url": direct_url,
                            "note": f"Item {item_num}/{len(valid_entries)} · Original Photo",
                        })
                        story_items.append({
                            "index": item_num,
                            "is_video": False,
                            "url": direct_url,
                            "audio_url": None,
                            "preview_url": None,
                            "thumbnail": thumb_url,
                            "width": e.get("width") or 0,
                            "height": e.get("height") or 0,
                            "duration": 0,
                            "filesize": e.get("filesize") or e.get("filesize_approx") or 0,
                            "exact_size": False,
                            "ext": "jpg",
                            "vcodec": "none",
                            "acodec": "none",
                            "timestamp_sec": 0,
                        })
                aq, rf_first = _build_formats_list(first_video_entry.get("formats", [])) if first_video_entry else ([], [])
                dur = float(first_video_entry["duration"]) if (first_video_entry and first_video_entry.get("duration")) else None
                if first_video_entry:
                    dur, rf_first = _enrich_sizes_and_duration(first_video_entry.get("formats", []), rf_first, dur, platform)
                items = _enrich_photo_sizes(items, platform)
                # Sync probed photo sizes back to story_items & all_raw_formats
                size_by_url = {it["url"]: (it.get("filesize") or 0) for it in items}
                for si in story_items:
                    if not si["is_video"] and size_by_url.get(si["url"], 0) > 0:
                        si["filesize"] = size_by_url[si["url"]]
                        si["exact_size"] = True
                for rf_row in all_raw_formats:
                    if rf_row.get("kind") == "photo" and size_by_url.get(rf_row.get("url"), 0) > 0:
                        rf_row["filesize"] = size_by_url[rf_row["url"]]
                        rf_row["exact_size"] = True
                preview_video_url = _pick_preview_video_url(first_video_entry.get("formats", []), first_video_entry) if first_video_entry else None
                preview_qualities = _build_preview_qualities(first_video_entry.get("formats", []), first_video_entry) if first_video_entry else []
                resolved_sizes_car: dict[str, dict[str, Any]] = {}
                if first_video_entry and first_video_entry.get("formats"):
                    try:
                        with yt_dlp.YoutubeDL(_base_ydl_opts(platform)) as ydl_sel:
                            resolved_sizes_car = _compute_resolved_sizes(ydl_sel, first_video_entry["formats"], aq, dur, platform, rf_first)
                    except Exception:
                        resolved_sizes_car = {}
                thumb = _proxy_thumb(info.get("thumbnail") or (items[0]["thumbnail"] if items else None))
                raw_ch = info.get("uploader") or info.get("channel") or platform.capitalize()
                clean_title = _clean_media_title(info.get("title"), platform, raw_ch)
                return {
                    "id": info.get("id") or _extract_video_id(url),
                    "platform": platform,
                    "media_type": "carousel",
                    "url": info.get("webpage_url") or url,
                    "title": clean_title,
                    "channel": raw_ch,
                    "duration": dur,
                    "is_live": False,
                    "thumbnail": thumb,
                    "view_count": info.get("view_count"),
                    "upload_date": info.get("upload_date"),
                    "available_qualities": aq,
                    "chapters": [],
                    "formats": all_raw_formats or rf_first,
                    "resolved_sizes": resolved_sizes_car,
                    "items": items,
                    "story_items": story_items,
                    "has_photos": any(it["type"] == "photo" for it in items),
                    "has_videos": any(it["type"] == "video" for it in items),
                    "preview_video_url": preview_video_url,
                    "preview_qualities": preview_qualities,
                }
            else:
                info = valid_entries[0]

    if info:
        formats_raw = info.get("formats") or []
        available_qualities, raw_formats = _build_formats_list(formats_raw)

        # Handle single photo-only posts (e.g., Instagram /p/... single image with zero video formats!)
        if not raw_formats and platform in {"instagram", "facebook", "twitter"}:
            single_photo_url = _best_photo_url_from_entry(info)
            if single_photo_url and _is_allowed_media_cdn(single_photo_url):
                raw_ch = info.get("uploader") or info.get("channel") or platform.capitalize()
                clean_title = _clean_media_title(info.get("title"), platform, raw_ch)
                photo_items = _enrich_photo_sizes(
                    [
                        {
                            "index": 1,
                            "type": "photo",
                            "url": single_photo_url,
                            "thumbnail": _proxy_thumb(single_photo_url),
                            "width": info.get("width"),
                            "height": info.get("height"),
                            "ext": "jpg",
                            "duration": None,
                            "filesize": None,
                        }
                    ],
                    platform,
                )
                return {
                    "id": info.get("id") or _extract_video_id(url),
                    "platform": platform,
                    "media_type": "photo",
                    "url": info.get("webpage_url") or url,
                    "title": clean_title,
                    "channel": raw_ch,
                    "duration": None,
                    "is_live": False,
                    "thumbnail": _proxy_thumb(single_photo_url),
                    "view_count": info.get("view_count") or info.get("like_count"),
                    "upload_date": info.get("upload_date"),
                    "available_qualities": [],
                    "chapters": [],
                    "formats": [],
                    "items": photo_items,
                    "has_photos": True,
                    "has_videos": False,
                    "preview_video_url": None,
                }

        duration = float(info["duration"]) if info.get("duration") is not None else None
        duration, raw_formats = _enrich_sizes_and_duration(formats_raw, raw_formats, duration, platform)

        chapters = []
        for ch in info.get("chapters") or []:
            if ch.get("start_time") is not None and ch.get("end_time") is not None:
                chapters.append(
                    {
                        "title": ch.get("title") or "Chapter",
                        "start_time": float(ch["start_time"]),
                        "end_time": float(ch["end_time"]),
                    }
                )
        if not chapters and info.get("description"):
            chapters = _parse_chapters_from_description(str(info.get("description") or ""), duration)

        thumbnail = info.get("thumbnail")
        if not thumbnail and info.get("thumbnails"):
            thumbnail = info["thumbnails"][-1].get("url")

        # Pick best muxed video+audio URL for preview on ALL platforms (including YouTube!)
        # Guarantees 100% of videos play even when YouTube embedding is disabled or blocked on localhost.
        preview_video_url = _pick_preview_video_url(formats_raw, info)
        preview_qualities = _build_preview_qualities(formats_raw, info)
        resolved_sizes: dict[str, dict[str, Any]] = {}
        try:
            with yt_dlp.YoutubeDL(_base_ydl_opts(platform)) as ydl_sel:
                resolved_sizes = _compute_resolved_sizes(ydl_sel, formats_raw, available_qualities, duration, platform, raw_formats)
        except Exception:
            resolved_sizes = {}
        raw_ch = info.get("uploader") or info.get("channel") or platform.capitalize()
        clean_title = _clean_media_title(info.get("title") or clean_raw_title, platform, raw_ch)

        return {
            "id": info.get("id") or _extract_video_id(url),
            "platform": platform,
            "media_type": "video",
            "url": info.get("webpage_url") or url,
            "title": clean_title,
            "channel": raw_ch,
            "duration": duration,
            "is_live": bool(info.get("is_live")),
            "thumbnail": _proxy_thumb(thumbnail),
            "view_count": info.get("view_count"),
            "upload_date": info.get("upload_date"),
            "available_qualities": available_qualities,
            "chapters": chapters,
            "formats": raw_formats,
            "resolved_sizes": resolved_sizes,
            "playable_in_embed": info.get("playable_in_embed", True) if platform == "youtube" else False,
            "items": [],
            "has_photos": False,
            "has_videos": True,
            "preview_video_url": preview_video_url,
            "preview_qualities": preview_qualities,
        }

    # Fall back to gallery-dl for Instagram/Facebook/Twitter photo & carousel posts
    if platform in {"instagram", "facebook", "twitter"}:
        gdl = _fetch_gallery_dl(url, platform)
        if gdl:
            if gdl.get("items"):
                gdl["items"] = _enrich_photo_sizes(gdl["items"], platform)
            if gdl.get("preview_video_url"):
                gdl["preview_video_url"] = _proxy_media(gdl["preview_video_url"])
            return gdl

    # Final HTML fallback for public Facebook photo posts
    if platform == "facebook":
        fb_html = _fetch_facebook_post_html(url)
        if fb_html:
            return fb_html

    detail = ydl_error or f"Could not retrieve media from {platform.capitalize()}."
    if cookie_db_locked or _is_cookie_lock_error(detail):
        detail = (
            "Chrome/Edge locks its cookie database while open on Windows. "
            "Click 'Cookies' in the top bar and switch to 'None' (for public posts), "
            "'Firefox', or upload a 'cookies.txt' file."
        )
    elif platform in {"instagram", "facebook"} and _looks_like_auth_error(detail):
        detail = (
            f"{platform.capitalize()} requires login/cookies to access this post. "
            "Click the 'Cookies' button in the top bar to load a cookies.txt file or Firefox session."
        )
    raise HTTPException(status_code=422, detail=detail)


def _probe_codecs(ffmpeg_path: str, file_path: Path) -> tuple[Optional[str], Optional[str]]:
    ffprobe_path = _find_binary("ffprobe")
    if not ffprobe_path:
        return None, None
    try:
        res = subprocess.run(
            [
                ffprobe_path,
                "-v",
                "error",
                "-show_entries",
                "stream=codec_type,codec_name",
                "-of",
                "json",
                str(file_path),
            ],
            capture_output=True,
            text=True,
            timeout=15,
            check=False,
        )
        data = json.loads(res.stdout or "{}")
        vcodec = None
        acodec = None
        for s in data.get("streams", []):
            if s.get("codec_type") == "video" and not vcodec:
                vcodec = s.get("codec_name")
            elif s.get("codec_type") == "audio" and not acodec:
                acodec = s.get("codec_name")
        return vcodec, acodec
    except Exception:
        return None, None


def _run_ffmpeg(cmd: list[str], cancel_event: threading.Event, progress_cb=None, duration: Optional[float] = None) -> None:
    proc = subprocess.Popen(
        cmd,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    stderr_lines: list[str] = []

    def _read_stderr() -> None:
        assert proc.stderr is not None
        for line in proc.stderr:
            stderr_lines.append(line)
            if len(stderr_lines) > 80:
                stderr_lines.pop(0)
            if progress_cb and duration and duration > 0:
                m = re.search(r"time=(\d+):(\d+):(\d+(?:\.\d+)?)", line)
                if m:
                    secs = int(m.group(1)) * 3600 + int(m.group(2)) * 60 + float(m.group(3))
                    pct = min(98.0, max(1.0, (secs / duration) * 100.0))
                    sm = re.search(r"speed=\s*([\d.]+x)", line)
                    spd = sm.group(1) if sm else None
                    eta = None
                    if sm:
                        try:
                            factor = float(sm.group(1).rstrip("x"))
                            if factor > 0:
                                eta = max(0.0, (duration - secs) / factor)
                        except ValueError:
                            pass
                    try:
                        progress_cb(pct, spd, eta)
                    except TypeError:
                        progress_cb(pct)

    t = threading.Thread(target=_read_stderr, daemon=True)
    t.start()

    while proc.poll() is None:
        if cancel_event.is_set():
            proc.terminate()
            try:
                proc.wait(timeout=3)
            except subprocess.TimeoutExpired:
                proc.kill()
            raise RuntimeError("CANCELLED")
        time.sleep(0.15)

    t.join(timeout=2)
    if proc.returncode != 0:
        tail = "".join(stderr_lines[-12:]).strip()
        raise RuntimeError(f"FFmpeg failed (code {proc.returncode}): {tail or 'Unknown error'}")


@dataclass
class DownloadJob:
    id: str
    url: str
    status: str = "queued"
    stage_label: str = "Queued"
    percent: float = 0.0
    speed: Optional[str] = None
    eta: Optional[str] = None
    downloaded_bytes: int = 0
    total_bytes: Optional[int] = None
    filename: Optional[str] = None
    file_path: Optional[str] = None
    file_size: Optional[int] = None
    download_url: Optional[str] = None
    error: Optional[str] = None
    title: Optional[str] = None
    media_mode: str = "video"
    output_ext: str = ""
    created_at: float = field(default_factory=time.time)
    cancel_event: threading.Event = field(default_factory=threading.Event)
    subscribers: list[asyncio.Queue[dict[str, Any]]] = field(default_factory=list)
    _lock: threading.Lock = field(default_factory=threading.Lock)

    def snapshot(self) -> dict[str, Any]:
        return {
            "id": self.id,
            "status": self.status,
            "stage_label": self.stage_label,
            "percent": round(self.percent, 1),
            "speed": self.speed,
            "eta": self.eta,
            "downloaded_bytes": self.downloaded_bytes,
            "total_bytes": self.total_bytes,
            "filename": self.filename,
            "file_size": self.file_size,
            "download_url": self.download_url,
            "error": self.error,
            "title": self.title,
            "ext": self.output_ext,
            "created_at": self.created_at,
        }


class InfoRequest(BaseModel):
    url: str


class CookieSaveRequest(BaseModel):
    mode: Literal["none", "file", "firefox", "chrome", "edge", "brave"] = "none"
    content: Optional[str] = None


class PhotoItemInput(BaseModel):
    url: str
    index: int = 1
    ext: str = "jpg"


class DownloadRequest(BaseModel):
    url: str
    mode: Literal["video", "audio", "raw", "photo"] = "video"
    output_format: str = "mp4"
    quality: str = "1080"
    audio_bitrate: str = "192"
    raw_format_id: Optional[str] = None
    start_time: Optional[str] = None
    end_time: Optional[str] = None
    accurate_cut: bool = True
    compatible_mp4: bool = False
    gif_fps: int = Field(default=12, ge=5, le=24)
    gif_width: int = Field(default=640, ge=240, le=1280)
    # Photo, Direct & Spotify options
    title_hint: Optional[str] = None
    duration_hint: Optional[float] = None
    selected_format_id: Optional[str] = None
    matched_url: Optional[str] = None
    direct_url: Optional[str] = None
    audio_url: Optional[str] = None
    item_index: Optional[int] = None
    spotify_meta: Optional[dict[str, Any]] = None
    photo_items: list[PhotoItemInput] = Field(default_factory=list)
    photo_quality: int = Field(default=92, ge=50, le=100)
    zip_photos: bool = True


app = FastAPI(title="ClipFetch — Multi-Platform Media Downloader")
app.mount("/static", StaticFiles(directory=str(STATIC_DIR)), name="static")

JOBS: dict[str, DownloadJob] = {}
JOBS_LOCK = threading.Lock()
MAIN_LOOP: Optional[asyncio.AbstractEventLoop] = None


@app.on_event("startup")
async def on_startup() -> None:
    global MAIN_LOOP
    MAIN_LOOP = asyncio.get_running_loop()


def _emit(job: DownloadJob, force: bool = False) -> None:
    now = time.monotonic()
    last = getattr(job, "_last_emit", 0.0)
    if not force and job.status == "downloading" and (now - last) < 0.12:
        return
    job._last_emit = now  # type: ignore[attr-defined]
    snap = job.snapshot()
    with job._lock:
        queues = list(job.subscribers)
    if MAIN_LOOP is None:
        return
    for q in queues:
        try:
            MAIN_LOOP.call_soon_threadsafe(q.put_nowait, snap)
        except Exception:
            pass


def _format_speed(bps: Optional[float]) -> Optional[str]:
    if not bps or bps <= 0:
        return None
    if bps >= 1024 * 1024:
        return f"{bps / (1024 * 1024):.1f} MB/s"
    if bps >= 1024:
        return f"{bps / 1024:.0f} KB/s"
    return f"{bps:.0f} B/s"


def _format_eta(seconds: Optional[float]) -> Optional[str]:
    if seconds is None or seconds < 0:
        return None
    s = int(round(seconds))
    h, rem = divmod(s, 3600)
    m, sec = divmod(rem, 60)
    if h > 0:
        return f"{h}:{m:02d}:{sec:02d}"
    return f"{m}:{sec:02d}"


def _build_format_selector(req: DownloadRequest, platform: str) -> str:
    fmt = req.output_format.lower().strip()
    if req.mode == "raw":
        if not req.raw_format_id or not re.fullmatch(r"[A-Za-z0-9_.\-+]+", req.raw_format_id.strip()):
            raise HTTPException(status_code=400, detail="Invalid raw format ID.")
        return req.raw_format_id.strip()

    # If the frontend passed the exact pre-resolved format_id from /api/info, use it directly
    # so the downloaded file size matches the displayed size exactly!
    if req.selected_format_id and re.fullmatch(r"[A-Za-z0-9_.\-+]+", req.selected_format_id.strip()):
        return req.selected_format_id.strip()

    if req.mode == "audio":
        if platform in {"youtube", "spotify"}:
            if fmt == "m4a":
                return "bestaudio[ext=m4a][vcodec=none]/bestaudio[acodec^=mp4a][vcodec=none]/bestaudio[vcodec=none]"
            if fmt == "opus":
                return "bestaudio[acodec=opus][vcodec=none]/bestaudio[vcodec=none]"
            return "bestaudio[ext=webm][vcodec=none]/bestaudio[vcodec=none]"
        return "bestaudio[vcodec=none]/bestaudio/best"

    height_filter = ""
    if req.quality != "best":
        h = int(req.quality)
        height_filter = f"[height<={h}]"

    # Prefer direct HTTPS DASH streams (exact filesize + faster chunked downloads) over HLS m3u8
    if fmt == "mp4" and req.compatible_mp4:
        return (
            f"bestvideo[vcodec^=avc][protocol=https]{height_filter}+bestaudio[ext=m4a][protocol=https]/"
            f"bestvideo[vcodec^=avc]{height_filter}+bestaudio[ext=m4a]/"
            f"bestvideo[ext=mp4]{height_filter}+bestaudio[ext=m4a]/"
            f"bestvideo{height_filter}+bestaudio/best{height_filter}/best"
        )
    if fmt == "mp4":
        return (
            f"bestvideo[ext=mp4][protocol=https]{height_filter}+bestaudio[ext=m4a][protocol=https]/"
            f"bestvideo[ext=mp4]{height_filter}+bestaudio[ext=m4a]/"
            f"bestvideo{height_filter}+bestaudio/best{height_filter}/best"
        )
    if fmt == "webm":
        return (
            f"bestvideo[ext=webm][protocol=https]{height_filter}+bestaudio[ext=webm][protocol=https]/"
            f"bestvideo[ext=webm]{height_filter}+bestaudio[ext=webm]/"
            f"bestvideo{height_filter}+bestaudio/best{height_filter}/best"
        )
    return (
        f"bestvideo[protocol=https]{height_filter}+bestaudio[protocol=https]/"
        f"bestvideo{height_filter}+bestaudio/best{height_filter}/best"
    )


def _save_converted_image(raw_bytes: bytes, target_stem: str, output_fmt: str, original_ext: str, quality: int, out_dir: Path) -> Path:
    from PIL import Image, ImageOps

    fmt = output_fmt.lower().strip()
    if fmt == "original":
        ext = original_ext.lower().lstrip(".")
        if ext not in {"jpg", "jpeg", "png", "webp", "gif", "bmp", "tiff"}:
            ext = "jpg"
        dest = _unique_path(out_dir, target_stem, ext)
        dest.write_bytes(raw_bytes)
        return dest

    img = Image.open(BytesIO(raw_bytes))
    img = ImageOps.exif_transpose(img)

    if fmt == "jpg":
        if img.mode in {"RGBA", "LA", "P"}:
            bg = Image.new("RGB", img.size, (255, 255, 255))
            if img.mode == "P":
                img = img.convert("RGBA")
            bg.paste(img, mask=img.split()[-1] if img.mode in {"RGBA", "LA"} else None)
            img = bg
        elif img.mode != "RGB":
            img = img.convert("RGB")
        dest = _unique_path(out_dir, target_stem, ".jpg")
        img.save(dest, format="JPEG", quality=quality, optimize=True)
    elif fmt == "png":
        dest = _unique_path(out_dir, target_stem, ".png")
        img.save(dest, format="PNG", optimize=True)
    elif fmt == "webp":
        dest = _unique_path(out_dir, target_stem, ".webp")
        img.save(dest, format="WEBP", quality=quality, method=4)
    elif fmt == "bmp":
        if img.mode != "RGB":
            img = img.convert("RGB")
        dest = _unique_path(out_dir, target_stem, ".bmp")
        img.save(dest, format="BMP")
    elif fmt == "tiff":
        dest = _unique_path(out_dir, target_stem, ".tiff")
        img.save(dest, format="TIFF")
    else:
        dest = _unique_path(out_dir, target_stem, ".jpg")
        img.convert("RGB").save(dest, format="JPEG", quality=quality)
    return dest


def _photo_download_worker(job: DownloadJob, req: DownloadRequest, platform: str) -> None:
    job_dir = TEMP_DIR / job.id
    job_dir.mkdir(parents=True, exist_ok=True)
    try:
        items = req.photo_items
        if not items:
            raise RuntimeError("No photos selected.")

        # Validate every photo URL against allowed media CDN hosts
        for it in items:
            if not _is_allowed_media_cdn(it.url):
                raise RuntimeError(f"Blocked unsupported image host: {urlparse(it.url).hostname}")

        _cleanup_old_ready_files()
        base_stem = _clean_media_title(req.title_hint or f"{platform}_photo", platform)
        job.title = base_stem
        job.status = "downloading"
        job.stage_label = f"Downloading {len(items)} photo(s)..."
        job.percent = 5.0
        _emit(job)

        saved_files: list[Path] = []
        total_bytes = 0
        referer = {
            "instagram": "https://www.instagram.com/",
            "facebook": "https://www.facebook.com/",
            "twitter": "https://x.com/",
            "youtube": "https://www.youtube.com/",
        }.get(platform, "")
        headers = {"User-Agent": BROWSER_UA, "Referer": referer}

        for idx, it in enumerate(items, start=1):
            if job.cancel_event.is_set():
                raise RuntimeError("CANCELLED")
            job.stage_label = f"Downloading photo {idx} of {len(items)}..."
            job.percent = ((idx - 1) / len(items)) * 85.0
            _emit(job)

            resp = requests.get(it.url, headers=headers, timeout=25)
            resp.raise_for_status()
            raw = resp.content
            total_bytes += len(raw)
            job.downloaded_bytes = total_bytes

            ctype = (resp.headers.get("Content-Type") or "").split(";")[0].strip()
            guessed_ext = mimetypes.guess_extension(ctype) if ctype else None
            orig_ext = (guessed_ext or it.ext or "jpg").lstrip(".").lower()
            if orig_ext == "jpe":
                orig_ext = "jpg"

            part_stem = f"{base_stem}_{idx:02d}" if len(items) > 1 else base_stem
            stem = _with_brand_suffix(part_stem)
            if req.output_format != "original":
                job.stage_label = f"Converting photo {idx} to {req.output_format.upper()}..."
                _emit(job)

            saved = _save_converted_image(raw, stem, req.output_format, orig_ext, req.photo_quality, job_dir)
            saved_files.append(saved)

        if len(saved_files) > 1:
            job.status = "processing"
            job.stage_label = "Bundling photos into ZIP..."
            job.percent = 92.0
            _emit(job)
            zip_stem = _with_brand_suffix(f"{base_stem} ({len(saved_files)} photos)")
            final_ext = ".zip"
            final_name = f"{zip_stem}{final_ext}"
            ready_path = READY_DIR / f"{job.id}_{final_name}"
            with zipfile.ZipFile(ready_path, "w", compression=zipfile.ZIP_STORED) as zf:
                for p in saved_files:
                    zf.write(p, arcname=p.name)
        else:
            src = saved_files[0]
            final_name = src.name
            final_ext = src.suffix.lower()
            ready_path = READY_DIR / f"{job.id}_{final_name}"
            shutil.move(str(src), str(ready_path))

        job.status = "done"
        job.stage_label = "Ready — sending to your device..."
        job.percent = 100.0
        job.filename = final_name
        job.file_path = str(ready_path)
        job.output_ext = final_ext.lstrip(".")
        job.file_size = ready_path.stat().st_size
        job.download_url = f"/api/jobs/{job.id}/file"
        _emit(job, force=True)
    except Exception as exc:
        msg = str(exc)
        if job.cancel_event.is_set() or "CANCELLED" in msg:
            job.status = "cancelled"
            job.stage_label = "Cancelled"
            job.error = None
        else:
            job.status = "error"
            job.stage_label = "Failed"
            job.error = msg
        _emit(job)
    finally:
        shutil.rmtree(job_dir, ignore_errors=True)


def _direct_download_worker(job: DownloadJob, req: DownloadRequest, platform: str) -> None:
    """Streams direct clean CDN files (Snapchat .1034/.1023, TikTok HD no-watermark, FB Stories)."""
    job_dir = TEMP_DIR / job.id
    job_dir.mkdir(parents=True, exist_ok=True)
    target_url = str(req.direct_url or "").strip()
    try:
        if not target_url.startswith("http") or not _is_allowed_media_cdn(target_url):
            raise RuntimeError("Invalid or unsupported direct download URL.")
        ext = (req.output_format or "mp4").lower().lstrip(".")
        if ext not in {"mp4", "jpg", "jpeg", "png", "webp", "mp3", "m4a", "webm"}:
            ext = "mp4"
        stem = _sanitize_filename(req.title_hint or f"{platform}_media")
        if "by clipfetch" not in stem.lower():
            stem = f"{stem} By ClipFetch"
        out_name = f"{stem}.{ext}"
        out_path = READY_DIR / f"{job.id}_{out_name}"
        job.title = req.title_hint or stem
        job.output_ext = ext
        job.status = "downloading"
        job.stage_label = "Downloading original file..."
        _emit(job, force=True)

        referer = "https://www.snapchat.com/" if platform == "snapchat" else (
            "https://www.tiktok.com/" if platform == "tiktok" else (
                "https://www.facebook.com/" if platform == "facebook" else ""
            )
        )
        hdrs = {"User-Agent": BROWSER_UA}
        if referer:
            hdrs["Referer"] = referer
        ck = _get_cookie_header_for(f"{platform}.com")
        if ck:
            hdrs["Cookie"] = ck
        proxies = _build_requests_proxies(target_url)

        t0 = time.time()
        done = 0
        has_separate_audio = bool(req.audio_url and req.audio_url.startswith("http") and _is_allowed_media_cdn(req.audio_url))
        dl_dest = (job_dir / f"video.{ext}") if has_separate_audio else out_path
        with requests.get(target_url, headers=hdrs, proxies=proxies, stream=True, allow_redirects=True, timeout=30) as r:
            r.raise_for_status()
            total = int(r.headers.get("Content-Length") or 0)
            job.total_bytes = total if total > 0 else None
            with open(dl_dest, "wb") as f:
                for chunk in r.iter_content(chunk_size=262144):
                    if job.cancel_event.is_set():
                        raise RuntimeError("Cancelled by user.")
                    if not chunk:
                        continue
                    f.write(chunk)
                    done += len(chunk)
                    job.downloaded_bytes = done
                    elapsed = max(0.15, time.time() - t0)
                    spd = done / elapsed
                    job.speed = f"{spd / (1024 * 1024):.2f} MB/s" if spd >= 1048576 else f"{spd / 1024:.0f} KB/s"
                    if total > 0:
                        job.percent = min(90.0 if has_separate_audio else 99.0, (done / total) * (90.0 if has_separate_audio else 100.0))
                        rem = max(0, total - done)
                        job.eta = f"{int(rem / spd)}s" if spd > 0 else None
                    _emit(job)

        if has_separate_audio:
            job.stage_label = "Downloading audio & muxing..."
            _emit(job, force=True)
            audio_path = job_dir / "audio.m4a"
            with requests.get(req.audio_url, headers=hdrs, proxies=proxies, stream=True, allow_redirects=True, timeout=30) as ar:
                ar.raise_for_status()
                with open(audio_path, "wb") as af:
                    for chunk in ar.iter_content(chunk_size=262144):
                        if job.cancel_event.is_set():
                            raise RuntimeError("Cancelled by user.")
                        if chunk:
                            af.write(chunk)
            ffmpeg_bin = _find_binary("ffmpeg")
            if not ffmpeg_bin:
                raise RuntimeError("FFmpeg is required to merge video and audio for this post.")
            _run_ffmpeg(
                [ffmpeg_bin, "-y", "-i", str(dl_dest), "-i", str(audio_path), "-c:v", "copy", "-c:a", "aac", "-movflags", "+faststart", str(out_path)],
                job.cancel_event,
            )

        fsize = out_path.stat().st_size if out_path.exists() else 0
        if fsize <= 0:
            raise RuntimeError("Downloaded file was empty.")
        job.file_path = str(out_path)
        job.filename = out_name
        job.file_size = fsize
        job.download_url = f"/api/jobs/{job.id}/file"
        job.percent = 100.0
        job.status = "done"
        job.stage_label = "Ready"
        _append_log("DL", f"SAVED direct: {out_name} ({fsize} bytes)")
        _emit(job, force=True)
    except Exception as exc:
        if job.cancel_event.is_set():
            job.status = "cancelled"
            job.stage_label = "Cancelled"
        else:
            job.status = "error"
            job.error = str(exc)
            job.stage_label = "Failed"
            _append_log("DL_ERR", str(exc))
        _emit(job, force=True)
    finally:
        shutil.rmtree(job_dir, ignore_errors=True)


def _download_worker(job: DownloadJob, req: DownloadRequest, platform: str, start_sec: Optional[float], end_sec: Optional[float]) -> None:
    if req.mode == "photo":
        _photo_download_worker(job, req, platform)
        return
    if req.direct_url and start_sec is None and end_sec is None:
        _direct_download_worker(job, req, platform)
        return

    import yt_dlp
    from yt_dlp.utils import DownloadCancelled, download_range_func

    job_dir = TEMP_DIR / job.id
    job_dir.mkdir(parents=True, exist_ok=True)
    ffmpeg_path = _find_binary("ffmpeg")

    try:
        if not ffmpeg_path and (req.mode == "audio" or req.output_format != "raw" or start_sec is not None or end_sec is not None):
            raise RuntimeError("FFmpeg was not found. Please install FFmpeg to merge formats, convert audio, or trim timestamps.")

        _cleanup_old_ready_files()
        job.status = "fetching"
        job.stage_label = "Preparing download..."
        _emit(job, force=True)

        # Skip redundant extract_info call if frontend already supplied title/duration
        # (saves 5–12 seconds on every download on both laptop & mobile!)
        # For Spotify, download audio from the matched YouTube URL; for Instagram, resolve /share/ links
        effective_url = req.matched_url if (platform == "spotify" and req.matched_url) else req.url
        effective_platform = "youtube" if (platform == "spotify" and req.matched_url) else platform
        if effective_platform == "instagram":
            effective_url = _resolve_instagram_share(effective_url)

        if req.title_hint:
            title = _clean_media_title(req.title_hint, platform)
            duration = float(req.duration_hint) if (req.duration_hint is not None and req.duration_hint > 0) else None
        elif platform == "spotify":
            sp = _fetch_spotify_track(req.url)
            effective_url = sp["matched_url"]
            effective_platform = "youtube"
            title = _clean_media_title(sp["title"], platform)
            duration = sp.get("duration")
        else:
            info_opts = _base_ydl_opts(effective_platform)
            info_opts["skip_download"] = True
            if req.item_index and req.item_index > 0 and effective_platform != "youtube":
                info_opts["noplaylist"] = False
                info_opts["playlist_items"] = str(req.item_index)
            with yt_dlp.YoutubeDL(info_opts) as ydl:
                meta = ydl.extract_info(effective_url, download=False)
            if not meta:
                raise RuntimeError("Could not fetch video information.")
            if "entries" in meta and meta["entries"]:
                meta = next((e for e in meta["entries"] if e), None)
            if not meta:
                raise RuntimeError("No playable video found.")
            raw_ch = meta.get("uploader") or meta.get("channel") or platform.capitalize()
            title = _clean_media_title(meta.get("title"), platform, raw_ch)
            duration = float(meta["duration"]) if meta.get("duration") is not None else None
        job.title = title

        if start_sec is not None and duration is not None and start_sec >= duration:
            raise RuntimeError(
                f"Start time ({_format_ts_human(start_sec)}) is past the video duration ({_format_ts_human(duration)})."
            )
        if end_sec is not None and duration is not None and end_sec > duration + 1:
            end_sec = duration

        is_trimmed = start_sec is not None or end_sec is not None
        range_start = start_sec if start_sec is not None else 0.0
        range_end = end_sec if end_sec is not None else (duration if duration is not None else None)
        target_duration = (range_end - range_start) if (is_trimmed and range_end is not None) else duration

        if job.cancel_event.is_set():
            raise DownloadCancelled("Cancelled by user.")

        fmt = req.output_format.lower().strip()
        selector = _build_format_selector(req, platform)

        def progress_hook(d: dict[str, Any]) -> None:
            if job.cancel_event.is_set():
                raise DownloadCancelled("Cancelled by user.")
            status = d.get("status")
            if status == "downloading":
                job.status = "downloading"
                job.stage_label = "Downloading clip..." if is_trimmed else ("Downloading audio stream..." if req.mode == "audio" else "Downloading...")
                downloaded = d.get("downloaded_bytes") or 0
                total = d.get("total_bytes") or d.get("total_bytes_estimate")
                job.downloaded_bytes = int(downloaded)
                job.total_bytes = int(total) if total else None
                if total and total > 0:
                    job.percent = min(98.0, max(0.0, (downloaded / total) * 100.0))
                else:
                    pct_str = (d.get("_percent_str") or "").strip().replace("%", "")
                    try:
                        job.percent = min(98.0, max(0.0, float(pct_str)))
                    except ValueError:
                        pass
                job.speed = _format_speed(d.get("speed"))
                job.eta = _format_eta(d.get("eta"))
                _emit(job)
            elif status == "finished":
                job.status = "processing"
                job.stage_label = "Processing media..."
                job.speed = None
                job.eta = None
                job.percent = max(job.percent, 92.0)
                _emit(job)

        def pp_hook(d: dict[str, Any]) -> None:
            if job.cancel_event.is_set():
                raise DownloadCancelled("Cancelled by user.")
            if d.get("status") == "started":
                pp_name = d.get("postprocessor") or "Processing"
                job.status = "processing"
                if "Merger" in pp_name:
                    job.stage_label = "Merging video & audio..."
                elif "ExtractAudio" in pp_name:
                    job.stage_label = f"Encoding to {fmt.upper()}..."
                elif "VideoConvertor" in pp_name:
                    job.stage_label = f"Converting to {fmt.upper()}..."
                else:
                    job.stage_label = "Finalizing file..."
                job.percent = max(job.percent, 94.0)
                _emit(job)

        ydl_opts = _base_ydl_opts(effective_platform)
        ydl_opts.update(
            {
                "format": selector,
                "outtmpl": str(job_dir / "output.%(ext)s"),
                "progress_hooks": [progress_hook],
                "postprocessor_hooks": [pp_hook],
                "overwrites": True,
                "noplaylist": True,
            }
        )
        if req.item_index and req.item_index > 0 and effective_platform != "youtube":
            ydl_opts["noplaylist"] = False
            ydl_opts["playlist_items"] = str(req.item_index)

        # Pre-fetch Spotify cover art concurrently while downloading audio (saves ~1-2s!)
        cover_holder: dict[str, Optional[tuple[bytes, str]]] = {"data": None}
        cover_thread: Optional[threading.Thread] = None
        if req.mode == "audio" and req.spotify_meta and req.spotify_meta.get("cover_url"):
            cu = req.spotify_meta["cover_url"]
            if _is_allowed_media_cdn(cu):
                def _fetch_cover() -> None:
                    try:
                        r = requests.get(cu, headers={"User-Agent": BROWSER_UA}, timeout=8)
                        if r.status_code == 200 and r.content:
                            cover_holder["data"] = (r.content, (r.headers.get("Content-Type") or "image/jpeg").split(";")[0])
                    except Exception:
                        pass
                cover_thread = threading.Thread(target=_fetch_cover, daemon=True)
                cover_thread.start()

        # For trimmed VIDEO/RAW downloads, stream-trim directly via OUR _run_ffmpeg so we get
        # REAL 0 -> 96% frame-by-frame progress, live speed (e.g. 2.4x), and ETA instead of being stuck at 12%!
        trimmed_video_done = False
        if is_trimmed and req.mode in {"video", "raw"} and ffmpeg_path and target_duration and target_duration > 0:
            job.status = "fetching"
            job.stage_label = "Preparing video segment..."
            job.percent = 3.0
            _emit(job, force=True)

            try:
                info_opts = _base_ydl_opts(effective_platform)
                info_opts.update({"format": selector, "skip_download": True, "noplaylist": True})
                with yt_dlp.YoutubeDL(info_opts) as ydl:
                    meta_sel = ydl.extract_info(effective_url, download=False)
                if meta_sel and "entries" in meta_sel and meta_sel["entries"]:
                    meta_sel = next((e for e in meta_sel["entries"] if e), None)

                parts = (meta_sel.get("requested_formats") or [meta_sel]) if meta_sel else []
                part_urls = [p.get("url") for p in parts if p and p.get("url")]
                headers_str = ""
                if parts and parts[0].get("http_headers"):
                    hdrs = parts[0]["http_headers"]
                    headers_str = "".join(f"{k}: {v}\r\n" for k, v in hdrs.items())

                if part_urls and len(part_urls) in {1, 2}:
                    out_ext = "mkv" if (req.mode == "raw" or fmt in {"gif", "avi", "mov"}) else fmt
                    out_path = job_dir / f"output.{out_ext}"
                    cmd = [ffmpeg_path, "-y"]
                    for u in part_urls:
                        if headers_str:
                            cmd += ["-headers", headers_str]
                        if start_sec is not None and start_sec > 0:
                            cmd += ["-ss", f"{start_sec:.3f}"]
                        if end_sec is not None:
                            cmd += ["-to", f"{end_sec:.3f}"]
                        cmd += ["-i", u]

                    if len(part_urls) == 2:
                        cmd += ["-map", "0:v:0", "-map", "1:a:0"]

                    if req.accurate_cut and fmt not in {"webm"}:
                        cmd += [
                            "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p",
                            "-c:a", "aac", "-b:a", "192k",
                        ]
                        if out_ext == "mp4":
                            cmd += ["-movflags", "+faststart"]
                    elif req.accurate_cut and fmt == "webm":
                        cmd += [
                            "-c:v", "libvpx-vp9", "-crf", "32", "-b:v", "0", "-deadline", "realtime", "-cpu-used", "6",
                            "-c:a", "libopus", "-b:a", "128k",
                        ]
                    else:
                        cmd += ["-c", "copy"]
                        if out_ext == "mp4":
                            cmd += ["-movflags", "+faststart"]

                    cmd.append(str(out_path))

                    job.status = "downloading"
                    job.stage_label = "Trimming & downloading clip..."
                    job.percent = 4.0
                    _emit(job, force=True)

                    def _trim_cb(pct: float, spd: Optional[str] = None, eta_s: Optional[float] = None) -> None:
                        job.status = "downloading"
                        job.stage_label = "Trimming & downloading clip..."
                        job.percent = min(94.0, max(4.0, pct * 0.94))
                        job.speed = spd
                        job.eta = _format_eta(eta_s) if eta_s is not None else None
                        _emit(job)

                    _run_ffmpeg(cmd, job.cancel_event, progress_cb=_trim_cb, duration=target_duration)
                    if out_path.is_file() and out_path.stat().st_size > 0:
                        trimmed_video_done = True
            except Exception as trim_exc:
                if job.cancel_event.is_set() or "CANCELLED" in str(trim_exc):
                    raise
                # Fall back cleanly to yt-dlp native download_ranges below if direct FFmpeg stream fails
                trimmed_video_done = False

        if not trimmed_video_done:
            if is_trimmed and req.mode != "audio":
                end_for_range = end_sec if end_sec is not None else float("inf")
                ydl_opts["download_ranges"] = download_range_func(None, [(range_start, end_for_range)])
                if req.accurate_cut:
                    ydl_opts["force_keyframes_at_cuts"] = True
                job.status = "processing"
                job.stage_label = "Downloading & trimming segment..."
                job.percent = 0.0
                job.speed = None
                job.eta = None
                _emit(job, force=True)

            if req.mode == "video":
                if fmt == "mp4":
                    ydl_opts["merge_output_format"] = "mp4"
                elif fmt == "mkv":
                    ydl_opts["merge_output_format"] = "mkv"
                elif fmt == "webm":
                    ydl_opts["merge_output_format"] = "webm"
                else:
                    ydl_opts["merge_output_format"] = "mkv"
            elif req.mode == "raw":
                if "+" in selector:
                    ydl_opts["merge_output_format"] = "mkv"

            try:
                with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                    ydl.download([effective_url])
            except Exception as dl_exc:
                if "cookiesfrombrowser" in ydl_opts and _is_cookie_lock_error(str(dl_exc)):
                    retry_opts = dict(ydl_opts)
                    retry_opts.pop("cookiesfrombrowser", None)
                    with yt_dlp.YoutubeDL(retry_opts) as ydl:
                        ydl.download([effective_url])
                else:
                    raise

        if job.cancel_event.is_set():
            raise DownloadCancelled("Cancelled by user.")

        produced = [
            p for p in job_dir.iterdir()
            if p.is_file() and not p.name.endswith((".part", ".ytdl", ".temp"))
        ]
        if not produced:
            raise RuntimeError("Download finished, but no output file was created.")
        produced.sort(key=lambda p: p.stat().st_mtime, reverse=True)
        current_file = produced[0]

        # Fast single-pass FFmpeg trim + encode for ALL audio modes (3–4x faster MP3 via compression_level 7!)
        if req.mode == "audio" and ffmpeg_path:
            is_direct = req.audio_bitrate == "source" and fmt in {"m4a", "opus"}
            already_target = current_file.suffix.lower() == f".{fmt}"
            if is_direct and already_target and not is_trimmed:
                # Zero FFmpeg work — instant native M4A/OPUS!
                pass
            else:
                job.status = "processing"
                job.stage_label = (
                    f"Remuxing native {fmt.upper()}..." if is_direct else f"Fast-encoding to {fmt.upper()}..."
                )
                job.percent = 94.0
                _emit(job, force=True)

                out_audio = job_dir / f"final.{fmt}"
                cmd = [ffmpeg_path, "-y"]
                if is_trimmed:
                    if start_sec is not None and start_sec > 0:
                        cmd += ["-ss", f"{start_sec:.3f}"]
                    if end_sec is not None:
                        cmd += ["-to", f"{end_sec:.3f}"]
                cmd += ["-i", str(current_file), "-vn", "-threads", "0"]

                if is_direct:
                    cmd += ["-c:a", "copy"]
                elif fmt == "mp3":
                    # compression_level 7 is ~3-4x faster in libmp3lame with nearly identical quality
                    cmd += ["-c:a", "libmp3lame", "-b:a", f"{req.audio_bitrate}k", "-compression_level", "7"]
                elif fmt == "m4a":
                    cmd += ["-c:a", "aac", "-b:a", f"{req.audio_bitrate}k"]
                elif fmt == "aac":
                    cmd += ["-c:a", "aac", "-b:a", f"{req.audio_bitrate}k"]
                elif fmt == "opus":
                    cmd += ["-c:a", "libopus", "-b:a", f"{req.audio_bitrate}k", "-compression_level", "5"]
                elif fmt == "ogg":
                    cmd += ["-c:a", "libvorbis", "-b:a", f"{req.audio_bitrate}k"]
                elif fmt == "wav":
                    cmd += ["-c:a", "pcm_s16le"]
                elif fmt == "flac":
                    cmd += ["-c:a", "flac", "-compression_level", "3"]
                else:
                    cmd += ["-c:a", "copy"]

                cmd.append(str(out_audio))
                _run_ffmpeg(cmd, job.cancel_event, duration=target_duration)
                current_file = out_audio

        if req.mode == "video" and ffmpeg_path:
            if fmt == "gif":
                job.status = "processing"
                job.stage_label = "Generating high-quality GIF..."
                job.percent = 95.0
                _emit(job)
                gif_path = job_dir / "final.gif"
                vf = (
                    f"fps={req.gif_fps},scale={req.gif_width}:-1:flags=lanczos,"
                    "split[s0][s1];[s0]palettegen=stats_mode=diff[p];[s1][p]paletteuse=dither=bayer"
                )
                _run_ffmpeg(
                    [ffmpeg_path, "-y", "-i", str(current_file), "-vf", vf, "-loop", "0", str(gif_path)],
                    job.cancel_event,
                    duration=target_duration,
                )
                current_file = gif_path

            elif fmt == "avi":
                job.status = "processing"
                job.stage_label = "Encoding to AVI..."
                job.percent = 95.0
                _emit(job)
                avi_path = job_dir / "final.avi"
                _run_ffmpeg(
                    [
                        ffmpeg_path, "-y", "-i", str(current_file),
                        "-c:v", "mpeg4", "-q:v", "3", "-c:a", "libmp3lame", "-b:a", "192k", str(avi_path),
                    ],
                    job.cancel_event,
                    duration=target_duration,
                )
                current_file = avi_path

            elif fmt == "mov":
                vcodec, acodec = _probe_codecs(ffmpeg_path, current_file)
                mov_path = job_dir / "final.mov"
                job.status = "processing"
                if vcodec == "h264" and acodec in {"aac", "pcm_s16le", None}:
                    job.stage_label = "Remuxing to MOV..."
                    cmd = [ffmpeg_path, "-y", "-i", str(current_file), "-c", "copy", "-movflags", "+faststart", str(mov_path)]
                else:
                    job.stage_label = "Transcoding to compatible MOV..."
                    cmd = [
                        ffmpeg_path, "-y", "-i", str(current_file),
                        "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p",
                        "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", str(mov_path),
                    ]
                _run_ffmpeg(cmd, job.cancel_event, duration=target_duration)
                current_file = mov_path

            elif fmt == "mp4" and req.compatible_mp4:
                vcodec, acodec = _probe_codecs(ffmpeg_path, current_file)
                if vcodec not in {"h264", None} or acodec not in {"aac", None}:
                    job.status = "processing"
                    job.stage_label = "Re-encoding to H.264/AAC MP4..."
                    job.percent = 95.0
                    _emit(job)
                    mp4_path = job_dir / "final.mp4"
                    _run_ffmpeg(
                        [
                            ffmpeg_path, "-y", "-i", str(current_file),
                            "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p",
                            "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", str(mp4_path),
                        ],
                        job.cancel_event,
                        duration=target_duration,
                    )
                    current_file = mp4_path

            elif fmt == "webm":
                vcodec, acodec = _probe_codecs(ffmpeg_path, current_file)
                if current_file.suffix.lower() != ".webm" or vcodec not in {"vp9", "vp8", "av1", None}:
                    job.status = "processing"
                    job.stage_label = "Transcoding to WebM..."
                    job.percent = 95.0
                    _emit(job)
                    webm_path = job_dir / "final.webm"
                    _run_ffmpeg(
                        [
                            ffmpeg_path, "-y", "-i", str(current_file),
                            "-c:v", "libvpx-vp9", "-crf", "32", "-b:v", "0",
                            "-c:a", "libopus", "-b:a", "128k", str(webm_path),
                        ],
                        job.cancel_event,
                        duration=target_duration,
                    )
                    current_file = webm_path

        # Embed Spotify track tags & pre-fetched album cover art (best-effort)
        if req.mode == "audio" and req.spotify_meta:
            if cover_thread:
                cover_thread.join(timeout=3)
            job.status = "processing"
            job.stage_label = "Embedding cover art & song info..."
            job.percent = 98.0
            _emit(job, force=True)
            _embed_audio_tags(current_file, req.spotify_meta, prefetched_cover=cover_holder["data"])

        stem = _clean_media_title(title, platform)
        if is_trimmed:
            start_lbl = _format_ts_file(range_start)
            end_lbl = _format_ts_file(range_end) if range_end is not None else "end"
            stem = f"{stem} [{start_lbl}_to_{end_lbl}]"
        if req.mode == "video" and req.quality != "best" and fmt != "gif":
            stem = f"{stem} ({req.quality}p)"
        elif req.mode == "audio":
            if req.audio_bitrate == "source":
                stem = f"{stem} (direct)"
            elif fmt not in {"wav", "flac"}:
                stem = f"{stem} ({req.audio_bitrate}k)"
        stem = _with_brand_suffix(stem)

        final_ext = current_file.suffix.lower() or f".{fmt}"
        final_name = f"{stem}{final_ext}"
        ready_path = READY_DIR / f"{job.id}_{final_name}"
        shutil.move(str(current_file), str(ready_path))

        job.status = "done"
        job.stage_label = "Ready — sending to your device..."
        job.percent = 100.0
        job.speed = None
        job.eta = None
        job.filename = final_name
        job.file_path = str(ready_path)
        job.output_ext = final_ext.lstrip(".")
        job.file_size = ready_path.stat().st_size
        job.download_url = f"/api/jobs/{job.id}/file"
        _emit(job, force=True)

    except Exception as exc:
        msg = str(exc)
        if job.cancel_event.is_set() or "CANCELLED" in msg or "Cancelled by user" in msg:
            job.status = "cancelled"
            job.stage_label = "Cancelled"
            job.error = None
        else:
            job.status = "error"
            job.stage_label = "Failed"
            job.error = re.sub(r"\x1b\[[0-9;]*m", "", msg)
        _emit(job)
    finally:
        shutil.rmtree(job_dir, ignore_errors=True)


@app.get("/", response_class=HTMLResponse)
async def index() -> FileResponse:
    return FileResponse(STATIC_DIR / "index.html")


@app.get("/favicon.ico", include_in_schema=False)
async def favicon() -> FileResponse:
    return FileResponse(STATIC_DIR / "favicon.ico", media_type="image/x-icon")


@app.get("/api/health")
async def health() -> dict[str, Any]:
    import yt_dlp

    ffmpeg = _find_binary("ffmpeg")
    ffprobe = _find_binary("ffprobe")
    deno = _find_binary("deno")
    node = _find_binary("node")

    try:
        import gallery_dl  # noqa: F401
        has_gdl = True
    except Exception:
        has_gdl = False

    return {
        "status": "ok",
        "is_windows": os.name == "nt",
        "app_version": APP_VERSION,
        "yt_dlp_version": yt_dlp.version.__version__,
        "gallery_dl": has_gdl,
        "ffmpeg": bool(ffmpeg),
        "ffmpeg_version": _get_version(ffmpeg, ["-version"]),
        "ffprobe": bool(ffprobe),
        "js_runtime": "deno" if deno else ("node" if node else None),
        "js_runtime_version": _get_version(deno, ["--version"]) if deno else (_get_version(node, ["--version"]) if node else None),
        "direct_download": True,
        "cookie_mode": _load_cookie_mode(),
        "has_cookie_file": COOKIES_FILE.is_file(),
        "active_proxy": _get_active_proxy(),
    }


@app.get("/api/thumb")
async def proxy_thumb(url: str = Query(...)) -> Response:
    if not _is_allowed_media_cdn(url):
        raise HTTPException(status_code=400, detail="Unsupported thumbnail host.")
    try:
        r = await asyncio.to_thread(
            requests.get,
            url,
            headers={"User-Agent": BROWSER_UA},
            proxies=_build_requests_proxies(url),
            timeout=12,
        )
        r.raise_for_status()
        ctype = r.headers.get("Content-Type", "image/jpeg").split(";")[0]
        return Response(content=r.content, media_type=ctype, headers={"Cache-Control": "public, max-age=3600"})
    except Exception as exc:
        raise HTTPException(status_code=502, detail="Could not load thumbnail.") from exc


@app.get("/api/media-proxy")
async def proxy_media(request: Request, url: str = Query(...)) -> StreamingResponse:
    """Range-capable video proxy strictly restricted to official media CDN domains.
    Allows HTML5 <video> preview and timestamp seeking for Instagram, Facebook, and X videos."""
    if not _is_allowed_media_cdn(url):
        raise HTTPException(status_code=400, detail="Unsupported media host.")

    host = (urlparse(url).hostname or "").lower()
    referer = ""
    if "instagram" in host or "cdninstagram" in host:
        referer = "https://www.instagram.com/"
    elif "fbcdn" in host or "facebook" in host:
        referer = "https://www.facebook.com/"
    elif "twimg" in host or "twitter" in host or "x.com" in host:
        referer = "https://x.com/"
    elif "googlevideo" in host:
        referer = "https://www.youtube.com/"
    elif "sc-cdn.net" in host or "snapchat.com" in host:
        referer = "https://www.snapchat.com/"
    elif "tiktok" in host or "tikwm.com" in host:
        referer = "https://www.tiktok.com/"

    req_headers: dict[str, str] = {"User-Agent": BROWSER_UA}
    if referer:
        req_headers["Referer"] = referer
    range_header = request.headers.get("range")
    if range_header:
        req_headers["Range"] = range_header

    try:
        upstream = requests.get(url, headers=req_headers, proxies=_build_requests_proxies(url), stream=True, timeout=20)
    except Exception as exc:
        raise HTTPException(status_code=502, detail="Could not stream preview video.") from exc

    if upstream.status_code >= 400:
        upstream.close()
        raise HTTPException(status_code=upstream.status_code, detail="Upstream media unavailable.")

    resp_headers: dict[str, str] = {"Accept-Ranges": "bytes"}
    for h in ("Content-Length", "Content-Range", "Cache-Control"):
        if h in upstream.headers:
            resp_headers[h] = upstream.headers[h]
    media_type = upstream.headers.get("Content-Type", "video/mp4").split(";")[0]

    def _iter_chunks():
        try:
            for chunk in upstream.iter_content(chunk_size=262144):
                if chunk:
                    yield chunk
        finally:
            upstream.close()

    return StreamingResponse(
        _iter_chunks(),
        status_code=upstream.status_code,
        media_type=media_type,
        headers=resp_headers,
    )


@app.get("/api/cookies/status")
async def cookies_status() -> dict[str, Any]:
    return {
        "mode": _load_cookie_mode(),
        "has_file": COOKIES_FILE.is_file(),
        "file_size": COOKIES_FILE.stat().st_size if COOKIES_FILE.is_file() else 0,
        "platforms": _cookie_platforms_status(),
    }


@app.get("/api/network/status")
async def network_status() -> dict[str, Any]:
    active_proxy = _get_active_proxy()
    def _lookup() -> dict[str, Any]:
        try:
            r = requests.get(
                "https://ipwho.is/",
                headers={"User-Agent": BROWSER_UA},
                proxies=_build_requests_proxies("https://ipwho.is/", force=True),
                timeout=7,
            )
            data = r.json()
            if data.get("success"):
                cc = str(data.get("country_code") or "")
                return {
                    "ok": True,
                    "ip": str(data.get("ip") or ""),
                    "country": str(data.get("country") or ""),
                    "country_code": cc,
                    "flag": _country_flag(cc),
                    "city": str(data.get("city") or ""),
                    "isp": str((data.get("connection") or {}).get("isp") or ""),
                    "active_proxy": active_proxy,
                }
        except Exception:
            pass
        return {"ok": False, "active_proxy": active_proxy}
    return await asyncio.to_thread(_lookup)


@app.get("/api/network/test-sites")
async def network_test_sites() -> dict[str, Any]:
    from concurrent.futures import ThreadPoolExecutor

    sites = [
        ("YouTube", "https://www.youtube.com/"),
        ("Instagram", "https://www.instagram.com/"),
        ("Facebook", "https://www.facebook.com/"),
        ("X / Twitter", "https://x.com/"),
        ("Spotify", "https://open.spotify.com/"),
        ("Snapchat", "https://www.snapchat.com/"),
        ("TikTok", "https://www.tiktok.com/"),
    ]
    nav_headers = {
        "User-Agent": (
            "Mozilla/5.0 (Linux; Android 13; SM-A127F) AppleWebKit/537.36 "
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language": "en-US,en;q=0.9",
        "Sec-Fetch-Mode": "navigate",
        "Sec-Fetch-Site": "none",
    }

    def _probe(item: tuple[str, str]) -> dict[str, Any]:
        name, target = item
        t0 = time.time()
        try:
            px = _build_requests_proxies(target, force=(name in {"Snapchat", "TikTok"}))
            r = requests.get(target, headers=nav_headers, proxies=px, allow_redirects=True, timeout=6)
            return {
                "name": name,
                "status": r.status_code,
                "ms": int((time.time() - t0) * 1000),
                "ok": 200 <= r.status_code < 400,
                "blocked": r.status_code in (400, 403, 429),
            }
        except Exception:
            return {"name": name, "status": -1, "ms": int((time.time() - t0) * 1000), "ok": False, "blocked": False}

    def _run_all() -> list[dict[str, Any]]:
        with ThreadPoolExecutor(max_workers=7) as pool:
            return list(pool.map(_probe, sites))

    results = await asyncio.to_thread(_run_all)
    return {"results": results, "ok_count": sum(1 for x in results if x["ok"]), "total": len(results)}


@app.get("/api/network/proxies")
async def get_proxies() -> dict[str, Any]:
    return {"active_proxy": _get_active_proxy(), "profiles": _load_proxy_profiles()}


@app.post("/api/network/proxies")
async def add_proxy(payload: dict[str, Any]) -> dict[str, Any]:
    label = str(payload.get("label") or "").strip()
    url = str(payload.get("url") or "").strip()
    if not label or not url:
        raise HTTPException(status_code=400, detail="Enter both a label/country and proxy URL.")
    if not re.match(r"^(https?|socks5h?|socks4)://", url, re.IGNORECASE):
        raise HTTPException(status_code=400, detail="Proxy URL must start with http://, https://, or socks5://")
    profiles = _load_proxy_profiles()
    profiles.append({"label": label, "url": url})
    _save_proxy_profiles(profiles)
    _set_active_proxy(url)
    return {"ok": True, "active_proxy": url, "profiles": profiles}


@app.post("/api/network/proxy-active")
async def set_proxy_active(payload: dict[str, Any]) -> dict[str, Any]:
    url = str(payload.get("url") or "").strip()
    if url and not re.match(r"^(https?|socks5h?|socks4)://", url, re.IGNORECASE):
        raise HTTPException(status_code=400, detail="Proxy URL must start with http://, https://, or socks5://")
    _set_active_proxy(url)
    return {"ok": True, "active_proxy": url}


@app.delete("/api/network/proxies")
async def delete_proxy(index: int = Query(..., ge=0)) -> dict[str, Any]:
    profiles = _load_proxy_profiles()
    if 0 <= index < len(profiles):
        removed = profiles.pop(index)
        _save_proxy_profiles(profiles)
        if _get_active_proxy() == removed["url"]:
            _set_active_proxy("")
    return {"ok": True, "active_proxy": _get_active_proxy(), "profiles": profiles}


def _semver_tuple(v: str) -> tuple[int, ...]:
    clean = str(v or "").strip().lstrip("vV").split("-", 1)[0]
    nums = [int(x) for x in clean.split(".") if x.isdigit()]
    while len(nums) < 3:
        nums.append(0)
    return tuple(nums)


@app.get("/api/app-update")
async def check_app_update() -> dict[str, Any]:
    def _check() -> dict[str, Any]:
        try:
            r = requests.get(
                "https://api.github.com/repos/Parthsharma321/ClipFetch/releases?per_page=15",
                headers={"User-Agent": f"ClipFetch-PC/{APP_VERSION}", "Accept": "application/vnd.github+json"},
                timeout=9,
            )
            if r.status_code != 200:
                return {"ok": False, "current_version": APP_VERSION, "error": f"GitHub returned HTTP {r.status_code}"}
            releases = r.json()
            if not isinstance(releases, list):
                releases = []

            best: Optional[tuple[tuple[int, ...], str, str, str, str, str, int]] = None
            for rel in releases:
                if rel.get("draft") or rel.get("prerelease"):
                    continue
                tag = str(rel.get("tag_name") or "").strip()
                assets = rel.get("assets") or []
                exe_assets = [a for a in assets if str(a.get("name") or "").lower().endswith(".exe")]

                # Match PC version from either a `pc-vX.Y.Z` tag OR a versioned `ClipFetch-Setup-vX.Y.Z.exe` asset.
                # Never compare PC version against Android-only tags (e.g. v3.6.5)!
                pc_ver = ""
                chosen = None
                if tag.lower().startswith("pc-v") or tag.lower().startswith("pc/v"):
                    pc_ver = re.sub(r"^pc[-/]v", "", tag, flags=re.IGNORECASE).strip()
                    chosen = next((a for a in exe_assets if "setup" in str(a.get("name") or "").lower()), None) or (exe_assets[0] if exe_assets else None)
                else:
                    for a in exe_assets:
                        aname = str(a.get("name") or "")
                        m = re.search(r"ClipFetch-Setup-v(\d+\.\d+(?:\.\d+)?)\.exe$", aname, re.IGNORECASE)
                        if m:
                            pc_ver = m.group(1)
                            chosen = a
                            break

                if not pc_ver:
                    continue
                sv = _semver_tuple(pc_ver)
                if best is None or sv > best[0]:
                    best = (
                        sv,
                        pc_ver,
                        str(rel.get("body") or "Bug fixes and improvements.").strip()[:1200],
                        str(rel.get("html_url") or "https://github.com/Parthsharma321/ClipFetch/releases"),
                        str(chosen.get("browser_download_url") or "") if chosen else "",
                        str(chosen.get("name") or "") if chosen else "",
                        int(chosen.get("size") or 0) if chosen else 0,
                    )

            if best is None or best[0] <= _semver_tuple(APP_VERSION):
                return {
                    "ok": True,
                    "current_version": APP_VERSION,
                    "latest_version": best[1] if best else APP_VERSION,
                    "has_update": False,
                }
            return {
                "ok": True,
                "current_version": APP_VERSION,
                "latest_version": best[1],
                "has_update": True,
                "release_notes": best[2],
                "html_url": best[3],
                "asset_url": best[4],
                "asset_name": best[5],
                "asset_size": best[6],
            }
        except Exception as exc:
            return {"ok": False, "current_version": APP_VERSION, "error": str(exc)}
    return await asyncio.to_thread(_check)


@app.post("/api/cookies")
async def save_cookies(payload: CookieSaveRequest) -> dict[str, Any]:
    if payload.mode == "file":
        if payload.content is not None and payload.content.strip():
            COOKIES_FILE.write_text(payload.content.strip() + "\n", encoding="utf-8")
        elif not COOKIES_FILE.is_file():
            raise HTTPException(status_code=400, detail="Paste or upload a Netscape cookies.txt file first.")
    _save_cookie_mode(payload.mode)
    return {
        "ok": True,
        "mode": payload.mode,
        "has_file": COOKIES_FILE.is_file(),
    }


@app.delete("/api/cookies")
async def clear_cookies() -> dict[str, Any]:
    COOKIES_FILE.unlink(missing_ok=True)
    _save_cookie_mode("none")
    return {"ok": True, "mode": "none", "has_file": False}


@app.post("/api/info")
async def media_info(payload: InfoRequest) -> dict[str, Any]:
    url, platform = _validate_media_url(payload.url)
    _append_log("Fetch", f"[{platform}] {url[:110]}")
    try:
        res = await asyncio.to_thread(_extract_info_sync, url, platform)
        _append_log("Fetch", f"OK: {res.get('title', '')[:70]} ({len(res.get('chapters') or [])} ch)")
        return res
    except HTTPException:
        raise
    except Exception as exc:
        clean = re.sub(r"\x1b\[[0-9;]*m", "", str(exc))
        _append_log("FetchErr", clean[:220])
        raise HTTPException(status_code=422, detail=clean) from exc


@app.post("/api/download")
async def start_download(payload: DownloadRequest) -> dict[str, Any]:
    url, platform = _validate_media_url(payload.url)
    fmt = payload.output_format.lower().strip()

    if payload.mode == "video":
        if fmt not in VIDEO_FORMATS:
            raise HTTPException(status_code=400, detail=f"Unsupported video format: {fmt}")
        if payload.quality not in VALID_VIDEO_QUALITIES:
            raise HTTPException(status_code=400, detail=f"Unsupported video quality: {payload.quality}")
    elif payload.mode == "audio":
        if fmt not in AUDIO_FORMATS:
            raise HTTPException(status_code=400, detail=f"Unsupported audio format: {fmt}")
        if payload.audio_bitrate not in VALID_AUDIO_BITRATES:
            raise HTTPException(status_code=400, detail=f"Unsupported audio bitrate: {payload.audio_bitrate}")
    elif payload.mode == "raw":
        if not payload.raw_format_id:
            raise HTTPException(status_code=400, detail="Select a raw format ID first.")
    elif payload.mode == "photo":
        if fmt not in IMAGE_FORMATS:
            raise HTTPException(status_code=400, detail=f"Unsupported photo format: {fmt}")
        if not payload.photo_items:
            raise HTTPException(status_code=400, detail="Select at least one photo to download.")

    start_sec = _parse_timestamp(payload.start_time) if payload.mode != "photo" else None
    end_sec = _parse_timestamp(payload.end_time) if payload.mode != "photo" else None
    if start_sec is not None and end_sec is not None and end_sec <= start_sec:
        raise HTTPException(status_code=400, detail="End timestamp must be greater than start timestamp.")

    clean_req = payload.model_copy(update={"url": url, "output_format": fmt})
    job = DownloadJob(id=uuid.uuid4().hex[:12], url=url)
    with JOBS_LOCK:
        JOBS[job.id] = job
    _append_log("DL", f"Queued [{platform}] {payload.mode}/{fmt} {payload.quality} -> {(payload.title_hint or url)[:60]}")

    t = threading.Thread(target=_download_worker, args=(job, clean_req, platform, start_sec, end_sec), daemon=True)
    t.start()
    return job.snapshot()


@app.get("/api/jobs/{job_id}")
async def get_job(job_id: str) -> dict[str, Any]:
    with JOBS_LOCK:
        job = JOBS.get(job_id)
    if not job:
        raise HTTPException(status_code=404, detail="Job not found.")
    return job.snapshot()


@app.get("/api/jobs/{job_id}/events")
async def job_events(job_id: str) -> StreamingResponse:
    with JOBS_LOCK:
        job = JOBS.get(job_id)
    if not job:
        raise HTTPException(status_code=404, detail="Job not found.")

    queue: asyncio.Queue[dict[str, Any]] = asyncio.Queue()
    with job._lock:
        job.subscribers.append(queue)

    async def event_stream():
        try:
            initial = job.snapshot()
            yield f"data: {json.dumps(initial)}\n\n"
            if initial["status"] in {"done", "error", "cancelled"}:
                return
            while True:
                try:
                    data = await asyncio.wait_for(queue.get(), timeout=15.0)
                    yield f"data: {json.dumps(data)}\n\n"
                    if data["status"] in {"done", "error", "cancelled"}:
                        break
                except asyncio.TimeoutError:
                    yield ": keep-alive\n\n"
        finally:
            with job._lock:
                if queue in job.subscribers:
                    job.subscribers.remove(queue)

    return StreamingResponse(
        event_stream(),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "Connection": "keep-alive",
            "X-Accel-Buffering": "no",
        },
    )


@app.post("/api/jobs/{job_id}/cancel")
async def cancel_job(job_id: str) -> dict[str, Any]:
    with JOBS_LOCK:
        job = JOBS.get(job_id)
    if not job:
        raise HTTPException(status_code=404, detail="Job not found.")
    job.cancel_event.set()
    if job.status in {"queued", "fetching", "downloading", "processing"}:
        job.stage_label = "Cancelling..."
        _emit(job)
    return {"ok": True}


@app.get("/api/jobs/{job_id}/file")
async def download_job_file(job_id: str, request: Request, background_tasks: BackgroundTasks) -> StreamingResponse:
    with JOBS_LOCK:
        job = JOBS.get(job_id)
    if not job or not job.file_path or not job.filename:
        raise HTTPException(status_code=404, detail="Job file not ready or already cleaned up.")
    path = _resolve_safe_ready_file(Path(job.file_path))
    file_size = path.stat().st_size
    media_type = MIME_TYPES.get(path.suffix.lower(), "application/octet-stream")
    encoded_name = quote(job.filename)

    # Full HTTP Range (206 Partial Content) support for mobile download managers & resume
    start = 0
    end = file_size - 1
    status_code = 200
    range_header = request.headers.get("range")
    if range_header:
        m = re.match(r"bytes=(\d*)-(\d*)", range_header.strip())
        if m:
            s_str, e_str = m.groups()
            if s_str:
                start = int(s_str)
            if e_str:
                end = min(file_size - 1, int(e_str))
            if not s_str and e_str:
                start = max(0, file_size - int(e_str))
                end = file_size - 1
            if start >= file_size or start > end:
                raise HTTPException(status_code=416, detail="Requested range not satisfiable.")
            status_code = 206

    content_length = end - start + 1
    headers = {
        "Content-Disposition": f"attachment; filename*=utf-8''{encoded_name}",
        "Content-Length": str(content_length),
        "Accept-Ranges": "bytes",
        "Cache-Control": "no-store",
        "X-Content-Type-Options": "nosniff",
    }
    if status_code == 206:
        headers["Content-Range"] = f"bytes {start}-{end}/{file_size}"

    # Only schedule deferred cleanup after a full download request (not early Range probes)
    if status_code == 200 or end >= file_size - 1:
        def _deferred_cleanup(p: Path) -> None:
            time.sleep(240)
            p.unlink(missing_ok=True)
        background_tasks.add_task(_deferred_cleanup, path)

    # 1 MB chunks for maximum throughput on localhost, Wi-Fi/hotspot, and Tailscale
    def _stream_range():
        remaining = content_length
        with open(path, "rb") as f:
            f.seek(start)
            while remaining > 0:
                chunk = f.read(min(1048576, remaining))
                if not chunk:
                    break
                remaining -= len(chunk)
                yield chunk

    return StreamingResponse(
        _stream_range(),
        status_code=status_code,
        media_type=media_type,
        headers=headers,
    )


@app.get("/api/history")
async def list_history() -> dict[str, Any]:
    _cleanup_old_ready_files()
    with JOBS_LOCK:
        recent = [
            j.snapshot()
            for j in sorted(JOBS.values(), key=lambda x: x.created_at, reverse=True)
            if j.status == "done" and j.filename
        ][:30]
    return {"files": recent}


@app.delete("/api/history")
async def clear_history(payload: Optional[dict[str, Any]] = None) -> dict[str, Any]:
    ids: Optional[set[str]] = None
    if isinstance(payload, dict) and isinstance(payload.get("ids"), list):
        ids = {str(x) for x in payload["ids"]}
    removed = 0
    with JOBS_LOCK:
        targets = [
            jid for jid, j in JOBS.items()
            if j.status in {"done", "error", "cancelled"} and (ids is None or jid in ids)
        ]
        for jid in targets:
            j = JOBS.pop(jid, None)
            if j and j.file_path:
                try:
                    Path(j.file_path).unlink(missing_ok=True)
                except Exception:
                    pass
            removed += 1
    _append_log("History", f"Cleared {removed} history item(s)")
    return {"ok": True, "removed": removed}


@app.get("/api/logs")
async def get_logs() -> dict[str, Any]:
    with APPS_LOGS_LOCK:
        text = "\n".join(APP_LOGS) if APP_LOGS else "No logs recorded yet."
    return {"logs": text, "count": len(APP_LOGS)}


@app.delete("/api/logs")
async def clear_logs() -> dict[str, Any]:
    with APPS_LOGS_LOCK:
        APP_LOGS.clear()
    return {"ok": True}


@app.post("/api/update-engine")
async def update_engine() -> dict[str, Any]:
    if getattr(sys, "frozen", False):
        return {"ok": False, "message": "Self-contained executable: update via the latest ClipFetch.exe release on GitHub."}
    try:
        proc = await asyncio.to_thread(
            subprocess.run,
            [sys.executable, "-m", "pip", "install", "-U", "yt-dlp[default]"],
            capture_output=True,
            text=True,
            timeout=120,
        )
        ok = proc.returncode == 0
        msg = "yt-dlp updated cleanly!" if ok else (proc.stderr or proc.stdout or "Update failed")[-240:]
        _append_log("Engine", msg)
        return {"ok": ok, "message": msg}
    except Exception as exc:
        _append_log("EngineErr", str(exc))
        return {"ok": False, "message": str(exc)}


TOOLS_INSTALL_LOCK = threading.Lock()
TOOLS_INSTALL_STATE: dict[str, Any] = {
    "running": False,
    "percent": 0,
    "stage": "",
    "detail": "",
    "downloaded_bytes": 0,
    "total_bytes": 0,
    "speed_bps": 0,
    "ffmpeg_ok": None,
    "deno_ok": None,
    "error": "",
    "done": False,
}


def _choose_tools_bin_dir() -> Path:
    """Prefer EXE_DIR/bin (matches Inno Setup {app}\\bin); fall back to DATA_DIR/bin if read-only."""
    preferred = EXE_DIR / "bin"
    try:
        preferred.mkdir(parents=True, exist_ok=True)
        probe = preferred / ".write_test"
        probe.write_bytes(b"")
        probe.unlink(missing_ok=True)
        return preferred
    except Exception:
        fallback = DATA_DIR / "bin"
        fallback.mkdir(parents=True, exist_ok=True)
        return fallback


def _resolve_ffmpeg_zip_url() -> str:
    fallback = "https://github.com/GyanD/codexffmpeg/releases/download/9.1/ffmpeg-9.1-essentials_build.zip"
    try:
        r = requests.get(
            "https://api.github.com/repos/GyanD/codexffmpeg/releases/latest",
            headers={"User-Agent": "ClipFetch"},
            timeout=5,
        )
        if r.ok:
            for asset in r.json().get("assets", []):
                name = str(asset.get("name") or "")
                url = str(asset.get("browser_download_url") or "")
                if name.endswith("essentials_build.zip") and url:
                    return url
    except Exception:
        pass
    return fallback


def _parallel_download_file(
    url: str,
    dest: Path,
    on_bytes,
    streams: int = 4,
) -> tuple[bool, int, str]:
    """Download url to dest using parallel HTTP Range requests with single-stream fallback."""
    from concurrent.futures import ThreadPoolExecutor

    final_url = url
    total_len = 0
    accept_ranges = False
    try:
        hr = requests.head(url, headers={"User-Agent": BROWSER_UA}, allow_redirects=True, timeout=12)
        final_url = hr.url or url
        cl = hr.headers.get("Content-Length") or ""
        if cl.isdigit():
            total_len = int(cl)
        accept_ranges = "bytes" in (hr.headers.get("Accept-Ranges") or "").lower()
    except Exception:
        pass

    parts_dir = dest.parent / f".parts_{dest.stem}_{uuid.uuid4().hex[:6]}"
    parts_dir.mkdir(parents=True, exist_ok=True)
    part_paths: list[Path] = []

    try:
        use_multi = accept_ranges and total_len > 4 * 1024 * 1024 and streams > 1
        ranges: list[tuple[int, int, Optional[int]]] = []
        if use_multi:
            chunk_size = (total_len + streams - 1) // streams
            for i in range(streams):
                start = i * chunk_size
                if start >= total_len:
                    break
                end = min(total_len - 1, start + chunk_size - 1)
                ranges.append((i, start, end))
        else:
            ranges.append((0, 0, None))

        part_paths = [parts_dir / f"part_{i}" for i, _, _ in ranges]

        def _fetch_chunk(item: tuple[int, int, Optional[int]]) -> None:
            idx, start, end = item
            hdrs = {"User-Agent": BROWSER_UA}
            if end is not None:
                hdrs["Range"] = f"bytes={start}-{end}"
            p_path = parts_dir / f"part_{idx}"
            last_err: Optional[Exception] = None
            for attempt in range(3):
                try:
                    with requests.get(final_url, headers=hdrs, stream=True, timeout=(12, 45)) as r:
                        r.raise_for_status()
                        with open(p_path, "wb") as f:
                            for chunk in r.iter_content(chunk_size=262144):
                                if chunk:
                                    f.write(chunk)
                                    on_bytes(len(chunk))
                    return
                except Exception as exc:
                    last_err = exc
                    if p_path.exists():
                        try:
                            on_bytes(-p_path.stat().st_size)
                            p_path.unlink(missing_ok=True)
                        except Exception:
                            pass
                    time.sleep(0.8 * (attempt + 1))
            raise last_err or RuntimeError("Download failed")

        with ThreadPoolExecutor(max_workers=len(ranges)) as pool:
            list(pool.map(_fetch_chunk, ranges))

        got = sum(p.stat().st_size for p in part_paths if p.exists())
        if total_len > 0 and got != total_len:
            return False, got, f"Incomplete download ({got} / {total_len} bytes)"

        with open(dest, "wb") as out_f:
            for p in part_paths:
                with open(p, "rb") as in_f:
                    shutil.copyfileobj(in_f, out_f, length=1048576)
        return True, got, ""
    except Exception as exc:
        return False, 0, str(exc)
    finally:
        shutil.rmtree(parts_dir, ignore_errors=True)


def _extract_wanted_from_zip(zip_path: Path, bin_dir: Path, wanted_names: set[str]) -> list[str]:
    extracted: list[str] = []
    bin_dir.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(zip_path, "r") as zf:
        for info in zf.infolist():
            fname = os.path.basename(info.filename)
            if fname and fname.lower() in wanted_names:
                dest_file = bin_dir / fname
                with zf.open(info, "r") as src, open(dest_file, "wb") as dst:
                    shutil.copyfileobj(src, dst, length=1048576)
                extracted.append(fname)
    return extracted


def _install_tools_worker(want_ffmpeg: bool, want_deno: bool) -> None:
    from concurrent.futures import ThreadPoolExecutor

    bin_dir = _choose_tools_bin_dir()
    work_dir = TEMP_DIR / f"tools_{uuid.uuid4().hex[:8]}"
    work_dir.mkdir(parents=True, exist_ok=True)

    lock = threading.Lock()
    dl_counter = {"bytes": 0, "total": 0}
    sw_start = time.time()
    last_ui = {"t": 0.0}

    tasks: list[dict[str, Any]] = []
    if want_ffmpeg:
        url = _resolve_ffmpeg_zip_url()
        tasks.append({
            "key": "ffmpeg",
            "label": "FFmpeg + FFprobe",
            "url": url,
            "zip": work_dir / "ffmpeg.zip",
            "wanted": {"ffmpeg.exe", "ffprobe.exe"},
            "est": 119460000,
        })
    if want_deno:
        tasks.append({
            "key": "deno",
            "label": "Deno JS runtime",
            "url": "https://github.com/denoland/deno/releases/latest/download/deno-x86_64-pc-windows-msvc.zip",
            "zip": work_dir / "deno.zip",
            "wanted": {"deno.exe"},
            "est": 44230000,
        })

    dl_counter["total"] = sum(t["est"] for t in tasks)
    labels = " + ".join(t["label"] for t in tasks)

    def _update_ui(stage: str = "", force: bool = False) -> None:
        now = time.time()
        if not force and (now - last_ui["t"]) < 0.2:
            return
        last_ui["t"] = now
        elapsed = max(0.05, now - sw_start)
        got = max(0, dl_counter["bytes"])
        tot = max(got, dl_counter["total"])
        pct = min(96, int((got * 100) / tot)) if tot > 0 else 50
        spd = int(got / elapsed)
        with TOOLS_INSTALL_LOCK:
            if stage:
                TOOLS_INSTALL_STATE["stage"] = stage
            TOOLS_INSTALL_STATE["percent"] = pct
            TOOLS_INSTALL_STATE["downloaded_bytes"] = got
            TOOLS_INSTALL_STATE["total_bytes"] = tot
            TOOLS_INSTALL_STATE["speed_bps"] = spd
            TOOLS_INSTALL_STATE["detail"] = f"{got / 1048576:.1f} / {tot / 1048576:.1f} MB  ({pct}%)  ·  {spd / 1048576:.2f} MB/s"

    def _on_bytes(delta: int) -> None:
        with lock:
            dl_counter["bytes"] = max(0, dl_counter["bytes"] + delta)
        _update_ui()

    errors: list[str] = []
    outcomes: dict[str, bool] = {"ffmpeg": not want_ffmpeg, "deno": not want_deno}

    try:
        with TOOLS_INSTALL_LOCK:
            TOOLS_INSTALL_STATE.update({
                "stage": f"Downloading {labels} (4x parallel GitHub CDN)...",
                "percent": 2,
                "detail": "Connecting to GitHub CDN…",
            })

        def _run_one(t: dict[str, Any]) -> None:
            ok, _, err = _parallel_download_file(t["url"], t["zip"], _on_bytes, streams=4)
            if not ok:
                errors.append(f"{t['label']}: {err}")
                outcomes[t["key"]] = False
                return
            try:
                _update_ui(f"Extracting {t['label']} into {bin_dir.name}/...", force=True)
                extracted = _extract_wanted_from_zip(t["zip"], bin_dir, t["wanted"])
                if not extracted:
                    errors.append(f"{t['label']}: archive did not contain expected executables")
                    outcomes[t["key"]] = False
                else:
                    outcomes[t["key"]] = True
                    _append_log("Tools", f"Installed {', '.join(extracted)} -> {bin_dir}")
            except Exception as exc:
                errors.append(f"{t['label']} extract failed: {exc}")
                outcomes[t["key"]] = False

        with ThreadPoolExecutor(max_workers=len(tasks)) as pool:
            list(pool.map(_run_one, tasks))

        _bootstrap_path()

        with TOOLS_INSTALL_LOCK:
            TOOLS_INSTALL_STATE.update({
                "running": False,
                "done": True,
                "percent": 100 if not errors else TOOLS_INSTALL_STATE["percent"],
                "stage": "Media tools installed!" if not errors else "Finished with errors",
                "detail": f"Installed to {bin_dir}" if not errors else "; ".join(errors),
                "ffmpeg_ok": outcomes["ffmpeg"],
                "deno_ok": outcomes["deno"],
                "error": "; ".join(errors),
            })
    except Exception as exc:
        _append_log("ToolsErr", str(exc))
        with TOOLS_INSTALL_LOCK:
            TOOLS_INSTALL_STATE.update({
                "running": False,
                "done": True,
                "stage": "Installation failed",
                "detail": str(exc),
                "error": str(exc),
            })
    finally:
        shutil.rmtree(work_dir, ignore_errors=True)


@app.post("/api/tools/install")
async def start_tools_install(payload: Optional[dict[str, Any]] = None) -> dict[str, Any]:
    if os.name != "nt":
        return {"ok": False, "error": "Automatic in-app installer is for Windows. Install ffmpeg and deno via your package manager."}
    want_ffmpeg = True if payload is None else bool(payload.get("ffmpeg", True))
    want_deno = True if payload is None else bool(payload.get("deno", True))
    if not want_ffmpeg and not want_deno:
        want_ffmpeg = not (_find_binary("ffmpeg") and _find_binary("ffprobe"))
        want_deno = not _find_binary("deno")
    if not want_ffmpeg and not want_deno:
        return {"ok": True, "already_installed": True}

    with TOOLS_INSTALL_LOCK:
        if TOOLS_INSTALL_STATE["running"]:
            return {"ok": True, "already_running": True}
        TOOLS_INSTALL_STATE.update({
            "running": True,
            "done": False,
            "percent": 1,
            "stage": "Starting fast download…",
            "detail": "",
            "downloaded_bytes": 0,
            "total_bytes": 0,
            "speed_bps": 0,
            "ffmpeg_ok": None,
            "deno_ok": None,
            "error": "",
        })

    threading.Thread(target=_install_tools_worker, args=(want_ffmpeg, want_deno), daemon=True).start()
    return {"ok": True, "started": True}


@app.get("/api/tools/install/status")
async def get_tools_install_status() -> dict[str, Any]:
    with TOOLS_INSTALL_LOCK:
        snap = dict(TOOLS_INSTALL_STATE)
    snap["ffmpeg"] = bool(_find_binary("ffmpeg"))
    snap["ffprobe"] = bool(_find_binary("ffprobe"))
    snap["js_runtime"] = "deno" if _find_binary("deno") else ("node" if _find_binary("node") else None)
    return snap
