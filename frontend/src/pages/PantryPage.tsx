import { CheckSquare, Package, Plus, Search, Trash2, Utensils, X } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router';
import { toast } from 'sonner';
import { ItemCard } from '../components/pantry';
import { usePantryActionDialogs } from '../components/usePantryActionDialogs';
import { Button, ConfirmDialog, EmptyState, ErrorState, Input, PageHeader, Segmented, Select, Skeleton } from '../components/ui';
import { useAuth } from '../lib/auth';
import { CATEGORIES, entries, LOCATIONS } from '../lib/format';
import { usePantry, usePantryMutations, usePantrySummary, type PantryFilters } from '../lib/queries';
import type { ExpiryStatus, FoodCategory, StorageLocation } from '../lib/types';

type StatusFilter = ExpiryStatus | 'ALL';
type Sort = NonNullable<PantryFilters['sort']>;

export default function PantryPage() {
  const { user } = useAuth();
  const [params, setParams] = useSearchParams();
  const [searchInput, setSearchInput] = useState(params.get('q') ?? '');
  const filters: PantryFilters = {
    search: params.get('q') ?? '',
    status: (params.get('status') as StatusFilter) ?? 'ALL',
    category: (params.get('category') as FoodCategory) ?? 'ALL',
    location: (params.get('location') as StorageLocation) ?? 'ALL',
    sort: (params.get('sort') as Sort) ?? 'EXPIRY',
  };
  const pantry = usePantry(filters);
  const summary = usePantrySummary();
  const { actions, dialogs, openAdd } = usePantryActionDialogs();
  const { bulk } = usePantryMutations();
  const [selecting, setSelecting] = useState(false);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [confirm, setConfirm] = useState<null | 'DISCARD' | 'DELETE' | 'CONSUME'>(null);

  const setParam = (k: string, v: string | null) =>
    setParams(
      (p) => {
        const next = new URLSearchParams(p);
        if (!v || v === 'ALL' || (k === 'sort' && v === 'EXPIRY')) next.delete(k);
        else next.set(k, v);
        return next;
      },
      { replace: true },
    );

  // debounce typing into the URL/query
  useEffect(() => {
    const t = setTimeout(() => setParam('q', searchInput.trim() || null), 250);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchInput]);

  const items = pantry.data ?? [];
  const s = summary.data;
  const filtered = !!(filters.search || filters.status !== 'ALL' || filters.category !== 'ALL' || filters.location !== 'ALL');

  const toggle = (id: string) =>
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });

  const exitSelect = () => {
    setSelecting(false);
    setSelected(new Set());
  };

  const runBulk = async () => {
    if (!confirm) return;
    try {
      const r = await bulk.mutateAsync({ ids: [...selected], action: confirm });
      const verb = { DISCARD: 'logged as waste', DELETE: 'deleted', CONSUME: 'marked as used' }[confirm];
      toast.success(`${r.affected} ${r.affected === 1 ? 'item' : 'items'} ${verb}`);
      setConfirm(null);
      exitSelect();
    } catch (e) {
      toast.error(e instanceof Error ? e.message : 'Bulk action failed');
    }
  };

  const statusOptions = useMemo(
    () => [
      { value: 'ALL' as StatusFilter, label: `All${s ? ` · ${s.total}` : ''}` },
      { value: 'EXPIRING' as StatusFilter, label: `Expiring${s ? ` · ${s.expiring}` : ''}` },
      { value: 'EXPIRED' as StatusFilter, label: `Expired${s ? ` · ${s.expired}` : ''}` },
      { value: 'FRESH' as StatusFilter, label: 'Fresh' },
    ],
    [s],
  );

  return (
    <div className={selecting ? 'pb-24' : undefined}>
      <PageHeader
        title="Pantry"
        description={`Everything in ${user?.household.name ?? 'your household'}, shared with every member.`}
        actions={
          <>
            {items.length > 0 && (
              <Button variant="secondary" onClick={() => (selecting ? exitSelect() : setSelecting(true))}>
                <CheckSquare className="h-4 w-4" /> {selecting ? 'Done' : 'Select'}
              </Button>
            )}
            <Button onClick={openAdd}>
              <Plus className="h-4 w-4" /> Add item
            </Button>
          </>
        }
      />

      <div className="mb-5 flex flex-col gap-3">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-stone-400" />
            <Input value={searchInput} onChange={(e) => setSearchInput(e.target.value)} placeholder="Search items or notes…" className="pl-9" aria-label="Search pantry" />
          </div>
          <div className="scrollbar-thin -mx-1 overflow-x-auto px-1">
            <Segmented value={filters.status as StatusFilter} onChange={(v) => setParam('status', v)} options={statusOptions} />
          </div>
        </div>
        <div className="grid grid-cols-2 gap-2 sm:flex sm:flex-wrap">
          <Select value={filters.category} onChange={(e) => setParam('category', e.target.value)} className="sm:w-48" aria-label="Category">
            <option value="ALL">All categories</option>
            {entries(CATEGORIES).map(([k, v]) => (
              <option key={k} value={k}>
                {v.emoji} {v.label}
                {s?.byCategory[k] ? ` (${s.byCategory[k]})` : ''}
              </option>
            ))}
          </Select>
          <Select value={filters.location} onChange={(e) => setParam('location', e.target.value)} className="sm:w-40" aria-label="Location">
            <option value="ALL">Everywhere</option>
            {entries(LOCATIONS).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
                {s?.byLocation[k] ? ` (${s.byLocation[k]})` : ''}
              </option>
            ))}
          </Select>
          <Select value={filters.sort} onChange={(e) => setParam('sort', e.target.value)} className="col-span-2 sm:ml-auto sm:w-48" aria-label="Sort">
            <option value="EXPIRY">Sort: expires first</option>
            <option value="NAME">Sort: name A–Z</option>
            <option value="NEWEST">Sort: recently added</option>
            <option value="QUANTITY">Sort: largest quantity</option>
          </Select>
        </div>
      </div>

      {pantry.isError ? (
        <ErrorState error={pantry.error} onRetry={() => pantry.refetch()} />
      ) : pantry.isPending ? (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }, (_, i) => (
            <Skeleton key={i} className="h-40" />
          ))}
        </div>
      ) : items.length === 0 ? (
        <div className="card">
          {filtered ? (
            <EmptyState
              icon={<Search className="h-6 w-6" />}
              title="No matching items"
              description="Try a different search or clear the filters."
              action={
                <Button variant="secondary" onClick={() => { setSearchInput(''); setParams({}, { replace: true }); }}>
                  Clear filters
                </Button>
              }
            />
          ) : (
            <EmptyState
              icon={<Package className="h-6 w-6" />}
              title="Your pantry is empty"
              description="Add what's in your fridge and cupboards. Smart fill takes care of categories and expiry dates."
              action={
                <Button onClick={openAdd}>
                  <Plus className="h-4 w-4" /> Add your first item
                </Button>
              }
            />
          )}
        </div>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {items.map((i) => (
            <ItemCard key={i.id} item={i} actions={actions} selectable={selecting} selected={selected.has(i.id)} onSelect={toggle} />
          ))}
        </div>
      )}

      {selecting && (
        <div className="fixed inset-x-0 bottom-0 z-30 border-t border-stone-200 bg-white/95 px-4 py-3 backdrop-blur lg:left-64 dark:border-stone-800 dark:bg-stone-900/95">
          <div className="mx-auto flex max-w-7xl flex-wrap items-center gap-2">
            <span className="mr-auto text-sm font-medium">
              {selected.size} selected
              <button
                className="ml-3 cursor-pointer text-brand-700 hover:underline dark:text-brand-400"
                onClick={() => setSelected(selected.size === items.length ? new Set() : new Set(items.map((i) => i.id)))}
              >
                {selected.size === items.length ? 'Clear' : 'Select all'}
              </button>
            </span>
            <Button size="sm" variant="subtle" disabled={!selected.size} onClick={() => setConfirm('CONSUME')}>
              <Utensils className="h-3.5 w-3.5" /> Used up
            </Button>
            <Button size="sm" variant="secondary" disabled={!selected.size} onClick={() => setConfirm('DISCARD')}>
              <Trash2 className="h-3.5 w-3.5" /> Throw out
            </Button>
            <Button size="sm" variant="danger" disabled={!selected.size} onClick={() => setConfirm('DELETE')}>
              <X className="h-3.5 w-3.5" /> Delete
            </Button>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={!!confirm}
        onClose={() => setConfirm(null)}
        onConfirm={runBulk}
        loading={bulk.isPending}
        danger={confirm !== 'CONSUME'}
        title={
          confirm === 'DISCARD'
            ? `Throw out ${selected.size} items?`
            : confirm === 'DELETE'
              ? `Delete ${selected.size} items?`
              : `Mark ${selected.size} items as used up?`
        }
        description={
          confirm === 'DISCARD'
            ? 'They will be removed and logged in Waste insights (expired items get the reason “Expired”).'
            : confirm === 'DELETE'
              ? 'They will be removed without being counted as waste. Use this for mistakes.'
              : 'They will be removed from the pantry.'
        }
        confirmLabel={confirm === 'DISCARD' ? 'Throw out' : confirm === 'DELETE' ? 'Delete' : 'Mark used'}
      />
      {dialogs}
    </div>
  );
}
