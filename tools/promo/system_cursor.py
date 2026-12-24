import argparse
import ctypes
import hashlib
import json
import os
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
STORE = HERE / "cursor"
IDC_ARROW = 32512
IMAGE_CURSOR = 2
LR_LOADFROMFILE = 0x10
DI_NORMAL = 3
REFERENCE_GUI_SCALE = 3
SLOT_GUI_PX = 18


def _win():
    from ctypes import wintypes as wt
    user32 = ctypes.WinDLL("user32", use_last_error=True)
    gdi32 = ctypes.WinDLL("gdi32", use_last_error=True)
    try:
        user32.SetProcessDpiAwarenessContext(ctypes.c_void_p(-4))
    except (AttributeError, OSError):
        pass

    class CURSORINFO(ctypes.Structure):
        _fields_ = [("cbSize", wt.DWORD), ("flags", wt.DWORD), ("hCursor", wt.HANDLE), ("ptScreenPos", wt.POINT)]

    class ICONINFO(ctypes.Structure):
        _fields_ = [("fIcon", wt.BOOL), ("xHotspot", wt.DWORD), ("yHotspot", wt.DWORD), ("hbmMask", wt.HBITMAP),
                    ("hbmColor", wt.HBITMAP)]

    class BITMAPINFOHEADER(ctypes.Structure):
        _fields_ = [("biSize", wt.DWORD), ("biWidth", wt.LONG), ("biHeight", wt.LONG), ("biPlanes", wt.WORD),
                    ("biBitCount", wt.WORD), ("biCompression", wt.DWORD), ("biSizeImage", wt.DWORD),
                    ("biXPelsPerMeter", wt.LONG), ("biYPelsPerMeter", wt.LONG), ("biClrUsed", wt.DWORD),
                    ("biClrImportant", wt.DWORD)]

    user32.LoadImageW.restype = wt.HANDLE
    user32.LoadImageW.argtypes = [wt.HINSTANCE, wt.LPCWSTR, wt.UINT, ctypes.c_int, ctypes.c_int, wt.UINT]
    user32.LoadCursorW.restype = wt.HANDLE
    user32.LoadCursorW.argtypes = [wt.HINSTANCE, ctypes.c_void_p]
    user32.GetIconInfo.argtypes = [wt.HANDLE, ctypes.POINTER(ICONINFO)]
    user32.GetCursorInfo.argtypes = [ctypes.POINTER(CURSORINFO)]
    user32.DrawIconEx.argtypes = [wt.HDC, ctypes.c_int, ctypes.c_int, wt.HANDLE, ctypes.c_int, ctypes.c_int, wt.UINT,
                                  wt.HBRUSH, wt.UINT]
    user32.DestroyCursor.argtypes = [wt.HANDLE]
    gdi32.CreateCompatibleDC.restype = wt.HDC
    gdi32.CreateCompatibleDC.argtypes = [wt.HDC]
    gdi32.CreateDIBSection.restype = wt.HBITMAP
    gdi32.CreateDIBSection.argtypes = [wt.HDC, ctypes.c_void_p, wt.UINT, ctypes.POINTER(ctypes.c_void_p), wt.HANDLE,
                                       wt.DWORD]
    gdi32.SelectObject.restype = wt.HGDIOBJ
    gdi32.SelectObject.argtypes = [wt.HDC, wt.HGDIOBJ]
    gdi32.DeleteObject.argtypes = [wt.HGDIOBJ]
    gdi32.DeleteDC.argtypes = [wt.HDC]
    return user32, gdi32, CURSORINFO, ICONINFO, BITMAPINFOHEADER


def _render(handle, size):
    user32, gdi32, _, _, BITMAPINFOHEADER = _win()
    planes = []
    for fill in (0x00, 0xFF):
        dc = gdi32.CreateCompatibleDC(None)
        header = BITMAPINFOHEADER()
        header.biSize = ctypes.sizeof(BITMAPINFOHEADER)
        header.biWidth = size
        header.biHeight = -size
        header.biPlanes = 1
        header.biBitCount = 32
        bits = ctypes.c_void_p()
        bmp = gdi32.CreateDIBSection(dc, ctypes.byref(header), 0, ctypes.byref(bits), None, 0)
        old = gdi32.SelectObject(dc, bmp)
        ctypes.memset(bits, fill, size * size * 4)
        if not user32.DrawIconEx(dc, 0, 0, handle, size, size, 0, None, DI_NORMAL):
            raise OSError(f"DrawIconEx failed: {ctypes.get_last_error()}")
        data = np.frombuffer(ctypes.string_at(bits, size * size * 4), np.uint8).reshape(size, size, 4)[..., :3]
        planes.append(data.astype(np.float64))
        gdi32.SelectObject(dc, old)
        gdi32.DeleteObject(bmp)
        gdi32.DeleteDC(dc)
    black, white = planes
    alpha = np.clip(1.0 - (white - black).mean(axis=2) / 255.0, 0.0, 1.0)
    safe = np.where(alpha > 0, alpha, 1.0)[..., None]
    color = np.clip(black / safe, 0, 255)
    bgra = np.zeros((size, size, 4), np.uint8)
    bgra[..., :3] = np.round(color).astype(np.uint8)
    bgra[..., 3] = np.round(alpha * 255).astype(np.uint8)
    bgra[bgra[..., 3] == 0, :3] = 0
    return bgra


def _hotspot(handle):
    user32, gdi32, _, ICONINFO, _ = _win()
    info = ICONINFO()
    if not user32.GetIconInfo(handle, ctypes.byref(info)):
        raise OSError("GetIconInfo failed")
    for bmp in (info.hbmMask, info.hbmColor):
        if bmp:
            gdi32.DeleteObject(bmp)
    return int(info.xHotspot), int(info.yHotspot)


def _arrow_file():
    import winreg
    with winreg.OpenKey(winreg.HKEY_CURRENT_USER, r"Control Panel\Cursors") as key:
        try:
            path = winreg.QueryValueEx(key, "Arrow")[0]
        except OSError:
            path = ""
        try:
            base = int(winreg.QueryValueEx(key, "CursorBaseSize")[0])
        except OSError:
            base = 32
    return os.path.expandvars(path), base


def _crop(bgra, hx, hy):
    ys, xs = np.nonzero(bgra[..., 3])
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    return bgra[y0:y1, x0:x1].copy(), hx - x0, hy - y0


def raster_hash(bgra):
    return hashlib.sha256(bgra.tobytes()).hexdigest()


def opaque_hash(bgr, mask):
    return hashlib.sha256(np.ascontiguousarray(bgr[mask]).tobytes()).hexdigest()


def grab(gui_scale, variants):
    user32, gdi32, CURSORINFO, _, _ = _win()
    path, base = _arrow_file()
    arrow = user32.LoadCursorW(None, ctypes.c_void_p(IDC_ARROW))
    info = CURSORINFO()
    info.cbSize = ctypes.sizeof(CURSORINFO)
    user32.GetCursorInfo(ctypes.byref(info))
    current_is_arrow = bool(info.hCursor) and info.hCursor == arrow
    meta = {"source": path or "IDC_ARROW (built-in)", "cursorBaseSize": base, "guiScale": gui_scale,
            "referenceGuiScale": REFERENCE_GUI_SCALE, "currentCursorIsArrow": current_is_arrow, "variants": {}}
    native = _render(info.hCursor if current_is_arrow else arrow, base)
    meta["currentCursorNativeHash"] = raster_hash(native)
    if path:
        handle = user32.LoadImageW(None, path, IMAGE_CURSOR, base, base, LR_LOADFROMFILE)
        meta["fileRenderAtBaseMatchesCurrentCursor"] = raster_hash(_render(handle, base)) == meta["currentCursorNativeHash"]
        user32.DestroyCursor(handle)
    size_a = int(round(base * gui_scale / REFERENCE_GUI_SCALE))
    for name, factor in variants.items():
        size = int(round(size_a * factor))
        handle = user32.LoadImageW(None, path, IMAGE_CURSOR, size, size, LR_LOADFROMFILE) if path else arrow
        if not handle:
            raise OSError(f"LoadImageW({path}, {size}) failed: {ctypes.get_last_error()}")
        hx, hy = _hotspot(handle)
        bgra = _render(handle, size)
        if path:
            user32.DestroyCursor(handle)
        hx_full, hy_full = hx, hy
        crop, hx, hy = _crop(bgra, hx, hy)
        visible = int(crop.shape[0] - hy)
        slot = SLOT_GUI_PX * gui_scale
        meta["variants"][name] = {"cell": size, "hotspotInCell": [hx_full, hy_full], "width": int(crop.shape[1]),
                                  "height": int(crop.shape[0]), "hotspot": [int(hx), int(hy)],
                                  "sha256": raster_hash(crop), "slotPx": slot,
                                  "heightToSlot": round(crop.shape[0] / slot, 3), "factor": factor}
        save_png(crop, STORE / f"arrow_{name}.png")
    (STORE / "cursor.json").write_text(json.dumps(meta, indent=2), encoding="utf-8")
    return meta


def save_png(bgra, path):
    from PIL import Image
    path.parent.mkdir(parents=True, exist_ok=True)
    rgba = bgra[..., [2, 1, 0, 3]]
    Image.fromarray(rgba, "RGBA").save(path)


def load(name):
    from PIL import Image
    meta = json.loads((STORE / "cursor.json").read_text(encoding="utf-8"))
    v = meta["variants"][name]
    rgba = np.array(Image.open(STORE / f"arrow_{name}.png").convert("RGBA"))
    bgra = np.ascontiguousarray(rgba[..., [2, 1, 0, 3]])
    if raster_hash(bgra) != v["sha256"]:
        raise SystemExit(f"cursor raster {name} does not match cursor.json")
    return bgra, tuple(v["hotspot"]), meta


def ensure(gui_scale, variants, regrab=True):
    if sys.platform == "win32" and regrab:
        return grab(gui_scale, variants)
    meta = json.loads((STORE / "cursor.json").read_text(encoding="utf-8"))
    if meta["guiScale"] != gui_scale or set(meta["variants"]) != set(variants):
        raise SystemExit("the stored cursor rasters were made for another GUI scale or variant set; grab on Windows")
    return meta


class Stamp:
    def __init__(self, name):
        self.bgra, (self.hx, self.hy), self.meta = load(name)
        self.name = name
        self.alpha = self.bgra[..., 3].astype(np.uint16)
        self.color = self.bgra[..., :3].astype(np.uint16)
        self.opaque = self.bgra[..., 3] == 255
        self.expected = opaque_hash(self.bgra[..., :3], self.opaque)
        self.hashes = {}
        self.clipped = 0
        self.drawn = 0

    def draw(self, frame, x, y):
        h, w = self.bgra.shape[:2]
        x0, y0 = x - self.hx, y - self.hy
        fx0, fy0 = max(0, x0), max(0, y0)
        fx1, fy1 = min(frame.shape[1], x0 + w), min(frame.shape[0], y0 + h)
        if fx0 >= fx1 or fy0 >= fy1:
            self.clipped += 1
            return
        sx0, sy0 = fx0 - x0, fy0 - y0
        sx1, sy1 = sx0 + (fx1 - fx0), sy0 + (fy1 - fy0)
        a = self.alpha[sy0:sy1, sx0:sx1, None]
        roi = frame[fy0:fy1, fx0:fx1].astype(np.uint16)
        out = (self.color[sy0:sy1, sx0:sx1] * a + roi * (255 - a) + 127) // 255
        frame[fy0:fy1, fx0:fx1] = out.astype(np.uint8)
        self.drawn += 1
        if (sx0, sy0, sx1, sy1) != (0, 0, w, h):
            self.clipped += 1
            return
        got = opaque_hash(frame[fy0:fy1, fx0:fx1], self.opaque)
        self.hashes[got] = self.hashes.get(got, 0) + 1

    def summary(self):
        same = len(self.hashes) == 1 and self.expected in self.hashes
        return (f"cursor {self.name}: raster sha256 {self.meta['variants'][self.name]['sha256'][:16]}, drawn in "
                f"{self.drawn} frames, opaque-pixel hash after drawing: {len(self.hashes)} distinct value(s) "
                f"{'= raster' if same else '!= raster'}, clipped {self.clipped} ({'PASS' if same else 'FAIL'})")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--gui-scale", type=int, default=5)
    p.add_argument("--b", type=float, default=1.6)
    a = p.parse_args()
    print(json.dumps(grab(a.gui_scale, {"A": 1.0, "B": a.b}), indent=2))


if __name__ == "__main__":
    main()
