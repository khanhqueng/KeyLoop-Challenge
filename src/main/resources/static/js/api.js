const API = '/api/v1';

async function request(path, options = {}) {
    const res = await fetch(API + path, {
        headers: { 'Content-Type': 'application/json', ...options.headers },
        ...options,
    });

    if (!res.ok) {
        const body = await res.json().catch(() => ({}));
        const err = new Error(body.message || `Request failed (${res.status})`);
        err.status = res.status;
        err.body = body;
        throw err;
    }

    if (res.status === 204) return null;
    return res.json();
}

const api = {
    // Customers
    getCustomers: () => request('/customers'),
    getCustomer: (id) => request(`/customers/${id}`),
    createCustomer: (data) => request('/customers', { method: 'POST', body: JSON.stringify(data) }),
    getVehicles: (customerId) => request(`/customers/${customerId}/vehicles`),
    addVehicle: (customerId, data) => request(`/customers/${customerId}/vehicles`, { method: 'POST', body: JSON.stringify(data) }),

    // Dealerships
    getDealerships: () => request('/dealerships'),
    getBays: (dealershipId) => request(`/dealerships/${dealershipId}/bays`),
    getTechnicians: (dealershipId) => request(`/dealerships/${dealershipId}/technicians`),

    // Service Types
    getServiceTypes: () => request('/service-types'),

    // Appointments
    bookAppointment: (data) => request('/appointments', { method: 'POST', body: JSON.stringify(data) }),
    getAppointment: (id) => request(`/appointments/${id}`),
    cancelAppointment: (id) => request(`/appointments/${id}`, { method: 'DELETE' }),
    checkAvailability: (dealershipId, serviceTypeId, date) =>
        request(`/appointments/availability?dealershipId=${dealershipId}&serviceTypeId=${serviceTypeId}&date=${date}`),
};
