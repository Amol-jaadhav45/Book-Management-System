package com.bookstore.dsa;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded O(1) LRU (Least Recently Used) Cache built with a HashMap + Doubly Linked List.
 * Caps memory footprint strictly at maxCapacity entries.
 */
public class LruCache<K, V> {

    private static final class Node<K, V> {
        final K key;
        V value;
        Node<K, V> prev;
        Node<K, V> next;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    private final int capacity;
    private final Map<K, Node<K, V>> map;
    private final Node<K, V> head; // dummy head (most recently used)
    private final Node<K, V> tail; // dummy tail (least recently used)

    private long hits = 0;
    private long misses = 0;
    private long evictions = 0;

    public LruCache(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("Capacity must be positive");
        this.capacity = capacity;
        this.map = new HashMap<>(capacity * 2);
        this.head = new Node<>(null, null);
        this.tail = new Node<>(null, null);
        this.head.next = this.tail;
        this.tail.prev = this.head;
    }

    public synchronized V get(K key) {
        Node<K, V> node = map.get(key);
        if (node == null) {
            misses++;
            return null;
        }
        hits++;
        moveToFront(node);
        return node.value;
    }

    public synchronized void put(K key, V value) {
        Node<K, V> existing = map.get(key);
        if (existing != null) {
            existing.value = value;
            moveToFront(existing);
            return;
        }
        if (map.size() >= capacity) {
            Node<K, V> lru = tail.prev;
            if (lru != head) {
                unlink(lru);
                map.remove(lru.key);
                evictions++;
            }
        }
        Node<K, V> fresh = new Node<>(key, value);
        insertFront(fresh);
        map.put(key, fresh);
    }

    public synchronized void evict(K key) {
        Node<K, V> node = map.remove(key);
        if (node != null) {
            unlink(node);
        }
    }

    public synchronized void clear() {
        map.clear();
        head.next = tail;
        tail.prev = head;
    }

    public synchronized Map<String, Object> stats() {
        long total = hits + misses;
        double hitRate = total > 0 ? Math.round((hits * 10000.0) / total) / 100.0 : 0.0;
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("capacity", capacity);
        s.put("size", map.size());
        s.put("hits", hits);
        s.put("misses", misses);
        s.put("evictions", evictions);
        s.put("hitRatePct", hitRate);
        s.put("complexity", "O(1) get/put/evict");
        return s;
    }

    private void moveToFront(Node<K, V> node) {
        unlink(node);
        insertFront(node);
    }

    private void insertFront(Node<K, V> node) {
        node.next = head.next;
        node.prev = head;
        head.next.prev = node;
        head.next = node;
    }

    private void unlink(Node<K, V> node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }
}
