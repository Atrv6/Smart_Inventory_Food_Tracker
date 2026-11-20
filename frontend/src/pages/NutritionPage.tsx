import { clsx } from 'clsx';
import { ChevronLeft, ChevronRight, Droplets, Minus, Plus, Search, Trash2 } from 'lucide-react';
import { useMemo, useState } from 'react';
import { Bar, BarChart, CartesianGrid, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { toast } from 'sonner';
import { Badge, Button, Card, CardHeader, ErrorState, Field, Input, Modal, PageHeader, ProgressBar, ProgressRing, Segmented, Select, Skeleton, Textarea } from '../components/ui';
import { addDays, CATEGORIES, entries, formatDate, formatNumber, formatQuantity, isoDate, MEALS, relativeDay, UNITS } from '../lib/format';
import { useDay, useNutritionHistory, useNutritionMutations, usePantry } from '../lib/queries';
import type { MealEntry, MealType, QuantityUnit } from '../lib/types';

function AddFoodModal({ open, onClose, date, mealType }: { open: boolean; onClose: () => void; date: string; mealType: MealType }) {
  return open ? <AddFoodForm key={`${date}:${mealType}`} onClose={onClose} date={date} mealType={mealType} /> : null;
}

function AddFoodForm({ onClose, date, mealType }: { onClose: () => void; date: string; mealType: MealType }) {
  const [tab, setTab] = useState<'pantry' | 'other'>('pantry');
  const [meal, setMeal] = useState<MealType>(mealType);
  const [search, setSearch] = useState('');
  const [picked, setPicked] = useState<Record<string, string>>({});
  const [other, setOther] = useState({ name: '', quantity: '1', unit: 'UNITS' as QuantityUnit, calories: '' });
  const pantry = usePantry({ sort: 'EXPIRY' });
  const { addMeal, addEntry } = useNutritionMutations();

  const items = (pantry.data ?? []).filter((i) => i.status !== 'EXPIRED' && i.name.toLowerCase().includes(search.toLowerCase()));
  const pickedCount = Object.keys(picked).length;

  const submit = async () => {
    try {
      const r =
        tab === 'pantry'
          ? await addMeal.mutateAsync({
              date,
              mealType: meal,
              items: Object.entries(picked).map(([pantryItemId, q]) => ({ pantryItemId, quantity: Number(q) })),
            })
          : await addEntry.mutateAsync({
              date,
              mealType: meal,
              name: other.name.trim(),
              quantity: Number(other.quantity),
              unit: other.unit,
              calories: other.calories === '' ? undefined : Number(other.calories),
            });
      const kcal = r.added.reduce((s, e) => s + e.calories, 0);
      toast.success(`Logged ${formatNumber(kcal, 0)} kcal to ${MEALS[meal].label.toLowerCase()}`, { description: r.messages.join(' · ') });
      onClose();
    } catch (e) {
      toast.error(e instanceof Error ? e.message : 'Could not log food');
    }
  };

  const valid =
    tab === 'pantry'
      ? pickedCount > 0 && Object.values(picked).every((q) => Number(q) > 0)
      : other.name.trim().length > 0 && Number(other.quantity) > 0;

  return (
    <Modal
      open
      onClose={onClose}
      title="Log food"
      description={relativeDay(date)}
      size="lg"
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button onClick={submit} disabled={!valid} loading={addMeal.isPending || addEntry.isPending}>
            {tab === 'pantry' ? `Log ${pickedCount || ''} ${pickedCount === 1 ? 'item' : 'items'}` : 'Log food'}
          </Button>
        </>
      }
    >
      <div className="mb-4 flex flex-wrap items-center gap-3">
        <Segmented
          value={tab}
          onChange={setTab}
          options={[
            { value: 'pantry', label: 'From pantry' },
            { value: 'other', label: 'Something else' },
          ]}
        />
        <Select value={meal} onChange={(e) => setMeal(e.target.value as MealType)} className="w-auto" aria-label="Meal">
          {entries(MEALS).map(([k, v]) => (
            <option key={k} value={k}>
              {v.emoji} {v.label}
            </option>
          ))}
        </Select>
      </div>

      {tab === 'pantry' ? (
        <div>
          <p className="mb-3 text-sm text-stone-500">Pick what you ate. The amounts are taken out of the pantry.</p>
          <div className="relative mb-3">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-stone-400" />
            <Input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search pantry…" className="pl-9" />
          </div>
          <ul className="scrollbar-thin max-h-80 space-y-1 overflow-y-auto">
            {items.length === 0 && <li className="py-6 text-center text-sm text-stone-500">No matching pantry items.</li>}
            {items.map((i) => {
              const on = i.id in picked;
              return (
                <li key={i.id} className={clsx('flex items-center gap-3 rounded-xl border px-3 py-2 transition', on ? 'border-brand-400 bg-brand-50/60 dark:border-brand-700 dark:bg-brand-500/5' : 'border-transparent hover:bg-stone-50 dark:hover:bg-stone-800/50')}>
                  <input
                    type="checkbox"
                    checked={on}
                    onChange={() =>
                      setPicked((p) => {
                        const n = { ...p };
                        if (on) delete n[i.id];
                        else n[i.id] = i.unit === 'G' || i.unit === 'ML' ? String(Math.min(100, i.quantity)) : String(Math.min(1, i.quantity));
                        return n;
                      })
                    }
                    className="h-4 w-4 cursor-pointer accent-brand-600"
                    aria-label={`Select ${i.name}`}
                  />
                  <span className="text-lg">{CATEGORIES[i.category].emoji}</span>
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-sm font-medium">{i.name}</span>
                    <span className="text-xs text-stone-500">{formatQuantity(i.quantity, i.unit)} available</span>
                  </span>
                  {on && (
                    <span className="flex items-center gap-1.5">
                      <Input
                        type="number"
                        min="0.01"
                        step="any"
                        max={i.quantity}
                        value={picked[i.id]}
                        onChange={(e) => setPicked((p) => ({ ...p, [i.id]: e.target.value }))}
                        className="w-20 py-1"
                        aria-label={`Amount of ${i.name}`}
                      />
                      <span className="w-9 text-xs text-stone-500">{UNITS[i.unit]}</span>
                    </span>
                  )}
                </li>
              );
            })}
          </ul>
        </div>
      ) : (
        <div className="space-y-4">
          <Field label="What did you eat?">
            {(id) => <Input id={id} value={other.name} onChange={(e) => setOther({ ...other, name: e.target.value })} placeholder="e.g. Chicken burrito" maxLength={100} />}
          </Field>
          <div className="grid grid-cols-3 gap-3">
            <Field label="Amount">
              {(id) => <Input id={id} type="number" min="0.01" step="any" value={other.quantity} onChange={(e) => setOther({ ...other, quantity: e.target.value })} />}
            </Field>
            <Field label="Unit">
              {(id) => (
                <Select id={id} value={other.unit} onChange={(e) => setOther({ ...other, unit: e.target.value as QuantityUnit })}>
                  {entries(UNITS).map(([k, v]) => (
                    <option key={k} value={k}>
                      {v}
                    </option>
                  ))}
                </Select>
              )}
            </Field>
            <Field label="Calories" hint="Blank = estimate">
              {(id) => <Input id={id} type="number" min="0" value={other.calories} onChange={(e) => setOther({ ...other, calories: e.target.value })} placeholder="auto" />}
            </Field>
          </div>
        </div>
      )}
    </Modal>
  );
}

function EntryRow({ entry, onDelete }: { entry: MealEntry; onDelete: (e: MealEntry) => void }) {
  return (
    <li className="group flex items-center gap-3 py-2">
      <div className="min-w-0 flex-1">
        <p className="truncate text-sm font-medium">{entry.name}</p>
        <p className="text-xs text-stone-500">
          {formatQuantity(entry.quantity, entry.unit)} · P {formatNumber(entry.protein, 0)}g · C {formatNumber(entry.carbs, 0)}g · F {formatNumber(entry.fat, 0)}g
        </p>
      </div>
      {entry.source === 'MANUAL' ? null : <Badge className="hidden sm:inline-flex">{entry.source === 'AI' ? 'AI est.' : 'est.'}</Badge>}
      <span className="w-16 text-right text-sm font-semibold tabular-nums">{formatNumber(entry.calories, 0)}</span>
      <button
        onClick={() => onDelete(entry)}
        className="cursor-pointer rounded-lg p-1.5 text-stone-400 transition hover:bg-stone-100 hover:text-rose-600 sm:opacity-0 sm:group-hover:opacity-100 dark:hover:bg-stone-800"
        aria-label={`Remove ${entry.name}`}
      >
        <Trash2 className="h-4 w-4" />
      </button>
    </li>
  );
}

function DayNotes({ date, saved }: { date: string; saved: string }) {
  const [notes, setNotes] = useState(saved);
  const { updateDay } = useNutritionMutations();
  return (
    <Card className="mt-6 p-5">
      <Field label="Notes for the day">
        {(id) => (
          <Textarea
            id={id}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            onBlur={() => notes !== saved && updateDay.mutate({ date, notes }, { onSuccess: () => toast.success('Notes saved') })}
            maxLength={500}
            placeholder="How did you feel? Anything worth remembering?"
          />
        )}
      </Field>
    </Card>
  );
}

export default function NutritionPage() {
  const today = isoDate();
  const [date, setDate] = useState(today);
  const [historyDays, setHistoryDays] = useState(7);
  const [adding, setAdding] = useState<MealType | null>(null);
  const [deleting, setDeleting] = useState<MealEntry | null>(null);
  const day = useDay(date);
  const history = useNutritionHistory(historyDays);
  const { updateDay, deleteEntry } = useNutritionMutations();

  const d = day.data;
  const macros = useMemo(() => {
    if (!d) return [];
    const kcal = d.totals.protein * 4 + d.totals.carbs * 4 + d.totals.fat * 9 || 1;
    return [
      { label: 'Protein', g: d.totals.protein, pct: (d.totals.protein * 4) / kcal, tone: 'green' as const },
      { label: 'Carbs', g: d.totals.carbs, pct: (d.totals.carbs * 4) / kcal, tone: 'amber' as const },
      { label: 'Fat', g: d.totals.fat, pct: (d.totals.fat * 9) / kcal, tone: 'blue' as const },
    ];
  }, [d]);

  const setWater = (ml: number) => updateDay.mutate({ date, waterMl: Math.max(0, Math.min(20000, ml)) });

  return (
    <div>
      <PageHeader
        title="Nutrition"
        description="Your personal food diary. Eating from the pantry updates the shared inventory."
        actions={
          <div className="flex items-center gap-1 rounded-xl border border-stone-200 bg-white p-1 dark:border-stone-800 dark:bg-stone-900">
            <Button variant="ghost" size="icon" onClick={() => setDate(addDays(date, -1))} aria-label="Previous day">
              <ChevronLeft className="h-4 w-4" />
            </Button>
            <label className="relative cursor-pointer px-2 text-sm font-medium">
              {relativeDay(date)}
              <input type="date" value={date} max={today} onChange={(e) => e.target.value && setDate(e.target.value)} className="absolute inset-0 cursor-pointer opacity-0" aria-label="Pick a date" />
            </label>
            <Button variant="ghost" size="icon" onClick={() => setDate(addDays(date, 1))} disabled={date >= today} aria-label="Next day">
              <ChevronRight className="h-4 w-4" />
            </Button>
          </div>
        }
      />

      {day.isError ? (
        <ErrorState error={day.error} onRetry={() => day.refetch()} />
      ) : !d ? (
        <Skeleton className="h-64" />
      ) : (
        <>
          <div className="grid gap-6 lg:grid-cols-3">
            <Card className="p-5 lg:col-span-2">
              <div className="flex flex-col items-center gap-6 sm:flex-row">
                <ProgressRing value={d.totals.calories} max={d.calorieGoal} size={150} stroke={12}>
                  <span>
                    <span className="block text-3xl font-semibold tabular-nums">{formatNumber(d.totals.calories, 0)}</span>
                    <span className="text-xs text-stone-500">of {formatNumber(d.calorieGoal, 0)} kcal</span>
                  </span>
                </ProgressRing>
                <div className="w-full flex-1 space-y-4">
                  <p className="text-sm text-stone-600 dark:text-stone-400">
                    {d.totals.calories > d.calorieGoal ? (
                      <span className="font-medium text-amber-600">{formatNumber(d.totals.calories - d.calorieGoal, 0)} kcal over your goal</span>
                    ) : (
                      <>
                        <span className="font-semibold text-stone-900 dark:text-stone-100">{formatNumber(d.calorieGoal - d.totals.calories, 0)} kcal</span> left today
                      </>
                    )}
                  </p>
                  {macros.map((m) => (
                    <div key={m.label}>
                      <div className="mb-1 flex justify-between text-xs">
                        <span className="font-medium">{m.label}</span>
                        <span className="text-stone-500 tabular-nums">
                          {formatNumber(m.g, 0)} g · {Math.round(m.pct * 100)}%
                        </span>
                      </div>
                      <ProgressBar value={m.pct} max={1} tone={m.tone} />
                    </div>
                  ))}
                </div>
              </div>
            </Card>

            <Card className="p-5">
              <h2 className="flex items-center gap-2 font-semibold">
                <Droplets className="h-4 w-4 text-sky-500" /> Water
              </h2>
              <p className="mt-3 text-3xl font-semibold tabular-nums">
                {formatNumber(d.waterMl / 1000, 2)} <span className="text-base font-normal text-stone-500">/ {formatNumber(d.waterGoalMl / 1000, 1)} L</span>
              </p>
              <div className="mt-3">
                <ProgressBar value={d.waterMl} max={d.waterGoalMl} tone="blue" />
              </div>
              <div className="mt-4 grid grid-cols-8 gap-1.5" aria-hidden>
                {Array.from({ length: 8 }, (_, i) => (
                  <div key={i} className={clsx('h-8 rounded-md transition', i < Math.round((d.waterMl / d.waterGoalMl) * 8) ? 'bg-sky-400' : 'bg-stone-100 dark:bg-stone-800')} />
                ))}
              </div>
              <div className="mt-4 flex gap-2">
                <Button variant="secondary" size="sm" onClick={() => setWater(d.waterMl - 250)} disabled={d.waterMl <= 0} aria-label="Remove a glass">
                  <Minus className="h-4 w-4" />
                </Button>
                <Button variant="subtle" size="sm" className="flex-1" onClick={() => setWater(d.waterMl + 250)}>
                  <Plus className="h-4 w-4" /> Glass (250 ml)
                </Button>
                <Button variant="subtle" size="sm" onClick={() => setWater(d.waterMl + 500)}>
                  +500
                </Button>
              </div>
            </Card>
          </div>

          <div className="mt-6 grid gap-4 md:grid-cols-2">
            {d.meals.map((m) => (
              <Card key={m.mealType} className="p-5">
                <div className="flex items-center justify-between">
                  <h3 className="font-semibold">
                    {MEALS[m.mealType].emoji} {MEALS[m.mealType].label}
                  </h3>
                  <span className="text-sm text-stone-500 tabular-nums">{formatNumber(m.calories, 0)} kcal</span>
                </div>
                {m.entries.length > 0 ? (
                  <ul className="mt-2 divide-y divide-stone-100 dark:divide-stone-800">
                    {m.entries.map((e) => (
                      <EntryRow key={e.id} entry={e} onDelete={setDeleting} />
                    ))}
                  </ul>
                ) : (
                  <p className="mt-2 text-sm text-stone-400">Nothing logged yet.</p>
                )}
                <Button variant="ghost" size="sm" className="mt-2 -ml-2" onClick={() => setAdding(m.mealType)}>
                  <Plus className="h-4 w-4" /> Add food
                </Button>
              </Card>
            ))}
          </div>

          <DayNotes key={`${d.date}:${d.notes ?? ''}`} date={d.date} saved={d.notes ?? ''} />
        </>
      )}

      <Card className="mt-6">
        <CardHeader
          title="History"
          subtitle={history.data ? `${history.data.daysLogged} days logged · average ${formatNumber(history.data.averageCalories, 0)} kcal/day` : undefined}
          action={
            <Segmented
              size="sm"
              value={historyDays}
              onChange={setHistoryDays}
              options={[
                { value: 7, label: '7 days' },
                { value: 30, label: '30 days' },
              ]}
            />
          }
        />
        <div className="h-64 px-2 pb-4">
          {history.data && (
            <ResponsiveContainer>
              <BarChart data={history.data.series} margin={{ left: 0, right: 12, top: 8 }}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} className="stroke-stone-200 dark:stroke-stone-800" />
                <XAxis dataKey="date" tickFormatter={(v) => formatDate(v, historyDays > 7 ? { day: 'numeric' } : { weekday: 'short' })} tickLine={false} axisLine={false} fontSize={12} />
                <YAxis tickLine={false} axisLine={false} fontSize={12} width={44} />
                <Tooltip
                  cursor={{ fill: 'rgba(16,185,129,0.08)' }}
                  contentStyle={{ borderRadius: 12, fontSize: 12 }}
                  labelFormatter={(v) => formatDate(String(v), { weekday: 'long', month: 'short', day: 'numeric' })}
                  formatter={(v) => [`${formatNumber(Number(v), 0)} kcal`, 'Calories']}
                />
                <ReferenceLine y={history.data.calorieGoal} stroke="#f59e0b" strokeDasharray="4 4" label={{ value: 'Goal', position: 'right', fontSize: 11, fill: '#f59e0b' }} />
                <Bar dataKey="calories" radius={[6, 6, 0, 0]} fill="#10b981" maxBarSize={36} />
              </BarChart>
            </ResponsiveContainer>
          )}
        </div>
      </Card>

      <AddFoodModal open={!!adding} onClose={() => setAdding(null)} date={date} mealType={adding ?? 'SNACK'} />
      <Modal
        open={!!deleting}
        onClose={() => setDeleting(null)}
        title={`Remove ${deleting?.name ?? ''}?`}
        size="sm"
        footer={
          <>
            {deleting?.pantryItemId && (
              <Button
                variant="secondary"
                loading={deleteEntry.isPending}
                onClick={() => deleting && deleteEntry.mutate({ id: deleting.id, restore: true }, { onSuccess: () => { setDeleting(null); toast.success('Removed and returned to the pantry'); } })}
              >
                Remove & return to pantry
              </Button>
            )}
            <Button
              variant="danger"
              loading={deleteEntry.isPending}
              onClick={() => deleting && deleteEntry.mutate({ id: deleting.id, restore: false }, { onSuccess: () => setDeleting(null) })}
            >
              Remove
            </Button>
          </>
        }
      >
        <p className="text-sm text-stone-600 dark:text-stone-300">
          {deleting?.pantryItemId
            ? 'This came from the pantry. You can put the amount back if you logged it by mistake.'
            : 'This entry will be removed from your diary.'}
        </p>
      </Modal>
    </div>
  );
}
