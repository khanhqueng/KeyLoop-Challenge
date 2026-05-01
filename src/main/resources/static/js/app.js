// ── State ──
let state = {
    customers: [],
    dealerships: [],
    serviceTypes: [],
    bays: [],
    technicians: [],
    selectedSlot: null,
    selectedBayId: null,
    selectedTechId: null,
    appointments: [],
};

// ── Toast ──
function toast(message, type = 'info') {
    const container = document.getElementById('toast-container');
    const el = document.createElement('div');
    el.className = `toast toast-${type}`;
    el.textContent = message;
    container.appendChild(el);
    setTimeout(() => el.remove(), 4000);
}

// ── Modal ──
function openModal(title, bodyHtml) {
    document.getElementById('modal-title').textContent = title;
    document.getElementById('modal-body').innerHTML = bodyHtml;
    document.getElementById('modal-overlay').classList.remove('hidden');
}

function closeModal() {
    document.getElementById('modal-overlay').classList.add('hidden');
}

document.getElementById('modal-close').addEventListener('click', closeModal);
document.getElementById('modal-overlay').addEventListener('click', (e) => {
    if (e.target === e.currentTarget) closeModal();
});

// ── Tabs ──
document.querySelectorAll('.nav-link').forEach(link => {
    link.addEventListener('click', (e) => {
        e.preventDefault();
        const tab = link.dataset.tab;
        document.querySelectorAll('.nav-link').forEach(l => l.classList.remove('active'));
        document.querySelectorAll('.tab-content').forEach(t => t.classList.remove('active'));
        link.classList.add('active');
        document.getElementById(`tab-${tab}`).classList.add('active');

        if (tab === 'appointments') loadAppointments();
        if (tab === 'customers') renderCustomers();
    });
});

// ── Helpers ──
function formatTime(dt) {
    return new Date(dt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

function formatDate(dt) {
    return new Date(dt).toLocaleDateString([], { year: 'numeric', month: 'short', day: 'numeric' });
}

function formatDateTime(dt) {
    return `${formatDate(dt)} ${formatTime(dt)}`;
}

function statusBadge(status) {
    const map = { 'CONFIRMED': 'success', 'CANCELLED': 'danger', 'COMPLETED': 'info' };
    return `<span class="badge badge-${map[status] || 'primary'}">${status}</span>`;
}

// ── Dashboard ──
async function loadDashboard() {
    try {
        const [customers, dealerships, serviceTypes] = await Promise.all([
            api.getCustomers(),
            api.getDealerships(),
            api.getServiceTypes(),
        ]);

        state.customers = customers;
        state.dealerships = dealerships;
        state.serviceTypes = serviceTypes;

        document.getElementById('stat-customers').textContent = customers.length;
        document.getElementById('stat-services').textContent = serviceTypes.length;

        if (dealerships.length > 0) {
            const [bays, technicians] = await Promise.all([
                api.getBays(dealerships[0].id),
                api.getTechnicians(dealerships[0].id),
            ]);
            state.bays = bays;
            state.technicians = technicians;

            document.getElementById('stat-bays').textContent = bays.length;
            document.getElementById('stat-techs').textContent = technicians.length;

            renderTechnicians(technicians);
        }

        renderServiceTypes(serviceTypes);
        populateBookingForm();
    } catch (err) {
        toast('Failed to load dashboard data: ' + err.message, 'error');
    }
}

function renderServiceTypes(types) {
    document.getElementById('service-types-list').innerHTML = types.map(t => `
        <div class="list-item">
            <div class="list-item-info">
                <span class="list-item-title">${t.name}</span>
                <span class="list-item-sub">${t.durationMinutes} minutes</span>
            </div>
            <span class="badge badge-primary">${t.durationMinutes / 30} slots</span>
        </div>
    `).join('');
}

function renderTechnicians(techs) {
    document.getElementById('technicians-list').innerHTML = techs.map(t => `
        <div class="list-item">
            <div class="list-item-info">
                <span class="list-item-title">${t.name}</span>
                <div class="skill-tags">
                    ${(t.skills || []).map(s => `<span class="skill-tag">${s.name}</span>`).join('')}
                </div>
            </div>
        </div>
    `).join('');
}

// ── Booking Form ──
function populateBookingForm() {
    const customerSelect = document.getElementById('book-customer');
    customerSelect.innerHTML = '<option value="">Select customer...</option>' +
        state.customers.map(c => `<option value="${c.id}">${c.name} (${c.email})</option>`).join('');

    const dealershipSelect = document.getElementById('book-dealership');
    dealershipSelect.innerHTML = '<option value="">Select dealership...</option>' +
        state.dealerships.map(d => `<option value="${d.id}">${d.name}</option>`).join('');

    const serviceSelect = document.getElementById('book-service');
    serviceSelect.innerHTML = '<option value="">Select service...</option>' +
        state.serviceTypes.map(s => `<option value="${s.id}">${s.name} (${s.durationMinutes} min)</option>`).join('');

    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    document.getElementById('book-date').value = tomorrow.toISOString().split('T')[0];
}

// Load vehicles when customer changes
document.getElementById('book-customer').addEventListener('change', async (e) => {
    const vehicleSelect = document.getElementById('book-vehicle');
    vehicleSelect.innerHTML = '<option value="">Loading...</option>';

    if (!e.target.value) {
        vehicleSelect.innerHTML = '<option value="">Select vehicle...</option>';
        return;
    }

    try {
        const vehicles = await api.getVehicles(e.target.value);
        vehicleSelect.innerHTML = '<option value="">Select vehicle...</option>' +
            vehicles.map(v => `<option value="${v.id}">${v.year} ${v.make} ${v.model} (${v.vin})</option>`).join('');
    } catch {
        vehicleSelect.innerHTML = '<option value="">No vehicles found</option>';
    }
});

// ── Availability ──
document.getElementById('check-availability-btn').addEventListener('click', async () => {
    const dealershipId = document.getElementById('book-dealership').value;
    const serviceTypeId = document.getElementById('book-service').value;
    const date = document.getElementById('book-date').value;

    if (!dealershipId || !serviceTypeId || !date) {
        toast('Please fill in dealership, service type, and date', 'error');
        return;
    }

    const btn = document.getElementById('check-availability-btn');
    btn.disabled = true;
    btn.textContent = 'Checking...';

    try {
        const result = await api.checkAvailability(dealershipId, serviceTypeId, date);
        renderAvailability(result.availableSlots);
    } catch (err) {
        toast('Failed to check availability: ' + err.message, 'error');
    } finally {
        btn.disabled = false;
        btn.textContent = 'Check Availability';
    }
});

function renderAvailability(slots) {
    const grid = document.getElementById('availability-grid');
    state.selectedSlot = null;
    state.selectedBayId = null;
    state.selectedTechId = null;

    if (!slots || slots.length === 0) {
        grid.innerHTML = '<p class="placeholder-text">No available slots for the selected date. Try another date.</p>';
        return;
    }

    grid._slots = slots;

    grid.innerHTML = `
        <div class="slot-list">${slots.map((slot, i) => `
            <div class="slot-item" data-index="${i}" onclick="selectSlot(${i})">
                <div class="slot-time">${formatTime(slot.startTime)} - ${formatTime(slot.endTime)}</div>
                <div class="slot-meta">
                    ${slot.availableBays.length} bay${slot.availableBays.length > 1 ? 's' : ''} &middot;
                    ${slot.availableTechnicians.length} tech${slot.availableTechnicians.length > 1 ? 's' : ''}
                </div>
            </div>
        `).join('')}</div>
        <div id="resource-selection" class="resource-selection" style="display:none;"></div>
    `;
}

function selectSlot(index) {
    document.querySelectorAll('.slot-item').forEach(el => el.classList.remove('selected'));
    document.querySelector(`.slot-item[data-index="${index}"]`).classList.add('selected');

    const grid = document.getElementById('availability-grid');
    state.selectedSlot = grid._slots[index];
    state.selectedBayId = null;
    state.selectedTechId = null;

    const container = document.getElementById('resource-selection');
    container.style.display = 'block';

    const slot = state.selectedSlot;
    container.innerHTML = `
        <div class="resource-pick-panel">
            <h3>Select Bay & Technician for ${formatTime(slot.startTime)} - ${formatTime(slot.endTime)}</h3>

            <div class="resource-pick-grid">
                <div>
                    <label class="resource-label">Service Bay</label>
                    <div class="resource-options" id="bay-options">
                        ${slot.availableBays.map(b => `
                            <button class="resource-btn" data-bay-id="${b.id}" onclick="pickBay(${b.id}, this)">
                                ${b.name}
                            </button>
                        `).join('')}
                    </div>
                </div>
                <div>
                    <label class="resource-label">Technician</label>
                    <div class="resource-options" id="tech-options">
                        ${slot.availableTechnicians.map(t => `
                            <button class="resource-btn" data-tech-id="${t.id}" onclick="pickTech(${t.id}, this)">
                                ${t.name}
                            </button>
                        `).join('')}
                    </div>
                </div>
            </div>

            <button class="btn btn-primary" id="confirm-booking-btn" disabled onclick="confirmBooking()">
                Select a bay and technician
            </button>
        </div>
    `;
}

function pickBay(id, el) {
    document.querySelectorAll('#bay-options .resource-btn').forEach(b => b.classList.remove('selected'));
    el.classList.add('selected');
    state.selectedBayId = id;
    updateBookButton();
}

function pickTech(id, el) {
    document.querySelectorAll('#tech-options .resource-btn').forEach(b => b.classList.remove('selected'));
    el.classList.add('selected');
    state.selectedTechId = id;
    updateBookButton();
}

function updateBookButton() {
    const btn = document.getElementById('confirm-booking-btn');
    if (state.selectedBayId && state.selectedTechId) {
        btn.disabled = false;
        const bayName = state.selectedSlot.availableBays.find(b => b.id === state.selectedBayId)?.name;
        const techName = state.selectedSlot.availableTechnicians.find(t => t.id === state.selectedTechId)?.name;
        btn.textContent = `Book ${formatTime(state.selectedSlot.startTime)} | ${bayName} | ${techName}`;
    } else {
        btn.disabled = true;
        btn.textContent = 'Select a bay and technician';
    }
}

async function confirmBooking() {
    if (!state.selectedSlot || !state.selectedBayId || !state.selectedTechId) return;

    const customerId = document.getElementById('book-customer').value;
    const vehicleId = document.getElementById('book-vehicle').value;
    const dealershipId = document.getElementById('book-dealership').value;
    const serviceTypeId = document.getElementById('book-service').value;

    if (!customerId || !vehicleId) {
        toast('Please select a customer and vehicle', 'error');
        return;
    }

    const btn = document.getElementById('confirm-booking-btn');
    btn.disabled = true;
    btn.textContent = 'Booking...';

    try {
        const result = await api.bookAppointment({
            customerId: parseInt(customerId),
            vehicleId: parseInt(vehicleId),
            dealershipId: parseInt(dealershipId),
            serviceTypeId: parseInt(serviceTypeId),
            bayId: state.selectedBayId,
            technicianId: state.selectedTechId,
            desiredStartTime: state.selectedSlot.startTime,
        });

        toast(`Appointment #${result.appointmentId} confirmed!`, 'success');

        const bayName = state.selectedSlot.availableBays.find(b => b.id === result.bayId)?.name || `Bay ${result.bayId}`;
        const techName = state.selectedSlot.availableTechnicians.find(t => t.id === result.technicianId)?.name || `Tech #${result.technicianId}`;

        openModal('Booking Confirmed', `
            <div class="detail-panel">
                <div class="detail-row"><span class="label">Appointment ID</span><span>#${result.appointmentId}</span></div>
                <div class="detail-row"><span class="label">Time</span><span>${formatTime(result.startTime)} - ${formatTime(result.endTime)}</span></div>
                <div class="detail-row"><span class="label">Bay</span><span>${bayName}</span></div>
                <div class="detail-row"><span class="label">Technician</span><span>${techName}</span></div>
                <div class="detail-row"><span class="label">Status</span><span>${statusBadge(result.status)}</span></div>
            </div>
            <div class="modal-actions">
                <button class="btn btn-secondary" onclick="closeModal()">Close</button>
                <button class="btn btn-primary" onclick="closeModal(); document.querySelector('[data-tab=appointments]').click();">View Appointments</button>
            </div>
        `);

        // Refresh availability grid
        document.getElementById('check-availability-btn').click();
    } catch (err) {
        if (err.status === 409) {
            toast('Conflict! That bay or technician was just booked. Refreshing...', 'error');
            document.getElementById('check-availability-btn').click();
        } else if (err.status === 422) {
            toast(err.body?.message || 'No availability for this time', 'error');
        } else {
            toast('Booking failed: ' + err.message, 'error');
        }
        btn.disabled = false;
        btn.textContent = 'Try Again';
    }
}

// ── Appointments ──
async function loadAppointments() {
    const container = document.getElementById('appointments-list');

    if (state.appointments.length === 0) {
        container.innerHTML = '<p class="placeholder-text">No appointments yet. Book one from the "Book Appointment" tab.</p>';
        return;
    }

    renderAppointmentsTable(container);
}

function renderAppointmentsTable(container) {
    container.innerHTML = `
        <table>
            <thead>
                <tr>
                    <th>ID</th>
                    <th>Time</th>
                    <th>Service</th>
                    <th>Bay</th>
                    <th>Technician</th>
                    <th>Status</th>
                    <th>Actions</th>
                </tr>
            </thead>
            <tbody>
                ${state.appointments.map(a => `
                    <tr>
                        <td>#${a.appointmentId}</td>
                        <td>${formatDateTime(a.startTime)}<br><small style="color:var(--text-muted)">to ${formatTime(a.endTime)}</small></td>
                        <td>${getServiceName(a.serviceTypeId)}</td>
                        <td>${a._bayName || 'Bay ' + a.bayId}</td>
                        <td>${a._techName || 'Tech #' + a.technicianId}</td>
                        <td>${statusBadge(a.status)}</td>
                        <td>
                            ${a.status === 'CONFIRMED'
                                ? `<button class="btn btn-danger btn-sm" onclick="cancelAppointment(${a.appointmentId})">Cancel</button>`
                                : ''}
                        </td>
                    </tr>
                `).join('')}
            </tbody>
        </table>
    `;
}

function getServiceName(id) {
    const svc = state.serviceTypes.find(s => s.id === id);
    return svc ? svc.name : `Service #${id}`;
}

async function cancelAppointment(id) {
    if (!confirm(`Cancel appointment #${id}?`)) return;

    try {
        await api.cancelAppointment(id);
        const apt = state.appointments.find(a => a.appointmentId === id);
        if (apt) apt.status = 'CANCELLED';
        toast(`Appointment #${id} cancelled`, 'success');
        loadAppointments();
    } catch (err) {
        toast('Failed to cancel: ' + err.message, 'error');
    }
}

document.getElementById('refresh-appointments-btn').addEventListener('click', async () => {
    for (const apt of state.appointments) {
        try {
            const fresh = await api.getAppointment(apt.appointmentId);
            Object.assign(apt, fresh);
        } catch { /* appointment might be deleted */ }
    }
    loadAppointments();
});

// Track appointments from bookings with bay/tech names
const origBook = api.bookAppointment;
api.bookAppointment = async (data) => {
    const result = await origBook(data);
    // Attach display names
    const bay = state.bays.find(b => b.id === result.bayId);
    const tech = state.technicians.find(t => t.id === result.technicianId);
    result._bayName = bay ? bay.name : 'Bay ' + result.bayId;
    result._techName = tech ? tech.name : 'Tech #' + result.technicianId;
    state.appointments.unshift(result);
    return result;
};

// ── Customers ──
function renderCustomers() {
    const list = document.getElementById('customers-list');
    if (state.customers.length === 0) {
        list.innerHTML = '<p class="placeholder-text">No customers found.</p>';
        return;
    }

    list.innerHTML = state.customers.map(c => `
        <div class="list-item customer-item" onclick="showCustomer(${c.id})">
            <div class="list-item-info">
                <span class="list-item-title">${c.name}</span>
                <span class="list-item-sub">${c.email}</span>
            </div>
        </div>
    `).join('');
}

async function showCustomer(id) {
    document.querySelectorAll('.customer-item').forEach(el => el.classList.remove('active'));
    const panel = document.getElementById('customer-detail');
    panel.innerHTML = '<p class="placeholder-text">Loading...</p>';

    try {
        const [customer, vehicles] = await Promise.all([
            api.getCustomer(id),
            api.getVehicles(id),
        ]);

        panel.innerHTML = `
            <div class="detail-row"><span class="label">Name</span><span>${customer.name}</span></div>
            <div class="detail-row"><span class="label">Email</span><span>${customer.email}</span></div>
            <div class="detail-row"><span class="label">Phone</span><span>${customer.phone || 'N/A'}</span></div>
            <div class="vehicles-section">
                <div class="toolbar">
                    <h3>Vehicles</h3>
                    <button class="btn btn-secondary btn-sm" onclick="showAddVehicleModal(${customer.id})">+ Add</button>
                </div>
                ${vehicles.length === 0 ? '<p class="placeholder-text">No vehicles registered.</p>' :
                    vehicles.map(v => `
                        <div class="list-item">
                            <div class="list-item-info">
                                <span class="list-item-title">${v.year} ${v.make} ${v.model}</span>
                                <span class="list-item-sub">VIN: ${v.vin}</span>
                            </div>
                        </div>
                    `).join('')
                }
            </div>
        `;
    } catch (err) {
        panel.innerHTML = `<p class="placeholder-text">Error: ${err.message}</p>`;
    }
}

// ── Add Customer Modal ──
document.getElementById('add-customer-btn').addEventListener('click', () => {
    openModal('Add Customer', `
        <div class="form-group">
            <label>Name</label>
            <input type="text" id="new-customer-name" placeholder="John Doe">
        </div>
        <div class="form-group">
            <label>Email</label>
            <input type="email" id="new-customer-email" placeholder="john@example.com">
        </div>
        <div class="form-group">
            <label>Phone</label>
            <input type="text" id="new-customer-phone" placeholder="555-0100">
        </div>
        <div class="modal-actions">
            <button class="btn btn-secondary" onclick="closeModal()">Cancel</button>
            <button class="btn btn-primary" onclick="createCustomer()">Add Customer</button>
        </div>
    `);
});

async function createCustomer() {
    const name = document.getElementById('new-customer-name').value;
    const email = document.getElementById('new-customer-email').value;
    const phone = document.getElementById('new-customer-phone').value;

    if (!name || !email) {
        toast('Name and email are required', 'error');
        return;
    }

    try {
        const customer = await api.createCustomer({ name, email, phone });
        state.customers.push(customer);
        toast(`Customer "${customer.name}" created`, 'success');
        closeModal();
        renderCustomers();
        populateBookingForm();
    } catch (err) {
        toast('Failed to create customer: ' + err.message, 'error');
    }
}

function showAddVehicleModal(customerId) {
    openModal('Add Vehicle', `
        <div class="form-group">
            <label>VIN</label>
            <input type="text" id="new-vehicle-vin" placeholder="1HGBH41JXMN109186" maxlength="17">
        </div>
        <div class="form-group">
            <label>Make</label>
            <input type="text" id="new-vehicle-make" placeholder="Honda">
        </div>
        <div class="form-group">
            <label>Model</label>
            <input type="text" id="new-vehicle-model" placeholder="Civic">
        </div>
        <div class="form-group">
            <label>Year</label>
            <input type="number" id="new-vehicle-year" placeholder="2020">
        </div>
        <div class="modal-actions">
            <button class="btn btn-secondary" onclick="closeModal()">Cancel</button>
            <button class="btn btn-primary" onclick="createVehicle(${customerId})">Add Vehicle</button>
        </div>
    `);
}

async function createVehicle(customerId) {
    const vin = document.getElementById('new-vehicle-vin').value;
    const make = document.getElementById('new-vehicle-make').value;
    const model = document.getElementById('new-vehicle-model').value;
    const year = parseInt(document.getElementById('new-vehicle-year').value);

    if (!vin || !make || !model || !year) {
        toast('All fields are required', 'error');
        return;
    }

    try {
        await api.addVehicle(customerId, { vin, make, model, year });
        toast('Vehicle added', 'success');
        closeModal();
        showCustomer(customerId);
    } catch (err) {
        toast('Failed to add vehicle: ' + err.message, 'error');
    }
}

// ── Init ──
loadDashboard();
