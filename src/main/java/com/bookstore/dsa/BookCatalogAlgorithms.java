package com.bookstore.dsa;

import com.bookstore.model.Book;

import java.math.BigDecimal;
import java.util.*;

/**
 * Core Catalog Algorithms:
 *  - Merge Sort: O(N log N) guaranteed stable sort
 *  - Binary Search: O(log N) price range slicing on sorted list
 *  - Min-Heap (PriorityQueue): O(N log K) Top-K selection
 */
public final class BookCatalogAlgorithms {

    private BookCatalogAlgorithms() {
    }

    /**
     * Top-K selection in O(N log K) time and O(K) space using a Min-Heap.
     */
    public static List<Book> topK(List<Book> books, int k, String metric) {
        if (books == null || books.isEmpty() || k <= 0) return List.of();
        Comparator<Book> ascComparator = switch (metric == null ? "bestseller" : metric) {
            case "rating" -> Comparator.comparingDouble(b -> b.getRating() != null ? b.getRating() : 0.0);
            case "lowstock" -> Comparator.comparingInt(b -> -(b.getStockQuantity() != null ? b.getStockQuantity() : Integer.MAX_VALUE));
            default -> Comparator.comparingInt(b -> b.getSoldCount() != null ? b.getSoldCount() : 0);
        };

        PriorityQueue<Book> minHeap = new PriorityQueue<>(k + 1, ascComparator);
        for (Book b : books) {
            minHeap.offer(b);
            if (minHeap.size() > k) {
                minHeap.poll();
            }
        }

        List<Book> result = new ArrayList<>(minHeap);
        result.sort(ascComparator.reversed());
        return result;
    }

    /**
     * Stable Merge Sort in O(N log N) time.
     */
    public static List<Book> mergeSort(List<Book> books, String sortBy) {
        if (books == null || books.size() <= 1) {
            return books == null ? List.of() : new ArrayList<>(books);
        }
        Comparator<Book> cmp = switch (sortBy == null ? "price_asc" : sortBy) {
            case "price_desc" -> Comparator.comparing(Book::getEffectivePrice).reversed();
            case "rating" -> Comparator.comparingDouble((Book b) -> b.getRating() != null ? b.getRating() : 0.0).reversed();
            case "bestseller" -> Comparator.comparingInt((Book b) -> b.getSoldCount() != null ? b.getSoldCount() : 0).reversed();
            default -> Comparator.comparing(Book::getEffectivePrice);
        };
        List<Book> copy = new ArrayList<>(books);
        return mergeSortRecursive(copy, 0, copy.size() - 1, cmp);
    }

    private static List<Book> mergeSortRecursive(List<Book> list, int left, int right, Comparator<Book> cmp) {
        if (left == right) {
            return List.of(list.get(left));
        }
        int mid = left + (right - left) / 2;
        List<Book> leftSorted = mergeSortRecursive(list, left, mid, cmp);
        List<Book> rightSorted = mergeSortRecursive(list, mid + 1, right, cmp);
        return merge(leftSorted, rightSorted, cmp);
    }

    private static List<Book> merge(List<Book> a, List<Book> b, Comparator<Book> cmp) {
        List<Book> merged = new ArrayList<>(a.size() + b.size());
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            if (cmp.compare(a.get(i), b.get(j)) <= 0) {
                merged.add(a.get(i++));
            } else {
                merged.add(b.get(j++));
            }
        }
        while (i < a.size()) merged.add(a.get(i++));
        while (j < b.size()) merged.add(b.get(j++));
        return merged;
    }

    /**
     * Binary Search price range query in O(log N + R) after Merge Sort by effective price.
     */
    public static List<Book> findInPriceRange(List<Book> books, BigDecimal minPrice, BigDecimal maxPrice) {
        if (books == null || books.isEmpty()) return List.of();
        List<Book> sorted = mergeSort(books, "price_asc");
        BigDecimal min = minPrice != null ? minPrice : BigDecimal.ZERO;
        BigDecimal max = maxPrice != null ? maxPrice : new BigDecimal("9999999");

        int lo = lowerBound(sorted, min);
        List<Book> matches = new ArrayList<>();
        for (int i = lo; i < sorted.size(); i++) {
            Book b = sorted.get(i);
            if (b.getEffectivePrice().compareTo(max) > 0) break;
            matches.add(b);
        }
        return matches;
    }

    private static int lowerBound(List<Book> sorted, BigDecimal target) {
        int lo = 0, hi = sorted.size();
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;
            if (sorted.get(mid).getEffectivePrice().compareTo(target) < 0) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }
}
