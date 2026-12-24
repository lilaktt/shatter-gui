import argparse
import ctypes
import json
import statistics
import sys
import time
from ctypes import wintypes as wt
from datetime import datetime
from pathlib import Path

HERE = Path(__file__).resolve().parent
VK_LBUTTON, VK_RBUTTON, VK_MBUTTON, VK_SHIFT, VK_F10 = 0x01, 0x02, 0x04, 0x10, 0x79
CREATE_WAITABLE_TIMER_HIGH_RESOLUTION = 0x00000002
TIMER_ALL_ACCESS = 0x1F0003
INFINITE = 0xFFFFFFFF


def main():
    p = argparse.ArgumentParser(description="Records the mouse position and buttons to CSV (time_ms,x,y,buttons).")
    p.add_argument("--seconds", type=float, default=300)
    p.add_argument("--hz", type=int, default=500)
    p.add_argument("--gui-scale", type=int, default=3)
    p.add_argument("--out", default=str(HERE / "recordings"))
    p.add_argument("--delay", type=float, default=5)
    a = p.parse_args()
    if sys.platform != "win32":
        raise SystemExit("Windows only")
    user32 = ctypes.WinDLL("user32", use_last_error=True)
    kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    winmm = ctypes.WinDLL("winmm")
    try:
        user32.SetProcessDpiAwarenessContext(ctypes.c_void_p(-4))
    except (AttributeError, OSError):
        pass
    user32.GetAsyncKeyState.restype = ctypes.c_short
    kernel32.CreateWaitableTimerExW.restype = wt.HANDLE
    kernel32.CreateWaitableTimerExW.argtypes = [ctypes.c_void_p, wt.LPCWSTR, wt.DWORD, wt.DWORD]
    kernel32.SetWaitableTimer.argtypes = [wt.HANDLE, ctypes.POINTER(ctypes.c_longlong), wt.LONG, ctypes.c_void_p,
                                          ctypes.c_void_p, wt.BOOL]
    kernel32.WaitForSingleObject.argtypes = [wt.HANDLE, wt.DWORD]
    winmm.timeBeginPeriod(1)
    timer = kernel32.CreateWaitableTimerExW(None, None, CREATE_WAITABLE_TIMER_HIGH_RESOLUTION, TIMER_ALL_ACCESS)
    if not timer:
        timer = kernel32.CreateWaitableTimerExW(None, None, 0, TIMER_ALL_ACCESS)
    period = 1.0 / a.hz
    period_ns = int(period * 1e9)
    due = ctypes.c_longlong(0)
    out = Path(a.out)
    out.mkdir(parents=True, exist_ok=True)
    stamp = datetime.now().strftime("%Y%m%d-%H%M%S")
    csv_path = out / f"mouse-{stamp}.csv"
    meta_path = out / f"mouse-{stamp}.json"
    screen = [user32.GetSystemMetrics(0), user32.GetSystemMetrics(1)]
    print(f"Recording starts in {a.delay:.0f} s: switch to Minecraft and open the inventory. Press F10 to stop "
          f"(or wait {a.seconds / 60:.1f} min).", flush=True)
    time.sleep(a.delay)
    print("Recording...", flush=True)
    point = wt.POINT()
    intervals = []
    rows = 0
    t0 = time.perf_counter_ns()
    last = None
    next_report = 10.0
    with open(csv_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("time_ms,x,y,buttons\n")
        while True:
            now = time.perf_counter_ns()
            t = (now - t0) / 1e6
            user32.GetCursorPos(ctypes.byref(point))
            buttons = 0
            if user32.GetAsyncKeyState(VK_LBUTTON) & 0x8000:
                buttons |= 1
            if user32.GetAsyncKeyState(VK_RBUTTON) & 0x8000:
                buttons |= 2
            if user32.GetAsyncKeyState(VK_MBUTTON) & 0x8000:
                buttons |= 4
            if user32.GetAsyncKeyState(VK_SHIFT) & 0x8000:
                buttons |= 8
            f.write(f"{t:.3f},{point.x},{point.y},{buttons}\n")
            rows += 1
            if last is not None:
                intervals.append(t - last)
            last = t
            if rows % 500 == 0:
                f.flush()
            if t / 1000 >= next_report:
                print(f"  {t / 1000:.0f} s, {rows} samples", flush=True)
                next_report += 10
            if t / 1000 >= a.seconds or user32.GetAsyncKeyState(VK_F10) & 0x8000:
                break
            deadline = t0 + rows * period_ns
            remaining = deadline - time.perf_counter_ns()
            if remaining > 0:
                due.value = -max(1, remaining // 100)
                kernel32.SetWaitableTimer(timer, ctypes.byref(due), 0, None, None, False)
                kernel32.WaitForSingleObject(timer, INFINITE)
    winmm.timeEndPeriod(1)
    rate = len(intervals) / (sum(intervals) / 1000) if intervals else 0
    q = sorted(intervals)
    meta = {"csv": csv_path.name, "started": stamp, "seconds": round(last / 1000, 3) if last else 0, "samples": rows,
            "rateHz": round(rate, 1), "medianIntervalMs": round(statistics.median(q), 3) if q else None,
            "p99IntervalMs": round(q[int(len(q) * 0.99)], 3) if q else None, "maxIntervalMs": round(q[-1], 3) if q else None,
            "guiScale": a.gui_scale, "screen": screen, "columns": "time_ms,x,y,buttons (1 left, 2 right, 4 middle, 8 shift)"}
    meta_path.write_text(json.dumps(meta, indent=2), encoding="utf-8")
    print(json.dumps(meta, indent=2))


if __name__ == "__main__":
    main()
