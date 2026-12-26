// Minimal hardened RSS 2.0 / Atom parser.
//
// Replaces the Kotlin DocumentBuilderFactory path. Any document containing a
// DOCTYPE is rejected outright — that removes entity-expansion and external-entity
// attacks entirely rather than configuring around them.
//
// Returns (title, link, summary) per item, capped at max_items.

use crate::html::extract_readable_rust;

const MAX_SUMMARY_CHARS: usize = 400;

pub fn parse_feed_rust(xml: &str, max_items: usize) -> Vec<(String, String, String)> {
    if max_items == 0 {
        return Vec::new();
    }
    let lower_head = xml
        .get(..xml.len().min(4096))
        .unwrap_or(xml)
        .to_ascii_lowercase();
    if lower_head.contains("<!doctype") {
        return Vec::new();
    }

    // Pick whichever item container the document uses.
    let (item_open, item_close) = if xml.contains("<item") {
        ("<item", "</item>")
    } else if xml.contains("<entry") {
        ("<entry", "</entry>")
    } else {
        return Vec::new();
    };

    let mut results = Vec::with_capacity(max_items);
    let mut cursor = 0usize;
    while results.len() < max_items {
        let start = match find_from(xml, cursor, item_open) {
            Some(p) => p,
            None => break,
        };
        let end = match find_from(xml, start, item_close) {
            Some(p) => p + item_close.len(),
            None => break,
        };
        let block = match xml.get(start..end) {
            Some(b) => b,
            None => break,
        };
        cursor = end;

        let raw_title = first_tag(block, "title").unwrap_or_default();
        let title = extract_readable_rust(&unwrap_cdata(&raw_title), 300)
            .trim()
            .to_string();
        if title.is_empty() {
            continue;
        }

        let link = extract_link(block).trim().to_string();
        if !(link.starts_with("https://") || link.starts_with("http://")) {
            continue;
        }

        let raw_summary = first_tag(block, "description")
            .or_else(|| first_tag(block, "summary"))
            .or_else(|| first_tag(block, "content"))
            .unwrap_or_default();
        let summary = extract_readable_rust(&unwrap_cdata(&raw_summary), MAX_SUMMARY_CHARS)
            .trim()
            .to_string();

        results.push((title, link, summary));
    }
    results
}

fn unwrap_cdata(raw: &str) -> String {
    let trimmed = raw.trim();
    if let Some(inner) = trimmed.strip_prefix("<![CDATA[") {
        if let Some(body) = inner.strip_suffix("]]>") {
            return body.to_string();
        }
        return inner.trim_end_matches("]]>").to_string();
    }
    trimmed.to_string()
}

/// Atom puts the URL in <link href="..."/>, RSS in <link>...</link>.
fn extract_link(block: &str) -> String {
    // Atom form first: <link rel="alternate" href="https://..."/>
    let mut search = 0usize;
    while let Some(pos) = find_from(block, search, "<link") {
        let tag_end = match find_from(block, pos, ">") {
            Some(p) => p,
            None => break,
        };
        let tag = &block[pos..tag_end];
        if let Some(href) = attr_value(tag, "href") {
            let rel_ok = match attr_value(tag, "rel") {
                Some(rel) => rel.eq_ignore_ascii_case("alternate") || rel.eq_ignore_ascii_case("self"),
                None => true,
            };
            let href = href.trim();
            if rel_ok && (href.starts_with("https://") || href.starts_with("http://")) {
                return href.to_string();
            }
        }
        search = tag_end.max(pos + 1);
    }
    // RSS form: <link>https://...</link>
    first_tag(block, "link").map(|v| unwrap_cdata(&v)).unwrap_or_default()
}

fn attr_value(tag: &str, name: &str) -> Option<String> {
    let pattern = name;
    let mut idx = 0usize;
    while let Some(pos) = find_from(tag, idx, pattern) {
        // Must be preceded by whitespace to be a real attribute name.
        let prev_ok = pos == 0 || tag.as_bytes()[pos - 1].is_ascii_whitespace();
        let rest = &tag[pos + pattern.len()..];
        let rest_trim = rest.trim_start();
        if prev_ok {
            if let Some(after_eq) = rest_trim.strip_prefix('=') {
                let value_part = after_eq.trim_start();
                let quote = value_part.chars().next()?;
                if quote == '"' || quote == '\'' {
                    let inner = &value_part[1..];
                    if let Some(endq) = inner.find(quote) {
                        return Some(inner[..endq].to_string());
                    }
                }
                let end = value_part
                    .find(|c: char| c.is_whitespace() || c == '>')
                    .unwrap_or(value_part.len());
                return Some(value_part[..end].to_string());
            }
        }
        idx = pos + pattern.len();
    }
    None
}

/// Returns the inner text of the first <tag>...</tag>, including any CDATA wrapper.
fn first_tag(block: &str, tag: &str) -> Option<String> {
    let open_variants = [format!("<{}>", tag), format!("<{} ", tag)];
    let mut open_at: Option<(usize, usize)> = None;
    for variant in &open_variants {
        if let Some(pos) = block.find(variant.as_str()) {
            let tag_end = find_from(block, pos, ">")?;
            match open_at {
                Some((best, _)) if best <= pos => {}
                _ => open_at = Some((pos, tag_end)),
            }
        }
    }
    let (_, tag_end) = open_at?;
    let close = format!("</{}>", tag);
    let content_start = tag_end + 1;
    let close_at = find_from(block, content_start, &close)?;
    block.get(content_start..close_at).map(|s| s.to_string())
}

fn find_from(haystack: &str, from: usize, needle: &str) -> Option<usize> {
    if from >= haystack.len() {
        return None;
    }
    haystack
        .get(from..)?
        .find(needle)
        .map(|p| p + from)
        .filter(|p| haystack.is_char_boundary(*p))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_rss_items() {
        let xml = "<rss><channel>\
            <item><title>First</title><link>https://e.com/1</link><description>Body <b>one</b>.</description></item>\
            <item><title>Second</title><link>https://e.com/2</link><description><![CDATA[Body <i>two</i>.]]></description></item>\
            </channel></rss>";
        let items = parse_feed_rust(xml, 10);
        assert_eq!(items.len(), 2);
        assert_eq!(items[0].0, "First");
        assert_eq!(items[0].1, "https://e.com/1");
        assert_eq!(items[0].2, "Body one.");
        assert_eq!(items[1].2, "Body two.");
    }

    #[test]
    fn parses_atom_entries_with_href_links() {
        let xml = "<feed><entry>\
            <title>Atom One</title>\
            <link rel=\"alternate\" href=\"https://e.com/a1\"/>\
            <summary>Summary text here.</summary>\
            </entry></feed>";
        let items = parse_feed_rust(xml, 10);
        assert_eq!(items.len(), 1);
        assert_eq!(items[0].1, "https://e.com/a1");
    }

    #[test]
    fn rejects_doctype() {
        let xml = "<!DOCTYPE rss [<!ENTITY x \"y\">]><rss><channel><item><title>T</title><link>https://e.com</link></item></channel></rss>";
        assert!(parse_feed_rust(xml, 10).is_empty());
    }

    #[test]
    fn skips_items_without_http_link() {
        let xml = "<rss><channel><item><title>T</title><link>javascript:alert(1)</link></item></channel></rss>";
        assert!(parse_feed_rust(xml, 10).is_empty());
    }

    #[test]
    fn caps_at_max_items() {
        let mut xml = String::from("<rss><channel>");
        for i in 0..10 {
            xml.push_str(&format!("<item><title>T{i}</title><link>https://e.com/{i}</link></item>"));
        }
        xml.push_str("</channel></rss>");
        assert_eq!(parse_feed_rust(&xml, 3).len(), 3);
    }

    #[test]
    fn empty_document_returns_nothing() {
        assert!(parse_feed_rust("", 5).is_empty());
        assert!(parse_feed_rust("<html><body>not a feed</body></html>", 5).is_empty());
    }

    #[test]
    fn malformed_utf8_boundary_does_not_panic() {
        let xml = "<rss><channel><item><title>日本語</title><link>https://e.com/日</link></item></channel></rss>";
        let items = parse_feed_rust(xml, 5);
        assert_eq!(items.len(), 1);
    }
}
