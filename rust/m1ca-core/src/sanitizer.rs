// Tracking-parameter stripping.
//
// split_at/find on '?' and '#' operate on byte offsets from the same String, so
// slicing here cannot split a UTF-8 code point — both delimiters are ASCII.

const TRACKING_EXACT: &[&str] = &[
    "fbclid", "fb_action_ids", "fb_action_types", "fb_source", "fb_ref",
    "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "_ga", "_gl", "_gac",
    "msclkid", "ttclid", "igshid", "igsh", "twclid",
    "mc_cid", "mc_eid", "_hsenc", "_hsmi", "hsctatracking", "mkt_tok",
    "__s", "vero_id", "vero_conv", "oly_anon_id", "oly_enc_id",
    "yclid", "_openstat", "spm", "scm", "aff_platform", "aff_trace_key",
    "si", "feature", "ref_src", "ref_url", "ref_campaign", "trk", "trkcampaign",
    "sc_campaign", "sc_channel", "sc_content", "sc_medium", "sc_outcome", "sc_geo",
    "icid", "ncid", "sr_share", "guccounter", "guce_referrer", "guce_referrer_sig",
];

const TRACKING_PREFIXES: &[&str] = &[
    "utm_", "mtm_", "pk_", "hsa_", "ga_", "mc_", "fb_", "oly_", "vero_",
];

/// Returns (params_stripped, clean_url).
pub fn sanitize_url_rust(raw_url: &str) -> (usize, String) {
    let Some(q_idx) = raw_url.find('?') else {
        return (0, raw_url.to_string());
    };
    let (base, rest) = raw_url.split_at(q_idx);
    let after_q = &rest[1..];
    let (query, fragment) = match after_q.find('#') {
        Some(f_idx) => (&after_q[..f_idx], &after_q[f_idx..]),
        None => (after_q, ""),
    };
    if query.is_empty() {
        return (0, raw_url.to_string());
    }

    let lower_url = raw_url.to_ascii_lowercase();
    let is_twitter = lower_url.contains("://x.com/")
        || lower_url.contains(".x.com/")
        || lower_url.contains("://twitter.com/")
        || lower_url.contains(".twitter.com/");

    let mut kept: Vec<&str> = Vec::new();
    let mut stripped: usize = 0;

    for pair in query.split('&') {
        if pair.is_empty() {
            continue;
        }
        let key_raw = match pair.find('=') {
            Some(eq) => &pair[..eq],
            None => pair,
        };
        let key = key_raw.to_ascii_lowercase();
        let should_strip = if key == "s" || key == "t" {
            is_twitter
        } else {
            TRACKING_EXACT.iter().any(|&p| p == key)
                || TRACKING_PREFIXES.iter().any(|&pre| key.starts_with(pre))
        };

        if should_strip {
            stripped += 1;
        } else {
            kept.push(pair);
        }
    }

    if stripped == 0 {
        return (0, raw_url.to_string());
    }

    let mut out = String::with_capacity(raw_url.len());
    out.push_str(base);
    if !kept.is_empty() {
        out.push('?');
        out.push_str(&kept.join("&"));
    }
    out.push_str(fragment);
    (stripped, out)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn strips_known_trackers() {
        let (n, u) = sanitize_url_rust("https://a.test/p?v=1&utm_source=x&fbclid=y&keep=2");
        assert_eq!(n, 2);
        assert_eq!(u, "https://a.test/p?v=1&keep=2");
    }

    #[test]
    fn preserves_fragment() {
        let (_, u) = sanitize_url_rust("https://a.test/p?utm_source=x#sec");
        assert_eq!(u, "https://a.test/p#sec");
    }

    #[test]
    fn no_query_is_untouched() {
        let (n, u) = sanitize_url_rust("https://a.test/p");
        assert_eq!(n, 0);
        assert_eq!(u, "https://a.test/p");
    }

    #[test]
    fn twitter_share_params_only_on_twitter() {
        let (n1, _) = sanitize_url_rust("https://x.com/user/status/1?s=20&t=abc");
        assert_eq!(n1, 2);
        let (n2, u2) = sanitize_url_rust("https://a.test/p?s=1&t=2");
        assert_eq!(n2, 0);
        assert_eq!(u2, "https://a.test/p?s=1&t=2");
    }

    #[test]
    fn multibyte_path_is_preserved() {
        let (n, u) = sanitize_url_rust("https://a.test/berita/日本語?utm_source=x");
        assert_eq!(n, 1);
        assert_eq!(u, "https://a.test/berita/日本語");
    }

    #[test]
    fn empty_query_returns_original() {
        let (n, u) = sanitize_url_rust("https://a.test/p?");
        assert_eq!(n, 0);
        assert_eq!(u, "https://a.test/p?");
    }
}
