#!/usr/bin/env python3
"""
Turns Daijishō's player database (github.com/TapiocaFox/Daijishou, MIT licence) into ECLIPSE's launch
table format, for emulators the ES-DE table doesn't already cover. Usage:
    python3 tools/import_daijisho_players.py <Daijishou/platforms> > app/src/main/assets/emulators/daijisho.tsv
"""
import glob, json, re, shlex, sys

# Daijishō platform id -> ECLIPSE system id
SYSTEMS = {
    "nes": "nes", "snes": "snes", "n64": "n64", "gc": "gc", "wii": "wii", "wiiu": "wiiu", "switch": "switch",
    "gb": "gb", "gbc": "gbc", "gba": "gba", "nds": "nds", "3ds": "3ds",
    "psx": "psx", "ps2": "ps2", "ps3": "ps3", "psp": "psp", "vita": "psvita",
    "xbox": "xbox", "xbox360": "xbox360",
    "genesis": "genesis", "master": "sms", "gamegear": "gg", "segacd": "segacd", "sega32x": "32x",
    "saturn": "saturn", "dreamcast": "dreamcast", "fbneo": "arcade", "mame": "arcade",
    "tg16": "pce", "atari2600": "atari2600", "lynx": "lynx", "ngp": "ngp", "ngpc": "ngp",
    "ws": "ws", "wsc": "ws", "dos": "dos", "ports": "ports",
}

def value(v):
    if "{tags." in v or "{file.mime}" in v or "{file.name}" in v:
        return None
    v = v.replace("{file.path}", "%ROM%").replace("{file.uri}", "%ROMSAF%")
    return f'"{v}"' if " " in v else v

def convert(args):
    try:
        t = shlex.split(args.replace("\n", " "))
    except ValueError:
        return None, None
    comp, out, i = None, [], 0
    while i < len(t):
        k = t[i]
        def nxt(n=1):
            return t[i + n] if i + n < len(t) else None
        if k == "-n": comp = nxt(); i += 2
        elif k == "-a": out.append(f"%ACTION%={nxt()}"); i += 2
        elif k == "-c": out.append(f"%CATEGORY%={nxt()}"); i += 2
        elif k == "-t": out.append(f"%TYPE%={nxt()}"); i += 2
        elif k == "-d":
            v = value(nxt() or "")
            if v is None: return None, None
            out.append(f"%DATA%={v}"); i += 2
        elif k in ("-e", "--es"):
            v = value(nxt(2) or "")
            if v is None: return None, None
            out.append(f"%EXTRA_{nxt()}%={v}"); i += 3
        elif k == "--ez": out.append(f"%EXTRABOOL_{nxt()}%={nxt(2)}"); i += 3
        elif k == "--ei": out.append(f"%EXTRAINT_{nxt()}%={nxt(2)}"); i += 3
        elif k == "--esa": out.append(f"%EXTRAARRAY_{nxt()}%={nxt(2)}"); i += 3
        elif k == "--activity-clear-task": out.append("%ACTIVITY_CLEAR_TASK%"); i += 1
        elif k == "--activity-clear-top": out.append("%ACTIVITY_CLEAR_TOP%"); i += 1
        elif k == "--activity-no-history": out.append("%ACTIVITY_NO_HISTORY%"); i += 1
        else: i += 1
    return comp, " ".join(out)

def main(folder, esde_table):
    taken = set()
    for line in open(esde_table, encoding="utf-8"):
        if line.startswith("#") or not line.strip(): continue
        p = line.rstrip("\n").split("\t")
        for c in p[2].split(","): taken.add((p[0], c.split("/")[0]))
    print("# Derived from Daijishō's player database (github.com/TapiocaFox/Daijishou), MIT licence. Columns: system, label, components, arguments")
    seen = set()
    for f in sorted(glob.glob(folder + "/*.json")):
        d = json.load(open(f, encoding="utf-8"))
        if "platform" not in d: continue
        sys_id = SYSTEMS.get(d["platform"]["uniqueId"])
        if not sys_id: continue
        for pl in d.get("playerList", []):
            name = pl["name"].split(" - ", 1)[-1].strip()
            if "retroarch" in name.lower(): continue   # RetroArch cores come from the ES-DE table
            comp, args = convert(pl["amStartArguments"])
            if not comp or args is None: continue
            pkg = comp.split("/")[0]
            if (sys_id, pkg) in taken or (sys_id, pkg, name) in seen: continue
            seen.add((sys_id, pkg, name))
            print(f"{sys_id}\t{name} (Standalone)\t{comp}\t{args}")

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "app/src/main/assets/emulators/commands.tsv")
