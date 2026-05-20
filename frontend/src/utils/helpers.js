export const formatCurrency = (amount, currency = 'INR') => {
  if (amount == null || isNaN(amount)) return '-';
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    maximumFractionDigits: 2,
  }).format(amount);
};

/**
 * Compact INR formatter for KPI tiles and headlines.
 *
 * Precision-aware - we only shorten to L/Cr when the value is large enough
 * that the rounded display isn't misleading. ₹1,00,023 (just over a lakh)
 * stays as ₹1,00,023 instead of rounding down to "₹1 L".
 *
 *      0 - 9,99,999          →  ₹9,99,999          (full INR, no decimals)
 *     10,00,000 - 99,99,999  →  ₹15.5 L            (1 decimal)
 *     1 Cr +                 →  ₹12.5 Cr           (1 decimal)
 *
 * The 10 lakh threshold is the point where the L abbreviation starts saving
 * meaningful width without sacrificing fidelity.
 */
export const formatCurrencyCompact = (amount) => {
  if (amount == null || isNaN(amount)) return '-';
  const n = Number(amount);
  const sign = n < 0 ? '-' : '';
  const abs = Math.abs(n);

  const trimDecimal = (val) => {
    // 1 decimal place; strip trailing ".0" so 15.0 → "15".
    const s = val.toFixed(1);
    return s.endsWith('.0') ? s.slice(0, -2) : s;
  };

  if (abs >= 1_00_00_000) {
    return `${sign}₹${trimDecimal(abs / 1_00_00_000)} Cr`;
  }
  if (abs >= 10_00_000) {
    return `${sign}₹${trimDecimal(abs / 1_00_000)} L`;
  }
  // Below 10 lakhs - full INR with comma grouping, no decimals.
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
  }).format(n);
};

// Normalize various backend timestamp shapes into something Date can parse.
// identity-service serializes LocalDateTime as "2026-05-11 - 19:09:14.26"
// (space-dash-space between date and time). Most others send ISO 8601.
const parseFlexibleDate = (input) => {
  if (input == null || input === '') return null;
  if (input instanceof Date) return isNaN(input.getTime()) ? null : input;

  let s = String(input).trim();

  // "2026-05-11 - 19:09:14.26" → "2026-05-11T19:09:14.26"
  s = s.replace(/^(\d{4}-\d{2}-\d{2})\s*-\s*(\d{2}:\d{2})/, '$1T$2');
  // "2026-05-11 19:09:14"      → "2026-05-11T19:09:14"
  s = s.replace(/^(\d{4}-\d{2}-\d{2})\s+(\d{2}:\d{2})/, '$1T$2');

  const d = new Date(s);
  return isNaN(d.getTime()) ? null : d;
};

export const formatDate = (dateString) => {
  const d = parseFlexibleDate(dateString);
  if (!d) return '-';
  return d.toLocaleDateString('en-IN', {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
  });
};

export const formatDateTime = (dateString) => {
  const d = parseFlexibleDate(dateString);
  if (!d) return '-';
  return d.toLocaleString('en-IN', {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
};

export const todayIso = () => new Date().toISOString().split('T')[0];

// EMI calculation - reducing balance
export const calculateEMI = (principal, annualRate, tenureMonths) => {
  if (!principal || !annualRate || !tenureMonths) return 0;
  const monthlyRate = annualRate / 12 / 100;
  if (monthlyRate === 0) return principal / tenureMonths;
  const emi =
    (principal * monthlyRate * Math.pow(1 + monthlyRate, tenureMonths)) /
    (Math.pow(1 + monthlyRate, tenureMonths) - 1);
  return Math.round(emi * 100) / 100;
};

// Generate a flat EMI schedule preview (used only by the dev mockHandler).
// Real schedules come from loan-servicing-service in production.
export const generateSchedule = (principal, annualRate, tenureMonths, startDate) => {
  const emi = calculateEMI(principal, annualRate, tenureMonths);
  const monthlyRate = annualRate / 12 / 100;
  const start = startDate ? new Date(startDate) : new Date();
  let balance = principal;
  const rows = [];
  for (let i = 1; i <= tenureMonths; i++) {
    const interestDue = +(balance * monthlyRate).toFixed(2);
    const principalDue = +(emi - interestDue).toFixed(2);
    balance = +(balance - principalDue).toFixed(2);
    const dueDate = new Date(start);
    dueDate.setMonth(dueDate.getMonth() + i);
    rows.push({
      installmentNo: i,
      dueDate: dueDate.toISOString().split('T')[0],
      principalDue,
      interestDue,
      totalDue: +(principalDue + interestDue).toFixed(2),
      status: 'DUE',
    });
  }
  return rows;
};

export const getStatusBadgeClass = (status) => {
  if (!status) return 'badge-secondary';
  const s = String(status).toUpperCase();
  const successKeys = ['ACTIVE', 'APPROVED', 'VERIFIED', 'PAID', 'POSTED', 'SUCCESS'];
  const dangerKeys = ['REJECTED', 'NPA', 'FAILED', 'OVERDUE', 'BLACKLISTED', '90+'];
  const warningKeys = ['PENDING', 'DUE', 'WAIVED', 'INITIATED', '61-90', '31-60'];
  const infoKeys = ['SUBMITTED', 'UNDER_REVIEW', 'UNDERREVIEW', '0-30'];
  const secondaryKeys = ['DRAFT', 'CLOSED', 'INACTIVE', 'RETIRED'];

  if (successKeys.includes(s)) return 'badge-success';
  if (dangerKeys.includes(s)) return 'badge-danger';
  if (warningKeys.includes(s)) return 'badge-warning';
  if (infoKeys.includes(s)) return 'badge-info';
  if (secondaryKeys.includes(s)) return 'badge-secondary';
  return 'badge-secondary';
};

export const formatStatusLabel = (status) => {
  if (!status) return '-';
  return String(status)
    .replace(/_/g, ' ')
    .toLowerCase()
    .replace(/\b\w/g, (l) => l.toUpperCase());
};

// Unwrap a Spring backend ApiResponse {success,message,data} to its data, else passthrough
export const unwrap = (response) => {
  if (response && typeof response === 'object' && 'data' in response && 'success' in response) {
    return response.data;
  }
  return response;
};
