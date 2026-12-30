import { initializeApp } from "https://www.gstatic.com/firebasejs/13.5.1/firebase-app.js";
import { getAuth, createUserWithEmailAndPassword, signInWithEmailAndPassword, signOut } from "https://www.gstatic.com/firebasejs/13.5.1/firebase-auth.js";
import { getFirestore, collection, doc, getDoc, getDocs, query, where, serverTimestamp, writeBatch } from "https://www.gstatic.com/firebasejs/13.5.1/firebase-firestore.js";

const app = initializeApp({
  apiKey: "AIzaSyCBliS_b-Be5ajCEZVlD94oy3B3If001hs",
  projectId: "buildconnectnew",
  appId: "1:903834687142:web:2de2a6d5a4a011ecf24667"
});
const auth = getAuth(app);
const db = getFirestore(app);
const main = document.querySelector("main");
const path = location.pathname.replace(/\/$/, "");
const cities = "Colombo,Gampaha,Negombo,Kandy,Vavuniya,Kurunegala,Galle,Jaffna,Anuradhapura,Matara,Ratnapura,Badulla,Trincomalee,Batticaloa,Kalutara,Hambantota,Puttalam,Other".split(",");
const services = ["Mason", "Building Contractor", "Painter", "Plumber", "Electrician", "Carpenter", "Tiler"];

function showError(error) {
  const message = {
    "auth/email-already-in-use": "This email is already registered. Please log in.",
    "auth/invalid-email": "Enter a valid email address.",
    "auth/network-request-failed": "Check your internet connection and try again.",
    "auth/user-disabled": "This account is disabled.",
    "auth/invalid-credential": "Incorrect email or password.",
    "auth/too-many-requests": "Please wait before trying again.",
    "permission-denied": "Access denied. Please check your account and try again."
  }[error.code] || (error.code ? "Unable to connect. Please try again." : error.message);
  const alert = main.querySelector('[role="alert"]') || main.querySelector('[role="status"]');
  if (alert) alert.textContent = message;
  else main.textContent = message;
}

function submit(form, handler) {
  form.onsubmit = async event => {
    event.preventDefault();
    const button = form.querySelector("button");
    button.disabled = true;
    try {
      await handler(Object.fromEntries(new FormData(form)));
    } catch (error) {
      showError(error);
    } finally {
      button.disabled = false;
    }
  };
}

async function register(data) {
  if (data.password !== data.confirmPassword) throw new Error("Passwords do not match.");
  const { fullname, phone, city, role, email } = data;
  if (!fullname.trim() || !city.trim()) throw new Error("Enter your name and city.");
  if (!/^[+0-9() -]{7,20}$/.test(phone) || phone.replace(/\D/g, "").length < 7) {
    throw new Error("Enter a valid phone number.");
  }
  const user = auth.currentUser || (await createUserWithEmailAndPassword(auth, email.trim(), data.password)).user;
  if (user.email.toLowerCase() !== email.trim().toLowerCase()) throw new Error("Use your signed-in email address.");
  const batch = writeBatch(db);
  batch.set(doc(db, "users", user.uid), {
    fullname: fullname.trim(), phone: phone.trim(), city: city.trim(), role,
    email: user.email, createdAt: serverTimestamp()
  });
  await batch.commit();
  location.replace("/dashboard");
}

function loginDestination() {
  const params = new URLSearchParams(location.search);
  const profile = params.get("contact");
  if (!profile) return "/dashboard";
  params.delete("contact");
  return "/contractors?" + params.toString() + "#" + encodeURIComponent(profile);
}

function card(profile, phone, id) {
  const article = document.createElement("article");
  article.className = "contractor-card";
  article.id = id;
  article.innerHTML = '<div class="contractor-top"><span class="avatar"></span><div><h3></h3><p class="muted"></p></div></div><div class="facts"><span></span><span></span></div><p class="description"></p><div class="contact"></div>';
  const name = profile.fullname || profile.fullName || "";
  article.querySelector(".avatar").textContent = name.slice(0, 2).toUpperCase();
  article.querySelector("h3").textContent = name;
  article.querySelector(".muted").textContent = profile.service;
  article.querySelector(".facts span").textContent = profile.city;
  article.querySelector(".facts span:last-child").textContent = profile.experience + " years of experience";
  article.querySelector(".description").textContent = profile.description;
  const contact = article.querySelector(".contact");
  const number = phone?.replace(/[^+0-9]/g, "");
  if (!auth.currentUser) {
    contact.innerHTML = '<a class="button secondary" href="/login">Log in to contact</a>';
    const params = new URLSearchParams(location.search);
    params.set("contact", id);
    contact.querySelector("a").href = "/login?" + params.toString();
  } else if (/^\+?[0-9]{7,15}$/.test(number)) {
    const call = document.createElement("a");
    call.className = "button secondary";
    call.href = "tel:" + number;
    call.textContent = "Call " + phone;
    contact.append(call);
    const whatsapp = number.startsWith("+") ? number.slice(1) : number.replace(/^0(?=\d{9}$)/, "94");
    if (/^[0-9]{8,15}$/.test(whatsapp)) {
      const link = document.createElement("a");
      link.className = "button quiet";
      link.href = "https://wa.me/" + whatsapp;
      link.textContent = "WhatsApp";
      contact.append(link);
    }
  } else contact.textContent = "No phone listed";
  return article;
}

async function directory(form) {
  const params = new URLSearchParams(location.search);
  const city = (params.get("city") || "").trim();
  form.city.value = city;
  form.service.value = params.get("service") || "";
  const results = await getDocs(query(collection(db, "profiles"), where("availability", "==", true)));
  const matches = results.docs.filter(record => {
    const data = record.data();
    return (!city || data.city.toLowerCase() === city.toLowerCase()) &&
      (!form.service.value || data.service === form.service.value);
  });
  matches.sort((a, b) => a.data().fullname.localeCompare(b.data().fullname));
  main.querySelector("[data-field=count]").textContent = matches.length;
  const grid = main.querySelector(".contractor-grid");
  if (!matches.length) grid.textContent = "No matching professionals yet.";
  for (const record of matches) {
    const contact = auth.currentUser && await getDoc(doc(db, "contacts", record.id));
    const listing = card(record.data(), contact?.data()?.phone, record.id);
    grid.append(listing);
    if (location.hash === "#" + encodeURIComponent(record.id)) {
      listing.scrollIntoView({ block: "center" });
      listing.querySelector(".contact a")?.focus({ preventScroll: true });
    }
  }
}

async function editProfile(form, user, account) {
  const profile = doc(db, "profiles", user.uid);
  const contact = doc(db, "contacts", user.uid);
  const current = (await getDoc(profile)).data();
  const status = main.querySelector("[data-field=profile_status]");
  status.textContent = current ? (current.availability ? "Published" : "Hidden from search") : "Not published";
  form.availability.checked = current?.availability ?? true;
  if (current) {
    form.service.value = current.service;
    form.description.value = current.description;
    form.experience.value = current.experience;
  }
  submit(form, async values => {
    const availability = form.availability.checked;
    const batch = writeBatch(db);
    batch.set(profile, {
      fullname: account.fullname, city: account.city, service: values.service,
      description: values.description.trim(), experience: Number(values.experience),
      availability, updatedAt: serverTimestamp()
    });
    if (availability) batch.set(contact, { phone: account.phone });
    else batch.delete(contact);
    await batch.commit();
    status.textContent = availability ? "Published" : "Hidden from search";
    main.querySelector('[role="alert"]').textContent = "Profile saved.";
  });
}

async function render() {
  await auth.authStateReady();
  const user = auth.currentUser;
  const pages = await fetch("/pages.json").then(response => response.json());
  const nav = document.querySelector("nav");
  nav.insertAdjacentHTML("beforeend", user
    ? '<a href="/dashboard">Dashboard</a><button class="nav-button">Log out</button>'
    : '<a href="/login">Log in</a><a class="button small" href="/register">Join now</a>');
  if (user) nav.querySelector("button").onclick = async () => {
    await signOut(auth);
    location.replace("/");
  };
  let page = path.slice(1) || "home";
  let account;
  if (user && page === "login" && new URLSearchParams(location.search).has("contact")) {
    return location.replace(loginDestination());
  }
  if (page === "dashboard" || (user && ["login", "register"].includes(page))) {
    if (!user) return location.replace("/login");
    account = (await getDoc(doc(db, "users", user.uid))).data();
    page = account?.role || "register";
  }
  if (!Object.hasOwn(pages, page) || (["owner", "contractor"].includes(page) && !account)) {
    return location.replace("/");
  }
  main.innerHTML = pages[page];
  const form = main.querySelector("form");
  if (page === "owner") form.city.value = account.city || "";
  for (const field of main.querySelectorAll("[data-field]")) {
    field.textContent = account?.[field.dataset.field] || "";
  }
  for (const city of cities) main.querySelector("datalist")?.append(new Option(city));
  if (["contractors", "contractor"].includes(page)) {
    form.service.add(new Option(page === "contractors" ? "All services" : "Select your service", ""));
    for (const service of services) form.service.add(new Option(service));
  }
  if (page === "register") {
    if (user) {
      form.email.value = user.email;
      form.email.readOnly = true;
      for (const input of form.querySelectorAll('[type="password"]')) {
        input.required = false;
        input.closest("label").hidden = true;
      }
    }
    submit(form, register);
  }
  if (page === "login") {
    form.email.value = form.email.value.trim();
    form.email.addEventListener("input", () => {
      form.email.value = form.email.value.trim();
    });
    form.addEventListener("invalid", event => {
      main.querySelector('[role="alert"]').textContent = event.target.validationMessage;
    }, true);
    if (new URLSearchParams(location.search).has("contact")) {
      main.querySelector('[role="alert"]').textContent = "Sign in to see this contractor’s contact details.";
    }
  }
  if (page === "login") submit(form, async data => {
    const alert = main.querySelector('[role="alert"]');
    alert.textContent = "Signing in…";
    await signInWithEmailAndPassword(auth, data.email.trim(), data.password);
    location.replace(loginDestination());
  });
  if (page === "contractors") await directory(form);
  if (page === "contractor") await editProfile(form, user, account);
}

render().catch(showError);