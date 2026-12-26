// m1ca-core — Rust native engine for the m1ca Android browser.
// Rust 2021. The JNI surface lives behind the `jni-bridge` feature so the pure
// logic in the modules below can be built and tested on any host toolchain.
//
// Modules:
//   blocklist  — reverse-label trie, ABP/hosts parser, v2 binary format, handle registry
//   sanitizer  — tracking-parameter stripping
//   summarize  — extractive summarizer + clickbait/signal analyzer
//   html       — tag-stripping readable-text extractor (replaces Kotlin regex)
//   feed       — RSS 2.0 / Atom parser (replaces DocumentBuilderFactory)
//   cosmetic   — per-host cosmetic CSS assembled from filter rules

pub mod blocklist;
pub mod cosmetic;
pub mod feed;
pub mod html;
pub mod sanitizer;
pub mod summarize;

pub use blocklist::{Blocklist, RuleFormat};
pub use cosmetic::cosmetic_css_for_host;
pub use feed::parse_feed_rust;
pub use html::{extract_readable_rust, extract_resource_urls};
pub use sanitizer::sanitize_url_rust;
pub use summarize::{analyze_article_rust, summarize_text_rust};

#[cfg(feature = "jni-bridge")]
mod jni_api;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_domain_matching() {
        let rules = "# test\ndoubleclick.net\ntaboola.com\n";
        let engine = Blocklist::from_text(rules, RuleFormat::Hosts);
        assert!(engine.matches_host("ad.g.doubleclick.net"));
        assert!(!engine.matches_host("google.com"));
    }

    #[test]
    fn test_url_sanitizer() {
        let (c, u) = sanitize_url_rust("https://www.youtube.com/watch?v=123&t=40s&si=abc&utm_source=x");
        assert_eq!(c, 2);
        assert_eq!(u, "https://www.youtube.com/watch?v=123&t=40s");
    }

    #[test]
    fn test_clickbait_analyzer() {
        let (cb, sig, ans) = analyze_article_rust(
            "SHOCKING! You won't believe this AI benchmark!",
            "New benchmark results show the open 8B model achieves 78% accuracy on mobile devices while using 4GB RAM.",
        );
        assert!(cb >= 50);
        assert!(sig >= 70);
        assert!(ans.contains("78%"));
    }

    #[test]
    fn abp_allowlist_wins() {
        let blob = "||doubleclick.net^\n@@||ads.example.com^\n";
        let engine = Blocklist::from_text(blob, RuleFormat::Abp);
        assert!(engine.matches_host("ad.g.doubleclick.net"));
        assert!(!engine.matches_host("ads.example.com"));
    }

    #[test]
    fn binary_roundtrip() {
        let engine = Blocklist::from_text("doubleclick.net\ntaboola.com\n", RuleFormat::Hosts);
        let bin = engine.to_binary();
        let restored = Blocklist::from_binary(&bin).expect("binary parse");
        assert!(restored.matches_host("x.doubleclick.net"));
        assert!(restored.matches_host("taboola.com"));
        assert!(!restored.matches_host("example.com"));
    }

    #[test]
    fn base64_roundtrip() {
        let data: &[u8] = b"m1ca-core-blocklist-v2\x00\x01\x02binary";
        assert_eq!(
            blocklist::base64_decode(&blocklist::base64_encode(data)).unwrap(),
            data.to_vec()
        );
    }

    #[test]
    fn html_extract() {
        let html = "<div><h1>Title</h1><p>Body   text\n here.</p><script>evil()</script></div>";
        let text = extract_readable_rust(html, 200);
        assert!(text.contains("Title"));
        assert!(text.contains("Body text here."));
        assert!(!text.contains("evil"));
    }

    #[test]
    fn feed_parse_rss() {
        let xml = "<rss><channel><item><title>Local AI</title><link>https://e.com/a</link><description>Fast <b>on-device</b>.</description></item></channel></rss>";
        let items = parse_feed_rust(xml, 5);
        assert_eq!(items.len(), 1);
        assert_eq!(items[0].0, "Local AI");
        assert_eq!(items[0].1, "https://e.com/a");
        assert!(items[0].2.contains("on-device"));
    }

    #[test]
    fn feed_rejects_doctype() {
        let xml = "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><rss><channel><item><title>t</title><link>https://e.com</link></item></channel></rss>";
        assert!(parse_feed_rust(xml, 5).is_empty());
    }

    #[test]
    fn cosmetic_css() {
        let rules = "example.com##.ad-banner\nexample.com##.sponsor\nother.com##.x\n";
        let css = cosmetic_css_for_host("www.example.com", rules);
        assert!(css.contains(".ad-banner"));
        assert!(css.contains(".sponsor"));
        assert!(!css.contains(".x"));
    }

    #[test]
    fn match_rule_reports_which_rule_fired() {
        let engine = Blocklist::from_text("||doubleclick.net^\n||ads.example.org^\n", RuleFormat::Abp);
        let m = engine.match_rule("ad.g.doubleclick.net").expect("should match");
        assert_eq!(m.rule, "doubleclick.net");
        assert!(!m.allow);
        assert!(engine.match_rule("google.com").is_none());
    }

    #[test]
    fn match_rule_reports_allowlist() {
        let engine = Blocklist::from_text("||example.com^\n@@||good.example.com^\n", RuleFormat::Abp);
        let m = engine.match_rule("good.example.com").expect("allowlisted");
        assert!(m.allow);
        assert_eq!(m.rule, "good.example.com");
    }

    #[test]
    fn extract_resource_urls_finds_assets() {
        let html = r##"<html><head><link rel="stylesheet" href="https://a.test/x.css">
            <script src="https://a.test/x.js"></script></head>
            <body><img src="https://ads.test/pixel.gif" data-src="https://a.test/lazy.jpg">
            <a href="#top">anchor</a><a href="javascript:void(0)">js</a></body></html>"##;
        let urls = extract_resource_urls(html);
        assert!(urls.iter().any(|u| u == "https://a.test/x.css"));
        assert!(urls.iter().any(|u| u == "https://a.test/x.js"));
        assert!(urls.iter().any(|u| u == "https://ads.test/pixel.gif"));
        assert!(urls.iter().any(|u| u == "https://a.test/lazy.jpg"));
        assert!(!urls.iter().any(|u| u.starts_with('#')));
        assert!(!urls.iter().any(|u| u.starts_with("javascript:")));
    }
}
