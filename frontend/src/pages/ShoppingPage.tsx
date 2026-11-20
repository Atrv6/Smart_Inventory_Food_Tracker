import { clsx } from 'clsx';
import { Check, PackagePlus, Pencil, Plus, ShoppingCart, Sparkles, Trash2 } from 'lucide-react';
import { useMemo, useState, type FormEvent } from 'react';
import { toast } from 'sonner';
import { Badge, Button, Card, CardHeader, ConfirmDialog, EmptyState, ErrorState, Field, Input, Modal, PageHeader, Select, Skeleton } from '../components/ui';
import { CATEGORIES, entries, formatNumber, PRIORITIES, UNITS } from '../lib/format';
import { useShopping, useShoppingMutations, useShoppingSuggestions } from '../lib/queries';
import type { FoodCategory, Priority, QuantityUnit, ShoppingItem } from '../lib/types';

const PRIORITY_TONE = { HIGH: 'red', MEDIUM: 'amber', LOW: 'neutral' } as const;
const REASON_LABEL = { LOW_STOCK: 'Running low', EXPIRING: 'Expiring soon', EXPIRED: 'Expired' } as const;

function QuickAdd() {
  const { create } = useShoppingMutations();
  const [name, setName] = useState('');
  const [qty, setQty] = useState('1');
  const [unit, setUnit] = useState<QuantityUnit>('UNITS');
  const [priority, setPriority] = useState<Priority>('MEDIUM');

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    try {
      await create.mutateAsync({ name: name.trim(), quantity: Number(qty) || 1, unit, priority });
      setName('');
      setQty('1');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Could not add');
    }
  };

  return (
    <form onSubmit={submit} className="card flex flex-col gap-2 p-3 sm:flex-row sm:items-center">
      <Input value={name} onChange={(e) => setName(e.target.value)} placeholder="Add an item… e.g. Oat milk" className="sm:flex-1" aria-label="Item name" maxLength={100} />
      <div className="flex gap-2">
        <Input type="number" min="0.01" step="any" value={qty} onChange={(e) => setQty(e.target.value)} className="w-20" aria-label="Quantity" />
        <Select value={unit} onChange={(e) => setUnit(e.target.value as QuantityUnit)} className="w-24" aria-label="Unit">
          {entries(UNITS).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </Select>
        <Select value={priority} onChange={(e) => setPriority(e.target.value as Priority)} className="w-28" aria-label="Priority">
          {entries(PRIORITIES).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </Select>
        <Button type="submit" loading={create.isPending} disabled={!name.trim()} aria-label="Add to list">
          <Plus className="h-4 w-4" /> <span className="hidden sm:inline">Add</span>
        </Button>
      </div>
    </form>
  );
}

function EditModal({ item, onClose }: { item: ShoppingItem | null; onClose: () => void }) {
  return item ? <EditForm key={item.id} item={item} onClose={onClose} /> : null;
}

function EditForm({ item, onClose }: { item: ShoppingItem; onClose: () => void }) {
  const { update } = useShoppingMutations();
  const [form, setForm] = useState({ name: item.name, quantity: String(item.quantity), unit: item.unit, category: item.category, priority: item.priority, notes: item.notes ?? '' });
  const save = async () => {
    try {
      await update.mutateAsync({ id: item.id, ...form, quantity: Number(form.quantity) || 1, notes: form.notes || null });
      onClose();
    } catch (e) {
      toast.error(e instanceof Error ? e.message : 'Could not save');
    }
  };
  return (
    <Modal
      open
      onClose={onClose}
      title="Edit item"
      size="sm"
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button onClick={save} loading={update.isPending}>
            Save
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <Field label="Name">{(id) => <Input id={id} value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />}</Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Quantity">{(id) => <Input id={id} type="number" min="0.01" step="any" value={form.quantity} onChange={(e) => setForm({ ...form, quantity: e.target.value })} />}</Field>
          <Field label="Unit">
            {(id) => (
              <Select id={id} value={form.unit} onChange={(e) => setForm({ ...form, unit: e.target.value as QuantityUnit })}>
                {entries(UNITS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
            )}
          </Field>
          <Field label="Category">
            {(id) => (
              <Select id={id} value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value as FoodCategory })}>
                {entries(CATEGORIES).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v.emoji} {v.label}
                  </option>
                ))}
              </Select>
            )}
          </Field>
          <Field label="Priority">
            {(id) => (
              <Select id={id} value={form.priority} onChange={(e) => setForm({ ...form, priority: e.target.value as Priority })}>
                {entries(PRIORITIES).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
            )}
          </Field>
        </div>
        <Field label="Notes">{(id) => <Input id={id} value={form.notes} maxLength={200} onChange={(e) => setForm({ ...form, notes: e.target.value })} placeholder="Brand, size, store…" />}</Field>
      </div>
    </Modal>
  );
}

function Row({ item, onEdit }: { item: ShoppingItem; onEdit: (i: ShoppingItem) => void }) {
  const { toggle, remove } = useShoppingMutations();
  return (
    <li className="group flex items-center gap-3 px-4 py-2.5">
      <button
        onClick={() => toggle.mutate({ id: item.id, purchased: !item.purchased })}
        className={clsx(
          'grid h-6 w-6 shrink-0 cursor-pointer place-items-center rounded-lg border-2 transition',
          item.purchased ? 'border-brand-500 bg-brand-500 text-white' : 'border-stone-300 hover:border-brand-500 dark:border-stone-600',
        )}
        aria-label={item.purchased ? `Mark ${item.name} as not bought` : `Mark ${item.name} as bought`}
      >
        {item.purchased && <Check className="h-4 w-4" />}
      </button>
      <div className="min-w-0 flex-1">
        <p className={clsx('truncate font-medium', item.purchased && 'text-stone-400 line-through')}>{item.name}</p>
        <p className="truncate text-xs text-stone-500">
          {formatNumber(item.quantity)} {UNITS[item.unit]}
          {item.notes && ` · ${item.notes}`}
          {item.addedBy && ` · added by ${item.addedBy}`}
        </p>
      </div>
      {!item.purchased && item.priority !== 'MEDIUM' && <Badge tone={PRIORITY_TONE[item.priority]}>{PRIORITIES[item.priority]}</Badge>}
      <div className="flex opacity-100 transition sm:opacity-0 sm:group-hover:opacity-100 sm:focus-within:opacity-100">
        <Button variant="ghost" size="icon" onClick={() => onEdit(item)} aria-label={`Edit ${item.name}`}>
          <Pencil className="h-4 w-4" />
        </Button>
        <Button variant="ghost" size="icon" onClick={() => remove.mutate(item.id)} aria-label={`Remove ${item.name}`}>
          <Trash2 className="h-4 w-4" />
        </Button>
      </div>
    </li>
  );
}

export default function ShoppingPage() {
  const list = useShopping();
  const suggestions = useShoppingSuggestions();
  const { checkout, clearPurchased, create } = useShoppingMutations();
  const [editing, setEditing] = useState<ShoppingItem | null>(null);
  const [confirmClear, setConfirmClear] = useState(false);

  const items = list.data ?? [];
  const toBuy = items.filter((i) => !i.purchased);
  const bought = items.filter((i) => i.purchased);
  const grouped = useMemo(() => {
    const m = new Map<FoodCategory, ShoppingItem[]>();
    for (const i of toBuy) m.set(i.category, [...(m.get(i.category) ?? []), i]);
    return [...m.entries()];
  }, [toBuy]);

  const doCheckout = async () => {
    try {
      const r = await checkout.mutateAsync();
      toast.success(`Moved ${r.moved} ${r.moved === 1 ? 'item' : 'items'} to the pantry`, {
        description: 'Storage spot and expiry dates were filled in for you. Adjust them any time.',
      });
    } catch (e) {
      toast.error(e instanceof Error ? e.message : 'Could not move items');
    }
  };

  return (
    <div>
      <PageHeader
        title="Shopping list"
        description="Shared with your household. Tick items off as you shop."
        actions={
          bought.length > 0 && (
            <>
              <Button variant="secondary" onClick={() => setConfirmClear(true)}>
                Clear bought
              </Button>
              <Button onClick={doCheckout} loading={checkout.isPending}>
                <PackagePlus className="h-4 w-4" /> Put {bought.length} away in pantry
              </Button>
            </>
          )
        }
      />

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-4 lg:col-span-2">
          <QuickAdd />
          {list.isError ? (
            <ErrorState error={list.error} onRetry={() => list.refetch()} />
          ) : list.isPending ? (
            <Skeleton className="h-64" />
          ) : items.length === 0 ? (
            <Card>
              <EmptyState icon={<ShoppingCart className="h-6 w-6" />} title="Your list is empty" description="Add items above, or pick from the suggestions based on your pantry." />
            </Card>
          ) : (
            <>
              {grouped.map(([cat, rows]) => (
                <Card key={cat}>
                  <p className="px-4 pt-3 text-xs font-semibold tracking-wide text-stone-500 uppercase">
                    {CATEGORIES[cat].emoji} {CATEGORIES[cat].label}
                  </p>
                  <ul className="divide-y divide-stone-100 dark:divide-stone-800">
                    {rows.map((i) => (
                      <Row key={i.id} item={i} onEdit={setEditing} />
                    ))}
                  </ul>
                </Card>
              ))}
              {toBuy.length === 0 && (
                <div className="rounded-2xl border border-dashed border-brand-300 bg-brand-50/50 p-5 text-center text-sm text-brand-800 dark:border-brand-800 dark:bg-brand-500/5 dark:text-brand-300">
                  All done! Put the bought items away to add them to your pantry.
                </div>
              )}
              {bought.length > 0 && (
                <Card>
                  <p className="px-4 pt-3 text-xs font-semibold tracking-wide text-stone-500 uppercase">In the cart · {bought.length}</p>
                  <ul className="divide-y divide-stone-100 dark:divide-stone-800">
                    {bought.map((i) => (
                      <Row key={i.id} item={i} onEdit={setEditing} />
                    ))}
                  </ul>
                </Card>
              )}
            </>
          )}
        </div>

        <Card className="h-fit">
          <CardHeader title={<span className="inline-flex items-center gap-2"><Sparkles className="h-4 w-4 text-brand-600" /> Suggestions</span>} subtitle="From your pantry: running low, expiring or expired." />
          {suggestions.isPending ? (
            <div className="px-5 pb-5">
              <Skeleton className="h-24" />
            </div>
          ) : !suggestions.data?.length ? (
            <p className="px-5 pb-5 text-sm text-stone-500">Nothing to restock right now.</p>
          ) : (
            <ul className="px-3 pb-3">
              {suggestions.data.map((s) => (
                <li key={s.pantryItemId} className="flex items-center gap-3 rounded-xl px-2 py-2 hover:bg-stone-50 dark:hover:bg-stone-800/50">
                  <span className="text-lg">{CATEGORIES[s.category].emoji}</span>
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-sm font-medium">{s.name}</span>
                    <span className={clsx('text-xs', s.reason === 'LOW_STOCK' ? 'text-sky-600' : s.reason === 'EXPIRED' ? 'text-rose-600' : 'text-amber-600')}>
                      {REASON_LABEL[s.reason]}
                    </span>
                  </span>
                  <Button
                    size="sm"
                    variant="subtle"
                    onClick={() => create.mutate({ name: s.name, category: s.category }, { onSuccess: () => toast.success(`Added ${s.name}`) })}
                  >
                    <Plus className="h-3.5 w-3.5" /> Add
                  </Button>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>

      <EditModal item={editing} onClose={() => setEditing(null)} />
      <ConfirmDialog
        open={confirmClear}
        onClose={() => setConfirmClear(false)}
        title="Clear bought items?"
        description="They'll be removed from the list without being added to the pantry."
        confirmLabel="Clear"
        loading={clearPurchased.isPending}
        onConfirm={async () => {
          await clearPurchased.mutateAsync();
          setConfirmClear(false);
        }}
      />
    </div>
  );
}
