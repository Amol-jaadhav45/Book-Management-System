package com.bookstore.controller;

import com.bookstore.dao.BookJdbcDao.PagedBooks;
import com.bookstore.model.Book;
import com.bookstore.service.BookService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * BookController
 * REST API endpoints for book catalog, search, filtering, and admin management via JDBC.
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getAllBooks(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "bestseller") String sort) {
        PagedBooks bookPage = bookService.getAllBooks(page, size, sort);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("books", bookPage.content());
        response.put("totalPages", bookPage.totalPages());
        response.put("totalElements", bookPage.totalElements());
        response.put("currentPage", page);
        response.put("source", "JAVA_JDBC");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getBook(@PathVariable Long id) {
        return bookService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> searchBooks(
            @RequestParam String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        PagedBooks result = bookService.searchBooks(q, page, size);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("books", result.content());
        response.put("totalPages", result.totalPages());
        response.put("totalElements", result.totalElements());
        response.put("query", q);
        response.put("source", "JAVA_JDBC");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/filter")
    public ResponseEntity<Map<String, Object>> filterBooks(
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Boolean inStockOnly,
            @RequestParam(required = false) Boolean onSaleOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "rating") String sort) {
        PagedBooks result = bookService.filterBooks(genre, minPrice, maxPrice, minRating, inStockOnly, onSaleOnly, page, size, sort);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("books", result.content());
        response.put("totalPages", result.totalPages());
        response.put("totalElements", result.totalElements());
        response.put("source", "JAVA_JDBC");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/featured")
    public ResponseEntity<List<Book>> getFeatured() {
        return ResponseEntity.ok(bookService.getFeaturedBooks());
    }

    @GetMapping("/new-arrivals")
    public ResponseEntity<List<Book>> getNewArrivals() {
        return ResponseEntity.ok(bookService.getNewArrivals());
    }

    @GetMapping("/bestsellers")
    public ResponseEntity<List<Book>> getBestSellers() {
        return ResponseEntity.ok(bookService.getBestSellers());
    }

    @GetMapping("/top-rated")
    public ResponseEntity<List<Book>> getTopRated() {
        return ResponseEntity.ok(bookService.getTopRatedBooks());
    }

    @GetMapping("/genres")
    public ResponseEntity<List<String>> getGenres() {
        return ResponseEntity.ok(bookService.getAllGenres());
    }

    /** DSA Trie O(L) prefix autocomplete */
    @GetMapping("/autocomplete")
    public ResponseEntity<List<Book>> autocomplete(
            @RequestParam(defaultValue = "") String prefix,
            @RequestParam(defaultValue = "6") int limit) {
        return ResponseEntity.ok(bookService.autocomplete(prefix, limit));
    }

    /** DSA Min-Heap O(N log K) Top-K */
    @GetMapping("/top-k")
    public ResponseEntity<List<Book>> topK(
            @RequestParam(defaultValue = "5") int k,
            @RequestParam(defaultValue = "bestseller") String by) {
        return ResponseEntity.ok(bookService.getTopK(k, by));
    }

    /** DSA Merge Sort + Binary Search O(log N + R) price range */
    @GetMapping("/price-range")
    public ResponseEntity<List<Book>> priceRange(
            @RequestParam(required = false) BigDecimal min,
            @RequestParam(required = false) BigDecimal max) {
        return ResponseEntity.ok(bookService.getPriceRangeBinarySearch(min, max));
    }

    private static final Pattern PINCODE_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");
    private static final Set<String> EXPRESS_PREFIXES = Set.of("110", "400", "411", "560", "600", "500", "700", "380", "302");
    private static final Set<String> IMAGE_EXTS = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif", ".svg");

    /** Lists image files pasted into the project's root ./images/ folder */
    @GetMapping("/local-images")
    public ResponseEntity<List<Map<String, String>>> listLocalImages() {
        Path imagesDir = Paths.get("images").toAbsolutePath().normalize();
        try {
            Files.createDirectories(imagesDir);
            try (Stream<Path> files = Files.list(imagesDir)) {
                List<Map<String, String>> list = files
                        .filter(Files::isRegularFile)
                        .map(p -> p.getFileName().toString())
                        .filter(name -> {
                            String lower = name.toLowerCase(Locale.ROOT);
                            return IMAGE_EXTS.stream().anyMatch(lower::endsWith);
                        })
                        .sorted(Comparator.naturalOrder())
                        .map(name -> Map.of("fileName", name, "url", "/images/" + name))
                        .toList();
                return ResponseEntity.ok(list);
            }
        } catch (IOException ex) {
            return ResponseEntity.ok(List.of());
        }
    }

    /** Flipkart-style Pincode delivery availability & ETA checker (O(1) HashSet lookup) */
    @GetMapping("/delivery-check")
    public ResponseEntity<Map<String, Object>> checkDelivery(@RequestParam(defaultValue = "") String pincode) {
        String pin = pincode.trim();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("pincode", pin);
        if (!PINCODE_PATTERN.matcher(pin).matches()) {
            res.put("serviceable", false);
            res.put("message", "Please enter a valid 6-digit Indian pincode (e.g. 411001).");
            return ResponseEntity.badRequest().body(res);
        }
        boolean express = EXPRESS_PREFIXES.contains(pin.substring(0, 3));
        int days = express ? 2 : 5;
        String eta = LocalDate.now().plusDays(days).format(DateTimeFormatter.ofPattern("EEE, dd MMM"));
        res.put("serviceable", true);
        res.put("deliveryType", express ? "Express Metro Delivery" : "Standard Delivery");
        res.put("estimatedDays", days);
        res.put("estimatedDate", eta);
        res.put("codAvailable", true);
        res.put("message", "Delivery by " + eta + " • Cash on Delivery available");
        return ResponseEntity.ok(res);
    }

    /** DSA Weighted Graph BFS + Min-Heap recommendations */
    @GetMapping("/{id}/recommendations")
    public ResponseEntity<List<Book>> recommendations(
            @PathVariable Long id,
            @RequestParam(defaultValue = "4") int k) {
        return ResponseEntity.ok(bookService.getRecommendations(id, k));
    }

    @PostMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Book> addBook(@RequestBody Book book) {
        return ResponseEntity.ok(bookService.addBook(book));
    }

    @PutMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateBook(@PathVariable Long id, @RequestBody Book updatedBook) {
        return bookService.findById(id).map(existing -> {
            updatedBook.setId(id);
            if (updatedBook.getRating() == null) updatedBook.setRating(existing.getRating());
            if (updatedBook.getReviewCount() == null) updatedBook.setReviewCount(existing.getReviewCount());
            if (updatedBook.getSoldCount() == null) updatedBook.setSoldCount(existing.getSoldCount());
            return ResponseEntity.ok(bookService.updateBook(updatedBook));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deleteBook(@PathVariable Long id) {
        bookService.deleteBook(id);
        return ResponseEntity.ok(Map.of("message", "Book deleted successfully"));
    }
}
