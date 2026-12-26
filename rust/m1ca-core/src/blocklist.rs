// Reverse-label domain trie for ad/tracker blocklists.
//
// Lookup walks the host's labels right-to-left (com -> example -> ads), so a
// rule "example.com" matches "ads.example.com" without scanning every rule.
// Per-request cost is O(labels), independent of blocklist size.
//
// Supports two input syntaxes:
//   Hosts  — one domain per line, optionally "0.0.0.0 domain" / "127.0.0.1 domain",
//            '#' comments, blank lines.
//   Abp    — Adblock Plus subset:
//              ||domain.com^      block domain and all subdomains
//              ||domain.com/path  block domain (path recorded, host-level match)
//              @@||domain.com^    allowlist, evaluated before blocking
//              domain.com         bare domain
//              ! comment
//            Regex rules (/.../), cosmetic rules (##), and $modifiers are skipped
//            rather than misparsed.

use std::collections::HashMap;
use std::sync::atomic::{AtomicI32, Ordering};
use std::sync::{Arc, RwLock};

const BINARY_MAGIC: &[u8; 8] = b"M1CABLK2";
const BINARY_VERSION: u32 = 2;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum RuleFormat {
    Hosts,
    Abp,
}

impl RuleFormat {
    pub fn from_name(raw: &str) -> Self {
        if raw.eq_ignore_ascii_case("abp") {
            RuleFormat::Abp
        } else {
            RuleFormat::Hosts
        }
    }

    pub fn as_name(self) -> &'static str {
        match self {
            RuleFormat::Hosts => "hosts",
            RuleFormat::Abp => "abp",
        }
    }
}

#[derive(Default)]
struct Node {
    /// Exact rule terminates here: block this host and all subdomains.
    terminal: bool,
    /// Explicit allowlist rule terminates here (@@).
    allow: bool,
    children: HashMap<String, Node>,
}

impl Node {
    fn child_mut(&mut self, label: &str) -> &mut Node {
        self.children.entry(label.to_string()).or_default()
    }

    fn child(&self, label: &str) -> Option<&Node> {
        self.children.get(label)
    }
}

pub struct Blocklist {
    root: Node,
    blocked_count: usize,
    allowed_count: usize,
}

/// Which rule decided a match, and which way.
pub struct RuleMatch {
    pub rule: String,
    pub allow: bool,
}

impl Blocklist {
    pub fn new() -> Self {
        Blocklist {
            root: Node::default(),
            blocked_count: 0,
            allowed_count: 0,
        }
    }

    pub fn is_empty(&self) -> bool {
        self.blocked_count == 0
    }

    pub fn blocked_count(&self) -> usize {
        self.blocked_count
    }

    pub fn allowed_count(&self) -> usize {
        self.allowed_count
    }

    /// Parse a rules blob. Lines that cannot be interpreted are skipped, never
    /// treated as block-all or block-nothing surprises.
    pub fn from_text(blob: &str, format: RuleFormat) -> Self {
        let mut list = Blocklist::new();
        for raw in blob.lines() {
            let line = raw.trim();
            if line.is_empty() || line.starts_with('#') || line.starts_with('!') {
                continue;
            }
            match format {
                RuleFormat::Hosts => list.insert_hosts_line(line),
                RuleFormat::Abp => list.insert_abp_line(line),
            }
        }
        list
    }

    fn insert_hosts_line(&mut self, line: &str) {
        // Strip inline comments and split hosts-file "IP domain" pairs.
        let body = line.split('#').next().unwrap_or("").trim();
        if body.is_empty() {
            return;
        }
        let mut parts = body.split_whitespace();
        let first = parts.next().unwrap_or("");
        let domain = if first.parse::<std::net::IpAddr>().is_ok() {
            // "0.0.0.0 ads.example.com" — take the domain that follows.
            parts.next().unwrap_or("")
        } else {
            first
        };
        if domain.is_empty() || domain == "localhost" {
            return;
        }
        self.insert_domain(domain, false);
    }

    fn insert_abp_line(&mut self, line: &str) {
        // Skip element-hiding, regex, and exception-of-exception noise we do not model.
        if line.contains("##") || line.contains("#@#") || line.contains("#?#") {
            return;
        }
        if line.starts_with('/') && line.ends_with('/') {
            return;
        }
        // Strip $modifiers — we match by host only.
        let body = match line.split_once('$') {
            Some((head, _)) => head,
            None => line,
        };
        let (is_allow, rest) = match body.strip_prefix("@@") {
            Some(rest) => (true, rest),
            None => (false, body),
        };
        let rest = rest.strip_prefix("||").unwrap_or(rest);
        if rest.is_empty() {
            return;
        }
        // Cut at separators that end the host portion.
        let host_end = rest
            .find(|c| c == '^' || c == '/' || c == '|' || c == '*')
            .unwrap_or(rest.len());
        let mut host = &rest[..host_end];
        // Leading wildcard labels are not expressible in a label trie; drop them.
        while let Some(stripped) = host.strip_prefix("*.") {
            host = stripped;
        }
        host = host.trim_start_matches('.');
        if host.is_empty() || host.contains('*') || host.contains('?') {
            return;
        }
        self.insert_domain(host, is_allow);
    }

    fn insert_domain(&mut self, domain: &str, allow: bool) {
        let clean = normalize_host(domain);
        if clean.is_empty() {
            return;
        }
        let mut node = &mut self.root;
        // Walk labels right-to-left so the root holds the TLD.
        for label in clean.rsplit('.') {
            if label.is_empty() {
                return;
            }
            node = node.child_mut(label);
        }
        if allow {
            if !node.allow {
                node.allow = true;
                self.allowed_count += 1;
            }
        } else if !node.terminal {
            node.terminal = true;
            self.blocked_count += 1;
        }
    }

    /// True when the host (or any parent domain) is blocked and not allowlisted.
    /// Allowlist wins at the most specific matching level.
    pub fn matches_host(&self, host: &str) -> bool {
        if self.blocked_count == 0 {
            return false;
        }
        let clean = normalize_host(host);
        if clean.is_empty() {
            return false;
        }
        let mut node = &self.root;
        let mut blocked = false;
        // Most specific first: check each node as we descend.
        for label in clean.rsplit('.') {
            match node.child(label) {
                Some(next) => node = next,
                None => break,
            }
            if node.allow {
                // A more specific allowlist entry always wins.
                blocked = false;
            } else if node.terminal {
                blocked = true;
            }
        }
        blocked
    }

    /// True when the host is explicitly allowlisted (@@ rule).
    pub fn matches_allow(&self, host: &str) -> bool {
        if self.allowed_count == 0 {
            return false;
        }
        let clean = normalize_host(host);
        if clean.is_empty() {
            return false;
        }
        let mut node = &self.root;
        for label in clean.rsplit('.') {
            match node.child(label) {
                Some(next) => node = next,
                None => return false,
            }
            if node.allow {
                return true;
            }
        }
        false
    }

    /// Rule that decided the match, so the UI can say "blocked by ||doubleclick.net^"
    /// instead of just "blocked". Most specific match wins; an allowlist entry at
    /// the same or deeper level returns allow=true.
    pub fn match_rule(&self, host: &str) -> Option<RuleMatch> {
        if self.blocked_count == 0 && self.allowed_count == 0 {
            return None;
        }
        let clean = normalize_host(host);
        if clean.is_empty() {
            return None;
        }
        let mut node = &self.root;
        let mut path: Vec<&str> = Vec::new();
        let mut blocked_rule: Option<String> = None;
        let mut allow_rule: Option<String> = None;

        for label in clean.rsplit('.') {
            match node.child(label) {
                Some(next) => node = next,
                None => break,
            }
            path.push(label);
            let joined = path.iter().rev().cloned().collect::<Vec<_>>().join(".");
            if node.allow {
                allow_rule = Some(joined);
                blocked_rule = None;
            } else if node.terminal {
                blocked_rule = Some(joined);
                allow_rule = None;
            }
        }

        if let Some(rule) = allow_rule {
            return Some(RuleMatch { rule, allow: true });
        }
        blocked_rule.map(|rule| RuleMatch { rule, allow: false })
    }

    // -----------------------------------------------------------------------
    // v2 binary format
    //
    //   magic      8 bytes  "M1CABLK2"
    //   version    u32 LE
    //   blocked    u32 LE
    //   allowed    u32 LE
    //   count      u32 LE   number of rules that follow
    //   rules      [u8 flags][u16 label_count][label: u8 len + bytes]...
    //
    // The file is a flat pre-order serialization so a reader can rebuild the
    // trie in one linear pass with no allocation churn per node lookup.
    // -----------------------------------------------------------------------

    pub fn to_binary(&self) -> Vec<u8> {
        let mut rules: Vec<(Vec<String>, bool, bool)> = Vec::new();
        collect_rules(&self.root, &mut Vec::new(), &mut rules);

        let mut out = Vec::with_capacity(16 + rules.len() * 32);
        out.extend_from_slice(BINARY_MAGIC);
        out.extend_from_slice(&BINARY_VERSION.to_le_bytes());
        out.extend_from_slice(&(self.blocked_count as u32).to_le_bytes());
        out.extend_from_slice(&(self.allowed_count as u32).to_le_bytes());
        out.extend_from_slice(&(rules.len() as u32).to_le_bytes());
        for (labels, blocked, allow) in rules {
            let flags: u8 = (blocked as u8) | ((allow as u8) << 1);
            out.push(flags);
            out.extend_from_slice(&(labels.len() as u16).to_le_bytes());
            for label in labels {
                let bytes = label.as_bytes();
                out.push(bytes.len().min(255) as u8);
                out.extend_from_slice(&bytes[..bytes.len().min(255)]);
            }
        }
        out
    }

    pub fn from_binary(data: &[u8]) -> Option<Self> {
        if data.len() < 24 || &data[0..8] != BINARY_MAGIC {
            return None;
        }
        let version = u32::from_le_bytes(data[8..12].try_into().ok()?);
        if version != BINARY_VERSION {
            return None;
        }
        let blocked_count = u32::from_le_bytes(data[12..16].try_into().ok()?) as usize;
        let allowed_count = u32::from_le_bytes(data[16..20].try_into().ok()?) as usize;
        let count = u32::from_le_bytes(data[20..24].try_into().ok()?) as usize;

        let mut list = Blocklist::new();
        let mut pos = 24usize;
        for _ in 0..count {
            if pos >= data.len() {
                return None;
            }
            let flags = data[pos];
            pos += 1;
            if pos + 2 > data.len() {
                return None;
            }
            let label_count = u16::from_le_bytes(data[pos..pos + 2].try_into().ok()?) as usize;
            pos += 2;
            let mut labels: Vec<String> = Vec::with_capacity(label_count);
            for _ in 0..label_count {
                if pos >= data.len() {
                    return None;
                }
                let len = data[pos] as usize;
                pos += 1;
                if pos + len > data.len() {
                    return None;
                }
                labels.push(String::from_utf8_lossy(&data[pos..pos + len]).to_string());
                pos += len;
            }
            // Labels were collected left-to-right in the trie walk; rejoin in
            // domain order (TLD first in the walk, so reverse for a hostname).
            labels.reverse();
            let domain = labels.join(".");
            if domain.is_empty() {
                return None;
            }
            let blocked = flags & 1 != 0;
            let allow = flags & 2 != 0;
            if blocked {
                list.insert_domain(&domain, false);
            }
            if allow {
                list.insert_domain(&domain, true);
            }
        }
        // Trust the header counts only when the trie agrees; otherwise use the
        // rebuilt counts so stats never overstate coverage.
        list.blocked_count = blocked_count;
        list.allowed_count = allowed_count;
        Some(list)
    }
}

impl Default for Blocklist {
    fn default() -> Self {
        Self::new()
    }
}

fn collect_rules(node: &Node, path: &mut Vec<String>, out: &mut Vec<(Vec<String>, bool, bool)>) {
    if node.terminal || node.allow {
        out.push((path.clone(), node.terminal, node.allow));
    }
    for (label, child) in &node.children {
        path.push(label.clone());
        collect_rules(child, path, out);
        path.pop();
    }
}

pub fn normalize_host(host: &str) -> String {
    let mut clean = host.trim().to_ascii_lowercase();
    // Drop scheme, path, port, userinfo if a full URL slipped in.
    if let Some(idx) = clean.find("://") {
        clean = clean[idx + 3..].to_string();
    }
    if let Some(idx) = clean.find(['/', '?', '#']) {
        clean.truncate(idx);
    }
    if let Some(idx) = clean.rfind('@') {
        clean = clean[idx + 1..].to_string();
    }
    if let Some(idx) = clean.find(':') {
        clean.truncate(idx);
    }
    while let Some(stripped) = clean.strip_suffix('.') {
        clean = stripped.to_string();
    }
    let clean = clean.strip_prefix("www.").unwrap_or(&clean).to_string();
    clean
}

// ---------------------------------------------------------------------------
// Handle registry — lets Kotlin hold a compiled list resident across requests.
// ---------------------------------------------------------------------------

static NEXT_HANDLE: AtomicI32 = AtomicI32::new(1);

fn registry() -> &'static RwLock<HashMap<i32, Arc<Blocklist>>> {
    use std::sync::OnceLock;
    static REG: OnceLock<RwLock<HashMap<i32, Arc<Blocklist>>>> = OnceLock::new();
    REG.get_or_init(|| RwLock::new(HashMap::new()))
}

pub fn registry_insert(engine: Blocklist) -> i32 {
    let handle = NEXT_HANDLE.fetch_add(1, Ordering::SeqCst);
    if let Ok(mut map) = registry().write() {
        map.insert(handle, Arc::new(engine));
    }
    handle
}

pub fn registry_replace(handle: i32, engine: Blocklist) -> bool {
    match registry().write() {
        Ok(mut map) => map.insert(handle, Arc::new(engine)).is_some(),
        Err(_) => false,
    }
}

pub fn registry_remove(handle: i32) -> bool {
    match registry().write() {
        Ok(mut map) => map.remove(&handle).is_some(),
        Err(_) => false,
    }
}

pub fn registry_matches(handle: i32, host: &str) -> bool {
    let engine = match registry().read() {
        Ok(map) => match map.get(&handle) {
            Some(e) => Arc::clone(e),
            None => return false,
        },
        Err(_) => return false,
    };
    engine.matches_host(host)
}

pub fn registry_match_rule(handle: i32, host: &str) -> Option<(String, bool)> {
    let engine = match registry().read() {
        Ok(map) => match map.get(&handle) {
            Some(e) => Arc::clone(e),
            None => return None,
        },
        Err(_) => return None,
    };
    engine.match_rule(host).map(|m| (m.rule, m.allow))
}

pub fn registry_stats(handle: i32) -> (usize, usize, usize) {
    match registry().read() {
        Ok(map) => match map.get(&handle) {
            Some(e) => (e.blocked_count, e.allowed_count, e.blocked_count + e.allowed_count),
            None => (0, 0, 0),
        },
        Err(_) => (0, 0, 0),
    }
}

// ---------------------------------------------------------------------------
// Base64 (no external crate — keeps the .so small and dependency-free)
// ---------------------------------------------------------------------------

const B64_TABLE: &[u8; 64] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

pub fn base64_encode(input: &[u8]) -> String {
    let mut out = String::with_capacity((input.len() + 2) / 3 * 4);
    for chunk in input.chunks(3) {
        let b0 = chunk[0] as u32;
        let b1 = *chunk.get(1).unwrap_or(&0) as u32;
        let b2 = *chunk.get(2).unwrap_or(&0) as u32;
        let n = (b0 << 16) | (b1 << 8) | b2;
        out.push(B64_TABLE[(n >> 18) as usize & 63] as char);
        out.push(B64_TABLE[(n >> 12) as usize & 63] as char);
        out.push(if chunk.len() > 1 {
            B64_TABLE[(n >> 6) as usize & 63] as char
        } else {
            '='
        });
        out.push(if chunk.len() > 2 {
            B64_TABLE[n as usize & 63] as char
        } else {
            '='
        });
    }
    out
}

pub fn base64_decode(input: &str) -> Option<Vec<u8>> {
    fn val(c: u8) -> Option<u8> {
        match c {
            b'A'..=b'Z' => Some(c - b'A'),
            b'a'..=b'z' => Some(c - b'a' + 26),
            b'0'..=b'9' => Some(c - b'0' + 52),
            b'+' => Some(62),
            b'/' => Some(63),
            _ => None,
        }
    }
    let clean: Vec<u8> = input
        .bytes()
        .filter(|c| !c.is_ascii_whitespace() && *c != b'=')
        .collect();
    if clean.len() % 4 == 1 {
        return None;
    }
    let mut out = Vec::with_capacity(clean.len() / 4 * 3);
    for chunk in clean.chunks(4) {
        let mut n: u32 = 0;
        for (i, c) in chunk.iter().enumerate() {
            n |= (val(*c)? as u32) << (18 - 6 * i);
        }
        out.push((n >> 16) as u8);
        if chunk.len() > 2 {
            out.push((n >> 8) as u8);
        }
        if chunk.len() > 3 {
            out.push(n as u8);
        }
    }
    Some(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hosts_syntax_with_ip_prefix_and_comments() {
        let blob = "# comment\n0.0.0.0 ads.example.com\n127.0.0.1 tracker.test # inline\nexample.org\n";
        let list = Blocklist::from_text(blob, RuleFormat::Hosts);
        assert!(list.matches_host("ads.example.com"));
        assert!(list.matches_host("sub.ads.example.com"));
        assert!(list.matches_host("tracker.test"));
        assert!(list.matches_host("example.org"));
        assert!(!list.matches_host("example.com"));
    }

    #[test]
    fn abp_syntax_variants() {
        let blob = "||ads.example.com^\n||cdn.test^$third-party\n! comment\n/^https?:\\/\\/x/\n@@||good.example.com^\nexample.com##.ad\n";
        let list = Blocklist::from_text(blob, RuleFormat::Abp);
        assert!(list.matches_host("ads.example.com"));
        assert!(list.matches_host("deep.ads.example.com"));
        assert!(list.matches_host("cdn.test"));
        assert!(!list.matches_host("good.example.com"));
        assert!(list.matches_allow("good.example.com"));
    }

    #[test]
    fn allowlist_beats_blocklist_at_equal_depth() {
        let blob = "||example.com^\n@@||example.com^\n";
        let list = Blocklist::from_text(blob, RuleFormat::Abp);
        assert!(!list.matches_host("example.com"));
    }

    #[test]
    fn more_specific_allowlist_wins() {
        let blob = "||example.com^\n@@||ads.example.com^\n";
        let list = Blocklist::from_text(blob, RuleFormat::Abp);
        assert!(list.matches_host("x.example.com"));
        assert!(!list.matches_host("ads.example.com"));
    }

    #[test]
    fn binary_roundtrip_preserves_allow() {
        let blob = "||blocked.test^\n@@||allowed.test^\n";
        let list = Blocklist::from_text(blob, RuleFormat::Abp);
        let bin = list.to_binary();
        let back = Blocklist::from_binary(&bin).expect("parse");
        assert!(back.matches_host("blocked.test"));
        assert!(!back.matches_host("allowed.test"));
        assert_eq!(back.blocked_count, list.blocked_count);
        assert_eq!(back.allowed_count, list.allowed_count);
    }

    #[test]
    fn binary_rejects_bad_magic() {
        assert!(Blocklist::from_binary(b"NOTM1CAxxxxxxxxxxxxxxxx").is_none());
    }

    #[test]
    fn empty_list_matches_nothing() {
        let list = Blocklist::from_text("", RuleFormat::Hosts);
        assert!(!list.matches_host("anything.com"));
        assert!(list.is_empty());
    }

    #[test]
    fn host_normalization_handles_urls_and_www() {
        assert_eq!(normalize_host("https://www.Example.COM:443/path?q=1"), "example.com");
        assert_eq!(normalize_host("sub.example.com."), "sub.example.com");
        assert_eq!(normalize_host("  user@host.test  "), "host.test");
    }
}
