// JNI surface for com.m1ca.browser.nativecore.M1caRustCore.
// Compiled only with --features jni-bridge, which is how CI builds the .so.
// All logic lives in the modules; this file is marshalling only.

use crate::blocklist::{self, Blocklist, RuleFormat};
use crate::cosmetic::cosmetic_css_for_host;
use crate::feed::parse_feed_rust;
use crate::html::{extract_readable_rust, extract_resource_urls};
use crate::sanitizer::sanitize_url_rust;
use crate::summarize::{analyze_article_rust, summarize_text_rust};

use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

fn take_string(env: &mut JNIEnv, s: &JString) -> Option<String> {
    env.get_string(s).ok().map(|v| v.into())
}

fn new_jstring(env: &mut JNIEnv, value: String) -> jstring {
    match env.new_string(value) {
        Ok(s) => s.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

fn take_format(env: &mut JNIEnv, s: &JString) -> RuleFormat {
    let raw = take_string(env, s).unwrap_or_default();
    RuleFormat::from_name(&raw)
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeCoreInfo(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    new_jstring(
        &mut env,
        format!("m1ca-core {} (Rust Native)", env!("CARGO_PKG_VERSION")),
    )
}

/// Legacy one-shot matcher. The hot path holds a resident handle instead.
#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeMatchBlockedDomain(
    mut env: JNIEnv,
    _class: JClass,
    host: JString,
    blocklist: JString,
) -> jboolean {
    let host_str = match take_string(&mut env, &host) {
        Some(v) => v,
        None => return JNI_FALSE,
    };
    let list_str = match take_string(&mut env, &blocklist) {
        Some(v) => v,
        None => return JNI_FALSE,
    };
    let engine = Blocklist::from_text(&list_str, RuleFormat::Hosts);
    if engine.matches_host(&host_str) {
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
    let url_str = match take_string(&mut env, &raw_url) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    let (count, clean) = sanitize_url_rust(&url_str);
    new_jstring(&mut env, format!("{}|{}", count, clean))
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeSummarizeText(
    mut env: JNIEnv,
    _class: JClass,
    raw_text: JString,
    max_bullets: jint,
) -> jstring {
    let text_str = match take_string(&mut env, &raw_text) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    let bullets = summarize_text_rust(&text_str, max_bullets.clamp(1, 10) as usize).join("\n");
    new_jstring(&mut env, bullets)
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeAnalyzeArticle(
    mut env: JNIEnv,
    _class: JClass,
    title: JString,
    body: JString,
) -> jstring {
    let title_str = match take_string(&mut env, &title) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    let body_str = match take_string(&mut env, &body) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    let (cb, sig, answer) = analyze_article_rust(&title_str, &body_str);
    let safe_ans = answer.replace('\n', " ");
    new_jstring(&mut env, format!("{}|{}|{}", cb, sig, safe_ans))
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeExtractReadable(
    mut env: JNIEnv,
    _class: JClass,
    raw_html: JString,
    max_chars: jint,
) -> jstring {
    let html = match take_string(&mut env, &raw_html) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    let text = extract_readable_rust(&html, max_chars.clamp(0, 4_000_000) as usize);
    new_jstring(&mut env, text)
}

/// Emits one line per item: "title\tlink\tsummary".
#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeParseFeed(
    mut env: JNIEnv,
    _class: JClass,
    xml: JString,
    max_items: jint,
) -> jstring {
    let raw = match take_string(&mut env, &xml) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    let items = parse_feed_rust(&raw, max_items.clamp(0, 200) as usize);
    let mut out = String::with_capacity(items.len() * 160);
    for (title, link, summary) in items {
        out.push_str(&title.replace(['\t', '\n', '\r'], " "));
        out.push('\t');
        out.push_str(&link);
        out.push('\t');
        out.push_str(&summary.replace(['\t', '\n', '\r'], " "));
        out.push('\n');
    }
    new_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeCosmeticCss(
    mut env: JNIEnv,
    _class: JClass,
    host: JString,
    rules_blob: JString,
) -> jstring {
    let host_str = match take_string(&mut env, &host) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    let rules = match take_string(&mut env, &rules_blob) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    new_jstring(&mut env, cosmetic_css_for_host(&host_str, &rules))
}

// --- resident blocklist handle ---------------------------------------------

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeBlocklistCreate(
    mut env: JNIEnv,
    _class: JClass,
    rules_blob: JString,
    format: JString,
) -> jint {
    let blob = match take_string(&mut env, &rules_blob) {
        Some(v) => v,
        None => return 0,
    };
    let fmt = take_format(&mut env, &format);
    blocklist::registry_insert(Blocklist::from_text(&blob, fmt))
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeBlocklistReplace(
    mut env: JNIEnv,
    _class: JClass,
    handle: jint,
    rules_blob: JString,
    format: JString,
) -> jboolean {
    let blob = match take_string(&mut env, &rules_blob) {
        Some(v) => v,
        None => return JNI_FALSE,
    };
    let fmt = take_format(&mut env, &format);
    if blocklist::registry_replace(handle, Blocklist::from_text(&blob, fmt)) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeBlocklistRelease(
    _env: JNIEnv,
    _class: JClass,
    handle: jint,
) -> jboolean {
    if blocklist::registry_remove(handle) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeBlocklistMatches(
    mut env: JNIEnv,
    _class: JClass,
    handle: jint,
    host: JString,
) -> jboolean {
    let host_str = match take_string(&mut env, &host) {
        Some(v) => v,
        None => return JNI_FALSE,
    };
    if blocklist::registry_matches(handle, &host_str) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeBlocklistStats(
    mut env: JNIEnv,
    _class: JClass,
    handle: jint,
) -> jstring {
    let (blocked, allowed, total) = blocklist::registry_stats(handle);
    new_jstring(&mut env, format!("{}|{}|{}", blocked, allowed, total))
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeBlocklistToBinary(
    mut env: JNIEnv,
    _class: JClass,
    rules_blob: JString,
    format: JString,
) -> jstring {
    let blob = match take_string(&mut env, &rules_blob) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    let fmt = take_format(&mut env, &format);
    let bin = Blocklist::from_text(&blob, fmt).to_binary();
    new_jstring(&mut env, blocklist::base64_encode(&bin))
}

#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeBlocklistFromBinary(
    mut env: JNIEnv,
    _class: JClass,
    base64_bin: JString,
) -> jint {
    let raw = match take_string(&mut env, &base64_bin) {
        Some(v) => v,
        None => return 0,
    };
    match blocklist::base64_decode(&raw).and_then(|b| Blocklist::from_binary(&b)) {
        Some(engine) => blocklist::registry_insert(engine),
        None => 0,
    }
}

/// "block|rule" or "allow|rule", empty string when nothing matched.
#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeBlocklistMatchRule(
    mut env: JNIEnv,
    _class: JClass,
    handle: jint,
    host: JString,
) -> jstring {
    let host_str = match take_string(&mut env, &host) {
        Some(v) => v,
        None => return new_jstring(&mut env, String::new()),
    };
    match blocklist::registry_match_rule(handle, &host_str) {
        Some((rule, allow)) => new_jstring(
            &mut env,
            format!("{}|{}", if allow { "allow" } else { "block" }, rule),
        ),
        None => new_jstring(&mut env, String::new()),
    }
}

/// Newline-separated resource URLs referenced by an HTML document.
#[no_mangle]
pub extern "system" fn Java_com_m1ca_browser_nativecore_M1caRustCore_nativeExtractResourceUrls(
    mut env: JNIEnv,
    _class: JClass,
    raw_html: JString,
) -> jstring {
    let html = match take_string(&mut env, &raw_html) {
        Some(v) => v,
        None => return std::ptr::null_mut(),
    };
    new_jstring(&mut env, extract_resource_urls(&html).join("\n"))
}
