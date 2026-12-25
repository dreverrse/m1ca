use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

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

pub fn is_domain_matched(host: &str, blocklist_blob: &str) -> bool {
    let clean_host = host.trim().to_ascii_lowercase();
    if clean_host.is_empty() {
        return false;
    }
    for raw in blocklist_blob.lines() {
        let rule = raw.trim();
        if rule.is_empty() || rule.starts_with('#') {
            continue;
        }
        if clean_host == rule {
            return true;
        }
        if clean_host.len() > rule.len()
            && clean_host.ends_with(rule)
            && clean_host.as_bytes()[clean_host.len() - rule.len() - 1] == b'.'
        {
            return true;
        }
    }
    false
}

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

pub fn summarize_text_rust(raw_text: &str, max_bullets: usize) -> Vec<String> {
    let mut scored: Vec<(i32, String)> = Vec::new();
    for line in raw_text.lines() {
        for raw_sentence in line.split(|c| c == '.' || c == '!' || c == '?') {
            let s = raw_sentence.trim();
            if s.len() < 48 || s.len() > 240 {
                continue;
            }
            let mut score: i32 = 1;
            if (75..=175).contains(&s.len()) {
                score += 4;
            }
            if s.bytes().any(|b| b.is_ascii_digit()) {
                score += 2;
            }
            if s.contains(':') || s.contains('%') {
                score += 2;
            }
            let formatted = format!("{}.", s);
            if !scored.iter().any(|(_, existing)| existing == &formatted) {
                scored.push((score, formatted));
            }
        }
    }
    scored.sort_by(|a, b| b.0.cmp(&a.0));
    scored.into_iter().take(max_bullets).map(|(_, s)| s).collect()
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeCoreInfo(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("m1ca-core 1.0 (Rust Native Engine)")
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeMatchBlockedDomain(
    mut env: JNIEnv,
    _class: JClass,
    host: JString,
    blocklist: JString,
) -> jboolean {
    let host_str: String = match env.get_string(&host) {
        Ok(s) => s.into(),
        Err(_) => return JNI_FALSE,
    };
    let list_str: String = match env.get_string(&blocklist) {
        Ok(s) => s.into(),
        Err(_) => return JNI_FALSE,
    };
    if is_domain_matched(&host_str, &list_str) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeSanitizeUrl(
    mut env: JNIEnv,
    _class: JClass,
    raw_url: JString,
) -> jstring {
    let url_str: String = match env.get_string(&raw_url) {
        Ok(s) => s.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let (count, clean) = sanitize_url_rust(&url_str);
    let encoded = format!("{}|{}", count, clean);
    env.new_string(encoded)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeSummarizeText(
    mut env: JNIEnv,
    _class: JClass,
    raw_text: JString,
    max_bullets: jint,
) -> jstring {
    let text_str: String = match env.get_string(&raw_text) {
        Ok(s) => s.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let limit = max_bullets.clamp(1, 10) as usize;
    let bullets = summarize_text_rust(&text_str, limit).join("\n");
    env.new_string(bullets)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_domain_matching() {
        let rules = "# test\ndoubleclick.net\ntaboola.com\n";
        assert!(is_domain_matched("ad.g.doubleclick.net", rules));
        assert!(is_domain_matched("taboola.com", rules));
        assert!(!is_domain_matched("notdoubleclick.net", rules));
        assert!(!is_domain_matched("google.com", rules));
    }

    #[test]
    fn test_url_sanitizer() {
        let (c, u) = sanitize_url_rust("https://www.youtube.com/watch?v=123&t=40s&si=abc&utm_source=x");
        assert_eq!(c, 2);
        assert_eq!(u, "https://www.youtube.com/watch?v=123&t=40s");

        let (c2, u2) = sanitize_url_rust("https://x.com/u/status/9?s=20&t=xyz");
        assert_eq!(c2, 2);
        assert_eq!(u2, "https://x.com/u/status/9");
    }

    #[test]
    fn test_summarize_text() {
        let text = "m1ca uses a native Rust core that blocks over 300 tracking domains in microseconds. HTTPS-Only upgrades ensure every web session remains encrypted end to end on mobile networks.";
        let res = summarize_text_rust(text, 3);
        assert_eq!(res.len(), 2);
    }
}
