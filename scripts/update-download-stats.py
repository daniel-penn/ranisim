#!/usr/bin/env python3
"""Fetch GitHub release download counts, update CSV history, and render an SVG chart."""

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

SERIES_META = (
    ("total", "Total", "#0969da", 2.5),
    ("windows", "Windows (.exe)", "#1f883d", 1.6),
    ("deb", "Debian (.deb)", "#cf222e", 1.6),
    ("rpm", "Fedora (.rpm)", "#8250df", 1.6),
    ("jar", "JAR (.jar)", "#bf8700", 1.6),
    ("other", "Other", "#6e7781", 1.6),
)

PLATFORM_LABELS = {
    "windows": "Windows (`.exe`)",
    "deb": "Debian / Ubuntu (`.deb`)",
    "rpm": "Fedora / RPM (`.rpm`)",
    "jar": "Standalone JAR (`.jar`)",
    "other": "Other",
}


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


def nice_ticks(max_val: int, target: int = 4) -> list:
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


def choose_x_ticks(dates: list, xs: list, min_gap: float = 95.0, max_ticks: int = 6) -> list:
    """Pick up to max_ticks non-overlapping date label indices."""
    n = len(dates)
    if n == 0:
        return []
    if n == 1:
        return [0]
    if n == 2:
        if xs[1] - xs[0] < min_gap:
            return [1]
        return [0, 1]

    # Walk desired evenly spaced positions, always retaining first and last.
    selected = [0]
    last_x = xs[0]
    end_x = xs[-1]
    if max_ticks > 2:
        stride = max(1, (n - 1) // (max_ticks - 1))
        candidates = list(range(stride, n - 1, stride))
        for idx in candidates:
            if len(selected) >= max_ticks - 1:
                break
            if xs[idx] - last_x >= min_gap and end_x - xs[idx] >= min_gap:
                selected.append(idx)
                last_x = xs[idx]
    if end_x - last_x >= min_gap:
        selected.append(n - 1)
    elif len(selected) == 1:
        selected[-1] = n - 1
    else:
        selected[-1] = n - 1
    return selected


def render_svg(rows: list) -> str:
    """Render a two-panel cumulative + daily SVG download chart."""
    width, height = 880, 440
    x0, x1 = 68.0, 852.0
    top_y0, top_y1 = 96.0, 276.0
    bot_y0, bot_y1 = 318.0, 404.0

    latest = rows[-1]
    latest_date = escape(latest["date"])
    latest_total = latest["total"]
    show_other = any(r["other"] > 0 for r in rows)
    active_series = [s for s in SERIES_META if s[0] != "other" or show_other]

    ordinals = [datetime.date.fromisoformat(r["date"]).toordinal() for r in rows]
    dates = [r["date"] for r in rows]
    if len(rows) == 1 or ordinals[-1] == ordinals[0]:
        xs = [(x0 + x1) / 2.0 for _ in rows]
    else:
        span = float(ordinals[-1] - ordinals[0])
        xs = [x0 + ((o - ordinals[0]) / span) * (x1 - x0) for o in ordinals]

    lines = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" '
        f'viewBox="0 0 {width} {height}" '
        'font-family=\'-apple-system, BlinkMacSystemFont, "Segoe UI", Arial, sans-serif\'>',
        '  <title>Ranisim Downloads</title>',
        f'  <desc>Cumulative and daily GitHub release downloads through {latest_date}: {latest_total:,} total.</desc>',
        f'  <rect x="0.5" y="0.5" width="{width - 1}" height="{height - 1}" rx="10" fill="#ffffff" stroke="#d0d7de"/>',
        '  <text x="28" y="34" font-size="16" font-weight="600" fill="#1f2328">Ranisim Downloads</text>',
        f'  <text x="28" y="54" font-size="12" fill="#57606a">'
        f'Cumulative GitHub release downloads &#183; {latest_total:,} total (updated {latest_date} UTC)</text>',
    ]

    # Horizontal legend row
    legend_x = 28.0
    legend_y = 76.0
    for key, label, color, stroke_w in active_series:
        count_str = f"{latest[key]:,}"
        text_str = f"{label} {count_str}"
        lines.append(
            f'  <line x1="{fmt(legend_x)}" y1="{fmt(legend_y - 4)}" '
            f'x2="{fmt(legend_x + 14)}" y2="{fmt(legend_y - 4)}" '
            f'stroke="{color}" stroke-width="{stroke_w:.1f}" stroke-linecap="round"/>'
        )
        lines.append(
            f'  <circle cx="{fmt(legend_x + 7)}" cy="{fmt(legend_y - 4)}" r="2.5" fill="{color}"/>'
        )
        lines.append(
            f'  <text x="{fmt(legend_x + 20)}" y="{fmt(legend_y)}" font-size="11.5" fill="#24292f">'
            f'{escape(label)} <tspan fill="#57606a">{escape(count_str)}</tspan></text>'
        )
        legend_x += 20.0 + len(text_str) * 6.3 + 22.0

    # Top panel: Cumulative downloads
    max_total = max(r["total"] for r in rows)
    top_ticks = nice_ticks(max_total, target=4)
    top_max = float(top_ticks[-1])

    def y_top(val: float) -> float:
        return top_y1 - (val / top_max) * (top_y1 - top_y0)

    for tick in top_ticks:
        yt = y_top(tick)
        if tick == 0:
            lines.append(
                f'  <line x1="{fmt(x0)}" y1="{fmt(yt)}" x2="{fmt(x1)}" y2="{fmt(yt)}" stroke="#d0d7de"/>'
            )
        else:
            lines.append(
                f'  <line x1="{fmt(x0)}" y1="{fmt(yt)}" x2="{fmt(x1)}" y2="{fmt(yt)}" '
                'stroke="#eaeef2" stroke-dasharray="3 3"/>'
            )
        lines.append(
            f'  <text x="{fmt(x0 - 8)}" y="{fmt(yt + 4)}" text-anchor="end" font-size="11" fill="#57606a">'
            f'{tick:,}</text>'
        )

    lines.append(
        f'  <line x1="{fmt(x0)}" y1="{fmt(top_y0)}" x2="{fmt(x0)}" y2="{fmt(top_y1)}" stroke="#d0d7de"/>'
    )

    if max_total == 0:
        lines.append(
            f'  <text x="{fmt((x0 + x1) / 2.0)}" y="{fmt((top_y0 + top_y1) / 2.0 + 4)}" '
            'text-anchor="middle" font-size="12.5" fill="#6e7781">'
            'No release downloads recorded yet</text>'
        )
    else:
        if len(rows) >= 2:
            area_pts = [f"M {fmt(xs[0])} {fmt(top_y1)}"]
            area_pts.extend(f"L {fmt(xs[i])} {fmt(y_top(rows[i]['total']))}" for i in range(len(rows)))
            area_pts.append(f"L {fmt(xs[-1])} {fmt(top_y1)} Z")
            lines.append(f'  <path d="{" ".join(area_pts)}" fill="#0969da" fill-opacity="0.08"/>')

        # Draw platform lines first, then Total on top.
        draw_order = [s for s in active_series if s[0] != "total"] + [active_series[0]]
        for key, _label, color, stroke_w in draw_order:
            if len(rows) >= 2:
                path_pts = " ".join(
                    f"{'M' if i == 0 else 'L'} {fmt(xs[i])} {fmt(y_top(rows[i][key]))}"
                    for i in range(len(rows))
                )
                lines.append(
                    f'  <path d="{path_pts}" fill="none" stroke="{color}" '
                    f'stroke-width="{stroke_w:.1f}" stroke-linejoin="round" stroke-linecap="round"/>'
                )
            if len(rows) <= 30:
                radius = 3.2 if key == "total" else 2.2
                for i in range(len(rows)):
                    lines.append(
                        f'  <circle cx="{fmt(xs[i])}" cy="{fmt(y_top(rows[i][key]))}" '
                        f'r="{radius:.1f}" fill="{color}"/>'
                    )

    # Bottom panel: Daily new downloads
    lines.append(
        f'  <text x="{fmt(x0)}" y="{fmt(bot_y0 - 10)}" font-size="12" font-weight="600" fill="#1f2328">'
        'Daily new downloads</text>'
    )
    lines.append(
        f'  <line x1="{fmt(x0)}" y1="{fmt(bot_y0)}" x2="{fmt(x0)}" y2="{fmt(bot_y1)}" stroke="#d0d7de"/>'
    )

    if len(rows) < 2:
        lines.append(
            f'  <line x1="{fmt(x0)}" y1="{fmt(bot_y1)}" x2="{fmt(x1)}" y2="{fmt(bot_y1)}" stroke="#d0d7de"/>'
        )
        lines.append(
            f'  <text x="{fmt((x0 + x1) / 2.0)}" y="{fmt((bot_y0 + bot_y1) / 2.0 + 4)}" '
            'text-anchor="middle" font-size="12" fill="#6e7781">'
            'Daily change appears after 2 days of snapshots</text>'
        )
    else:
        deltas = [max(0, rows[i]["total"] - rows[i - 1]["total"]) for i in range(1, len(rows))]
        max_delta = max(deltas) if deltas else 0
        bot_ticks = nice_ticks(max_delta, target=3)
        bot_max = float(bot_ticks[-1])

        def y_bot(val: float) -> float:
            return bot_y1 - (val / bot_max) * (bot_y1 - bot_y0)

        for tick in bot_ticks:
            yb = y_bot(tick)
            if tick == 0:
                lines.append(
                    f'  <line x1="{fmt(x0)}" y1="{fmt(yb)}" x2="{fmt(x1)}" y2="{fmt(yb)}" stroke="#d0d7de"/>'
                )
            else:
                lines.append(
                    f'  <line x1="{fmt(x0)}" y1="{fmt(yb)}" x2="{fmt(x1)}" y2="{fmt(yb)}" '
                    'stroke="#eaeef2" stroke-dasharray="3 3"/>'
                )
            lines.append(
                f'  <text x="{fmt(x0 - 8)}" y="{fmt(yb + 4)}" text-anchor="end" font-size="11" fill="#57606a">'
                f'{tick:,}</text>'
            )

        min_spacing = min(xs[i] - xs[i - 1] for i in range(1, len(xs)))
        bar_w = max(4.0, min(24.0, min_spacing * 0.6))
        for i, delta in enumerate(deltas, start=1):
            if delta <= 0:
                continue
            bx = xs[i] - bar_w / 2.0
            # Keep bars within the plot area near the right edge.
            if bx + bar_w > x1:
                bx = x1 - bar_w
            if bx < x0:
                bx = x0
            by = y_bot(delta)
            bh = max(1.0, bot_y1 - by)
            lines.append(
                f'  <rect x="{fmt(bx)}" y="{fmt(by)}" width="{fmt(bar_w)}" height="{fmt(bh)}" '
                'rx="2" fill="#0969da" fill-opacity="0.75">'
                f'<title>{escape(dates[i])}: +{delta:,}</title></rect>'
            )

    # Shared X-axis labels
    tick_indices = choose_x_ticks(dates, xs)
    for idx in tick_indices:
        tx = xs[idx]
        if tx <= x0 + 36:
            anchor = "start"
        elif tx >= x1 - 36:
            anchor = "end"
        else:
            anchor = "middle"
        lines.append(
            f'  <line x1="{fmt(tx)}" y1="{fmt(bot_y1)}" x2="{fmt(tx)}" y2="{fmt(bot_y1 + 4)}" stroke="#d0d7de"/>'
        )
        lines.append(
            f'  <text x="{fmt(tx)}" y="422" text-anchor="{anchor}" font-size="11" fill="#57606a">'
            f'{escape(dates[idx])}</text>'
        )

    lines.append("</svg>")
    return "\n".join(lines) + "\n"


def render_readme(repo: str, rows: list, latest_assets: list) -> str:
    """Render a summary README.md for the metrics branch."""
    latest = rows[-1]
    show_other = latest["other"] > 0 or any(r["other"] > 0 for r in rows)

    lines = [
        "# Ranisim Download Statistics",
        "",
        "![Ranisim downloads over time](downloads.svg)",
        "",
        f"- **Last updated:** {latest['date']} (UTC)",
        f"- **Total cumulative downloads:** {latest['total']:,}",
    ]
    if len(rows) >= 2:
        prev = rows[-2]
        delta = latest["total"] - prev["total"]
        sign = "+" if delta >= 0 else ""
        lines.append(f"- **Change since {prev['date']}:** {sign}{delta:,}")

    lines.extend(
        [
            "",
            "## Platform breakdown",
            "",
            "| Platform | Downloads |",
            "| --- | ---: |",
        ]
    )
    for key in PLATFORM_KEYS:
        if key == "other" and not show_other:
            continue
        lines.append(f"| {PLATFORM_LABELS[key]} | {latest[key]:,} |")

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
            "- [downloads.csv](downloads.csv) — daily cumulative totals by platform",
            "- [downloads-by-asset.csv](downloads-by-asset.csv) — daily cumulative counts per release asset",
            f"- Back to [github.com/{repo}](https://github.com/{repo})",
            "",
        ]
    )
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Update GitHub release download statistics and render SVG chart."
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

    # Validate date format early.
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
    (out_dir / "downloads.svg").write_text(render_svg(rows), encoding="utf-8")
    (out_dir / "README.md").write_text(
        render_readme(args.repo, rows, today_assets), encoding="utf-8"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
