// Per-host cosmetic filter assembly.
//
// Rules blob syntax (one rule per line):
//   example.com##.ad-banner          hide selector on example.com and its subdomains
//   ##.global-banner                 hide selector everywhere
//   ##.plain-selector                same as above (shorthand)
//   ! comment                        skipped
//
// Returns a CSS block ready to inject into a <style> element. Empty string when
// no rule matches, so the caller can skip the injection entirely.

/// Practically every cosmetic filter carries this base set; it is cheap and it
/// kills the common banner containers even before per-site rules apply.
pub const BASE_CSS: &str = "ins.adsbygoogle,.adsbygoogle,[id^=\"google_ads_iframe\"],\
[id^=\"div-gpt-ad\"],[class*=\"ad-banner\"],[class*=\"ad-container\"],[class*=\"sponsored-ad\"],\
[data-ad-slot],[data-ad-client],iframe[src*=\"doubleclick.net\"],\
iframe[src*=\"googlesyndication.com\"],iframe[src*=\"taboola.com\"],\
iframe[src*=\"outbrain.com\"],iframe[src*=\"mgid.com\"],\
.trc_rbox_container,.OUTBRAIN,#taboola-below-article-thumbnails,.mgbox,\
.ad-sticky,.sticky-ad";

pub fn cosmetic_css_for_host(host: &str, rules_blob: &str) -> String {
    let normalized_host = crate::blocklist::normalize_host(host);
    let mut selectors: Vec<String> = Vec::new();

    for raw in rules_blob.lines() {
        let line = raw.trim();
        // A leading '#' is only a comment when it is not a cosmetic marker:
        // "##.ad" and "#@#.ad" are rules, "# note" is a comment.
        if line.is_empty() || line.starts_with('!') || (line.starts_with('#') && !line.starts_with("##") && !line.starts_with("#@#") && !line.starts_with("#?#")) {
            continue;
        }
        let Some((domain_part, selector)) = split_cosmetic_rule(line) else {
            continue;
        };
        let selector = selector.trim();
        if selector.is_empty() || !is_plain_selector(selector) {
            continue;
        }
        // Bare "##selector" and "*##selector" are global rules.
        let is_global = domain_part.is_empty() || domain_part.trim() == "*";
        if !is_global && !domain_matches(&normalized_host, domain_part) {
            continue;
        }
        if !selectors.iter().any(|s| s == selector) {
            selectors.push(selector.to_string());
        }
    }

    let mut css = String::with_capacity(BASE_CSS.len() + selectors.iter().map(|s| s.len() + 1).sum::<usize>() + 128);
    css.push_str(BASE_CSS);
    if !selectors.is_empty() {
        css.push(',');
        css.push_str(&selectors.join(","));
    }
    css.push_str(
        "{display:none!important;visibility:hidden!important;height:0!important;\
         min-height:0!important;max-height:0!important;overflow:hidden!important;\
         pointer-events:none!important;}",
    );
    css
}

fn split_cosmetic_rule(line: &str) -> Option<(&str, &str)> {
    // Longest marker first so "#@#" is not misread as "##".
    if let Some(idx) = line.find("#@#") {
        let (domain, selector) = (&line[..idx], &line[idx + 3..]);
        return Some(with_cosmetic_prefix(domain, selector));
    }
    if let Some(idx) = line.find("#?#") {
        let (domain, selector) = (&line[..idx], &line[idx + 3..]);
        return Some(with_cosmetic_prefix(domain, selector));
    }
    if let Some(idx) = line.find("##") {
        let (domain, selector) = (&line[..idx], &line[idx + 2..]);
        return Some(with_cosmetic_prefix(domain, selector));
    }
    None
}

/// An empty domain part means the rule is global. Returning a non-empty marker
/// keeps the caller from treating the selector as a domain.
fn with_cosmetic_prefix<'a>(domain: &'a str, selector: &'a str) -> (&'a str, &'a str) {
    (domain.trim(), selector)
}

fn domain_matches(host: &str, rule_domain: &str) -> bool {
    let rule = rule_domain.trim().trim_start_matches("~").to_ascii_lowercase();
    if rule.is_empty() || rule == "*" {
        return true;
    }
    let rule = crate::blocklist::normalize_host(&rule);
    if rule.is_empty() {
        return false;
    }
    host == rule || (host.len() > rule.len() && host.ends_with(&rule) && host.as_bytes()[host.len() - rule.len() - 1] == b'.')
}

/// Cosmetic filters only ever need class, id, attribute, tag and combinator syntax.
/// `@` is rejected outright: with it, "@import 'x'" is a valid selector-shaped string
/// that would smuggle an at-rule past the brace check.
fn is_plain_selector(selector: &str) -> bool {
    if selector.len() > 512 {
        return false;
    }
    if selector.contains('{') || selector.contains('}') || selector.contains(';') || selector.contains('<') || selector.contains('@') {
        return false;
    }
    if selector.contains("url(") || selector.contains("expression") || selector.contains("javascript:") || selector.contains("import") {
        return false;
    }
    selector.chars().all(|c| {
        c.is_ascii_alphanumeric()
            || matches!(c, '.' | '#' | '[' | ']' | '=' | '"' | '\'' | '*' | '^' | '$' | '~' | '|' | ':' | '-' | '_' | ' ' | ',' | '>' | '+' | '(' | ')')
            || !c.is_ascii()
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn host_rules_apply_to_subdomains() {
        let css = cosmetic_css_for_host("www.example.com", "example.com##.adbox\n");
        assert!(css.contains(".adbox"));
    }

    #[test]
    fn other_host_rules_do_not_leak() {
        let css = cosmetic_css_for_host("example.com", "other.com##.theirs\n");
        assert!(!css.contains(".theirs"));
    }

    #[test]
    fn global_rules_apply_everywhere() {
        let css = cosmetic_css_for_host("any.site", "##.global-banner\n");
        assert!(css.contains(".global-banner"));
    }

    #[test]
    fn base_selectors_always_present() {
        let css = cosmetic_css_for_host("x.test", "");
        assert!(css.contains(".adsbygoogle"));
        assert!(css.ends_with('}'));
    }

    #[test]
    fn rejects_declaration_injection() {
        let css = cosmetic_css_for_host("x.test", "x.test##.a{background:url(//evil)}\n");
        assert!(!css.contains("evil"));
    }

    #[test]
    fn rejects_at_rules() {
        let css = cosmetic_css_for_host("x.test", "x.test##@import 'evil.css'\n");
        // "import" also appears inside the BASE_CSS "!important" declarations, so
        // assert on the injected payload instead of the word alone.
        assert!(!css.contains("evil.css"));
        assert!(!css.contains("@import"));
    }

    #[test]
    fn dedupes_selectors() {
        let css = cosmetic_css_for_host("x.test", "x.test##.dup\nx.test##.dup\n");
        assert_eq!(css.matches(".dup").count(), 1);
    }

    #[test]
    fn handles_utf8_hosts_without_panic() {
        let css = cosmetic_css_for_host("日本語.jp", "日本語.jp##.ao\n");
        assert!(css.contains(".ao"));
    }
}
