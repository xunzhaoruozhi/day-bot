# -*- coding: utf-8 -*-
"""
下厨房菜谱采集工作流 (xiachufang recipe collector)

能力:
  1. 官方分类树浏览 (9 大组 / 251 子分类)
  2. 关键词搜索 + 搜更多
  3. 菜谱详情: 作者 / 食材 / 步骤 / 配图
  4. 配图下载 (成品图 + 步骤图)
  5. 导出结构化 JSON (可直接给 AI 入库)

用法:
  python xcf_recipe_tool.py                 # 交互式菜单
  python xcf_recipe_tool.py --search 红烧肉 --limit 3 --images
  python xcf_recipe_tool.py --recipe 107829141 --images
  python xcf_recipe_tool.py --categories    # 打印分类树

依赖: requests
"""

import argparse
import json
import os
import random
import re
import sys
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timezone, timedelta
from pathlib import Path

import requests

BASE = "https://www.xiachufang.com"
API = BASE + "/juno/api/v2"
IMG_HOST = "https://i2.chuimg.com"
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Safari/537.36"
TZ = timezone(timedelta(hours=8))

ROOT = Path(__file__).resolve().parent
DATA_DIR = ROOT / "data"
RECIPE_DIR = DATA_DIR / "recipes"
IMG_DIR = ROOT / "images"
CAT_CACHE = DATA_DIR / "categories.json"
INDEX_FILE = DATA_DIR / "index.json"

for d in (DATA_DIR, RECIPE_DIR, IMG_DIR):
    d.mkdir(parents=True, exist_ok=True)


# --------------------------------------------------------------------------
# 网络层
# --------------------------------------------------------------------------
class Api:
    def __init__(self, min_interval=0.6, retries=3):
        self.s = requests.Session()
        self.s.headers.update({
            "User-Agent": UA,
            "Accept": "application/json, text/plain, */*",
            "Referer": BASE + "/",
        })
        self.min_interval = min_interval
        self.retries = retries
        self._last = 0.0

    def _throttle(self):
        gap = time.time() - self._last
        if gap < self.min_interval:
            time.sleep(self.min_interval - gap + random.uniform(0, 0.25))
        self._last = time.time()

    def request(self, method, url, **kw):
        kw.setdefault("timeout", 20)
        last_err = None
        for attempt in range(self.retries):
            self._throttle()
            try:
                r = self.s.request(method, url, **kw)
                if r.status_code == 200:
                    return r
                last_err = RuntimeError(f"HTTP {r.status_code} {url}")
                if r.status_code in (429, 503):
                    time.sleep(2 * (attempt + 1))
                    continue
                if r.status_code == 404:
                    raise last_err
            except requests.RequestException as e:
                last_err = e
            time.sleep(1.2 * (attempt + 1))
        raise last_err

    def json(self, method, url, **kw):
        r = self.request(method, url, **kw)
        try:
            return r.json()
        except ValueError:
            raise RuntimeError(f"返回不是 JSON: {url} -> {r.text[:120]}")


API_CLIENT = Api()


# --------------------------------------------------------------------------
# 接口封装
# --------------------------------------------------------------------------
def fetch_categories(force=False):
    """官方分类树: 9 组, 250+ 子分类"""
    if CAT_CACHE.exists() and not force:
        try:
            cached = json.loads(CAT_CACHE.read_text(encoding="utf-8"))
            if cached.get("groups"):
                return cached
        except Exception:
            pass
    j = API_CLIENT.json("GET", f"{API}/categories/tree.json")
    groups = []
    for g in j.get("content") or []:
        groups.append({
            "id": g.get("id"),
            "name": g.get("name"),
            "categories": [{"id": c.get("id"), "name": c.get("name")}
                           for c in (g.get("categories") or [])],
        })
    payload = {"fetched_at": now_iso(), "groups": groups}
    CAT_CACHE.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    return payload


def _iter_search_items(payload):
    """从 universal_search_v2 结果里安全抽出菜谱卡片 (过滤广告/空对象/合集)"""
    body = payload.get("content") or {}
    for it in body.get("content") or []:
        if not isinstance(it, dict):
            continue
        holder = it.get("content") or {}
        if holder.get("is_ad"):
            continue
        obj = holder.get("object") or {}
        if not obj.get("id") or not obj.get("name"):
            continue
        # 只要真正的菜谱: 带 ingredient 或有 photo
        if not (obj.get("ingredient") or obj.get("photo") or obj.get("photo280")):
            continue
        yield {
            "id": str(obj.get("id")),
            "name": obj.get("name"),
            "desc": obj.get("desc") or "",
            "author": (obj.get("author") or {}).get("name") or "",
            "cover": obj.get("photo280") or obj.get("photo") or "",
            "n_ingredient": len(obj.get("ingredient") or []),
        }


def search_recipes(keyword, size=24):
    j = API_CLIENT.json(
        "POST", f"{API}/search/universal_search_v2.json",
        data={"q": keyword, "search_type": 1091, "size": size},
    )
    seen, out = set(), []
    for card in _iter_search_items(j):
        if card["id"] in seen:
            continue
        seen.add(card["id"])
        out.append(card)
    return out


def fetch_recipe(recipe_id):
    """菜谱详情 -> 标准 schema"""
    j = API_CLIENT.json("GET", f"{API}/recipes/show_v2.json",
                        params={"id": recipe_id, "mode": "full"})
    if j.get("status") != "ok":
        raise RuntimeError(f"菜谱不存在或接口异常: {recipe_id}")
    r = (j.get("content") or {}).get("recipe") or {}
    if not r:
        raise RuntimeError(f"没有 recipe 字段: {recipe_id}")

    author = r.get("author") or {}
    ingredients = []
    for ing in r.get("ingredient") or []:
        name = (ing.get("name") or "").strip()
        if not name:
            continue
        ingredients.append({
            "name": name,
            "amount": (ing.get("amount") or "").strip(),
            "cat": ing.get("cat") or "",
        })

    steps = []
    for i, st in enumerate(r.get("instruction") or []):
        text = (st.get("text") or "").strip()
        img = st.get("url") or ""
        ident = st.get("ident") or ""
        if not text and not ident:
            continue
        steps.append({
            "index": len(steps) + 1,
            "text": text,
            "image": img,
            "photo800": st.get("photo800") or "",
            "image_ident": ident,
            "image_w": (st.get("image") or {}).get("original_width") or 1920,
        })

    cover = r.get("photo640") or r.get("photo") or ""
    cover_ident = r.get("ident") or ""
    cover_w = (r.get("image") or {}).get("original_width") or 1920

    return {
        "id": str(r.get("id") or recipe_id),
        "name": r.get("name") or "",
        "desc": (r.get("desc") or r.get("summary") or "").strip(),
        "url": r.get("url") or f"{BASE}/recipe/{recipe_id}/",
        "author": {
            "id": str(author.get("id") or ""),
            "name": author.get("name") or "",
            "ip_location": author.get("ip_location") or "",
            "url": author.get("url") or "",
        },
        "cover_image": cover,
        "cover_ident": cover_ident,
        "cover_w": cover_w,
        "ingredients": ingredients,
        "steps": steps,
        "create_time": r.get("create_time") or "",
        "update_time": r.get("update_time") or "",
        "fetched_at": now_iso(),
        "source": "xiachufang",
    }


# --------------------------------------------------------------------------
# 存储 / 图片
# --------------------------------------------------------------------------
def now_iso():
    return datetime.now(TZ).isoformat(timespec="seconds")


def safe_name(s, limit=40):
    s = re.sub(r'[\\/:*?"<>|\r\n\t]+', "_", s or "").strip("_ ")
    return (s[:limit] or "untitled")


# 图片分辨率档位: 600 / 800 / orig(原图宽度)
IMG_SIZE = "600"
IMG_WORKERS = 4


def build_img_url(ident, width):
    """按 ident + 宽度拼图片地址 (chuimg 支持任意宽度)"""
    if not ident:
        return ""
    return f"{IMG_HOST}/{ident}?imageView2/2/w/{width}/interlace/1/q/75"


def pick_image_url(step, size=None):
    """根据分辨率档位选步骤图地址"""
    size = size or IMG_SIZE
    if size == "800":
        return step.get("photo800") or step.get("image") or ""
    if size == "orig":
        w = step.get("image_w") or 1920
        return build_img_url(step.get("image_ident"), w)
    return step.get("image") or ""


def download(url, dest: Path):
    if not url:
        return None
    if dest.exists() and dest.stat().st_size > 0:
        return dest
    try:
        r = API_CLIENT.request("GET", url)
        dest.write_bytes(r.content)
        return dest
    except Exception as e:
        print(f"    ! 图片下载失败 {url[:60]}... {e}")
        return None


def download_recipe_images(recipe, size=None, workers=None):
    """下载成品图 + 全部步骤图。

    支持多图菜谱(实测单道菜最多 38 步 -> 39 张图):
      - 按 ident 去重, 同一张图只下一次
      - 线程池并发下载, 不受 API 限速影响
      - 文件名 3 位补零, 排序稳定
    """
    size = size or IMG_SIZE
    workers = workers or IMG_WORKERS
    d = IMG_DIR / recipe["id"]
    d.mkdir(parents=True, exist_ok=True)

    tasks = {}  # dest_name -> (url, kind)
    if recipe.get("cover_ident"):
        w = recipe.get("cover_w") or 640
        url = build_img_url(recipe["cover_ident"], w if size == "orig" else (800 if size == "800" else 640))
        tasks["cover.jpg"] = (url, "cover")
    elif recipe.get("cover_image"):
        tasks["cover.jpg"] = (recipe["cover_image"], "cover")

    seen_ident = set()
    if recipe.get("cover_ident"):
        seen_ident.add(recipe["cover_ident"])

    for st in recipe.get("steps") or []:
        ident = st.get("image_ident") or ""
        url = pick_image_url(st, size)
        if not url:
            continue
        if ident and ident in seen_ident:
            st["image_file"] = None
            st["image_dup_of"] = ident
            continue
        if ident:
            seen_ident.add(ident)
        tasks[f"step_{st['index']:03d}.jpg"] = (url, "step", st)

    saved = []
    fut_map = {}
    with ThreadPoolExecutor(max_workers=workers) as pool:
        for name, entry in tasks.items():
            url = entry[0]
            fut = pool.submit(download, url, d / name)
            fut_map[fut] = (name, entry)
        for fut in as_completed(fut_map):
            name, entry = fut_map[fut]
            try:
                p = fut.result()
            except Exception:
                p = None
            if not p:
                continue
            rel = str(p.relative_to(ROOT))
            if name == "cover.jpg":
                recipe["cover_file"] = rel
            elif len(entry) > 2 and entry[2] is not None:
                entry[2]["image_file"] = rel
            saved.append(rel)

    recipe["n_images"] = len(saved)
    recipe["img_size"] = size
    return saved


def save_recipe(recipe):
    p = RECIPE_DIR / f"{recipe['id']}.json"
    p.write_text(json.dumps(recipe, ensure_ascii=False, indent=2), encoding="utf-8")
    idx = {}
    if INDEX_FILE.exists():
        try:
            idx = json.loads(INDEX_FILE.read_text(encoding="utf-8"))
        except Exception:
            idx = {}
    idx[recipe["id"]] = {
        "name": recipe["name"],
        "author": recipe["author"]["name"],
        "n_ingredient": len(recipe["ingredients"]),
        "n_step": len(recipe["steps"]),
        "file": str(p.relative_to(ROOT)),
        "fetched_at": recipe["fetched_at"],
    }
    INDEX_FILE.write_text(json.dumps(idx, ensure_ascii=False, indent=2), encoding="utf-8")
    # 同步生成本地预览页 (失败不影响采集)
    try:
        from render_preview import render_one, render_all
        render_one(recipe)
        render_all()
    except Exception as e:
        print(f"    (预览生成跳过: {e})")
    return p


# --------------------------------------------------------------------------
# 交互 UI
# --------------------------------------------------------------------------
def clear():
    os.system("cls" if os.name == "nt" else "clear")


def hr(ch="-"):
    print(ch * 66)


def paged_select(title, items, render, page_size=10, allow_back=True):
    """上下翻页选择器; 返回选中项或 None(退出/返回)"""
    page = 0
    while True:
        clear()
        hr("=")
        print(title)
        hr("=")
        total = len(items)
        if total == 0:
            print("  (空)")
            print("\n  b=返回")
            if input("  > ").strip().lower() in ("b", "q", ""):
                return None
            continue
        pages = (total + page_size - 1) // page_size
        page = max(0, min(page, pages - 1))
        start = page * page_size
        for offset, it in enumerate(items[start:start + page_size], start=1):
            print(render(start + offset, it))
        hr()
        print(f"  第 {page + 1}/{pages} 页  共 {total} 条")
        nav = "n=下一页  p=上一页  " + ("b=返回  " if allow_back else "") + "数字=选择  q=退出"
        print("  " + nav)
        cmd = input("  > ").strip().lower()
        if cmd in ("q", "quit", "exit"):
            return "__QUIT__"
        if cmd == "n" and page < pages - 1:
            page += 1
            continue
        if cmd == "p" and page > 0:
            page -= 1
            continue
        if cmd in ("b", "back") and allow_back:
            return None
        if cmd.isdigit():
            n = int(cmd)
            if 1 <= n <= total:
                return items[n - 1]
        print("  无效输入")
        time.sleep(0.6)


def render_category_group(i, g):
    return f"  [{i:02d}] {g['name']}  ({len(g['categories'])} 个分类)"


def render_category(i, c):
    return f"  [{i:02d}] {c['name']}"


def render_card(i, r):
    desc = (r.get("desc") or "").replace("\n", " ")[:34]
    return (f"  [{i:02d}] {r['name'][:34]}\n"
            f"       作者 {r.get('author') or '-'} | 食材 {r.get('n_ingredient', 0)} 项 | {desc}")


def show_recipe(recipe):
    clear()
    hr("=")
    print(f"  {recipe['name']}")
    hr("=")
    print(f"  ID      : {recipe['id']}")
    print(f"  作者    : {recipe['author']['name']}  ({recipe['author']['ip_location']})")
    print(f"  创建    : {recipe['create_time']}")
    print(f"  链接    : {recipe['url']}")
    if recipe["desc"]:
        print(f"  简介    : {recipe['desc'][:120]}")
    hr()
    print(f"  食材 ({len(recipe['ingredients'])}):")
    for ing in recipe["ingredients"]:
        print(f"    - {ing['name']:<12} {ing['amount']}")
    hr()
    print(f"  步骤 ({len(recipe['steps'])}):")
    for st in recipe["steps"]:
        mark = " [图]" if st.get("image_file") or st.get("image") else ""
        print(f"    {st['index']}. {st['text']}{mark}")
    hr()
    if recipe.get("cover_file"):
        print(f"  成品图  : {recipe['cover_file']}")


def handle_recipe(recipe_id, want_images=True, save=True, img_size=None):
    print(f"  抓取菜谱 {recipe_id} ...")
    try:
        recipe = fetch_recipe(recipe_id)
    except Exception as e:
        print(f"  ! 失败: {e}")
        return None
    n_step = len(recipe["steps"])
    print(f"  步骤 {n_step} 步")
    if want_images:
        saved = download_recipe_images(recipe, size=img_size)
        total_mb = 0.0
        for rel in saved:
            f = ROOT / rel
            if f.exists():
                total_mb += f.stat().st_size / 1048576
        print(f"  图片下载 {len(saved)} 张 / 共 {total_mb:.1f} MB (尺寸 {recipe.get('img_size')})")
    if save:
        p = save_recipe(recipe)
        print(f"  已保存 {p.relative_to(ROOT)}")
    return recipe


# --------------------------------------------------------------------------
# 工作流
# --------------------------------------------------------------------------
def flow_categories(state):
    tree = fetch_categories()
    groups = tree["groups"]
    g = paged_select("分类总览 (下厨房官方分类树)", groups, render_category_group)
    if not g or g == "__QUIT__":
        return g
    c = paged_select(f"分类 / {g['name']}", g["categories"], render_category)
    if not c or c == "__QUIT__":
        return c
    return flow_keyword(state, keyword=c["name"], title=f"分类: {c['name']}")


def flow_keyword(state, keyword=None, title=None):
    if keyword is None:
        clear()
        hr("=")
        keyword = input("  输入关键词 (回车返回): ").strip()
        if not keyword:
            return None
    size = state.get("size", 24)
    print(f"  搜索 {keyword} ...")
    try:
        cards = search_recipes(keyword, size=size)
    except Exception as e:
        print(f"  ! 搜索失败: {e}")
        time.sleep(1.5)
        return None
    if not cards:
        print("  没有结果, 回车继续")
        input()
        return None

    while True:
        card = paged_select(title or f"搜索结果: {keyword}", cards, render_card)
        if card == "__QUIT__":
            return card
        if card is None:
            return None
        # 详情动作
        clear()
        r = handle_recipe(card["id"], want_images=state.get("images", True),
                          img_size=state.get("img_size"))
        if r:
            show_recipe(r)
        print("\n  回车=返回列表   a=仅看详情不存图   q=退出")
        cmd = input("  > ").strip().lower()
        if cmd == "q":
            return "__QUIT__"
        if cmd == "a":
            r = handle_recipe(card["id"], want_images=False, img_size=state.get("img_size"))
            if r:
                show_recipe(r)
                input("\n  回车返回 ")


def flow_by_id(state):
    clear()
    hr("=")
    rid = input("  输入菜谱 ID 或链接 (回车返回): ").strip()
    if not rid:
        return None
    m = re.search(r"(\d{5,})", rid)
    if not m:
        print("  格式不对")
        time.sleep(1)
        return None
    r = handle_recipe(m.group(1), want_images=state.get("images", True))
    if r:
        show_recipe(r)
        input("\n  回车返回 ")


def main_menu(state):
    tree = None
    try:
        tree = fetch_categories()
    except Exception:
        pass

    while True:
        clear()
        hr("=")
        print("  下厨房菜谱采集工作流")
        hr("=")
        if tree:
            n_cat = sum(len(g["categories"]) for g in tree["groups"])
            print(f"  分类库: {len(tree['groups'])} 组 / {n_cat} 分类")
        print(f"  已入库: {count_index()} 道菜")
        print(f"  存图  : {'开' if state['images'] else '关'}  ({state['img_size']} 宽)")
        print(f"  每页  : {state['size']}")
        hr()
        print("  [1] 浏览分类 -> 选分类 -> 拿菜谱")
        print("  [2] 关键词搜索")
        print("  [3] 按 ID / 链接直接抓")
        print("  [4] 查看已入库清单")
        print("  [5] 刷新分类树缓存")
        print("  [6] 切换存图开关")
        print("  [7] 切换图片分辨率 (600 / 800 / orig)")
        print("  [8] 生成本地预览站 (preview/index.html)")
        print("  [q] 退出")
        hr()
        cmd = input("  > ").strip().lower()
        if cmd in ("q", "quit", "exit"):
            return
        try:
            if cmd == "1":
                if flow_categories(state) == "__QUIT__":
                    return
            elif cmd == "2":
                if flow_keyword(state) == "__QUIT__":
                    return
            elif cmd == "3":
                flow_by_id(state)
            elif cmd == "4":
                list_saved()
            elif cmd == "5":
                fetch_categories(force=True)
                tree = fetch_categories()
                print("  已刷新")
                time.sleep(1)
            elif cmd == "6":
                state["images"] = not state["images"]
            elif cmd == "7":
                cycle = ["600", "800", "orig"]
                state["img_size"] = cycle[(cycle.index(state["img_size"]) + 1) % len(cycle)]
                globals()["IMG_SIZE"] = state["img_size"]
            elif cmd == "8":
                from render_preview import render_all, OUT
                n = render_all()
                print(f"  已生成 {n} 个菜谱页 -> {OUT / 'index.html'}")
                time.sleep(1)
        except KeyboardInterrupt:
            return


def count_index():
    if not INDEX_FILE.exists():
        return 0
    try:
        return len(json.loads(INDEX_FILE.read_text(encoding="utf-8")))
    except Exception:
        return 0


def list_saved():
    clear()
    hr("=")
    if not INDEX_FILE.exists():
        print("  还没有入库记录")
    else:
        idx = json.loads(INDEX_FILE.read_text(encoding="utf-8"))
        print(f"  已入库 {len(idx)} 道菜")
        hr()
        for k, v in list(idx.items())[-30:]:
            print(f"  {k}  {v['name'][:30]:<32} {v['author'][:12]}")
    hr()
    input("  回车返回 ")


# --------------------------------------------------------------------------
# 非交互入口
# --------------------------------------------------------------------------
def run_cli(args):
    global IMG_SIZE
    IMG_SIZE = args.img_size
    if args.categories:
        tree = fetch_categories(force=args.refresh)
        for g in tree["groups"]:
            print(f"{g['name']} ({len(g['categories'])})")
            for c in g["categories"]:
                print(f"    {c['id']:>6}  {c['name']}")
        return 0

    if args.search:
        cards = search_recipes(args.search, size=max(args.limit, 24))
        print(f"搜索 [{args.search}] 命中 {len(cards)} 道")
        for c in cards[: args.limit]:
            print(f"  {c['id']}  {c['name'][:36]}  by {c['author']}")
        for c in cards[: args.limit]:
            r = handle_recipe(c["id"], want_images=bool(args.images))
            if r and args.json:
                print(json.dumps(r, ensure_ascii=False, indent=2))
        return 0

    if args.recipe:
        r = handle_recipe(str(args.recipe), want_images=bool(args.images))
        if not r:
            return 1
        if args.json:
            print(json.dumps(r, ensure_ascii=False, indent=2))
        else:
            show_recipe(r)
        return 0

    return None


def main():
    ap = argparse.ArgumentParser(description="下厨房菜谱采集工作流")
    ap.add_argument("--search", help="关键词搜索")
    ap.add_argument("--recipe", help="按 ID 抓单个菜谱")
    ap.add_argument("--categories", action="store_true", help="打印分类树")
    ap.add_argument("--refresh", action="store_true", help="强制刷新分类缓存")
    ap.add_argument("--limit", type=int, default=3, help="批量抓取条数")
    ap.add_argument("--images", action="store_true", help="下载配图")
    ap.add_argument("--img-size", choices=["600", "800", "orig"], default="600",
                    help="图片分辨率档位 (默认 600)")
    ap.add_argument("--json", action="store_true", help="额外输出 JSON")
    ap.add_argument("--render", action="store_true", help="仅重新生成预览站")
    args = ap.parse_args()

    if args.render:
        from render_preview import render_all, OUT
        n = render_all()
        print(f"已生成预览 {n} 个菜谱页 + index.html")
        print(f"打开: {OUT / 'index.html'}")
        return 0

    rc = run_cli(args)
    if rc is not None:
        return rc

    state = {"images": True, "size": 24, "img_size": "600"}
    try:
        main_menu(state)
    except KeyboardInterrupt:
        print("\n  已退出")
    return 0


if __name__ == "__main__":
    sys.exit(main())
