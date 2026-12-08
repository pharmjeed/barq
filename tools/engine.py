"""
Reference engine for BARQ steps (docs/ENGINE-SPEC.md §2) and the content validator.

    python -I tools/engine.py            # validates content/ ; exit code 1 on any error

The native engines (Swift, Kotlin) must agree with this file on every fixture's `solution`.
"""
import json
import os
import re
import sys
from collections import deque

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONTENT = os.path.join(ROOT, "content")

TYPES = {"balance", "place", "sequence", "path", "choose", "tap", "experiment"}
SHAPES = {"circle", "square", "triangle", "star", "heart", "diamond", "hexagon", "rect", "drop", "leaf"}
DIRS = {"up": (-1, 0), "down": (1, 0), "left": (0, -1), "right": (0, 1)}
ARABIC = re.compile(r"[؀-ۿ]")


class Invalid(Exception):
    pass


# ---------------------------------------------------------------------------------------------- matchers
def matches(matcher, token):
    if not matcher or matcher.get("any"):
        return True
    if "ids" in matcher:
        return token["id"] in matcher["ids"]
    if "tags" in matcher:
        return all(t in token.get("tags", []) for t in matcher["tags"])
    if "anyTags" in matcher:
        return any(t in token.get("tags", []) for t in matcher["anyTags"])
    if "value" in matcher:
        return token.get("value") == matcher["value"]
    raise Invalid(f"unknown matcher {matcher}")


# ---------------------------------------------------------------------------------------------- balance
def balance_init(s):
    return {"left": s["left"], "right": s["right"], "moves": 0}


def balance_apply(s, st, a):
    st = dict(st)
    op = a.get("op")
    if op not in s.get("allow", []):
        raise Invalid(f"op {op} not allowed")
    if op == "add":
        st[a["to"]] += 1
    elif op == "remove":
        if st[a["from"]] <= 0:
            raise Invalid("remove from empty pan")
        st[a["from"]] -= 1
    elif op == "move":
        if a["from"] == a["to"] or st[a["from"]] <= 0:
            raise Invalid("bad move")
        st[a["from"]] -= 1
        st[a["to"]] += 1
    else:
        raise Invalid(f"bad op {op}")
    if st["left"] > 12 or st["right"] > 12:
        raise Invalid("more than 12 in a pan")
    st["moves"] += 1
    return st


def balance_solved(s, st):
    g = s["goal"]
    if g.get("equal"):
        return st["left"] == st["right"]
    return st["left"] == g["left"] and st["right"] == g["right"]


# ---------------------------------------------------------------------------------------------- place
def place_tokens(s):
    toks = {t["id"]: t for t in s.get("tray", [])}
    for f in s.get("fixed", []):
        toks[f["token"]["id"]] = f["token"]
    return toks


def place_init(s):
    st = {sl["id"]: [] for sl in s["slots"]}
    for f in s.get("fixed", []):
        st[f["slot"]].append(f["token"]["id"])
    return st


def place_apply(s, st, a):
    st = {k: list(v) for k, v in st.items()}
    fixed = {f["token"]["id"] for f in s.get("fixed", [])}
    tid = a["token"]
    if tid in fixed:
        raise Invalid("fixed token moved")
    if tid not in {t["id"] for t in s.get("tray", [])}:
        raise Invalid(f"unknown token {tid}")
    for k in st:
        if tid in st[k]:
            st[k].remove(tid)
    target = a.get("slot")
    if target is not None:
        slot = next((x for x in s["slots"] if x["id"] == target), None)
        if slot is None:
            raise Invalid(f"unknown slot {target}")
        cap = slot.get("capacity", 1)
        if len(st[target]) >= cap:
            movable = [x for x in st[target] if x not in fixed]
            if not movable:
                raise Invalid("slot full of fixed tokens")
            st[target].remove(movable[-1])
        st[target].append(tid)
    return st


def place_mismatches(s, st):
    toks = place_tokens(s)
    bad = 0
    for sl in s["slots"]:
        for tid in st[sl["id"]]:
            if not matches(sl.get("accepts"), toks[tid]):
                bad += 1
    return bad


def place_solved(s, st):
    if place_mismatches(s, st):
        return False
    g = s.get("goal", {"type": "allSlots"})
    toks = place_tokens(s)
    t = g.get("type", "allSlots")
    if t == "allSlots":
        for sl in s["slots"]:
            if sl.get("required", True) is False:
                continue
            n = len(st[sl["id"]])
            if n < 1 or (sl.get("fillTo") is not None and n != sl["fillTo"]):
                return False
        return True
    if t == "allTokens":
        placed = {x for v in st.values() for x in v}
        return all(tk["id"] in placed for tk in s.get("tray", []) if not tk.get("distractor"))
    if t == "sum":
        return sum(toks[x].get("value", 0) for x in st[g["slot"]]) == g["equals"]
    if t == "count":
        return len(st[g["slot"]]) == g["equals"]
    raise Invalid(f"unknown place goal {t}")


# ---------------------------------------------------------------------------------------------- sequence
def seq_init(s):
    pos = [None] * s["length"]
    for f in s.get("fixed", []):
        pos[f["index"]] = f["token"]["id"]
    return pos


def seq_tokens(s):
    toks = {t["id"]: t for t in (s.get("tray", []) + s.get("palette", []))}
    for f in s.get("fixed", []):
        toks[f["token"]["id"]] = f["token"]
    return toks


def seq_apply(s, st, a):
    st = list(st)
    fixed = {f["index"] for f in s.get("fixed", [])}
    i = a["index"]
    if not 0 <= i < len(st) or i in fixed:
        raise Invalid(f"bad index {i}")
    if a.get("clear"):
        st[i] = None
        return st
    tid = a["token"]
    mode = s.get("mode", "tray")
    if mode == "tray":
        if tid not in {t["id"] for t in s.get("tray", [])}:
            raise Invalid(f"unknown tray token {tid}")
        for j, x in enumerate(st):
            if x == tid and j not in fixed:
                st[j] = None
    else:
        if tid not in {t["id"] for t in s.get("palette", [])}:
            raise Invalid(f"unknown palette token {tid}")
    st[i] = tid
    return st


def seq_solved(s, st):
    if any(x is None for x in st):
        return False
    g = s["goal"]
    if "orders" in g:
        return any(list(o) == st for o in g["orders"])
    toks = seq_tokens(s)
    vals = [toks[x].get("value") for x in st]
    if "ascending" in g:
        return all(vals[i] < vals[i + 1] for i in range(len(vals) - 1))
    if "descending" in g:
        return all(vals[i] > vals[i + 1] for i in range(len(vals) - 1))
    raise Invalid("bad sequence goal")


# ---------------------------------------------------------------------------------------------- path
def path_init(s):
    return list(s.get("program", []))


def path_apply(s, st, a):
    st = list(st)
    pal = s.get("palette", list(DIRS))
    if "append" in a:
        if a["append"] not in pal:
            raise Invalid("command not in palette")
        st.append(a["append"])
    elif "removeAt" in a:
        st.pop(a["removeAt"])
    elif "insertAt" in a:
        st.insert(a["insertAt"], a["cmd"])
    elif "replaceAt" in a:
        st[a["replaceAt"]] = a["cmd"]
    else:
        raise Invalid(f"bad path action {a}")
    if len(st) > s.get("maxCommands", 12):
        raise Invalid("program too long")
    return st


def path_walk(s, program):
    r, c = s["start"]["r"], s["start"]["c"]
    walls = {(w["r"], w["c"]) for w in s.get("walls", [])}
    seen = {(r, c)}
    for cmd in program:
        dr, dc = DIRS[cmd]
        nr, nc = r + dr, c + dc
        if not (0 <= nr < s["rows"] and 0 <= nc < s["cols"]) or (nr, nc) in walls:
            return (r, c), seen, True
        r, c = nr, nc
        seen.add((r, c))
    return (r, c), seen, False


def path_solved(s, st):
    end, seen, bump = path_walk(s, st)
    if bump or end != (s["target"]["r"], s["target"]["c"]):
        return False
    return all((p["r"], p["c"]) in seen for p in s.get("checkpoints", []))


def path_shortest(s):
    """BFS over (cell, visited checkpoints) — proves the level is solvable within maxCommands."""
    walls = {(w["r"], w["c"]) for w in s.get("walls", [])}
    cps = [(p["r"], p["c"]) for p in s.get("checkpoints", [])]
    pal = s.get("palette", list(DIRS))
    start = (s["start"]["r"], s["start"]["c"])
    mask0 = sum(1 << i for i, p in enumerate(cps) if p == start)
    q = deque([(start, mask0, [])])
    seen = {(start, mask0)}
    while q:
        (r, c), m, prog = q.popleft()
        if (r, c) == (s["target"]["r"], s["target"]["c"]) and m == (1 << len(cps)) - 1:
            return prog
        if len(prog) >= s.get("maxCommands", 12):
            continue
        for cmd in pal:
            dr, dc = DIRS[cmd]
            nr, nc = r + dr, c + dc
            if not (0 <= nr < s["rows"] and 0 <= nc < s["cols"]) or (nr, nc) in walls:
                continue
            nm = m | sum(1 << i for i, p in enumerate(cps) if p == (nr, nc))
            if ((nr, nc), nm) not in seen:
                seen.add(((nr, nc), nm))
                q.append(((nr, nc), nm, prog + [cmd]))
    return None


# ---------------------------------------------------------------------------------------------- choose
def choose_init(s):
    return {"selected": [], "last": None, "submitted": False}


def choose_apply(s, st, a):
    st = {"selected": list(st["selected"]), "last": st["last"], "submitted": st["submitted"]}
    ids = {o["id"] for o in s["options"]}
    if "pick" in a:
        if a["pick"] not in ids:
            raise Invalid("unknown option")
        st["last"] = a["pick"]
        st["selected"] = [a["pick"]]
        st["submitted"] = True
    elif "toggle" in a:
        if a["toggle"] not in ids:
            raise Invalid("unknown option")
        if a["toggle"] in st["selected"]:
            st["selected"].remove(a["toggle"])
        else:
            st["selected"].append(a["toggle"])
        st["submitted"] = False
    elif a.get("submit"):
        st["submitted"] = True
    else:
        raise Invalid(f"bad choose action {a}")
    return st


def choose_solved(s, st):
    if not st["submitted"]:
        return False
    if s.get("graded", True) is False:
        return bool(st["selected"])
    if s.get("multi"):
        return set(st["selected"]) == set(s["answer"])
    return st["last"] in s["answer"]


# ---------------------------------------------------------------------------------------------- tap
def tap_init(s):
    return {it["id"]: it.get("start", 0) for it in s["items"]}


def tap_apply(s, st, a):
    st = dict(st)
    it = next((x for x in s["items"] if x["id"] == a["tap"]), None)
    if it is None:
        raise Invalid("unknown item")
    if not it.get("locked"):
        st[it["id"]] = (st[it["id"]] + 1) % len(it["states"])
    return st


def tap_solved(s, st):
    g = s["goal"]
    if "states" in g:
        return all(st[k] == v for k, v in g["states"].items())
    cs = g["countState"]
    return sum(1 for v in st.values() if v == cs["state"]) == cs["equals"]


# ---------------------------------------------------------------------------------------------- experiment
def exp_init(s):
    return {"tried": [], "last": None}


def exp_apply(s, st, a):
    sid = a["run"]
    setting = next((x for x in s["settings"] if x["id"] == sid), None)
    if setting is None:
        raise Invalid("unknown setting")
    return {"tried": st["tried"] + [sid], "last": setting["outcome"], "lastId": sid}


def exp_solved(s, st):
    g = s["goal"]
    if g.get("tryAll"):
        return {x["id"] for x in s["settings"]} <= set(st["tried"])
    if "setting" in g:
        return st.get("lastId") == g["setting"]
    if g.get("zone"):
        z = s["scale"]["zone"]
        return st["last"] is not None and z["from"] <= st["last"] <= z["to"]
    raise Invalid("bad experiment goal")


ENGINE = {
    "balance": (balance_init, balance_apply, balance_solved),
    "place": (place_init, place_apply, place_solved),
    "sequence": (seq_init, seq_apply, seq_solved),
    "path": (path_init, path_apply, path_solved),
    "choose": (choose_init, choose_apply, choose_solved),
    "tap": (tap_init, tap_apply, tap_solved),
    "experiment": (exp_init, exp_apply, exp_solved),
}


def replay(step):
    init, apply, solved = ENGINE[step["type"]]
    st = init(step)
    first_solved = solved(step, st)
    for a in step.get("solution", []):
        st = apply(step, st, a)
    return first_solved, solved(step, st), st


# ---------------------------------------------------------------------------------------------- validator
def check_token(t, where, errs, need_id=True):
    if not isinstance(t, dict):
        errs.append(f"{where}: token is not an object")
        return
    if need_id and not t.get("id"):
        errs.append(f"{where}: token without id")
    if "shape" in t and t["shape"] not in SHAPES:
        errs.append(f"{where}: unknown shape {t['shape']}")
    if not (t.get("emoji") or t.get("shape") or t.get("color") or t.get("label")):
        errs.append(f"{where}: token {t.get('id')} has nothing to draw")
    if t.get("label") and len(t["label"]) > 3:
        errs.append(f"{where}: label longer than 3 characters: {t['label']}")


def check_step(step, where, errs):
    t = step.get("type")
    if t not in TYPES:
        errs.append(f"{where}: unknown type {t}")
        return
    if not ARABIC.search(step.get("say", "")):
        errs.append(f"{where}: missing Arabic instruction 'say'")
    hints = step.get("hints", [])
    if len(hints) != 2 or not all(ARABIC.search(h) for h in hints):
        errs.append(f"{where}: needs exactly 2 Arabic hints")
    graded = step.get("graded", True)
    # tokens
    for key in ("tray", "palette"):
        if t == "path":
            break  # a path palette is a list of command names
        for tk in step.get(key, []):
            check_token(tk, where, errs)
    if t == "path" and not set(step.get("palette", [])) <= set(DIRS):
        errs.append(f"{where}: path palette must use up/down/left/right")
    for o in step.get("options", []):
        if not o.get("id"):
            errs.append(f"{where}: option without id")
        if "token" in o:
            check_token(o["token"], where, errs, need_id=False)
    ids = [tk["id"] for tk in step.get("tray", []) + (step.get("palette", []) if t != "path" else [])
           if isinstance(tk, dict) and "id" in tk]
    if len(ids) != len(set(ids)):
        errs.append(f"{where}: duplicate token ids")
    if t == "place":
        sids = [sl["id"] for sl in step.get("slots", [])]
        if not sids or len(sids) != len(set(sids)):
            errs.append(f"{where}: place needs unique slots")
        if step.get("layout", "grid") == "grid":
            b = step.get("board", {})
            for sl in step.get("slots", []):
                if not (0 <= sl.get("r", -1) < b.get("rows", 0) and 0 <= sl.get("c", -1) < b.get("cols", 0)):
                    errs.append(f"{where}: slot {sl['id']} outside the board")
    if t == "choose":
        oids = {o["id"] for o in step.get("options", [])}
        if graded and (not step.get("answer") or not set(step["answer"]) <= oids):
            errs.append(f"{where}: answer not among options")
        if len(oids) < 2:
            errs.append(f"{where}: choose needs ≥ 2 options")
    if t == "path":
        sp = path_shortest(step)
        if sp is None:
            errs.append(f"{where}: path has no solution within maxCommands")
    if t == "experiment" and step.get("goal", {}).get("zone"):
        z = step["scale"]["zone"]
        if not any(z["from"] <= x["outcome"] <= z["to"] for x in step["settings"]):
            errs.append(f"{where}: no setting reaches the zone")
    if t == "balance":
        if not set(step.get("allow", [])) <= {"add", "remove", "move"} or not step.get("allow"):
            errs.append(f"{where}: bad allow list")
    # replay
    if not step.get("solution"):
        errs.append(f"{where}: missing solution")
        return
    try:
        first, last, _ = replay(step)
    except (Invalid, KeyError, IndexError, TypeError) as e:
        errs.append(f"{where}: solution failed: {e!r}")
        return
    if graded and first:
        errs.append(f"{where}: already solved at the start")
    if not last:
        errs.append(f"{where}: solution does not solve the step")


def validate(content_dir=CONTENT, only=None):
    errs = []
    with open(os.path.join(content_dir, "index.json"), encoding="utf-8") as f:
        index = json.load(f)
    if only:
        index["journeys"] = [j for j in index["journeys"] if j in only]
    chars = {c["id"] for c in index["characters"]}
    for c in index["characters"]:
        if not os.path.exists(os.path.join(content_dir, c["image"])):
            errs.append(f"index: missing image {c['image']}")
    level_ids = set()
    n_games = n_levels = 0
    for jid in index["journeys"]:
        path = os.path.join(content_dir, "journeys", f"{jid}.json")
        if not os.path.exists(path):
            errs.append(f"{jid}: file missing")
            continue
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
        j = data["journey"]
        if j["id"] != jid:
            errs.append(f"{jid}: id mismatch")
        for g in j.get("guides", []):
            if g not in chars:
                errs.append(f"{jid}: unknown guide {g}")
        if not re.fullmatch(r"#[0-9A-Fa-f]{6}", j.get("color", "")):
            errs.append(f"{jid}: bad colour")
        games = data["games"]
        if len(games) != 5:
            errs.append(f"{jid}: needs 5 games, has {len(games)}")
        for gi, g in enumerate(games, 1):
            n_games += 1
            if g["id"] != f"{jid}G{gi:02d}" or g["journeyId"] != jid:
                errs.append(f"{g['id']}: id/journey mismatch")
            if len(g.get("levels", [])) != 5:
                errs.append(f"{g['id']}: needs 5 levels")
            for li, lv in enumerate(g.get("levels", []), 1):
                n_levels += 1
                lid = f"{g['id']}L{li:02d}"
                if lv.get("id") != lid or lv.get("number") != li:
                    errs.append(f"{lid}: id/number mismatch ({lv.get('id')})")
                if lid in level_ids:
                    errs.append(f"{lid}: duplicate")
                level_ids.add(lid)
                if not ARABIC.search(lv.get("title", "")) or not ARABIC.search(lv.get("success", "")):
                    errs.append(f"{lid}: missing Arabic title/success")
                if lv.get("fixtureStatus") != "draft":
                    errs.append(f"{lid}: fixtureStatus must be 'draft'")
                steps = lv.get("steps", [])
                if not 1 <= len(steps) <= 3:
                    errs.append(f"{lid}: needs 1..3 steps")
                if not any(s.get("graded", True) for s in steps):
                    errs.append(f"{lid}: needs at least one graded step")
                for si, st in enumerate(steps):
                    check_step(st, f"{lid}/step{si + 1}", errs)
    return errs, n_games, n_levels


if __name__ == "__main__":
    # optional arguments: journey ids to check only those files, e.g.  python -I tools/engine.py J01 J02
    errors, games, levels = validate(only=set(sys.argv[1:]) or None)
    examples = json.load(open(os.path.join(ROOT, "tools", "step_examples.json"), encoding="utf-8"))
    for i, ex in enumerate(examples):
        check_step(ex, f"tools/step_examples.json[{i}]", errors)
    for e in errors:
        print("ERROR", e)
    print(f"games {games}, levels {levels}, errors {len(errors)}")
    sys.exit(1 if errors else 0)
