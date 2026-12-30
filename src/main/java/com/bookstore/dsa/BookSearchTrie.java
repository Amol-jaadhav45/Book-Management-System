package com.bookstore.dsa;

import com.bookstore.model.Book;

import java.util.*;

/**
 * Trie (Prefix Tree) for O(L) instant autocomplete over book titles and authors.
 * Stores lightweight book IDs in nodes to minimize memory usage.
 */
public class BookSearchTrie {

    private static final class TrieNode {
        final Map<Character, TrieNode> children = new HashMap<>();
        final Set<Long> bookIds = new LinkedHashSet<>();
    }

    private TrieNode root = new TrieNode();
    private Map<Long, Book> indexById = new HashMap<>();
    private int nodeCount = 1;

    public synchronized void rebuild(List<Book> books) {
        TrieNode newRoot = new TrieNode();
        Map<Long, Book> newIndex = new HashMap<>(books.size() * 2);
        int count = 1;

        for (Book book : books) {
            if (book.getId() == null) continue;
            newIndex.put(book.getId(), book);

            count += insertPhrase(newRoot, book.getTitle(), book.getId());
            count += insertPhrase(newRoot, book.getAuthor(), book.getId());
            if (book.getGenre() != null) {
                count += insertPhrase(newRoot, book.getGenre(), book.getId());
            }
        }

        this.root = newRoot;
        this.indexById = newIndex;
        this.nodeCount = count;
    }

    public synchronized List<Book> searchPrefix(String prefix, int limit) {
        if (prefix == null || prefix.isBlank()) return List.of();
        String norm = prefix.trim().toLowerCase();
        TrieNode curr = root;
        for (int i = 0; i < norm.length(); i++) {
            curr = curr.children.get(norm.charAt(i));
            if (curr == null) return List.of();
        }

        Set<Long> matchedIds = new LinkedHashSet<>();
        collectIds(curr, matchedIds, limit * 4);

        return matchedIds.stream()
                .map(indexById::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt((Book b) -> b.getSoldCount() != null ? b.getSoldCount() : 0).reversed())
                .limit(limit)
                .toList();
    }

    public synchronized int getNodeCount() {
        return nodeCount;
    }

    public synchronized int getIndexedBookCount() {
        return indexById.size();
    }

    private int insertPhrase(TrieNode rootNode, String text, Long bookId) {
        if (text == null || text.isBlank()) return 0;
        int created = 0;
        String lower = text.trim().toLowerCase();
        // Index full phrase AND individual tokens so typing either first word or author surname matches
        created += insertWord(rootNode, lower, bookId);
        for (String token : lower.split("\\s+")) {
            if (token.length() >= 2) {
                created += insertWord(rootNode, token, bookId);
            }
        }
        return created;
    }

    private int insertWord(TrieNode rootNode, String word, Long bookId) {
        TrieNode curr = rootNode;
        int created = 0;
        for (int i = 0; i < word.length(); i++) {
            char ch = word.charAt(i);
            TrieNode next = curr.children.get(ch);
            if (next == null) {
                next = new TrieNode();
                curr.children.put(ch, next);
                created++;
            }
            curr = next;
        }
        curr.bookIds.add(bookId);
        return created;
    }

    private void collectIds(TrieNode node, Set<Long> out, int maxScan) {
        if (out.size() >= maxScan) return;
        out.addAll(node.bookIds);
        for (TrieNode child : node.children.values()) {
            collectIds(child, out, maxScan);
            if (out.size() >= maxScan) return;
        }
    }
}
