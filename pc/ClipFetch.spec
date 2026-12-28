# -*- mode: python ; coding: utf-8 -*-
import sys
from pathlib import Path
from PyInstaller.utils.hooks import collect_data_files, collect_submodules

root = Path(SPECPATH).resolve()
repo_root = root.parent
web_dir = repo_root / "web"

datas = [
    (str(web_dir / "static"), "static"),
    (str(repo_root / "LICENSE"), "."),
]
# Include yt-dlp-ejs JS challenge scripts, gallery-dl extractors, certifi CA bundle
datas += collect_data_files("certifi")
try:
    datas += collect_data_files("yt_dlp_ejs")
except Exception:
    pass
try:
    datas += collect_data_files("webview")
except Exception:
    pass

hiddenimports = [
    "app",
    "uvicorn.logging",
    "uvicorn.loops",
    "uvicorn.loops.auto",
    "uvicorn.protocols",
    "uvicorn.protocols.http",
    "uvicorn.protocols.http.auto",
    "uvicorn.protocols.http.h11_impl",
    "uvicorn.protocols.http.httptools_impl",
    "uvicorn.protocols.websockets",
    "uvicorn.protocols.websockets.auto",
    "uvicorn.lifespan",
    "uvicorn.lifespan.on",
    "uvicorn.lifespan.off",
    "mutagen.id3",
    "mutagen.mp4",
    "mutagen.flac",
    "mutagen.oggopus",
    "mutagen.oggvorbis",
    "PIL.Image",
    "PIL.ImageOps",
    "gallery_dl",
    "yt_dlp",
]
hiddenimports += collect_submodules("yt_dlp.extractor")
hiddenimports += collect_submodules("gallery_dl.extractor")

a = Analysis(
    [str(root / "desktop.py")],
    pathex=[str(root), str(web_dir)],
    binaries=[],
    datas=datas,
    hiddenimports=hiddenimports,
    hookspath=[],
    hooksconfig={},
    runtime_hooks=[],
    excludes=["tkinter", "matplotlib", "numpy", "scipy", "pandas", "pytest"],
    noarchive=False,
)

pyz = PYZ(a.pure)

exe_kwargs = dict(
    name="ClipFetch",
    debug=False,
    bootloader_ignore_signals=False,
    strip=False,
    upx=False,
    console=False,  # Clean GUI app (no black cmd window!)
    disable_windowed_traceback=False,
)

if sys.platform == "win32":
    exe_kwargs["icon"] = str(web_dir / "static" / "favicon.ico")
    exe_kwargs["version"] = str(root / "version_info.txt")

exe = EXE(
    pyz,
    a.scripts,
    a.binaries,
    a.datas,
    [],
    **exe_kwargs,
)
