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

const CLICKBAIT_PHRASES: &[&str] = &[
    "you won't believe", "shocking", "mind-blowing", "what happens next", "secret",
    "this one trick", "doctors hate", "gone wrong", "must see", "viral", "heboh",
    "ternyata ini", "bikin kaget", "tak disangka", "nomor ", "alasan mengapa",
    "wajib tahu", "jangan lewatkan", "mengejutkan", "fakta mengejutkan",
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

/// Anti-Clickbait & Signal-to-Noise Analyzer running natively in Rust.
/// Returns (clickbait_score 0..100, signal_percent 20..98, direct_answer_sentence).
pub fn analyze_article_rust(title: &str, body: &str) -> (i32, i32, String) {
    let lower_title = title.to_ascii_lowercase();
    let mut cb_score: i32 = 8;

    for phrase in CLICKBAIT_PHRASES {
        if lower_title.contains(phrase) {
            cb_score += 24;
        }
    }
    let excl = title.chars().filter(|&c| c == '!' || c == '?').count() as i32;
    cb_score += (excl * 12).min(24);

    let alpha_chars: Vec<char> = title.chars().filter(|c| c.is_alphabetic()).collect();
    if alpha_chars.len() > 8 {
        let upper_ratio = alpha_chars.iter().filter(|c| c.is_uppercase()).count() * 100 / alpha_chars.len();
        if upper_ratio > 55 {
            cb_score += 18;
        }
    }
    cb_score = cb_score.clamp(5, 95);

    // Measure informative sentences vs filler & pick highest-overlap direct answer sentence
    let title_words: Vec<String> = lower_title
        .split(|c: char| !c.is_alphanumeric())
        .filter(|w| w.len() >= 4)
        .map(|w| w.to_string())
        .collect();

    let mut total_sentences = 0usize;
    let mut dense_sentences = 0usize;
    let mut best_answer = String::new();
    let mut best_score = -1i32;

    for line in body.lines() {
        for raw in line.split(|c| c == '.' || c == '!' || c == '?') {
            let s = raw.trim();
            if s.len() < 35 {
                continue;
            }
            total_sentences += 1;
            let low = s.to_ascii_lowercase();
            let has_fact = s.bytes().any(|b| b.is_ascii_digit()) || s.len() >= 70;
            let is_promo = low.contains("subscribe") || low.contains("newsletter") || low.contains("click here") || low.contains("baca juga");
            if has_fact && !is_promo {
                dense_sentences += 1;
            }

            let overlap = title_words.iter().filter(|w| low.contains(w.as_str())).count() as i32;
            let mut ans_score = overlap * 4 + if s.len() >= 65 && s.len() <= 210 { 3 } else { 0 };
            if s.bytes().any(|b| b.is_ascii_digit()) {
                ans_score += 2;
            }
            if is_promo {
                ans_score -= 6;
            }
            if ans_score > best_score {
                best_score = ans_score;
                best_answer = format!("{}.", s.chars().take(220).collect::<String>());
            }
        }
    }

    let signal_pct = if total_sentences == 0 {
        50
    } else {
        ((dense_sentences * 100 / total_sentences) as i32).clamp(22, 98)
    };

    if best_answer.is_empty() {
        best_answer = "Open an article in Explore to extract its direct signal answer.".to_string();
    }

    (cb_score, signal_pct, best_answer)
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeCoreInfo(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("m1ca-core 1.0 (Rust Native)")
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
    if is_domain_matched(&host_str, &list_str) { JNI_TRUE } else { JNI_FALSE }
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
    env.new_string(format!("{}|{}", count, clean))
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
    let bullets = summarize_text_rust(&text_str, max_bullets.clamp(1, 10) as usize).join("\n");
    env.new_string(bullets)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeAnalyzeArticle(
    mut env: JNIEnv,
    _class: JClass,
    title: JString,
    body: JString,
) -> jstring {
    let title_str: String = match env.get_string(&title) {
        Ok(s) => s.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let body_str: String = match env.get_string(&body) {
        Ok(s) => s.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let (cb, sig, answer) = analyze_article_rust(&title_str, &body_str);
    let safe_ans = answer.replace('\n', " ");
    env.new_string(format!("{}|{}|{}", cb, sig, safe_ans))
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
        assert!(!is_domain_matched("google.com", rules));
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
            "New benchmark results show the open 8B model achieves 78% accuracy on mobile devices while using 4GB RAM."
        );
        assert!(cb >= 50);
        assert!(sig >= 70);
        assert!(ans.contains("78%"));
    }
}
