"""
LuminFish PC macro for Sol's RNG fishing (Windows, Roblox PC client).

It works like any other PC macro: it looks at the Roblox window, finds the fishing bar, and clicks with the real mouse.
The reel logic is the same "tap ledger" engine as the LuminFish phone app (tested here against a simulated bar).

Install once:   pip install mss numpy opencv-python
Run:            python fishmacro.py
Hotkeys:        F1 = start / stop     F2 = pause / resume     F3 = quit
First run:      writes config.json. Put the mouse on each spot and calibrate it (Roblox must be open, windowed or fullscreen):
                python fishmacro.py --pick roi         (two corners of the area where the fishing bar appears)
                python fishmacro.py --pick cast        (where to click to cast)
                python fishmacro.py --pick reel        (where the mouse sits while reeling)
                python fishmacro.py --pick dismiss     (the X / close spot of the caught panel)
                python fishmacro.py --pick inv / sellall / confirm   (only if you use selling)
Check it:       python fishmacro.py --selftest         (simulated bar + detector test, no Roblox needed)
                python fishmacro.py --debug            (shows what the macro sees)
"""
import ctypes
import json
import math
import os
import sys
import threading
import time

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
CFG_PATH = os.path.join(HERE, "config.json")

DEFAULTS = {
    # everything is a fraction of the Roblox window (x, y), so it survives other window sizes
    "bar_roi": [0.20, 0.10, 0.80, 0.45],      # left, top, right, bottom of the area where the fishing bar shows up
    "cast_mode": "click",                      # "click" = click cast_point, "key" = press cast_key
    "cast_point": [0.50, 0.80],
    "cast_key": "",
    "reel_point": [0.50, 0.35],                # the mouse waits here while reeling (any spot in the game works)
    "dismiss_point": [0.641, 0.102],           # close spot of the caught / failed panel
    "inv_point": [0.051, 0.463],
    "sellall_point": [0.47, 0.704],
    "confirm_point": [0.534, 0.611],
    "sell_every": 0,                           # sell after this many catches (0 = never). Needs the points above.
    "max_bar_wait": 30,                        # seconds to wait for the bar after casting
    "tap_hold_ms": 35,                         # how long each reel click is held
    "tap_gap_ms": 70,                          # smallest time between two reel clicks
    "post_reel_wait": 1.3,                     # seconds to wait after the bar is gone before closing the panel
    "after_close_wait": 0.8,
    "gain_frac": 0.0248,                       # start values of the engine: lift per click and fall speed, as a fraction
    "drain_frac": 0.0919,                      # of the window width (they are learned while reeling)
    "delay_ms": 35.0,
    "ui": "teal",                              # "teal" = current bar (teal zone, marker at the left end), "old" = blue fill
}


# ---------------------------------------------------------------- reel engine (port of the phone app's Tapper)
class Tapper:
    def __init__(self):
        self.reset(50.0, 190.0, 35.0, 35, 70)

    def reset(self, gain0, drain0, delay0, hold_ms, gap_ms):
        self.taps = []            # [fire_ms, state]  state 0 in flight, 1 lift seen, 2 lost
        self.zh = []
        self.gain = max(gain0, 5.0)
        self.drain = max(drain0, 10.0)
        self.delay = min(max(delay0, 5.0), 140.0)
        self.g_lo, self.g_hi = self.gain * 0.8, self.gain * 1.25
        self.d_lo, self.d_hi = self.drain * 0.75, self.drain * 1.3
        self.hold = float(hold_ms)
        self.min_gap = max(gap_ms, hold_ms + 20)
        self.pts = 0.0
        self.pp = 0.0
        self.acc = 0.0
        self.zc = 0.0
        self.zw = 0.0
        self.zv = 0.0
        self.have_zone = False
        self.last_fire = 0.0
        self.dt_ema = 25.0
        self.quiet_t = 0.0
        self.quiet_p = 0.0

    def in_flight(self):
        return sum(1 for t in self.taps if t[1] == 0)

    def usable(self, now):
        return self.pts != 0 and self.have_zone and now - self.pts <= 300.0

    def see(self, cap_t, tip, have_tip, zone_center, zone_width):
        self.zc, self.zw, self.have_zone = zone_center, zone_width, True
        self.zh.append((cap_t, zone_center))
        while self.zh and cap_t - self.zh[0][0] > 400.0:
            self.zh.pop(0)
        old = None
        for z in self.zh:
            if 100.0 <= cap_t - z[0] <= 260.0:
                old = z
                break
        if old is not None:
            v = (zone_center - old[1]) / ((cap_t - old[0]) / 1000.0)
            self.zv = 0.0 if abs(v) < 25.0 else 0.6 * self.zv + 0.4 * v
        if not have_tip:
            return
        if self.pts != 0 and cap_t > self.pts:
            dt = (cap_t - self.pts) / 1000.0
            if dt < 0.3:
                self.dt_ema = 0.9 * self.dt_ema + 0.1 * dt * 1000.0
                self.acc += tip - (self.pp - self.drain * dt)       # lift since the previous picture
                fl = [t for t in self.taps if t[1] == 0]
                while fl and self.acc >= 0.6 * self.gain and fl[0][0] < cap_t:
                    t = fl.pop(0)
                    t[1] = 1
                    lat = cap_t - t[0] - 0.5 * self.dt_ema
                    if 5.0 < lat < 200.0:
                        self.delay = 0.95 * self.delay + 0.05 * lat
                    if not fl and self.acc < 1.6 * self.gain:
                        g = 0.96 * self.gain + 0.04 * min(max(self.acc, 0.5 * self.gain), 1.6 * self.gain)
                        self.gain = min(max(g, self.g_lo), self.g_hi)
                    self.acc -= self.gain
                self.acc = min(max(self.acc, -0.5 * self.gain), 2.5 * self.gain) if fl else 0.0
                lim = max(220.0, 3.0 * self.delay)
                for t in fl:
                    if cap_t - t[0] > lim:
                        t[1] = 2
                if self.in_flight() == 0:                            # a quiet stretch shows how fast the marker falls
                    if self.quiet_t != 0 and self.quiet_t <= cap_t:
                        qd = (cap_t - self.quiet_t) / 1000.0
                        if qd >= 0.08:
                            d = (self.quiet_p - tip) / qd
                            if 0.5 * self.drain < d < 1.6 * self.drain:
                                self.drain = min(max(0.96 * self.drain + 0.04 * d, self.d_lo), self.d_hi)
                            self.quiet_t, self.quiet_p = cap_t, tip
                    else:
                        self.quiet_t, self.quiet_p = cap_t, tip
                else:
                    self.quiet_t = 0.0
        self.pts, self.pp = cap_t, tip
        self.taps = [t for t in self.taps if not (t[1] != 0 and t[0] < cap_t - 1500.0)]

    def want_tap(self, now, gap_ms):
        if not self.usable(now):
            return False
        if now - self.last_fire < max(gap_ms, self.min_gap):
            return False
        n = self.in_flight()
        horizon = now + self.delay + self.hold / 2.0
        p_t = self.pp - self.drain * (horizon - self.pts) / 1000.0 + self.gain * n
        z_t = self.zc + min(max(self.zv * (horizon - self.pts) / 1000.0, -self.zw), self.zw)
        return p_t < z_t - 0.5 * self.gain

    def commit(self, now):
        self.last_fire = now
        self.taps.append([now, 0])


# ---------------------------------------------------------------- bar detector (HSV, any zone colour)
def find_bar(bgr):
    """Returns dict(tip, have_tip, zl, zr, have_zone, x, y, w, h) in pixels of bgr, or None when there is no bar."""
    import cv2
    hsv = cv2.cvtColor(bgr, cv2.COLOR_BGR2HSV)
    blue = cv2.inRange(hsv, (98, 55, 100), (135, 255, 255))
    a = cv2.inRange(hsv, (0, 55, 100), (94, 255, 255))
    b = cv2.inRange(hsv, (141, 55, 100), (179, 255, 255))
    zone = cv2.bitwise_and(cv2.bitwise_or(a, b), cv2.bitwise_not(blue))
    union = cv2.bitwise_or(blue, zone)
    union = cv2.morphologyEx(union, cv2.MORPH_OPEN, np.ones((3, 3), np.uint8))
    union = cv2.morphologyEx(union, cv2.MORPH_CLOSE, np.ones((3, 15), np.uint8))
    n, _, stats, _ = cv2.connectedComponentsWithStats(union, connectivity=8)
    rw = bgr.shape[1]
    comps = [tuple(int(v) for v in stats[i]) for i in range(1, n) if stats[i][3] >= 4 and stats[i][2] >= 4]
    anchor = None
    for c in comps:                                   # the biggest long, flat piece = the bar (fill or zone)
        if c[2] >= 0.06 * rw and c[2] >= 3 * c[3] and (anchor is None or c[4] > anchor[4]):
            anchor = c
    if anchor is None:
        return None
    ay = anchor[1] + anchor[3] / 2.0
    x0, y0 = anchor[0], anchor[1]
    x1, y1 = anchor[0] + anchor[2], anchor[1] + anchor[3]
    for c in comps:                                   # pieces of the same bar: same height band, even with a gap between them
        cy = c[1] + c[3] / 2.0
        if abs(cy - ay) <= 0.5 * anchor[3] and 0.6 * anchor[3] <= c[3] <= 1.6 * anchor[3]:
            x0, y0 = min(x0, c[0]), min(y0, c[1])
            x1, y1 = max(x1, c[0] + c[2]), max(y1, c[1] + c[3])
    x, y, w, h = x0, y0, x1 - x0, y1 - y0

    def longest_run(mask, need):
        cols = (mask[y:y + h, x:x + w] > 0).sum(axis=0) >= need
        bestrun, start = (0, -1, -1), -1
        gap = 0
        for i in range(w + 1):
            on = i < w and cols[i]
            if on:
                if start < 0:
                    start = i
                gap = 0
                last = i
            elif start >= 0:
                gap += 1
                if gap > 3 or i == w:
                    run = (last - start + 1, start, last)
                    if run[0] > bestrun[0]:
                        bestrun = run
                    start = -1
        return bestrun

    need = max(2, int(0.5 * h))
    zr_ = longest_run(zone, need)
    br_ = longest_run(blue, need)
    out = {"x": int(x), "y": int(y), "w": int(w), "h": int(h), "have_zone": zr_[0] >= 4, "have_tip": br_[0] >= 2,
           "zl": 0.0, "zr": 0.0, "tip": 0.0}
    if out["have_zone"]:
        out["zl"] = float(x + zr_[1])
        out["zr"] = float(x + zr_[2] + 1)
    if out["have_tip"]:
        out["tip"] = float(x + br_[2] + 1)
    return out


# ---------------------------------------------------------------- teal reel bar (current Sol's RNG UI)
# The bar is a dark track, a teal zone that moves, and a teal fill that grows from the left end up to the marker
# (empty fill = marker at the left end). Tested on real screenshots of the game.
# classes: 0 other, 1 zone-teal (Z), 2 fill-teal (F), 3 both (O), 4 dark track, 5 white
def classify(a):
    r=a[:,:,0].astype(int); g=a[:,:,1].astype(int); b=a[:,:,2].astype(int)
    teal=(g>=110)&(g-r>=70)&(np.abs(g-b)<=34)
    cl=np.zeros(r.shape,np.int8)
    z=teal&(g<158)
    f=teal&(g>=158)&(g<190)
    o=teal&(g>=190)
    dk=(r<24)&(g<46)&(b<34)
    wh=(r>200)&(g>200)&(b>200)
    cl[dk]=4; cl[z]=1; cl[f]=2; cl[o]=3; cl[wh]=5
    return cl

def teal_scan(a, step, screenW, screenH, roi=False):
    """a: RGB array already downsampled by `step`. returns dict or None (same math as the Kotlin port)"""
    h,w=a.shape[:2]
    cl=classify(a)
    ok=(cl==1)|(cl==2)|(cl==3)|(cl==4)
    wh=(cl==5)
    minRun=int((0.55 if roi else 0.22)*w)
    gapMax=max(2,w//60)
    runLen=np.zeros(h,int); runS=np.zeros(h,int); runE=np.zeros(h,int)
    for y in range(h):
        best=0;bs=0;be=0;s=-1;last=-1;gap=0
        row_ok=ok[y]; row_w=wh[y]
        for x in range(w+1):
            good = x<w and (row_ok[x] or row_w[x])
            if good:
                if row_ok[x]:
                    if s<0: s=x
                    last=x; gap=0
                else:
                    if s>=0: gap+=0  # white passes through
            else:
                if s>=0:
                    gap+=1
                    if gap>gapMax or x==w:
                        L=last-s+1
                        if L>best: best,bs,be=L,s,last
                        s=-1;gap=0
        runLen[y]=best; runS[y]=bs; runE[y]=be
    # vertical groups of rows with a long run
    minH=max(3,int(0.02*screenH/step)); maxH=int(0.09*screenH/step)
    y=0; cand=None
    while y<h:
        if runLen[y]>=minRun:
            y0=y
            while y<h and (runLen[y]>=minRun or (y+1<h and runLen[y+1]>=minRun) ): y+=1
            y1=y-1
            gh=y1-y0+1
            if minH<=gh<=maxH:
                i=y0+int(np.argmax(runLen[y0:y1+1]))
                xl,xr=runS[i],runE[i]
                cnt=int(((cl[y0:y1+1,xl:xr+1]==1)|(cl[y0:y1+1,xl:xr+1]==3)).sum())
                if cnt>=0.004*w*gh*0+30 and (cand is None or cnt>cand[4]):
                    cand=(y0,y1,xl,xr,cnt)
        else:
            y+=1
    if cand is None: return None
    y0,y1,xl,xr,cnt=cand
    gh=y1-y0+1
    # rows away from the text in the middle of the bar: a strip near the top and one near the bottom
    ta=y0+max(1,int(round(gh*0.10))); tb=y0+max(2,int(round(gh*0.28)))
    ba=y1-max(2,int(round(gh*0.28))); bb=y1-max(1,int(round(gh*0.10)))
    sub=np.concatenate([cl[ta:tb+1,xl:xr+1], cl[ba:bb+1,xl:xr+1]],axis=0)
    rows=sub.shape[0]
    valid=(sub!=5).sum(axis=0)
    nz=((sub==1)|(sub==3)).sum(axis=0)
    nf=((sub==2)|(sub==3)).sum(axis=0)
    zc=(valid*10>=rows*3)&(nz*2>=valid)
    fc=(valid*10>=rows*3)&(nf*2>=valid)
    gz=max(2,w//150)
    best=(0,0,0);s=-1;last=-1;gap=0
    n=len(zc)
    for x in range(n+1):
        if x<n and zc[x]:
            if s<0:s=x
            last=x;gap=0
        elif s>=0:
            gap+=1
            if gap>gz or x==n:
                L=last-s+1
                if L>best[0]: best=(L,s,last)
                s=-1;gap=0
    if best[0]<max(3,int(0.012*w)): return None
    zl,zr=best[1],best[2]
    # fill run from the left end of the track
    tip=0
    x=0
    while x<n and not fc[x] and x<=3: x+=1
    if x<=3 and x<n and fc[x]:
        e=x;gap=0
        for k in range(x,n):
            if fc[k]: e=k;gap=0
            else:
                gap+=1
                if gap>gz: break
        tip=e+1
    else:
        tip=0
    red=(a[:,:,0]>200)&(a[:,:,1]<90)&(a[:,:,2]<90)
    return dict(zl=(xl+zl)*step, zr=(xl+zr+1)*step, tip=(xl+tip)*step, left=xl*step, right=(xr+1)*step,
                top=y0*step, bottom=(y1+1)*step, zone_px=int(((cl[y0:y1+1,xl:xr+1]==1)|(cl[y0:y1+1,xl:xr+1]==3)).sum())*step*step, red=int(red.sum())*step*step, fill_px=tip*step)



def find_bar_teal(bgr, screen_h):
    """Teal bar finder for the ROI picture (BGR). Same result layout as find_bar."""
    step = 2
    rgb = bgr[::step, ::step, ::-1]
    r = teal_scan(rgb, step, bgr.shape[1], screen_h, roi=True)
    if r is None:
        return None
    return {"x": int(r["left"]), "y": int(r["top"]), "w": int(r["right"] - r["left"]), "h": int(r["bottom"] - r["top"]),
            "have_zone": True, "have_tip": True, "zl": float(r["zl"]), "zr": float(r["zr"]), "tip": float(r["tip"])}


# ---------------------------------------------------------------- Windows glue (window, mouse, keys)
IS_WIN = os.name == "nt"
if IS_WIN:
    user32 = ctypes.windll.user32
    try:
        ctypes.windll.shcore.SetProcessDpiAwareness(2)
    except Exception:
        try:
            user32.SetProcessDPIAware()
        except Exception:
            pass

    class _RECT(ctypes.Structure):
        _fields_ = [("l", ctypes.c_long), ("t", ctypes.c_long), ("r", ctypes.c_long), ("b", ctypes.c_long)]

    class _PT(ctypes.Structure):
        _fields_ = [("x", ctypes.c_long), ("y", ctypes.c_long)]


def find_roblox():
    """(hwnd, left, top, width, height) of the Roblox client area, or None."""
    found = []
    enum_t = ctypes.WINFUNCTYPE(ctypes.c_bool, ctypes.c_void_p, ctypes.c_void_p)

    def cb(hwnd, _):
        if user32.IsWindowVisible(hwnd):
            buf = ctypes.create_unicode_buffer(256)
            user32.GetWindowTextW(hwnd, buf, 256)
            if buf.value == "Roblox":
                found.append(hwnd)
        return True

    user32.EnumWindows(enum_t(cb), 0)
    if not found:
        return None
    hwnd = found[0]
    r = _RECT()
    user32.GetClientRect(hwnd, ctypes.byref(r))
    p = _PT(0, 0)
    user32.ClientToScreen(hwnd, ctypes.byref(p))
    return hwnd, p.x, p.y, r.r - r.l, r.b - r.t


def cursor_pos():
    p = _PT()
    user32.GetCursorPos(ctypes.byref(p))
    return p.x, p.y


def mouse_move(x, y):
    user32.SetCursorPos(int(x), int(y))


def mouse_down():
    user32.mouse_event(0x0002, 0, 0, 0, 0)


def mouse_up():
    user32.mouse_event(0x0004, 0, 0, 0, 0)


def click(hold_ms=40):
    mouse_down()
    time.sleep(hold_ms / 1000.0)
    mouse_up()


def press_key(name):
    if not name:
        return
    names = {"space": 0x20, "enter": 0x0D, "tab": 0x09, "esc": 0x1B, "shift": 0x10}
    vk = names.get(name.lower())
    if vk is None:
        vk = user32.VkKeyScanW(ord(name[0])) & 0xFF
    user32.keybd_event(vk, 0, 0, 0)
    time.sleep(0.05)
    user32.keybd_event(vk, 0, 2, 0)


def key_down(vk):
    return bool(user32.GetAsyncKeyState(vk) & 0x8000)


# ---------------------------------------------------------------- the macro
def load_cfg():
    cfg = dict(DEFAULTS)
    if os.path.exists(CFG_PATH):
        with open(CFG_PATH, "r", encoding="utf-8") as f:
            cfg.update(json.load(f))
    else:
        save_cfg(cfg)
    return cfg


def save_cfg(cfg):
    with open(CFG_PATH, "w", encoding="utf-8") as f:
        json.dump(cfg, f, indent=2)


def log(msg):
    print(time.strftime("%H:%M:%S ") + msg, flush=True)


class Macro:
    def __init__(self, cfg, debug=False):
        import mss
        self.cfg = cfg
        self.debug = debug
        self.sct = mss.mss()
        self.tapper = Tapper()
        self.win = None
        self.catches = 0
        self.t0 = time.time()
        self.zone_mem = None            # (zone_center, zone_width, time)

    # window helpers
    def refresh_window(self):
        w = find_roblox()
        if w is None:
            self.win = None
            return False
        self.win = w
        return True

    def pt(self, name):
        _, l, t, w, h = self.win
        fx, fy = self.cfg[name]
        return int(l + fx * w), int(t + fy * h)

    def goto(self, name):
        x, y = self.pt(name)
        mouse_move(x, y)

    def click_at(self, name, hold=60):
        self.goto(name)
        time.sleep(0.06)
        click(hold)

    def grab_roi(self):
        _, l, t, w, h = self.win
        x0, y0, x1, y1 = self.cfg["bar_roi"]
        box = {"left": int(l + x0 * w), "top": int(t + y0 * h), "width": max(8, int((x1 - x0) * w)), "height": max(8, int((y1 - y0) * h))}
        img = np.asarray(self.sct.grab(box))[:, :, :3]       # BGRA -> BGR
        return np.ascontiguousarray(img)

    def look(self):
        """One picture of the bar area -> (time_ms, bar dict or None)."""
        img = self.grab_roi()
        t = time.perf_counter() * 1000.0 - 6.0
        bar = find_bar_teal(img, self.win[4]) if self.cfg.get("ui", "teal") == "teal" else None
        if bar is None:
            bar = find_bar(img)
        if self.debug:
            self.show(img, bar)
        return t, bar

    def show(self, img, bar):
        import cv2
        v = img.copy()
        if bar:
            cv2.rectangle(v, (bar["x"], bar["y"]), (bar["x"] + bar["w"], bar["y"] + bar["h"]), (255, 255, 255), 1)
            if bar["have_zone"]:
                cv2.rectangle(v, (int(bar["zl"]), bar["y"]), (int(bar["zr"]), bar["y"] + bar["h"]), (0, 255, 0), 2)
            if bar["have_tip"]:
                cv2.line(v, (int(bar["tip"]), bar["y"] - 6), (int(bar["tip"]), bar["y"] + bar["h"] + 6), (255, 0, 0), 2)
        cv2.imshow("fishmacro debug", v)
        cv2.waitKey(1)

    # one fishing round
    def cast(self):
        if self.cfg["cast_mode"] == "key":
            press_key(self.cfg["cast_key"])
        else:
            self.click_at("cast_point", 80)

    def wait_for_bar(self, timeout):
        end = time.time() + timeout
        seen = 0
        while time.time() < end:
            if self.stop_requested():
                return False
            _, bar = self.look()
            if bar and (bar["have_zone"] or bar["have_tip"]):
                seen += 1
                if seen >= 3:
                    return True
            else:
                seen = 0
            time.sleep(0.016)
        return False

    def stop_requested(self):
        return not RUN["on"] or RUN["quit"]

    def reel(self):
        c = self.cfg
        _, _, _, w, _ = self.win
        self.tapper.reset(c["gain_frac"] * w, c["drain_frac"] * w, c["delay_ms"], c["tap_hold_ms"], c["tap_gap_ms"])
        self.goto("reel_point")
        self.zone_mem = None
        absent_since = None
        start = time.time()
        taps = 0
        while time.time() - start < 90 and not self.stop_requested():
            while RUN["pause"] and not self.stop_requested():
                time.sleep(0.05)
            t, bar = self.look()
            now_ms = time.perf_counter() * 1000.0
            if bar and (bar["have_zone"] or bar["have_tip"]):
                absent_since = None
                if bar["have_zone"]:
                    zc, zw = (bar["zl"] + bar["zr"]) / 2.0, bar["zr"] - bar["zl"]
                    self.zone_mem = (zc, zw, time.time())
                elif self.zone_mem and time.time() - self.zone_mem[2] < 0.8:
                    zc, zw = self.zone_mem[0], self.zone_mem[1]      # the fill covers the zone: use where it was
                else:
                    zc = None
                if zc is not None:
                    self.tapper.see(t, bar["tip"], bar["have_tip"], zc, zw)
                    if self.tapper.want_tap(now_ms, c["tap_gap_ms"]):
                        self.tapper.commit(now_ms)
                        threading.Thread(target=click, args=(c["tap_hold_ms"],), daemon=True).start()
                        taps += 1
            else:
                if absent_since is None:
                    absent_since = time.time()
                elif time.time() - absent_since > 0.9:
                    break
            time.sleep(0.004)
        return taps

    def sell(self):
        for name in ("inv_point", "sellall_point", "confirm_point", "dismiss_point"):
            self.click_at(name, 60)
            time.sleep(0.7)

    def loop(self):
        log("Ready. F1 start/stop, F2 pause, F3 quit")
        while not RUN["quit"]:
            poll_keys()
            if not RUN["on"]:
                time.sleep(0.05)
                continue
            if not self.refresh_window():
                log("Roblox window not found, open Roblox")
                time.sleep(1.0)
                continue
            user32.SetForegroundWindow(self.win[0])
            while RUN["pause"] and RUN["on"] and not RUN["quit"]:
                poll_keys()
                time.sleep(0.05)
            self.cast()
            if not self.wait_for_bar(self.cfg["max_bar_wait"]):
                if RUN["on"] and not RUN["quit"]:
                    log("No bar after casting, casting again")
                continue
            log("Bar found, reeling")
            taps = self.reel()
            if self.stop_requested():
                continue
            time.sleep(self.cfg["post_reel_wait"])
            self.click_at("dismiss_point", 60)
            time.sleep(self.cfg["after_close_wait"])
            self.catches += 1
            mins = (time.time() - self.t0) / 60.0
            log("Round %d done (%d clicks), %.1f/min | engine: lift %d px, fall %d px/s, delay %d ms" % (
                self.catches, taps, self.catches / max(mins, 0.01), self.tapper.gain, self.tapper.drain, self.tapper.delay))
            n = self.cfg["sell_every"]
            if n and self.catches % n == 0:
                log("Selling")
                self.sell()


RUN = {"on": False, "pause": False, "quit": False}
_prev = {}


def poll_keys():
    for name, vk in (("f1", 0x70), ("f2", 0x71), ("f3", 0x72)):
        d = key_down(vk)
        if d and not _prev.get(name):
            if name == "f1":
                RUN["on"] = not RUN["on"]
                RUN["pause"] = False
                log("STARTED" if RUN["on"] else "STOPPED")
            elif name == "f2":
                RUN["pause"] = not RUN["pause"]
                log("PAUSED" if RUN["pause"] else "RESUMED")
            else:
                RUN["quit"] = True
        _prev[name] = d


def key_thread():
    while not RUN["quit"]:
        poll_keys()
        time.sleep(0.03)


# ---------------------------------------------------------------- calibration
def countdown(msg, s=4):
    for i in range(s, 0, -1):
        print("%s in %d..." % (msg, i), flush=True)
        time.sleep(1)


def pick(what):
    cfg = load_cfg()
    w = find_roblox()
    if w is None:
        print("Open Roblox first (the window must be named Roblox).")
        return
    _, l, t, ww, hh = w
    if what == "roi":
        countdown("Put the mouse on the TOP-LEFT corner of the area where the fishing bar appears")
        x0, y0 = cursor_pos()
        countdown("Now the BOTTOM-RIGHT corner")
        x1, y1 = cursor_pos()
        cfg["bar_roi"] = [round((x0 - l) / ww, 4), round((y0 - t) / hh, 4), round((x1 - l) / ww, 4), round((y1 - t) / hh, 4)]
        print("bar_roi =", cfg["bar_roi"])
    else:
        key = what + "_point"
        if key not in cfg:
            print("Unknown spot. Use: roi, cast, reel, dismiss, inv, sellall, confirm")
            return
        countdown("Put the mouse on the %s spot" % what)
        x, y = cursor_pos()
        cfg[key] = [round((x - l) / ww, 4), round((y - t) / hh, 4)]
        print(key, "=", cfg[key])
    save_cfg(cfg)
    print("Saved to", CFG_PATH)


# ---------------------------------------------------------------- self test (no Roblox needed)
def selftest():
    import cv2
    ok = True
    # 1) detector on a drawn bar
    img = np.zeros((300, 1000, 3), np.uint8)
    cv2.rectangle(img, (190, 118), (810, 152), (200, 200, 200), 2)            # grey frame
    cv2.rectangle(img, (500, 120), (620, 150), (80, 220, 90), -1)             # green zone
    cv2.rectangle(img, (200, 120), (560, 150), (230, 120, 40), -1)            # blue fill (BGR) up to x=560
    cv2.putText(img, "Reel!", (440, 80), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (255, 255, 255), 2)
    b = find_bar(img)
    print("detector:", b)
    if not (b and b["have_tip"] and abs(b["tip"] - 561) <= 3 and b["have_zone"] and abs(b["zr"] - 621) <= 3):
        print("DETECTOR TEST 1 FAILED")
        ok = False
    img2 = np.zeros((300, 1000, 3), np.uint8)
    cv2.rectangle(img2, (500, 120), (620, 150), (80, 220, 90), -1)
    cv2.rectangle(img2, (200, 120), (460, 150), (230, 120, 40), -1)
    b2 = find_bar(img2)
    print("detector (fill left of zone):", b2)
    if not (b2 and abs(b2["tip"] - 461) <= 3 and abs(b2["zl"] - 500) <= 3 and abs(b2["zr"] - 621) <= 3):
        print("DETECTOR TEST FAILED")
        ok = False
    else:
        print("detector test ok")
    # 1b) teal bar like the current game: dark track, teal zone, fill from the left up to the marker
    def teal_img(zl, zr, tip):
        im = np.zeros((300, 1000, 3), np.uint8)
        im[:] = (42, 73, 27)                                                # game green behind (BGR)
        cv2.rectangle(im, (90, 90), (910, 210), (30, 70, 40), -1)           # dark green panel
        cv2.rectangle(im, (100, 118), (900, 152), (150, 160, 150), 2)       # light outline
        cv2.rectangle(im, (102, 120), (898, 150), (16, 28, 10), -1)         # dark track (BGR of 10,28,16)
        cv2.rectangle(im, (zl, 120), (zr, 150), (138, 143, 40), -1)         # zone teal (BGR of 40,143,138)
        if tip > 102:
            cv2.rectangle(im, (102, 120), (tip, 150), (172, 166, 37), -1)   # fill (BGR of 37,166,172)
            ov0, ov1 = max(zl, 102), min(zr, tip)
            if ov1 > ov0:
                cv2.rectangle(im, (ov0, 120), (ov1, 150), (207, 208, 45), -1)  # where the fill covers the zone
        cv2.putText(im, "4.2", (470, 146), cv2.FONT_HERSHEY_SIMPLEX, 1.0, (255, 255, 255), 2)
        return im
    for zl, zr, tip in ((500, 640, 102), (500, 640, 560), (300, 420, 700)):
        b3 = find_bar_teal(teal_img(zl, zr, tip), 1080)
        okb = bool(b3) and abs(b3["zl"] - zl) <= 6 and abs(b3["zr"] - zr) <= 6 and abs(b3["tip"] - max(tip, 102)) <= 6
        print("teal bar zone %d-%d fill to %d ->" % (zl, zr, tip), (round(b3["zl"]), round(b3["zr"]), round(b3["tip"])) if b3 else None, "ok" if okb else "FAILED")
        ok = ok and okb
    # 2) reel engine against a simulated bar (60 fps pictures, 20 ms picture age, 35 ms click delay, window 1920 px wide)
    W = 1920.0
    gain_true, drain_true = 0.0248 * W * 1.0, 0.0919 * W * 1.0
    rng = np.random.RandomState(1)
    tp = Tapper()
    tp.reset(0.0248 * W, 0.0919 * W, 35.0, 35, 70)
    tip, t, inzone, frames = 600.0, 0.0, 0, 0
    pend = []
    hist = []
    clicks = 0
    zc0 = 700.0
    while t < 40000.0:
        t += 16.0
        zc = zc0 + 160.0 * math.sin(t / 1000.0 * 1.3) + 60.0 * math.sin(t / 1000.0 * 3.1)
        zw = 150.0
        tip -= drain_true * 0.016
        for p in list(pend):
            if p <= t:
                tip += gain_true
                pend.remove(p)
        tip = min(max(tip, 0.0), 1500.0)
        hist.append((t, tip, zc))
        age = 20.0
        seen = None
        for h in hist:
            if h[0] <= t - age:
                seen = h
        if seen:
            tp.see(seen[0], seen[1] + rng.normal(0, 1.5), True, seen[2], zw)
            if tp.want_tap(t, 70):
                tp.commit(t)
                pend.append(t + 35.0)
                clicks += 1
        hist = hist[-30:]
        if t > 3000.0:
            frames += 1
            if abs(tip - zc) <= zw / 2.0:
                inzone += 1
    pct = 100.0 * inzone / max(frames, 1)
    print("reel sim: marker inside the zone %.0f%% of the time, %d clicks in 40 s, learned lift %d px, fall %d px/s" % (pct, clicks, tp.gain, tp.drain))
    if pct < 70.0:
        print("REEL SIM FAILED")
        ok = False
    else:
        print("reel sim ok")
    print("SELFTEST " + ("PASSED" if ok else "FAILED"))
    return ok


def main():
    args = sys.argv[1:]
    if "--selftest" in args:
        sys.exit(0 if selftest() else 1)
    if not IS_WIN:
        print("This macro needs Windows (Roblox PC client).")
        sys.exit(1)
    if "--pick" in args:
        pick(args[args.index("--pick") + 1])
        return
    cfg = load_cfg()
    m = Macro(cfg, debug="--debug" in args)
    threading.Thread(target=key_thread, daemon=True).start()
    try:
        m.loop()
    except KeyboardInterrupt:
        pass
    log("Bye")


if __name__ == "__main__":
    main()
