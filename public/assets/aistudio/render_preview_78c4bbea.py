# -*- coding: utf-8 -*-
"""
下厨房菜谱 -> 本地静态预览站

把 data/recipes/*.json 渲染成可直接双击打开的一套 HTML:
  preview/index.html    总览页 (封面墙 + 搜索过滤)
  preview/<id>.html     单菜谱排版页 (成品图 / 食材 / 步骤图 / 点击放大)

纯静态、无外部依赖、无 CDN，图片用相对路径指向 images/。
主题: 深色高对比 (与用户偏好一致)
"""

import html
import json
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parent
DATA = ROOT / "data" / "recipes"
IMAGES = ROOT / "images"
OUT = ROOT / "preview"

CSS_COMMON = """
:root{
  --bg:#0e1014; --bg2:#14171d; --card:#181c23; --card2:#1f242d;
  --line:#2a313c; --fg:#e9edf3; --fg2:#9aa5b4; --fg3:#6b7686;
  --accent:#ff8a4c; --accent2:#4cc9f0;
}
*{box-sizing:border-box;margin:0;padding:0}
html{-webkit-text-size-adjust:100%}
body{
  background:var(--bg); color:var(--fg);
  font-family:-apple-system,BlinkMacSystemFont,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif;
  line-height:1.65; -webkit-font-smoothing:antialiased;
}
a{color:var(--accent2);text-decoration:none}
a:hover{text-decoration:underline}
img{display:block;max-width:100%}
.wrap{max-width:880px;margin:0 auto;padding:24px 18px 80px}
.chip{
  display:inline-block;padding:2px 10px;border-radius:999px;
  background:var(--card2);border:1px solid var(--line);
  color:var(--fg2);font-size:12px;margin:0 6px 6px 0;
}
"""

CSS_RECIPE = """
.hero{
  position:relative;border-radius:18px;overflow:hidden;
  background:var(--card);border:1px solid var(--line);margin-bottom:22px;
}
.hero img{width:100%;max-height:440px;object-fit:cover;cursor:zoom-in}
.hero .veil{
  position:absolute;inset:auto 0 0 0;padding:26px 22px 18px;
  background:linear-gradient(180deg,rgba(14,16,20,0) 0%,rgba(14,16,20,.82) 45%,rgba(14,16,20,.97) 100%);
}
h1{font-size:26px;line-height:1.35;letter-spacing:.2px}
.desc{color:var(--fg2);font-size:14px;margin-top:8px;white-space:pre-wrap}
.meta{margin-top:12px;font-size:13px;color:var(--fg3)}
.meta b{color:var(--fg2);font-weight:600}
.sec{margin-top:30px}
.sec h2{
  font-size:15px;letter-spacing:2px;color:var(--fg2);font-weight:600;
  text-transform:uppercase;padding-bottom:10px;border-bottom:1px solid var(--line);
}
.ing{
  width:100%;border-collapse:collapse;margin-top:14px;font-size:15px;
}
.ing td{padding:10px 4px;border-bottom:1px dashed var(--line)}
.ing td:first-child{color:var(--fg)}
.ing td:last-child{text-align:right;color:var(--fg2);white-space:nowrap}
.step{
  display:flex;gap:16px;padding:18px 0;border-bottom:1px solid var(--line);
  align-items:flex-start;
}
.step:last-child{border-bottom:none}
.step .n{
  flex:0 0 34px;height:34px;border-radius:10px;display:flex;
  align-items:center;justify-content:center;
  background:var(--accent);color:#14171d;font-weight:700;font-size:14px;
}
.step .body{flex:1;min-width:0}
.step .txt{font-size:15px;white-space:pre-wrap;word-break:break-word}
.step img{
  margin-top:12px;border-radius:12px;border:1px solid var(--line);
  max-height:340px;object-fit:cover;cursor:zoom-in;background:var(--card);
}
.foot{margin-top:44px;padding-top:16px;border-top:1px solid var(--line);color:var(--fg3);font-size:12px}
.back{display:inline-block;margin-bottom:18px;font-size:14px;color:var(--fg2)}
#lb{
  position:fixed;inset:0;background:rgba(6,8,11,.94);display:none;
  align-items:center;justify-content:center;z-index:99;padding:20px;cursor:zoom-out;
}
#lb.on{display:flex}
#lb img{max-width:100%;max-height:100%;border-radius:10px}
@media (max-width:560px){
  h1{font-size:21px}
  .step{gap:12px}
  .step .n{flex-basis:28px;height:28px;font-size:13px}
}
@media print{
  body{background:#fff;color:#000}
  .hero .veil{background:none}
  .back,#lb{display:none!important}
}
"""

CSS_INDEX = """
header.top{padding:34px 0 22px;border-bottom:1px solid var(--line);margin-bottom:26px}
header.top h1{font-size:24px}
header.top p{color:var(--fg2);font-size:14px;margin-top:6px}
#q{
  width:100%;margin-top:18px;padding:12px 16px;border-radius:12px;
  background:var(--card);border:1px solid var(--line);color:var(--fg);
  font-size:15px;outline:none;
}
#q:focus{border-color:var(--accent)}
#q::placeholder{color:var(--fg3)}
.grid{
  display:grid;gap:18px;
  grid-template-columns:repeat(auto-fill,minmax(220px,1fr));
}
.card{
  background:var(--card);border:1px solid var(--line);border-radius:16px;
  overflow:hidden;display:flex;flex-direction:column;
  transition:transform .16s ease,border-color .16s ease;
}
.card:hover{transform:translateY(-3px);border-color:var(--accent)}
.card .thumb{aspect-ratio:4/3;background:var(--card2);overflow:hidden}
.card .thumb img{width:100%;height:100%;object-fit:cover}
.card .info{padding:12px 14px 14px;flex:1;display:flex;flex-direction:column;gap:6px}
.card .name{font-size:15px;font-weight:600;line-height:1.4;color:var(--fg)}
.card .who{font-size:12px;color:var(--fg3)}
.card .tags{margin-top:auto;font-size:11px;color:var(--fg2)}
.empty{color:var(--fg3);text-align:center;padding:60px 0;font-size:14px}
"""


def esc(s):
    return html.escape(str(s or ""))


def rel_img(path, depth=0):
    """把 JSON 里存的相对路径转成页面相对路径"""
    if not path:
        return ""
    p = path.replace("\\", "/")
    return ("../" * depth) + p if depth else p


def load_recipes():
    out = []
    for f in sorted(DATA.glob("*.json")):
        try:
            out.append(json.loads(f.read_text(encoding="utf-8")))
        except Exception:
            pass
    return out


def render_recipe(r):
    cover = rel_img(r.get("cover_file") or "", 1)
    if not cover:
        cover = r.get("cover_image") or ""

    ings = "".join(
        f"<tr><td>{esc(i['name'])}</td><td>{esc(i.get('amount') or '')}</td></tr>"
        for i in r.get("ingredients") or []
    ) or '<tr><td colspan="2" style="color:var(--fg3)">无食材信息</td></tr>'

    step_html = []
    for st in r.get("steps") or []:
        img = rel_img(st.get("image_file") or "", 1)
        if not img and (st.get("image_dup_of") or ""):
            img = ""
        if not img:
            img = st.get("image") or ""
        img_tag = f'<img src="{esc(img)}" alt="步骤{st["index"]}" loading="lazy">' if img else ""
        step_html.append(
            f'<div class="step"><div class="n">{st["index"]}</div>'
            f'<div class="body"><div class="txt">{esc(st.get("text") or "")}</div>{img_tag}</div></div>'
        )
    steps = "".join(step_html) or '<p style="color:var(--fg3)">该菜谱没有步骤图 / 步骤文本</p>'

    author = (r.get("author") or {})
    chips = []
    if author.get("name"):
        chips.append(f'<span class="chip">✍ {esc(author["name"])}</span>')
    if author.get("ip_location"):
        chips.append(f'<span class="chip">📍 {esc(author["ip_location"])}</span>')
    if r.get("create_time"):
        chips.append(f'<span class="chip">🗓 {esc(r["create_time"][:10])}</span>')
    chips.append(f'<span class="chip">🥣 {len(r.get("ingredients") or [])} 种食材</span>')
    chips.append(f'<span class="chip">👣 {len(r.get("steps") or [])} 步</span>')
    if r.get("n_images"):
        chips.append(f'<span class="chip">🖼 {r["n_images"]} 图</span>')

    return f"""<!DOCTYPE html>
<html lang="zh-CN"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{esc(r.get('name'))}</title>
<style>{CSS_COMMON}{CSS_RECIPE}</style>
</head><body>
<div class="wrap">
  <a class="back" href="index.html">← 返回全部菜谱</a>
  <div class="hero">
    {f'<img src="{esc(cover)}" alt="成品图" data-zoom>' if cover else ''}
    <div class="veil">
      <h1>{esc(r.get('name'))}</h1>
      {f'<p class="desc">{esc(r.get("desc"))}</p>' if r.get('desc') else ''}
      <div class="meta">{''.join(chips)}</div>
    </div>
  </div>

  <div class="sec">
    <h2>食材</h2>
    <table class="ing">{ings}</table>
  </div>

  <div class="sec">
    <h2>做法</h2>
    {steps}
  </div>

  <div class="foot">
    菜谱 ID {esc(r.get('id'))} · 来源 {esc(r.get('source') or 'xiachufang')}
    {f' · <a href="{esc(r.get("url"))}" target="_blank" rel="noreferrer">原页</a>' if r.get('url') else ''}
    · 采集于 {esc((r.get('fetched_at') or '')[:19])}
  </div>
</div>
<div id="lb"><img src="" alt=""></div>
<script>
(function(){{
  var lb=document.getElementById('lb'), big=lb.querySelector('img');
  document.querySelectorAll('img[data-zoom], .step img').forEach(function(el){{
    el.addEventListener('click',function(){{ big.src=el.src; lb.classList.add('on'); }});
  }});
  lb.addEventListener('click',function(){{ lb.classList.remove('on'); big.src=''; }});
  document.addEventListener('keydown',function(e){{ if(e.key==='Escape'){{ lb.classList.remove('on'); }} }});
}})();
</script>
</body></html>"""


def render_index(recipes):
    cards = []
    for r in recipes:
        cover = rel_img(r.get("cover_file") or "", 1) or (r.get("cover_image") or "")
        thumb = f'<img src="{esc(cover)}" alt="" loading="lazy">' if cover else ""
        name = esc(r.get("name"))
        who = esc((r.get("author") or {}).get("name") or "")
        n_i = len(r.get("ingredients") or [])
        n_s = len(r.get("steps") or [])
        cards.append(f"""
<a class="card" href="{esc(r.get('id'))}.html" data-name="{name}" data-author="{who}">
  <div class="thumb">{thumb}</div>
  <div class="info">
    <div class="name">{name}</div>
    <div class="who">{who}</div>
    <div class="tags">{n_i} 种食材 · {n_s} 步</div>
  </div>
</a>""")

    body = "".join(cards) or '<div class="empty">还没有菜谱，先跑采集工具<br><br><code>python xcf_recipe_tool.py</code></div>'
    return f"""<!DOCTYPE html>
<html lang="zh-CN"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>我的电子菜谱</title>
<style>{CSS_COMMON}{CSS_INDEX}</style>
</head><body>
<div class="wrap">
  <header class="top">
    <h1>我的电子菜谱</h1>
    <p>共 <b id="cnt">{len(recipes)}</b> 道菜 · 本地静态预览</p>
    <input id="q" type="search" placeholder="搜索菜名或作者…" autocomplete="off">
  </header>
  <div class="grid" id="grid">{body}</div>
</div>
<script>
(function(){{
  var q=document.getElementById('q'), grid=document.getElementById('grid');
  var cards=[].slice.call(grid.querySelectorAll('.card'));
  var cnt=document.getElementById('cnt');
  q.addEventListener('input',function(){{
    var k=q.value.trim().toLowerCase(), n=0;
    cards.forEach(function(c){{
      var hay=((c.dataset.name||'')+(c.dataset.author||'')).toLowerCase();
      var hit=!k||hay.indexOf(k)>-1;
      c.style.display=hit?'':'none';
      if(hit)n++;
    }});
    cnt.textContent=n;
  }});
}})();
</script>
</body></html>"""


def render_all():
    OUT.mkdir(parents=True, exist_ok=True)
    recipes = load_recipes()
    for r in recipes:
        (OUT / f"{r['id']}.html").write_text(render_recipe(r), encoding="utf-8")
    (OUT / "index.html").write_text(render_index(recipes), encoding="utf-8")
    return len(recipes)


def render_one(recipe):
    OUT.mkdir(parents=True, exist_ok=True)
    p = OUT / f"{recipe['id']}.html"
    p.write_text(render_recipe(recipe), encoding="utf-8")
    return p


if __name__ == "__main__":
    n = render_all()
    print(f"已生成预览: {n} 个菜谱页 + index.html")
    print(f"入口: {(OUT / 'index.html')}")
