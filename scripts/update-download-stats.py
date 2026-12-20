#!/usr/bin/env python3
"""Fetch GitHub release download counts, update CSV history, and render an xkcd-style SVG chart."""

import argparse
import csv
import datetime
import json
import math
import os
from pathlib import Path
import sys
import urllib.request
from xml.sax.saxutils import escape

PLATFORM_KEYS = ("windows", "deb", "rpm", "jar", "other")
SUMMARY_FIELDS = ("date", "total") + PLATFORM_KEYS
ASSET_FIELDS = ("date", "tag", "asset", "downloads")

FONT_STACK = "'Comic Neue', 'Comic Sans MS', 'Chalkboard SE', 'Humor Sans', 'Virgil', cursive, sans-serif"


def fetch_releases(repo: str, token: str) -> list:
    """Fetch all releases from the GitHub REST API across pages."""
    releases = []
    page = 1
    while True:
        url = f"https://api.github.com/repos/{repo}/releases?per_page=100&page={page}"
        headers = {
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
            "User-Agent": "ranisim-download-stats",
        }
        if token:
            headers["Authorization"] = f"Bearer {token}"
        req = urllib.request.Request(url, headers=headers)
        with urllib.request.urlopen(req, timeout=30) as resp:
            batch = json.loads(resp.read().decode("utf-8"))
        if not isinstance(batch, list):
            raise ValueError(f"Expected list from GitHub API, got {type(batch).__name__}")
        releases.extend(batch)
        if len(batch) < 100:
            break
        page += 1
    return releases


def classify_asset(name: str) -> str:
    lower = name.lower()
    if lower.endswith(".exe"):
        return "windows"
    if lower.endswith(".deb"):
        return "deb"
    if lower.endswith(".rpm"):
        return "rpm"
    if lower.endswith(".jar"):
        return "jar"
    return "other"


def aggregate_releases(releases: list, snapshot_date: str):
    """Aggregate download counts from non-draft releases."""
    counts = {key: 0 for key in PLATFORM_KEYS}
    asset_rows = []
    for release in releases:
        if release.get("draft"):
            continue
        tag = str(release.get("tag_name") or release.get("name") or "untagged")
        for asset in release.get("assets") or []:
            name = str(asset.get("name") or "unknown")
            downloads = int(asset.get("download_count") or 0)
            category = classify_asset(name)
            counts[category] += downloads
            asset_rows.append(
                {
                    "date": snapshot_date,
                    "tag": tag,
                    "asset": name,
                    "downloads": downloads,
                }
            )
    asset_rows.sort(key=lambda r: (r["tag"], r["asset"]))
    summary_row = {"date": snapshot_date, "total": sum(counts.values())}
    summary_row.update(counts)
    return summary_row, asset_rows


def update_summary_csv(path: Path, today_row: dict) -> list:
    """Upsert today's summary row and return all rows sorted ascending by date."""
    by_date = {}
    if path.exists():
        with path.open("r", encoding="utf-8", newline="") as fh:
            for row in csv.DictReader(fh):
                date_key = row["date"]
                parsed = {"date": date_key, "total": int(row["total"])}
                for key in PLATFORM_KEYS:
                    parsed[key] = int(row.get(key) or 0)
                by_date[date_key] = parsed
    by_date[today_row["date"]] = today_row
    rows = [by_date[d] for d in sorted(by_date)]
    with path.open("w", encoding="utf-8", newline="") as fh:
        writer = csv.DictWriter(fh, fieldnames=SUMMARY_FIELDS)
        writer.writeheader()
        writer.writerows(rows)
    return rows


def update_asset_csv(path: Path, snapshot_date: str, today_assets: list) -> None:
    """Replace any existing rows for snapshot_date and write sorted asset history."""
    rows = []
    if path.exists():
        with path.open("r", encoding="utf-8", newline="") as fh:
            for row in csv.DictReader(fh):
                if row["date"] == snapshot_date:
                    continue
                rows.append(
                    {
                        "date": row["date"],
                        "tag": row["tag"],
                        "asset": row["asset"],
                        "downloads": int(row["downloads"]),
                    }
                )
    rows.extend(today_assets)
    rows.sort(key=lambda r: (r["date"], r["tag"], r["asset"]))
    with path.open("w", encoding="utf-8", newline="") as fh:
        writer = csv.DictWriter(fh, fieldnames=ASSET_FIELDS)
        writer.writeheader()
        writer.writerows(rows)


def nice_ticks(max_val: int, target: int = 5) -> list:
    """Return evenly spaced integer ticks starting at 0 that cover max_val."""
    if max_val <= 0:
        return list(range(target + 1))
    raw_step = max_val / max(1, target)
    exp = math.floor(math.log10(raw_step))
    step = None
    for e in range(exp, exp + 3):
        base = 10 ** e
        if base < 1:
            candidates = (1,)
        elif base == 1:
            candidates = (1, 2, 5)
        else:
            candidates = (base, 2 * base, (5 * base) // 2, 5 * base)
        for cand in candidates:
            if cand >= 1 and cand >= raw_step:
                step = int(cand)
                break
        if step is not None:
            break
    if step is None:
        step = max(1, math.ceil(raw_step))
    top = math.ceil(max_val / step) * step
    ticks = list(range(0, top + 1, step))
    if len(ticks) == 1:
        ticks.append(step)
    return ticks


def fmt(val: float) -> str:
    return f"{val:.1f}"


def _jitter(seed: float, idx: int) -> float:
    """Deterministic pseudo-random offset in [-1.0, 1.0]."""
    raw = math.sin(seed * 12.9898 + idx * 78.233) * 43758.5453
    return (raw - math.floor(raw)) * 2.0 - 1.0


def sketch_segment_cmds(
    x1: float,
    y1: float,
    x2: float,
    y2: float,
    amp: float = 1.2,
    step: float = 14.0,
    seed: float = 1.0,
    move: bool = True,
) -> list:
    """Build deterministic hand-drawn quadratic Bezier commands along a line segment."""
    dx = x2 - x1
    dy = y2 - y1
    dist = math.hypot(dx, dy)
    if dist < 1e-6:
        return [f"M {fmt(x1)} {fmt(y1)}"] if move else []

    nx = -dy / dist
    ny = dx / dist
    n = max(1, int(round(dist / step)))
    cmds = [f"M {fmt(x1)} {fmt(y1)}"] if move else []

    prev_x, prev_y = x1, y1
    for i in range(1, n + 1):
        t = i / n
        ex = x1 + dx * t
        ey = y1 + dy * t
        if i < n:
            taper = math.sin(math.pi * t)
            off = _jitter(seed, i * 2) * amp * (0.45 + 0.55 * taper)
            ex += nx * off
            ey += ny * off
        mx = (prev_x + ex) * 0.5
        my = (prev_y + ey) * 0.5
        ctrl_off = _jitter(seed + 3.7, i * 2 + 1) * amp * 0.9
        cx = mx + nx * ctrl_off
        cy = my + ny * ctrl_off
        cmds.append(f"Q {fmt(cx)} {fmt(cy)} {fmt(ex)} {fmt(ey)}")
        prev_x, prev_y = ex, ey
    return cmds


def sketch_line(
    x1: float,
    y1: float,
    x2: float,
    y2: float,
    amp: float = 1.2,
    step: float = 14.0,
    seed: float = 1.0,
) -> str:
    return " ".join(sketch_segment_cmds(x1, y1, x2, y2, amp, step, seed, move=True))


def sketch_polyline(
    points: list,
    amp: float = 1.4,
    step: float = 14.0,
    seed: float = 10.0,
) -> str:
    if not points:
        return ""
    if len(points) == 1:
        x, y = points[0]
        return f"M {fmt(x)} {fmt(y)}"
    cmds = []
    for i in range(len(points) - 1):
        x1, y1 = points[i]
        x2, y2 = points[i + 1]
        cmds.extend(
            sketch_segment_cmds(
                x1,
                y1,
                x2,
                y2,
                amp=amp,
                step=step,
                seed=seed + i * 19.3,
                move=(i == 0),
            )
        )
    return " ".join(cmds)


def sketch_rect(
    x: float,
    y: float,
    w: float,
    h: float,
    amp: float = 0.9,
    step: float = 18.0,
    seed: float = 50.0,
) -> str:
    corners = [(x, y), (x + w, y), (x + w, y + h), (x, y + h)]
    cmds = []
    for i in range(4):
        x1, y1 = corners[i]
        x2, y2 = corners[(i + 1) % 4]
        cmds.extend(
            sketch_segment_cmds(
                x1,
                y1,
                x2,
                y2,
                amp=amp,
                step=step,
                seed=seed + i * 11.7,
                move=(i == 0),
            )
        )
    cmds.append("Z")
    return " ".join(cmds)


def sketch_circle(
    cx: float,
    cy: float,
    r: float,
    amp: float = 0.45,
    seed: float = 90.0,
) -> str:
    segments = 8
    pts = []
    for i in range(segments):
        angle = (2.0 * math.pi * i) / segments
        rr = r + _jitter(seed, i) * amp
        pts.append((cx + math.cos(angle) * rr, cy + math.sin(angle) * rr))
    cmds = []
    first_mid = (
        (pts[-1][0] + pts[0][0]) * 0.5,
        (pts[-1][1] + pts[0][1]) * 0.5,
    )
    cmds.append(f"M {fmt(first_mid[0])} {fmt(first_mid[1])}")
    for i in range(segments):
        p = pts[i]
        nxt = pts[(i + 1) % segments]
        mid_x = (p[0] + nxt[0]) * 0.5
        mid_y = (p[1] + nxt[1]) * 0.5
        cmds.append(f"Q {fmt(p[0])} {fmt(p[1])} {fmt(mid_x)} {fmt(mid_y)}")
    cmds.append("Z")
    return " ".join(cmds)


def choose_x_ticks(dates: list, xs: list, min_gap: float = 125.0, max_ticks: int = 6) -> list:
    """Pick up to max_ticks non-overlapping date label indices."""
    n = len(dates)
    if n == 0:
        return []
    if n == 1:
        return [0]
    if n == 2:
        return [1] if xs[1] - xs[0] < min_gap else [0, 1]

    selected = [0]
    last_x = xs[0]
    end_x = xs[-1]
    if max_ticks > 2:
        stride = max(1, (n - 1) // (max_ticks - 1))
        for idx in range(stride, n - 1, stride):
            if len(selected) >= max_ticks - 1:
                break
            if xs[idx] - last_x >= min_gap and end_x - xs[idx] >= min_gap:
                selected.append(idx)
                last_x = xs[idx]
    if end_x - last_x >= min_gap:
        selected.append(n - 1)
    else:
        selected[-1] = n - 1
    return selected


def render_svg(rows: list, repo: str = "daniel-penn/ranisim") -> str:
    """Render an xkcd / Star History-style single-series hand-sketched SVG chart."""
    width, height = 800, 500
    x0, x1 = 92.0, 760.0
    y0, y1 = 76.0, 420.0

    latest = rows[-1]
    latest_date = escape(latest["date"])
    latest_total = latest["total"]

    ordinals = [datetime.date.fromisoformat(r["date"]).toordinal() for r in rows]
    dates = [r["date"] for r in rows]
    if len(rows) == 1 or ordinals[-1] == ordinals[0]:
        xs = [(x0 + x1) * 0.5 for _ in rows]
    else:
        span = float(ordinals[-1] - ordinals[0])
        xs = [x0 + ((o - ordinals[0]) / span) * (x1 - x0) for o in ordinals]

    max_total = max(r["total"] for r in rows)
    y_ticks = nice_ticks(max_total, target=5)
    y_max = float(y_ticks[-1])

    def y_pos(val: float) -> float:
        return y1 - (val / y_max) * (y1 - y0)

    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" '
        f'viewBox="0 0 {width} {height}">',
        '  <title>Download History</title>',
        f'  <desc>Total cumulative GitHub release downloads for {escape(repo)} '
        f'through {latest_date}: {latest_total:,}.</desc>',
        f'  <rect width="{width}" height="{height}" fill="#ffffff"/>',
        f'  <g font-family="{FONT_STACK}">',
        f'    <text x="{width / 2:.0f}" y="42" text-anchor="middle" '
        'font-size="22" font-weight="700" fill="#222222">Download History</text>',
        '    <text x="28" y="248" text-anchor="middle" font-size="15" font-weight="700" '
        'fill="#222222" transform="rotate(-90 28 248)">GitHub Downloads</text>',
        f'    <text x="{(x0 + x1) / 2:.0f}" y="480" text-anchor="middle" '
        'font-size="15" font-weight="700" fill="#222222">Date</text>',
    ]

    # Hand-drawn Y ticks and labels
    for i, tick in enumerate(y_ticks):
        yt = y_pos(tick)
        tick_path = sketch_line(x0 - 6.0, yt, x0, yt, amp=0.55, step=6.0, seed=200.0 + i * 7.1)
        lines.append(
            f'    <path d="{tick_path}" fill="none" stroke="#222222" '
            'stroke-width="2" stroke-linecap="round"/>'
        )
        lines.append(
            f'    <text x="{fmt(x0 - 12.0)}" y="{fmt(yt + 4.5)}" text-anchor="end" '
            f'font-size="13" fill="#333333">{tick:,}</text>'
        )

    # Hand-drawn X ticks and labels
    tick_indices = choose_x_ticks(dates, xs)
    for i, idx in enumerate(tick_indices):
        tx = xs[idx]
        tick_path = sketch_line(tx, y1, tx, y1 + 6.0, amp=0.55, step=6.0, seed=300.0 + i * 5.9)
        lines.append(
            f'    <path d="{tick_path}" fill="none" stroke="#222222" '
            'stroke-width="2" stroke-linecap="round"/>'
        )
        if tx <= x0 + 42.0:
            anchor = "start"
        elif tx >= x1 - 42.0:
            anchor = "end"
        else:
            anchor = "middle"
        lines.append(
            f'    <text x="{fmt(tx)}" y="{fmt(y1 + 24.0)}" text-anchor="{anchor}" '
            f'font-size="13" fill="#333333">{escape(dates[idx])}</text>'
        )

    # Hand-drawn L-axes
    y_axis = sketch_line(x0, y0 - 8.0, x0, y1 + 4.0, amp=1.35, step=18.0, seed=11.3)
    x_axis = sketch_line(x0 - 4.0, y1, x1 + 8.0, y1, amp=1.35, step=18.0, seed=29.7)
    lines.append(
        f'    <path d="{y_axis}" fill="none" stroke="#222222" '
        'stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>'
    )
    lines.append(
        f'    <path d="{x_axis}" fill="none" stroke="#222222" '
        'stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>'
    )

    # Single cumulative download curve (Star History vermilion-red)
    pts = [(xs[i], y_pos(rows[i]["total"])) for i in range(len(rows))]
    if len(pts) >= 2:
        curve = sketch_polyline(pts, amp=1.55, step=16.0, seed=42.0)
        lines.append(
            f'    <path d="{curve}" fill="none" stroke="#dd4528" '
            'stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>'
        )
        if len(pts) <= 20:
            for i, (px, py) in enumerate(pts):
                dot = sketch_circle(px, py, 3.6, amp=0.4, seed=400.0 + i * 3.3)
                lines.append(f'    <path d="{dot}" fill="#dd4528" stroke="#dd4528" stroke-width="1"/>')
    else:
        px, py = pts[0]
        dot = sketch_circle(px, py, 5.0, amp=0.5, seed=401.0)
        lines.append(f'    <path d="{dot}" fill="#dd4528" stroke="#dd4528" stroke-width="1.2"/>')
        if latest_total == 0:
            lines.append(
                f'    <text x="{fmt((x0 + x1) * 0.5)}" y="{fmt((y0 + y1) * 0.5)}" '
                'text-anchor="middle" font-size="14" fill="#666666">'
                '0 downloads recorded yet</text>'
            )

    # Hand-drawn legend box (top-left inside plot area)
    legend_text = f"{repo} ({latest_total:,})"
    lx, ly = x0 + 18.0, y0 + 14.0
    lw = max(150.0, 34.0 + len(legend_text) * 7.1 + 14.0)
    lh = 32.0
    box_path = sketch_rect(lx, ly, lw, lh, amp=0.9, step=20.0, seed=512.0)
    swatch_path = sketch_circle(lx + 18.0, ly + lh * 0.5, 5.2, amp=0.5, seed=600.0)
    lines.append(
        f'    <path d="{box_path}" fill="#ffffff" fill-opacity="0.92" '
        'stroke="#222222" stroke-width="1.6" stroke-linejoin="round"/>'
    )
    lines.append(
        f'    <path d="{swatch_path}" fill="#dd4528" stroke="#dd4528" stroke-width="1"/>'
    )
    lines.append(
        f'    <text x="{fmt(lx + 32.0)}" y="{fmt(ly + 21.0)}" font-size="14" fill="#222222">'
        f'{escape(legend_text)}</text>'
    )

    lines.append("  </g>")
    lines.append("</svg>")
    return "\n".join(lines) + "\n"


def render_readme(repo: str, rows: list, latest_assets: list) -> str:
    """Render a summary README.md for the metrics branch."""
    latest = rows[-1]

    lines = [
        "# Ranisim Download History",
        "",
        "![Ranisim download history](downloads.svg)",
        "",
        f"- **Last updated:** {latest['date']} (UTC)",
        f"- **Total cumulative downloads:** {latest['total']:,}",
    ]
    if len(rows) >= 2:
        prev = rows[-2]
        delta = latest["total"] - prev["total"]
        sign = "+" if delta >= 0 else ""
        lines.append(f"- **Change since {prev['date']}:** {sign}{delta:,}")

    lines.extend(["", "## Latest release assets", ""])
    if latest_assets:
        lines.extend(
            [
                "| Release | Asset | Downloads |",
                "| --- | --- | ---: |",
            ]
        )
        for asset in latest_assets:
            lines.append(f"| `{asset['tag']}` | `{asset['asset']}` | {asset['downloads']:,} |")
    else:
        lines.append("No published release assets recorded yet.")

    lines.extend(
        [
            "",
            "## Data",
            "",
            "- [downloads.csv](downloads.csv) — daily cumulative totals",
            "- [downloads-by-asset.csv](downloads-by-asset.csv) — daily cumulative counts per release asset",
            f"- Back to [github.com/{repo}](https://github.com/{repo})",
            "",
        ]
    )
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Update GitHub release download statistics and render an xkcd-style SVG chart."
    )
    parser.add_argument(
        "--repo",
        default=os.environ.get("GITHUB_REPOSITORY", "daniel-penn/ranisim"),
        help="GitHub repository in owner/name format",
    )
    parser.add_argument(
        "--out",
        required=True,
        help="Output directory for CSV files, SVG chart, and README.md",
    )
    parser.add_argument(
        "--date",
        default=datetime.datetime.now(datetime.timezone.utc).date().isoformat(),
        help="Snapshot date in YYYY-MM-DD UTC format",
    )
    parser.add_argument(
        "--input-json",
        help="Optional path to a JSON file containing a GitHub Releases API array",
    )
    args = parser.parse_args()

    snapshot_date = datetime.date.fromisoformat(args.date).isoformat()

    if args.input_json:
        releases = json.loads(Path(args.input_json).read_text(encoding="utf-8"))
        if not isinstance(releases, list):
            raise ValueError(f"Expected JSON array in {args.input_json}")
    else:
        token = os.environ.get("GITHUB_TOKEN", "")
        releases = fetch_releases(args.repo, token)

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)

    today_summary, today_assets = aggregate_releases(releases, snapshot_date)
    rows = update_summary_csv(out_dir / "downloads.csv", today_summary)
    update_asset_csv(out_dir / "downloads-by-asset.csv", snapshot_date, today_assets)
    (out_dir / "downloads.svg").write_text(render_svg(rows, args.repo), encoding="utf-8")
    (out_dir / "README.md").write_text(
        render_readme(args.repo, rows, today_assets), encoding="utf-8"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
