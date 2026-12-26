// Extractive summarizer + clickbait / signal-to-noise analyzer.
// Pure text scoring, no model, no allocation beyond result strings.

const CLICKBAIT_PHRASES: &[&str] = &[
    "you won't believe", "shocking", "mind-blowing", "what happens next", "secret",
    "this one trick", "doctors hate", "gone wrong", "must see", "viral", "heboh",
    "ternyata ini", "bikin kaget", "tak disangka", "nomor ", "alasan mengapa",
    "wajib tahu", "jangan lewatkan", "mengejutkan", "fakta mengejutkan",
];

const PROMO_MARKERS: &[&str] = &[
    "subscribe", "newsletter", "click here", "baca juga", "sign up", "follow us",
    "baca juga:", "advertisement", "iklan",
];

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

/// Returns (clickbait_score 5..95, signal_percent 22..98, direct_answer_sentence).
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
            let is_promo = PROMO_MARKERS.iter().any(|m| low.contains(m));
            if has_fact && !is_promo {
                dense_sentences += 1;
            }

            let overlap = title_words.iter().filter(|w| low.contains(w.as_str())).count() as i32;
            let mut ans_score = overlap * 4 + if (65..=210).contains(&s.len()) { 3 } else { 0 };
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

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn clickbait_title_scores_high() {
        let (cb, _, _) = analyze_article_rust("SHOCKING! You won't believe this!", "");
        assert!(cb >= 50);
    }

    #[test]
    fn plain_title_scores_low() {
        let (cb, _, _) = analyze_article_rust("Rust 1.83 release notes", "");
        assert!(cb < 20);
    }

    #[test]
    fn promo_sentences_are_excluded_from_signal() {
        let body = "Please subscribe to our newsletter for more updates on everything.";
        let (_, sig, _) = analyze_article_rust("News", body);
        assert!(sig <= 50);
    }

    #[test]
    fn direct_answer_prefers_factual_sentence() {
        let body = "The release ships 78% faster startup on Android devices compared to the prior build.";
        let (_, _, ans) = analyze_article_rust("Rust faster startup", body);
        assert!(ans.contains("78%"));
    }

    #[test]
    fn summarize_dedupes_and_caps() {
        let text = "This is a moderately long sentence that should score as a summary candidate. \
                    This is a moderately long sentence that should score as a summary candidate. \
                    Another distinct sentence with 42 numbers and a colon: here.";
        let bullets = summarize_text_rust(text, 2);
        assert!(bullets.len() <= 2);
        assert_eq!(bullets.len(), bullets.iter().collect::<std::collections::HashSet<_>>().len());
    }

    #[test]
    fn empty_body_returns_default_answer() {
        let (_, sig, ans) = analyze_article_rust("Title", "");
        assert_eq!(sig, 50);
        assert!(ans.starts_with("Open an article"));
    }
}
