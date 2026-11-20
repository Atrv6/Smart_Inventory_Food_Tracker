import { clsx } from 'clsx';
import { ArrowDownRight, ArrowUpRight, Leaf, Plus, Trash2 } from 'lucide-react';
import { useState, type ReactNode } from 'react';
import { Bar, BarChart, CartesianGrid, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { toast } from 'sonner';
import { Button, Card, CardHeader, EmptyState, ErrorState, Field, Input, Modal, PageHeader, Segmented, Select, Skeleton } from '../components/ui';
import { CATEGORIES, entries, formatDate, formatMoney, formatNumber, formatQuantity, getCurrency, isoDate, REASONS, UNITS } from '../lib/format';
import { useWaste, useWasteAnalytics, useWasteMutations } from '../lib/queries';
import type { FoodCategory, QuantityUnit, WasteReason } from '../lib/types';

const REASON_COLORS: Record<WasteReason, string> = {
  EXPIRED: '#f43f5e',
  SPOILED: '#f59e0b',
  OVERBOUGHT: '#0ea5e9',
  LEFTOVERS: '#8b5cf6',
  OTHER: '#94a3b8',
};

function Kpi({ label, value, previous, current, format }: { label: string; value: ReactNode; previous?: number; current?: number; format?: (n: number) => string }) {
  const delta = previous !== undefined && current !== undefined ? current - previous : null;
  return (
    <Card className="p-5">
      <p className="text-sm text-stone-500 dark:text-stone-400">{label}</p>
      <p className="mt-1 text-3xl font-semibold tabular-nums">{value}</p>
      {delta !== null && (
        <p className={clsx('mt-1 inline-flex items-center gap-1 text-xs font-medium', delta > 0 ? 'text-rose-600' : delta < 0 ? 'text-emerald-600' : 'text-stone-500')}>
          {delta > 0 ? <ArrowUpRight className="h-3.5 w-3.5" /> : delta < 0 ? <ArrowDownRight className="h-3.5 w-3.5" /> : null}
          {delta === 0 ? 'No change' : `${format ? format(Math.abs(delta)) : Math.abs(delta)} ${delta > 0 ? 'more' : 'less'}`} vs previous period
        </p>
      )}
    </Card>
  );
}

function LogWasteModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { create } = useWasteMutations();
  const blank = { name: '', quantity: '1', unit: 'UNITS' as QuantityUnit, reason: 'SPOILED' as WasteReason, category: '' as FoodCategory | '', value: '', wastedOn: isoDate() };
  const [f, setF] = useState(blank);
  const submit = async () => {
    try {
      await create.mutateAsync({
        name: f.name.trim(),
        quantity: Number(f.quantity),
        unit: f.unit,
        reason: f.reason,
        category: f.category || null,
        estimatedValue: f.value ? Number(f.value) : undefined,
        wastedOn: f.wastedOn,
      });
      toast.success('Waste logged');
      setF(blank);
      onClose();
    } catch (e) {
      toast.error(e instanceof Error ? e.message : 'Could not log');
    }
  };
  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Log wasted food"
      description="For things that never made it into the pantry, like leftovers."
      footer={
        <>
          <Button variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button onClick={submit} loading={create.isPending} disabled={!f.name.trim() || !(Number(f.quantity) > 0)}>
            Log waste
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <Field label="What was it?">{(id) => <Input id={id} value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} placeholder="e.g. Leftover pasta" maxLength={100} />}</Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Amount">{(id) => <Input id={id} type="number" min="0.01" step="any" value={f.quantity} onChange={(e) => setF({ ...f, quantity: e.target.value })} />}</Field>
          <Field label="Unit">
            {(id) => (
              <Select id={id} value={f.unit} onChange={(e) => setF({ ...f, unit: e.target.value as QuantityUnit })}>
                {entries(UNITS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
            )}
          </Field>
          <Field label="Reason">
            {(id) => (
              <Select id={id} value={f.reason} onChange={(e) => setF({ ...f, reason: e.target.value as WasteReason })}>
                {entries(REASONS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
            )}
          </Field>
          <Field label="Category">
            {(id) => (
              <Select id={id} value={f.category} onChange={(e) => setF({ ...f, category: e.target.value as FoodCategory | '' })}>
                <option value="">Detect automatically</option>
                {entries(CATEGORIES).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v.emoji} {v.label}
                  </option>
                ))}
              </Select>
            )}
          </Field>
          <Field label={`Value (${getCurrency()})`} hint="Optional">
            {(id) => <Input id={id} type="number" min="0" step="0.01" value={f.value} onChange={(e) => setF({ ...f, value: e.target.value })} placeholder="0.00" />}
          </Field>
          <Field label="When">{(id) => <Input id={id} type="date" max={isoDate()} value={f.wastedOn} onChange={(e) => setF({ ...f, wastedOn: e.target.value })} />}</Field>
        </div>
      </div>
    </Modal>
  );
}

export default function WastePage() {
  const [days, setDays] = useState(30);
  const [logging, setLogging] = useState(false);
  const analytics = useWasteAnalytics(days);
  const log = useWaste(days);
  const { remove } = useWasteMutations();
  const a = analytics.data;

  return (
    <div>
      <PageHeader
        title="Waste insights"
        description="What gets thrown away, why, and what it costs. Spot the patterns, then break them."
        actions={
          <>
            <Segmented
              value={days}
              onChange={setDays}
              options={[
                { value: 7, label: '7 days' },
                { value: 30, label: '30 days' },
                { value: 90, label: '90 days' },
              ]}
            />
            <Button onClick={() => setLogging(true)}>
              <Plus className="h-4 w-4" /> Log waste
            </Button>
          </>
        }
      />

      {analytics.isError ? (
        <ErrorState error={analytics.error} onRetry={() => analytics.refetch()} />
      ) : !a ? (
        <div className="grid gap-4 sm:grid-cols-3">
          {[0, 1, 2].map((i) => (
            <Skeleton key={i} className="h-28" />
          ))}
        </div>
      ) : a.totalItems === 0 && a.previousTotalItems === 0 ? (
        <Card>
          <EmptyState
            icon={<Leaf className="h-6 w-6" />}
            title="No waste logged — great job!"
            description="When you throw something out from the pantry it shows up here automatically. You can also log leftovers manually."
            action={<Button onClick={() => setLogging(true)}>Log waste</Button>}
          />
        </Card>
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            <Kpi label="Items thrown out" value={a.totalItems} current={a.totalItems} previous={a.previousTotalItems} />
            <Kpi label="Estimated cost" value={formatMoney(a.totalValue)} current={a.totalValue} previous={a.previousTotalValue} format={formatMoney} />
            <Card className="p-5">
              <p className="text-sm text-stone-500 dark:text-stone-400">Amount</p>
              <div className="mt-2 flex flex-wrap gap-x-5 gap-y-1">
                <span>
                  <span className="text-2xl font-semibold tabular-nums">{formatNumber(a.massKg, 1)}</span> <span className="text-sm text-stone-500">kg</span>
                </span>
                <span>
                  <span className="text-2xl font-semibold tabular-nums">{formatNumber(a.volumeL, 1)}</span> <span className="text-sm text-stone-500">L</span>
                </span>
                <span>
                  <span className="text-2xl font-semibold tabular-nums">{formatNumber(a.countUnits, 0)}</span> <span className="text-sm text-stone-500">pieces</span>
                </span>
              </div>
            </Card>
          </div>

          <Card className="mt-6">
            <CardHeader title="Over time" subtitle="Items thrown out per day" />
            <div className="h-60 px-2 pb-4">
              <ResponsiveContainer>
                <BarChart data={a.daily} margin={{ left: 0, right: 12, top: 8 }}>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} className="stroke-stone-200 dark:stroke-stone-800" />
                  <XAxis dataKey="date" tickFormatter={(v) => formatDate(v)} tickLine={false} axisLine={false} fontSize={12} minTickGap={24} />
                  <YAxis allowDecimals={false} tickLine={false} axisLine={false} fontSize={12} width={32} />
                  <Tooltip
                    cursor={{ fill: 'rgba(244,63,94,0.06)' }}
                    contentStyle={{ borderRadius: 12, fontSize: 12 }}
                    labelFormatter={(v) => formatDate(String(v), { weekday: 'short', month: 'short', day: 'numeric' })}
                    formatter={(v) => [v, 'Items']}
                  />
                  <Bar dataKey="count" fill="#f43f5e" radius={[4, 4, 0, 0]} maxBarSize={18} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </Card>

          <div className="mt-6 grid gap-6 lg:grid-cols-3">
            <Card className="lg:col-span-2">
              <CardHeader title="By category" />
              <div className="px-2 pb-4" style={{ height: Math.max(160, a.byCategory.length * 40 + 30) }}>
                <ResponsiveContainer>
                  <BarChart data={a.byCategory.map((c) => ({ ...c, label: `${CATEGORIES[c.category].emoji} ${CATEGORIES[c.category].label}` }))} layout="vertical" margin={{ left: 8, right: 24 }}>
                    <XAxis type="number" allowDecimals={false} hide />
                    <YAxis type="category" dataKey="label" width={150} tickLine={false} axisLine={false} fontSize={12} />
                    <Tooltip cursor={{ fill: 'rgba(0,0,0,0.04)' }} contentStyle={{ borderRadius: 12, fontSize: 12 }} formatter={(v, n) => (n === 'value' ? [formatMoney(Number(v)), 'Cost'] : [v, 'Items'])} />
                    <Bar dataKey="count" fill="#10b981" radius={[0, 6, 6, 0]} maxBarSize={22} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </Card>
            <Card>
              <CardHeader title="Why it was thrown out" />
              <div className="flex items-center gap-4 px-5 pb-5">
                <div className="h-32 w-32 shrink-0">
                  <ResponsiveContainer>
                    <PieChart>
                      <Pie data={a.byReason} dataKey="count" nameKey="reason" innerRadius="55%" outerRadius="100%" stroke="none" paddingAngle={2}>
                        {a.byReason.map((r) => (
                          <Cell key={r.reason} fill={REASON_COLORS[r.reason]} />
                        ))}
                      </Pie>
                    </PieChart>
                  </ResponsiveContainer>
                </div>
                <ul className="flex-1 space-y-1.5 text-sm">
                  {a.byReason.map((r) => (
                    <li key={r.reason} className="flex items-center gap-2">
                      <span className="h-2.5 w-2.5 rounded-full" style={{ background: REASON_COLORS[r.reason] }} />
                      {REASONS[r.reason]}
                      <span className="ml-auto text-stone-500 tabular-nums">{r.count}</span>
                    </li>
                  ))}
                </ul>
              </div>
              {a.topItems.length > 0 && (
                <div className="border-t border-stone-100 px-5 py-4 dark:border-stone-800">
                  <p className="mb-2 text-xs font-semibold tracking-wide text-stone-500 uppercase">Most often wasted</p>
                  <ol className="space-y-1 text-sm">
                    {a.topItems.map((t) => (
                      <li key={t.name} className="flex justify-between">
                        <span>{t.name}</span>
                        <span className="text-stone-500">×{t.count}</span>
                      </li>
                    ))}
                  </ol>
                  {a.topItems[0] && a.topItems[0].count > 1 && (
                    <p className="mt-3 rounded-lg bg-amber-50 p-2.5 text-xs text-amber-800 dark:bg-amber-500/10 dark:text-amber-300">
                      Tip: buy {a.topItems[0].name.toLowerCase()} in smaller amounts, or set a low-stock alert instead of stocking up.
                    </p>
                  )}
                </div>
              )}
            </Card>
          </div>
        </>
      )}

      {log.data && log.data.length > 0 && (
        <Card className="mt-6">
          <CardHeader title="Log" subtitle={`${log.data.length} entries in the last ${days} days`} />
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-y border-stone-100 text-left text-xs text-stone-500 uppercase dark:border-stone-800">
                  <th className="px-5 py-2 font-medium">Item</th>
                  <th className="px-3 py-2 font-medium">Amount</th>
                  <th className="px-3 py-2 font-medium">Reason</th>
                  <th className="px-3 py-2 font-medium">Cost</th>
                  <th className="px-3 py-2 font-medium">Date</th>
                  <th className="px-3 py-2" />
                </tr>
              </thead>
              <tbody className="divide-y divide-stone-100 dark:divide-stone-800">
                {log.data.map((w) => (
                  <tr key={w.id}>
                    <td className="px-5 py-2.5">
                      <span className="mr-2">{CATEGORIES[w.category].emoji}</span>
                      <span className="font-medium">{w.name}</span>
                      {w.loggedBy && <span className="ml-2 text-xs text-stone-400">by {w.loggedBy}</span>}
                    </td>
                    <td className="px-3 py-2.5 whitespace-nowrap">{formatQuantity(w.quantity, w.unit)}</td>
                    <td className="px-3 py-2.5">
                      <span className="inline-flex items-center gap-1.5">
                        <span className="h-2 w-2 rounded-full" style={{ background: REASON_COLORS[w.reason] }} />
                        {REASONS[w.reason]}
                      </span>
                    </td>
                    <td className="px-3 py-2.5 tabular-nums">{w.estimatedValue ? formatMoney(w.estimatedValue) : '—'}</td>
                    <td className="px-3 py-2.5 whitespace-nowrap text-stone-500">{formatDate(w.wastedOn)}</td>
                    <td className="px-3 py-2.5 text-right">
                      <button
                        onClick={() => remove.mutate(w.id, { onError: (e) => toast.error(e.message) })}
                        className="cursor-pointer rounded-lg p-1.5 text-stone-400 hover:bg-stone-100 hover:text-rose-600 dark:hover:bg-stone-800"
                        aria-label={`Delete entry for ${w.name}`}
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      <LogWasteModal open={logging} onClose={() => setLogging(false)} />
    </div>
  );
}
