import { clsx } from 'clsx';
import { AlertTriangle, ArrowDownRight, ArrowRight, ArrowUpRight, Clock, Droplets, Package, Plus, ShoppingCart, Sparkles, Trash2, Utensils } from 'lucide-react';
import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts';
import { ExpiryBadge } from '../components/pantry';
import { usePantryActionDialogs } from '../components/usePantryActionDialogs';
import { Button, Card, CardHeader, EmptyState, ErrorState, PageHeader, ProgressBar, ProgressRing, Skeleton } from '../components/ui';
import { CATEGORIES, entries, formatMoney, formatNumber, formatQuantity, greeting, LOCATIONS } from '../lib/format';
import { useDashboard } from '../lib/queries';
import type { FoodCategory } from '../lib/types';

const PIE_COLORS = ['#059669', '#f59e0b', '#0ea5e9', '#8b5cf6', '#ef4444', '#14b8a6', '#eab308', '#ec4899', '#64748b', '#84cc16'];

function StatCard({ to, icon, label, value, tone, hint }: { to: string; icon: ReactNode; label: string; value: ReactNode; tone: string; hint?: ReactNode }) {
  return (
    <Link to={to} className="card group flex flex-col gap-3 p-4 transition hover:-translate-y-0.5 hover:shadow-md sm:flex-row sm:items-center sm:gap-4 sm:p-5">
      <span className={clsx('grid h-10 w-10 shrink-0 place-items-center rounded-2xl sm:h-12 sm:w-12', tone)}>{icon}</span>
      <span className="min-w-0">
        <span className="block text-2xl font-semibold tabular-nums">{value}</span>
        <span className="block truncate text-sm text-stone-500 dark:text-stone-400">{label}</span>
        {hint && <span className="block text-xs text-stone-400">{hint}</span>}
      </span>
    </Link>
  );
}

export default function DashboardPage() {
  const { data, isPending, isError, error, refetch } = useDashboard();
  const { actions, dialogs, openAdd } = usePantryActionDialogs();

  if (isError) return <ErrorState error={error} onRetry={() => refetch()} />;
  if (isPending || !data) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-10 w-72" />
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {Array.from({ length: 4 }, (_, i) => (
            <Skeleton key={i} className="h-24" />
          ))}
        </div>
        <Skeleton className="h-80" />
      </div>
    );
  }

  const p = data.pantry;
  const categories = entries(p.byCategory as Record<FoodCategory, number>)
    .sort((a, b) => b[1] - a[1])
    .map(([k, v]) => ({ name: CATEGORIES[k].label, emoji: CATEGORIES[k].emoji, value: v }));
  const wasteDelta = data.wasteItems30d - data.wasteItemsPrev30d;
  const caloriePct = data.calorieGoal ? Math.round((data.caloriesToday / data.calorieGoal) * 100) : 0;

  return (
    <div>
      <PageHeader
        title={`${greeting()}, ${data.userName.split(' ')[0]}`}
        description={
          p.expired + p.expiring > 0
            ? `${p.expiring} item${p.expiring === 1 ? '' : 's'} expiring soon and ${p.expired} expired in ${data.householdName}.`
            : `Everything in ${data.householdName} is fresh.`
        }
        actions={
          <Button onClick={openAdd}>
            <Plus className="h-4 w-4" /> Add item
          </Button>
        }
      />

      <div className="grid grid-cols-2 gap-3 sm:gap-4 xl:grid-cols-4">
        <StatCard to="/pantry" icon={<Package className="h-6 w-6" />} label="Items in pantry" value={p.total} tone="bg-brand-50 text-brand-600 dark:bg-brand-500/10 dark:text-brand-400" hint={p.lowStock ? `${p.lowStock} running low` : undefined} />
        <StatCard to="/pantry?status=EXPIRING" icon={<Clock className="h-6 w-6" />} label="Expiring soon" value={p.expiring} tone="bg-amber-50 text-amber-600 dark:bg-amber-500/10 dark:text-amber-400" />
        <StatCard to="/pantry?status=EXPIRED" icon={<AlertTriangle className="h-6 w-6" />} label="Expired" value={p.expired} tone="bg-rose-50 text-rose-600 dark:bg-rose-500/10 dark:text-rose-400" />
        <StatCard to="/shopping" icon={<ShoppingCart className="h-6 w-6" />} label="On shopping list" value={data.shoppingPending} tone="bg-sky-50 text-sky-600 dark:bg-sky-500/10 dark:text-sky-400" />
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader
            title="Needs attention"
            subtitle="Use these first. Expired, expiring or running low."
            action={
              <Link to="/recipes" className="inline-flex items-center gap-1 text-sm font-medium text-brand-700 hover:underline dark:text-brand-400">
                <Sparkles className="h-4 w-4" /> Recipe ideas
              </Link>
            }
          />
          {data.needsAttention.length === 0 ? (
            <EmptyState icon={<Sparkles className="h-6 w-6" />} title="All clear" description="Nothing is close to expiring. We'll flag items here before they go off." />
          ) : (
            <ul className="divide-y divide-stone-100 px-2 pb-2 dark:divide-stone-800">
              {data.needsAttention.map((i) => (
                <li key={i.id} className="flex items-center gap-3 rounded-xl px-3 py-3">
                  <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-stone-50 text-xl dark:bg-stone-800">{CATEGORIES[i.category].emoji}</span>
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-medium">{i.name}</p>
                    <p className="text-xs text-stone-500">
                      {formatQuantity(i.quantity, i.unit)} · {LOCATIONS[i.location]}
                    </p>
                  </div>
                  <div className="hidden sm:block">
                    {i.status === 'FRESH' && i.lowStock ? <span className="text-xs font-medium text-sky-600">Low stock</span> : <ExpiryBadge item={i} />}
                  </div>
                  <div className="flex gap-1">
                    {i.lowStock && i.status === 'FRESH' ? (
                      <Button size="sm" variant="subtle" onClick={() => actions.onRestock(i)}>
                        <ShoppingCart className="h-3.5 w-3.5" /> Restock
                      </Button>
                    ) : (
                      <>
                        <Button size="sm" variant="subtle" onClick={() => actions.onUse(i)} aria-label={`Use ${i.name}`}>
                          <Utensils className="h-3.5 w-3.5" /> <span className="hidden sm:inline">Use</span>
                        </Button>
                        <Button size="sm" variant="ghost" onClick={() => actions.onToss(i)} aria-label={`Throw out ${i.name}`}>
                          <Trash2 className="h-3.5 w-3.5" />
                        </Button>
                      </>
                    )}
                  </div>
                </li>
              ))}
            </ul>
          )}
        </Card>

        <div className="flex flex-col gap-6">
          <Link to="/nutrition" className="card block p-5 transition hover:shadow-md">
            <div className="flex items-center justify-between">
              <h2 className="font-semibold">Today</h2>
              <ArrowRight className="h-4 w-4 text-stone-400" />
            </div>
            <div className="mt-4 flex items-center gap-5">
              <ProgressRing value={data.caloriesToday} max={data.calorieGoal} size={104} stroke={9}>
                <span>
                  <span className="block text-xl font-semibold tabular-nums">{formatNumber(data.caloriesToday, 0)}</span>
                  <span className="text-[11px] text-stone-500">of {formatNumber(data.calorieGoal, 0)} kcal</span>
                </span>
              </ProgressRing>
              <div className="flex-1 space-y-3">
                <div>
                  <p className="text-sm font-medium">{caloriePct}% of goal</p>
                  <p className="text-xs text-stone-500">
                    {data.caloriesToday > data.calorieGoal ? 'Over goal' : `${formatNumber(data.calorieGoal - data.caloriesToday, 0)} kcal left`}
                  </p>
                </div>
                <div>
                  <p className="mb-1 flex items-center gap-1 text-xs text-stone-500">
                    <Droplets className="h-3.5 w-3.5 text-sky-500" /> {formatNumber(data.waterTodayMl / 1000, 2)} / {formatNumber(data.waterGoalMl / 1000, 1)} L
                  </p>
                  <ProgressBar value={data.waterTodayMl} max={data.waterGoalMl} tone="blue" />
                </div>
              </div>
            </div>
          </Link>

          <Link to="/waste" className="card block p-5 transition hover:shadow-md">
            <div className="flex items-center justify-between">
              <h2 className="font-semibold">Waste · last 30 days</h2>
              <ArrowRight className="h-4 w-4 text-stone-400" />
            </div>
            <div className="mt-3 flex items-end gap-3">
              <span className="text-3xl font-semibold tabular-nums">{data.wasteItems30d}</span>
              <span className="pb-1 text-sm text-stone-500">items · {formatMoney(data.wasteValue30d)}</span>
            </div>
            <p className={clsx('mt-2 inline-flex items-center gap-1 text-sm font-medium', wasteDelta > 0 ? 'text-rose-600' : 'text-emerald-600')}>
              {wasteDelta > 0 ? <ArrowUpRight className="h-4 w-4" /> : <ArrowDownRight className="h-4 w-4" />}
              {wasteDelta === 0 ? 'Same as the previous 30 days' : `${Math.abs(wasteDelta)} ${wasteDelta > 0 ? 'more' : 'fewer'} than the previous 30 days`}
            </p>
          </Link>
        </div>
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-3">
        <Card className="lg:col-span-1">
          <CardHeader title="What's inside" subtitle={`${p.total} items by category`} />
          {categories.length === 0 ? (
            <p className="px-5 pb-6 text-sm text-stone-500">Add items to see a breakdown.</p>
          ) : (
            <div className="flex items-center gap-4 px-5 pb-5">
              <div className="h-40 w-40 shrink-0">
                <ResponsiveContainer>
                  <PieChart>
                    <Pie data={categories} dataKey="value" nameKey="name" innerRadius="58%" outerRadius="100%" paddingAngle={2} stroke="none">
                      {categories.map((_, i) => (
                        <Cell key={i} fill={PIE_COLORS[i % PIE_COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip contentStyle={{ borderRadius: 12, fontSize: 12 }} />
                  </PieChart>
                </ResponsiveContainer>
              </div>
              <ul className="min-w-0 flex-1 space-y-1.5 text-sm">
                {categories.slice(0, 6).map((c, i) => (
                  <li key={c.name} className="flex items-center gap-2">
                    <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ background: PIE_COLORS[i % PIE_COLORS.length] }} />
                    <span className="truncate">{c.name}</span>
                    <span className="ml-auto text-stone-500 tabular-nums">{c.value}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </Card>

        <Card className="lg:col-span-2">
          <CardHeader
            title="Recently added"
            action={
              <Link to="/pantry?sort=NEWEST" className="text-sm font-medium text-brand-700 hover:underline dark:text-brand-400">
                View all
              </Link>
            }
          />
          {data.recentlyAdded.length === 0 ? (
            <EmptyState icon={<Package className="h-6 w-6" />} title="Nothing here yet" action={<Button onClick={openAdd}>Add an item</Button>} />
          ) : (
            <ul className="grid gap-2 px-5 pb-5 sm:grid-cols-2">
              {data.recentlyAdded.map((i) => (
                <li key={i.id} className="flex items-center gap-3 rounded-xl border border-stone-100 p-3 dark:border-stone-800">
                  <span className="text-xl">{CATEGORIES[i.category].emoji}</span>
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-sm font-medium">{i.name}</span>
                    <span className="text-xs text-stone-500">{i.addedBy ? `by ${i.addedBy}` : formatQuantity(i.quantity, i.unit)}</span>
                  </span>
                  <ExpiryBadge item={i} />
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>
      {dialogs}
    </div>
  );
}
