import { Fragment, useEffect, useMemo, useState } from "react";
import type { CSSProperties, FormEvent } from "react";

type Auth = { token: string; name: string; email: string; role: "ADMIN" | "ORGANIZER"; organizationLogoUrl: string | null };
type Ticket = { id?: number; name: string; capacity: number; registered?: number; remaining?: number };
type Field = { key: string; label: string; type: string; required: boolean; options: string[] };
type Section = { key: string; title: string; content: string; enabled: boolean };
type EventSummary = {
  id: number; name: string; slug: string; category: string; eventDate: string; venue: string;
  published: boolean; closed: boolean; cancelled: boolean; registrations: number; capacity: number; remaining: number;
};
type EventDetail = {
  id: number; name: string; slug: string; description: string; category: string; eventDate: string;
  startTime: string; endTime: string; venue: string; online: boolean; organizerName: string;
  contactEmail: string; registrationStart: string | null; registrationEnd: string | null;
  published: boolean; closed: boolean; cancelled: boolean; pageHeading: string; sections: Section[];
  primaryColor: string; accentColor: string; fontFamily: string; bannerUrl: string | null; logoUrl: string | null;
  organizationLogoUrl: string | null; tickets: Ticket[]; fields: Field[];
};
type Participant = {
  registrationId: string; registeredAt: string; ticketCategory: string; answers: Record<string, string>;
};
type DashboardData = {
  totalEvents: number; activeEvents: number; totalRegistrations: number;
  events: EventSummary[]; recentRegistrations: Participant[];
};
type Draft = Omit<EventDetail, "id" | "slug" | "published" | "closed" | "cancelled" | "registrationStart" | "registrationEnd"> & {
  registrationStart: string; registrationEnd: string;
};

const TOKEN_KEY = "gather-token";
const ORG_KEY = "gather-org";
const SESSION_EXPIRED_EVENT = "gather:session-expired";
const fieldTypes = ["SHORT_TEXT", "LONG_TEXT", "EMAIL", "PHONE", "NUMBER", "DROPDOWN", "RADIO", "CHECKBOX", "DATE"];
const fieldTypeLabels: Record<string, string> = {
  SHORT_TEXT: "Short answer", LONG_TEXT: "Long answer", EMAIL: "Email address",
  PHONE: "Phone number", NUMBER: "Number", DROPDOWN: "Dropdown",
  RADIO: "Choose one option", CHECKBOX: "Choose all that apply", DATE: "Date",
};
const fieldLabelPlaceholders: Record<string, string> = {
  SHORT_TEXT: "e.g. College or university", LONG_TEXT: "e.g. Dietary or accessibility needs",
  EMAIL: "e.g. Email address", PHONE: "e.g. Phone number",
  NUMBER: "e.g. Age", DROPDOWN: "e.g. Course or branch",
  RADIO: "e.g. Year of study", CHECKBOX: "e.g. Areas of interest",
  DATE: "e.g. Date of birth",
};

async function api<T>(path: string, token?: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", `Bearer ${token}`);
  const response = await fetch(`/api${path}`, { ...init, headers });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    if (response.status === 401) {
      window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
      throw new Error("Your session expired. Please sign in again.");
    }
    throw new Error(body.message || `Request failed (${response.status}).`);
  }
  return body as T;
}

async function uploadImage<T>(path: string, token: string, file: File, fallback: string): Promise<T> {
  const formData = new FormData();
  formData.append("file", file);
  const response = await fetch(`/api${path}`, {
    method: "PUT",
    headers: { Authorization: `Bearer ${token}` },
    body: formData,
  });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(body.message || fallback);
  return body as T;
}

function localDate(daysFromToday = 1) {
  const date = new Date();
  date.setDate(date.getDate() + daysFromToday);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
}

function defaultDraft(org: Auth): Draft {
  return {
    name: "", description: "", category: "Conference", eventDate: localDate(), startTime: "09:00",
    endTime: "17:00", venue: "", online: false, organizerName: org.name, contactEmail: org.email,
    registrationStart: "", registrationEnd: "", pageHeading: "An experience worth showing up for",
    sections: [
      { key: "about", title: "About the event", content: "", enabled: true },
      { key: "highlights", title: "What to expect", content: "", enabled: true },
      { key: "schedule", title: "Schedule", content: "", enabled: true },
      { key: "faqs", title: "FAQs", content: "", enabled: true },
    ],
    primaryColor: "#4c45c7", accentColor: "#f0ac62", fontFamily: "DM Sans",
    bannerUrl: null, logoUrl: null, organizationLogoUrl: org.organizationLogoUrl || null,
    tickets: [{ name: "General", capacity: 100 }],
    fields: [
      { key: "full_name", label: "Full name", type: "SHORT_TEXT", required: true, options: [] },
      { key: "email", label: "Email address", type: "EMAIL", required: true, options: [] },
    ],
  };
}

function draftFromEvent(event: EventDetail): Draft {
  const { id: _id, slug: _slug, published: _published, closed: _closed, cancelled: _cancelled, ...draft } = event;
  return {
    ...draft,
    registrationStart: event.registrationStart || "",
    registrationEnd: event.registrationEnd || "",
    sections: event.sections || [],
    tickets: event.tickets.map(({ id, name, capacity }) => ({ id, name, capacity })),
  };
}

function App() {
  const [path, setPath] = useState(window.location.pathname);
  const [token, setToken] = useState(localStorage.getItem(TOKEN_KEY) || "");
  const [auth, setAuth] = useState<Auth | null>(() => {
    const saved = localStorage.getItem(ORG_KEY);
    return saved ? JSON.parse(saved) as Auth : null;
  });

  useEffect(() => {
    const onPopState = () => setPath(window.location.pathname);
    const onSessionExpired = () => {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(ORG_KEY);
      setToken("");
      setAuth(null);
    };
    window.addEventListener("popstate", onPopState);
    window.addEventListener(SESSION_EXPIRED_EVENT, onSessionExpired);
    return () => {
      window.removeEventListener("popstate", onPopState);
      window.removeEventListener(SESSION_EXPIRED_EVENT, onSessionExpired);
    };
  }, []);

  const eventRoute = path.match(/^\/event\/([^/]+)$/);
  if (eventRoute) return <PublicEvent slug={decodeURIComponent(eventRoute[1])} />;
  if (!token || !auth) return <AuthPage onAuthenticated={(value) => {
    localStorage.setItem(TOKEN_KEY, value.token);
    localStorage.setItem(ORG_KEY, JSON.stringify(value));
    setToken(value.token);
    setAuth(value);
  }} />;
  const logout = () => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(ORG_KEY);
    setToken("");
    setAuth(null);
  };
  if (auth.role === "ADMIN") return <AdminPanel auth={auth} token={token} onLogout={logout} />;
  const updateOrganizationLogo = (organizationLogoUrl: string) => {
    setAuth((current) => {
      if (!current) return current;
      const updated = { ...current, organizationLogoUrl };
      localStorage.setItem(ORG_KEY, JSON.stringify(updated));
      return updated;
    });
  };
  return <Dashboard auth={auth} token={token} onLogout={logout} onOrganizationLogoChange={updateOrganizationLogo} />;
}

function AuthPage({ onAuthenticated }: { onAuthenticated: (auth: Auth) => void }) {
  const [signup, setSignup] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    const form = new FormData(event.currentTarget);
    const logoFile = form.get("logo");
    const payload = Object.fromEntries([...form.entries()].filter(([key]) => key !== "logo"));
    let createdAccount: Auth | null = null;
    try {
      const auth = await api<Auth>(`/auth/${signup ? "signup" : "login"}`, undefined, {
        method: "POST", body: JSON.stringify(payload),
      });
      if (signup) createdAccount = auth;
      if (signup && logoFile instanceof File && logoFile.size > 0) {
        const result = await uploadImage<{ logoUrl: string }>(
          "/organization/logo", auth.token, logoFile, "Organization logo upload failed.",
        );
        auth.organizationLogoUrl = result.logoUrl;
      }
      onAuthenticated(auth);
    } catch (reason) {
      const message = reason instanceof Error ? reason.message : "Unable to sign in.";
      if (createdAccount) {
        setSignup(false);
        setError(`Your account was created, but the logo upload failed. Sign in to try again. ${message}`);
      } else {
        setError(message);
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-story">
        <a className="brand brand-light" href="/">gather<span>.</span></a>
        <div>
          <span className="eyebrow">YOUR EVENT, YOUR MOMENT</span>
          <h1>Bring people<br />together.</h1>
          <p>One calm place to create beautiful event pages, welcome guests, and keep every detail in hand.</p>
        </div>
        <div className="story-foot"><span>01 — Create</span><span>02 — Invite</span><span>03 — Gather</span></div>
      </section>
      <section className="auth-panel">
        <div className="auth-form-wrap">
          <span className="eyebrow">{signup ? "START SOMETHING GOOD" : "WELCOME BACK"}</span>
          <h2>{signup ? "Create your workspace" : "Sign in to Gather"}</h2>
          <p className="muted">{signup ? "Set up your organization to get started." : "Your next great event is waiting."}</p>
          <form onSubmit={submit} className="stack-form">
            {signup && <label>Organization name<input name="name" required maxLength={120} /></label>}
            <label>Email address<input name="email" type="email" required autoComplete="email" /></label>
            {signup && <label>Phone<input name="phone" type="tel" required maxLength={30} /></label>}
            <label>Password<input name="password" type="password" required minLength={signup ? 8 : undefined} maxLength={72} autoComplete={signup ? "new-password" : "current-password"} /></label>
            {signup && <label>Organization logo (optional)<input name="logo" type="file" accept="image/png,image/jpeg" /></label>}
            {signup && <label>About your organization<textarea name="description" rows={3} maxLength={2000} /></label>}
            {error && <p className="error-message" role="alert">{error}</p>}
            <button className="button button-primary full-button" disabled={busy}>{busy ? "Please wait…" : signup ? "Create account" : "Sign in"} <span>→</span></button>
          </form>
          <p className="switch-auth">{signup ? "Already have an account?" : "New to Gather?"} <button type="button" onClick={() => { setSignup(!signup); setError(""); }}>{signup ? "Sign in" : "Create an account"}</button></p>
        </div>
      </section>
    </main>
  );
}

type AdminStats = { organizations: number; activeOrganizations: number; events: number; publishedEvents: number; registrations: number };
type AdminOrganization = { id: number; name: string; email: string; phone: string; createdAt: string; active: boolean; events: number; registrations: number };
type AdminEvent = { id: number; name: string; slug: string; organizationName: string; organizationEmail: string; eventDate: string; published: boolean; closed: boolean; cancelled: boolean; registrations: number };

function AdminPanel({ auth, token, onLogout }: { auth: Auth; token: string; onLogout: () => void }) {
  const [stats, setStats] = useState<AdminStats | null>(null);
  const [organizations, setOrganizations] = useState<AdminOrganization[]>([]);
  const [events, setEvents] = useState<AdminEvent[]>([]);
  const [tab, setTab] = useState<"organizations" | "events">("organizations");
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    setLoading(true);
    Promise.all([
      api<AdminStats>("/admin/overview", token),
      api<AdminOrganization[]>("/admin/organizations", token),
      api<AdminEvent[]>("/admin/events", token),
    ]).then(([overview, orgRows, eventRows]) => {
      setStats(overview);
      setOrganizations(orgRows);
      setEvents(eventRows);
    }).catch((reason) => setError(reason instanceof Error ? reason.message : "Admin dashboard could not load."))
      .finally(() => setLoading(false));
  }, [token, revision]);

  async function setOrganizationActive(row: AdminOrganization) {
    if (row.active && !window.confirm(`Suspend ${row.name}? Its organizers will lose access and its public event pages will be hidden.`)) return;
    try {
      await api(`/admin/organizations/${row.id}/status`, token, {
        method: "PATCH", body: JSON.stringify({ active: !row.active }),
      });
      setRevision((value) => value + 1);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Organization status could not change.");
    }
  }

  async function updateEvent(row: AdminEvent, patch: Partial<Pick<AdminEvent, "published" | "closed" | "cancelled">>) {
    try {
      await api(`/admin/events/${row.id}/state`, token, {
        method: "PATCH", body: JSON.stringify({
          published: patch.published ?? row.published,
          closed: patch.closed ?? row.closed,
          cancelled: patch.cancelled ?? row.cancelled,
        }),
      });
      setRevision((value) => value + 1);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Event status could not change.");
    }
  }

  const filteredOrganizations = organizations.filter((row) =>
    `${row.name} ${row.email}`.toLowerCase().includes(search.trim().toLowerCase()));
  const filteredEvents = events.filter((row) =>
    `${row.name} ${row.organizationName} ${row.organizationEmail}`.toLowerCase().includes(search.trim().toLowerCase()));

  return <div className="dashboard-shell">
    <aside className="sidebar">
      <a className="brand" href="/">gather<span>.</span></a>
      <div className="workspace-label">PLATFORM</div>
      <div className="org-card"><span className="org-avatar">A</span><div><strong>{auth.name}</strong><small>Platform admin</small></div></div>
      <nav className="side-nav">
        <button className={tab === "organizations" ? "nav-link selected" : "nav-link"} onClick={() => { setTab("organizations"); setSearch(""); }}><span>◫</span> Organizations</button>
        <button className={tab === "events" ? "nav-link selected" : "nav-link"} onClick={() => { setTab("events"); setSearch(""); }}><span>✳</span> Events</button>
      </nav>
      <div className="sidebar-bottom"><button className="nav-link logout" onClick={onLogout}><span>↗</span> Sign out</button></div>
    </aside>
    <nav className="admin-mobile-nav">
      <button className={tab === "organizations" ? "selected" : ""} onClick={() => { setTab("organizations"); setSearch(""); }}>Organizations</button>
      <button className={tab === "events" ? "selected" : ""} onClick={() => { setTab("events"); setSearch(""); }}>Events</button>
      <button className="mobile-signout" onClick={onLogout}>Sign out</button>
    </nav>
    <main className="dashboard-main">
      <header className="topbar"><span className="breadcrumb">Platform <span>/</span> Administration</span><span className="today-label">{auth.email}</span></header>
      <section className="overview admin-overview">
        <div className="page-heading"><div><span className="eyebrow">PLATFORM CONTROL</span><h1>Administration</h1><p>Review organizations, events, and platform activity.</p></div></div>
        {error && <div className="notice error-message" role="alert">{error}<button onClick={() => setError("")}>×</button></div>}
        {loading ? <div className="loading-card">Loading platform data…</div> : stats && <>
          <div className="stat-grid admin-stat-grid">
            <StatCard label="Organizations" value={stats.organizations} note={`${stats.activeOrganizations} active`} icon="◫" />
            <StatCard label="Events" value={stats.events} note={`${stats.publishedEvents} published`} icon="✳" tone="violet" />
            <StatCard label="Registrations" value={stats.registrations} note="Across all organizations" icon="♧" tone="orange" />
          </div>
          <section className="panel admin-table-panel">
            <div className="panel-heading admin-list-heading">
              <div><h2>{tab === "organizations" ? "Organizations" : "All events"}</h2><p>{tab === "organizations" ? "Manage platform access for each workspace." : "Review public events and publishing state."}</p></div>
              <input aria-label="Search platform records" placeholder="Search..." value={search} onChange={(e) => setSearch(e.target.value)} />
            </div>
            <div className="table-scroll">
              {tab === "organizations" ? <table><thead><tr><th>Organization</th><th>Email</th><th>Joined</th><th>Events</th><th>Registrations</th><th>Status</th><th>Action</th></tr></thead><tbody>
                {filteredOrganizations.map((row) => <tr key={row.id}><td>{row.name}</td><td>{row.email}</td><td>{new Date(row.createdAt).toLocaleDateString()}</td><td>{row.events}</td><td>{row.registrations}</td><td><span className={row.active ? "status status-live" : "status"}>{row.active ? "Active" : "Suspended"}</span></td><td><button className="admin-action" onClick={() => void setOrganizationActive(row)}>{row.active ? "Suspend" : "Reactivate"}</button></td></tr>)}
              </tbody></table> : <table><thead><tr><th>Event</th><th>Organization</th><th>Date</th><th>Registrations</th><th>Status</th><th>Action</th></tr></thead><tbody>
                {filteredEvents.map((row) => <tr key={row.id}><td>{row.name}</td><td>{row.organizationName}<small className="admin-secondary">{row.organizationEmail}</small></td><td>{new Date(`${row.eventDate}T12:00:00`).toLocaleDateString()}</td><td>{row.registrations}</td><td><span className={row.published && !row.closed && !row.cancelled ? "status status-live" : "status"}>{row.cancelled ? "Cancelled" : row.closed ? "Closed" : row.published ? "Published" : "Draft"}</span></td><td>{row.cancelled ? <button className="admin-action" onClick={() => void updateEvent(row, { cancelled: false, closed: false })}>Restore</button> : <><button className="admin-action" onClick={() => void updateEvent(row, { published: !row.published })}>{row.published ? "Unpublish" : "Publish"}</button><button className="admin-action" onClick={() => void updateEvent(row, { closed: !row.closed })}>{row.closed ? "Reopen" : "Close"}</button><button className="admin-action" onClick={() => void updateEvent(row, { cancelled: true, closed: true })}>Cancel</button></>}{row.published && <a className="admin-action-link" href={`/event/${row.slug}`} target="_blank" rel="noreferrer">View</a>}</td></tr>)}
              </tbody></table>}
              {((tab === "organizations" && filteredOrganizations.length === 0) || (tab === "events" && filteredEvents.length === 0)) && <p className="small-empty">No matching records.</p>}
            </div>
          </section>
        </>}
      </section>
    </main>
  </div>;
}

function Dashboard({ auth, token, onLogout, onOrganizationLogoChange }: {
  auth: Auth; token: string; onLogout: () => void; onOrganizationLogoChange: (logoUrl: string) => void;
}) {
  const [data, setData] = useState<DashboardData | null>(null);
  const [mode, setMode] = useState<"home" | "editor" | "participants">("home");
  const [eventId, setEventId] = useState<number | null>(null);
  const [revision, setRevision] = useState(0);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    api<DashboardData>("/dashboard", token).then(setData).catch((reason) => {
      setError(reason instanceof Error ? reason.message : "Dashboard could not load.");
    }).finally(() => setLoading(false));
  }, [token, revision]);

  async function toggleState(event: EventSummary, action: "publish" | "close" | "cancel") {
    setError("");
    if (action === "cancel" && !event.cancelled &&
        !window.confirm(`Cancel "${event.name}"? Its public page will no longer accept registrations.`)) return;
    try {
      const state = action === "cancel"
        ? { published: event.published, closed: true, cancelled: true }
        : action === "publish" && event.cancelled
          ? { published: event.published, closed: false, cancelled: false }
        : action === "close"
          ? { published: event.published, closed: !event.closed, cancelled: false }
          : { published: !event.published, closed: false, cancelled: false };
      await api(`/events/${event.id}/state`, token, {
        method: "PATCH", body: JSON.stringify(state),
      });
      setRevision((value) => value + 1);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not update event.");
    }
  }

  async function deleteEvent(event: EventSummary) {
    if (!window.confirm(`Delete "${event.name}"? Events with registrations cannot be deleted.`)) return;
    try {
      await api(`/events/${event.id}`, token, { method: "DELETE" });
      setRevision((value) => value + 1);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Event could not be deleted.");
    }
  }

  const selectedEvent = data?.events.find((event) => event.id === eventId);
  const today = localDate(0);
  const [organizationLogoUrl, setOrganizationLogoUrl] = useState(auth.organizationLogoUrl);
  const [logoError, setLogoError] = useState("");

  async function uploadOrganizationLogo(file?: File) {
    if (!file) return;
    setLogoError("");
    try {
      const result = await uploadImage<{ logoUrl: string }>(
        "/organization/logo", token, file, "Organization logo upload failed.",
      );
      setOrganizationLogoUrl(result.logoUrl);
      onOrganizationLogoChange(result.logoUrl);
    } catch (reason) {
      setLogoError(reason instanceof Error ? reason.message : "Organization logo upload failed.");
    }
  }
  return (
    <div className="dashboard-shell">
      <aside className="sidebar">
        <a className="brand" href="/">gather<span>.</span></a>
        <div className="workspace-label">WORKSPACE</div>
        <div className="org-card">{organizationLogoUrl ? <img className="org-avatar org-logo" src={organizationLogoUrl} alt="" /> : <span className="org-avatar">{auth.name.charAt(0).toUpperCase()}</span>}<div><strong>{auth.name}</strong><small>Organization</small><label className="logo-change">Change logo<input type="file" accept="image/png,image/jpeg" onChange={(e) => void uploadOrganizationLogo(e.target.files?.[0])} /></label></div></div>
        <nav className="side-nav">
          <button className={mode === "home" ? "nav-link selected" : "nav-link"} onClick={() => setMode("home")}><span>◫</span> Overview</button>
          <button className="nav-link" onClick={() => { setEventId(null); setMode("editor"); }}><span>＋</span> Create event</button>
        </nav>
        <button className="mobile-logout" onClick={onLogout} aria-label="Sign out">↗</button>
        <div className="sidebar-bottom">
          <div className="help-note"><span>✦</span><strong>Make it memorable</strong><small>Great events start with a clear page.</small></div>
          <button className="nav-link logout" onClick={onLogout}><span>↗</span> Sign out</button>
        </div>
      </aside>
      <main className="dashboard-main">
        <header className="topbar"><span className="breadcrumb">Workspace <span>/</span> {mode === "home" ? "Overview" : mode === "editor" ? "Event builder" : "Participants"}</span><div className="top-actions"><span className="today-label">{new Date().toLocaleDateString(undefined, { weekday: "short", month: "short", day: "numeric" })}</span><span className="profile-dot">{auth.name.charAt(0).toUpperCase()}</span></div></header>
        {error && <div className="notice error-message" role="alert">{error}<button onClick={() => setError("")}>×</button></div>}
        {logoError && <div className="notice error-message" role="alert">{logoError}<button onClick={() => setLogoError("")}>×</button></div>}
        {mode === "editor" ? <EventEditor token={token} auth={auth} eventId={eventId} onCancel={() => setMode("home")} onSaved={() => { setMode("home"); setRevision((value) => value + 1); }} /> :
          mode === "participants" && selectedEvent ? <Participants token={token} event={selectedEvent} onBack={() => setMode("home")} /> :
          <section className="overview">
            <div className="page-heading"><div><span className="eyebrow">YOUR EVENT STUDIO</span><h1>{greeting()}, {auth.name.split(" ")[0]} <span className="wave">✦</span></h1><p>Here’s what’s happening across your events.</p></div><button className="button button-primary" onClick={() => { setEventId(null); setMode("editor"); }}>＋ Create an event</button></div>
            {loading ? <div className="loading-card">Loading your workspace…</div> : data && <>
              <div className="stat-grid">
                <StatCard label="All events" value={data.totalEvents} note="Across your workspace" icon="◫" />
                <StatCard label="Published" value={data.activeEvents} note="Currently live" icon="↗" tone="violet" />
                <StatCard label="Registrations" value={data.totalRegistrations} note="Guests who said yes" icon="♧" tone="orange" />
              </div>
              <div className="content-grid">
                <section className="panel events-panel">
                  <div className="panel-heading"><div><h2>Your events</h2><p>Build, publish, and manage your gatherings.</p></div><span className="count-pill">{data.events.length} total</span></div>
                  {data.events.length === 0 ? <div className="empty-state"><div className="empty-icon">✳</div><h3>Your first event starts here</h3><p>Create a landing page and invite your guests in.</p><button className="button button-outline" onClick={() => { setEventId(null); setMode("editor"); }}>Create your first event</button></div> :
                    <div className="event-groups">
                      <EventGroup title="Upcoming events" events={data.events.filter((event) => event.eventDate >= today).sort((a, b) => a.eventDate.localeCompare(b.eventDate))} onEdit={(id) => { setEventId(id); setMode("editor"); }} onGuests={(id) => { setEventId(id); setMode("participants"); }} onState={toggleState} onDelete={deleteEvent} />
                      <EventGroup title="Past events" events={data.events.filter((event) => event.eventDate < today).sort((a, b) => b.eventDate.localeCompare(a.eventDate))} onEdit={(id) => { setEventId(id); setMode("editor"); }} onGuests={(id) => { setEventId(id); setMode("participants"); }} onState={toggleState} onDelete={deleteEvent} />
                    </div>}
                </section>
                <section className="panel recent-panel"><div className="panel-heading"><div><h2>Recent guests</h2><p>Your newest registrations.</p></div><span className="panel-mark">↗</span></div>
                  {data.recentRegistrations.length === 0 ? <div className="small-empty">Your guest list will show up here once people register.</div> :
                    <div className="guest-list">{data.recentRegistrations.map((person) => <div className="guest-row" key={person.registrationId}><span className="guest-avatar">{(person.answers.full_name || "?").charAt(0).toUpperCase()}</span><div><strong>{person.answers.full_name || "Guest"}</strong><small>{person.answers.email || "No email"} · {person.ticketCategory}</small></div></div>)}</div>}
                </section>
              </div>
            </>}
          </section>}
      </main>
    </div>
  );
}

function StatCard({ label, value, note, icon, tone = "" }: { label: string; value: number; note: string; icon: string; tone?: string }) {
  return <article className={`stat-card ${tone}`}><div className="stat-top"><span>{label}</span><span className="stat-icon">{icon}</span></div><strong>{value.toLocaleString()}</strong><small>{note}</small></article>;
}

function EventGroup({ title, events, onEdit, onGuests, onState, onDelete }: {
  title: string; events: EventSummary[]; onEdit: (id: number) => void; onGuests: (id: number) => void;
  onState: (event: EventSummary, action: "publish" | "close" | "cancel") => void; onDelete: (event: EventSummary) => void;
}) {
  return <section className="event-group"><h3>{title}<span>{events.length}</span></h3>{events.length === 0 ? <p className="group-empty">Nothing here yet.</p> :
    events.map((event) => <article className="event-row" key={event.id}>
      <div className="event-date"><strong>{new Date(`${event.eventDate}T12:00:00`).toLocaleDateString(undefined, { day: "2-digit" })}</strong><span>{new Date(`${event.eventDate}T12:00:00`).toLocaleDateString(undefined, { month: "short" }).toUpperCase()}</span></div>
      <div className="event-info"><div className="event-title-line"><h3>{event.name}</h3><span className={event.published && !event.closed && !event.cancelled ? "status status-live" : "status"}>{event.cancelled ? "Cancelled" : event.closed ? "Closed" : event.published ? "Live" : "Draft"}</span></div><p>{event.category} <span>·</span> {event.venue}</p><small>{event.registrations} registered <span>·</span> {event.remaining} seats left</small></div>
      <div className="event-actions">{event.published && <a href={`/event/${event.slug}`} target="_blank" rel="noreferrer">View page</a>}<button onClick={() => onEdit(event.id)}>Edit</button><button onClick={() => onGuests(event.id)}>Guests</button>{!event.cancelled && <><button onClick={() => onState(event, "publish")}>{event.published ? "Unpublish" : "Publish"}</button><button onClick={() => onState(event, "close")}>{event.closed ? "Reopen" : "Close"}</button><button onClick={() => onState(event, "cancel")}>Cancel event</button></>}{event.cancelled && <button onClick={() => onState(event, "publish")}>Restore</button>}<button onClick={() => onDelete(event)}>Delete</button></div>
    </article>)}
  </section>;
}

function EventEditor({ token, auth, eventId, onCancel, onSaved }: {
  token: string; auth: Auth; eventId: number | null; onCancel: () => void; onSaved: () => void;
}) {
  const [draft, setDraft] = useState<Draft>(() => defaultDraft(auth));
  const [savedEventId, setSavedEventId] = useState(eventId);
  const [bannerFile, setBannerFile] = useState<File | null>(null);
  const [logoFile, setLogoFile] = useState<File | null>(null);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(eventId !== null);
  const [error, setError] = useState("");
  const [preview, setPreview] = useState(false);

  useEffect(() => {
    setLoading(eventId !== null);
    setError("");
    setPreview(false);
    setSavedEventId(eventId);
    setBannerFile(null);
    setLogoFile(null);
    if (eventId === null) {
      setDraft(defaultDraft(auth));
      return;
    }
    let active = true;
    api<EventDetail>(`/events/${eventId}`, token).then((event) => {
      if (active) setDraft(draftFromEvent(event));
    }).catch((reason) => {
      if (active) setError(reason instanceof Error ? reason.message : "Event could not load.");
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [eventId, token]);

  useEffect(() => {
    setDraft((current) => ({ ...current, organizationLogoUrl: auth.organizationLogoUrl }));
  }, [auth.organizationLogoUrl]);

  const bannerPreviewUrl = useObjectUrl(bannerFile);
  const logoPreviewUrl = useObjectUrl(logoFile);

  function setValue<K extends keyof Draft>(key: K, value: Draft[K]) {
    setDraft((current) => ({ ...current, [key]: value }));
  }

  async function save(publish: boolean) {
    setBusy(true);
    setError("");
    try {
      const payload = {
        ...draft,
        bannerUrl: undefined,
        logoUrl: undefined,
        organizationLogoUrl: undefined,
        registrationStart: draft.registrationStart || null,
        registrationEnd: draft.registrationEnd || null,
      };
      const event = await api<EventDetail>(savedEventId ? `/events/${savedEventId}` : "/events", token, {
        method: savedEventId ? "PUT" : "POST", body: JSON.stringify(payload),
      });
      setSavedEventId(event.id);
      setDraft((current) => ({
        ...current,
        tickets: event.tickets.map(({ id, name, capacity }) => ({ id, name, capacity })),
      }));
      for (const [file, endpoint, responseKey] of [
        [bannerFile, "banner", "bannerUrl"],
        [logoFile, "logo", "logoUrl"],
      ] as const) {
        if (!file) continue;
        const result = await uploadImage<Record<string, string>>(
          `/events/${event.id}/${endpoint}`, token, file, "Image upload failed.",
        );
        setDraft((current) => ({ ...current, [responseKey]: result[responseKey] }));
        if (endpoint === "banner") setBannerFile(null);
        else setLogoFile(null);
      }
      if (publish) {
        await api(`/events/${event.id}/state`, token, {
          method: "PATCH", body: JSON.stringify({ published: true, closed: false, cancelled: false }),
        });
      }
      onSaved();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Event could not be saved.");
    } finally {
      setBusy(false);
    }
  }

  if (loading) return <div className="loading-card">Opening your event…</div>;
  if (preview) return <Preview draft={{
    ...draft,
    bannerUrl: bannerPreviewUrl || draft.bannerUrl,
    logoUrl: logoPreviewUrl || draft.logoUrl,
  }} onBack={() => setPreview(false)} />;

  return <section className="editor-page">
    <div className="editor-heading"><div><button className="back-link" onClick={onCancel}>← Back to overview</button><span className="eyebrow">THE EVENT BUILDER</span><h1>{eventId ? "Shape your event" : "Create your event"}</h1><p>Fill in the details, build your page, and welcome your guests.</p></div><button className="button button-outline" onClick={() => setPreview(true)}>◉ Preview page</button></div>
    {error && <p className="error-message notice" role="alert">{error}</p>}
    <form className="editor-layout" onSubmit={(event) => { event.preventDefault(); void save(false); }}>
      <div className="editor-column">
        <section className="builder-card"><div className="builder-title"><span className="step-number">01</span><div><h2>Event details</h2><p>The essential information guests need.</p></div></div>
          <div className="form-grid">
            <label className="span-two"><span>Event name<span className="required-mark"> *</span></span><input required maxLength={160} value={draft.name} onChange={(e) => setValue("name", e.target.value)} placeholder="e.g. Northstar Design Summit" /></label>
            <label><span>Category<span className="required-mark"> *</span></span><select required value={draft.category} onChange={(e) => setValue("category", e.target.value)}>{["Conference", "Workshop", "Meetup", "Networking", "Festival", "Other"].map((item) => <option key={item}>{item}</option>)}</select></label>
            <label><span>Venue<span className="required-mark"> *</span></span><input required value={draft.venue} onChange={(e) => setValue("venue", e.target.value)} placeholder="Venue or online link" /></label>
            <label><span>Event date<span className="required-mark"> *</span></span><input type="date" required value={draft.eventDate} onChange={(e) => setValue("eventDate", e.target.value)} /></label>
            <div className="time-pair"><label><span>Starts<span className="required-mark"> *</span></span><input type="time" required value={draft.startTime} onChange={(e) => setValue("startTime", e.target.value)} /></label><label><span>Ends<span className="required-mark"> *</span></span><input type="time" required value={draft.endTime} onChange={(e) => setValue("endTime", e.target.value)} /></label></div>
            <label className="span-two"><span>Short description<span className="required-mark"> *</span></span><textarea required rows={3} maxLength={2000} value={draft.description} onChange={(e) => setValue("description", e.target.value)} placeholder="What makes this event special?" /></label>
            <label><span>Organizer name<span className="required-mark"> *</span></span><input required value={draft.organizerName} onChange={(e) => setValue("organizerName", e.target.value)} /></label>
            <label><span>Contact email<span className="required-mark"> *</span></span><input required type="email" value={draft.contactEmail} onChange={(e) => setValue("contactEmail", e.target.value)} /></label>
            <label>Registration opens<input type="date" value={draft.registrationStart} onChange={(e) => setValue("registrationStart", e.target.value)} /></label>
            <label>Registration closes<input type="date" value={draft.registrationEnd} onChange={(e) => setValue("registrationEnd", e.target.value)} /></label>
            <label className="checkbox-line span-two"><input type="checkbox" checked={draft.online} onChange={(e) => setValue("online", e.target.checked)} /> This is an online event</label>
          </div>
        </section>
        <section className="builder-card"><div className="builder-title"><span className="step-number">02</span><div><h2>Landing page</h2><p>Build a simple, personal event page.</p></div></div>
          <label><span>Page headline<span className="required-mark"> *</span></span><input required maxLength={180} value={draft.pageHeading} onChange={(e) => setValue("pageHeading", e.target.value)} /></label>
          <label className="banner-upload">Event banner (PNG or JPEG, up to 5 MB)<input type="file" accept="image/png,image/jpeg" onChange={(e) => setBannerFile(e.target.files?.[0] || null)} />{bannerFile && <small>Selected: {bannerFile.name}</small>}{(bannerPreviewUrl || draft.bannerUrl) && <img src={bannerPreviewUrl || draft.bannerUrl || ""} alt="Event banner preview" />}</label>
          <label className="banner-upload">Event logo (PNG or JPEG, up to 5 MB)<input type="file" accept="image/png,image/jpeg" onChange={(e) => setLogoFile(e.target.files?.[0] || null)} />{logoFile && <small>Selected: {logoFile.name}</small>}{(logoPreviewUrl || draft.logoUrl) && <img className="event-logo-preview" src={logoPreviewUrl || draft.logoUrl || ""} alt="Event logo preview" />}</label>
          <div className="section-builder">{draft.sections.map((section, index) => <div className="section-edit" key={`${section.key}-${index}`}>
            <div className="section-edit-head"><span className="drag-number">{String(index + 1).padStart(2, "0")}</span><input aria-label="Section title" required value={section.title} onChange={(e) => setValue("sections", draft.sections.map((item, i) => i === index ? { ...item, title: e.target.value } : item))} /><span className="required-mark" aria-label="Required">*</span><label className="toggle"><input type="checkbox" checked={section.enabled} onChange={(e) => setValue("sections", draft.sections.map((item, i) => i === index ? { ...item, enabled: e.target.checked } : item))} /><span /></label><button className="icon-button" type="button" aria-label="Move section up" disabled={index === 0} onClick={() => moveSection(index, -1, draft, setValue)}>↑</button><button className="icon-button" type="button" aria-label="Move section down" disabled={index === draft.sections.length - 1} onClick={() => moveSection(index, 1, draft, setValue)}>↓</button><button className="icon-button remove" type="button" aria-label="Remove section" onClick={() => setValue("sections", draft.sections.filter((_, i) => i !== index))}>×</button></div>
            <textarea required={section.enabled} value={section.content} rows={2} placeholder="Write the content for this section…" onChange={(e) => setValue("sections", draft.sections.map((item, i) => i === index ? { ...item, content: e.target.value } : item))} />
          </div>)}
          <button className="text-button" type="button" onClick={() => setValue("sections", [...draft.sections, { key: `section_${Date.now()}`, title: "New section", content: "", enabled: true }])}>＋ Add page section</button></div>
          <div className="color-row"><label>Primary color<input type="color" value={draft.primaryColor} onChange={(e) => setValue("primaryColor", e.target.value)} /></label><label>Accent color<input type="color" value={draft.accentColor} onChange={(e) => setValue("accentColor", e.target.value)} /></label><label>Page font<select value={draft.fontFamily} onChange={(e) => setValue("fontFamily", e.target.value)}><option>DM Sans</option><option>Manrope</option><option>Georgia</option></select></label></div>
        </section>
      </div>
      <div className="editor-column">
        <section className="builder-card"><div className="builder-title"><span className="step-number">03</span><div><h2>Registration form</h2><p>For each question, enter the label guests will see, choose an answer type, and mark it required or optional.</p></div></div>
          <div className="field-list">{draft.fields.map((field, index) => <div className="field-edit" key={`${field.key}-${index}`}>
            <div className="field-top"><span className="field-grip">⋮⋮</span><label className="field-question-label">Field label (shown to guests)<input aria-label="Field label shown to guests" placeholder={fieldLabelPlaceholders[field.type] || "e.g. Guest information"} required value={field.label} onChange={(e) => updateField(index, { label: e.target.value }, draft, setValue)} /></label>{field.required && <span className="required-mark" aria-label="Required for guests">*</span>}<button className="icon-button remove" type="button" aria-label="Remove question" disabled={["full_name", "email"].includes(field.key)} onClick={() => setValue("fields", draft.fields.filter((_, i) => i !== index))}>×</button></div>
            <label className="field-options">Answer type<select aria-label="Answer type" value={field.type} onChange={(e) => updateField(index, { type: e.target.value, options: ["DROPDOWN", "RADIO", "CHECKBOX"].includes(e.target.value) ? field.options.length ? field.options : ["Option 1", "Option 2"] : [] }, draft, setValue)}>{fieldTypes.map((type) => <option key={type} value={type}>{fieldTypeLabels[type]}</option>)}</select></label>
            <label className="checkbox-line field-required"><input type="checkbox" checked={field.required} onChange={(e) => updateField(index, { required: e.target.checked }, draft, setValue)} />Required for guests (leave unchecked to make optional)</label>
            {["DROPDOWN", "RADIO", "CHECKBOX"].includes(field.type) && <label className="field-choice-options">Answer choices (one per line)<textarea rows={2} aria-label="Answer choices, one per line" value={field.options.join("\n")} onChange={(e) => updateField(index, { options: e.target.value.split("\n").filter((option) => option.trim()) }, draft, setValue)} placeholder={"e.g. Vegetarian\nVegan\nNo preference"} /></label>}
          </div>)}</div>
          <button className="text-button" type="button" onClick={() => setValue("fields", [...draft.fields, { key: `guest_field_${Date.now()}`, label: "", type: "SHORT_TEXT", required: false, options: [] }])}>＋ Add a question</button>
        </section>
        <section className="builder-card"><div className="builder-title"><span className="step-number">04</span><div><h2>Ticket categories</h2><p>Free tickets with a capacity limit.</p></div></div>
          <div className="ticket-list">{draft.tickets.map((ticket, index) => <div className="ticket-edit" key={ticket.id || index}><label><span>Category name<span className="required-mark"> *</span></span><input required value={ticket.name} onChange={(e) => updateTicket(index, { name: e.target.value }, draft, setValue)} /></label><label><span>Seats<span className="required-mark"> *</span></span><input type="number" min={1} required value={ticket.capacity} onChange={(e) => updateTicket(index, { capacity: Number(e.target.value) }, draft, setValue)} /></label><button className="icon-button remove" type="button" aria-label="Remove ticket" disabled={draft.tickets.length === 1} onClick={() => setValue("tickets", draft.tickets.filter((_, i) => i !== index))}>×</button></div>)}</div>
          <button className="text-button" type="button" onClick={() => setValue("tickets", [...draft.tickets, { name: "New category", capacity: 50 }])}>＋ Add a ticket category</button>
        </section>
        <div className="save-bar"><button className="button button-outline" type="button" onClick={onCancel}>Cancel</button><button className="button button-primary" type="submit" disabled={busy}>{busy ? "Saving…" : "Save as draft"}</button><button className="button button-dark" type="button" disabled={busy} onClick={() => void save(true)}>{busy ? "Saving…" : "Publish event"} <span>→</span></button></div>
      </div>
    </form>
  </section>;
}

function moveSection(index: number, direction: number, draft: Draft, setValue: <K extends keyof Draft>(key: K, value: Draft[K]) => void) {
  const sections = [...draft.sections];
  const target = index + direction;
  [sections[index], sections[target]] = [sections[target], sections[index]];
  setValue("sections", sections);
}

function useObjectUrl(file: File | null) {
  const [url, setUrl] = useState("");
  useEffect(() => {
    if (!file) {
      setUrl("");
      return;
    }
    const objectUrl = URL.createObjectURL(file);
    setUrl(objectUrl);
    return () => URL.revokeObjectURL(objectUrl);
  }, [file]);
  return url;
}

function updateField(index: number, patch: Partial<Field>, draft: Draft, setValue: <K extends keyof Draft>(key: K, value: Draft[K]) => void) {
  setValue("fields", draft.fields.map((field, i) => i === index ? { ...field, ...patch } : field));
}

function updateTicket(index: number, patch: Partial<Ticket>, draft: Draft, setValue: <K extends keyof Draft>(key: K, value: Draft[K]) => void) {
  setValue("tickets", draft.tickets.map((ticket, i) => i === index ? { ...ticket, ...patch } : ticket));
}

function Preview({ draft, onBack }: { draft: Draft; onBack: () => void }) {
  return <div className="preview-wrap" style={{ "--primary": draft.primaryColor, "--accent": draft.accentColor, "--font-family": draft.fontFamily } as CSSProperties}>
    <div className="preview-banner"><span className="preview-label">LIVE PREVIEW</span><button className="button button-outline" onClick={onBack}>← Back to builder</button></div>
    {draft.bannerUrl && <img className="public-banner" src={draft.bannerUrl} alt="Event banner" />}
    <PublicHero draft={draft} />
    <main className="public-content"><div className="public-sections">{draft.sections.filter((section) => section.enabled).map((section) => <section key={section.key}><span className="eyebrow">{section.title.toUpperCase()}</span><h2>{section.title}</h2><p>{section.content || "Your event details will appear here."}</p></section>)}</div><aside className="register-card"><span className="eyebrow">SAVE YOUR SEAT</span><h2>Join us there.</h2><p>Free registration · Limited capacity</p><button className="button button-primary full-button" onClick={onBack}>Registration form →</button></aside></main>
  </div>;
}

function PublicHero({ draft, event }: { draft?: Draft; event?: EventDetail }) {
  const name = event?.name || draft?.name || "Your event name";
  const headline = event?.pageHeading || draft?.pageHeading || name;
  const description = event?.description || draft?.description || "Your event description will appear here.";
  const date = event?.eventDate || draft?.eventDate;
  const time = event?.startTime || draft?.startTime;
  const venue = event?.venue || draft?.venue || "Your venue";
  const logo = event?.logoUrl || draft?.logoUrl;
  const organizationLogo = event?.organizationLogoUrl || draft?.organizationLogoUrl;
  return <header className="public-hero"><div className="public-hero-inner">{logo && <img className="event-logo" src={logo} alt={`${name} logo`} />}{organizationLogo && <img className="organization-logo" src={organizationLogo} alt={`${event?.organizerName || draft?.organizerName || "Organizer"} logo`} />}<span className="eyebrow">YOU’RE INVITED · {event?.category || draft?.category || "GATHERING"}</span><h1>{headline}</h1><p>{description}</p><div className="hero-meta"><span>▣ {date ? new Date(`${date}T12:00:00`).toLocaleDateString(undefined, { month: "long", day: "numeric", year: "numeric" }) : "Date coming soon"}</span><span>◷ {time || "Time coming soon"}</span><span>⌖ {venue}</span></div><span className="hero-orbit orbit-one" /><span className="hero-orbit orbit-two" /></div></header>;
}

function PublicEvent({ slug }: { slug: string }) {
  const [event, setEvent] = useState<EventDetail | null>(null);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [ticketId, setTicketId] = useState<number | "">("");
  const [confirmation, setConfirmation] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    api<EventDetail>(`/public/events/${encodeURIComponent(slug)}`).then(setEvent)
      .catch((reason) => setError(reason instanceof Error ? reason.message : "This event could not be found."))
      .finally(() => setLoading(false));
  }, [slug]);

  const canRegister = useMemo(() => {
    if (!event || event.closed || event.cancelled) return false;
    const today = localDate(0);
    return (!event.registrationStart || today >= event.registrationStart)
      && (!event.registrationEnd || today <= event.registrationEnd)
      && event.tickets.some((ticket) => (ticket.remaining ?? 0) > 0);
  }, [event]);

  async function register(form: FormEvent<HTMLFormElement>) {
    form.preventDefault();
    if (!event || ticketId === "") return;
    setBusy(true);
    setError("");
    try {
      const result = await api<{ registrationId: string; eventName: string }>(
        `/public/events/${encodeURIComponent(slug)}/registrations`, undefined,
        { method: "POST", body: JSON.stringify({ ticketCategoryId: ticketId, answers }) },
      );
      setConfirmation(result.registrationId);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Registration could not be completed.");
    } finally {
      setBusy(false);
    }
  }

  if (loading) return <div className="public-loading">Opening event page…</div>;
  if (!event) return <div className="public-loading"><div className="empty-icon">✳</div><h1>Event unavailable</h1><p>{error}</p><a className="button button-outline" href="/">Go to Gather</a></div>;
  if (confirmation) return <main className="confirmation-page"><span className="confirmation-icon">✓</span><span className="eyebrow">YOU’RE ON THE LIST</span><h1>See you there.</h1><p>Your registration for <strong>{event.name}</strong> is confirmed.</p><div className="confirmation-id"><small>REGISTRATION ID</small><strong>{confirmation}</strong></div><a href={`/event/${event.slug}`} className="text-button">Back to event details</a></main>;
  return <div className="public-site" style={{ "--primary": event.primaryColor, "--accent": event.accentColor, "--font-family": event.fontFamily } as CSSProperties}>
    {event.bannerUrl && <img className="public-banner" src={event.bannerUrl} alt={`${event.name} banner`} />}
    <PublicHero event={event} />
    <main className="public-content">
      <div className="public-sections">{event.sections.filter((section) => section.enabled).map((section) => <section key={section.key}><span className="eyebrow">{section.title.toUpperCase()}</span><h2>{section.title}</h2><p>{section.content}</p></section>)}
        <section className="organizer-block"><span className="eyebrow">HOSTED BY</span><h2>{event.organizerName}</h2><p>Questions? <a href={`mailto:${event.contactEmail}`}>{event.contactEmail}</a></p></section>
      </div>
      <aside className="register-card" id="register"><span className="eyebrow">SAVE YOUR SEAT</span><h2>Join us there.</h2><p>Free registration · Limited capacity</p>
        {!canRegister ? <div className="sold-out">{event.cancelled ? "This event has been cancelled." : event.closed ? "Registrations are closed." : "Registration is currently unavailable."}</div> :
          <form onSubmit={(e) => void register(e)} className="stack-form">
            <label>Ticket category<select required value={ticketId} onChange={(e) => setTicketId(e.target.value ? Number(e.target.value) : "")}><option value="">Choose a ticket</option>{event.tickets.map((ticket) => <option key={ticket.id} value={ticket.id} disabled={!ticket.remaining}>{ticket.name} · {ticket.remaining} seats left</option>)}</select></label>
            {event.fields.map((field) => <label key={field.key}>{field.label}{field.required && <span className="required-mark"> *</span>}
              <DynamicInput field={field} value={answers[field.key] || ""} onChange={(value) => setAnswers((current) => ({ ...current, [field.key]: value }))} />
            </label>)}
            {error && <p className="error-message" role="alert">{error}</p>}
            <button className="button button-primary full-button" disabled={busy || ticketId === ""}>{busy ? "Reserving your seat…" : "Complete registration →"}</button>
            <small className="form-footnote">No payment required. Your details are shared with the event organizer.</small>
          </form>}
      </aside>
    </main>
    <footer className="public-footer"><a className="brand" href="/">gather<span>.</span></a><span>Made for moments that bring us together.</span></footer>
  </div>;
}

function DynamicInput({ field, value, onChange }: { field: Field; value: string; onChange: (value: string) => void }) {
  if (field.type === "LONG_TEXT") return <textarea required={field.required} value={value} onChange={(e) => onChange(e.target.value)} rows={3} />;
  if (field.type === "DROPDOWN") return <select required={field.required} value={value} onChange={(e) => onChange(e.target.value)}><option value="">Select an option</option>{field.options.map((option) => <option key={option}>{option}</option>)}</select>;
  if (field.type === "RADIO") return <div className="choice-list">{field.options.map((option) => <label key={option}><input required={field.required && !value} type="radio" name={field.key} value={option} checked={value === option} onChange={() => onChange(option)} /> {option}</label>)}</div>;
  if (field.type === "CHECKBOX") return <div className="choice-list">{field.options.map((option) => {
    const selected = value ? value.split(", ").filter(Boolean) : [];
    return <label key={option}><input type="checkbox" checked={selected.includes(option)} onChange={(e) => onChange(e.target.checked ? [...selected, option].join(", ") : selected.filter((item) => item !== option).join(", "))} /> {option}</label>;
  })}</div>;
  const type = field.type === "EMAIL" ? "email" : field.type === "PHONE" ? "tel" : field.type === "NUMBER" ? "number" : field.type === "DATE" ? "date" : "text";
  return <input type={type} required={field.required} value={value} onChange={(e) => onChange(e.target.value)} />;
}

function Participants({ token, event, onBack }: { token: string; event: EventSummary; onBack: () => void }) {
  const [rows, setRows] = useState<Participant[]>([]);
  const [query, setQuery] = useState("");
  const [ticketId, setTicketId] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [eventDetail, setEventDetail] = useState<EventDetail | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [expanded, setExpanded] = useState("");
  const filters = participantFilters(query, ticketId, from, to);

  useEffect(() => {
    api<EventDetail>(`/events/${event.id}`, token).then(setEventDetail)
      .catch((reason) => setError(reason instanceof Error ? reason.message : "Event could not load."));
  }, [event.id, token]);

  useEffect(() => {
    setLoading(true);
    api<Participant[]>(`/events/${event.id}/registrations?${filters}`, token)
      .then(setRows).catch((reason) => setError(reason instanceof Error ? reason.message : "Participants could not load."))
      .finally(() => setLoading(false));
  }, [event.id, filters, token]);

  async function exportCsv() {
    try {
      const response = await fetch(`/api/events/${event.id}/registrations.csv?${filters}`, { headers: { Authorization: `Bearer ${token}` } });
      if (!response.ok) throw new Error("Export failed. Please try again.");
      const file = URL.createObjectURL(await response.blob());
      const link = document.createElement("a");
      link.href = file;
      link.download = `${event.slug}-participants.csv`;
      link.click();
      URL.revokeObjectURL(file);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Export failed.");
    }
  }

  return <section className="participants-page">
    <div className="editor-heading"><div><button className="back-link" onClick={onBack}>← Back to overview</button><span className="eyebrow">GUEST MANAGEMENT</span><h1>{event.name}</h1><p>{event.registrations} registrations · {event.remaining} seats remaining</p></div><button className="button button-primary" onClick={() => void exportCsv()}>↓ Export CSV</button></div>
    {error && <p className="error-message notice" role="alert">{error}</p>}
    <section className="panel participants-panel"><div className="participant-filters"><label className="search-box"><span>⌕</span><input placeholder="Search name, email or phone" value={query} onChange={(e) => setQuery(e.target.value)} /></label><select value={ticketId} onChange={(e) => setTicketId(e.target.value)}><option value="">All ticket categories</option>{eventDetail?.tickets.map((ticket) => <option key={ticket.id} value={ticket.id}>{ticket.name}</option>)}</select><label className="date-filter">From<input aria-label="Registration date from" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></label><label className="date-filter">To<input aria-label="Registration date to" type="date" value={to} onChange={(e) => setTo(e.target.value)} /></label><span className="count-pill">{rows.length} guests</span></div>
      {loading ? <div className="small-empty">Loading participants…</div> : rows.length === 0 ? <div className="empty-state compact"><div className="empty-icon">♧</div><h3>No guests yet</h3><p>Share the public event page to welcome your first guests.</p></div> :
        <div className="table-scroll"><table><thead><tr><th>Guest</th><th>Email</th><th>Phone</th><th>Ticket</th><th>Registered</th><th>Registration ID</th><th>Details</th></tr></thead><tbody>{rows.map((row) => <Fragment key={row.registrationId}><tr><td>{row.answers.full_name || "—"}</td><td>{row.answers.email || "—"}</td><td>{row.answers.phone || "—"}</td><td><span className="ticket-tag">{row.ticketCategory}</span></td><td>{new Date(row.registeredAt).toLocaleDateString()}</td><td className="id-cell">{row.registrationId.slice(0, 8)}</td><td><button className="details-button" onClick={() => setExpanded(expanded === row.registrationId ? "" : row.registrationId)}>{expanded === row.registrationId ? "Hide" : "View"}</button></td></tr>{expanded === row.registrationId && <tr className="detail-row"><td colSpan={7}>{eventDetail?.fields.map((field) => <span key={field.key}><strong>{field.label}:</strong> {row.answers[field.key] || "—"}</span>)}</td></tr>}</Fragment>)}</tbody></table></div>}
    </section>
  </section>;
}

function participantFilters(query: string, ticketId: string, from: string, to: string) {
  const params = new URLSearchParams();
  if (query.trim()) params.set("q", query.trim());
  if (ticketId) params.set("ticketId", ticketId);
  if (from) params.set("from", from);
  if (to) params.set("to", to);
  return params.toString();
}

export default App;

function greeting() {
  const hour = new Date().getHours();
  return hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
}
