import type {
  ExpiryStatus,
  FoodCategory,
  HouseholdRole,
  MealType,
  Priority,
  QuantityUnit,
  StorageLocation,
  WasteReason,
} from './types';

export const CATEGORIES: Record<FoodCategory, { label: string; emoji: string }> = {
  FRUITS: { label: 'Fruits', emoji: '🍎' },
  VEGETABLES: { label: 'Vegetables', emoji: '🥦' },
  DAIRY: { label: 'Dairy & eggs', emoji: '🧀' },
  MEAT: { label: 'Meat', emoji: '🥩' },
  SEAFOOD: { label: 'Seafood', emoji: '🐟' },
  GRAINS: { label: 'Grains & pasta', emoji: '🌾' },
  BAKERY: { label: 'Bakery', emoji: '🥖' },
  SNACKS: { label: 'Snacks', emoji: '🍪' },
  BEVERAGES: { label: 'Beverages', emoji: '🧃' },
  CONDIMENTS: { label: 'Condiments & oils', emoji: '🫙' },
  SPICES: { label: 'Spices', emoji: '🌶️' },
  CANNED: { label: 'Canned', emoji: '🥫' },
  FROZEN: { label: 'Frozen', emoji: '🧊' },
  OTHER: { label: 'Other', emoji: '📦' },
};

export const LOCATIONS: Record<StorageLocation, string> = {
  FRIDGE: 'Fridge',
  FREEZER: 'Freezer',
  PANTRY: 'Pantry',
  CUPBOARD: 'Cupboard',
  COUNTER: 'Counter',
};

export const UNITS: Record<QuantityUnit, string> = {
  UNITS: 'pcs',
  PACK: 'pack',
  BOTTLE: 'bottle',
  CAN: 'can',
  BOX: 'box',
  G: 'g',
  KG: 'kg',
  OZ: 'oz',
  LB: 'lb',
  ML: 'ml',
  L: 'L',
  CUPS: 'cups',
  TBSP: 'tbsp',
  TSP: 'tsp',
};

export const REASONS: Record<WasteReason, string> = {
  EXPIRED: 'Expired',
  SPOILED: 'Spoiled',
  OVERBOUGHT: 'Bought too much',
  LEFTOVERS: 'Leftovers',
  OTHER: 'Other',
};

export const PRIORITIES: Record<Priority, string> = { HIGH: 'High', MEDIUM: 'Medium', LOW: 'Low' };

export const MEALS: Record<MealType, { label: string; emoji: string }> = {
  BREAKFAST: { label: 'Breakfast', emoji: '🥣' },
  LUNCH: { label: 'Lunch', emoji: '🥗' },
  DINNER: { label: 'Dinner', emoji: '🍝' },
  SNACK: { label: 'Snacks', emoji: '🍏' },
};

export const ROLES: Record<HouseholdRole, string> = { OWNER: 'Owner', ADMIN: 'Admin', MEMBER: 'Member' };

export const STATUS: Record<ExpiryStatus, string> = { FRESH: 'Fresh', EXPIRING: 'Expiring soon', EXPIRED: 'Expired' };

export function entries<K extends string, V>(record: Record<K, V>): [K, V][] {
  return Object.entries(record) as [K, V][];
}

/** "2", "1.5", "0.25" — never "2.00". */
export function formatNumber(n: number, maxFraction = 2): string {
  return new Intl.NumberFormat(undefined, { maximumFractionDigits: maxFraction }).format(n);
}

export function formatQuantity(quantity: number, unit: QuantityUnit): string {
  return `${formatNumber(quantity)} ${UNITS[unit]}`;
}

export function expiryLabel(days: number): string {
  if (days < -1) return `Expired ${-days} days ago`;
  if (days === -1) return 'Expired yesterday';
  if (days === 0) return 'Expires today';
  if (days === 1) return 'Expires tomorrow';
  if (days < 14) return `${days} days left`;
  if (days < 60) return `${Math.round(days / 7)} weeks left`;
  return `${Math.round(days / 30)} months left`;
}

/** yyyy-mm-dd in the browser's local time zone (Date#toISOString would use UTC). */
export function isoDate(d: Date = new Date()): string {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function addDays(iso: string, days: number): string {
  const [y, m, d] = iso.split('-').map(Number);
  return isoDate(new Date(y, m - 1, d + days));
}

export function formatDate(iso: string, opts: Intl.DateTimeFormatOptions = { month: 'short', day: 'numeric' }): string {
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
  return new Intl.DateTimeFormat(undefined, opts).format(new Date(y, m - 1, d));
}

export function relativeDay(iso: string): string {
  const today = isoDate();
  if (iso === today) return 'Today';
  if (iso === addDays(today, -1)) return 'Yesterday';
  if (iso === addDays(today, 1)) return 'Tomorrow';
  return formatDate(iso, { weekday: 'short', month: 'short', day: 'numeric' });
}

const CURRENCY_KEY = 'sp-currency';

function defaultCurrency(): string {
  const lang = typeof navigator !== 'undefined' ? navigator.language : 'en-US';
  const region = lang.split('-')[1]?.toUpperCase();
  const map: Record<string, string> = { IN: 'INR', GB: 'GBP', AU: 'AUD', CA: 'CAD', JP: 'JPY', NZ: 'NZD' };
  if (region && map[region]) return map[region];
  if (['DE', 'FR', 'ES', 'IT', 'NL', 'IE', 'PT', 'AT', 'BE', 'FI'].includes(region ?? '')) return 'EUR';
  return 'USD';
}

export function getCurrency(): string {
  try {
    return localStorage.getItem(CURRENCY_KEY) ?? defaultCurrency();
  } catch {
    return defaultCurrency();
  }
}

export function setCurrency(code: string) {
  try {
    localStorage.setItem(CURRENCY_KEY, code);
  } catch {
    /* ignore */
  }
}

export function formatMoney(value: number): string {
  try {
    return new Intl.NumberFormat(undefined, { style: 'currency', currency: getCurrency() }).format(value);
  } catch {
    return formatNumber(value);
  }
}

export function initials(name: string): string {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0]!.toUpperCase())
    .join('');
}

export function greeting(date = new Date()): string {
  const h = date.getHours();
  if (h < 12) return 'Good morning';
  if (h < 18) return 'Good afternoon';
  return 'Good evening';
}
