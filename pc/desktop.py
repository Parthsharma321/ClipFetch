"""ClipFetch Desktop Launcher — Developed by Parth Sharma (MIT License).

Starts the local FastAPI engine on a free localhost port and opens ClipFetch
in a native desktop window (via pywebview / Edge WebView2 on Windows, WebKit on Linux),
falling back gracefully to the system browser if no embedded webview runtime is available.
"""
from __future__ import annotations

import os
import socket
import sys
import threading
import time
import webbrowser

APP_NAME = "ClipFetch"
APP_VERSION = "3.1.1"
APP_AUTHOR = "Parth Sharma"
APP_URL_HOST = "127.0.0.1"


def _find_free_port(preferred: int = 8000) -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        if s.connect_ex((APP_URL_HOST, preferred)) != 0:
            return preferred
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind((APP_URL_HOST, 0))
        return int(s.getsockname()[1])


def _wait_for_server(port: int, timeout: float = 15.0) -> bool:
    deadline = time.time() + timeout
    while time.time() < deadline:
        try:
            with socket.create_connection((APP_URL_HOST, port), timeout=0.4):
                return True
        except OSError:
            time.sleep(0.1)
    return False


def _hide_windows_console_popups() -> None:
    """Prevent every child process (ffmpeg, ffprobe, deno, yt-dlp) from flashing a black console window on Windows."""
    if sys.platform != "win32":
        return
    import subprocess

    create_no_window = getattr(subprocess, "CREATE_NO_WINDOW", 0x08000000)
    create_new_console = getattr(subprocess, "CREATE_NEW_CONSOLE", 0x00000010)
    if getattr(subprocess.Popen, "_clipfetch_patched", False):
        return

    orig_popen_init = subprocess.Popen.__init__

    def _patched_popen_init(self, *args, **kwargs):
        flags = kwargs.get("creationflags", 0) or 0
        if not (flags & create_new_console):
            kwargs["creationflags"] = flags | create_no_window
            if kwargs.get("startupinfo") is None:
                si = subprocess.STARTUPINFO()
                si.dwFlags |= subprocess.STARTF_USESHOWWINDOW
                si.wShowWindow = 0  # SW_HIDE
                kwargs["startupinfo"] = si
        return orig_popen_init(self, *args, **kwargs)

    subprocess.Popen.__init__ = _patched_popen_init  # type: ignore[method-assign]
    subprocess.Popen._clipfetch_patched = True  # type: ignore[attr-defined]


def _setup_safe_stdio() -> None:
    """In PyInstaller console=False builds, sys.stdout/sys.stderr are None, which crashes uvicorn logging."""
    if sys.stdout is not None and sys.stderr is not None:
        return
    try:
        if os.name == "nt":
            log_dir = os.path.join(os.environ.get("LOCALAPPDATA") or os.path.expanduser("~"), "ClipFetch")
        else:
            log_dir = os.path.join(os.environ.get("XDG_DATA_HOME") or os.path.expanduser("~/.local/share"), "ClipFetch")
        os.makedirs(log_dir, exist_ok=True)
        log_file = open(os.path.join(log_dir, "clipfetch.log"), "a", encoding="utf-8", buffering=1)
    except Exception:
        log_file = open(os.devnull, "w", encoding="utf-8")
    if sys.stdout is None:
        sys.stdout = log_file
    if sys.stderr is None:
        sys.stderr = log_file


def _run_server(port: int, server_holder: dict) -> None:
    if not getattr(sys, "frozen", False):
        web_dir = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "web"))
        if os.path.isdir(web_dir) and web_dir not in sys.path:
            sys.path.insert(0, web_dir)
    import uvicorn
    import app as clipfetch_app

    config = uvicorn.Config(
        clipfetch_app.app,
        host=APP_URL_HOST,
        port=port,
        log_level="warning",
        log_config=None,
        access_log=False,
    )
    server = uvicorn.Server(config)
    server_holder["server"] = server
    server.run()


def _fallback_browser(url: str, server_holder: dict) -> None:
    print(f"{APP_NAME} v{APP_VERSION} by {APP_AUTHOR}")
    print(f"Running at {url}  (Close this window or press Ctrl+C to quit.)")
    webbrowser.open(url)
    try:
        while True:
            time.sleep(0.5)
    except KeyboardInterrupt:
        pass
    finally:
        srv = server_holder.get("server")
        if srv is not None:
            srv.should_exit = True


def main() -> None:
    _setup_safe_stdio()
    _hide_windows_console_popups()
    # Ensure multiprocessing / PyInstaller behave cleanly on Windows
    if sys.platform == "win32":
        os.environ.setdefault("PYTHONUTF8", "1")
        try:
            import ctypes
            ctypes.windll.shell32.SetCurrentProcessExplicitAppUserModelID("ParthSharma.ClipFetch")
        except Exception:
            pass

    port = _find_free_port(8000)
    url = f"http://{APP_URL_HOST}:{port}/"
    server_holder: dict = {}

    server_thread = threading.Thread(
        target=_run_server,
        args=(port, server_holder),
        daemon=True,
    )
    server_thread.start()

    if not _wait_for_server(port, timeout=15.0):
        print(f"Failed to start {APP_NAME} backend on {url}", file=sys.stderr)
        sys.exit(1)

    # Check for --browser CLI flag
    if "--browser" in sys.argv:
        _fallback_browser(url, server_holder)
        return

    # Try opening a native desktop window (pywebview)
    try:
        import webview

        window = webview.create_window(
            title=f"{APP_NAME} v{APP_VERSION} — by {APP_AUTHOR}",
            url=url,
            width=1280,
            height=820,
            min_size=(480, 600),
            background_color="#0c0e12",
            text_select=True,
        )

        def _on_closed() -> None:
            srv = server_holder.get("server")
            if srv is not None:
                srv.should_exit = True
                srv.force_exit = True

        try:
            window.events.closed += _on_closed
        except Exception:
            pass

        # Allow file downloads straight to the user's Downloads folder inside WebView2
        webview.settings["ALLOW_DOWNLOADS"] = True
        webview.start(private_mode=False)
    except Exception as exc:
        print(f"Native window unavailable ({exc}); opening default browser instead.")
        _fallback_browser(url, server_holder)
    finally:
        srv = server_holder.get("server")
        if srv is not None:
            srv.should_exit = True
            srv.force_exit = True
        server_thread.join(timeout=1.5)
        try:
            if sys.stdout is not None:
                sys.stdout.flush()
            if sys.stderr is not None:
                sys.stderr.flush()
        except Exception:
            pass
        os._exit(0)


if __name__ == "__main__":
    main()
