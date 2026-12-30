package com.bookstore;

import com.bookstore.jdbc.BookJdbcDao;
import com.bookstore.jdbc.DbmsInspectorJdbcDao;
import com.bookstore.jdbc.JdbcConnectionManager;
import com.bookstore.model.Book;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class BookStoreApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookJdbcDao bookJdbcDao;

    @Autowired
    private JdbcConnectionManager jdbcConnectionManager;

    @Autowired
    private DbmsInspectorJdbcDao dbmsInspectorJdbcDao;

    @Test
    void jdbcConnectionDiagnosticsAndDaoCrudWork() {
        Map<String, Object> diag = jdbcConnectionManager.getConnectionDiagnostics();
        assertThat(diag.get("connected")).isEqualTo(true);

        Page<Book> page = bookJdbcDao.findAllActive(0, 10, "bestseller");
        assertThat(page.getContent()).isNotEmpty();

        Book created = bookJdbcDao.insert(Book.builder()
                .title("Database System Concepts")
                .author("Silberschatz")
                .isbn("978-0078022159")
                .price(new BigDecimal("950.00"))
                .stockQuantity(25)
                .genre("Technology")
                .active(true)
                .build());
        assertThat(created.getId()).isNotNull();
        assertThat(bookJdbcDao.findById(created.getId())).isPresent();

        bookJdbcDao.softDelete(created.getId());
        Page<Book> afterDelete = bookJdbcDao.search("Database System Concepts", 0, 10);
        assertThat(afterDelete.getContent()).isEmpty();
    }

    @Test
    void restApiEndpointsAndSecurityWork() throws Exception {
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("JAVA_JDBC"))
                .andExpect(jsonPath("$.books").isArray());

        mockMvc.perform(get("/api/dbms/jdbc/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(true));

        mockMvc.perform(get("/api/dbms/jdbc/schema"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tables").isArray());

        mockMvc.perform(post("/api/admin/books")
                        .contentType("application/json")
                        .content("{\"title\":\"Blocked\",\"author\":\"Anon\",\"price\":100}"))
                .andExpect(status().isUnauthorized());

        Map<String, Object> spResult = dbmsInspectorJdbcDao.demonstrateAcidSavepoint();
        assertThat(spResult.get("savepointVerified")).isEqualTo(true);

        mockMvc.perform(post("/api/dbms/jdbc/acid-savepoint-demo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.savepointVerified").value(true));
    }
}
