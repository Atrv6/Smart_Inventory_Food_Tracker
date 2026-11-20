import { clsx } from 'clsx';
import { Check, MoreHorizontal, Pencil, ShoppingCart, Sparkles, Trash2, Utensils, X } from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { toast } from 'sonner';
import { ApiError } from '../lib/api';
import {
  addDays,
  CATEGORIES,
  entries,
  expiryLabel,
  formatDate,
  formatQuantity,
  getCurrency,
  isoDate,
  LOCATIONS,
  REASONS,
  UNITS,
} from '../lib/format';
import { classify, usePantryMutations } from '../lib/queries';
import type { Classification, FoodCategory, PantryItem, QuantityUnit, StorageLocation, WasteReason } from '../lib/types';
import { Badge, Button, Field, Input, Modal, Select, Textarea } from './ui';

// ------------------------------------------------------------------ add / edit

interface FormState {
  name: string;
  quantity: string;
  unit: QuantityUnit;
  category: FoodCategory;
  location: StorageLocation;
  expiryDate: string;
  lowStockThreshold: string;
  notes: string;
}

const blank = (): FormState => ({
  name: '',
  quantity: '1',
  unit: 'UNITS',
  category: 'OTHER',
  location: 'PANTRY',
  expiryDate: addDays(isoDate(), 7),
  lowStockThreshold: '',
  notes: '',
});

const fromItem = (i: PantryItem): FormState => ({
  name: i.name,
  quantity: String(i.quantity),
  unit: i.unit,
  category: i.category,
  location: i.location,
  expiryDate: i.expiryDate,
  lowStockThreshold: i.lowStockThreshold == null ? '' : String(i.lowStockThreshold),
  notes: i.notes ?? '',
});

type SmartField = 'category' | 'location' | 'expiryDate' | 'notes';

export function ItemFormModal({ open, onClose, item }: { open: boolean; onClose: () => void; item?: PantryItem | null }) {
  // Keyed so each opening starts from fresh state derived from the item.
  if (!open) return null;
  return <ItemForm key={item?.id ?? 'new'} item={item ?? null} onClose={onClose} />;
}

function ItemForm({ onClose, item }: { onClose: () => void; item: PantryItem | null }) {
  const editing = !!item;
  const [form, setForm] = useState<FormState>(() => (item ? fromItem(item) : blank()));
  const [touched, setTouched] = useState<Set<SmartField>>(
    () => new Set(item ? (['category', 'location', 'expiryDate', 'notes'] as SmartField[]) : []),
  );
  const [suggestion, setSuggestion] = useState<Classification | null>(null);
  const [thinking, setThinking] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [showMore, setShowMore] = useState(() => !!item?.lowStockThreshold || !!item?.notes);
  const { create, update } = usePantryMutations();
  const lastClassified = useRef(item?.name ?? '');

  // Smart fill: classify the name after the user pauses typing (new items only).
  useEffect(() => {
    if (editing) return;
    const name = form.name.trim();
    if (name.length < 3 || name === lastClassified.current) return;
    const t = setTimeout(async () => {
      lastClassified.current = name;
      setThinking(true);
      try {
        const s = await classify(name);
        setSuggestion(s);
        // fill only what the user hasn't chosen themselves
        setForm((f) => ({
          ...f,
          category: touched.has('category') ? f.category : s.category,
          location: touched.has('location') ? f.location : s.location,
          expiryDate: touched.has('expiryDate') ? f.expiryDate : s.suggestedExpiry,
          notes: touched.has('notes') || f.notes ? f.notes : s.tip,
        }));
      } catch {
        /* suggestions are optional */
      } finally {
        setThinking(false);
      }
    }, 550);
    return () => clearTimeout(t);
  }, [form.name, editing, touched]);

  const set = <K extends keyof FormState>(k: K, v: FormState[K]) => {
    setForm((f) => ({ ...f, [k]: v }));
    if (k === 'category' || k === 'location' || k === 'expiryDate' || k === 'notes') {
      setTouched((t) => new Set(t).add(k as SmartField));
    }
  };

  const applySuggestion = () => {
    if (!suggestion) return;
    setForm((f) => ({
      ...f,
      category: suggestion.category,
      location: suggestion.location,
      expiryDate: suggestion.suggestedExpiry,
      notes: f.notes || suggestion.tip,
    }));
  };

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setErrors({});
    const body = {
      name: form.name.trim(),
      quantity: Number(form.quantity),
      unit: form.unit,
      category: form.category,
      location: form.location,
      expiryDate: form.expiryDate,
      lowStockThreshold: form.lowStockThreshold === '' ? null : Number(form.lowStockThreshold),
      notes: form.notes.trim() || null,
    };
    try {
      if (item) {
        await update.mutateAsync({ id: item.id, ...body });
        toast.success(`Updated ${body.name}`);
      } else {
        await create.mutateAsync(body);
        toast.success(`Added ${body.name} to the pantry`);
      }
      onClose();
    } catch (err) {
      if (err instanceof ApiError) {
        setErrors(err.fieldErrors);
        if (!Object.keys(err.fieldErrors).length) toast.error(err.message);
      }
    }
  };

  const today = isoDate();
  const presets = [
    { label: '3 days', days: 3 },
    { label: '1 week', days: 7 },
    { label: '2 weeks', days: 14 },
    { label: '1 month', days: 30 },
    { label: '6 months', days: 182 },
  ];

  return (
    <Modal
      open
      onClose={onClose}
      title={editing ? 'Edit item' : 'Add to pantry'}
      description={editing ? undefined : 'Type a name. Smart fill suggests the rest, and you can change anything.'}
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" form="item-form" loading={create.isPending || update.isPending}>
            {editing ? 'Save changes' : 'Add item'}
          </Button>
        </>
      }
    >
      <form id="item-form" onSubmit={submit} className="space-y-4">
        <Field label="Name" error={errors.name}>
          {(id) => (
            <Input id={id} value={form.name} onChange={(e) => set('name', e.target.value)} placeholder="e.g. Greek yogurt" required maxLength={100} autoComplete="off" />
          )}
        </Field>

        {!editing && (thinking || suggestion) && (
          <div className="flex items-center gap-3 rounded-xl bg-brand-50 px-3 py-2.5 text-sm dark:bg-brand-500/10">
            <Sparkles className={clsx('h-4 w-4 shrink-0 text-brand-600', thinking && 'animate-pulse')} />
            {thinking ? (
              <span className="text-brand-800 dark:text-brand-300">Working out the details…</span>
            ) : suggestion ? (
              <>
                <span className="min-w-0 flex-1 text-brand-900 dark:text-brand-200">
                  {CATEGORIES[suggestion.category].emoji} {CATEGORIES[suggestion.category].label} · {LOCATIONS[suggestion.location]} · keeps ~
                  {suggestion.shelfLifeDays} days
                  <span className="ml-1 text-xs text-brand-700/70 dark:text-brand-300/60">({suggestion.source === 'AI' ? 'AI' : 'built-in'})</span>
                </span>
                <button type="button" onClick={applySuggestion} className="cursor-pointer text-xs font-semibold text-brand-700 hover:underline dark:text-brand-300">
                  Apply all
                </button>
              </>
            ) : null}
          </div>
        )}

        <div className="grid grid-cols-2 gap-3">
          <Field label="Quantity" error={errors.quantity}>
            {(id) => (
              <Input id={id} type="number" inputMode="decimal" min="0.01" step="any" value={form.quantity} onChange={(e) => set('quantity', e.target.value)} required />
            )}
          </Field>
          <Field label="Unit" error={errors.unit}>
            {(id) => (
              <Select id={id} value={form.unit} onChange={(e) => set('unit', e.target.value as QuantityUnit)}>
                {entries(UNITS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
            )}
          </Field>
          <Field label="Category" error={errors.category}>
            {(id) => (
              <Select id={id} value={form.category} onChange={(e) => set('category', e.target.value as FoodCategory)}>
                {entries(CATEGORIES).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v.emoji} {v.label}
                  </option>
                ))}
              </Select>
            )}
          </Field>
          <Field label="Stored in" error={errors.location}>
            {(id) => (
              <Select id={id} value={form.location} onChange={(e) => set('location', e.target.value as StorageLocation)}>
                {entries(LOCATIONS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
            )}
          </Field>
        </div>

        <Field label="Best before" error={errors.expiryDate}>
          {(id) => (
            <div>
              <Input id={id} type="date" value={form.expiryDate} min={editing ? undefined : today} onChange={(e) => set('expiryDate', e.target.value)} required />
              <div className="mt-2 flex flex-wrap gap-1.5">
                {presets.map((p) => (
                  <button
                    key={p.days}
                    type="button"
                    onClick={() => set('expiryDate', addDays(today, p.days))}
                    className={clsx(
                      'cursor-pointer rounded-full border px-2.5 py-1 text-xs transition',
                      form.expiryDate === addDays(today, p.days)
                        ? 'border-brand-500 bg-brand-50 text-brand-700 dark:bg-brand-500/10 dark:text-brand-300'
                        : 'border-stone-200 text-stone-600 hover:border-stone-300 dark:border-stone-700 dark:text-stone-400',
                    )}
                  >
                    +{p.label}
                  </button>
                ))}
              </div>
            </div>
          )}
        </Field>

        {showMore ? (
          <>
            <Field label="Low-stock alert at" error={errors.lowStockThreshold} hint="Get a restock suggestion when the quantity drops to this level.">
              {(id) => (
                <Input id={id} type="number" min="0" step="any" value={form.lowStockThreshold} onChange={(e) => set('lowStockThreshold', e.target.value)} placeholder="Optional" />
              )}
            </Field>
            <Field label="Notes" error={errors.notes}>
              {(id) => <Textarea id={id} value={form.notes} onChange={(e) => set('notes', e.target.value)} maxLength={500} placeholder="Storage tips, brand, where you bought it…" />}
            </Field>
          </>
        ) : (
          <button type="button" onClick={() => setShowMore(true)} className="cursor-pointer text-sm font-medium text-brand-700 hover:underline dark:text-brand-400">
            + Low-stock alert & notes
          </button>
        )}
      </form>
    </Modal>
  );
}

// ------------------------------------------------------------------ use / toss

export function ConsumeModal({ item, onClose }: { item: PantryItem | null; onClose: () => void }) {
  return item ? <ConsumeForm key={item.id} item={item} onClose={onClose} /> : null;
}

function ConsumeForm({ item, onClose }: { item: PantryItem; onClose: () => void }) {
  const [qty, setQty] = useState(() =>
    String(item.quantity <= 1 || item.unit === 'G' || item.unit === 'ML' ? item.quantity : 1),
  );
  const { consume } = usePantryMutations();
  const n = Number(qty);
  const submit = async (amount: number) => {
    try {
      const r = await consume.mutateAsync({ id: item.id, quantity: amount });
      toast.success(r.removed ? `Used up ${item.name}` : `Used ${formatQuantity(amount, item.unit)} of ${item.name}`);
      onClose();
    } catch (e) {
      toast.error(e instanceof Error ? e.message : 'Could not update');
    }
  };
  return (
    <Modal
      open
      onClose={onClose}
      title={`Use ${item.name}`}
      description={`${formatQuantity(item.quantity, item.unit)} available`}
      size="sm"
      footer={
        <>
          <Button variant="secondary" onClick={() => submit(item.quantity)} loading={consume.isPending}>
            Used it all
          </Button>
          <Button onClick={() => submit(n)} disabled={!(n > 0 && n <= item.quantity)} loading={consume.isPending}>
            Use {Number.isFinite(n) && n > 0 ? formatQuantity(n, item.unit) : ''}
          </Button>
        </>
      }
    >
      <Field label={`How much (${UNITS[item.unit]})?`} hint="Tip: log it in Nutrition instead to also track calories.">
        {(id) => <Input id={id} type="number" min="0.01" step="any" max={item.quantity} value={qty} onChange={(e) => setQty(e.target.value)} />}
      </Field>
    </Modal>
  );
}

export function DiscardModal({ item, onClose }: { item: PantryItem | null; onClose: () => void }) {
  return item ? <DiscardForm key={item.id} item={item} onClose={onClose} /> : null;
}

function DiscardForm({ item, onClose }: { item: PantryItem; onClose: () => void }) {
  const [reason, setReason] = useState<WasteReason>(item.status === 'EXPIRED' ? 'EXPIRED' : 'SPOILED');
  const [qty, setQty] = useState(String(item.quantity));
  const [value, setValue] = useState('');
  const { discard } = usePantryMutations();
  const submit = async () => {
    try {
      await discard.mutateAsync({
        id: item.id,
        reason,
        quantity: Number(qty) || undefined,
        estimatedValue: value ? Number(value) : undefined,
      });
      toast.success(`Logged ${item.name} as waste`, { description: 'It now shows up in Waste insights.' });
      onClose();
    } catch (e) {
      toast.error(e instanceof Error ? e.message : 'Could not update');
    }
  };
  return (
    <Modal
      open
      onClose={onClose}
      title={`Throw out ${item.name}`}
      description="Logged to Waste insights so you can spot patterns."
      size="sm"
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button variant="danger" onClick={submit} loading={discard.isPending}>
            Log as waste
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <Field label="Why?">
          {(id) => (
            <Select id={id} value={reason} onChange={(e) => setReason(e.target.value as WasteReason)}>
              {entries(REASONS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
          )}
        </Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label={`Amount (${UNITS[item.unit]})`}>
            {(id) => <Input id={id} type="number" min="0.01" step="any" max={item.quantity} value={qty} onChange={(e) => setQty(e.target.value)} />}
          </Field>
          <Field label={`Value (${getCurrency()})`} hint="Optional">
            {(id) => <Input id={id} type="number" min="0" step="0.01" value={value} onChange={(e) => setValue(e.target.value)} placeholder="0.00" />}
          </Field>
        </div>
      </div>
    </Modal>
  );
}

// ------------------------------------------------------------------ card

export interface ItemActions {
  onUse: (i: PantryItem) => void;
  onEdit: (i: PantryItem) => void;
  onToss: (i: PantryItem) => void;
  onDelete: (i: PantryItem) => void;
  onRestock: (i: PantryItem) => void;
}

export function ExpiryBadge({ item }: { item: PantryItem }) {
  const tone = item.status === 'EXPIRED' ? 'red' : item.status === 'EXPIRING' ? 'amber' : 'green';
  return <Badge tone={tone}>{expiryLabel(item.daysUntilExpiry)}</Badge>;
}

export function ItemCard({
  item,
  actions,
  selectable,
  selected,
  onSelect,
}: {
  item: PantryItem;
  actions: ItemActions;
  selectable?: boolean;
  selected?: boolean;
  onSelect?: (id: string) => void;
}) {
  const [menu, setMenu] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!menu) return;
    const h = (e: MouseEvent) => ref.current && !ref.current.contains(e.target as Node) && setMenu(false);
    document.addEventListener('mousedown', h);
    return () => document.removeEventListener('mousedown', h);
  }, [menu]);

  const bar = { FRESH: 'bg-emerald-400', EXPIRING: 'bg-amber-400', EXPIRED: 'bg-rose-500' }[item.status];

  return (
    <div
      className={clsx(
        'card group relative flex flex-col overflow-visible p-4 transition hover:shadow-md',
        selected && 'ring-2 ring-brand-500',
        selectable && 'cursor-pointer',
      )}
      onClick={selectable ? () => onSelect?.(item.id) : undefined}
    >
      <span className={clsx('absolute top-4 bottom-4 left-0 w-1 rounded-r-full', bar)} />
      <div className="flex items-start gap-3">
        {selectable ? (
          <span
            className={clsx(
              'grid h-11 w-11 shrink-0 place-items-center rounded-xl border-2 transition',
              selected ? 'border-brand-500 bg-brand-500 text-white' : 'border-stone-200 dark:border-stone-700',
            )}
          >
            {selected && <Check className="h-5 w-5" />}
          </span>
        ) : (
          <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-stone-50 text-2xl dark:bg-stone-800">
            {CATEGORIES[item.category].emoji}
          </span>
        )}
        <div className="min-w-0 flex-1">
          <h3 className="truncate font-semibold" title={item.name}>
            {item.name}
          </h3>
          <p className="text-sm text-stone-500 dark:text-stone-400">
            {formatQuantity(item.quantity, item.unit)} · {LOCATIONS[item.location]}
          </p>
        </div>
        {!selectable && (
          <div className="relative" ref={ref}>
            <button
              onClick={() => setMenu((m) => !m)}
              className="-mt-1 -mr-1 grid h-8 w-8 cursor-pointer place-items-center rounded-lg text-stone-400 hover:bg-stone-100 hover:text-stone-700 dark:hover:bg-stone-800 dark:hover:text-stone-200"
              aria-label={`Actions for ${item.name}`}
            >
              <MoreHorizontal className="h-5 w-5" />
            </button>
            {menu && (
              <div className="absolute right-0 z-30 mt-1 w-48 animate-slide-up rounded-xl border border-stone-200 bg-white p-1 shadow-xl dark:border-stone-800 dark:bg-stone-900">
                {(
                  [
                    ['Edit', Pencil, actions.onEdit, ''],
                    ['Add to shopping list', ShoppingCart, actions.onRestock, ''],
                    ['Throw out (waste)', Trash2, actions.onToss, 'text-amber-700 dark:text-amber-400'],
                    ['Delete (added by mistake)', X, actions.onDelete, 'text-rose-600'],
                  ] as const
                ).map(([label, Icon, fn, cls]) => (
                  <button
                    key={label}
                    onClick={() => {
                      setMenu(false);
                      fn(item);
                    }}
                    className={clsx('flex w-full cursor-pointer items-center gap-2 rounded-lg px-2.5 py-2 text-left text-sm hover:bg-stone-100 dark:hover:bg-stone-800', cls)}
                  >
                    <Icon className="h-4 w-4" /> {label}
                  </button>
                ))}
              </div>
            )}
          </div>
        )}
      </div>

      <div className="mt-4 flex flex-wrap items-center gap-1.5">
        <ExpiryBadge item={item} />
        {item.lowStock && <Badge tone="blue">Low stock</Badge>}
        <span className="ml-auto text-xs text-stone-400" title="Best before">
          {formatDate(item.expiryDate)}
        </span>
      </div>

      {!selectable && (
        <div className="mt-3 flex gap-2 border-t border-stone-100 pt-3 dark:border-stone-800">
          <Button size="sm" variant="subtle" className="flex-1" onClick={() => actions.onUse(item)}>
            <Utensils className="h-3.5 w-3.5" /> Use
          </Button>
          <Button size="sm" variant="ghost" className="flex-1" onClick={() => actions.onToss(item)}>
            <Trash2 className="h-3.5 w-3.5" /> Toss
          </Button>
        </div>
      )}
    </div>
  );
}
