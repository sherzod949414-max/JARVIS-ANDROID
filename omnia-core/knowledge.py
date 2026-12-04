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


def reconstruct_abstract(index: dict | None) -> str:
    """Rebuild an OpenAlex inverted-index abstract without inventing missing words."""
    if not isinstance(index, dict):
        return ""
    words = {}
    for token, positions in index.items():
        if not isinstance(positions, list):
            continue
        for position in positions:
            if isinstance(position, int) and position >= 0:
                words[position] = token
    return " ".join(words[pos] for pos in sorted(words))


def openalex_record_to_knowledge(work: dict) -> dict | None:
    """Convert an explicitly CC-BY OpenAlex work into an attributed knowledge record."""
    location = work.get("primary_location") or {}
    license_id = (location.get("license") or "").lower()
    if license_id not in {"cc-by", "cc-by-4.0", "cc-by-3.0"}:
        return None
    title = (work.get("title") or "").strip()
    if not title:
        return None
    url = location.get("landing_page_url") or work.get("doi") or work.get("id")
    if not isinstance(url, str) or not url.startswith(("https://", "http://")):
        return None
    authors = []
    for authorship in (work.get("authorships") or [])[:5]:
        author = (authorship.get("author") or {}).get("display_name")
        if author:
            authors.append(author)
    year = work.get("publication_year") or "Year unknown"
    abstract = reconstruct_abstract(work.get("abstract_inverted_index"))
    attribution = ", ".join(authors) if authors else "Authors not listed"
    snippet = f"Authors: {attribution}. Published: {year}. License: {license_id.upper()}."
    if abstract:
        snippet += " Abstract: " + abstract[:1200]
    source_name = ((location.get("source") or {}).get("display_name") or "OpenAlex open-access record")
    return {
        "title": title[:300],
        "url": url[:2000],
        "snippet": snippet[:1600],
        "source": f"OpenAlex; {source_name}; {license_id.upper()}; attribution: {attribution}",
    }
