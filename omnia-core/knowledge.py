"""Per-specialist, source-attributed web research utilities for OMNIA."""
import re
from html import unescape
from urllib.parse import unquote


def parse_search_results(html_text: str, limit: int = 8) -> list[dict]:
    """Extract search result title, URL and snippet; never treat snippets as verified facts."""
    blocks = re.findall(r'<div class="result__body">(.*?)</div>\s*</div>', html_text, re.S)
    results = []
    for block in blocks:
        title = re.search(r'class="result__a"[^>]*href="([^"]+)"[^>]*>(.*?)</a>', block, re.S)
        snippet = re.search(r'class="result__snippet"[^>]*>(.*?)</', block, re.S)
        if not title:
            continue
        clean = lambda value: re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", unescape(value))).strip()
        url = unescape(title.group(1))
        uddg = re.search(r"[?&]uddg=([^&]+)", url)
        if uddg:
            url = unquote(uddg.group(1))
        if not url.startswith(("https://", "http://")):
            continue
        results.append({
            "title": clean(title.group(2))[:300],
            "url": url[:2000],
            "snippet": clean(snippet.group(1))[:1600] if snippet else "",
        })
        if len(results) >= max(1, min(limit, 10)):
            break
    return results


def research_query(agent: dict, query: str | None = None) -> str:
    base = query.strip() if query else f'{agent.get("name", agent.get("id", "specialist"))} {agent.get("domain", "")} authoritative documentation research best practices standards'
    return base[:500]
