const API_BASE = "http://3.25.236.231:8080";
const TOKEN_KEY = "stockreserv_jwt";
const USER_KEY = "stockreserv_user";

const authSection = document.getElementById("auth-section");
const dashboardSection = document.getElementById("dashboard-section");
const sessionBar = document.getElementById("session-bar");
const userBadge = document.getElementById("user-badge");
const alertBanner = document.getElementById("alert-banner");

function showAlert(message, type) {
  if (!type) {
    type = "success";
  }
  alertBanner.textContent = message;
  alertBanner.className = "alert " + type;
}

function clearAlert() {
  alertBanner.textContent = "";
  alertBanner.className = "alert hidden";
}

function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

function setSession(token, username) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(USER_KEY, username || "");
  syncView();
}

function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
  syncView();
}

function apiRequest(path, method, bodyObj) {
  const token = getToken();
  const headers = {
    "Content-Type": "application/json"
  };

  if (token) {
    headers["Authorization"] = "Bearer " + token;
  }

  const options = {
    method: method || "GET",
    headers: headers
  };

  if (bodyObj) {
    options.body = JSON.stringify(bodyObj);
  }

  return fetch(API_BASE + path, options).then(function (response) {
    if (response.status === 401 && path !== "/api/auth/login") {
      clearSession();
      showAlert("Session expired or unauthorized. Please log in again.", "error");
      throw new Error("Unauthorized");
    }

    return response.text().then(function (text) {
      const data = text ? JSON.parse(text) : null;
      if (!response.ok) {
        let msg = "HTTP " + response.status;
        if (data && data.error) {
          msg = data.error;
        } else if (data && data.message) {
          msg = data.message;
        }
        throw new Error(msg);
      }
      return data;
    });
  });
}

function syncView() {
  const token = getToken();
  const username = localStorage.getItem(USER_KEY);

  if (token) {
    authSection.classList.add("hidden");
    dashboardSection.classList.remove("hidden");
    sessionBar.classList.remove("hidden");
    userBadge.textContent = username || "Authenticated";
    loadDashboard();
  } else {
    authSection.classList.remove("hidden");
    dashboardSection.classList.add("hidden");
    sessionBar.classList.add("hidden");
  }
}

function loadDashboard() {
  apiRequest("/api/products", "GET")
    .then(function (products) {
      const list = Array.isArray(products) ? products : [];
      let totalReserved = 0;

      for (let i = 0; i < list.length; i++) {
        totalReserved = totalReserved + Number(list[i].reservedStock || 0);
      }

      document.getElementById("stat-products").textContent = list.length;
      document.getElementById("stat-reserved").textContent = totalReserved;
      renderProducts(list);

      return apiRequest("/api/reservations", "GET")
        .then(function (reservations) {
          const rList = Array.isArray(reservations) ? reservations : [];
          let confirmedCount = 0;

          for (let j = 0; j < rList.length; j++) {
            if (rList[j].status === "CONFIRMED") {
              confirmedCount = confirmedCount + 1;
            }
          }

          document.getElementById("stat-orders").textContent = confirmedCount;
          renderReservations(rList);
        })
        .catch(function () {
          document.getElementById("stat-orders").textContent = "0";
          document.getElementById("reservations-list").innerHTML =
            '<div class="row">No reservations endpoint available.</div>';
        });
    })
    .catch(function (err) {
      if (err.message !== "Unauthorized") {
        showAlert(err.message, "error");
      }
    });
}

function renderProducts(products) {
  const el = document.getElementById("products-list");
  if (products.length === 0) {
    el.innerHTML = '<div class="row">No products found.</div>';
    return;
  }

  let html = "";
  for (let i = 0; i < products.length; i++) {
    const p = products[i];
    html += '<div class="row">';
    html += "<strong>#" + p.id + " - " + escapeText(p.name) + "</strong>";
    html +=
      "<span>Total: " +
      (p.totalStock || 0) +
      " | Reserved: " +
      (p.reservedStock || 0) +
      " | Available: " +
      (p.availableStock || 0) +
      "</span>";
    html += "</div>";
  }
  el.innerHTML = html;
}

function renderReservations(items) {
  const el = document.getElementById("reservations-list");
  if (items.length === 0) {
    el.innerHTML = '<div class="row">No reservations yet.</div>';
    return;
  }

  let html = "";
  for (let i = 0; i < items.length; i++) {
    const r = items[i];
    html += '<div class="row">';
    html +=
      "<span>#" +
      r.id +
      " - Product #" +
      r.productId +
      " | Qty: " +
      r.quantity +
      " | " +
      r.status +
      "</span>";

    if (r.status === "ACTIVE") {
      html += '<div class="row-actions">';
      html +=
        '<button type="button" onclick="reservationAction(' +
        r.id +
        ", 'confirm')\">Confirm</button>";
      html +=
        '<button type="button" onclick="reservationAction(' +
        r.id +
        ", 'cancel')\">Cancel</button>";
      html += "</div>";
    }
    html += "</div>";
  }
  el.innerHTML = html;
}

function reservationAction(id, action) {
    clearAlert();
    let body = null;
    if (action === "confirm") {
        const ref = prompt("Enter customer reference for Reservation #" + id + ":", "CUST-" + id);
        if (ref === null) return;
        const trimmed = ref.trim();
        if (!trimmed) {
            showAlert("Customer reference is required to confirm a reservation.", "error");
            return;
        }
        body = { customerReference: trimmed };
    }
    apiRequest("/api/reservations/" + id + "/" + action, "POST", body)
        .then(function () {
            showAlert("Reservation #" + id + " " + action + "ed.");
            loadDashboard();
        })
        .catch(function (err) {
            showAlert(err.message, "error");
        });
}

function escapeText(value) {
  return String(value || "")
    .split("&").join("&amp;")
    .split("<").join("&lt;")
    .split(">").join("&gt;")
    .split('"').join("&quot;");
}

document.getElementById("login-form").addEventListener("submit", function (e) {
  e.preventDefault();
  clearAlert();

  const username = document.getElementById("login-username").value.trim();
  const password = document.getElementById("login-password").value;

  apiRequest("/api/auth/login", "POST", {
    username: username,
    password: password
  })
    .then(function (data) {
      if (!data || !data.token) {
        throw new Error("No token returned.");
      }
      setSession(data.token, data.username || username);
      showAlert("Logged in.");
    })
    .catch(function (err) {
      showAlert(err.message, "error");
    });
});

document.getElementById("register-btn").addEventListener("click", function () {
  clearAlert();

  const username = document.getElementById("login-username").value.trim();
  const password = document.getElementById("login-password").value;

  apiRequest("/api/auth/register", "POST", {
    username: username,
    password: password
  })
    .then(function () {
      showAlert("Registered. Now click Login.");
    })
    .catch(function (err) {
      showAlert(err.message, "error");
    });
});

document.getElementById("create-product-form").addEventListener("submit", function (e) {
  e.preventDefault();
  clearAlert();

  const name = document.getElementById("product-name").value.trim();
  const totalStock = Number(document.getElementById("product-stock").value);

  apiRequest("/api/products", "POST", {
    name: name,
    totalStock: totalStock
  })
    .then(function () {
      e.target.reset();
      showAlert("Product created.");
      loadDashboard();
    })
    .catch(function (err) {
      showAlert(err.message, "error");
    });
});

document.getElementById("reserve-form").addEventListener("submit", function (e) {
  e.preventDefault();
  clearAlert();

  const productId = Number(document.getElementById("reserve-product-id").value);
  const quantity = Number(document.getElementById("reserve-qty").value);
  const ttlMinutes = Number(document.getElementById("reserve-ttl").value);

  apiRequest("/api/reservations", "POST", {
    productId: productId,
    quantity: quantity,
    ttlMinutes: ttlMinutes
  })
    .then(function () {
      e.target.reset();
      showAlert("Stock reserved.");
      loadDashboard();
    })
    .catch(function (err) {
      showAlert(err.message, "error");
    });
});

document.getElementById("refresh-btn").addEventListener("click", function () {
  clearAlert();
  loadDashboard();
});

document.getElementById("logout-btn").addEventListener("click", function () {
  clearAlert();
  clearSession();
});

syncView();
