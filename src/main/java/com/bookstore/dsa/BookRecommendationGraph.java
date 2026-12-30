package com.bookstore.dsa;

import com.bookstore.model.Book;

import java.util.*;

/**
 * Weighted Undirected Graph (Adjacency List) for Book Recommendations.
 * Edges capture shared genre (+3), shared author (+4), and order co-purchases (+5).
 * Uses 1-hop & 2-hop BFS scoring + Min-Heap Top-K selection.
 */
public class BookRecommendationGraph {

    private final Map<Long, Map<Long, Integer>> adj = new HashMap<>();
    private final Map<Long, Book> booksById = new HashMap<>();
    private int edgeCount = 0;

    public synchronized void rebuild(List<Book> books, List<long[]> coPurchasePairs) {
        adj.clear();
        booksById.clear();
        edgeCount = 0;

        for (Book b : books) {
            if (b.getId() == null) continue;
            booksById.put(b.getId(), b);
            adj.put(b.getId(), new HashMap<>());
        }

        // Connect books sharing genre or author
        for (int i = 0; i < books.size(); i++) {
            Book a = books.get(i);
            for (int j = i + 1; j < books.size(); j++) {
                Book b = books.get(j);
                int weight = 0;
                if (a.getGenre() != null && a.getGenre().equalsIgnoreCase(b.getGenre())) weight += 3;
                if (a.getAuthor() != null && a.getAuthor().equalsIgnoreCase(b.getAuthor())) weight += 4;
                if (weight > 0) addEdge(a.getId(), b.getId(), weight);
            }
        }

        // Boost weights from actual co-purchased orders
        if (coPurchasePairs != null) {
            for (long[] pair : coPurchasePairs) {
                if (booksById.containsKey(pair[0]) && booksById.containsKey(pair[1])) {
                    addEdge(pair[0], pair[1], 5);
                }
            }
        }
    }

    public synchronized List<Book> recommend(Long bookId, int k) {
        Map<Long, Integer> direct = adj.get(bookId);
        if (direct == null || direct.isEmpty()) return List.of();

        // 1-hop + attenuated 2-hop BFS score aggregation
        Map<Long, Integer> scores = new HashMap<>();
        Queue<Long> bfsQueue = new ArrayDeque<>();

        for (Map.Entry<Long, Integer> e : direct.entrySet()) {
            scores.merge(e.getKey(), e.getValue() * 2, Integer::sum);
            bfsQueue.offer(e.getKey());
        }

        while (!bfsQueue.isEmpty()) {
            Long neighborId = bfsQueue.poll();
            Map<Long, Integer> secondHop = adj.get(neighborId);
            if (secondHop == null) continue;
            for (Map.Entry<Long, Integer> e : secondHop.entrySet()) {
                Long candidate = e.getKey();
                if (!candidate.equals(bookId)) {
                    scores.merge(candidate, Math.max(1, e.getValue() / 2), Integer::sum);
                }
            }
        }

        PriorityQueue<Map.Entry<Long, Integer>> minHeap = new PriorityQueue<>(
                k + 1, Map.Entry.comparingByValue()
        );
        for (Map.Entry<Long, Integer> entry : scores.entrySet()) {
            minHeap.offer(entry);
            if (minHeap.size() > k) minHeap.poll();
        }

        List<Map.Entry<Long, Integer>> top = new ArrayList<>(minHeap);
        top.sort(Map.Entry.<Long, Integer>comparingByValue().reversed());

        List<Book> result = new ArrayList<>(top.size());
        for (Map.Entry<Long, Integer> entry : top) {
            Book b = booksById.get(entry.getKey());
            if (b != null) result.add(b);
        }
        return result;
    }

    public synchronized Map<String, Object> stats() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("vertices", booksById.size());
        map.put("edges", edgeCount);
        map.put("algorithm", "Weighted Adjacency List + 2-Hop BFS + Min-Heap");
        return map;
    }

    private void addEdge(Long u, Long v, int weight) {
        Map<Long, Integer> uMap = adj.get(u);
        Map<Long, Integer> vMap = adj.get(v);
        if (uMap == null || vMap == null) return;
        if (!uMap.containsKey(v)) edgeCount++;
        uMap.merge(v, weight, Integer::sum);
        vMap.merge(u, weight, Integer::sum);
    }
}
