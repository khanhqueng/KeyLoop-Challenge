# Frontend Skill — Keyloop Scheduler

## Stack
- Vanilla HTML/CSS/JS — no build tools, no framework
- Served as static files from `src/main/resources/static/`
- Dark theme, custom CSS variables

## File Structure
```
static/
  index.html    — SPA shell, all tabs, modal, toast container
  css/style.css — All styles, CSS variables for theming
  js/api.js     — API client (fetch wrapper + all endpoint methods)
  js/app.js     — All UI logic, state management, event handlers
```

## Architecture
- Single global `state` object holds all loaded data
- Tab-based SPA: Dashboard, Book Appointment, Appointments, Customers
- `api.js` exports an `api` object with methods for each endpoint
- `app.js` handles rendering, events, and state mutations

## CSS Variables (Theme)
```css
--bg: #0f1117          --primary: #6366f1
--bg-card: #1a1d27     --success: #22c55e
--bg-hover: #242836    --warning: #f59e0b
--border: #2e3348      --danger: #ef4444
--text: #e4e5ea        --info: #3b82f6
--text-muted: #8b8fa3
```

## Adding a New Tab
1. In `index.html`: add `<a>` in `.nav-links` with `data-tab="newtab"`
2. Add `<section id="tab-newtab" class="tab-content">` in `<main>`
3. Tab switching is automatic (handled by existing event listener in `app.js`)
4. Add any init logic in the tab click handler in `app.js`

## Adding a New API Call
1. In `api.js`: add method to the `api` object using `request()` helper
2. `request()` handles JSON parsing, error extraction, Content-Type header
3. Errors throw with `.status` and `.body` properties

## UI Components Available
- **Toast:** `toast(message, 'success' | 'error' | 'info')`
- **Modal:** `openModal(title, htmlContent)` / `closeModal()`
- **Badges:** `<span class="badge badge-success">TEXT</span>`
- **Cards:** `<div class="card">` — dark container with border
- **List items:** `<div class="list-item">` with `.list-item-info` inside
- **Resource buttons:** `<button class="resource-btn">` — selectable buttons for bay/tech picker
- **Slot items:** `<div class="slot-item">` — clickable time slot cards

## Booking Flow (UI)
1. User fills form (customer, vehicle, dealership, service, date)
2. "Check Availability" → calls `api.checkAvailability()` → renders slot grid
3. User clicks a slot → resource selection panel appears (bay buttons + tech buttons)
4. User clicks a bay button + tech button → book button enables
5. "Book" → calls `api.bookAppointment()` → success modal or 409 error toast
6. On 409: auto-refreshes availability grid

## State Shape
```js
state = {
    customers: [],        // from GET /customers
    dealerships: [],      // from GET /dealerships
    serviceTypes: [],     // from GET /service-types
    bays: [],             // from GET /dealerships/{id}/bays
    technicians: [],      // from GET /dealerships/{id}/technicians
    selectedSlot: null,   // currently selected availability slot
    selectedBayId: null,  // picked bay ID
    selectedTechId: null, // picked technician ID
    appointments: [],     // tracked in-session (no list endpoint)
}
```

## Known Limitation
- Appointments list is session-only (no `GET /appointments` list endpoint on backend)
- Only tracks appointments booked during the current browser session
- To add persistent appointment listing: add backend endpoint, then fetch on tab load