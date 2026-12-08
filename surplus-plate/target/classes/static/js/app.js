/**
 * Surplus Plate - Interactive Client Scripts
 * Handles:
 *  1. Theme Toggling (Light / Dark Mode with persistent localStorage)
 *  2. Mobile Navigation Toggle
 *  3. Instant Client-Side Category Filtering & Live Search (zero-scroll jump)
 *  4. Live Statistics Counting
 *  5. Flash Alerts Dismissal
 *  6. Smooth Anchor Navigation
 *  7. GPS-Based Food Matching (Geolocation, Haversine Distances, Closest-First Sorting, OpenStreetMap / Leaflet Integration)
 *  8. Real-Time Notification Client (SSE Stream & Polling Fallback, Bell Dropdown, Mark-as-read)
 */

document.addEventListener('DOMContentLoaded', () => {
  initTheme();
  initMobileNav();
  initFoodFiltering();
  initStats();
  initFlashDismiss();
  initSmoothScroll();
  initGpsMatching();
  initNotificationClient();
  initQuantitySelectors();
});

/* ==========================================================================
   1. Theme Management (Dark / Light Mode)
   ========================================================================== */
function initTheme() {
  const themeToggle = document.getElementById('theme-toggle');
  if (!themeToggle) return;

  const savedTheme = localStorage.getItem('surplus_plate_theme') || 'light';
  applyTheme(savedTheme);

  themeToggle.addEventListener('click', () => {
    const currentTheme = document.documentElement.getAttribute('data-theme') || 'light';
    const nextTheme = currentTheme === 'dark' ? 'light' : 'dark';
    applyTheme(nextTheme);
  });
}

function applyTheme(theme) {
  document.documentElement.setAttribute('data-theme', theme);
  localStorage.setItem('surplus_plate_theme', theme);

  const themeToggle = document.getElementById('theme-toggle');
  if (themeToggle) {
    const isDark = theme === 'dark';
    themeToggle.setAttribute('aria-label', isDark ? 'Switch to light mode' : 'Switch to dark mode');
    themeToggle.setAttribute('title', isDark ? 'Switch to light mode' : 'Switch to dark mode');
    
    const sunIcon = themeToggle.querySelector('.theme-icon-sun');
    const moonIcon = themeToggle.querySelector('.theme-icon-moon');
    const themeLabel = themeToggle.querySelector('.theme-label');
    
    if (sunIcon && moonIcon) {
      if (isDark) {
        sunIcon.style.display = 'block';
        moonIcon.style.display = 'none';
      } else {
        sunIcon.style.display = 'none';
        moonIcon.style.display = 'block';
      }
    }
    
    if (themeLabel) {
      themeLabel.textContent = isDark ? 'Light' : 'Dark';
    }
  }
}

/* ==========================================================================
   2. Mobile Navigation Toggle
   ========================================================================== */
function initMobileNav() {
  const toggleBtn = document.getElementById('mobile-nav-toggle');
  const navMenu = document.getElementById('nav-menu');
  if (!toggleBtn || !navMenu) return;

  toggleBtn.addEventListener('click', () => {
    const isExpanded = toggleBtn.getAttribute('aria-expanded') === 'true';
    toggleBtn.setAttribute('aria-expanded', !isExpanded);
    navMenu.classList.toggle('nav-open');
    document.body.classList.toggle('menu-open', !isExpanded);
  });

  navMenu.querySelectorAll('a').forEach(link => {
    link.addEventListener('click', () => {
      toggleBtn.setAttribute('aria-expanded', 'false');
      navMenu.classList.remove('nav-open');
      document.body.classList.remove('menu-open');
    });
  });

  document.addEventListener('click', (e) => {
    if (!navMenu.contains(e.target) && !toggleBtn.contains(e.target) && navMenu.classList.contains('nav-open')) {
      toggleBtn.setAttribute('aria-expanded', 'false');
      navMenu.classList.remove('nav-open');
      document.body.classList.remove('menu-open');
    }
  });
}

/* ==========================================================================
   3. Unified Instant Food Filtering (Category + Search)
   ========================================================================== */
function initFoodFiltering() {
  const filterButtons = document.querySelectorAll('.filter-btn');
  const searchInput = document.getElementById('food-search-input');
  const clearSearchBtn = document.getElementById('search-clear-btn');
  const resetBtn = document.getElementById('search-reset-btn');
  const emptyState = document.getElementById('search-empty-state');
  const resultsCounter = document.getElementById('search-results-counter');
  const cards = document.querySelectorAll('.food-card');

  if (cards.length === 0) return;

  let currentCategory = 'all';
  const initiallyActiveBtn = document.querySelector('.filter-btn.active');
  if (initiallyActiveBtn) {
    const cat = initiallyActiveBtn.getAttribute('data-category')?.toLowerCase().trim();
    if (cat && cat !== 'all') {
      currentCategory = cat;
    }
  }

  let currentSearchQuery = searchInput ? searchInput.value.toLowerCase().trim() : '';

  const applyFilters = () => {
    let visibleCount = 0;

    cards.forEach(card => {
      const cardCategory = card.getAttribute('data-category')?.toLowerCase().trim() || '';
      const categoryMatches = (currentCategory === 'all' || cardCategory === currentCategory);

      let searchMatches = true;
      if (currentSearchQuery) {
        const title = card.querySelector('.card-food-title')?.textContent?.toLowerCase() || '';
        const donor = card.querySelector('.card-donor-name')?.textContent?.toLowerCase() || '';
        const category = card.querySelector('.card-category-badge')?.textContent?.toLowerCase() || '';
        const allergens = card.querySelector('.card-allergens-text')?.textContent?.toLowerCase() || '';
        const storage = card.querySelector('.card-storage-text')?.textContent?.toLowerCase() || '';
        const address = card.querySelector('.card-address-text')?.textContent?.toLowerCase() || '';

        searchMatches = title.includes(currentSearchQuery) || 
                        donor.includes(currentSearchQuery) || 
                        category.includes(currentSearchQuery) || 
                        allergens.includes(currentSearchQuery) ||
                        storage.includes(currentSearchQuery) ||
                        address.includes(currentSearchQuery);
      }

      if (categoryMatches && searchMatches) {
        card.classList.remove('search-hidden');
        visibleCount++;
      } else {
        card.classList.add('search-hidden');
      }
    });

    if (clearSearchBtn) {
      clearSearchBtn.style.display = currentSearchQuery.length > 0 ? 'inline-flex' : 'none';
    }

    if (emptyState) {
      if (visibleCount === 0 && cards.length > 0) {
        emptyState.style.display = 'flex';
        const queryPlaceholder = emptyState.querySelector('.empty-query-text');
        if (queryPlaceholder) {
          if (currentSearchQuery && currentCategory !== 'all') {
            queryPlaceholder.textContent = `"${currentSearchQuery}" in category ${currentCategory}`;
          } else if (currentSearchQuery) {
            queryPlaceholder.textContent = `"${currentSearchQuery}"`;
          } else {
            queryPlaceholder.textContent = `in category "${currentCategory}"`;
          }
        }
      } else {
        emptyState.style.display = 'none';
      }
    }

    if (resultsCounter) {
      if (currentSearchQuery || currentCategory !== 'all') {
        const categoryLabel = currentCategory === 'all' ? 'All Foods' : (currentCategory.charAt(0).toUpperCase() + currentCategory.slice(1));
        resultsCounter.textContent = `Showing ${visibleCount} of ${cards.length} donations (${categoryLabel})`;
        resultsCounter.style.display = 'block';
      } else {
        resultsCounter.style.display = 'none';
      }
    }
  };

  filterButtons.forEach(btn => {
    btn.addEventListener('click', (e) => {
      e.preventDefault();

      const selectedCategory = btn.getAttribute('data-category')?.toLowerCase().trim() || 'all';
      currentCategory = selectedCategory;

      filterButtons.forEach(b => {
        b.classList.remove('active');
        b.setAttribute('aria-pressed', 'false');
      });
      btn.classList.add('active');
      btn.setAttribute('aria-pressed', 'true');

      document.querySelectorAll('.claim-form input[name="category"]').forEach(input => {
        input.value = currentCategory === 'all' ? '' : btn.getAttribute('data-category');
      });

      applyFilters();
    });
  });

  if (searchInput) {
    searchInput.addEventListener('input', () => {
      currentSearchQuery = searchInput.value.toLowerCase().trim();
      applyFilters();
    });
  }

  if (clearSearchBtn) {
    clearSearchBtn.addEventListener('click', () => {
      searchInput.value = '';
      currentSearchQuery = '';
      searchInput.focus();
      applyFilters();
    });
  }

  if (resetBtn) {
    resetBtn.addEventListener('click', () => {
      if (searchInput) searchInput.value = '';
      currentSearchQuery = '';
      currentCategory = 'all';

      filterButtons.forEach(b => {
        const cat = b.getAttribute('data-category')?.toLowerCase().trim();
        if (cat === 'all' || !cat) {
          b.classList.add('active');
          b.setAttribute('aria-pressed', 'true');
        } else {
          b.classList.remove('active');
          b.setAttribute('aria-pressed', 'false');
        }
      });

      document.querySelectorAll('.claim-form input[name="category"]').forEach(input => {
        input.value = '';
      });

      applyFilters();
    });
  }

  if (currentCategory !== 'all') {
    applyFilters();
  }
}

/* ==========================================================================
   4. Live Stats Verification
   ========================================================================== */
function initStats() {
  const cards = document.querySelectorAll('.food-card');
  if (cards.length === 0) return;

  let availableCount = 0;
  let reservedCount = 0;

  cards.forEach(card => {
    if (card.classList.contains('reserved')) {
      reservedCount++;
    } else if (!card.classList.contains('card-expired')) {
      availableCount++;
    }
  });

  const availableElem = document.getElementById('stat-available');
  const reservedElem = document.getElementById('stat-reserved');

  if (availableElem) availableElem.textContent = availableCount;
  if (reservedElem) reservedElem.textContent = reservedCount;
}

/* ==========================================================================
   5. Flash Alerts Dismissal
   ========================================================================== */
function initFlashDismiss() {
  const flashAlerts = document.querySelectorAll('.flash-alert');
  flashAlerts.forEach(alert => {
    const dismissBtn = alert.querySelector('.flash-dismiss-btn');
    if (dismissBtn) {
      dismissBtn.addEventListener('click', () => {
        alert.style.opacity = '0';
        alert.style.transform = 'translateY(-10px)';
        setTimeout(() => alert.remove(), 250);
      });
    }

    if (alert.classList.contains('flash-ok')) {
      setTimeout(() => {
        if (document.body.contains(alert)) {
          alert.style.transition = 'opacity 0.4s ease, transform 0.4s ease';
          alert.style.opacity = '0';
          alert.style.transform = 'translateY(-10px)';
          setTimeout(() => alert.remove(), 400);
        }
      }, 7000);
    }
  });
}

/* ==========================================================================
   6. Smooth Anchor Navigation
   ========================================================================== */
function initSmoothScroll() {
  document.querySelectorAll('a[href^="#"]').forEach(anchor => {
    anchor.addEventListener('click', function(e) {
      const targetId = this.getAttribute('href');
      if (targetId === '#' || !targetId.startsWith('#')) return;

      const targetElement = document.querySelector(targetId);
      if (targetElement) {
        e.preventDefault();
        targetElement.scrollIntoView({
          behavior: 'smooth',
          block: 'start'
        });
        targetElement.setAttribute('tabindex', '-1');
        targetElement.focus({ preventScroll: true });
      }
    });
  });
}

/* ==========================================================================
   7. GPS-Based Food Matching (Feature 1)
   - Browser Geolocation & Manual Area Selection
   - Haversine Distance Formula
   - Closest-First Card Sorting
   - Interactive OpenStreetMap (Leaflet.js)
   ========================================================================== */
let userCoordinates = null; // { lat, lng, source: 'gps' | 'manual' }
let leafletMapInstance = null;
let userMarkerInstance = null;
let donorMarkers = [];

function initGpsMatching() {
  const detectBtn = document.getElementById('gps-detect-btn');
  const btnLabel = document.getElementById('gps-btn-label');
  const areaSelect = document.getElementById('area-select');
  const sortClosestBtn = document.getElementById('sort-closest-btn');
  const mapToggleBtn = document.getElementById('map-toggle-btn');
  const mapViewWrapper = document.getElementById('map-view-wrapper');
  const statusBanner = document.getElementById('gps-status-banner');
  const statusText = document.getElementById('gps-status-text');

  // Calculate Haversine distance in kilometers
  function calculateDistance(lat1, lon1, lat2, lon2) {
    const R = 6371; // Earth radius in km
    const dLat = (lat2 - lat1) * Math.PI / 180;
    const dLon = (lon2 - lon1) * Math.PI / 180;
    const a =
      Math.sin(dLat / 2) * Math.sin(dLat / 2) +
      Math.cos(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180) *
      Math.sin(dLon / 2) * Math.sin(dLon / 2);
    const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    return R * c;
  }

  // Update distance badges on each food card
  function updateCardDistances(userLat, userLng) {
    const cards = document.querySelectorAll('.food-card');
    cards.forEach(card => {
      const cardLat = parseFloat(card.getAttribute('data-lat'));
      const cardLng = parseFloat(card.getAttribute('data-lng'));

      if (!isNaN(cardLat) && !isNaN(cardLng)) {
        const distKm = calculateDistance(userLat, userLng, cardLat, cardLng);
        card.setAttribute('data-distance', distKm.toFixed(2));

        const distSpan = card.querySelector('.dist-val');
        if (distSpan) {
          distSpan.textContent = distKm < 10 ? distKm.toFixed(1) : Math.round(distKm);
        }
        const badge = card.querySelector('.card-distance-badge');
        if (badge) {
          badge.classList.add('has-distance');
        }
      }
    });
  }

  // Sort cards by closest distance
  function sortCardsByDistance() {
    const container = document.getElementById('cards-grid');
    if (!container) return;

    const cards = Array.from(container.querySelectorAll('.food-card'));
    cards.sort((a, b) => {
      const distA = parseFloat(a.getAttribute('data-distance')) || 99999;
      const distB = parseFloat(b.getAttribute('data-distance')) || 99999;
      return distA - distB;
    });

    cards.forEach(card => container.appendChild(card));
  }

  // Browser Geolocation Detection
  if (detectBtn) {
    detectBtn.addEventListener('click', () => {
      if (!navigator.geolocation) {
        showGpsBanner('Geolocation is not supported by your browser. Please select your area manually.');
        return;
      }

      if (btnLabel) btnLabel.textContent = 'Locating...';
      detectBtn.classList.add('loading');

      navigator.geolocation.getCurrentPosition(
        (position) => {
          detectBtn.classList.remove('loading');
          const lat = position.coords.latitude;
          const lng = position.coords.longitude;
          userCoordinates = { lat, lng, source: 'gps' };

          if (btnLabel) btnLabel.textContent = '📍 Near You';
          detectBtn.classList.add('active');

          if (statusBanner) statusBanner.style.display = 'none';

          updateCardDistances(lat, lng);
          sortCardsByDistance();

          // Sync with map if open
          if (leafletMapInstance) {
            updateMapUserLocation(lat, lng, 'Your Current Location');
          }
        },
        (error) => {
          detectBtn.classList.remove('loading');
          if (btnLabel) btnLabel.textContent = 'Find Nearest Food';

          let message = 'Unable to retrieve your location.';
          if (error.code === error.PERMISSION_DENIED) {
            message = '📍 Location access was denied. You can select your area manually from the dropdown to find nearby donations.';
          } else if (error.code === error.POSITION_UNAVAILABLE) {
            message = 'Location information is currently unavailable. Please select your area manually.';
          } else if (error.code === error.TIMEOUT) {
            message = 'Location request timed out. Please select your area manually.';
          }

          showGpsBanner(message);
          if (areaSelect) {
            areaSelect.focus();
          }
        },
        { enableHighAccuracy: true, timeout: 10000, maximumAge: 60000 }
      );
    });
  }

  function showGpsBanner(msg) {
    if (statusBanner && statusText) {
      statusText.textContent = msg;
      statusBanner.style.display = 'flex';
    }
  }

  // Manual Area Selector
  if (areaSelect) {
    areaSelect.addEventListener('change', () => {
      const selectedOption = areaSelect.options[areaSelect.selectedIndex];
      const lat = parseFloat(selectedOption.getAttribute('data-lat'));
      const lng = parseFloat(selectedOption.getAttribute('data-lng'));

      if (!isNaN(lat) && !isNaN(lng)) {
        userCoordinates = { lat, lng, source: 'manual' };
        if (detectBtn && btnLabel) {
          btnLabel.textContent = `📍 ${selectedOption.text.split('(')[0].trim()}`;
          detectBtn.classList.add('active');
        }
        if (statusBanner) statusBanner.style.display = 'none';

        updateCardDistances(lat, lng);
        sortCardsByDistance();

        if (leafletMapInstance) {
          updateMapUserLocation(lat, lng, `Selected Area: ${selectedOption.text}`);
        }
      } else {
        // Reset
        userCoordinates = null;
        if (btnLabel) btnLabel.textContent = 'Find Nearest Food';
        if (detectBtn) detectBtn.classList.remove('active');

        document.querySelectorAll('.food-card').forEach(card => {
          card.removeAttribute('data-distance');
          const distSpan = card.querySelector('.dist-val');
          if (distSpan) distSpan.textContent = '--';
          const badge = card.querySelector('.card-distance-badge');
          if (badge) badge.classList.remove('has-distance');
        });
      }
    });
  }

  // Sort Closest First Button
  if (sortClosestBtn) {
    let sortedAscending = false;
    sortClosestBtn.addEventListener('click', () => {
      if (!userCoordinates) {
        // Fallback to default Bangalore Central (MG Road) if not located yet
        const defaultLat = 12.9716;
        const defaultLng = 77.5946;
        userCoordinates = { lat: defaultLat, lng: defaultLng, source: 'default' };
        updateCardDistances(defaultLat, defaultLng);
        showGpsBanner('Showing distances from Bengaluru Central. Click "Find Nearest Food" or select an area for accurate local results.');
      }

      sortCardsByDistance();
      sortedAscending = true;
      sortClosestBtn.classList.add('active');
      sortClosestBtn.innerHTML = '<span>⚡ Sorted: Closest First</span>';
    });
  }

  // OpenStreetMap Leaflet.js Integration
  if (mapToggleBtn && mapViewWrapper) {
    mapToggleBtn.addEventListener('click', () => {
      const isHidden = mapViewWrapper.style.display === 'none' || !mapViewWrapper.style.display;
      if (isHidden) {
        mapViewWrapper.style.display = 'block';
        mapToggleBtn.classList.add('active');
        initOrRefreshMap();
      } else {
        mapViewWrapper.style.display = 'none';
        mapToggleBtn.classList.remove('active');
      }
    });
  }

  function initOrRefreshMap() {
    if (typeof L === 'undefined') {
      console.warn('Leaflet library is loading or unavailable.');
      return;
    }

    const mapContainer = document.getElementById('leaflet-map');
    if (!mapContainer) return;

    if (!leafletMapInstance) {
      // Default center: Bangalore coordinates
      const initialLat = userCoordinates ? userCoordinates.lat : 12.9716;
      const initialLng = userCoordinates ? userCoordinates.lng : 77.5946;

      leafletMapInstance = L.map('leaflet-map').setView([initialLat, initialLng], 12);

      L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19,
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
      }).addTo(leafletMapInstance);

      // Plot all food listing cards on the map
      plotFoodDonorsOnMap();

      if (userCoordinates) {
        updateMapUserLocation(userCoordinates.lat, userCoordinates.lng, 'Your Location');
      }
    } else {
      setTimeout(() => {
        leafletMapInstance.invalidateSize();
      }, 200);
    }
  }

  function plotFoodDonorsOnMap() {
    if (!leafletMapInstance || typeof L === 'undefined') return;

    const cards = document.querySelectorAll('.food-card');
    cards.forEach(card => {
      const lat = parseFloat(card.getAttribute('data-lat'));
      const lng = parseFloat(card.getAttribute('data-lng'));
      const title = card.querySelector('.card-food-title')?.textContent?.trim() || 'Food Donation';
      const donor = card.querySelector('.card-donor-name')?.textContent?.trim() || 'Donor';
      const address = card.getAttribute('data-address') || 'Bangalore';
      const category = card.getAttribute('data-category') || 'Food';

      if (!isNaN(lat) && !isNaN(lng)) {
        const marker = L.marker([lat, lng]).addTo(leafletMapInstance);
        const popupContent = `
          <div style="font-family: inherit; font-size: 13px; line-height: 1.4;">
            <strong style="color: #1e3a1e; font-size: 14px;">${title}</strong><br/>
            <span style="display:inline-block; margin: 3px 0; color: #555;">🏢 ${donor}</span><br/>
            <span style="color: #777;">📍 ${address}</span><br/>
            <span style="display:inline-block; background: #e8f5e9; color: #1e3a1e; padding: 2px 6px; border-radius: 4px; margin-top: 4px; font-weight: 600;">${category}</span>
          </div>
        `;
        marker.bindPopup(popupContent);
        donorMarkers.push(marker);
      }
    });
  }

  function updateMapUserLocation(lat, lng, label) {
    if (!leafletMapInstance || typeof L === 'undefined') return;

    if (userMarkerInstance) {
      userMarkerInstance.setLatLng([lat, lng]);
      userMarkerInstance.getPopup().setContent(`<strong>📍 ${label}</strong>`);
    } else {
      // Create user marker
      userMarkerInstance = L.circleMarker([lat, lng], {
        radius: 9,
        fillColor: '#2563eb',
        color: '#ffffff',
        weight: 2,
        opacity: 1,
        fillOpacity: 0.9
      }).addTo(leafletMapInstance);
      userMarkerInstance.bindPopup(`<strong>📍 ${label}</strong>`);
    }

    leafletMapInstance.setView([lat, lng], 13);
  }
}

/* ==========================================================================
   8. Real-Time Notification Client (Feature 4)
   - Bell dropdown toggle
   - SSE connection (/api/notifications/stream)
   - Interval REST Polling fallback (/api/notifications)
   - Mark all as read (/api/notifications/mark-read)
   ========================================================================== */
function initNotificationClient() {
  const bellBtn = document.getElementById('notif-bell-btn');
  const notifWrapper = document.getElementById('notif-wrapper');
  const notifPanel = document.getElementById('notif-panel');
  const notifBadge = document.getElementById('notif-badge');
  const notifList = document.getElementById('notif-list');
  const markReadBtn = document.getElementById('notif-mark-read-btn');

  if (!bellBtn || !notifPanel) return;

  // Toggle notification panel
  bellBtn.addEventListener('click', (e) => {
    e.stopPropagation();
    const isOpen = notifPanel.classList.contains('open');
    if (isOpen) {
      notifPanel.classList.remove('open');
      bellBtn.setAttribute('aria-expanded', 'false');
    } else {
      notifPanel.classList.add('open');
      bellBtn.setAttribute('aria-expanded', 'true');
    }
  });

  // Close when clicking outside
  document.addEventListener('click', (e) => {
    if (notifWrapper && !notifWrapper.contains(e.target)) {
      notifPanel.classList.remove('open');
      bellBtn.setAttribute('aria-expanded', 'false');
    }
  });

  // Mark all read button
  if (markReadBtn) {
    markReadBtn.addEventListener('click', () => {
      fetch('/api/notifications/mark-read', { method: 'POST' })
        .then(response => response.json())
        .then(data => {
          if (notifBadge) {
            notifBadge.textContent = '0';
            notifBadge.style.display = 'none';
          }
          if (notifList) {
            notifList.querySelectorAll('.notif-item').forEach(item => {
              item.classList.remove('unread');
            });
          }
        })
        .catch(err => console.error('Error marking notifications as read:', err));
    });
  }

  // Helper to render notification items
  function prependNotification(notif) {
    if (!notifList) return;

    // Remove empty state message if present
    const emptyState = notifList.querySelector('.notif-empty');
    if (emptyState) emptyState.remove();

    // Check if notification already exists by ID
    if (notif.id && notifList.querySelector(`[data-notif-id="${notif.id}"]`)) {
      return;
    }

    const item = document.createElement('div');
    item.className = `notif-item ${notif.read ? '' : 'unread'}`;
    if (notif.id) item.setAttribute('data-notif-id', notif.id);

    let icon = '📢';
    if (notif.type === 'DONATION_ADDED') icon = '🍲';
    else if (notif.type === 'RESERVATION_CONFIRMED') icon = '✅';
    else if (notif.type === 'DEADLINE_ALERT') icon = '⏰';
    else if (notif.type === 'VOLUNTEER_UPDATE') icon = '🚚';

    item.innerHTML = `
      <div class="notif-item-icon"><span>${icon}</span></div>
      <div class="notif-item-body">
        <strong class="notif-item-title">${escapeHtml(notif.title || 'Update')}</strong>
        <p class="notif-item-msg">${escapeHtml(notif.message || '')}</p>
      </div>
    `;

    notifList.insertBefore(item, notifList.firstChild);

    // Update badge count
    if (!notif.read && notifBadge) {
      const current = parseInt(notifBadge.textContent, 10) || 0;
      notifBadge.textContent = current + 1;
      notifBadge.style.display = 'flex';
    }
  }

  function escapeHtml(str) {
    const div = document.createElement('div');
    div.textContent = str;
    return div.innerHTML;
  }

  // REST Polling function
  function pollNotifications() {
    fetch('/api/notifications')
      .then(response => response.json())
      .then(list => {
        if (Array.isArray(list)) {
          let unread = 0;
          list.forEach(n => {
            if (!n.read) unread++;
            prependNotification(n);
          });
          if (notifBadge) {
            notifBadge.textContent = unread;
            notifBadge.style.display = unread > 0 ? 'flex' : 'none';
          }
        }
      })
      .catch(err => {
        // Silently continue polling
      });
  }

  // Server-Sent Events (SSE) Stream
  let sseConnected = false;
  try {
    if (window.EventSource) {
      const eventSource = new EventSource('/api/notifications/stream');
      
      eventSource.addEventListener('notification', (e) => {
        try {
          const notif = JSON.parse(e.data);
          prependNotification(notif);
        } catch (err) {
          console.error('SSE parse error:', err);
        }
      });

      eventSource.onopen = () => {
        sseConnected = true;
      };

      eventSource.onerror = () => {
        // EventSource will auto-reconnect; fallback to polling in the meantime
        sseConnected = false;
      };
    }
  } catch (err) {
    console.warn('SSE not supported or blocked:', err);
  }

  // Regular polling interval (every 10 seconds)
  setInterval(pollNotifications, 10000);
}

/* ==========================================================================
   9. Partial Food Quantity Selectors (Part 3)
   ========================================================================== */
function initQuantitySelectors() {
  const forms = document.querySelectorAll('.partial-claim-form');

  forms.forEach(form => {
    const minusBtn = form.querySelector('.qty-minus');
    const plusBtn = form.querySelector('.qty-plus');
    const input = form.querySelector('.qty-numeric-input');
    const countVal = form.querySelector('.reserve-count-val');

    if (!input) return;

    const maxStock = parseInt(input.getAttribute('data-max') || input.max || '1', 10);
    const minVal = 1;

    function updateUi(val) {
      input.value = val;
      if (countVal) {
        countVal.textContent = val;
      }
      if (minusBtn) {
        minusBtn.disabled = (val <= minVal);
      }
      if (plusBtn) {
        plusBtn.disabled = (val >= maxStock);
      }
    }

    if (minusBtn) {
      minusBtn.addEventListener('click', (e) => {
        e.preventDefault();
        let current = parseInt(input.value, 10) || 1;
        if (current > minVal) {
          updateUi(current - 1);
        }
      });
    }

    if (plusBtn) {
      plusBtn.addEventListener('click', (e) => {
        e.preventDefault();
        let current = parseInt(input.value, 10) || 1;
        if (current < maxStock) {
          updateUi(current + 1);
        }
      });
    }

    input.addEventListener('input', () => {
      let raw = input.value.replace(/[^0-9]/g, '');
      if (raw === '') {
        if (countVal) countVal.textContent = '1';
        return;
      }
      let val = parseInt(raw, 10);
      if (val > maxStock) val = maxStock;
      if (val < minVal) val = minVal;
      updateUi(val);
    });

    input.addEventListener('blur', () => {
      let val = parseInt(input.value, 10);
      if (isNaN(val) || val < minVal) {
        val = minVal;
      } else if (val > maxStock) {
        val = maxStock;
      }
      updateUi(val);
    });

    // Initial state
    let initialVal = parseInt(input.value, 10) || 1;
    updateUi(initialVal);
  });
}

