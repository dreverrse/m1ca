// Reader-mode text extractor.
//
// Single-pass state machine over the byte stream: drops tag contents, skips the
// bodies of script/style/noscript/template/svg, decodes the entity subset that
// shows up in article prose, and collapses whitespace. No regex, no backtracking.

/// Elements whose entire content is discarded, not just the tags.
const DROP_ELEMENTS: &[&str] = &[
    "script", "style", "noscript", "template", "svg", "math", "iframe", "object", "embed",
];

/// Tags that imply a line break in the rendered flow.
const BLOCK_ELEMENTS: &[&str] = &[
    "p", "div", "br", "li", "tr", "h1", "h2", "h3", "h4", "h5", "h6",
    "section", "article", "header", "footer", "blockquote", "pre", "hr", "table",
];

pub fn extract_readable_rust(html: &str, max_chars: usize) -> String {
    let bytes = html.as_bytes();
    let mut out = String::with_capacity((bytes.len() / 4).min(max_chars.max(1)));
    let mut i = 0usize;
    let mut drop_until: Option<String> = None;
    let mut pending_space = false;

    while i < bytes.len() {
        if out.len() >= max_chars && max_chars > 0 {
            break;
        }
        if bytes[i] == b'<' {
            // Comment: skip to "-->", never rendered.
            if bytes[i..].starts_with(b"<!--") {
                match find_bytes(bytes, i + 4, b"-->") {
                    Some(end) => {
                        i = end + 3;
                        continue;
                    }
                    None => break,
                }
            }
            let tag_end = match find_byte(bytes, i + 1, b'>') {
                Some(end) => end,
                None => break,
            };
            let inner = &html[i + 1..tag_end];
            let (closing, name, self_closing) = parse_tag(inner);

            if let Some(dropping) = &drop_until {
                // Only "</name>" ends a drop scope. A bare "/>" inside a script
                // body must never be read as the closing tag, or the scope would
                // close early and leak the element's contents into the output.
                if closing && name == dropping.as_str() {
                    drop_until = None;
                }
                i = tag_end + 1;
                continue;
            }

            if !closing && is_drop_element(&name) {
                // A genuinely self-closed void form (<script/>) needs no scope.
                if !self_closing {
                    drop_until = Some(name);
                }
                i = tag_end + 1;
                continue;
            }

            if is_block_element(&name) {
                pending_space = true;
            }
            i = tag_end + 1;
            continue;
        }

        // Text run: copy until the next '<', decoding entities as we go.
        let start = i;
        while i < bytes.len() && bytes[i] != b'<' {
            i += 1;
        }
        // Inside a drop scope the text is discarded, not emitted — the tag
        // branch above already skipped the tags, this skips the payload.
        if drop_until.is_none() {
            let chunk = &html[start..i];
            push_collapsed(&mut out, chunk, &mut pending_space);
        }
    }

    if out.len() > max_chars && max_chars > 0 {
        // Truncate on a char boundary, not mid-codepoint.
        let mut cut = max_chars;
        while cut > 0 && !out.is_char_boundary(cut) {
            cut -= 1;
        }
        out.truncate(cut);
    }
    out.trim().to_string()
}

fn push_collapsed(out: &mut String, chunk: &str, pending_space: &mut bool) {
    let mut iter = chunk.chars().peekable();
    let mut wrote_any = false;
    while let Some(c) = iter.next() {
        if c == '&' {
            // Try to decode an entity; on failure emit the literal ampersand.
            let mut probe = String::from("&");
            let mut consumed = 0usize;
            let mut decoded: Option<char> = None;
            while consumed < 10 {
                match iter.peek() {
                    Some(&next) => {
                        probe.push(next);
                        iter.next();
                        consumed += 1;
                        if next == ';' {
                            decoded = decode_entity(&probe);
                            break;
                        }
                    }
                    None => break,
                }
            }
            match decoded {
                Some(d) => write_char(out, d, pending_space, &mut wrote_any),
                None => {
                    for ch in probe.chars() {
                        write_char(out, ch, pending_space, &mut wrote_any);
                    }
                }
            }
            continue;
        }
        write_char(out, c, pending_space, &mut wrote_any);
    }
    let _ = wrote_any;
}

fn write_char(out: &mut String, c: char, pending_space: &mut bool, wrote_any: &mut bool) {
    if c.is_whitespace() {
        if *wrote_any || !out.is_empty() {
            *pending_space = true;
        }
        return;
    }
    if *pending_space && !out.is_empty() {
        out.push(' ');
    }
    *pending_space = false;
    out.push(c);
    *wrote_any = true;
}

fn decode_entity(raw: &str) -> Option<char> {
    match raw {
        "&amp;" => Some('&'),
        "&lt;" => Some('<'),
        "&gt;" => Some('>'),
        "&quot;" => Some('"'),
        "&apos;" => Some('\''),
        "&nbsp;" => Some(' '),
        "&ndash;" => Some('–'),
        "&mdash;" => Some('—'),
        "&hellip;" => Some('…'),
        "&rsquo;" => Some('’'),
        "&lsquo;" => Some('‘'),
        "&ldquo;" => Some('“'),
        "&rdquo;" => Some('”'),
        "&copy;" => Some('©'),
        "&reg;" => Some('®'),
        "&trade;" => Some('™'),
        "&deg;" => Some('°'),
        "&euro;" => Some('€'),
        "&pound;" => Some('£'),
        "&middot;" => Some('·'),
        "&bull;" => Some('•'),
        _ => {
            // Numeric entities: &#8212; and &#x2014;
            let body = raw.strip_prefix('&')?.strip_suffix(';')?;
            let code = if let Some(hex_body) = body.strip_prefix('#') {
                if let Some(hex) = hex_body.strip_prefix('x').or_else(|| hex_body.strip_prefix('X')) {
                    u32::from_str_radix(hex, 16).ok()?
                } else {
                    hex_body.parse::<u32>().ok()?
                }
            } else {
                return None;
            };
            char::from_u32(code)
        }
    }
}

fn parse_tag(inner: &str) -> (bool, String, bool) {
    let trimmed = inner.trim_start();
    // "<script/" is malformed; only a "/" after the name marks self-closing.
    let self_closing = trimmed.ends_with('/');
    let (closing, rest) = match trimmed.strip_prefix('/') {
        Some(r) => (true, r.trim_start()),
        None => (false, trimmed),
    };
    let name: String = rest
        .chars()
        .take_while(|c| c.is_ascii_alphanumeric())
        .collect::<String>()
        .to_ascii_lowercase();
    (closing, name, self_closing)
}

fn is_drop_element(name: &str) -> bool {
    DROP_ELEMENTS.iter().any(|&e| e == name)
}

fn is_block_element(name: &str) -> bool {
    BLOCK_ELEMENTS.contains(&name)
}

fn find_byte(haystack: &[u8], from: usize, needle: u8) -> Option<usize> {
    haystack.get(from..)?.iter().position(|&b| b == needle).map(|p| p + from)
}

fn find_bytes(haystack: &[u8], from: usize, needle: &[u8]) -> Option<usize> {
    let slice = haystack.get(from..)?;
    if needle.is_empty() || slice.len() < needle.len() {
        return None;
    }
    slice
        .windows(needle.len())
        .position(|w| w == needle)
        .map(|p| p + from)
}

/// URLs referenced by resource-bearing attributes, for the dry-run preview.
/// Pure scan of the tag stream — no regex, no allocation per attribute.
pub fn extract_resource_urls(html: &str) -> Vec<String> {
    let bytes = html.as_bytes();
    let mut out: Vec<String> = Vec::new();
    let mut i = 0usize;
    while i < bytes.len() {
        if bytes[i] != b'<' {
            i += 1;
            continue;
        }
        if bytes[i..].starts_with(b"<!--") {
            match find_bytes(bytes, i + 4, b"-->") {
                Some(end) => {
                    i = end + 3;
                    continue;
                }
                None => break,
            }
        }
        let tag_end = match find_byte(bytes, i + 1, b'>') {
            Some(end) => end,
            None => break,
        };
        let inner = &html[i + 1..tag_end];
        if !inner.trim_start().starts_with('/') {
            for attr in ["src", "href", "data-src", "poster"] {
                if let Some(v) = attr_value(inner, attr) {
                    let v = v.trim();
                    if !v.is_empty() && !v.starts_with('#') && !v.starts_with("javascript:") && !v.starts_with("data:") {
                        out.push(v.to_string());
                    }
                }
            }
        }
        i = tag_end + 1;
    }
    out
}

fn attr_value(tag: &str, name: &str) -> Option<String> {
    let lower = tag.to_ascii_lowercase();
    let needle = format!("{}=", name);
    let mut from = 0usize;
    while let Some(rel) = lower[from..].find(&needle) {
        let pos = from + rel;
        let before_ok = pos == 0 || lower.as_bytes()[pos - 1].is_ascii_whitespace();
        if before_ok {
            let rest = &tag[pos + needle.len()..];
            let trimmed = rest.trim_start();
            let quote = trimmed.chars().next()?;
            if quote == '"' || quote == '\'' {
                let inner = &trimmed[1..];
                if let Some(endq) = inner.find(quote) {
                    return Some(inner[..endq].to_string());
                }
            } else {
                let end = trimmed
                    .find(|c: char| c.is_whitespace() || c == '>' || c == '/')
                    .unwrap_or(trimmed.len());
                return Some(trimmed[..end].to_string());
            }
        }
        from = pos + needle.len();
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn strips_tags_and_scripts() {
        let html = "<p>Hello <b>world</b></p><script>var a=1;</script><p>Again.</p>";
        let text = extract_readable_rust(html, 1000);
        assert!(text.contains("Hello world"));
        assert!(text.contains("Again."));
        assert!(!text.contains("var a"));
    }

    #[test]
    fn decodes_named_entities() {
        let text = extract_readable_rust("<p>Tom &amp; Jerry &mdash; &quot;hi&quot;</p>", 1000);
        assert_eq!(text, "Tom & Jerry — \"hi\"");
    }

    #[test]
    fn decodes_numeric_entities() {
        let text = extract_readable_rust("<p>&#8212; &#x2014;</p>", 1000);
        assert!(text.contains('—'));
    }

    #[test]
    fn collapses_whitespace() {
        let text = extract_readable_rust("<p>a\n\n   b\t\tc</p>", 1000);
        assert_eq!(text, "a b c");
    }

    #[test]
    fn truncates_on_char_boundary() {
        let text = extract_readable_rust("<p>日本語のテキストです</p>", 7);
        assert!(text.len() <= 7);
        // Must remain valid UTF-8 (String guarantees it) and not panic.
        assert!(!text.is_empty());
    }

    #[test]
    fn unwritten_entity_passes_through() {
        let text = extract_readable_rust("<p>a &unknown; b</p>", 1000);
        assert!(text.contains("&unknown;"));
    }

    #[test]
    fn comments_are_dropped() {
        let text = extract_readable_rust("<p>a</p><!-- hidden text --><p>b</p>", 1000);
        assert!(!text.contains("hidden"));
        assert!(text.contains('a'));
        assert!(text.contains('b'));
    }

    #[test]
    fn malformed_unclosed_tag_does_not_panic() {
        let text = extract_readable_rust("<p>hello <b", 1000);
        assert!(text.contains("hello"));
    }
}
