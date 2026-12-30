package com.bookstore.service;

import com.bookstore.dao.BookJdbcDao;
import com.bookstore.dao.CouponJdbcDao;
import com.bookstore.model.Book;
import com.bookstore.model.Coupon;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Simple, beginner-friendly AI Shopping Assistant for BookStore.
 * Uses NLP tokenization + Cosine Similarity + Min-Heap Top-K matching over live MySQL catalog.
 * Designed for fast sub-10ms local responses with zero external failure points.
 */
@Service
public class AiAssistantService {

    private static final Set<String> STOP_WORDS = Set.of(
        "a", "an", "the", "is", "are", "for", "of", "to", "in", "on", "with",
        "and", "or", "me", "my", "i", "please", "can", "you", "show", "give",
        "suggest", "recommend", "find", "book", "books", "want", "looking", "need",
        "under", "below", "less", "than", "above", "rs", "inr", "price", "cost", "about"
    );

    private static final Pattern BUDGET_PATTERN = Pattern.compile("(?:under|below|less than|within|max|rs\\.?|₹)\\s*(\\d{2,5})", Pattern.CASE_INSENSITIVE);

    private final BookJdbcDao bookJdbcDao;
    private final CouponJdbcDao couponJdbcDao;

    public AiAssistantService(BookJdbcDao bookJdbcDao, CouponJdbcDao couponJdbcDao) {
        this.bookJdbcDao = bookJdbcDao;
        this.couponJdbcDao = couponJdbcDao;
    }

    public Map<String, Object> chat(String rawMessage) {
        long startNs = System.nanoTime();
        String msg = rawMessage != null ? rawMessage.trim() : "";
        String lower = msg.toLowerCase();

        Map<String, Object> response = new LinkedHashMap<>();
        if (msg.isEmpty()) {
            response.put("intent", "GREETING");
            response.put("reply", "Hi! Ask me for book suggestions (e.g., \"self-help under 400\" or \"books like Atomic Habits\"), active coupons, or shipping details.");
            response.put("books", List.of());
            response.put("latencyMs", 0L);
            return response;
        }

        // 1. Handle store support intents (Coupons, Shipping, Returns, Payment)
        if (containsAny(lower, "coupon", "discount", "promo", "offer", "code")) {
            List<Coupon> coupons = couponJdbcDao.findAllActiveValid();
            StringBuilder sb = new StringBuilder("Here are our currently active promo codes:\n");
            for (Coupon c : coupons) {
                sb.append("• ").append(c.getCode()).append(" — ").append(c.getDescription()).append("\n");
            }
            if (coupons.isEmpty()) sb.append("No active coupons right now.");
            response.put("intent", "COUPON_SUPPORT");
            response.put("reply", sb.toString().trim());
            response.put("books", List.of());
            response.put("latencyMs", elapsedMs(startNs));
            return response;
        }

        if (containsAny(lower, "ship", "delivery", "free delivery", "dispatch")) {
            response.put("intent", "SHIPPING_SUPPORT");
            response.put("reply", "Shipping is FREE on orders ₹499 and above (₹49 flat charge below ₹499). Estimated delivery is 3–5 business days across India.");
            response.put("books", List.of());
            response.put("latencyMs", elapsedMs(startNs));
            return response;
        }

        if (containsAny(lower, "return", "refund", "cancel")) {
            response.put("intent", "RETURN_SUPPORT");
            response.put("reply", "Orders can be cancelled directly from 'My Orders' before they ship (stock is restored immediately), and delivered books have a 7-day easy return policy.");
            response.put("books", List.of());
            response.put("latencyMs", elapsedMs(startNs));
            return response;
        }

        // 2. Book Recommendation Intent using Cosine Similarity + Budget Filter
        BigDecimal maxBudget = extractBudget(lower);
        List<Book> catalog = bookJdbcDao.findAllActiveSummary();
        Map<String, Integer> queryVec = toTermFrequency(lower);

        record ScoredBook(Book book, double score) {}
        PriorityQueue<ScoredBook> topHeap = new PriorityQueue<>(4, Comparator.comparingDouble(ScoredBook::score));

        for (Book b : catalog) {
            if (maxBudget != null && b.getEffectivePrice().compareTo(maxBudget) > 0) {
                continue;
            }
            String docText = String.join(" ",
                    safe(b.getTitle()), safe(b.getAuthor()), safe(b.getGenre()), safe(b.getDescription()));
            double sim = cosineSimilarity(queryVec, toTermFrequency(docText.toLowerCase()));
            double popularityBoost = (b.getRating() != null ? b.getRating() : 0.0) * 0.05
                    + (Boolean.TRUE.equals(b.getBestSeller()) ? 0.04 : 0.0);
            double totalScore = sim + popularityBoost;

            // Keep matches if tokens matched OR user asked generically for top/cheap books
            if (queryVec.isEmpty() || sim > 0 || containsAny(lower, "best", "top", "popular", "cheap", "budget")) {
                topHeap.offer(new ScoredBook(b, totalScore));
                if (topHeap.size() > 3) topHeap.poll();
            }
        }

        List<ScoredBook> ranked = new ArrayList<>(topHeap);
        ranked.sort((a, b) -> Double.compare(b.score(), a.score()));

        List<Book> matched = ranked.stream().map(ScoredBook::book).toList();
        if (matched.isEmpty()) {
            matched = catalog.stream().limit(3).toList();
            response.put("intent", "FALLBACK_POPULAR");
            response.put("reply", maxBudget != null
                    ? "I didn't find exact matches under ₹" + maxBudget + ", so here are our top popular reads instead:"
                    : "I couldn't find an exact topic match, but here are 3 customer favorites you might enjoy:");
        } else {
            response.put("intent", "AI_BOOK_RECOMMENDATION");
            response.put("reply", maxBudget != null
                    ? "Here are the best matching books under ₹" + maxBudget + ":"
                    : "Based on your interest, here are my top recommendations:");
        }
        response.put("books", matched);
        response.put("latencyMs", elapsedMs(startNs));
        return response;
    }

    private BigDecimal extractBudget(String text) {
        Matcher m = BUDGET_PATTERN.matcher(text);
        if (m.find()) {
            return new BigDecimal(m.group(1));
        }
        return null;
    }

    private Map<String, Integer> toTermFrequency(String text) {
        Map<String, Integer> freq = new HashMap<>();
        for (String token : text.split("[^a-z0-9]+")) {
            if (token.length() >= 2 && !STOP_WORDS.contains(token)) {
                freq.merge(token, 1, Integer::sum);
            }
        }
        return freq;
    }

    private double cosineSimilarity(Map<String, Integer> a, Map<String, Integer> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (int val : a.values()) normA += val * val;
        for (int val : b.values()) normB += val * val;
        for (Map.Entry<String, Integer> e : a.entrySet()) {
            Integer bVal = b.get(e.getKey());
            if (bVal != null) dot += e.getValue() * bVal;
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        return denom > 0 ? dot / denom : 0.0;
    }

    private boolean containsAny(String text, String... terms) {
        for (String t : terms) {
            if (text.contains(t)) return true;
        }
        return false;
    }

    private String safe(String s) {
        return s != null ? s : "";
    }

    private long elapsedMs(long startNs) {
        return Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
    }
}
