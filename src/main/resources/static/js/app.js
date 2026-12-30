/**
 * BookStore DBMS - Global JavaScript API Client & UI Utilities
 * Supports both Java (JDBC) REST API (:8080) and Python (ODBC) REST API (:5000).
 */

const PYTHON_API_BASE = window.localStorage.getItem('pythonApiBase') || 'http://localhost:5000';

const API = {
    base: '/api',
    pythonBase: `${PYTHON_API_BASE}/api/py`,

    // Java JDBC Endpoints
    books: '/api/books',
    search: '/api/books/search',
    filter: '/api/books/filter',
    featured: '/api/books/featured',
    newArrivals: '/api/books/new-arrivals',
    bestsellers: '/api/books/bestsellers',
    topRated: '/api/books/top-rated',
    genres: '/api/books/genres',

    cart: '/api/cart',
    cartAdd: '/api/cart/add',
    cartUpdate: '/api/cart/update',
    cartRemove: '/api/cart/remove',
    cartClear: '/api/cart/clear',

    orders: '/api/orders',
    myOrders: '/api/orders/my-orders',
    placeOrder: '/api/orders/place',

    wishlist: '/api/wishlist',
    wishlistToggle: '/api/wishlist/toggle',

    coupons: '/api/coupons',
    validateCoupon: '/api/coupons/validate',

    adminBooks: '/api/admin/books',
    adminOrders: '/api/admin/orders',

    dbmsJdbcStatus: '/api/dbms/jdbc/status',
    dbmsJdbcSchema: '/api/dbms/jdbc/schema',
    dbmsJdbcDashboard: '/api/dbms/jdbc/dashboard',
    dbmsJdbcViews: '/api/dbms/jdbc/views',
    dbmsJdbcRestock: '/api/dbms/jdbc/restock',
    dbmsJdbcReorderAlerts: '/api/dbms/jdbc/reorder-alerts',
    dbmsJdbcSavepointDemo: '/api/dbms/jdbc/acid-savepoint-demo',
    dbmsCompare: '/api/dbms/compare',

    register: '/api/auth/register',
    login: '/api/auth/login',
    loginJson: '/api/auth/login-json',
    logout: '/api/auth/logout',
    me: '/api/auth/me',
    profile: '/api/auth/profile',

    // Python ODBC Endpoints
    pyBooks: `${PYTHON_API_BASE}/api/py/books`,
    pyAuthLogin: `${PYTHON_API_BASE}/api/py/auth/login`,
    pyAuthRegister: `${PYTHON_API_BASE}/api/py/auth/register`,
    pyCart: `${PYTHON_API_BASE}/api/py/cart`,
    pyOrders: `${PYTHON_API_BASE}/api/py/orders`,
    pyAnalytics: `${PYTHON_API_BASE}/api/py/analytics`,
    pyDbmsStatus: `${PYTHON_API_BASE}/api/py/dbms/status`,
    pyDbmsSchema: `${PYTHON_API_BASE}/api/py/dbms/schema`,
    pyDbmsViews: `${PYTHON_API_BASE}/api/py/dbms/views`,
    pyDbmsDashboard: `${PYTHON_API_BASE}/api/py/dbms/dashboard`,
    pyDbmsRestock: `${PYTHON_API_BASE}/api/py/dbms/restock`,
    pyDbmsReorderAlerts: `${PYTHON_API_BASE}/api/py/dbms/reorder-alerts`,
    pyDbmsQuery: `${PYTHON_API_BASE}/api/py/dbms/query`,
    pyDbmsExplain: `${PYTHON_API_BASE}/api/py/dbms/explain`,
};

async function apiFetch(url, options = {}) {
    try {
        const defaultHeaders = { 'Content-Type': 'application/json' };
        const isPythonUrl = url.startsWith(PYTHON_API_BASE);
        const pyToken = localStorage.getItem('py_jwt_token');
        if (isPythonUrl && pyToken) {
            defaultHeaders['Authorization'] = `Bearer ${pyToken}`;
        }

        const response = await fetch(url, {
            ...options,
            headers: { ...defaultHeaders, ...options.headers },
            credentials: isPythonUrl ? 'omit' : 'include',
        });

        if (!response.ok) {
            const err = await response.json().catch(() => ({ error: response.statusText || `HTTP ${response.status}` }));
            throw new Error(err.error || err.message || `Request failed (${response.status})`);
        }

        const text = await response.text();
        return text ? JSON.parse(text) : {};
    } catch (error) {
        console.error('API Error:', error);
        throw error;
    }
}

function showToast(message, type = 'info', duration = 3500) {
    let container = document.querySelector('.toast-container');
    if (!container) {
        container = document.createElement('div');
        container.className = 'toast-container';
        document.body.appendChild(container);
    }

    const icons = { success: '✅', error: '❌', info: 'ℹ️', warning: '⚠️' };
    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.innerHTML = `
        <span class="toast-icon">${icons[type] || icons.info}</span>
        <span class="toast-message">${escapeHtml(String(message))}</span>
        <span class="toast-close" onclick="this.parentElement.remove()">✕</span>
    `;

    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateX(40px)';
        toast.style.transition = 'all 0.3s ease';
        setTimeout(() => toast.remove(), 300);
    }, duration);
}

function escapeHtml(str) {
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function renderStars(rating, maxStars = 5) {
    const val = Number(rating) || 0;
    const full = Math.floor(val);
    const half = val % 1 >= 0.5 ? 1 : 0;
    const empty = Math.max(0, maxStars - full - half);
    return `<span class="stars">${'★'.repeat(full)}${half ? '⯨' : ''}${'☆'.repeat(empty)}</span>`;
}

function formatPrice(price) {
    return new Intl.NumberFormat('en-IN', {
        style: 'currency',
        currency: 'INR',
        minimumFractionDigits: 0,
        maximumFractionDigits: 2,
    }).format(Number(price) || 0);
}

function buildBookCard(book) {
    const discount = book.discountedPrice
        ? Math.round((1 - book.discountedPrice / book.price) * 100)
        : 0;
    const effectivePrice = book.discountedPrice || book.price;

    let badge = '';
    if (book.bestSeller) badge = `<span class="book-badge badge-bestseller">🏆 Bestseller</span>`;
    else if (book.newArrival) badge = `<span class="book-badge badge-new">✨ New</span>`;
    else if (discount > 0) badge = `<span class="book-badge badge-sale">🔥 ${discount}% Off</span>`;

    const wishlistActive = isInWishlist(book.id) ? 'active' : '';
    const heart = isInWishlist(book.id) ? '♥' : '♡';

    return `
    <div class="book-card" onclick="goToBook(${book.id})">
      <div class="book-cover">
        <img
          src="${book.coverImageUrl || `https://via.placeholder.com/300x400/1E1E2E/7C3AED?text=${encodeURIComponent(book.title)}`}"
          alt="${escapeHtml(book.title)}"
          loading="lazy"
          onerror="this.src='https://via.placeholder.com/300x400/1E1E2E/7C3AED?text=Book'"
        />
        ${badge}
        <button
          class="book-wishlist-btn ${wishlistActive}"
          onclick="event.stopPropagation(); toggleWishlist(${book.id}, this)"
          title="Wishlist"
        >${heart}</button>
        <div class="book-overlay">
          <button class="btn btn-primary btn-sm" style="flex:1"
            onclick="event.stopPropagation(); addToCart(${book.id})">
            🛒 Add to Cart
          </button>
          <button class="btn btn-ghost btn-sm"
            onclick="event.stopPropagation(); goToBook(${book.id})">
            👁
          </button>
        </div>
      </div>
      <div class="book-info">
        <div class="book-genre">${escapeHtml(book.genre || 'General')}</div>
        <div class="book-title">${escapeHtml(book.title)}</div>
        <div class="book-author">by ${escapeHtml(book.author)}</div>
        <div class="book-rating">
          ${renderStars(book.rating)}
          <span class="rating-count">(${(book.reviewCount || 0).toLocaleString()})</span>
        </div>
        <div class="book-price">
          <span class="price-current">${formatPrice(effectivePrice)}</span>
          ${book.discountedPrice ? `
            <span class="price-original">${formatPrice(book.price)}</span>
            <span class="price-discount">${discount}% off</span>
          ` : ''}
        </div>
      </div>
    </div>
  `;
}

function goToBook(id) {
    window.location.href = `/book-detail.html?id=${id}`;
}

async function addToCart(bookId, qty = 1) {
    try {
        const data = await apiFetch(API.cartAdd, {
            method: 'POST',
            body: JSON.stringify({ bookId, quantity: qty }),
        });
        showToast('Added to cart! 🛒', 'success');
        const badge = document.querySelector('.cart-badge');
        if (badge) badge.textContent = data.totalItems || 0;
    } catch (e) {
        if (e.message.includes('401') || e.message.toLowerCase().includes('login') || e.message.toLowerCase().includes('authentication')) {
            showToast('Please login to add to cart', 'error');
            setTimeout(() => window.location.href = '/login.html', 1200);
        } else {
            showToast(e.message, 'error');
        }
    }
}

async function updateCartBadge() {
    try {
        const data = await apiFetch(API.cart);
        const badge = document.querySelector('.cart-badge');
        if (badge) badge.textContent = data.totalItems || 0;
    } catch { /* not logged in */ }
}

// ── Wishlist (MySQL-synced when logged in, localStorage for guests) ────
function getWishlist() {
    try {
        return JSON.parse(localStorage.getItem('wishlist') || '[]');
    } catch {
        return [];
    }
}

function isInWishlist(bookId) {
    return getWishlist().includes(bookId);
}

async function syncWishlistFromServer() {
    try {
        const data = await apiFetch(API.wishlist);
        const ids = (data.books || []).map(b => b.id);
        localStorage.setItem('wishlist', JSON.stringify(ids));
        updateWishlistBadge();
    } catch {
        updateWishlistBadge();
    }
}

async function toggleWishlist(bookId, btn) {
    let added = false;
    if (currentUser) {
        try {
            const res = await apiFetch(`${API.wishlistToggle}/${bookId}`, { method: 'POST' });
            added = Boolean(res.added);
            await syncWishlistFromServer();
        } catch (e) {
            showToast(e.message, 'error');
            return;
        }
    } else {
        const wishlist = getWishlist();
        const idx = wishlist.indexOf(bookId);
        if (idx === -1) {
            wishlist.push(bookId);
            added = true;
        } else {
            wishlist.splice(idx, 1);
            added = false;
        }
        localStorage.setItem('wishlist', JSON.stringify(wishlist));
        updateWishlistBadge();
    }

    if (btn) {
        btn.classList.toggle('active', added);
        btn.textContent = added ? '♥' : '♡';
    }
    showToast(added ? 'Added to wishlist ♥' : 'Removed from wishlist', added ? 'success' : 'info');
}

function updateWishlistBadge() {
    const badge = document.querySelector('.wishlist-badge');
    if (badge) badge.textContent = getWishlist().length;
}

// ── Auth State ────────────────────────────────────────────────────────
let currentUser = null;

async function loadAuthState() {
    try {
        currentUser = await apiFetch(API.me);
        updateNavForLoggedInUser();
        await syncWishlistFromServer();
    } catch {
        currentUser = null;
        updateNavForGuest();
    }
}

function updateNavForLoggedInUser() {
    const loginLink = document.getElementById('nav-login');
    const userMenu = document.getElementById('nav-user');
    const adminLinks = document.querySelectorAll('.nav-admin-only');
    if (loginLink) loginLink.style.display = 'none';
    if (userMenu) {
        userMenu.style.display = 'flex';
        const nameEl = document.getElementById('nav-user-name');
        if (nameEl && currentUser) nameEl.textContent = (currentUser.name || 'User').split(' ')[0];
    }
    adminLinks.forEach(el => {
        el.style.display = currentUser?.role === 'ROLE_ADMIN' ? 'flex' : 'none';
    });
}

function updateNavForGuest() {
    const loginLink = document.getElementById('nav-login');
    const userMenu = document.getElementById('nav-user');
    const adminLinks = document.querySelectorAll('.nav-admin-only');
    if (loginLink) loginLink.style.display = 'flex';
    if (userMenu) userMenu.style.display = 'none';
    adminLinks.forEach(el => { el.style.display = 'none'; });
}

async function logout() {
    try {
        await fetch(API.logout, { method: 'POST', credentials: 'include' });
        localStorage.removeItem('py_jwt_token');
        currentUser = null;
        showToast('Logged out successfully', 'info');
        setTimeout(() => window.location.href = '/', 800);
    } catch {
        showToast('Logout failed', 'error');
    }
}

function renderSkeletons(container, count = 8) {
    if (!container) return;
    container.innerHTML = Array(count).fill(`
    <div class="book-card">
      <div class="book-cover skeleton" style="aspect-ratio:3/4"></div>
      <div class="book-info">
        <div class="skeleton" style="height:12px;width:60%;margin-bottom:8px"></div>
        <div class="skeleton" style="height:16px;width:90%;margin-bottom:6px"></div>
        <div class="skeleton" style="height:12px;width:70%;margin-bottom:10px"></div>
        <div class="skeleton" style="height:20px;width:50%"></div>
      </div>
    </div>
  `).join('');
}

function formatDate(dateStr) {
    if (!dateStr) return '—';
    return new Date(dateStr).toLocaleDateString('en-IN', {
        day: 'numeric', month: 'short', year: 'numeric'
    });
}

function setupUserDropdown() {
    const navUser = document.getElementById('nav-user');
    const dropdown = document.getElementById('user-dropdown');
    if (navUser && dropdown) {
        navUser.addEventListener('click', (e) => {
            e.stopPropagation();
            dropdown.style.display = dropdown.style.display === 'block' ? 'none' : 'block';
        });
        document.addEventListener('click', (e) => {
            if (!navUser.contains(e.target)) dropdown.style.display = 'none';
        });
    }
}

document.addEventListener('DOMContentLoaded', () => {
    setupUserDropdown();
    loadAuthState();
    updateCartBadge();
    updateWishlistBadge();

    const searchInput = document.getElementById('navbar-search');
    if (searchInput) {
        searchInput.addEventListener('keydown', e => {
            if (e.key === 'Enter' && searchInput.value.trim()) {
                window.location.href = `/shop.html?q=${encodeURIComponent(searchInput.value.trim())}`;
            }
        });
    }
});
