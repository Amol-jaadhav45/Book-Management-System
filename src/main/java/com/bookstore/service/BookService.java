package com.bookstore.service;

import com.bookstore.dsa.BookCatalogAlgorithms;
import com.bookstore.dsa.BookRecommendationGraph;
import com.bookstore.dsa.BookSearchTrie;
import com.bookstore.dsa.LruCache;
import com.bookstore.dao.BookJdbcDao;
import com.bookstore.dao.BookJdbcDao.PagedBooks;
import com.bookstore.dao.OrderJdbcDao;
import com.bookstore.model.Book;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * BookService
 * Catalog service backed by pure JDBC (BookJdbcDao) and DSA helpers
 * (LRU Cache, Prefix Trie, Min-Heap Top-K, Merge Sort / Binary Search, Recommendation Graph).
 */
@Service
public class BookService {

    private final BookJdbcDao bookJdbcDao;
    private final OrderJdbcDao orderJdbcDao;

    private final LruCache<Long, Book> detailCache = new LruCache<>(64);
    private final BookSearchTrie searchTrie = new BookSearchTrie();
    private final BookRecommendationGraph recommendationGraph = new BookRecommendationGraph();
    private volatile boolean dsaInitialized = false;

    private volatile List<Book> featuredCache;
    private volatile List<Book> newArrivalsCache;
    private volatile List<Book> bestSellersCache;
    private volatile List<Book> topRatedCache;
    private volatile List<String> genresCache;

    public BookService(BookJdbcDao bookJdbcDao, OrderJdbcDao orderJdbcDao) {
        this.bookJdbcDao = bookJdbcDao;
        this.orderJdbcDao = orderJdbcDao;
    }

    public Book addBook(Book book) {
        Book saved = bookJdbcDao.insert(book);
        refreshDsaIndexes();
        return saved;
    }

    public Optional<Book> findById(Long id) {
        Book cached = detailCache.get(id);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<Book> loaded = bookJdbcDao.findById(id);
        loaded.ifPresent(b -> detailCache.put(id, b));
        return loaded;
    }

    public PagedBooks getAllBooks(int page, int size, String sortBy) {
        return bookJdbcDao.findAllActive(page, size, sortBy);
    }

    public PagedBooks searchBooks(String query, int page, int size) {
        return bookJdbcDao.search(query, page, size);
    }

    public PagedBooks filterBooks(String genre, BigDecimal minPrice,
                                  BigDecimal maxPrice, Double minRating,
                                  Boolean inStockOnly, Boolean onSaleOnly,
                                  int page, int size, String sortBy) {
        return bookJdbcDao.filter(genre, minPrice, maxPrice, minRating, inStockOnly, onSaleOnly, page, size, sortBy);
    }

    public List<Book> getFeaturedBooks() {
        List<Book> cached = featuredCache;
        if (cached != null) return cached;
        cached = List.copyOf(bookJdbcDao.findFeatured());
        featuredCache = cached;
        return cached;
    }

    public List<Book> getNewArrivals() {
        List<Book> cached = newArrivalsCache;
        if (cached != null) return cached;
        cached = List.copyOf(bookJdbcDao.findNewArrivals());
        newArrivalsCache = cached;
        return cached;
    }

    public List<Book> getBestSellers() {
        List<Book> cached = bestSellersCache;
        if (cached != null) return cached;
        cached = List.copyOf(bookJdbcDao.findBestSellers());
        bestSellersCache = cached;
        return cached;
    }

    public List<Book> getTopRatedBooks() {
        List<Book> cached = topRatedCache;
        if (cached != null) return cached;
        cached = List.copyOf(bookJdbcDao.findTopRated());
        topRatedCache = cached;
        return cached;
    }

    public List<String> getAllGenres() {
        List<String> cached = genresCache;
        if (cached != null) return cached;
        cached = List.copyOf(bookJdbcDao.findAllGenres());
        genresCache = cached;
        return cached;
    }

    public Book updateBook(Book book) {
        Book updated = bookJdbcDao.update(book);
        detailCache.evict(book.getId());
        refreshDsaIndexes();
        return updated;
    }

    public Book restockBook(Long id, int addQty) {
        Book updated = bookJdbcDao.restock(id, addQty);
        detailCache.evict(id);
        refreshDsaIndexes();
        return updated;
    }

    public void deleteBook(Long id) {
        bookJdbcDao.softDelete(id);
        detailCache.evict(id);
        refreshDsaIndexes();
    }

    public void invalidateBookCache(Long id) {
        detailCache.evict(id);
        featuredCache = null;
        newArrivalsCache = null;
        bestSellersCache = null;
        topRatedCache = null;
        genresCache = null;
    }

    // ── DSA Powered Operations ──────────────────────────────────────────

    public List<Book> autocomplete(String prefix, int limit) {
        ensureDsaIndexes();
        return searchTrie.searchPrefix(prefix, Math.min(Math.max(limit, 1), 15));
    }

    public List<Book> getTopK(int k, String by) {
        List<Book> all = bookJdbcDao.findAllActiveSummary();
        return BookCatalogAlgorithms.topK(all, k, by);
    }

    public List<Book> getSortedMergeSort(String sortBy) {
        List<Book> all = bookJdbcDao.findAllActiveSummary();
        return BookCatalogAlgorithms.mergeSort(all, sortBy);
    }

    public List<Book> getPriceRangeBinarySearch(BigDecimal minPrice, BigDecimal maxPrice) {
        List<Book> all = bookJdbcDao.findAllActiveSummary();
        return BookCatalogAlgorithms.findInPriceRange(all, minPrice, maxPrice);
    }

    public List<Book> getRecommendations(Long bookId, int k) {
        ensureDsaIndexes();
        return recommendationGraph.recommend(bookId, Math.min(Math.max(k, 1), 8));
    }

    public synchronized void refreshDsaIndexes() {
        List<Book> all = bookJdbcDao.findAllActiveSummary();
        searchTrie.rebuild(all);
        recommendationGraph.rebuild(all, orderJdbcDao.findCoPurchasedBookPairs());
        detailCache.clear();
        featuredCache = null;
        newArrivalsCache = null;
        bestSellersCache = null;
        topRatedCache = null;
        genresCache = null;
        dsaInitialized = true;
    }

    private void ensureDsaIndexes() {
        if (!dsaInitialized) {
            refreshDsaIndexes();
        }
    }
}
